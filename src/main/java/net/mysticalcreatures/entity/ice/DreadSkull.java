package net.mysticalcreatures.entity.ice;

import java.util.Comparator;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A caveira do lich: voa sozinha atrás de quem ele quer ver morto. Na mão do jogador, atrás do monstro mais perto. */
public final class DreadSkull extends AbstractHurtingProjectile {
    private static final int LIFE = 160;
    private static final double SPEED = 0.45, TURN = 0.18, SCENT = 12.0;
    private @Nullable LivingEntity prey;

    public DreadSkull(EntityType<? extends DreadSkull> type, Level level) {
        super(type, level);
        this.accelerationPower = 0.0;
    }

    public static void shoot(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 way) {
        if (way.lengthSqr() < 1.0E-6) return;
        DreadSkull skull = new DreadSkull(IceEntities.DREAD_SKULL, level);
        skull.setOwner(shooter);
        skull.setPos(from);
        skull.setDeltaMovement(way.normalize().scale(SPEED));
        skull.face();
        level.addFreshEntity(skull);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ZOMBIE_INFECT, shooter.getSoundSource(), 1.0F, 0.7F + level.getRandom().nextFloat() * 0.2F);
    }

    @Override
    public void tick() {
        if (this.level() instanceof ServerLevel level) {
            if (this.tickCount > LIFE) {
                this.discard();
                return;
            }
            this.steer(level);
        }
        super.tick();
        this.face();
    }

    private void steer(ServerLevel level) {
        if (this.prey == null || !this.prey.isAlive() || this.tickCount % 10 == 0) this.prey = this.sought(level);
        if (this.prey == null) return;
        Vec3 way = this.prey.getBoundingBox().getCenter().subtract(this.position());
        if (way.lengthSqr() < 1.0E-4) return;
        Vec3 turned = this.getDeltaMovement().normalize().lerp(way.normalize(), TURN);
        if (turned.lengthSqr() > 1.0E-4) this.setDeltaMovement(turned.normalize().scale(SPEED));
        this.needsSync = true;
    }

    private @Nullable LivingEntity sought(ServerLevel level) {
        Entity owner = this.getOwner();
        if (owner instanceof Mob mob) return mob.getTarget();
        if (!(owner instanceof Player player)) return null;
        LivingEntity last = player.getLastHurtMob();
        if (last != null && last.isAlive() && last.distanceToSqr(this) < SCENT * SCENT * 4.0 && this.canHitEntity(last)) return last;
        return level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SCENT), other -> other instanceof Enemy && other.isAlive() && this.canHitEntity(other)).stream()
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    /** A cara vai na frente. */
    private void face() {
        Vec3 way = this.getDeltaMovement();
        if (way.lengthSqr() < 1.0E-6) return;
        this.setYRot((float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        Entity owner = this.getOwner();
        return super.canHitEntity(entity) && !(entity instanceof DreadSkull) && (owner == null || entity != owner && !entity.isAlliedTo(owner));
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(this.level() instanceof ServerLevel level)) return;
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        if (result.getEntity().hurtServer(level, this.damageSources().mobProjectile(this, owner), 6.0F)) result.getEntity().setTicksFrozen(Math.min(result.getEntity().getTicksFrozen() + 60, 200));
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.2, this.getZ(), 12, 0.2, 0.2, 0.2, 0.04);
        this.playSound(SoundEvents.SKELETON_HURT, 1.0F, 0.6F);
        this.discard();
    }

    @Override
    protected float getInertia() {
        return 1.0F;
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return ParticleTypes.SOUL_FIRE_FLAME;
    }
}
