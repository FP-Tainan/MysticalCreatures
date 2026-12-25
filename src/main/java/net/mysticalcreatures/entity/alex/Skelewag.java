package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * O skelewag: os ossos de um peixe-espada que ainda nadam. De longe, investe com a espada na frente; de perto, a sacode para os lados. Um em
 * cada cinco traz um afogado nas costas. No seco só sabe se debater, e morto se desmonta osso por osso.
 */
public final class Skelewag extends AlexCreature {
    private static final double CHARGE = 5.0, REACH = 2.0;
    private boolean charging;
    private int wait;
    private @Nullable Vec3 course;

    public Skelewag(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        boolean wild = reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION || reason == EntitySpawnReason.STRUCTURE;
        if (wild && this.random.nextFloat() < 0.2F && EntityTypes.DROWNED.create(level.getLevel(), EntitySpawnReason.JOCKEY) instanceof Mob rider) {
            rider.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            rider.finalizeSpawn(level, difficulty, EntitySpawnReason.JOCKEY, null);
            rider.startRiding(this, false, false);
            level.addFreshEntity(rider);
        }
        return data;
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Dolphin.class, true));
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Skelewag || other.getType() == EntityTypes.DROWNED || super.considersEntityAsAlly(other);
    }

    @Override
    protected boolean floats() {
        return this.isInWater();
    }

    /** Quem ele leva é passageiro: não guia. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return !this.isVehicle();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vec3 seat = new Vec3(0.0, this.getBbHeight() * 0.4, this.getBbWidth() * -0.2).xRot(-this.getXRot() * Mth.DEG_TO_RAD).yRot(-this.yBodyRot * Mth.DEG_TO_RAD);
        passenger.setYBodyRot(this.yBodyRot);
        move.accept(passenger, this.getX() + seat.x, this.getY() + seat.y - 0.6, this.getZ() + seat.z);
    }

    @Override
    public boolean dismountsUnderwater() {
        return false;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.wait > 0) this.wait--;
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (!this.isInWater()) {
            this.setXRot(Nudge.to(this.getXRot(), 0.0F, 5.0F));
            if (this.lean(Lean.LAND) >= 5.0F) this.ejectPassengers();
            if (this.onGround() && this.random.nextFloat() < 0.2F) this.flop();
            return;
        }
        if (target != null && target.isInWater()) this.hunt(target);
        else this.roamDeep();
        this.point(this.getDeltaMovement(), this.idle() ? 14.0F : 4.0F, 5.0F);
    }

    private void hunt(LivingEntity target) {
        double far = this.reach();
        if (far > CHARGE) this.charging = true;
        Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.4 - this.getBbHeight() * 0.4, 0.0);
        if (this.idle() || this.anim() == MowzAnim.SKELEWAG_STAB) this.glide(aim, this.charging ? 0.55 : 0.32, 0.12, 0.0F);
        else this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
        if (this.idle() && this.wait == 0 && far < (this.charging ? CHARGE : REACH) && this.hasLineOfSight(target)) {
            this.face(target, 60.0F);
            this.animate(this.charging || this.random.nextBoolean() ? MowzAnim.SKELEWAG_STAB : MowzAnim.SKELEWAG_SLASH);
            this.charging = false;
        }
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (target == null) return;
        if (anim == MowzAnim.SKELEWAG_STAB && tick == 7) {
            this.face(target, 90.0F);
            if (this.reach() < REACH && this.hasLineOfSight(target)) this.strike(level, target, 1.0F, 1.0F, 0.0F);
        } else if (anim == MowzAnim.SKELEWAG_SLASH) {
            this.face(target, 20.0F);
            if (tick == 0 || tick % 5 != 0 || this.reach() > REACH) return;
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.5), other -> other != this && other.isAlive() && !this.isAlliedTo(other) && !this.hasPassenger(other))) {
                this.strike(level, other, 0.5F, 0.1F, 0.0F);
            }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        this.wait = 10 + this.random.nextInt(10);
    }

    private void roamDeep() {
        this.charging = false;
        if (this.course == null || this.course.distanceToSqr(this.position()) < 4.0 || this.horizontalCollision || this.random.nextInt(120) == 0) this.course = Liquid.course(this, 16.0, 6.0);
        if (this.course != null) this.glide(this.course, 0.18, 0.06, 0.0F);
    }

    private void flop() {
        this.setDeltaMovement(this.getDeltaMovement().add((this.random.nextFloat() - 0.5) * 0.4, 0.5, (this.random.nextFloat() - 0.5) * 0.4));
        this.setYRot(this.random.nextFloat() * 360.0F);
        this.yBodyRot = this.yHeadRot = this.getYRot();
        this.needsSync = true;
        this.voice("skelewag_hurt", 0.6F, 1.0F);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.LAND, !this.isInWater() && this.onGround(), 1.0F, 5.0F);
    }
}
