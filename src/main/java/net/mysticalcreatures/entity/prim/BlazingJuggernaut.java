package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;

/** O colosso flamejante do Nether: doze varas em órbita, paira na altura da presa e investe contra ela. A água o fere. */
public class BlazingJuggernaut extends PrimCreature {
    private float heightOffset = 0.5F;
    private int heightTicks;

    public BlazingJuggernaut(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.setPathfindingMalus(PathType.LAVA, 8.0F);
        this.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0.0F);
        this.setPathfindingMalus(PathType.FIRE, 0.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(4, new Charge(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    @Override
    public float getLightLevelDependentMagicValue() {
        return 1.0F;
    }

    @Override
    public void aiStep() {
        Vec3 motion = this.getDeltaMovement();
        if (!this.onGround() && motion.y < 0.0) this.setDeltaMovement(motion.multiply(1.0, 0.6, 1.0));
        if (this.level().isClientSide()) {
            if (this.random.nextInt(24) == 0 && !this.isSilent()) {
                this.level().playLocalSound(this.getX() + 0.5, this.getY() + 0.5, this.getZ() + 0.5, SoundEvents.BLAZE_BURN, this.getSoundSource(), 1.0F + this.random.nextFloat(), this.random.nextFloat() * 0.7F + 0.3F, false);
            }
            for (int i = 0; i < 2; i++) this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0.0, 0.0, 0.0);
        }
        super.aiStep();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        if (--this.heightTicks <= 0) {
            this.heightTicks = 100;
            this.heightOffset = 0.5F + (float) this.random.nextGaussian() * 3.0F;
        }
        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive() && target.getEyeY() > this.getEyeY() + this.heightOffset) {
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(motion.x, motion.y + (0.3 - motion.y) * 0.3, motion.z);
            this.needsSync = true;
        }
        super.customServerAiStep(level);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Voz grossa: o tom do original é zero, e o jogo o arredonda para o mais grave que tem. */
    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BLAZE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BLAZE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BLAZE_DEATH;
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.bright = true;
    }

    private static final class Charge extends Goal {
        private final BlazingJuggernaut mob;
        private int time;

        Charge(BlazingJuggernaut mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return huntable(this.mob.getTarget());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null || !(this.mob.level() instanceof ServerLevel level)) return;
            this.time++;
            double distance = this.mob.distanceToSqr(target);
            this.mob.getLookControl().setLookAt(target, 10.0F, 10.0F);
            if (distance < 5.0) {
                if (this.time > 10) {
                    this.time = 0;
                    this.mob.doHurtTarget(level, target);
                }
                this.mob.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
                if (target.getY() < this.mob.getY()) this.mob.setDeltaMovement(this.mob.getDeltaMovement().add(0.0, -0.1, 0.0));
            } else if (distance < 30.0) {
                this.mob.getNavigation().stop();
                if (this.time > 5) {
                    this.time = 0;
                    Vec3 motion = this.mob.getDeltaMovement();
                    double x = Math.signum(target.getX() - this.mob.getX()) * 0.5, y = Math.signum(target.getY() - this.mob.getY()) * 0.7, z = Math.signum(target.getZ() - this.mob.getZ()) * 0.5;
                    this.mob.setDeltaMovement(motion.x + (x - motion.x) * 0.8, motion.y + (y - motion.y) * 0.8, motion.z + (z - motion.z) * 0.8);
                    this.mob.needsSync = true;
                }
            } else if (this.time % 5 == 0) {
                this.mob.getNavigation().moveTo(target, 1.0);
            }
        }
    }
}
