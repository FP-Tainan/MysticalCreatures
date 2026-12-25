package net.mysticalcreatures.entity.sea;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O octus, polvinho que brilha: revida enquanto está inteiro e foge quando a coisa aperta. */
public final class Octus extends BucketFish {
    public Octus(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    private boolean isWeak() {
        return this.getHealth() <= this.getMaxHealth() * 0.5F;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new PanicGoal(this, 1.6) {
            @Override
            protected boolean shouldPanic() {
                return Octus.this.isWeak() && super.shouldPanic();
            }
        });
        this.goalSelector.addGoal(1, new Hunt(1.2, 25));
        this.goalSelector.addGoal(2, new School());
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 0.8, 30));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.isWeak() && this.getTarget() != null) this.setTarget(null);
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.OCTUS_ATTACK;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isInWater() && source.getEntity() instanceof LivingEntity) level.sendParticles(ParticleTypes.GLOW_SQUID_INK, this.getX(), this.getY(0.5), this.getZ(), 12, 0.3, 0.3, 0.3, 0.05);
        return hurt;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SQUID_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SQUID_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SQUID_DEATH;
    }
}
