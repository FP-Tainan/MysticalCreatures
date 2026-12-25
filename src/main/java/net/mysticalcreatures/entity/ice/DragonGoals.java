package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.item.IceTags;
import org.jspecify.annotations.Nullable;

/** O que o dragão resolve fazer com os pés no chão, e o jeito dele de achar caminho. */
final class DragonGoals {
    private DragonGoals() {}

    static void add(Dragon dragon, GoalSelector goals, GoalSelector targets) {
        if (!dragon.swimsWell()) goals.addGoal(0, new FloatGoal(dragon));
        goals.addGoal(1, new PetGoals.Sit(dragon));
        goals.addGoal(2, new IceMount.Mate(dragon, 1.0));
        goals.addGoal(3, new Roost(dragon));
        goals.addGoal(4, new Escort(dragon));
        // com muita fome, a comida no chão vem antes da briga
        goals.addGoal(5, new IceMount.Fetch(dragon, stack -> dragon.hunger() < 60 && dragon.foodIn(stack) > 0, () -> reach(dragon), item -> dragon.eat(item.getItem())));
        goals.addGoal(6, new Fight(dragon));
        goals.addGoal(7, new TemptGoal(dragon, 1.0, stack -> stack.is(IceTags.TEMPT_DRAGON), false) {
            @Override
            public boolean canUse() {
                return dragon.canMove() && !dragon.isFlying() && !dragon.isHovering() && super.canUse();
            }
        });
        goals.addGoal(8, new IceMount.Fetch(dragon, stack -> dragon.hunger() < 100 && dragon.foodIn(stack) > 0, () -> reach(dragon), item -> dragon.eat(item.getItem())));
        goals.addGoal(9, new Wander(dragon));
        goals.addGoal(10, new LookAtPlayerGoal(dragon, LivingEntity.class, 6.0F) {
            @Override
            public boolean canUse() {
                return !dragon.isAsleep() && dragon.canMove() && super.canUse();
            }
        });
        goals.addGoal(10, new RandomLookAroundGoal(dragon) {
            @Override
            public boolean canUse() {
                return !dragon.isAsleep() && dragon.canMove() && super.canUse();
            }
        });
        targets.addGoal(1, new PetGoals.OwnerHurt(dragon));
        targets.addGoal(2, new PetGoals.OwnerHurtBy(dragon));
        targets.addGoal(3, new HurtByTargetGoal(dragon));
        targets.addGoal(5, new Hunt(dragon));
    }

    private static double reach(Dragon dragon) {
        return Math.max(4.0, dragon.getBbWidth() * dragon.getBbWidth());
    }

    /** O selvagem caça sem parar; o domado só briga pelo dono. */
    private static final class Hunt extends NearestAttackableTargetGoal<LivingEntity> {
        private final Dragon dragon;

        Hunt(Dragon dragon) {
            super(dragon, LivingEntity.class, 5, false, false, (target, level) -> dragon.hunts(target));
            this.dragon = dragon;
        }

        @Override
        public boolean canUse() {
            return !this.dragon.isTame() && !this.dragon.isRoosting() && !this.dragon.isAsleep() && super.canUse();
        }

        @Override
        protected AABB getTargetSearchArea(double range) {
            return this.dragon.getBoundingBox().inflate(range);
        }
    }

    /** Volta para o lar na hora de dormir: de longe voando, de perto a pé. */
    private static final class Roost extends Goal {
        private final Dragon dragon;

        Roost(Dragon dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Vec3 home = this.dragon.home();
            return this.dragon.canMove() && this.dragon.isRoosting() && this.dragon.getTarget() == null && home != null && this.dragon.distanceToSqr(home) > this.dragon.getBbWidth() * this.dragon.getBbWidth();
        }

        @Override
        public void tick() {
            Vec3 home = this.dragon.home();
            if (home == null) return;
            double flat = Math.sqrt(Math.pow(this.dragon.getX() - home.x, 2.0) + Math.pow(this.dragon.getZ() - home.z, 2.0));
            boolean near = flat < 40.0;
            if (this.dragon.distanceToSqr(home) < this.dragon.getBbWidth() * this.dragon.getBbWidth() || near && this.dragon.onGround()) {
                this.dragon.land();
                this.dragon.getNavigation().moveTo(home.x, home.y, home.z, 1.0);
                return;
            }
            if (!near && !this.dragon.isFlying() && !this.dragon.isHovering()) this.dragon.takeOff();
            if (this.dragon.isFlying()) this.dragon.flight.head(home.add(0.0, near ? 0.0 : 15.0 + this.dragon.getRandom().nextInt(3), 0.0));
            this.dragon.keepFlying();
        }
    }

    /** Escolta o dono: a pé quando dá, pelo ar quando ele se afasta ou sobe. */
    private static final class Escort extends Goal {
        private final Dragon dragon;
        private @Nullable BlockPos last;

        Escort(Dragon dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.dragon.canMove() && this.dragon.getTarget() == null && this.dragon.getOwner() != null && this.dragon.petMode() == IceMount.ESCORT;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity owner = this.dragon.getOwner();
            return this.canUse() && owner != null && owner.isAlive() && (this.dragon.distanceTo(owner) > 15.0F || !this.dragon.getNavigation().isDone());
        }

        @Override
        public void start() {
            this.last = null;
        }

        @Override
        public void tick() {
            LivingEntity owner = this.dragon.getOwner();
            if (owner == null) return;
            float far = this.dragon.distanceTo(owner);
            boolean aloft = this.dragon.isFlying() || this.dragon.isHovering(), may = this.dragon.mayTakeOff();
            if (far > this.dragon.getBoundingBox().getSize() && (!aloft || !may) && (this.last == null || this.last.distSqr(owner.blockPosition()) > 9.0 || this.dragon.getNavigation().isDone())) {
                this.dragon.getNavigation().moveTo(owner, 1.0);
                this.last = owner.blockPosition();
            }
            if ((far > 30.0F || owner.getY() - this.dragon.getY() > 8.0) && !aloft && may) this.dragon.takeOff();
        }
    }

    /** Persegue a caça no chão. */
    private static final class Fight extends Goal {
        private final Dragon dragon;
        private int repath, rest;

        Fight(Dragon dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.dragon.getTarget();
            return target != null && target.isAlive() && this.dragon.canMove() && !this.dragon.isHovering() && !this.dragon.isFlying();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.dragon.getTarget();
            return target != null && target.isAlive() && !this.dragon.isHovering() && !this.dragon.isFlying();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void stop() {
            this.dragon.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = this.dragon.getTarget();
            if (target == null || !(this.dragon.level() instanceof ServerLevel level)) return;
            this.dragon.getLookControl().setLookAt(target, 30.0F, 30.0F);
            double far = this.dragon.distanceToSqr(target);
            if (--this.repath <= 0) {
                this.repath = 10 + (far > 1024.0 ? 10 : far > 256.0 ? 5 : 0) + this.dragon.getRandom().nextInt(7);
                this.dragon.getNavigation().moveTo(target, 1.5);
            }
            if (this.rest > 0) this.rest--;
            double reach = 4.0 * this.dragon.getBbWidth() * this.dragon.getBbWidth() + target.getBbWidth();
            if (far > reach) this.dragon.closeIn(target, 1.5);
            if (far > reach || this.rest > 0) return;
            this.rest = 20;
            this.dragon.doHurtTarget(level, target);
        }
    }

    private static final class Wander extends Goal {
        private final Dragon dragon;

        Wander(Dragon dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.dragon.canMove() && !this.dragon.isFlying() && !this.dragon.isHovering() && this.dragon.getRandom().nextInt(reducedTickDelay(20)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.dragon.getNavigation().isDone();
        }

        @Override
        public void start() {
            Vec3 to = DefaultRandomPos.getPos(this.dragon, 10, 7);
            if (to != null) this.dragon.getNavigation().moveTo(to.x, to.y, to.z, 1.0);
        }
    }

    /**
     * O caminho do dragão: para um corpo de cinco blocos quase nada é passagem, então o cálculo o vê com até três de largura e quatro
     * de altura, e o que ele é capaz de quebrar conta como vão.
     */
    static final class Way extends GroundPathNavigation {
        private static final float LONGEST = 48.0F;
        private final Dragon dragon;

        Way(Dragon dragon, Level level) {
            super(dragon, level);
            this.dragon = dragon;
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            this.nodeEvaluator = new Eyes();
            // o alcance da caça é de 128 blocos; o caminho não precisa ser
            return new PathFinder(this.nodeEvaluator, Math.min(maxVisitedNodes, 1024));
        }

        @Override
        protected @Nullable Path createPath(Set<BlockPos> targets, int radiusOffset, boolean above, int reachRange, float maxPathLength) {
            return super.createPath(targets, radiusOffset, above, reachRange, Math.min(maxPathLength, LONGEST));
        }

        @Override
        public @Nullable Path createPath(BlockPos pos, int reachRange) {
            Vec3 way = Vec3.atBottomCenterOf(pos).subtract(this.mob.position());
            double far = way.length();
            // de longe, vai por etapas
            return super.createPath(far > LONGEST ? BlockPos.containing(this.mob.position().add(way.scale((LONGEST - 8.0F) / far))) : pos, reachRange);
        }
    }

    private static final class Eyes extends WalkNodeEvaluator {
        @Override
        public void prepare(PathNavigationRegion level, Mob entity) {
            super.prepare(level, entity);
            this.entityWidth = this.entityDepth = Math.clamp(this.entityWidth, 1, 3);
            this.entityHeight = Math.clamp(this.entityHeight, 1, 4);
        }

        @Override
        public PathType getPathType(PathfindingContext context, int x, int y, int z) {
            PathType type = super.getPathType(context, x, y, z);
            if (type != PathType.BLOCKED && type != PathType.LEAVES && type != PathType.FENCE || !(this.mob instanceof Dragon dragon) || y < dragon.getY()) return type;
            BlockPos pos = new BlockPos(x, y, z);
            return dragon.mayBreak(pos, context.getBlockState(pos)) ? PathType.OPEN : type;
        }
    }
}
