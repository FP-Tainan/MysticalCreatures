package net.mysticalcreatures.entity;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import org.jspecify.annotations.Nullable;

/** As metas das montarias, na ordem e com as prioridades do original ({@code MountEntity} e {@code MountGoals}). */
public final class MountGoals {
    private MountGoals() {}

    static void register(MountCreature mob, GoalSelector goals, GoalSelector targets) {
        Kind kind = mob.kind();
        Kind.Mount mount = java.util.Objects.requireNonNull(kind.mount);
        boolean playerHostile = kind.temper == Kind.Temper.HOSTILE;
        boolean hostile = playerHostile || !mount.prey.isEmpty() || mount.battles;
        if (mount.style != Kind.Mount.Style.SWIM) goals.addGoal(0, new FloatGoal(mob));
        // sem nenhuma hostilidade, foge em pânico quando apanha
        if (!hostile) goals.addGoal(1, new PanicGoal(mob, 1.25));
        goals.addGoal(2, new Breed(mob));
        goals.addGoal(3, new Sit(mob));
        goals.addGoal(4, new FollowParent(mob));
        goals.addGoal(5, new MeleeAttackGoal(mob, 1.2, true));
        if (mount.flees) {
            goals.addGoal(5, new AvoidEntityGoal<>(mob, Player.class, 16.0F, 2.0 * mount.configSpeed, 4.0 * mount.configSpeed, e -> !mob.isTame()));
        }
        goals.addGoal(6, new PetGoals.Follow(mob, 1.0, 10.0F, 2.0F));
        goals.addGoal(7, new Wander(mob));
        if (mount.style == Kind.Mount.Style.FLY) goals.addGoal(7, new FlyAround(mob));
        if (mount.style == Kind.Mount.Style.SWIM) goals.addGoal(7, new RandomSwimmingGoal(mob, 1.0, 40));
        if (!mount.seeks.isEmpty()) goals.addGoal(7, new SeekBlock(mob, mount.seeks));
        goals.addGoal(14, new LookAtPlayerGoal(mob, Player.class, 20.0F));
        goals.addGoal(15, new LookAtPlayerGoal(mob, LivingEntity.class, 20.0F));
        goals.addGoal(16, new RandomLookAroundGoal(mob));

        if (mount.battles) {
            targets.addGoal(3, new PetGoals.OwnerHurtBy(mob));
            targets.addGoal(3, new PetGoals.OwnerHurt(mob));
        }
        // revanche (menos contra o dono), para quem tem alguma hostilidade
        MountCreature self = mob;
        if (hostile) targets.addGoal(3, new HurtByTargetGoal(mob) {
            @Override
            public boolean canUse() {
                LivingEntity attacker = self.getLastHurtByMob();
                return super.canUse() && attacker != null && !self.isOwnedBy(attacker);
            }
        });
        // jogadores e presas, só enquanto selvagem
        if (playerHostile) targets.addGoal(4, new NearestAttackableTargetGoal<>(mob, Player.class, 10, true, false, (target, level) -> !mob.isTame()));
        if (!mount.prey.isEmpty()) {
            targets.addGoal(5, new NearestAttackableTargetGoal<>(mob, LivingEntity.class, 10, false, false,
                    (target, level) -> !mob.isTame() && mount.prey.contains(target.getType())));
        }
        // a geckotoa vai atrás de boneco de neve e de quem leva abóbora ou comida
        if (kind.id.equals("ground_lizard")) {
            targets.addGoal(4, new NearestAttackableTargetGoal<>(mob, LivingEntity.class, 10, true, false, (target, level) -> !mob.isTame() && wantsPumpkin(target)));
        }
    }

    /** Boneco de neve com abóbora, ou alguém com abóbora, abóbora esculpida ou comida na mão ou no corpo. */
    static boolean wantsPumpkin(LivingEntity target) {
        if (target instanceof SnowGolem golem && golem.hasPumpkin()) return true;
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.VALUES) {
            ItemStack stack = target.getItemBySlot(slot);
            if (stack.is(Items.PUMPKIN) || stack.is(Items.CARVED_PUMPKIN) || stack.has(net.minecraft.core.component.DataComponents.FOOD)) return true;
        }
        return false;
    }

    /** Fica parada enquanto está sentada ou dormindo (pelo ciclo ou pela ordem do dono). */
    static final class Sit extends Goal {
        private final MountCreature mob;

        Sit(MountCreature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.mob.isInSittingPose() && !this.mob.isVehicle() && !this.mob.isFlying() && !this.mob.isInWater();
        }

        @Override
        public void start() {
            this.mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            this.mob.getNavigation().stop();
        }
    }

    /** Vaga num quadrado de 16 × 16 em volta da casa (a selvagem, e a domada que o dono deixou vagar). */
    static final class Wander extends Goal {
        private final MountCreature mob;
        private double x, y, z;

        Wander(MountCreature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.mob.isVehicle() || this.mob.isFollowing() || this.mob.isInSittingPose() || this.mob.isFlying()) return false;
            if (this.mob.getRandom().nextInt(this.adjustedTickDelay(50)) != 0) return false;
            Vec3 home = this.mob.home();
            for (int attempt = 0; attempt < 10; attempt++) {
                BlockPos pos = BlockPos.containing(home.x + this.mob.getRandom().nextInt(17) - 8, home.y + this.mob.getRandom().nextInt(7) - 3,
                        home.z + this.mob.getRandom().nextInt(17) - 8);
                if (this.mob.getNavigation().createPath(pos, 0) != null) {
                    this.x = pos.getX() + 0.5;
                    this.y = pos.getY();
                    this.z = pos.getZ() + 0.5;
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.mob.getNavigation().isDone() && !this.mob.isVehicle() && !this.mob.isInSittingPose();
        }

        @Override
        public void start() {
            this.mob.getNavigation().moveTo(this.x, this.y, this.z, 1.0);
        }
    }

    /** Voando, vai a pontos no ar a até 30 blocos da casa; pousando, a pontos perto do chão. */
    static final class FlyAround extends Goal {
        private final MountCreature mob;

        FlyAround(MountCreature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.mob.isFlying() || this.mob.isVehicle()) return false;
            net.minecraft.world.entity.ai.control.MoveControl control = this.mob.getMoveControl();
            if (!control.hasWanted()) return true;
            double dx = control.getWantedX() - this.mob.getX(), dy = control.getWantedY() - this.mob.getY(), dz = control.getWantedZ() - this.mob.getZ();
            double distance = dx * dx + dy * dy + dz * dz;
            return distance < 1.0 || distance > 3600.0;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            Vec3 target = this.pick();
            this.mob.getMoveControl().setWantedPosition(target.x, target.y, target.z, 1.0);
        }

        private Vec3 pick() {
            var random = this.mob.getRandom();
            Vec3 home = this.mob.home();
            if (this.mob.isLanding()) {
                // descendo: um ponto logo abaixo, perto de onde está
                BlockPos ground = this.mob.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        BlockPos.containing(this.mob.getX() + random.nextInt(9) - 4, 0, this.mob.getZ() + random.nextInt(9) - 4));
                return new Vec3(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5);
            }
            double x = home.x + (random.nextFloat() * 2.0F - 1.0F) * 30.0F;
            double z = home.z + (random.nextFloat() * 2.0F - 1.0F) * 30.0F;
            BlockPos ground = this.mob.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(x, 0, z));
            double y = Math.max(ground.getY() + 4.0, home.y + random.nextInt(16) - 4);
            return new Vec3(x, Math.min(y, ground.getY() + 24.0), z);
        }
    }

    /** Vai até um dos blocos procurados (as tochas da mariposa) e fica olhando para ele. */
    static final class SeekBlock extends Goal {
        private final MountCreature mob;
        private final List<Block> blocks;
        private @Nullable BlockPos target;
        private int ticks;

        SeekBlock(MountCreature mob, List<Block> blocks) {
            this.mob = mob;
            this.blocks = blocks;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.mob.isVehicle() || this.mob.isFollowing() || this.mob.isInSittingPose() || this.mob.getTarget() != null) return false;
            if (this.mob.getRandom().nextInt(this.adjustedTickDelay(40)) != 0) return false;
            this.target = this.find();
            return this.target != null;
        }

        private @Nullable BlockPos find() {
            BlockPos center = this.mob.blockPosition();
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-12, -4, -12), center.offset(12, 4, 12))) {
                BlockState state = this.mob.level().getBlockState(pos);
                if (!this.blocks.contains(state.getBlock())) continue;
                double distance = pos.distSqr(center);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = pos.immutable();
                }
            }
            return best;
        }

        @Override
        public boolean canContinueToUse() {
            return this.target != null && this.ticks < 400 && !this.mob.isVehicle() && this.mob.getTarget() == null
                    && this.blocks.contains(this.mob.level().getBlockState(this.target).getBlock());
        }

        @Override
        public void start() {
            this.ticks = 0;
            if (this.target != null) this.mob.getNavigation().moveTo(this.target.getX() + 0.5, this.target.getY(), this.target.getZ() + 0.5, 1.1);
        }

        @Override
        public void tick() {
            this.ticks++;
            if (this.target == null) return;
            this.mob.getLookControl().setLookAt(this.target.getX() + 0.5, this.target.getY() + 0.5, this.target.getZ() + 0.5);
            if (this.mob.getNavigation().isDone() && this.target.distToCenterSqr(this.mob.position()) > 9.0 && this.ticks % 20 == 0) {
                this.mob.getNavigation().moveTo(this.target.getX() + 0.5, this.target.getY(), this.target.getZ() + 0.5, 1.1);
            }
        }

        @Override
        public void stop() {
            this.target = null;
            this.mob.getNavigation().stop();
        }

        /** O bloco que ela está procurando agora; null = nenhum. */
        public @Nullable BlockPos target() {
            return this.target;
        }
    }

    /** Duas do mesmo tipo, domadas, adultas, de vida cheia e no amor se procuram; juntas por 3 segundos, nasce o filhote. */
    static final class Breed extends Goal {
        private final MountCreature mob;
        private @Nullable MountCreature partner;
        private int loveTime;

        Breed(MountCreature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!this.mob.canMate()) return false;
            this.partner = this.find();
            return this.partner != null;
        }

        private @Nullable MountCreature find() {
            MountCreature best = null;
            double bestDistance = Double.MAX_VALUE;
            for (MountCreature other : this.mob.level().getEntitiesOfClass(MountCreature.class, this.mob.getBoundingBox().inflate(8.0),
                    other -> other != this.mob && other.getType() == this.mob.getType() && other.canMate())) {
                double distance = this.mob.distanceToSqr(other);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = other;
                }
            }
            return best;
        }

        @Override
        public boolean canContinueToUse() {
            return this.partner != null && this.partner.isAlive() && this.partner.canMate() && this.mob.canMate() && this.loveTime < 60;
        }

        @Override
        public void stop() {
            this.partner = null;
            this.loveTime = 0;
        }

        @Override
        public void tick() {
            if (this.partner == null) return;
            this.mob.getLookControl().setLookAt(this.partner, 10.0F, this.mob.getMaxHeadXRot());
            this.mob.getNavigation().moveTo(this.partner, 1.0);
            this.loveTime++;
            if (this.loveTime >= this.adjustedTickDelay(60) && this.mob.distanceToSqr(this.partner) < 9.0 + this.mob.getBbWidth() * this.mob.getBbWidth()
                    && this.mob.level() instanceof ServerLevel level) {
                this.mob.breedWith(level, this.partner);
            }
        }
    }

    /** O filhote anda atrás de um adulto do mesmo tipo. */
    static final class FollowParent extends Goal {
        private final MountCreature mob;
        private @Nullable MountCreature parent;
        private int recalc;

        FollowParent(MountCreature mob) {
            this.mob = mob;
        }

        @Override
        public boolean canUse() {
            if (!this.mob.isBaby() || this.mob.isFollowing() || this.mob.isInSittingPose()) return false;
            MountCreature best = null;
            double bestDistance = Double.MAX_VALUE;
            for (MountCreature other : this.mob.level().getEntitiesOfClass(MountCreature.class, this.mob.getBoundingBox().inflate(8.0, 4.0, 8.0),
                    other -> other.getType() == this.mob.getType() && !other.isBaby())) {
                double distance = this.mob.distanceToSqr(other);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = other;
                }
            }
            if (best == null || bestDistance < 9.0) return false;
            this.parent = best;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.parent == null || !this.parent.isAlive() || !this.mob.isBaby()) return false;
            double distance = this.mob.distanceToSqr(this.parent);
            return distance >= 9.0 && distance <= 256.0;
        }

        @Override
        public void start() {
            this.recalc = 0;
        }

        @Override
        public void stop() {
            this.parent = null;
        }

        @Override
        public void tick() {
            if (--this.recalc <= 0 && this.parent != null) {
                this.recalc = this.adjustedTickDelay(10);
                this.mob.getNavigation().moveTo(this.parent, 1.0);
            }
        }
    }
}
