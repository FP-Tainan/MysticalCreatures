package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;

/** O creeper festeiro: não explode, joga dinamites pequenas de longe e recua quando a presa chega perto. O fogo não o fere. */
public class FestiveCreeper extends PrimCreeper {
    public FestiveCreeper(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.petGoals();
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new ThrowTnt(this));
        this.goalSelector.addGoal(3, new BackOff(this));
        this.goalSelector.addGoal(4, new AvoidEntityGoal<>(this, Ocelot.class, 6.0F, 1.0, 1.2));
        this.goalSelector.addGoal(4, new AvoidEntityGoal<>(this, Cat.class, 6.0F, 1.0, 1.2));
        this.goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(3, new WildHunt(this, () -> true));
        this.targetSelector.addGoal(4, new HurtByTargetGoal(this));
    }

    /** O pavio dele nunca acende. */
    @Override
    protected boolean holdsFuse() {
        return true;
    }

    void toss(ServerLevel level, LivingEntity target) {
        SmallTnt tnt = new SmallTnt(level, this, this.isPowered() ? 3.0F : 1.5F);
        tnt.setPos(this.position());
        tnt.setDeltaMovement(lob(this.position(), target));
        level.addFreshEntity(tnt);
        this.playSound(SoundEvents.TNT_PRIMED, 1.0F, this.getVoicePitch());
    }

    private static final class ThrowTnt extends Goal {
        private final FestiveCreeper creeper;
        private int wait;

        ThrowTnt(FestiveCreeper creeper) {
            this.creeper = creeper;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.creeper.getTarget();
            if (!huntable(target) || this.creeper.isInSittingPose()) return false;
            double distance = this.creeper.distanceToSqr(target);
            return distance > 4.0 && distance < 144.0 && this.creeper.hasLineOfSight(target);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            this.wait = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = this.creeper.getTarget();
            if (target == null || --this.wait > 0 || !(this.creeper.level() instanceof ServerLevel level)) return;
            this.creeper.getLookControl().setLookAt(target, 60.0F, 30.0F);
            this.creeper.toss(level, target);
            this.wait = 60;
        }
    }

    /** Mantém sete blocos e meio de distância da presa. */
    private static final class BackOff extends Goal {
        private final FestiveCreeper creeper;

        BackOff(FestiveCreeper creeper) {
            this.creeper = creeper;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.creeper.getTarget();
            return huntable(target) && this.creeper.distanceToSqr(target) < 56.25;
        }

        @Override
        public void tick() {
            LivingEntity target = this.creeper.getTarget();
            if (target == null || !this.creeper.getNavigation().isDone()) return;
            Vec3 away = DefaultRandomPos.getPosAway(this.creeper, 8, 4, target.position());
            if (away != null) this.creeper.getNavigation().moveTo(away.x, away.y, away.z, 1.0);
        }

        @Override
        public void stop() {
            this.creeper.getNavigation().stop();
        }
    }
}
