package net.mysticalcreatures.entity.ice;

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
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** A fera: um lobo morto que persegue, salta e morde. */
public class DreadBeast extends Dread {
    public DreadBeast(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.35F));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        this.roam(5, 1.0);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(2));
        this.resize(0.85F + this.random.nextFloat() * 0.5F);
        return data;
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
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.STRAY_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HORSE_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_HORSE_DEATH;
    }
}
