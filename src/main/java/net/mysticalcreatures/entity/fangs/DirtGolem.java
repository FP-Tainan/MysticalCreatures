package net.mysticalcreatures.entity.fangs;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O golem de terra e o de gelo. Nasce amontoado e acorda com um jogador por perto. De pé, os golpes só descascam o corpo:
 * quando ele acaba, o golem cai e aí sim pode ser ferido, até se levantar inteiro de novo. A mão esquerda ele arremessa e
 * refaz puxando blocos do chão.
 */
public class DirtGolem extends Brute {
    public static final int STANDING = 0, FALLING = 1, DOWN = 2, RISING = 3, SLEEPING = 4, WAKING = 5;
    public static final int FALL_TICKS = 20, DOWN_TICKS = 100, RISE_TICKS = 30, WAKE_TICKS = 70, THROW = 30, THROW_HIT = 21, THROW_COOLDOWN = 100;
    public static final float BODY = 40.0F;
    static final double THROW_RANGE = 14.0, WAKE_RANGE = 8.0;
    /** Quantos blocos refazem a mão. */
    public static final int HAND_BLOCKS = 5;
    private static final Set<Block> EARTH = Set.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.PODZOL, Blocks.MYCELIUM);
    private static final Set<Block> ICE = Set.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK);
    private static final Item[] FISH = {Items.COD, Items.SALMON, Items.PUFFERFISH};
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(DirtGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HAND = SynchedEntityData.defineId(DirtGolem.class, EntityDataSerializers.FLOAT);
    /** Os peixes presos no gelo: dois bits cada (0 = vazio). */
    private static final EntityDataAccessor<Integer> CATCH = SynchedEntityData.defineId(DirtGolem.class, EntityDataSerializers.INT);
    private float body = BODY;
    private int throwCooldown, regrowTimer, blocksSent, blocksArrived;
    private @Nullable LivingEntity aim;

    public DirtGolem(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    public boolean isIce() {
        return kind().fang == Kind.Fang.ICE_GOLEM;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, STANDING);
        builder.define(HAND, 1.0F);
        builder.define(CATCH, 0);
    }

    public int golemState() {
        return this.entityData.get(STATE);
    }

    private void setGolemState(int state) {
        this.entityData.set(STATE, state);
    }

    /** O que resta do corpo por fora, de 40 a 0. */
    public float bodyHealth() {
        return this.body;
    }

    /** Quanto a mão esquerda já cresceu; 1 = inteira. */
    public float handScale() {
        return this.entityData.get(HAND);
    }

    public BlockState bodyBlock() {
        return (this.isIce() ? Blocks.PACKED_ICE : Blocks.PACKED_MUD).defaultBlockState();
    }

    private SoundEvent hitSound() {
        return (this.isIce() ? SoundEvents.GLASS : SoundEvents.MUD).hitSound().orElseThrow().value();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Rest(this));
        this.goalSelector.addGoal(2, new Pursue(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Dormindo, caído ou se levantando, não faz mais nada. */
    private static final class Rest extends Goal {
        private final DirtGolem golem;

        Rest(DirtGolem golem) {
            this.golem = golem;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.golem.golemState() != STANDING;
        }

        @Override
        public void start() {
            this.golem.getNavigation().stop();
        }
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        this.setGolemState(SLEEPING);
        this.body = BODY;
        if (this.isIce()) {
            int fish = 0, count = 1 + this.random.nextInt(4);
            for (int i = 0; i < count; i++) {
                float roll = this.random.nextFloat();
                fish |= (roll < 0.45F ? 1 : roll < 0.9F ? 2 : 3) << i * 2;
            }
            this.entityData.set(CATCH, fish);
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    /** Os peixes presos no gelo. */
    public List<ItemStack> fish() {
        List<ItemStack> list = new ArrayList<>();
        for (int bits = this.entityData.get(CATCH); bits != 0; bits >>>= 2) list.add(new ItemStack(FISH[(bits & 3) - 1]));
        return list;
    }

    /** Desperta: 70 ticks se juntando. */
    public void wake() {
        if (this.golemState() != SLEEPING) return;
        this.setGolemState(WAKING);
        this.act(Action.WAKE, WAKE_TICKS);
    }

    // ---------------------------------------------------------------- briga

    @Override
    boolean canFight() {
        return this.golemState() == STANDING;
    }

    @Override
    double chaseSpeed() {
        return 1.2;
    }

    @Override
    double nearSpeed() {
        return 0.6;
    }

    @Override
    int hitTick() {
        return 24;
    }

    @Override
    int swingTicks() {
        return 30;
    }

    @Override
    double hitReach() {
        return 6.0;
    }

    @Override
    protected float turnRate() {
        return 0.15F;
    }

    @Override
    void cool() {
        if (this.throwCooldown > 0) this.throwCooldown--;
    }

    @Override
    Action swingAction() {
        // o de gelo, uma vez em três, dá um gancho que joga para cima
        return this.isIce() && this.random.nextInt(3) == 0 ? Action.UPPERCUT : Action.ATTACK;
    }

    @Override
    void onLanded(ServerLevel level, LivingEntity target, Action action) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, this.bodyBlock()), target.getX(), target.getY(0.5), target.getZ(), 24, 0.3, 0.35, 0.3, 0.18);
        if (action == Action.UPPERCUT) {
            float yaw = this.getYRot() * Mth.DEG_TO_RAD;
            target.knockback(0.5, Mth.sin(yaw), -Mth.cos(yaw), this.damageSources().mobAttack(this), 0.0F);
            target.setDeltaMovement(target.getDeltaMovement().x, 1.3, target.getDeltaMovement().z);
            target.syncVelocity = true;
        }
        if (this.isIce()) FangEffects.chill(target);
    }

    @Override
    boolean special(LivingEntity target, double distance, boolean sees, int stuck) {
        if (distance <= REACH || distance > THROW_RANGE || !sees || this.throwCooldown > 0 || this.handScale() < 1.0F) return false;
        this.hurl(target);
        return true;
    }

    /** Arremessa a própria mão. */
    public void hurl(LivingEntity target) {
        this.throwCooldown = THROW_COOLDOWN;
        this.aim = target;
        this.act(Action.THROW, THROW);
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        switch (action) {
            case THROW -> {
                if (tick != THROW_HIT) return;
                if (this.aim != null && this.aim.isAlive()) level.addFreshEntity(FlungBlock.thrown(this, this.bodyBlock(), this.aim));
                this.aim = null;
                this.entityData.set(HAND, 0.0F);
                this.regrowTimer = this.blocksSent = this.blocksArrived = 0;
            }
            case WAKE -> this.tickWake(level, tick);
            default -> super.onAct(level, action, tick);
        }
    }

    private void tickWake(ServerLevel level, int tick) {
        switch (tick) {
            case 2 -> this.playSound(SoundEvents.WARDEN_DIG, 1.8F, 0.55F);
            case 14, 28 -> this.playSound(SoundEvents.GRAVEL.breakSound().orElseThrow().value(), 1.2F, 0.6F + this.random.nextFloat() * 0.1F);
            case 42 -> this.playSound(SoundEvents.WARDEN_DIG, 1.6F, 0.9F);
            case 56 -> this.playSound(this.hitSound(), 1.6F, 0.55F);
            default -> { }
        }
        if (tick % 4 != 0) return;
        float progress = Math.min(1.0F, tick / (float) WAKE_TICKS);
        BlockParticleOption crumbs = new BlockParticleOption(ParticleTypes.BLOCK, this.bodyBlock());
        double radius = 0.4 + progress * 1.4;
        for (int i = 0, count = 3 + (int) (progress * 12.0F); i < count; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0, r = this.random.nextDouble() * radius;
            level.sendParticles(crumbs, this.getX() + Math.cos(angle) * r, this.getY() + 0.1 + progress * 0.6, this.getZ() + Math.sin(angle) * r, 1, 0.04, 0.02, 0.04,
                    0.12 + this.random.nextDouble() * 0.28 * (0.5 + progress));
        }
    }

    @Override
    protected void onActEnd(ServerLevel level, Action action) {
        switch (action) {
            case WAKE -> this.setGolemState(STANDING);
            case FALL -> {
                this.setGolemState(DOWN);
                this.act(Action.DOWN, DOWN_TICKS);
            }
            case DOWN -> {
                this.setGolemState(RISING);
                this.act(Action.RISE, RISE_TICKS);
            }
            case RISE -> {
                this.body = BODY;
                this.setGolemState(STANDING);
            }
            default -> { }
        }
    }

    @Override
    protected void tickMind(ServerLevel level) {
        int state = this.golemState();
        if (state != STANDING) {
            this.getNavigation().stop();
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
        }
        if (state == SLEEPING) {
            Player near = this.nearestPrey(WAKE_RANGE);
            if (near != null) {
                this.setTarget(near);
                this.wake();
            }
        } else if (state != STANDING && !this.acting()) {
            // voltou do disco no meio de uma fase
            this.setGolemState(STANDING);
            this.body = Math.max(this.body, 1.0F);
        }
        if (state == STANDING && this.body <= 0.0F) {
            this.stopAct();
            this.setGolemState(FALLING);
            this.act(Action.FALL, FALL_TICKS);
        }
        if (this.handScale() < 1.0F && this.blocksSent < HAND_BLOCKS && ++this.regrowTimer >= 20) {
            this.regrowTimer = 0;
            if (this.pullBlock(level)) this.blocksSent++;
        }
    }

    /** Arranca um bloco do chão em volta para refazer a mão; sem {@code mob_griefing}, o bloco fica onde está. */
    private boolean pullBlock(ServerLevel level) {
        BlockPos center = this.blockPosition();
        List<BlockPos> found = new ArrayList<>();
        Set<Block> food = this.isIce() ? ICE : EARTH;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -1, -6), center.offset(6, 2, 6))) {
            if (!pos.equals(center) && food.contains(level.getBlockState(pos).getBlock())) found.add(pos.immutable());
        }
        if (found.isEmpty()) return false;
        BlockPos chosen = found.get(this.random.nextInt(found.size()));
        BlockState state = level.getBlockState(chosen);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), chosen.getX() + 0.5, chosen.getY() + 0.5, chosen.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.1);
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) level.removeBlock(chosen, false);
        this.playSound(SoundEvents.GRAVEL.stepSound().orElseThrow().value(), 0.8F, 0.7F + this.random.nextFloat() * 0.3F);
        level.addFreshEntity(FlungBlock.pulled(this, state, chosen));
        return true;
    }

    /** Um bloco chegou à mão. */
    void receiveBlock() {
        this.blocksArrived++;
        this.entityData.set(HAND, Math.min(1.0F, this.blocksArrived / (float) HAND_BLOCKS));
        if (this.blocksArrived >= HAND_BLOCKS) this.regrowTimer = this.blocksSent = this.blocksArrived = 0;
    }

    /** O bloco se perdeu no caminho: outro sai no lugar. */
    void loseBlock() {
        this.blocksSent = Math.max(0, this.blocksSent - 1);
    }

    // ---------------------------------------------------------------- dano

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
        if (this.isInvulnerableTo(level, source)) return false;
        if (source.getDirectEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ItemTags.SHOVELS)) damage *= 2.0F;
        if (this.golemState() == DOWN) return super.hurtServer(level, source, damage);
        if (this.golemState() == SLEEPING) this.wake();
        if (this.golemState() != STANDING) return false;
        this.body = Math.max(0.0F, this.body - damage);
        this.playSound(this.hitSound(), 0.9F, 0.85F + this.random.nextFloat() * 0.3F);
        Entity attacker = source.getEntity();
        double x = attacker != null ? (this.getX() + attacker.getX()) * 0.5 : this.getX(), z = attacker != null ? (this.getZ() + attacker.getZ()) * 0.5 : this.getZ();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, this.bodyBlock()), x, this.getY(0.55), z, 14, 0.25, 0.25, 0.25, 0.08);
        if (this.getTarget() == null && attacker instanceof LivingEntity living && huntable(living)) this.setTarget(living);
        return false;
    }

    /** Nada o empurra. */
    @Override
    public void knockback(double power, double x, double z, DamageSource source, float damage, boolean comesFromEffect) {}

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level && level.getGameRules().get(GameRules.MOB_GRIEFING)) this.crumble(level);
    }

    /** Vira um monte de lama (ou de neve). */
    private void crumble(ServerLevel level) {
        BlockPos center = this.blockPosition();
        BlockState pile = (this.isIce() ? Blocks.SNOW_BLOCK : Blocks.PACKED_MUD).defaultBlockState();
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    float edge = (dx * dx + dz * dz) / 6.25F + dy * dy / 2.25F;
                    if (edge > 1.0F || this.random.nextBoolean() || edge > 0.55F && this.random.nextFloat() > 0.55F) continue;
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, pile, 3);
                }
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        for (ItemStack fish : this.fish()) this.spawnAtLocation(level, fish);
    }

    // ---------------------------------------------------------------- corpo

    @Override
    public void tick() {
        float yaw = this.getYRot(), head = this.yHeadRot, bodyYaw = this.yBodyRot;
        super.tick();
        int state = this.golemState();
        if (state == SLEEPING) {
            float snapped = Math.round(this.getYRot() / 90.0F) * 90.0F;
            this.face(snapped, snapped, snapped);
        } else if (state == DOWN) {
            this.face(yaw, head, bodyYaw);
        }
    }

    private void face(float yaw, float head, float body) {
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.yHeadRot = this.yHeadRotO = head;
        this.yBodyRot = this.yBodyRotO = body;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new Lumber(this);
    }

    /** O corpo que acompanha devagar o rumo e, parado, a cabeça. */
    private static final class Lumber extends BodyRotationControl {
        private final Mob mob;
        private double lastX, lastZ;
        private float stableHead;
        private int still;

        Lumber(Mob mob) {
            super(mob);
            this.mob = mob;
        }

        @Override
        public void clientTick() {
            double dx = this.mob.getX() - this.lastX, dz = this.mob.getZ() - this.lastZ;
            this.lastX = this.mob.getX();
            this.lastZ = this.mob.getZ();
            if (dx * dx + dz * dz > 2.5E-6 && this.mob.getTarget() == null) {
                float way = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                this.mob.yBodyRot += Mth.wrapDegrees(way - this.mob.yBodyRot) * 0.15F;
                this.stableHead = this.mob.yHeadRot;
                this.still = 0;
                return;
            }
            if (Math.abs(Mth.wrapDegrees(this.mob.yHeadRot - this.stableHead)) > 15.0F) {
                this.still = 0;
                this.stableHead = this.mob.yHeadRot;
            } else {
                this.still++;
            }
            float limit = this.still > 10 ? Math.max(1.0F - (this.still - 10) / 10.0F, 0.0F) * 60.0F : 60.0F;
            this.mob.yBodyRot = this.mob.yHeadRot + Math.clamp(Mth.wrapDegrees(this.mob.yBodyRot - this.mob.yHeadRot), -limit, limit) * 0.55F;
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("GolemState", this.golemState());
        output.putFloat("BodyHealth", this.body);
        output.putFloat("HandScale", this.handScale());
        output.putInt("FrozenFish", this.entityData.get(CATCH));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setGolemState(input.getIntOr("GolemState", STANDING));
        this.body = input.getFloatOr("BodyHealth", BODY);
        float hand = input.getFloatOr("HandScale", 1.0F);
        this.entityData.set(HAND, hand);
        this.blocksSent = this.blocksArrived = hand < 1.0F ? Math.round(hand * HAND_BLOCKS) : 0;
        this.entityData.set(CATCH, input.getIntOr("FrozenFish", 0));
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        int state = this.golemState();
        if (state == SLEEPING) look.pose = "sleep";
        look.headLook = state == STANDING;
        look.glow = state != SLEEPING;
        if (this.handScale() < 1.0F) look.bones.put("Left Hand", this.handScale());
        if (!this.isIce()) {
            look.overlay("fangs/dirt_golem_grass");
            look.biomeGrass = true;
            return;
        }
        look.alpha = 200.0F / 255.0F;
        look.overlay("fangs/ice_golem_snow");
        // cada golem prende os peixes em lugares próprios, sorteados pelo identificador dele
        List<ItemStack> fish = this.fish();
        List<Integer> bones = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7));
        java.util.Collections.shuffle(bones, new Random(this.getUUID().getLeastSignificantBits()));
        for (int i = 0; i < fish.size(); i++) look.items.put("fish" + bones.get(i), fish.get(i));
    }
}
