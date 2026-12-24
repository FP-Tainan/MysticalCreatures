package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O troll: bate de perto, abre buracos com os dois punhos quando não alcança quem procura e, de longe, arranca o chão e
 * arremessa. O sol o vira pedra, que só picareta fere. Às vezes um goblin vem montado e escolhe os alvos dele.
 */
public class Trollager extends PrimCreature {
    /** Os gestos do original, pelo número: parado (e a pancada se armando), erguendo e lançando o bloco, a martelada em três tempos e a pancada em dois. */
    public static final int IDLE = 0, LIFT = 1, TOSS = 2, RAISE = 3, SMASH = 4, SMASH_END = 5, SWING = 6, SWING_END = 7;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Trollager.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STONE = SynchedEntityData.defineId(Trollager.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(Trollager.class, EntityDataSerializers.BLOCK_STATE);
    private static final ResourceKey<LootTable> STONE_LOOT = ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/trollager_stone"));
    /** Ticks que o creeper de apoio ainda o segura longe da pedra. */
    private int supported;
    /** No cliente: há quantos ticks este gesto começou. */
    private int stateTicks;

    public Trollager(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, IDLE);
        builder.define(STONE, false);
        builder.define(BLOCK, Blocks.DIRT.defaultBlockState());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(3, new Attacks(this));
        this.goalSelector.addGoal(4, new RandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
        // sente o jogador a 40 blocos, mesmo atrás de parede
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, false, false));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    public int state() {
        return this.entityData.get(STATE);
    }

    void setState(int state) {
        this.entityData.set(STATE, state);
    }

    public boolean isStone() {
        return this.entityData.get(STONE);
    }

    public void setStone(boolean stone) {
        if (stone == this.isStone()) return;
        this.entityData.set(STONE, stone);
        if (!stone) return;
        this.setTarget(null);
        this.getNavigation().stop();
        this.setState(IDLE);
        this.ejectPassengers();
    }

    /** O bloco que ele arranca: o primeiro inteiro debaixo dos pés. */
    public BlockState grabbed() {
        return this.entityData.get(BLOCK);
    }

    /** O goblin montado só aponta o alvo: quem anda e bate é o troll. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    /** O creeper de apoio por perto não deixa o sol petrificá-lo. */
    void support() {
        this.supported = 100;
        this.setStone(false);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        if (this.random.nextInt(20) == 0) {
            Creature goblin = Kind.byId("primitive_goblin").type().create(level.getLevel(), EntitySpawnReason.JOCKEY);
            if (goblin != null) {
                goblin.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
                goblin.finalizeSpawn(level, difficulty, reason, null);
                goblin.startRiding(this, false, false);
            }
        }
        return data;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.stateTicks++;
            return;
        }
        if (this.supported > 0) this.supported--;
        if (this.isStone()) return;
        if (this.getFirstPassenger() instanceof Mob rider) {
            if (rider.getTarget() != null) this.setTarget(rider.getTarget());
            if (this.horizontalCollision && this.onGround()) this.jumpFromGround();
        }
        if (this.state() != LIFT && this.state() != TOSS && this.tickCount % 5 == 0) this.lookForBlock();
    }

    private void lookForBlock() {
        BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
        for (int i = 1; i < 64; i++) {
            pos.move(0, -1, 0);
            BlockState state = this.level().getBlockState(pos);
            if (!state.isCollisionShapeFullBlock(this.level(), pos)) continue;
            if (state != this.grabbed()) this.entityData.set(BLOCK, state);
            return;
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (STATE.equals(accessor)) this.stateTicks = 0;
    }

    @Override
    public void aiStep() {
        if (this.level() instanceof ServerLevel level && !this.isNoAi()) {
            boolean sun = level.isBrightOutside() && this.supported <= 0 && level.canSeeSky(BlockPos.containing(this.getX(), this.getEyeY(), this.getZ()));
            this.setStone(sun && this.getItemBySlot(EquipmentSlot.HEAD).isEmpty());
        }
        super.aiStep();
    }

    // ---------------------------------------------------------------- de pedra

    @Override
    protected boolean isImmobile() {
        return this.isStone() || super.isImmobile();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return this.isStone() && this.isAlive();
    }

    @Override
    public boolean isPushable() {
        return !this.isStone() && super.isPushable();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // na mão, só o que quebra pedra o fere
        if (this.isStone() && source.isDirect() && source.getDirectEntity() instanceof LivingEntity attacker
                && !attacker.getMainHandItem().isCorrectToolForDrops(Blocks.STONE.defaultBlockState())) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        if (this.isStone()) this.dropFromLootTable(level, source, playerKilled, STONE_LOOT);
        else super.dropFromLootTable(level, source, playerKilled);
    }

    // ---------------------------------------------------------------- golpes

    /** Do alto dele, quatro blocos acima dos olhos, nada no caminho até o alvo: dá para arremessar. */
    private boolean clearThrow(LivingEntity target) {
        Vec3 from = new Vec3(this.getX(), this.getEyeY() + 3.0, this.getZ());
        return this.level().clip(new ClipContext(from, target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private void roar() {
        this.cry(primSound("troll_attack"), 1.0F, ((this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F) * 0.8F);
    }

    void toss(ServerLevel level, LivingEntity target) {
        ThrownGround block = new ThrownGround(level, this, this.grabbed());
        block.setPos(this.getX(), this.getY() + 4.0, this.getZ());
        block.setDeltaMovement(lob(block.position(), target));
        level.addFreshEntity(block);
        this.roar();
    }

    void smash(ServerLevel level) {
        Vec3 aim = this.getLookControl().getWantedPosition();
        Vec3 way = aim == null ? Vec3.directionFromRotation(0.0F, this.getYRot()).scale(2.0) : new Vec3(aim.x - this.getX(), 0.0, aim.z - this.getZ()).normalize().scale(2.0);
        // quebra blocos só com a regra dos estragos das criaturas ligada
        level.explode(this, this.getX() + way.x, this.getEyeY(), this.getZ() + way.z, 3.0F, false, Level.ExplosionInteraction.MOB);
        level.sendParticles(ParticleTypes.EXPLOSION, this.getX() + way.x, this.getY() + 0.5, this.getZ() + way.z, 10, 1.0, 0.3, 1.0, 0.0);
        this.roar();
    }

    void swing(ServerLevel level, LivingEntity target) {
        double reach = this.getBbWidth() * 2.0 * this.getBbWidth() * 2.0 + target.getBbWidth() + 4.0;
        if (this.distanceToSqr(target) <= reach && this.getSensing().hasLineOfSight(target)) this.landHit(level, target);
        this.roar();
    }

    /** O EntityAITrollagerAttacks: persegue e, a cada fim de gesto, escolhe entre a pancada, a martelada e o arremesso. */
    private static final class Attacks extends Goal {
        private final Trollager troll;
        private int windup, rest;
        private boolean attacking;

        Attacks(Trollager troll) {
            this.troll = troll;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return huntable(this.troll.getTarget()) && !this.troll.isStone();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.windup = this.rest = -1;
            this.attacking = false;
        }

        @Override
        public void stop() {
            this.troll.setState(IDLE);
            this.start();
        }

        @Override
        public void tick() {
            LivingEntity target = this.troll.getTarget();
            if (target == null || !(this.troll.level() instanceof ServerLevel level)) return;
            if (this.attacking && this.windup > 0 && --this.windup == 0) {
                switch (this.troll.state()) {
                    case RAISE -> {
                        this.troll.smash(level);
                        this.next(SMASH, 20);
                    }
                    case IDLE -> {
                        this.troll.swing(level, target);
                        this.next(SWING, 7);
                    }
                    default -> {
                        this.troll.toss(level, target);
                        this.next(TOSS, 20);
                    }
                }
            } else if (this.rest > 0 && --this.rest == 0) {
                switch (this.troll.state()) {
                    case SMASH -> this.next(SMASH_END, 10);
                    case SWING -> this.next(SWING_END, 7);
                    default -> this.attacking = false;
                }
            }
            if (!this.attacking) this.choose(target);
            if (this.troll.tickCount % 5 == 0) this.troll.getNavigation().moveTo(target, 1.25);
            this.troll.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }

        private void next(int state, int ticks) {
            this.troll.setState(state);
            this.rest = ticks;
        }

        private void choose(LivingEntity target) {
            boolean sees = this.troll.getSensing().hasLineOfSight(target), clear = this.troll.clearThrow(target), ridden = this.troll.isVehicle();
            if (sees && this.troll.distanceToSqr(target) <= 39.0625) this.begin(IDLE, 10);
            // montado, só bate
            else if (!ridden && (!sees || !clear || this.troll.random.nextInt(4) == 0)) this.begin(RAISE, 40);
            else if (!ridden) this.begin(LIFT, 30);
            else this.troll.setState(IDLE);
        }

        private void begin(int state, int ticks) {
            this.troll.setState(state);
            this.windup = ticks;
            this.attacking = true;
        }
    }

    // ---------------------------------------------------------------- sons, gravação e desenho

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isStone() ? null : primSound("troll_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return this.isStone() ? SoundEvents.STONE.hitSound().orElseThrow().value() : primSound("troll_hit");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return primSound("troll_death");
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.IRON_GOLEM_STEP, 0.15F, 1.0F);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Stone", this.isStone());
        output.store("GroundBlock", BlockState.CODEC, this.grabbed());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(STONE, input.getBooleanOr("Stone", false));
        this.entityData.set(BLOCK, input.read("GroundBlock", BlockState.CODEC).orElse(Blocks.DIRT.defaultBlockState()));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        if (this.isStone()) look.texture = "prim/troll_stoned";
        look.state = this.isStone() ? IDLE : this.state();
        look.progress = this.isStone() ? 0.0F : Math.min(1.0F, (this.stateTicks + partialTick) * 0.01F);
        look.bright = false;
        look.standing = this.isStone();
        if (look.state == LIFT) look.block = this.grabbed();
    }
}
