package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** A harpia das montanhas: a céu aberto agarra a presa, sobe até 20 blocos e solta; debaixo de um teto, só morde. */
public class Harpy extends PrimCreature {
    public static final double DROP_HEIGHT = 20.0;
    /** Quem ela está levando; só o ferimento, a altura ou um teto a fazem largar. */
    private @Nullable LivingEntity prey;
    private float flap, oFlap, flapSpeed, oFlapSpeed, flapping = 1.0F;

    public Harpy(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.base(Attributes.FLYING_SPEED, 0.5);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Lift(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Levando alguém. */
    public boolean isLifting() {
        return this.isVehicle();
    }

    void grab(LivingEntity target) {
        if (target.startRiding(this, true, true)) this.prey = target;
    }

    void release() {
        this.prey = null;
        this.ejectPassengers();
    }

    private double heightAboveGround() {
        BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
        for (int i = 0; i < 64; i++) {
            if (!this.level().isEmptyBlock(pos)) return this.getY() - pos.getY() - 1.0;
            pos.move(0, -1, 0);
        }
        return DROP_HEIGHT;
    }

    @Override
    public void tick() {
        if (this.level() instanceof ServerLevel && this.prey != null) {
            boolean lost = !this.prey.isAlive() || this.prey.isRemoved() || !this.isAlive() || this.prey.level() != this.level() || this.prey.distanceToSqr(this) > 64.0;
            if (lost || this.heightAboveGround() >= DROP_HEIGHT || !this.level().isEmptyBlock(BlockPos.containing(this.getX(), this.getBoundingBox().maxY + 0.3, this.getZ()))) this.release();
            // agachar não solta
            else if (this.prey.getVehicle() != this) this.prey.startRiding(this, true, true);
        }
        if (this.isVehicle()) this.setDeltaMovement(this.getDeltaMovement().x, 0.25, this.getDeltaMovement().z);
        super.tick();
        this.oFlap = this.flap;
        this.oFlapSpeed = this.flapSpeed;
        // as asas do papagaio do jogo: abrem no ar e fecham no chão
        this.flapSpeed = Math.clamp(this.flapSpeed + (this.onGround() ? -0.3F : 1.2F), 0.0F, 1.0F);
        this.flapping = (this.onGround() ? this.flapping : Math.max(this.flapping, 1.0F)) * 0.9F;
        this.flap += this.flapping * 2.0F;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isVehicle()) this.release();
        return super.hurtServer(level, source, damage);
    }

    /** A presa vai pendurada embaixo dela. */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        moveFunction.accept(passenger, this.getX(), this.getY() - passenger.getBbHeight(), this.getZ());
    }

    /** Solta onde está, no ar. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return passenger.position();
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected void pushEntities() {}

    @Override
    public float getVoicePitch() {
        return (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 0.8F;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return primSound("harpy_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return primSound("harpy_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return primSound("harpy_hurt");
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.flying = !this.onGround() && !this.isNoAi();
        look.clock = (Mth.sin(Mth.lerp(partialTick, this.oFlap, this.flap)) + 1.0F) * Mth.lerp(partialTick, this.oFlapSpeed, this.flapSpeed);
    }

    /** Persegue voando e, ao alcançar, agarra (com o céu à vista e ninguém em cima da presa) ou morde. */
    private static final class Lift extends Goal {
        private final Harpy harpy;
        private int cooldown, repath;

        Lift(Harpy harpy) {
            this.harpy = harpy;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return huntable(this.harpy.getTarget()) && !this.harpy.isVehicle();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            this.harpy.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = this.harpy.getTarget();
            if (target == null || !(this.harpy.level() instanceof ServerLevel level)) return;
            this.harpy.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--this.repath <= 0) {
                this.repath = 5;
                this.harpy.getNavigation().moveTo(target, 1.5);
            }
            if (--this.cooldown > 0 || !this.harpy.isWithinMeleeAttackRange(target)) return;
            this.cooldown = 20;
            if (!target.isVehicle() && level.canSeeSky(this.harpy.blockPosition())) this.harpy.grab(target);
            else this.harpy.doHurtTarget(level, target);
        }
    }
}
