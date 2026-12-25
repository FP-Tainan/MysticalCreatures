package net.mysticalcreatures.entity.sea;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * O maka maka tem três vidas numa só: enterrado, só as antenas aparecem; quando algo passa perto ele se ergue e dá o bote sem sair do
 * buraco; e quando apanha demais larga o buraco e sai nadando atrás de quem bateu. Saciado, ou sem ninguém por perto, enterra-se de novo.
 */
public final class MakaMaka extends SeaCreature {
    public enum Shape { STANDING, BURIED, SWIMMING }

    private static final int BURIED = OWN, SWIMMING = OWN << 1;
    private static final EntityDimensions LOW = EntityDimensions.scalable(0.8F, 0.3F), TALL = EntityDimensions.scalable(0.8F, 2.2F), LONG = EntityDimensions.scalable(1.1F, 0.9F);
    private static final double WAKES = 3.5, REACH = 1.9;
    /** Abaixo disto ele larga o buraco. */
    private static final float ENOUGH = 40.0F;
    private static final int PATIENCE = 160;
    private int rest, quiet;

    public MakaMaka(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    public Shape shape() {
        return this.marked(BURIED) ? Shape.BURIED : this.marked(SWIMMING) ? Shape.SWIMMING : Shape.STANDING;
    }

    void become(Shape shape) {
        this.mark(BURIED, shape == Shape.BURIED);
        this.mark(SWIMMING, shape == Shape.SWIMMING);
        this.quiet = 0;
        this.refreshDimensions();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Hunt(1.2, 22) {
            @Override
            public boolean canUse() {
                return MakaMaka.this.shape() == Shape.SWIMMING && super.canUse();
            }
        });
        this.goalSelector.addGoal(2, new RandomSwimmingGoal(this, 0.8, 20) {
            @Override
            public boolean canUse() {
                return MakaMaka.this.shape() == Shape.SWIMMING && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, this.huntsPlayers(10));
        this.targetSelector.addGoal(3, this.preys(REEF_PREY, 40));
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return switch (this.shape()) {
            case BURIED -> LOW;
            case SWIMMING -> LONG;
            default -> TALL;
        };
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (this.level().isClientSide()) this.refreshDimensions();
    }

    @Override
    protected boolean livesOnTheFloor() {
        return true;
    }

    /** O fundo em que ele consegue cavar. */
    private boolean digs(BlockPos floor) {
        BlockState state = this.level().getBlockState(floor);
        return state.is(BlockTags.SAND) || state.is(BlockTags.DIRT) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.MUD);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.become(this.digs(this.blockPosition().below()) ? Shape.BURIED : Shape.SWIMMING);
        return data;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Shape", this.shape().ordinal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.become(Shape.values()[Math.floorMod(input.getIntOr("Shape", 0), 3)]);
    }

    // ---------------------------------------------------------------- as três formas

    /** Preso no buraco, não vai a lugar nenhum; só assenta. */
    @Override
    public void travel(Vec3 input) {
        if (this.shape() == Shape.SWIMMING) {
            super.travel(input);
            return;
        }
        this.move(MoverType.SELF, new Vec3(0.0, -0.08, 0.0));
        this.setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public boolean isPushable() {
        return this.shape() == Shape.SWIMMING && super.isPushable();
    }

    @Override
    protected boolean flops() {
        return this.shape() == Shape.SWIMMING;
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.MAKA_ATTACK;
    }

    @Override
    protected double biteReach() {
        return this.shape() == Shape.STANDING ? REACH : 0.5;
    }

    @Override
    protected int biteTick() {
        return 6;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (this.rest > 0) this.rest--;
        this.quiet = target == null || this.distanceTo(target) > 12.0F ? this.quiet + 1 : 0;
        switch (this.shape()) {
            case BURIED -> {
                if (target != null && this.distanceTo(target) < WAKES) this.rise(level);
            }
            case STANDING -> {
                if (this.getHealth() <= ENOUGH) this.breakOut(level);
                else if (this.quiet > PATIENCE && this.idle()) this.burrow(level);
                else if (target != null && this.idle()) {
                    this.face(target, 30.0F);
                    if (this.rest <= 0 && this.touches(target, REACH)) {
                        this.rest = 22;
                        this.doHurtTarget(level, target);
                    }
                }
            }
            case SWIMMING -> {
                // sem ninguém para caçar, procura o fundo e se enterra
                if (this.quiet <= PATIENCE || !this.isInWater()) return;
                BlockPos below = this.blockPosition().below();
                if (this.digs(below) && this.getY() - this.blockPosition().getY() < 0.3) this.burrow(level);
                else {
                    this.navigation.stop();
                    this.moveControl.setWantedPosition(this.getX(), this.getY() - 3.0, this.getZ(), 0.8);
                }
            }
        }
    }

    private void gravel(ServerLevel level, int grains) {
        BlockState floor = this.level().getBlockState(this.blockPosition().below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor.isAir() ? Blocks.GRAVEL.defaultBlockState() : floor), this.getX(), this.getY() + 0.2, this.getZ(), grains, 0.5, 0.2, 0.5, 0.15);
        this.playSound(SoundEvents.GRAVEL.breakSound().orElseThrow().value(), 1.0F, 0.8F);
    }

    private void rise(ServerLevel level) {
        this.become(Shape.STANDING);
        this.animate(MowzAnim.MAKA_SPAWN);
        this.rest = 15;
        this.gravel(level, 40);
    }

    private void breakOut(ServerLevel level) {
        this.gravel(level, 90);
        this.become(Shape.SWIMMING);
        this.setDeltaMovement(0.0, 0.45, 0.0);
    }

    private void burrow(ServerLevel level) {
        this.navigation.stop();
        this.become(Shape.BURIED);
        this.setTarget(null);
        this.gravel(level, 40);
        this.heal(this.getMaxHealth());
    }

    /** Pisado, ergue-se na hora. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive() && this.shape() == Shape.BURIED && !this.isNoAi()) this.rise(level);
        return hurt;
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) {
        this.quiet = PATIENCE;
        return super.killedEntity(level, victim, source);
    }

    // ---------------------------------------------------------------- desenho e voz

    @Override
    protected String pose() {
        return this.shape() == Shape.SWIMMING ? super.pose() : "idle";
    }

    @Override
    protected boolean tilts() {
        return this.shape() == Shape.SWIMMING;
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.form = this.shape().ordinal();
    }

    /** Enterrado, nem um pio. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.shape() == Shape.BURIED ? null : SoundEvents.SILVERFISH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SILVERFISH_DEATH;
    }
}
