package net.mysticalcreatures.entity.sea;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O bathotrap, preso no fundo do mar: suga quem nada por cima até a boca. */
public final class Bathotrap extends SeaCreature {
    private static final double PULL = 10.0, FISH_PULL = 5.0, STRENGTH = 0.045, MOST = 0.3;
    private int rest;

    public Bathotrap(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {}

    @Override
    protected boolean livesOnTheFloor() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.BATHOTRAP_ATTACK;
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.BATHOTRAP_DIE;
    }

    private boolean draws(LivingEntity other) {
        if (!other.isInWater() || !other.isAlive() || other.isPassenger() || !this.hasLineOfSight(other)) return false;
        if (other instanceof Player) return huntable(other);
        return other.is(REEF_PREY) && !(other instanceof Bathotrap) && this.distanceTo(other) < FISH_PULL;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        this.setDeltaMovement(0.0, Math.min(this.getDeltaMovement().y, 0.0), 0.0);
        if (!this.isInWater()) return;
        Vec3 maw = this.position().add(0.0, this.getBbHeight() * 0.8, 0.0);
        LivingEntity meal = null;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(PULL), other -> other != this && other.distanceToSqr(this) < PULL * PULL && this.draws(other))) {
            Vec3 way = maw.subtract(other.getBoundingBox().getCenter()), now = other instanceof Player ? other.getKnownMovement() : other.getDeltaMovement();
            double far = way.length();
            // perto da boca o repuxo é mais forte; o do jogador soma ao que ele nada de verdade, que só o jogo dele sabe
            if (far > 0.8 && now.dot(way) / far < MOST) {
                other.setDeltaMovement(now.add(way.scale(STRENGTH * (1.4 - far / PULL * 0.8) / far)));
                other.needsSync = true;
            }
            if (this.tickCount % 3 == 0) puff(level, ParticleTypes.BUBBLE, other.getBoundingBox().getCenter(), way.scale(0.12));
            if (this.touches(other, 0.6) && (meal == null || other instanceof Player)) meal = other;
        }
        this.setTarget(meal);
        if (meal == null || this.rest > 0) return;
        this.rest = 25;
        this.face(meal, 360.0F);
        this.doHurtTarget(level, meal);
    }

    @Override
    protected String pose() {
        return "idle";
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GUARDIAN_HURT_LAND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GUARDIAN_DEATH_LAND;
    }
}
