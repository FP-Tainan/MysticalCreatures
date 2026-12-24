package net.mysticalcreatures.entity.ice;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O que a serpente e a hidra sopram: as bolhas perseguem a presa dentro d'água; o veneno segue reto e logo se desfaz. */
public final class BeastShot extends AbstractHurtingProjectile {
    private static final int BUBBLE_LIFE = 400, DRY_LIFE = 20, VENOM_LIFE = 30;
    private static final int VENOM_TINT = 0x1AFF1A;
    /** Há quantos ticks a bolha está fora d'água. */
    private int dry;

    public BeastShot(EntityType<? extends BeastShot> type, Level level) {
        super(type, level);
        this.accelerationPower = this.isVenom() ? 0.02 : 0.1;
    }

    public static void shoot(ServerLevel level, EntityType<BeastShot> type, IceCreature shooter, Vec3 from, Vec3 way) {
        if (way.lengthSqr() < 1.0E-6) return;
        BeastShot shot = new BeastShot(type, level);
        shot.setOwner(shooter);
        shot.setPos(from);
        shot.setDeltaMovement(way.normalize().scale(shot.isVenom() ? 0.5 : 0.1));
        level.addFreshEntity(shot);
    }

    public boolean isVenom() {
        return this.getType() == IceEntities.HYDRA_BREATH;
    }

    @Override
    public void tick() {
        if (this.level().isClientSide()) this.show();
        else if (this.isSpent()) {
            this.discard();
            return;
        } else if (!this.isVenom()) this.chase();
        super.tick();
        this.accelerationPower *= 0.95;
    }

    private boolean isSpent() {
        if (this.isVenom()) return this.tickCount > VENOM_LIFE;
        this.dry = this.isInWater() ? 0 : this.dry + 1;
        return this.tickCount > BUBBLE_LIFE || this.dry > DRY_LIFE;
    }

    /** Vira aos poucos para onde a presa está. */
    private void chase() {
        if (!(this.getOwner() instanceof SeaSerpent serpent) || serpent.getTarget() == null) return;
        Vec3 way = serpent.getTarget().getBoundingBox().getCenter().subtract(this.position());
        if (way.lengthSqr() < 1.0E-4) return;
        double speed = this.getDeltaMovement().length();
        Vec3 turned = this.getDeltaMovement().normalize().lerp(way.normalize(), 0.25);
        if (turned.lengthSqr() > 1.0E-4) this.setDeltaMovement(turned.normalize().scale(speed));
    }

    private void show() {
        boolean venom = this.isVenom();
        ParticleOptions grain = venom ? new TintParticle(TintParticle.HYDRA_VENOM, VENOM_TINT) : IceParticles.SERPENT_BUBBLE;
        double wide = this.getBbWidth();
        for (int i = 0; i < (venom ? 15 : 3); i++) {
            this.level().addParticle(grain, this.getX() + (this.random.nextDouble() - 0.5) * wide, this.getY() + (this.random.nextDouble() - 0.5) * wide, this.getZ() + (this.random.nextDouble() - 0.5) * wide, 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        Entity owner = this.getOwner(), body = entity instanceof BodyPart part ? part.owner() : entity;
        if (!super.canHitEntity(entity) || owner == null || body == null || body == owner || entity instanceof BeastShot) return false;
        return body.getType() != owner.getType() && !body.isAlliedTo(owner);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(this.level() instanceof ServerLevel level) || !(this.getOwner() instanceof LivingEntity owner)) return;
        boolean hurt = result.getEntity().hurtServer(level, this.damageSources().mobProjectile(this, owner), this.isVenom() ? 2.0F : 6.0F);
        if (hurt && this.isVenom() && result.getEntity() instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 60), owner);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide()) this.discard();
    }

    /** A água não a freia mais do que o ar. */
    @Override
    protected float getLiquidInertia() {
        return this.getInertia();
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected @Nullable ParticleOptions getTrailParticle() {
        return null;
    }
}
