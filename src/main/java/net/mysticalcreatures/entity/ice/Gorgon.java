package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * A górgona: quem cruza o olhar com o dela vira pedra. Contra quem está cego, vendado ou não vira pedra, ela luta de
 * perto, com o veneno das serpentes. Decapitada, leva dez segundos para desabar; a cabeça cai na hora.
 */
public class Gorgon extends IceCreature {
    private static final double WIDTH = 0.4;
    /** Quanto ela espera para petrificar o seguinte, em ticks. */
    private int rest;

    public Gorgon(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new RestrictSunGoal(this));
        this.goalSelector.addGoal(3, new FleeSunGoal(this, 1.0));
        this.goalSelector.addGoal(3, new StareDown());
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false) {
            @Override
            public boolean canUse() {
                return Gorgon.this.getTarget() != null && !Gorgon.this.petrifies(Gorgon.this.getTarget()) && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return Gorgon.this.getTarget() != null && !Gorgon.this.petrifies(Gorgon.this.getTarget()) && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                this.interval = 20;
                return super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F, 1.0F) {
            @Override
            public boolean canContinueToUse() {
                return !(this.lookAt instanceof Player player && player.isCreative()) && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, null));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (other, level) -> !(other instanceof Player)));
    }

    /** O olhar dela resolve; se não, só na mordida. */
    private boolean petrifies(LivingEntity target) {
        return !this.hasEffect(MobEffects.BLINDNESS) && !Gaze.isBlind(target) && Stone.canTurn(target);
    }

    @Override
    public int getMaxHeadXRot() {
        return 10;
    }

    @Override
    public int getMaxHeadYRot() {
        return 30;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.rest > 0) this.rest--;
        LivingEntity target = this.getTarget();
        if (target == null) return;
        boolean stares = this.petrifies(target);
        if (stares) Gaze.hold(this, target);
        boolean seen = Gaze.meets(target, this, WIDTH);
        if (seen) this.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ(), this.getMaxHeadYRot(), this.getMaxHeadXRot());
        if (!stares || !seen || !Gaze.meets(this, target, WIDTH)) return;
        if (this.anim() != MowzAnim.GORGON_SCARE) {
            this.cry("gorgon_attack", 1.0F, 1.0F);
            this.animate(MowzAnim.GORGON_SCARE);
        } else if (this.animTick() > 10 && this.rest == 0) {
            Stone.petrify(level, target, this);
            this.rest = 40;
            this.setTarget(null);
        }
    }

    /** O corpo segue andando enquanto ela encara ou morde. */
    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.anim() != MowzAnim.GORGON_HIT) this.animate(MowzAnim.GORGON_HIT);
        if (target instanceof LivingEntity body) body.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 2, false, true));
        return super.doHurtTarget(level, target);
    }

    @Override
    boolean scares(PathfinderMob other) {
        return true;
    }

    // ---------------------------------------------------------------- a morte

    /** A cabeça cai na hora; o resto do corpo é que demora. */
    @Override
    protected boolean dropsAtOnce() {
        return true;
    }

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.DEAD, this.isDeadOrDying(), 0.5F, 20.0F);
        if (!this.isDeadOrDying() || !this.level().isClientSide()) return;
        for (int i = 0; i < 5; i++) this.level().addParticle(IceParticles.BLOOD, this.getRandomX(1.0), this.getY(), this.getRandomZ(1.0), 0.0, 0.0, 0.0);
    }

    // ---------------------------------------------------------------- sons

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("gorgon_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("gorgon_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("gorgon_die");
    }

    // ---------------------------------------------------------------- objetivos

    /** Chega a quinze blocos da presa e dali dá voltas em torno dela, sem tirar os olhos. */
    private final class StareDown extends Goal {
        private static final double REACH = 15.0 * 15.0;
        private int seen, strafing = -1;
        private boolean clockwise, back;

        StareDown() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = Gorgon.this.getTarget();
            return target != null && Gorgon.this.petrifies(target);
        }

        @Override
        public void stop() {
            this.seen = 0;
            this.strafing = -1;
            Gorgon.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            Gorgon self = Gorgon.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            double distance = self.distanceToSqr(target);
            boolean sees = self.getSensing().hasLineOfSight(target);
            if (sees != this.seen > 0) this.seen = 0;
            this.seen += sees ? 1 : -1;
            if (distance <= REACH && this.seen >= 20) {
                self.getNavigation().stop();
                this.strafing++;
            } else {
                self.getNavigation().moveTo(target, 1.0);
                this.strafing = -1;
            }
            if (this.strafing >= 20) {
                if (self.random.nextFloat() < 0.3F) this.clockwise = !this.clockwise;
                if (self.random.nextFloat() < 0.3F) this.back = !this.back;
                this.strafing = 0;
            }
            if (this.strafing > -1) {
                if (distance > REACH * 0.75) this.back = false;
                else if (distance < REACH * 0.25) this.back = true;
                self.getMoveControl().strafe(this.back ? -0.5F : 0.5F, this.clockwise ? 0.5F : -0.5F);
            }
            self.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ(), self.getMaxHeadYRot(), self.getMaxHeadXRot());
        }
    }
}
