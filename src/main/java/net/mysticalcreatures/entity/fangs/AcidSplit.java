package net.mysticalcreatures.entity.fangs;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A cuspida de ácido do verme roxo: fere, corrói e deixa uma poça onde cai. */
public class AcidSplit extends ThrowableProjectile {
    static final int LIFE = 160;
    static final float DAMAGE = 8.0F;
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(AcidSplit.class, EntityDataSerializers.FLOAT);

    public AcidSplit(EntityType<? extends AcidSplit> type, Level level) {
        super(type, level);
    }

    AcidSplit(ServerLevel level, LivingEntity owner, float size) {
        this(FangEntities.ACID_SPLIT, level);
        this.setOwner(owner);
        this.entityData.set(SIZE, size);
        this.refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SIZE, 1.0F);
    }

    public float size() {
        return this.entityData.get(SIZE);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return super.getDimensions(pose).scale(this.size());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (SIZE.equals(accessor)) this.refreshDimensions();
    }

    /** Solta com esta velocidade exata, sem desvio. */
    void launch(Vec3 motion) {
        this.setDeltaMovement(motion);
        this.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Override
    public void tick() {
        if (this.tickCount >= LIFE) {
            this.discard();
            return;
        }
        super.tick();
        if (!this.level().isClientSide()) return;
        Vec3 back = this.getDeltaMovement().scale(-0.125);
        for (int i = 0; i <= (int) this.size(); i++) {
            double wide = 0.14 * this.size(), x = (this.random.nextDouble() * 2.0 - 1.0) * wide, y = (this.random.nextDouble() * 2.0 - 1.0) * wide, z = (this.random.nextDouble() * 2.0 - 1.0) * wide;
            this.level().addParticle(FangParticles.ACID_TRAIL, this.getX() + x, this.getY() + 0.1 + y, this.getZ() + z, back.x + x, back.y - 0.02, back.z + z);
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && (this.getOwner() == null || !this.getOwner().isPartOfSameEntityGraph(entity));
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level)) return;
        SoundEvent sound = FangCreature.fangSound("acid_splash");
        if (sound != null) this.playSound(sound, 2.0F, 0.95F + this.random.nextFloat() * 0.1F);
        BlockHitResult ground = level.clip(new ClipContext(this.position().add(0.0, 0.5, 0.0), this.position().add(0.0, -4.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        double y = ground.getType() == HitResult.Type.BLOCK ? ground.getLocation().y : this.getY();
        AcidCloud.puddle(level, new Vec3(this.getX(), y, this.getZ()), this.size());
        this.discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(this.level() instanceof ServerLevel level)) return;
        Entity target = result.getEntity();
        target.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), DAMAGE);
        if (target instanceof LivingEntity living && !living.isDeadOrDying()) living.addEffect(new MobEffectInstance(FangEffects.ACID, 100, 0, false, false, true), this.getOwner());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("Size", this.size());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(SIZE, input.getFloatOr("Size", 1.0F));
    }
}
