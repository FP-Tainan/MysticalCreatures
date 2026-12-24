package net.mysticalcreatures.entity.ice;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A bola que o dragão cospe: de magma, de gelo ou de raios; estoura onde bate. */
public final class DragonCharge extends AbstractHurtingProjectile {
    private static final EntityDataAccessor<Integer> ELEMENT = SynchedEntityData.defineId(DragonCharge.class, EntityDataSerializers.INT);
    private static final double PUSH = 0.07;

    public DragonCharge(EntityType<? extends DragonCharge> type, Level level) {
        super(type, level);
        this.accelerationPower = PUSH;
    }

    DragonCharge(Level level, Dragon dragon, Vec3 from, Vec3 way) {
        super(IceEntities.DRAGON_CHARGE, from.x, from.y, from.z, way, level);
        this.accelerationPower = PUSH;
        this.setDeltaMovement(way.normalize().scale(PUSH));
        this.setOwner(dragon);
        this.entityData.set(ELEMENT, dragon.element().ordinal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ELEMENT, 0);
    }

    public Element element() {
        return Element.values()[Math.clamp(this.entityData.get(ELEMENT), 0, 2)];
    }

    @Override
    public void tick() {
        Element element = this.element();
        if (this.level().isClientSide()) {
            double wide = this.getBbWidth();
            if (element == Element.FIRE) {
                for (int i = 0; i < 4; i++) this.level().addParticle(ParticleTypes.FLAME, this.getRandomX(0.5), this.getY() + (this.random.nextDouble() - 0.5) * wide, this.getRandomZ(0.5), 0.0, 0.0, 0.0);
            } else if (element == Element.ICE) {
                BreathParticle flake = new BreathParticle(true, 1.0F, null);
                for (int i = 0; i < 10; i++) this.level().addParticle(flake, this.getX() + this.random.nextDouble() * 2.0 - 1.0, this.getY() + this.random.nextDouble() * 2.0 - 1.0, this.getZ() + this.random.nextDouble() * 2.0 - 1.0, 0.0, 0.0, 0.0);
            }
        } else if (element == Element.FIRE && this.isInWater()) {
            this.discard();
            return;
        }
        super.tick();
    }

    /** Passa pelo próprio dragão, pelos pedaços dele e por quem está do lado dele. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        Entity owner = this.getOwner();
        return super.canHitEntity(entity) && owner != null && entity != owner && !owner.hasPassenger(entity) && !entity.isAlliedTo(owner) && !(entity instanceof DragonCharge) && !(entity instanceof BodyPart part && part.owner() == owner);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel level && this.getOwner() instanceof Dragon dragon) result.getEntity().hurtServer(level, DragonBreath.damage(dragon), this.element().power * dragon.stage());
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        if (this.getOwner() instanceof Dragon dragon) DragonBreath.burst(level, dragon, this.blockPosition());
        this.discard();
    }

    @Override
    protected boolean shouldBurn() {
        return this.element() == Element.FIRE;
    }

    @Override
    protected @Nullable ParticleOptions getTrailParticle() {
        return ParticleTypes.SMOKE;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Element", this.element().ordinal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(ELEMENT, Math.clamp(input.getIntOr("Element", 0), 0, 2));
    }
}
