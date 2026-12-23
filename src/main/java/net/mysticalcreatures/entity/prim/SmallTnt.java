package net.mysticalcreatures.entity.prim;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A dinamite do creeper festeiro: metade do tamanho, quica e explode em segundo e meio. */
public class SmallTnt extends Projectile {
    public static final int FUSE = 30;
    private static final EntityDataAccessor<Integer> LEFT = SynchedEntityData.defineId(SmallTnt.class, EntityDataSerializers.INT);
    private float power = 1.5F;

    public SmallTnt(EntityType<? extends SmallTnt> type, Level level) {
        super(type, level);
    }

    SmallTnt(Level level, LivingEntity owner, float power) {
        this(PrimEntities.SMALL_TNT, level);
        this.setOwner(owner);
        this.power = power;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LEFT, FUSE);
    }

    public int fuse() {
        return this.entityData.get(LEFT);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void tick() {
        super.tick();
        this.applyGravity();
        this.move(MoverType.SELF, this.getDeltaMovement());
        Vec3 motion = this.getDeltaMovement().scale(0.98);
        this.setDeltaMovement(this.onGround() ? motion.multiply(0.7, -0.5, 0.7) : motion);
        if (!(this.level() instanceof ServerLevel level)) {
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.5, this.getZ(), 0.0, 0.0, 0.0);
            return;
        }
        this.entityData.set(LEFT, this.fuse() - 1);
        if (this.fuse() > 0) return;
        this.discard();
        level.explode(this.getOwner() == null ? this : this.getOwner(), this.getX(), this.getY(0.0625), this.getZ(), this.power, Level.ExplosionInteraction.MOB);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Fuse", this.fuse());
        output.putFloat("Power", this.power);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(LEFT, input.getIntOr("Fuse", FUSE));
        this.power = input.getFloatOr("Power", 1.5F);
    }
}
