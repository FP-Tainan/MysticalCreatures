package net.mysticalcreatures.entity.prim;

import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** O pedaço de chão que o troll arremessa: se despedaça onde cai e fere 10 de quem estiver ali. */
public class ThrownGround extends Projectile {
    public static final float DAMAGE = 10.0F;
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(ThrownGround.class, EntityDataSerializers.BLOCK_STATE);

    public ThrownGround(EntityType<? extends ThrownGround> type, Level level) {
        super(type, level);
    }

    ThrownGround(Level level, LivingEntity owner, BlockState state) {
        this(PrimEntities.THROWN_GROUND, level);
        this.setOwner(owner);
        this.entityData.set(BLOCK, state);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK, Blocks.DIRT.defaultBlockState());
    }

    public BlockState blockState() {
        return this.entityData.get(BLOCK);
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
        this.setDeltaMovement(this.getDeltaMovement().scale(0.98));
        if (this.onGround() && this.level() instanceof ServerLevel level) this.shatter(level);
        else if (!this.level().isClientSide() && this.tickCount > 600) this.discard();
    }

    private void shatter(ServerLevel level) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(1.2), other -> other != this.getOwner())) {
            victim.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), DAMAGE);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, this.blockState()), this.getX(), this.getY() + 0.5, this.getZ(), 36, 0.6, 0.3, 0.6, 0.3);
        this.blockState().getSounds(level).breakSound().ifPresent(sound -> this.playSound(sound.value(), 1.0F, 0.8F));
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("BlockState", BlockState.CODEC, this.blockState());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(BLOCK, input.read("BlockState", BlockState.CODEC).orElse(Blocks.DIRT.defaultBlockState()));
    }
}
