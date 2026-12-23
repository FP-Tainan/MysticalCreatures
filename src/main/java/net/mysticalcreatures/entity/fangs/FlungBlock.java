package net.mysticalcreatures.entity.fangs;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O bloco dos golens do Fangs n' Claws: a mão arremessada, que fere e se espalha onde bate, ou o pedaço de chão que volta para refazê-la. */
public class FlungBlock extends ThrowableProjectile {
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(FlungBlock.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Boolean> PULLED = SynchedEntityData.defineId(FlungBlock.class, EntityDataSerializers.BOOLEAN);
    private static final int LIFE = 100;
    private static final byte BURST = 60;
    public static final float DAMAGE = 10.0F;
    private final Set<Integer> struck = new HashSet<>();
    private @Nullable DirtGolem golem;

    public FlungBlock(EntityType<? extends FlungBlock> type, Level level) {
        super(type, level);
    }

    static FlungBlock thrown(DirtGolem golem, BlockState state, LivingEntity target) {
        FlungBlock block = new FlungBlock(FangEntities.FLUNG_BLOCK, golem.level());
        block.setOwner(golem);
        block.entityData.set(BLOCK, state);
        Vec3 look = golem.getLookAngle();
        block.setPos(golem.getX() + look.x * 0.6, golem.getEyeY() - 0.15, golem.getZ() + look.z * 0.6);
        Vec3 way = new Vec3(target.getX(), target.getY(0.5), target.getZ()).subtract(block.position()).normalize();
        block.setDeltaMovement(way.x * 1.4, way.y * 1.4 + 0.12, way.z * 1.4);
        return block;
    }

    static FlungBlock pulled(DirtGolem golem, BlockState state, BlockPos from) {
        FlungBlock block = new FlungBlock(FangEntities.FLUNG_BLOCK, golem.level());
        block.golem = golem;
        block.entityData.set(BLOCK, state);
        block.entityData.set(PULLED, true);
        block.setPos(from.getX() + 0.5, from.getY() + 0.5, from.getZ() + 0.5);
        block.setNoGravity(true);
        block.noPhysics = true;
        return block;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK, Blocks.DIRT.defaultBlockState());
        builder.define(PULLED, false);
    }

    public BlockState blockState() {
        return this.entityData.get(BLOCK);
    }

    public boolean isPulled() {
        return this.entityData.get(PULLED);
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide() && this.tickCount >= LIFE) {
            if (this.golem != null) this.golem.loseBlock();
            this.discard();
            return;
        }
        if (this.isPulled()) this.tickPulled();
        else super.tick();
        if (this.level().isClientSide() && this.isAlive()) this.trail();
    }

    private void tickPulled() {
        this.baseTick();
        if (this.level().isClientSide()) return;
        if (this.golem == null || !this.golem.isAlive()) {
            this.discard();
            return;
        }
        double yaw = Math.toRadians(this.golem.getYRot());
        Vec3 hand = new Vec3(this.golem.getX() - Math.sin(yaw) * 0.6 - Math.cos(yaw) * 0.5, this.golem.getY() + 2.2, this.golem.getZ() + Math.cos(yaw) * 0.6 - Math.sin(yaw) * 0.5);
        Vec3 way = hand.subtract(this.position());
        if (way.length() < 1.0) {
            this.golem.receiveBlock();
            this.discard();
            return;
        }
        Vec3 step = way.scale(Math.max(0.15, 0.045 / way.length()));
        this.setDeltaMovement(step);
        this.setPos(this.position().add(step));
    }

    private void trail() {
        BlockParticleOption crumbs = new BlockParticleOption(ParticleTypes.BLOCK, this.blockState());
        Vec3 motion = this.getDeltaMovement();
        for (int i = 0, count = this.isPulled() ? 2 : 5; i < count; i++) {
            double ox = (this.random.nextDouble() - 0.5) * 0.18, oy = (this.random.nextDouble() - 0.5) * 0.18, oz = (this.random.nextDouble() - 0.5) * 0.18;
            this.level().addParticle(crumbs, this.getX() - motion.x * 0.6 + ox, this.getY() - motion.y * 0.6 + oy, this.getZ() - motion.z * 0.6 + oz,
                    -motion.x * 0.25, -motion.y * 0.25 - 0.03, -motion.z * 0.25);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        if (this.isPulled()) return;
        if (result instanceof EntityHitResult entity) {
            this.onHitEntity(entity);
        } else if (result instanceof BlockHitResult block && result.getType() == HitResult.Type.BLOCK) {
            this.level().broadcastEntityEvent(this, BURST);
            if (this.level() instanceof ServerLevel level) this.splatter(level, block.getLocation());
            this.discard();
        }
    }

    /** Atravessa quem fere: cada um só leva uma vez. */
    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!(this.level() instanceof ServerLevel level) || !(result.getEntity() instanceof LivingEntity target) || target == this.getOwner() || !this.struck.add(target.getId())) return;
        this.impact(level, this.position(), 1.2F);
        if (target.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), DAMAGE) && this.getOwner() instanceof DirtGolem golem && golem.isIce()) FangEffects.chill(target);
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2), this.getOwner());
    }

    private void impact(ServerLevel level, Vec3 at, float volume) {
        SoundEvent sound = FangCreature.fangSound("rock_impact");
        if (sound != null) level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, 0.8F + this.random.nextFloat() * 0.3F);
    }

    /** Deixa de 2 a 5 blocos onde bateu. */
    private void splatter(ServerLevel level, Vec3 at) {
        this.impact(level, at, 1.4F);
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        BlockPos center = BlockPos.containing(at);
        int left = 2 + this.random.nextInt(4);
        for (int tries = 0; left > 0 && tries < 40; tries++) {
            Vec3 stray = new Vec3(this.random.nextDouble() * 3.0 - 1.5, this.random.nextDouble() * 3.0 - 1.5, this.random.nextDouble() * 3.0 - 1.5);
            if (stray.lengthSqr() > 2.25) continue;
            BlockPos pos = center.offset((int) Math.round(stray.x), (int) Math.round(stray.y), (int) Math.round(stray.z));
            if (!level.getBlockState(pos).canBeReplaced()) continue;
            level.setBlock(pos, this.blockState(), 3);
            left--;
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event != BURST) {
            super.handleEntityEvent(event);
            return;
        }
        BlockParticleOption crumbs = new BlockParticleOption(ParticleTypes.BLOCK, this.blockState());
        for (int i = 0; i < 100; i++) {
            double reach = i < 80 ? 0.8 : 1.4;
            this.level().addParticle(crumbs, this.getX(), this.getY(0.5), this.getZ(), (this.random.nextDouble() * 2.0 - 1.0) * reach, (this.random.nextDouble() * 2.0 - 1.0) * reach,
                    (this.random.nextDouble() * 2.0 - 1.0) * reach);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("BlockState", BlockState.CODEC, this.blockState());
        output.putBoolean("Pulled", this.isPulled());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(BLOCK, input.read("BlockState", BlockState.CODEC).orElse(Blocks.DIRT.defaultBlockState()));
        this.entityData.set(PULLED, input.getBooleanOr("Pulled", false));
    }
}
