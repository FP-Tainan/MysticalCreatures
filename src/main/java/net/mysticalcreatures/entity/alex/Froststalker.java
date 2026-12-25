package net.mysticalcreatures.entity.alex;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O froststalker: caça em bando no gelo, rodeia a presa e pula nela. Os espinhos de gelo nas costas são a armadura dele: molhado, eles
 * crescem; no calor, derretem; ferido, ele os sacode e atira longe. Tem medo do fogo e toma por chefe quem veste o elmo de gelo.
 */
public final class Froststalker extends AlexCreature {
    private static final int SPIKED = MARK;
    /** Quantos vão num bando, e a que distância se procuram. */
    public static final int PACK = 6;
    private static final double SCENT = 30.0, DREAD = 12.0;
    private static final double SPIKED_ARMOR = 12.0;
    private static final double BIPED = 0.35, QUAD = 0.25, SHAKING = 0.1;
    private @Nullable LivingEntity leader;
    private int stand, shake, circle, turnWay = 1, gather, path, wait, scare, leaps;
    private @Nullable BlockPos fire;
    private float turn, turnBefore;

    public Froststalker(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return level.getRawBrightness(pos, 0) > 8;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new Mate(this, 1.0));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return Froststalker.this.getTarget() == null && Froststalker.this.fire == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, LivingEntity.class, 15.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Froststalker.class).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (other, level) -> !leads(other)));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, 60, true, false, null));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 100, true, false, (other, level) -> other.is(beasts("froststalker_prey"))));
    }

    /** O jogador com o elmo de gelo. */
    private static boolean leads(LivingEntity other) {
        return other instanceof Player player && player.isAlive() && !player.isSpectator() && player.getItemBySlot(EquipmentSlot.HEAD).is(AlexItems.FROSTSTALKER_HELMET);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Froststalker || other instanceof LivingEntity living && leads(living) || super.considersEntityAsAlly(other);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        this.grow(true);
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    // ---------------------------------------------------------------- os espinhos

    public boolean hasSpikes() {
        return this.marked(SPIKED);
    }

    public void grow(boolean spikes) {
        this.mark(SPIKED, spikes);
        this.getAttribute(Attributes.ARMOR).setBaseValue(spikes ? SPIKED_ARMOR : 0.0);
    }

    public boolean isShaking() {
        return this.marked(ACTIVE);
    }

    /** De pé, sobre as patas de trás. */
    public boolean isStanding() {
        return this.marked(SIDE);
    }

    private void weather(ServerLevel level) {
        if (this.isInWaterOrRain()) {
            if (!this.hasSpikes()) this.grow(true);
            return;
        }
        if (level.getBiome(this.blockPosition()).value().getBaseTemperature() < 1.0F) return;
        this.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400));
        if (this.hasSpikes() && this.random.nextBoolean()) {
            this.grow(false);
            level.sendParticles(ParticleTypes.DRIPPING_WATER, this.getX(), this.getY(0.8), this.getZ(), 12, 0.4, 0.2, 0.4, 0.0);
        }
    }

    /** Sacode as costas e atira lascas para todo lado, para cima. */
    private void shed(ServerLevel level) {
        if (this.shake % 5 == 0) {
            int count = 2 + this.random.nextInt(4);
            for (int i = 0; i < count; i++) {
                Vec3 way = Vec3.directionFromRotation(-10.0F - this.random.nextFloat() * 40.0F, (i + 1.0F) / count * 360.0F + this.random.nextFloat() * 20.0F);
                AlexShot.shoot(level, AlexShot.Flavor.ICE, this, this.position().add(way.scale(0.4)).add(0.0, this.getBbHeight(), 0.0), way, 0.3 + this.random.nextDouble() * 0.3, null);
            }
            this.playSound(SoundEvents.GLASS.breakSound().orElseThrow().value(), 0.4F, 1.6F);
        }
        if (--this.shake > 0) return;
        this.mark(ACTIVE, false);
        if (this.random.nextBoolean()) this.grow(false);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, source.is(DamageTypeTags.IS_FIRE) ? damage * 2.0F : damage);
        if (hurt && this.isAlive() && this.hasSpikes() && !this.isShaking() && source.getEntity() instanceof LivingEntity foe && this.distanceTo(foe) < 10.0F) {
            this.shake = 20 + this.random.nextInt(60);
            this.mark(ACTIVE, true);
        }
        return hurt;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Com espinhos, a água debaixo dos pés congela. */
    private void skate(ServerLevel level) {
        if (!this.hasSpikes() || !this.onGround()) return;
        BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(this.blockPosition().offset(-2, -1, -2), this.blockPosition().offset(2, -1, 2))) {
            if (!level.isEmptyBlock(pos.above()) || !level.getBlockState(pos).is(Blocks.WATER) || !level.getFluidState(pos).isSource()) continue;
            level.setBlockAndUpdate(pos, ice);
            level.scheduleTick(pos.immutable(), Blocks.FROSTED_ICE, 60 + this.random.nextInt(60));
        }
    }

    // ---------------------------------------------------------------- na mão

    /** O elmo faz dele um dos seus: aceita carne de porco. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!leads(player) || !stack.is(Items.PORKCHOP) && !stack.is(Items.COOKED_PORKCHOP) || !this.isBaby() && !this.canCourt() && this.getHealth() >= this.getMaxHealth()) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel level) {
            boolean hungry = this.getHealth() < this.getMaxHealth();
            this.munch(player, stack, 6.0F);
            if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
            else if (!hungry) this.fallInLove(level);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean pairsWith(IceMount other) {
        return other instanceof Froststalker;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.wait > 0) this.wait--;
        if (this.tickCount % 200 == 0) this.weather(level);
        this.skate(level);
        if (this.isShaking()) this.shed(level);
        this.posture();
        this.follow(level);
        LivingEntity target = this.getTarget();
        if (target != null && (!huntable(target) || leads(target))) this.setTarget(target = null);
        if (this.dread(level)) return;
        if (target != null && !this.isShaking()) this.hunt(level, target);
        else {
            this.circle = this.leaps = 0;
            this.mark(FLAG, false);
        }
    }

    /** Alterna entre andar sobre duas patas e sobre quatro. */
    private void posture() {
        if (this.stand > 0) this.stand--;
        else if (this.stand < 0) this.stand++;
        if (this.stand <= 0 && this.isStanding()) {
            this.stand = -200 - this.random.nextInt(400);
            this.mark(SIDE, false);
        } else if (this.stand == 0 && this.navigation.isInProgress()) {
            this.stand = 200 + this.random.nextInt(600);
            this.mark(SIDE, true);
        }
        double speed = this.isShaking() ? SHAKING : this.isStanding() ? BIPED : QUAD;
        if (this.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() != speed) this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
    }

    // ---------------------------------------------------------------- o bando

    public @Nullable LivingEntity leader() {
        return this.leader;
    }

    private void follow(ServerLevel level) {
        if (this.leader != null && (!this.leader.isAlive() || this.leader.level() != level || this.leader instanceof Player && !leads(this.leader) || this.distanceToSqr(this.leader) > SCENT * SCENT * 4.0)) this.leader = null;
        if (--this.gather <= 0) {
            this.gather = 100 + this.random.nextInt(40);
            this.seekLeader(level);
        }
        if (this.leader == null) return;
        // o que o chefe caça, o bando caça
        LivingEntity prey = this.leader instanceof Froststalker other ? other.getTarget() : this.leader.getLastHurtMob() != null && this.leader.tickCount - this.leader.getLastHurtMobTimestamp() < 200 ? this.leader.getLastHurtMob() : this.leader.getLastHurtByMob();
        if (this.getTarget() == null && prey != null && prey != this && huntable(prey) && !this.isAlliedTo(prey)) this.setTarget(prey);
        if (this.getTarget() == null && !this.isInLove() && this.distanceToSqr(this.leader) > 64.0 && this.tickCount % 10 == 0) this.navigation.moveTo(this.leader, 1.2);
    }

    /** O jogador de elmo manda; sem ele, manda o mais velho do bando que ainda tem lugar. */
    private void seekLeader(ServerLevel level) {
        Player chief = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), SCENT, other -> other instanceof LivingEntity living && leads(living));
        if (chief != null) {
            this.leader = chief;
            return;
        }
        if (this.leader != null) return;
        List<Froststalker> others = level.getEntitiesOfClass(Froststalker.class, this.getBoundingBox().inflate(SCENT, 10.0, SCENT), other -> other != this && other.isAlive());
        if (others.stream().anyMatch(other -> other.leader == this)) return;
        this.leader = others.stream().filter(other -> other.leader == null || other.leader instanceof Player).filter(other -> others.stream().filter(mate -> mate.leader == other).count() < PACK - 1)
                .filter(other -> other.getId() < this.getId()).min(Comparator.comparingInt(Entity::getId)).orElse(null);
    }

    // ---------------------------------------------------------------- o fogo

    private boolean dread(ServerLevel level) {
        if (--this.scare <= 0) {
            this.scare = 20 + this.random.nextInt(10);
            this.fire = Liquid.closest(this, (int) DREAD, 4, pos -> level.getBlockState(pos).is(blocks("froststalker_fears")));
            if (this.fire != null) {
                Vec3 away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(this, 16, 7, Vec3.atCenterOf(this.fire));
                if (away != null && away.distanceToSqr(Vec3.atCenterOf(this.fire)) > this.distanceToSqr(Vec3.atCenterOf(this.fire))) this.navigation.moveTo(away.x, away.y, away.z, 1.4);
            }
        }
        return this.fire != null;
    }

    /** O fogo de que ele foge agora. */
    public boolean isScared() {
        return this.fire != null;
    }

    // ---------------------------------------------------------------- a caça

    private void hunt(ServerLevel level, LivingEntity target) {
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        float reach = this.reach();
        if (this.marked(FLAG)) {
            // no ar, com as garras na frente
            if (this.touches(target, 0.4)) {
                if (this.wound(level, target, (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE))) this.fling(target, 0.4, 0.2);
                this.pounceEnds();
            } else if (this.onGround() && ++this.leaps > 4) this.pounceEnds();
            return;
        }
        if (reach < 1.1F && this.idle() && this.wait == 0 && this.hasLineOfSight(target)) {
            this.animate(switch (this.random.nextInt(this.isStanding() ? 4 : 2)) {
                case 0 -> MowzAnim.FROSTSTALKER_BITE;
                case 1 -> MowzAnim.FROSTSTALKER_SHOVE;
                case 2 -> MowzAnim.FROSTSTALKER_SLASH_L;
                default -> MowzAnim.FROSTSTALKER_SLASH_R;
            });
            return;
        }
        if (this.circle > 0) {
            this.rounds(target, reach);
            return;
        }
        if (this.wait == 0 && reach > 2.0F && reach < 9.0F && this.onGround() && this.leaps == 0 && this.random.nextInt(10) == 0 && this.hasLineOfSight(target)) {
            this.pounce(target);
            return;
        }
        if (--this.path > 0) return;
        this.path = 6;
        this.navigation.moveTo(target, 1.3);
    }

    private void pounce(LivingEntity target) {
        Vec3 way = target.position().subtract(this.position()).horizontal();
        if (way.lengthSqr() < 0.01) return;
        this.face(target, 180.0F);
        this.navigation.stop();
        way = way.normalize().scale(0.9);
        this.setDeltaMovement(way.x, 0.6, way.z);
        this.needsSync = true;
        this.leaps = 1;
        this.mark(FLAG, true);
    }

    private void pounceEnds() {
        this.mark(FLAG, false);
        this.leaps = 0;
        this.back();
    }

    /** Depois de cada bote, volta a rodear. */
    private void back() {
        this.circle = 40 + this.random.nextInt(40);
        this.turnWay = this.random.nextBoolean() ? 1 : -1;
        this.wait = 10;
    }

    private void rounds(LivingEntity target, float reach) {
        if (--this.circle % 5 != 0) return;
        double angle = Math.atan2(this.getZ() - target.getZ(), this.getX() - target.getX()) + this.turnWay * 0.9, out = 3.0 + (this.getId() % 5);
        if (this.horizontalCollision) this.turnWay = -this.turnWay;
        this.navigation.moveTo(target.getX() + Math.cos(angle) * out, target.getY(), target.getZ() + Math.sin(angle) * out, reach < 4.0F ? 1.5 : 1.2);
    }

    /** Bate correndo. */
    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        int hit = switch (anim) {
            case FROSTSTALKER_BITE -> 5;
            case FROSTSTALKER_SHOVE -> 8;
            case FROSTSTALKER_SLASH_L, FROSTSTALKER_SLASH_R -> 7;
            default -> 0;
        };
        LivingEntity target = this.getTarget();
        if (tick != hit || target == null || this.reach() > 1.6F || !this.hasLineOfSight(target)) return;
        this.strike(level, target, 1.0F, anim == MowzAnim.FROSTSTALKER_SHOVE ? 1.0F : 0.3F, 0.0F);
        if (this.hasSpikes()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), target.getX(), target.getY(0.5), target.getZ(), 6, 0.2, 0.2, 0.2, 0.0);
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        if (anim != MowzAnim.FROSTSTALKER_SPEAK) this.back();
    }

    @Override
    public void playAmbientSound() {
        super.playAmbientSound();
        if (this.idle() && !this.level().isClientSide()) this.animate(MowzAnim.FROSTSTALKER_SPEAK);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.HOVER, this.isStanding(), 1.0F, 5.0F);
        this.leans.toward(Lean.TACKLE, this.marked(FLAG), 1.0F, 5.0F);
        this.leans.toward(Lean.ANGRY, this.isShaking(), 1.0F, 5.0F);
        this.turnBefore = this.turn;
        float spin = net.minecraft.util.Mth.wrapDegrees(this.yRotO - this.getYRot());
        float wanted = this.isStanding() && Math.abs(spin) > 1.0F ? Math.signum(spin) * 60.0F : 0.0F;
        this.turn = Nudge.to(this.turn, wanted, wanted == 0.0F ? 10.0F : 5.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.gear = this.hasSpikes();
        look.alex.roll = net.minecraft.util.Mth.lerp(partialTick, this.turnBefore, this.turn);
    }

    @Override
    protected @Nullable String lootName() {
        return this.hasSpikes() ? "froststalker_spikes" : null;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Spiked", this.hasSpikes());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.grow(input.getBooleanOr("Spiked", true));
    }
}
