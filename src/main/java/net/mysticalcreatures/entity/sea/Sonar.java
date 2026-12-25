package net.mysticalcreatures.entity.sea;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** O pulso de sonar do Colossoteus: vai reto dentro d'água, o escudo o apara, e fora dela ele se desfaz. */
public final class Sonar extends AbstractHurtingProjectile {
    private static final int LIFE = 100;
    private static final double SPEED = 0.6;
    private static final float DAMAGE = 18.0F;

    public Sonar(EntityType<? extends Sonar> type, Level level) {
        super(type, level);
        this.accelerationPower = 0.0;
    }

    static void send(ServerLevel level, LivingEntity from, Vec3 mouth, Vec3 to) {
        Vec3 way = to.subtract(mouth);
        if (way.lengthSqr() < 1.0E-6) return;
        Sonar sonar = new Sonar(SeaEntities.SONAR, level);
        sonar.setOwner(from);
        sonar.setPos(mouth);
        sonar.setDeltaMovement(way.normalize().scale(SPEED));
        level.addFreshEntity(sonar);
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide() && (this.tickCount > LIFE || this.tickCount > 2 && !this.isInWater())) {
            this.discard();
            return;
        }
        super.tick();
        if (this.level().isClientSide()) this.level().addParticle(ParticleTypes.BUBBLE, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0.0, 0.02, 0.0);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof Leviathan) && !(entity instanceof Sonar);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel level) result.getEntity().hurtServer(level, this.damageSources().mobProjectile(this, this.getOwner() instanceof LivingEntity owner ? owner : null), DAMAGE);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide()) this.discard();
    }

    @Override
    protected float getInertia() {
        return 1.0F;
    }

    @Override
    protected float getLiquidInertia() {
        return 1.0F;
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return ParticleTypes.BUBBLE;
    }
}
