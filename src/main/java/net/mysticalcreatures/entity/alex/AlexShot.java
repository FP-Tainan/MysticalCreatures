package net.mysticalcreatures.entity.alex;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.ice.BodyPart;
import org.jspecify.annotations.Nullable;

/** O que elas atiram: o tiro do verme, que persegue; o sangue que o mosquito cospe; a hemolinfa do mosco. */
public final class AlexShot extends AbstractHurtingProjectile {
    /** O dano, quantos ticks dura e quanto cai a cada tick. */
    public enum Flavor {
        VOID(4.0F, 400, 0.0, "void_worm_shot"), BLOOD(4.0F, 100, 0.03, "mosquito_spit"), HEMOLYMPH(7.0F, 100, 0.02, "hemolymph");

        public final float damage;
        public final int life;
        public final double weight;
        public final String id;

        Flavor(float damage, int life, double weight, String id) {
            this.damage = damage;
            this.life = life;
            this.weight = weight;
            this.id = id;
        }
    }

    private static final EntityDataAccessor<Integer> AIM = SynchedEntityData.defineId(AlexShot.class, EntityDataSerializers.INT);
    /** O tiro do verme segue a esmo, persegue por dois segundos e depois vai reto. */
    public static final int LOOSE = 15, CHASE = 55;
    private static final double CHASE_SPEED = 0.55;
    private static final float SHIELD_SECONDS = 5.0F;
    private static final ParticleOptions BLOOD = new DustParticleOptions(0xB0141E, 1.0F), HEMOLYMPH = new DustParticleOptions(0x2FB5B0, 1.0F);
    private final Flavor flavor;

    public AlexShot(EntityType<? extends AlexShot> type, Level level) {
        super(type, level);
        this.accelerationPower = 0.0;
        this.flavor = AlexEntities.flavor(type);
    }

    /** Solta um daqui, para lá, a tantos blocos por tick; {@code aim} é quem ele persegue, se for dos que perseguem. */
    public static AlexShot shoot(ServerLevel level, Flavor flavor, LivingEntity from, Vec3 at, Vec3 way, double speed, @Nullable Entity aim) {
        AlexShot shot = new AlexShot(AlexEntities.shot(flavor), level);
        shot.setOwner(from);
        shot.setPos(at);
        shot.setDeltaMovement(way.lengthSqr() < 1.0E-8 ? new Vec3(0.0, speed, 0.0) : way.normalize().scale(speed));
        if (aim != null) shot.entityData.set(AIM, aim.getId());
        level.addFreshEntity(shot);
        return shot;
    }

    public Flavor flavor() {
        return this.flavor;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIM, 0);
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide() && this.tickCount > this.flavor.life) {
            this.discard();
            return;
        }
        if (this.flavor.weight > 0.0) this.setDeltaMovement(this.getDeltaMovement().subtract(0.0, this.flavor.weight, 0.0));
        else if (this.tickCount >= LOOSE && this.tickCount < CHASE && this.level().getEntity(this.entityData.get(AIM)) instanceof LivingEntity prey && prey.isAlive()) {
            Vec3 way = prey.getBoundingBox().getCenter().subtract(this.position());
            if (way.lengthSqr() > 1.0E-4) this.setDeltaMovement(this.getDeltaMovement().lerp(way.normalize().scale(CHASE_SPEED), 0.25));
        }
        super.tick();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        Entity owner = this.getOwner();
        if (owner == null) return super.canHitEntity(entity) && !(entity instanceof AlexShot);
        Entity body = entity instanceof BodyPart part ? part.owner() : entity;
        return super.canHitEntity(entity) && !(entity instanceof AlexShot) && body != owner && (body == null || !owner.isAlliedTo(body));
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(this.level() instanceof ServerLevel level)) return;
        Entity victim = result.getEntity();
        ItemStack guard = victim instanceof LivingEntity living ? living.getItemBlockingWith() : null;
        victim.hurtServer(level, this.damageSources().mobProjectile(this, this.getOwner() instanceof LivingEntity owner ? owner : null), this.flavor.damage);
        // o escudo apara o tiro do verme, mas fica um tempo sem servir
        if (this.flavor == Flavor.VOID && guard != null && victim instanceof LivingEntity living) {
            BlocksAttacks blocks = guard.get(DataComponents.BLOCKS_ATTACKS);
            if (blocks != null) blocks.disable(level, living, SHIELD_SECONDS, guard);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level)) return;
        level.sendParticles(this.getTrailParticle(), this.getX(), this.getY(), this.getZ(), 10, 0.2, 0.2, 0.2, 0.05);
        this.discard();
    }

    @Override
    protected float getInertia() {
        return this.flavor == Flavor.VOID ? 1.0F : 0.99F;
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return switch (this.flavor) {
            case VOID -> ParticleTypes.REVERSE_PORTAL;
            case BLOOD -> BLOOD;
            case HEMOLYMPH -> HEMOLYMPH;
        };
    }
}
