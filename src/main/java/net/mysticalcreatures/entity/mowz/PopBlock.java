package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** O pedaço de chão que salta quando um chefe pisa ou bate: só enfeite, o bloco de verdade não sai do lugar. */
public class PopBlock extends Entity {
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(PopBlock.class, EntityDataSerializers.BLOCK_STATE);
    /** O impulso para cima de quem só salta e volta; 0 = voa solto pelo ar. */
    private static final EntityDataAccessor<Float> HOP = SynchedEntityData.defineId(PopBlock.class, EntityDataSerializers.FLOAT);
    private static final float FALL = 0.1F;
    private static final int LIFE = 70;
    private float rise, riseO, speed;
    private boolean launched;

    public PopBlock(EntityType<? extends PopBlock> type, Level level) {
        super(type, level);
    }

    /** O bloco deste chão salta e volta para o lugar. */
    public static void hop(ServerLevel level, BlockPos ground, float speed) {
        BlockState state = level.getBlockState(ground);
        if (state.isAir() || !state.isRedstoneConductor(level, ground) || state.hasBlockEntity() || level.getBlockState(ground.above()).isSolid()) return;
        PopBlock block = new PopBlock(MowzEntities.POP_BLOCK, level);
        block.entityData.set(BLOCK, state);
        block.entityData.set(HOP, speed);
        block.setPos(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5);
        level.addFreshEntity(block);
    }

    /** Um pedaço solto, que voa e rola pelo chão. */
    public static void fling(ServerLevel level, Vec3 from, BlockState state, Vec3 speed) {
        if (state.isAir()) return;
        PopBlock block = new PopBlock(MowzEntities.POP_BLOCK, level);
        block.entityData.set(BLOCK, state);
        block.setPos(from);
        block.setDeltaMovement(speed);
        level.addFreshEntity(block);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK, Blocks.DIRT.defaultBlockState());
        builder.define(HOP, 0.0F);
    }

    public BlockState blockState() {
        return this.entityData.get(BLOCK);
    }

    public boolean hops() {
        return this.entityData.get(HOP) > 0.0F;
    }

    public float rise(float partialTick) {
        return Mth.lerp(partialTick, this.riseO, this.rise);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.hops()) {
            if (!this.launched) {
                this.launched = true;
                this.speed = this.entityData.get(HOP);
            }
            this.riseO = this.rise;
            this.rise += this.speed;
            this.speed -= FALL;
            if (this.rise < -0.5F && !this.level().isClientSide()) this.discard();
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().subtract(0.0, FALL, 0.0));
        if (this.onGround()) this.setDeltaMovement(this.getDeltaMovement().scale(0.7));
        else this.setXRot(this.getXRot() + 15.0F);
        this.move(MoverType.SELF, this.getDeltaMovement());
        if (this.tickCount > LIFE && !this.level().isClientSide()) this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        // enfeite de segundos: o que ficou gravado some ao carregar
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
