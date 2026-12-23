package net.mysticalcreatures.entity.fangs;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O morcego maligno: descansa pendurado no teto, acorda com gente a 6 blocos, dá o bote e recua. */
public class EvilBat extends Drifter {
    public static final int RUSH_HIT = 6, RETREAT = 14, COOLDOWN = 30;
    static final double REACH = 1.5;
    private static final EntityDataAccessor<Boolean> RESTING = SynchedEntityData.defineId(EvilBat.class, EntityDataSerializers.BOOLEAN);
    private int rush, retreat, cooldown;
    private Vec3 away = new Vec3(0.0, 1.0, 0.0);

    public EvilBat(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RESTING, true);
    }

    public boolean isResting() {
        return this.entityData.get(RESTING);
    }

    public void setResting(boolean resting) {
        this.entityData.set(RESTING, resting);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.cooldown > 0) this.cooldown--;
        LivingEntity target = this.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (this.isResting()) this.rest(level, target);
        else if (this.rush > 0 || this.retreat > 0) this.fight(level, target);
        else if (target != null) this.chase(target);
        else this.wander(level);
    }

    private void rest(ServerLevel level, @Nullable LivingEntity target) {
        this.setDeltaMovement(Vec3.ZERO);
        Player near = this.nearestPrey(6.0);
        if (target == null && near != null) this.setTarget(near);
        if (target != null || near != null || !solid(level, this.blockPosition().above())) {
            this.setResting(false);
            this.way = null;
            this.wayTicks = 0;
        }
    }

    private void chase(LivingEntity target) {
        Vec3 heart = new Vec3(target.getX(), target.getY(0.5), target.getZ());
        this.face(heart);
        if (this.distanceTo(target) <= REACH && this.cooldown == 0) this.rush = 1;
        else if (this.hurtTime == 0) this.steer(heart, 0.5, 0.15);
    }

    private void fight(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null) {
            this.rush = this.retreat = 0;
        } else if (this.rush > 0) {
            this.rush++;
            Vec3 heart = new Vec3(target.getX(), target.getY(0.5), target.getZ());
            this.face(heart);
            this.steer(heart, 0.95, 0.35);
            if (this.rush < RUSH_HIT) return;
            if (this.distanceTo(target) <= REACH + 1.0) this.strike(level, target);
            this.backOff(target);
        } else if (++this.retreat >= RETREAT) {
            this.retreat = 0;
        } else {
            Vec3 to = this.position().add(this.away.scale(5.0));
            this.face(to);
            this.steer(to, 0.6, 0.3);
        }
    }

    private void backOff(@Nullable Entity from) {
        Vec3 way = from == null ? Vec3.ZERO : this.position().subtract(from.position());
        this.away = way.length() > 0.01 ? way.normalize() : new Vec3(0.0, 1.0, 0.0);
        this.rush = 0;
        this.retreat = 1;
        this.cooldown = COOLDOWN;
    }

    private void wander(ServerLevel level) {
        if (this.lost(1.8)) {
            if (this.random.nextInt(30) == 0 && this.perch(level)) return;
            this.roam(8.0, this.getY(), 4.0);
        }
        if (this.way != null) this.face(this.way);
        this.steer(this.way, 0.28, 0.12);
        if (this.onGround()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.1, 0.0));
            this.way = null;
        }
    }

    /** Se pendura no teto, até 7 blocos acima. */
    public boolean perch(ServerLevel level) {
        BlockPos pos = this.blockPosition();
        for (int dy = 0; dy <= 7; dy++) {
            BlockPos ceiling = pos.above(dy + 1);
            if (!solid(level, ceiling)) continue;
            if (!level.getBlockState(ceiling.below()).isAir()) return false;
            this.setPos(pos.getX() + 0.5, ceiling.getY() - this.getBbHeight(), pos.getZ() + 0.5);
            this.setDeltaMovement(Vec3.ZERO);
            this.setResting(true);
            this.way = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && !this.isResting()) this.backOff(source.getDirectEntity());
        return hurt;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.is(DamageTypes.FLY_INTO_WALL) || super.isInvulnerableTo(level, source);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BAT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BAT_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.1F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Resting", this.isResting());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setResting(input.getBooleanOr("Resting", true));
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        look.pose = this.isResting() ? "rest" : "fly";
        look.headLook = false;
    }
}
