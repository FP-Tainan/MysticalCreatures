package net.mysticalcreatures.entity.fangs;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O braço que o verme roxo faz brotar ao lado do alvo: sai do chão, dá uma patada e volta. Ninguém o fere. */
public class WormArm extends Entity {
    public static final int EMERGING = 0, LEFT = 1, RIGHT = 2, LEAVING = 3;
    public static final int EMERGE = 20, SWIPE = 30, SWIPE_HIT = 15, LEAVE = 20;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(WormArm.class, EntityDataSerializers.INT);
    private @Nullable PurpleWorm worm;
    private int phaseTick;
    /** Só no cliente: o tick em que a fase começou. */
    private int since;

    public WormArm(EntityType<? extends WormArm> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    WormArm(ServerLevel level, PurpleWorm worm, Vec3 at, LivingEntity target) {
        this(FangEntities.WORM_ARM, level);
        this.worm = worm;
        this.setPos(at);
        this.face(target);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, EMERGING);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (STATE.equals(accessor)) this.since = this.tickCount;
    }

    public int state() {
        return this.entityData.get(STATE);
    }

    /** Há quantos ticks está nesta fase, para o desenho. */
    public float phaseTicks(float partialTick) {
        return this.tickCount - this.since + partialTick;
    }

    private void next(int state) {
        this.entityData.set(STATE, state);
        this.phaseTick = 0;
    }

    private void face(LivingEntity target) {
        double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz >= 1.0E-4) this.setYRot((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F);
    }

    @Override
    public void tick() {
        super.tick();
        Player near = this.level().getNearestPlayer(this, 40.0);
        if (near != null) this.face(near);
        if (!(this.level() instanceof ServerLevel level)) return;
        this.phaseTick++;
        switch (this.state()) {
            case EMERGING -> {
                if (this.phaseTick == 1) this.burst(level, "arm_emerge");
                if (this.phaseTick >= EMERGE) this.next(this.random.nextBoolean() ? LEFT : RIGHT);
            }
            case LEAVING -> {
                if (this.phaseTick >= LEAVE) this.discard();
            }
            default -> {
                if (this.phaseTick == SWIPE_HIT) this.swipe(level);
                if (this.phaseTick < SWIPE) return;
                this.next(LEAVING);
                this.burst(level, "arm_dig");
            }
        }
    }

    private void swipe(ServerLevel level) {
        DamageSource source = this.worm != null ? this.damageSources().mobAttack(this.worm) : this.damageSources().generic();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(6.0), other -> !(other instanceof PurpleWorm) && FangCreature.huntable(other))) {
            if (this.distanceTo(target) > 6.0F) continue;
            target.hurtServer(level, source, 12.0F);
            target.knockback(5.0, this.getX() - target.getX(), this.getZ() - target.getZ(), source, 12.0F);
            target.syncVelocity = true;
        }
        this.play("worm_claw", 1.0F, 1.35F);
    }

    private void burst(ServerLevel level, String event) {
        BlockState ground = level.getBlockState(this.blockPosition().below());
        if (ground.isAir()) ground = level.getBlockState(this.blockPosition());
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.1, this.getZ(), 50, 0.5, 0.15, 0.5, 0.15);
        this.play(event, 0.9F, 1.0F);
    }

    private void play(String event, float volume, float pitch) {
        SoundEvent sound = FangCreature.fangSound(event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
