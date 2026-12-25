package net.mysticalcreatures.entity.rift;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.small.SmallCreature;

/** Os espíritos que o enderman das almas solta ao morrer: voam, mordem de leve e a água os desfaz. */
public final class Spirit extends SmallCreature {
    private int rest;

    public Spirit(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    protected String pose() {
        return "fly";
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        LivingEntity target = this.getTarget();
        if (target == null) {
            this.roam(0.12, 0.08, 10.0F, 1.0, 4.0);
            return;
        }
        this.glide(target.position().add(0.0, target.getBbHeight() * 0.6, 0.0), 0.28, 0.1, 15.0F);
        if (this.rest > 0 || !this.touches(target, 0.3) || !this.hasLineOfSight(target)) return;
        this.rest = 20;
        this.landHit(level, target);
        // recua para morder de novo
        this.setDeltaMovement(this.getDeltaMovement().scale(-0.6).add(0.0, 0.15, 0.0));
    }

    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PHANTOM_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PHANTOM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PHANTOM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 1.5F;
    }
}
