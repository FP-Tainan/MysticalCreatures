package net.mysticalcreatures.entity;

import java.util.EnumSet;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.level.pathfinder.PathType;
import org.jspecify.annotations.Nullable;

/**
 * As metas dos bichos de estimação do jogo (sentar, seguir o dono, defender o dono e atacar quem ele ataca), refeitas
 * para a {@link Creature}, que não é um animal domável do jogo.
 */
public final class PetGoals {
    private PetGoals() {}

    /** Senta quando o dono manda (e fica sentada até ele mandar levantar). */
    public static final class Sit extends Goal {
        private final Creature mob;

        public Sit(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.JUMP, Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.mob.isTame() || !this.mob.isOrderedToSit() || this.mob.isInWater()) return false;
            // quem voa senta no ar, como o fantasma do original
            return this.mob.onGround() || this.mob.kind().move == net.mysticalcreatures.Kind.Move.FLY;
        }

        @Override
        public boolean canContinueToUse() {
            return this.mob.isOrderedToSit();
        }

        @Override
        public void start() {
            this.mob.getNavigation().stop();
            this.mob.setTarget(null);
            this.mob.setInSittingPose(true);
        }

        @Override
        public void stop() {
            this.mob.setInSittingPose(false);
        }
    }

    /** Segue o dono quando ele se afasta mais que {@code start} e para a {@code stop}; longe demais, se teleporta. */
    public static final class Follow extends Goal {
        private final Creature mob;
        private final double speed;
        private final float start, stop;
        private @Nullable LivingEntity owner;
        private int recalc;
        private float oldWaterCost;

        public Follow(Creature mob, double speed, float start, float stop) {
            this.mob = mob;
            this.speed = speed;
            this.start = start;
            this.stop = stop;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = this.mob.getOwner();
            if (owner == null || this.mob.unableToMoveToOwner() || !this.mob.followsOwner()) return false;
            if (this.mob.distanceToSqr(owner) < this.start * this.start) return false;
            this.owner = owner;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.owner == null || this.mob.getNavigation().isDone() || this.mob.unableToMoveToOwner() || !this.mob.followsOwner()) return false;
            return this.mob.distanceToSqr(this.owner) > this.stop * this.stop;
        }

        @Override
        public void start() {
            this.recalc = 0;
            this.oldWaterCost = this.mob.getPathfindingMalus(PathType.WATER);
            this.mob.setPathfindingMalus(PathType.WATER, 0.0F);
        }

        @Override
        public void stop() {
            this.owner = null;
            this.mob.getNavigation().stop();
            this.mob.setPathfindingMalus(PathType.WATER, this.oldWaterCost);
        }

        @Override
        public void tick() {
            if (this.owner == null) return;
            boolean far = this.mob.shouldTryTeleportToOwner();
            if (!far) this.mob.getLookControl().setLookAt(this.owner, 10.0F, this.mob.getMaxHeadXRot());
            if (--this.recalc <= 0) {
                this.recalc = this.adjustedTickDelay(10);
                if (far) this.mob.tryToTeleportToOwner();
                else this.mob.getNavigation().moveTo(this.owner, this.speed);
            }
        }
    }

    /** Ataca quem feriu o dono. */
    public static final class OwnerHurtBy extends TargetGoal {
        private final Creature pet;
        private @Nullable LivingEntity attacker;
        private int timestamp;

        public OwnerHurtBy(Creature pet) {
            super(pet, false);
            this.pet = pet;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!this.pet.isTame() || this.pet.isOrderedToSit()) return false;
            LivingEntity owner = this.pet.getOwner();
            if (owner == null) return false;
            DamageSource last = owner.getLastDamageSource(100);
            if (last == null || last.is(DamageTypeTags.NO_WOLF_RETALIATION)) return false;
            this.attacker = owner.getLastHurtByMob();
            return owner.getLastHurtByMobTimestamp() != this.timestamp && this.canAttack(this.attacker, TargetingConditions.DEFAULT)
                    && this.pet.wantsToAttack(this.attacker, owner);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.attacker);
            LivingEntity owner = this.pet.getOwner();
            if (owner != null) this.timestamp = owner.getLastHurtByMobTimestamp();
            super.start();
        }
    }

    /** Ataca quem o dono atacou. */
    public static final class OwnerHurt extends TargetGoal {
        private final Creature pet;
        private @Nullable LivingEntity victim;
        private int timestamp;

        public OwnerHurt(Creature pet) {
            super(pet, false);
            this.pet = pet;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!this.pet.isTame() || this.pet.isOrderedToSit()) return false;
            LivingEntity owner = this.pet.getOwner();
            if (owner == null) return false;
            this.victim = owner.getLastHurtMob();
            return owner.getLastHurtMobTimestamp() != this.timestamp && this.canAttack(this.victim, TargetingConditions.DEFAULT)
                    && this.pet.wantsToAttack(this.victim, owner);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.victim);
            LivingEntity owner = this.pet.getOwner();
            if (owner != null) this.timestamp = owner.getLastHurtMobTimestamp();
            super.start();
        }
    }
}
