package net.mysticalcreatures.entity.ice;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** O rastejador: a aranha do pavor, de casca dura, que sobe pela parede. */
public class DreadScuttler extends Dread {
    private static final int CLIMBING = OWN;

    public DreadScuttler(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        this.roam(5, 1.0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.resize(0.5F + this.random.nextFloat() * 1.15F);
        return data;
    }

    @Override
    protected void tickBody() {
        if (!this.level().isClientSide()) this.mark(CLIMBING, this.horizontalCollision && !this.isRising());
    }

    @Override
    public boolean onClimbable() {
        return this.marked(CLIMBING);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speed) {
        if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, speed);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.idle()) this.animate(MowzAnim.DREAD_BITE);
        return true;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        LivingEntity target = this.getTarget();
        if (anim != MowzAnim.DREAD_BITE || tick != 6 || target == null || this.isDeadOrDying()) return;
        double reach = 2.0 + this.getBbWidth();
        if (this.distanceToSqr(target) < reach * reach) this.bite(level, target, 1.0F);
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.7F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SPIDER_STEP, 0.25F, 0.7F);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }
}
