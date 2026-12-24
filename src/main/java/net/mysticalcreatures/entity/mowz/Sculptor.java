package net.mysticalcreatures.entity.mowz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.WildItems;
import org.jspecify.annotations.Nullable;

/**
 * Tongbi, o Escultor: não ataca ninguém. Por uma vara de Rochedo ele propõe o desafio, uma subida de sessenta blocos por pedras que brotam no ar em volta da
 * coluna dele, e dá a manopla a quem chega ao alto. Quem o machuca de verdade enfrenta as mesmas pedras arremessadas.
 */
public class Sculptor extends MowzieCreature {
    /** A altura do desafio e o raio do espaço que ele ocupa. */
    static final int HEIGHT = 60, RADIUS = 12;
    private static final int RADIUS_BELOW = 6, WIDENS = 20, REST = 75, TIME = 8000, TO_GROUND = 12;
    private static final int TESTING = OWN, FIGHTING = OWN << 1, OBSTRUCTED = OWN << 2;
    /** Até onde ele deixa bater sem se zangar. */
    private static final float PATIENCE = 0.8F;
    /** Onde está quem sobe, de 0 a 100; a música segue por aqui. */
    private static final EntityDataAccessor<Integer> PROGRESS = SynchedEntityData.defineId(Sculptor.class, EntityDataSerializers.INT);

    /** As pedras que são dele agora, e quantos caminhos ainda sobem. */
    final List<CourseRock> rocks = new ArrayList<>();
    int paths;
    private @Nullable Pillar pillar;
    private @Nullable UUID tester;
    /** Quem fazia o desafio quando o mundo fechou: pode recomeçar sem pagar. */
    private @Nullable UUID owed;
    private int time, rest, scan, soaring;
    private @Nullable Vec3 lastPlace;
    private @Nullable Double lastRise;
    /** A varredura do espaço achou bloco nesta volta; no cliente, já mostrou o primeiro. */
    private boolean found;
    // a luta
    private @Nullable Boulder ammo, shield;
    private @Nullable Vec3 aim;
    private @Nullable Entity shooter;
    private int splatAt = -1;

    public Sculptor(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F, 0.06F));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return Sculptor.this.getHealth() < Sculptor.this.getMaxHealth() * PATIENCE && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return Sculptor.this.inReach(Sculptor.this.getTarget());
            }

            @Override
            protected boolean canAttack(@Nullable LivingEntity target, TargetingConditions conditions) {
                return huntable(target) && Sculptor.this.inReach(target);
            }
        });
    }

    /** Ele não se move; o alvo só escapa saindo de longe dele e da coluna. */
    private boolean inReach(@Nullable LivingEntity target) {
        if (!huntable(target) || !this.canAttack(target)) return false;
        double base = this.pillar != null ? this.pillar.getY() : this.getY();
        return target.position().subtract(this.position()).horizontalDistanceSqr() <= 3600.0 && target.getY() >= base - 70.0 && target.getY() <= this.getY() + 70.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PROGRESS, 0);
    }

    public final boolean isTesting() {
        return this.marked(TESTING);
    }

    public final boolean isFighting() {
        return this.marked(FIGHTING);
    }

    public final boolean isObstructed() {
        return this.marked(OBSTRUCTED);
    }

    /** O quanto de altura quem sobe já venceu, de 0 a 1. */
    public final float progress() {
        return this.entityData.get(PROGRESS) / 100.0F;
    }

    /** Passou: a música fecha. */
    public final boolean isPassed() {
        return this.anim() == MowzAnim.SCULPTOR_TEST_PASS_START || this.anim() == MowzAnim.SCULPTOR_TEST_PASS_END || this.anim() == MowzAnim.SCULPTOR_DISAPPEAR;
    }

    private boolean isFailing() {
        return this.anim() == MowzAnim.SCULPTOR_TEST_FAIL_START || this.anim() == MowzAnim.SCULPTOR_TEST_FAIL_END;
    }

    public final @Nullable Pillar pillar() {
        return this.pillar;
    }

    /** O raio do percurso nesta altura: estreito embaixo, e o inteiro dos vinte blocos para cima. */
    static double radiusAt(double height) {
        return RADIUS_BELOW + Math.pow(Math.min(height / WIDENS, 1.0), 5.0) * (RADIUS - RADIUS_BELOW);
    }

    // ---------------------------------------------------------------- o tick

    @Override
    public void tick() {
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        super.tick();
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.pillar != null && this.pillar.isRemoved()) this.pillar = null;
        LivingEntity target = this.getTarget();
        boolean hunts = huntable(target);
        if (this.getTarget() == null && --this.rest <= 0) this.heal(0.3F);
        if (hunts) this.rest = REST;
        if (hunts && !this.isPassed()) this.fight(level, target);
        else if (this.isFighting() && !this.fires() && !this.guards()) this.calmDown();
        if (this.isTesting() && !this.isPassed() && !this.isFailing()) this.judge(level);
        if (!this.isTesting() && !this.isFighting()) this.inspect(level);
        if (!this.guards() && (this.idle() || this.fires() || this.anim() == MowzAnim.SCULPTOR_HURT)) this.guard(level);
        this.mark(MUSIC, this.isTesting() && !this.isFailing() || this.isFighting() && target instanceof Player);
    }

    private boolean fires() {
        return switch (this.anim()) {
            case SCULPTOR_ATTACK_START, SCULPTOR_ATTACK_LEFT, SCULPTOR_ATTACK_RIGHT, SCULPTOR_ATTACK_LEFT_END, SCULPTOR_ATTACK_RIGHT_END -> true;
            default -> false;
        };
    }

    private boolean guards() {
        return this.anim() == MowzAnim.SCULPTOR_GUARD;
    }

    // ---------------------------------------------------------------- o espaço do desafio

    /** Uma camada por tick: o espaço precisa estar vazio até o alto. */
    private void inspect(Level level) {
        this.scan = this.scan % (HEIGHT + 2) + 1;
        if (this.scan == 1) {
            // a volta acabou sem achar nada
            if (!level.isClientSide() && !this.found) this.mark(OBSTRUCTED, false);
            this.found = false;
        }
        Player viewer = level.isClientSide() ? this.visitor(level) : null;
        if (level.isClientSide() && viewer == null) return;
        double radius = radiusAt(this.scan);
        BlockPos base = this.blockPosition().above(this.scan);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -RADIUS; x < RADIUS; x++) for (int z = -RADIUS; z < RADIUS; z++) {
            if (x * x + z * z >= radius * radius) continue;
            BlockState state = level.getBlockState(pos.setWithOffset(base, x, 0, z));
            if (state.isAir() || state.is(Blocks.LIGHT)) continue;
            if (!level.isClientSide()) {
                this.found = true;
                this.mark(OBSTRUCTED, true);
                return;
            }
            if (exposed(level, pos)) this.point(level, Vec3.atCenterOf(pos));
        }
    }

    private @Nullable Player visitor(Level level) {
        double base = this.getY();
        for (Player player : level.players()) {
            if (player.isLocalPlayer() && player.position().subtract(this.position()).horizontalDistanceSqr() < RADIUS * RADIUS + 9 && player.getY() > base - 12.0 && player.getY() < base + HEIGHT + 12.0) return player;
        }
        return null;
    }

    private static boolean exposed(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) if (!level.getBlockState(pos.relative(side)).canOcclude()) return true;
        return false;
    }

    /** Mostra o bloco que atrapalha, e o primeiro de cada volta com uma luz que sai dele até lá. */
    private void point(Level level, Vec3 at) {
        level.addParticle(Puff.of(Puff.Sprite.RING, Boulder.GREEN, 0.0, 1.6, 20).alpha(0.7), true, true, at.x, at.y, at.z, 0.0, 0.0, 0.0);
        if (this.found) return;
        this.found = true;
        Vec3 from = this.getBoundingBox().getCenter(), way = at.subtract(from).scale(1.0 / 30.0);
        level.addParticle(Puff.orb(Boulder.GREEN, 6.0, 30).alpha(0.7).fade(Puff.Fade.NONE).moving(1.0, 0.0, 0.0), true, true, from.x, from.y, from.z, way.x, way.y, way.z);
    }

    // ---------------------------------------------------------------- o desafio

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive()) return super.mobInteract(player, hand);
        if (this.isTesting()) {
            if (this.isPassed() || this.isFailing() || this.distanceToSqr(player) > 20.0) return InteractionResult.PASS;
            if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            if (!player.getUUID().equals(this.tester) || this.pillar == null || this.pillar.isRising()) return InteractionResult.PASS;
            this.pass(level, player);
            return InteractionResult.SUCCESS;
        }
        if (this.isFighting() || this.isPassed() || this.isFailing() || this.anim() == MowzAnim.SCULPTOR_TEST_START) return InteractionResult.PASS;
        if (!(this.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer climber)) return InteractionResult.SUCCESS;
        if (this.getTarget() != null) return InteractionResult.PASS;
        this.receive(level, climber, player.getItemInHand(hand));
        return InteractionResult.SUCCESS;
    }

    private void receive(ServerLevel level, ServerPlayer player, ItemStack held) {
        boolean free = player.getUUID().equals(this.owed);
        if (this.isObstructed()) {
            player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.sculptor_obstructed"));
        } else if (!free && !held.is(WildItems.BLUFF_ROD)) {
            player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.sculptor_price", WildItems.BLUFF_ROD.getName(new ItemStack(WildItems.BLUFF_ROD))));
        } else if (this.foot(level) == null) {
            player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.sculptor_ground"));
        } else {
            if (!free) held.consume(1, player);
            this.owed = null;
            this.begin(player);
            return;
        }
        if (this.idle()) this.animate(MowzAnim.SCULPTOR_TALK);
    }

    /** Começa o desafio deste jogador. */
    final void begin(ServerPlayer player) {
        this.tester = player.getUUID();
        this.time = this.soaring = 0;
        this.lastPlace = null;
        this.lastRise = null;
        this.entityData.set(PROGRESS, 0);
        this.mark(TESTING, true);
        this.showBar(player);
        this.animate(MowzAnim.SCULPTOR_TEST_START);
    }

    /** O chão debaixo dele, onde a coluna nasce. */
    private @Nullable Vec3 foot(ServerLevel level) {
        BlockHitResult hit = level.clip(new ClipContext(this.position(), this.position().subtract(0.0, TO_GROUND, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? null : Vec3.atBottomCenterOf(hit.getBlockPos().above());
    }

    private void raise(ServerLevel level) {
        Vec3 foot = this.foot(level);
        if (foot == null) {
            if (this.isTesting()) this.fail();
            return;
        }
        this.pillar = Pillar.of(this, Blocks.STONE.defaultBlockState(), Geomancy.Tier.SMALL, foot);
        level.addFreshEntity(this.pillar);
        this.scatter(level);
    }

    /** As primeiras pedras, de onde saem os caminhos. */
    private void scatter(ServerLevel level) {
        if (this.pillar == null) return;
        RandomSource random = this.random;
        this.paths = random.nextInt(2, 5);
        double turn = random.nextFloat() * Math.PI * 2.0, step = Math.PI / this.paths;
        for (int i = 0; i < this.paths; i++) {
            Vec3 at = new Vec3(random.nextFloat() * 3.0F + 3.0F, 1.0, 0.0).yRot((float) (turn + step * (i * 2 + random.nextFloat())));
            CourseRock rock = CourseRock.of(this, Geomancy.Tier.MEDIUM, -1, this.pillar.position().add(at));
            if (i == 0) rock.setMain();
            level.addFreshEntity(rock);
        }
    }

    private @Nullable Player climber(ServerLevel level) {
        return this.tester == null ? null : level.getPlayerByUUID(this.tester);
    }

    private void judge(ServerLevel level) {
        Player player = this.climber(level);
        if (player == null || !player.isAlive() || player.isRemoved() || ++this.time > TIME) {
            this.fail();
            return;
        }
        this.getLookControl().setLookAt(player);
        if (this.pillar != null) this.entityData.set(PROGRESS, (int) (Math.clamp((player.getY() - this.pillar.getY()) / HEIGHT, 0.0, 1.0) * 100.0));
        if (this.cheats(player)) this.fail();
    }

    /** Voar, nadar, sair do lugar ou subir por conta própria não vale. */
    private boolean cheats(Player player) {
        if (player.isCreative()) return false;
        if (player.position().subtract(this.position()).horizontalDistance() > RADIUS + 4 || this.pillar != null && player.getY() < this.pillar.getY() - 10.0) return true;
        if (player.getAbilities().flying || player.isInWater() && !player.onGround()) return true;
        Vec3 now = player.position(), way = player.getKnownMovement();
        // sem notícia do jogador neste tick não há o que julgar
        if (this.lastPlace != null && now.equals(this.lastPlace)) return false;
        boolean jumped = this.lastPlace != null && now.distanceTo(this.lastPlace.add(way)) > 4.0;
        this.lastPlace = now;
        if (jumped) return true;
        if (player.onGround()) {
            this.soaring = 0;
            this.lastRise = null;
            return false;
        }
        if (this.lastRise != null) this.soaring = Math.max(this.soaring + (way.y - this.lastRise >= 0.0 ? 1 : -1), 0);
        this.lastRise = way.y;
        return this.soaring > 5;
    }

    /** Alguém mexeu nos blocos em volta: o desafio acaba. */
    final void cheated() {
        if (this.isTesting() && !this.isPassed() && !this.isFailing()) this.fail();
    }

    private void fail() {
        if (this.pillar != null) this.pillar.fall();
        this.animate(MowzAnim.SCULPTOR_TEST_FAIL_START);
    }

    private void pass(ServerLevel level, Player player) {
        // a pedra em que o jogador está o leva para o chão
        for (CourseRock rock : level.getEntitiesOfClass(CourseRock.class, player.getBoundingBox().expandTowards(0.0, -6.0, 0.0))) {
            rock.descend();
            break;
        }
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, HEIGHT / 5 * 20, 0, false, false));
        this.setTarget(null);
        if (this.pillar != null) this.pillar.fall();
        this.animate(MowzAnim.SCULPTOR_TEST_PASS_START);
    }

    /** Sentado no alto da coluna enquanto ela desce; verdadeiro = já está no chão. */
    private boolean descends() {
        if (this.pillar == null || this.pillar.isRemoved()) return true;
        if (this.pillar.height() > 1.0F) this.setPos(this.pillar.position().add(0.0, this.pillar.height() + 0.2, 0.0));
        return false;
    }

    private void endTest() {
        this.pillar = null;
        this.tester = null;
        this.paths = 0;
        this.entityData.set(PROGRESS, 0);
        this.mark(TESTING, false);
    }

    private void reward(ServerLevel level) {
        ResourceKey<LootTable> prize = ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("gameplay/sculptor_test"));
        this.dropFromLootTable(level, this.damageSources().genericKill(), true, prize, stack -> {
            Vec3 at = this.ahead(1.2, 0.0, 1.2), way = this.ahead(0.1, 0.0, 0.1).subtract(this.position());
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack, way.x, way.y, way.z);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        });
    }

    // ---------------------------------------------------------------- a luta

    private void fight(ServerLevel level, LivingEntity target) {
        if (!this.isFighting()) {
            // quem fazia o desafio e o machucou desistiu dele
            this.tester = null;
            this.mark(TESTING, false);
            this.mark(FIGHTING, true);
            if (this.pillar != null) {
                if (this.pillar.height() < HEIGHT) this.pillar.rise();
                if (this.isFailing()) this.animate(MowzAnim.NONE);
            } else this.animate(MowzAnim.SCULPTOR_TEST_START);
        }
        boolean starting = this.anim() == MowzAnim.SCULPTOR_TEST_START;
        if (!starting && this.rocks.isEmpty()) {
            if (this.pillar == null) {
                if (this.onGround()) this.animate(MowzAnim.SCULPTOR_TEST_START);
            } else this.scatter(level);
        }
        if ((this.idle() || this.anim() == MowzAnim.SCULPTOR_TALK || this.anim() == MowzAnim.SCULPTOR_LAUGH || this.anim() == MowzAnim.SCULPTOR_IDLE_VARIATION_1) && this.pick(target)) this.animate(MowzAnim.SCULPTOR_ATTACK_START);
        if (!this.guards()) this.getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    private void calmDown() {
        this.mark(FIGHTING, false);
        this.fail();
    }

    /** Uma pedra pronta, do lado do alvo e longe dos pés dele. */
    private boolean pick(LivingEntity target) {
        this.ammo = null;
        Vec3 way = target.position().subtract(this.position()).normalize();
        List<CourseRock> ready = new ArrayList<>(this.rocks);
        Collections.shuffle(ready);
        for (CourseRock rock : ready) {
            if (rock.isTravelling() || rock.isRemoved() || !rock.isActive() || !rock.isRisen() || rock.position().add(0.0, rock.getBbHeight(), 0.0).distanceToSqr(target.position()) < 9.0) continue;
            if (rock.position().subtract(this.position()).normalize().dot(way) <= 0.5) continue;
            this.ammo = rock;
            this.aim = target.getBoundingBox().getCenter();
            return true;
        }
        return false;
    }

    /** Arremessa a pedra para onde o alvo vai estar. */
    private void shootAt(ServerLevel level, LivingEntity target, @Nullable Boulder rock, float lead) {
        if (rock == null || rock.isRemoved() || this.aim == null) return;
        Vec3 now = target.getBoundingBox().getCenter();
        double time = rock.position().distanceTo(now) / rock.speed();
        Vec3 then = now.add(now.subtract(this.aim).scale(time * lead / 4.0).multiply(1.0, 0.0, 1.0));
        rock.shoot(level, then.subtract(rock.position().add(0.0, rock.getBbHeight() / 2.0, 0.0)).normalize().scale(rock.speed()));
    }

    private void shout() {
        this.sound("sculptor.attack", 2.0F, 0.95F + this.random.nextFloat() * 0.1F);
    }

    /** O projétil que vem direto nele: ergue uma pedra na frente e a devolve a quem atirou. */
    private void guard(ServerLevel level) {
        Projectile worst = null;
        double best = -2.0;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(8.0))) {
            double speed = shot.position().subtract(shot.xo, shot.yo, shot.zo).length();
            if (speed < 0.1 || speed * 9.0 < shot.distanceTo(this) || shot.getOwner() == this || !this.getSensing().hasLineOfSight(shot)) continue;
            double straight = shot.getDeltaMovement().normalize().dot(this.position().subtract(shot.position()).normalize());
            if (straight < 0.8 || straight <= best) continue;
            best = straight;
            worst = shot;
        }
        if (worst == null) return;
        this.shooter = worst.getOwner();
        this.aim = this.shooter == null ? null : this.shooter.getBoundingBox().getCenter();
        Vec3 at = this.position().add(0.0, this.getBbHeight() / 2.0F - 0.5F, 0.0).add(worst.position().subtract(this.position()).normalize().scale(2.0));
        this.shield = Boulder.of(this, Blocks.STONE.defaultBlockState(), Geomancy.Tier.SMALL, at);
        this.shield.activate();
        level.addFreshEntity(this.shield);
        this.animate(MowzAnim.SCULPTOR_GUARD);
    }

    // ---------------------------------------------------------------- as animações

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        switch (anim) {
            case SCULPTOR_TEST_START -> {
                if (tick == 1) this.sound("sculptor.test_start", 1.0F, 1.0F);
                if (tick == 19 && this.pillar == null) this.raise(level);
                if (tick >= 19) for (LivingEntity other : this.around(5.0, 5.0)) {
                    Vec3 away = other.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                    if (away.lengthSqr() < 1.0E-4) continue;
                    other.push(away.normalize().scale(Math.min(1.0 / away.lengthSqr(), 2.0)));
                    other.syncVelocity = true;
                }
            }
            case SCULPTOR_TEST_FAIL_START -> {
                if (this.descends()) this.animate(MowzAnim.SCULPTOR_TEST_FAIL_END);
            }
            case SCULPTOR_TEST_FAIL_END -> {
                if (tick == 1) this.sound("sculptor.disappoint", 1.0F, 1.0F);
            }
            case SCULPTOR_TEST_PASS_START -> {
                if (tick == 15) this.sound("sculptor.congrats", 1.0F, 1.0F);
                if (tick % 9 == 0) this.sound("sculptor.clap", 1.0F, 0.8F + this.random.nextFloat() * 0.3F);
                if (this.descends()) this.animate(MowzAnim.SCULPTOR_TEST_PASS_END);
            }
            case SCULPTOR_TEST_PASS_END -> {
                if (tick == 15) this.sound("sculptor.clap", 1.0F, 0.7F + this.random.nextFloat() * 0.6F);
                if (tick == 32) this.sound("sculptor.make_gauntlet_effects", 1.0F, 1.0F);
                if (tick == 40) this.sound("sculptor.make_gauntlet", 1.0F, 1.0F);
                // as dez pedras da manopla se encaixam uma a uma
                if (tick >= 47 && tick <= 95 && (tick - 47) * 10 % 52 < 10) this.sound("sculptor.make_gauntlet_piece", 1.0F, 0.7F + this.random.nextFloat() * 0.6F);
                if (tick == 134) this.reward(level);
            }
            case SCULPTOR_DISAPPEAR -> {
                if (tick == 8) this.sound("sculptor.disappear_effects", 1.0F, 1.0F);
                if (tick == 15) this.sound("sculptor.disappear", 1.0F, 1.0F);
            }
            case SCULPTOR_ATTACK_START, SCULPTOR_ATTACK_LEFT, SCULPTOR_ATTACK_RIGHT -> {
                if (tick == 4 && this.random.nextFloat() > 0.66F) this.shout();
                if (tick == 5 && this.getTarget() != null) this.shootAt(level, this.getTarget(), this.ammo, 0.93F);
            }
            case SCULPTOR_GUARD -> {
                if (this.shooter != null && this.shield != null && !this.shield.isRemoved()) this.getLookControl().setLookAt(this.shooter, 60.0F, 60.0F);
                if (tick != 11 || this.shield == null || this.shield.isRemoved()) return;
                if (this.shooter instanceof LivingEntity living && !living.isRemoved()) {
                    this.shootAt(level, living, this.shield, 0.45F);
                    this.shout();
                } else this.shield.crumble(level);
            }
            case SCULPTOR_TALK -> {
                if (tick == 1) this.sound("sculptor.greeting", 1.0F, 1.0F);
            }
            case SCULPTOR_IDLE_VARIATION_1 -> {
                if (tick == 10) this.sound("sculptor.hm", 1.0F, 1.0F);
            }
            case SCULPTOR_LAUGH -> {
                if (tick == 1) this.sound("sculptor.laugh", 1.0F, 1.0F);
            }
            case SCULPTOR_DEATH_START -> {
                if (tick == 1) this.sound("sculptor.hurt", 1.0F, 1.0F);
                if (tick < 9 || !this.onGround() && !this.isNoAi()) return;
                this.splatAt = this.deathTime;
                this.animate(MowzAnim.SCULPTOR_DEATH_END);
                this.sound("misc.groundhit1", 1.0F, 1.2F);
                this.sound("sculptor.hurt", 1.0F, 1.0F);
            }
            case SCULPTOR_DEATH_END -> {
                if (tick == 20) this.sound("sculptor.death", 1.0F, 1.0F);
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        switch (anim) {
            case SCULPTOR_TEST_FAIL_END -> this.endTest();
            case SCULPTOR_TEST_PASS_END -> {
                this.endTest();
                this.animate(MowzAnim.SCULPTOR_DISAPPEAR);
            }
            case SCULPTOR_DISAPPEAR -> this.discard();
            case SCULPTOR_ATTACK_START, SCULPTOR_ATTACK_LEFT, SCULPTOR_ATTACK_RIGHT -> {
                // a outra mão emenda enquanto houver pedra
                boolean right = anim == MowzAnim.SCULPTOR_ATTACK_RIGHT;
                if (huntable(this.getTarget()) && this.pick(this.getTarget())) this.animate(right ? MowzAnim.SCULPTOR_ATTACK_LEFT : MowzAnim.SCULPTOR_ATTACK_RIGHT);
                else this.animate(right ? MowzAnim.SCULPTOR_ATTACK_RIGHT_END : MowzAnim.SCULPTOR_ATTACK_LEFT_END);
            }
            case SCULPTOR_GUARD -> {
                if (this.shield != null && !this.shield.isRemoved()) this.shield.crumble(level);
                this.shield = null;
            }
            default -> { }
        }
    }

    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        if (anim != MowzAnim.SCULPTOR_DISAPPEAR || tick <= 1 || tick >= 70) return;
        double part = (tick - 1.0) / 69.0, rate = 15.0 * Math.pow(2.0, -(Math.pow(part - 0.5, 2.0) / 0.05));
        // ele se desfaz em pétalas, que o vento leva de lado
        Vec3 wind = this.ahead(0.0, -1.0, 0.5).subtract(this.position()).normalize();
        for (int i = 0; i < (int) rate; i++) {
            this.leaf(Puff.Sprite.LEAF, tint(this.random.nextInt(11)), 0.1, wind);
            if (i % 2 == 0) this.leaf(Puff.Sprite.PIXEL, 0xFEF794, 0.2, wind);
        }
    }

    private static int tint(int more) {
        return 247 + Math.min(more, 8) << 16 | 185 + more << 8 | 220 + more;
    }

    private void leaf(Puff.Sprite sprite, int color, double size, Vec3 wind) {
        double wide = this.getBbWidth() / 3.0;
        Vec3 way = wind.scale(0.05 + this.random.nextFloat() * 0.15).add(this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02);
        this.level().addParticle(Puff.of(sprite, color, 0.0, size, 35 + this.random.nextInt(20)).fade(Puff.Fade.PULSE).moving(1.0, 0.0, 0.04), this.getX() + this.random.nextGaussian() * wide,
                this.getY(0.5) + this.random.nextGaussian() * this.getBbHeight() / 5.0, this.getZ() + this.random.nextGaussian() * wide, way.x, way.y, way.z);
    }

    @Override
    protected void tickShow() {
        if (!this.isTesting() && !this.isFighting() && this.idle()) this.inspect(this.level());
    }

    // ---------------------------------------------------------------- dor e morte

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.rest = REST;
        if (this.isPassed() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.SCULPTOR_DEATH_START;
    }

    @Override
    protected MowzAnim hurtAnim() {
        return MowzAnim.SCULPTOR_HURT;
    }

    @Override
    protected int deathTicks() {
        return this.splatAt < 0 ? super.deathTicks() : this.splatAt + 84;
    }

    // ---------------------------------------------------------------- o corpo que não sai do lugar

    @Override
    public void push(double x, double y, double z) {
        super.push(0.0, y, 0.0);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    // ---------------------------------------------------------------- barra, música e voz

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.GREEN;
    }

    @Override
    protected boolean barShown() {
        return this.isTesting() || this.isFighting();
    }

    @Override
    protected float barProgress() {
        return this.isTesting() ? Math.clamp(1.0F - this.time / (float) TIME, 0.0F, 1.0F) : super.barProgress();
    }

    @Override
    protected Component barName() {
        return this.isTesting() ? Component.translatable("entity.mysticalcreatures.sculptor.time") : super.barName();
    }

    @Override
    public String music() {
        return "sculptor_theme";
    }

    /** No desafio a música chega até embaixo, e até a quem está no criativo. */
    @Override
    public boolean isHeardBy(Player player) {
        return this.isTesting() ? !player.isSpectator() && this.distanceTo(player) < 128.0F : super.isHeardBy(player);
    }

    @Override
    public void playAmbientSound() {
        if (!this.idle() || this.isFighting()) return;
        if (this.isObstructed() && !this.isTesting()) {
            if (this.random.nextBoolean()) this.sound("sculptor.hm", 1.0F, 1.0F);
        } else if (this.random.nextFloat() < 0.1F) {
            this.animate(MowzAnim.SCULPTOR_IDLE_VARIATION_1);
        } else if (this.getLookControl().isLookingAtTarget()) {
            if (this.random.nextFloat() <= 0.4F) this.animate(MowzAnim.SCULPTOR_LAUGH);
            else if (!this.isTesting()) this.animate(MowzAnim.SCULPTOR_TALK);
        }
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return mowzSound("sculptor.hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public float getVoicePitch() {
        return 1.0F;
    }

    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        look.texture = "mowz/sculptor";
        look.pose = this.isObstructed() && !this.isFighting() && !this.isTesting() ? "test_obstructed" : "idle";
        if (look.anim == MowzAnim.SCULPTOR_TEST_START) look.clip = "testStart";
        look.headLook = this.isAlive();
        // o quanto ele já se desfez no ar
        if (look.anim == MowzAnim.SCULPTOR_DISAPPEAR) look.values[0] = Math.clamp(((look.tick + look.partial) / 20.0F - 0.56F) / 2.44F, 0.0F, 1.0F);
        look.alpha = 1.0F - look.values[0];
    }

    // ---------------------------------------------------------------- o que fica salvo

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        // a coluna e as pedras não ficam no mundo: quem estava subindo recomeça de graça
        UUID owed = this.isTesting() && !this.isPassed() && !this.isFailing() ? this.tester : this.owed;
        if (owed != null) output.store("Owed", UUIDUtil.CODEC, owed);
        // e quem já tinha chegado ao alto não perde o prêmio
        if (this.isPassed() && this.anim() != MowzAnim.SCULPTOR_DISAPPEAR) output.putBoolean("Passed", true);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.owed = input.read("Owed", UUIDUtil.CODEC).orElse(null);
        if (input.getBooleanOr("Passed", false)) this.animate(MowzAnim.SCULPTOR_TEST_PASS_END);
    }
}
