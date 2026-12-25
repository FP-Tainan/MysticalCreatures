package net.mysticalcreatures.entity.sea;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O reaverfish alfa: perto dele os reaverfish saram, batem mais e apanham menos, e caçam o que ele caça. */
public final class AlphaReaverfish extends Leviathan {
    private static final double PACK = 30.0;

    public AlphaReaverfish(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** A matilha dele não é comida. */
    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Reaverfish || super.considersEntityAsAlly(other);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof Reaverfish) && super.canAttack(target);
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.ALPHA_ATTACK;
    }

    @Override
    protected int biteTick() {
        return 4;
    }

    @Override
    protected MowzAnim roarAnim() {
        return MowzAnim.ALPHA_ROAR;
    }

    @Override
    protected void roars(boolean near) {
        this.roar("alpha_reaverfish_roar", near ? 3.0F : 5.0F, 1.0F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 40 != 0) return;
        LivingEntity target = this.getTarget();
        for (Reaverfish follower : level.getEntitiesOfClass(Reaverfish.class, this.getBoundingBox().inflate(PACK), LivingEntity::isAlive)) {
            follower.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0), this);
            follower.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 0), this);
            follower.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 0), this);
            if (target != null && target.isInWater() && follower.getTarget() == null) follower.setTarget(target);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ELDER_GUARDIAN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ELDER_GUARDIAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ELDER_GUARDIAN_DEATH;
    }
}
