package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.MyrmexBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.MyrmexItems;
import org.jspecify.annotations.Nullable;

/** A operária: de dia sai, colhe e junta o que acha; guarda tudo nos casulos do celeiro, e leva ovos e filhotes ao berçário. */
public class MyrmexWorker extends Myrmex {
    static final TagKey<Block> HARVEST = TagKey.create(Registries.BLOCK, MysticalCreatures.id("myrmex_harvestables"));
    private static final int SEARCH = 12;

    public MyrmexWorker(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setGuaranteedDrop(EquipmentSlot.MAINHAND);
    }

    @Override
    protected int rank() {
        return 0;
    }

    /** Só briga quem foi atacado: caçar é serviço de soldado. */
    @Override
    protected boolean hunts() {
        return false;
    }

    public final boolean isLoaded() {
        return !this.getMainHandItem().isEmpty() || this.isVehicle();
    }

    @Override
    protected void registerDuties() {
        this.goalSelector.addGoal(2, new Errand(1.0, this::isVehicle, nest -> nest.nearest(Nest.Spot.NURSERY, this.position()), this::ejectPassengers));
        this.goalSelector.addGoal(2, new Errand(1.0, () -> !this.getMainHandItem().isEmpty(), nest -> nest.nearest(Nest.Spot.FOOD, this.position()), this::store));
        this.goalSelector.addGoal(3, new Nurse());
        this.goalSelector.addGoal(3, new Gather());
        this.goalSelector.addGoal(4, this.homecoming(1.0, () -> !this.isDaytime()));
        this.goalSelector.addGoal(4, new Harvest());
        this.goalSelector.addGoal(5, this.outing(1.0, () -> this.isDaytime() && !this.isLoaded()));
        this.goalSelector.addGoal(7, this.stroll(0.8, () -> true));
        this.goalSelector.addGoal(8, new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return MyrmexWorker.this.isDaytime() && !MyrmexWorker.this.isInside() && super.canUse();
            }
        });
    }

    /** Põe o que traz num casulo do celeiro; cheio ou sem casulo, deixa no chão da sala. */
    final void store() {
        ItemStack load = this.getMainHandItem();
        if (load.isEmpty()) return;
        for (BlockPos pos : BlockPos.withinBoxByManhattanDistance(this.blockPosition(), 6, 3, 6)) {
            if (!(this.level().getBlockState(pos).getBlock() instanceof MyrmexBlocks.Cocoon) || !(this.level().getBlockEntity(pos) instanceof Container cocoon)) continue;
            load = net.minecraft.world.level.block.entity.HopperBlockEntity.addItem(null, cocoon, load, null);
            if (load.isEmpty()) break;
        }
        if (!load.isEmpty() && this.level() instanceof ServerLevel level) this.spawnAtLocation(level, load);
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.6F, 1.0F);
    }

    private void load(ItemStack stack) {
        this.setItemSlot(EquipmentSlot.MAINHAND, stack);
        this.setGuaranteedDrop(EquipmentSlot.MAINHAND);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && damage >= 1.0F && this.isGrown()) {
            this.ejectPassengers();
            if (this.isAlive() && !this.getMainHandItem().isEmpty()) {
                this.spawnAtLocation(level, this.getMainHandItem());
                this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
        }
        return hurt;
    }

    /** A carga vai na boca, à frente do corpo. */
    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        Vec3 mouth = this.ahead(1.05, 0.0, 0.25);
        move.accept(passenger, mouth.x, mouth.y, mouth.z);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    /** Um serviço que consiste em ir até uma coisa e fazer algo com ela. */
    private abstract class Reach<T> extends Goal {
        protected @Nullable T goal;
        private int spent;

        Reach() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        protected abstract @Nullable T find();

        protected abstract boolean stands(T goal);

        protected abstract Vec3 place(T goal);

        protected abstract double range();

        protected abstract void arrive(T goal);

        @Override
        public boolean canUse() {
            if (MyrmexWorker.this.isLoaded() || MyrmexWorker.this.getTarget() != null || MyrmexWorker.this.getTradingPlayer() != null || MyrmexWorker.this.random.nextInt(reducedTickDelay(20)) != 0) return false;
            this.goal = this.find();
            return this.goal != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.goal != null && this.spent < 300 && this.stands(this.goal) && !MyrmexWorker.this.isLoaded() && MyrmexWorker.this.getTarget() == null;
        }

        @Override
        public void start() {
            this.spent = 0;
        }

        @Override
        public void stop() {
            this.goal = null;
            MyrmexWorker.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.goal == null) return;
            Vec3 at = this.place(this.goal);
            MyrmexWorker.this.getLookControl().setLookAt(at.x, at.y, at.z);
            if (MyrmexWorker.this.getBoundingBox().inflate(this.range()).contains(at)) {
                this.arrive(this.goal);
                this.goal = null;
            } else if (this.spent++ % 10 == 0) {
                MyrmexWorker.this.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
                net.minecraft.world.level.pathfinder.Path path = MyrmexWorker.this.getNavigation().getPath();
                // o que está atrás de uma parede ela larga logo
                if (path == null || !path.canReach()) this.spent += 20;
            }
        }
    }

    /** Os ovos e filhotes que ficaram fora do berçário. */
    private final class Nurse extends Reach<Entity> {
        @Override
        protected @Nullable Entity find() {
            Nest nest = MyrmexWorker.this.nest();
            if (nest == null || nest.nearest(Nest.Spot.NURSERY, MyrmexWorker.this.position()) < 0) return null;
            List<Entity> young = MyrmexWorker.this.level().getEntities(MyrmexWorker.this, MyrmexWorker.this.getBoundingBox().inflate(16.0, 6.0, 16.0), this::stands);
            return young.stream().min(java.util.Comparator.comparingDouble(MyrmexWorker.this::distanceToSqr)).orElse(null);
        }

        @Override
        protected boolean stands(Entity young) {
            Nest nest = MyrmexWorker.this.nest();
            if (nest == null || !young.isAlive() || young.isPassenger() || !MyrmexWorker.this.isHiveMate(young) || young instanceof Myrmex mate && mate.isGrown()) return false;
            int bed = nest.nearest(Nest.Spot.NURSERY, young.position());
            return bed >= 0 && nest.at(bed).distanceToSqr(young.position()) > 36.0;
        }

        @Override
        protected Vec3 place(Entity young) {
            return young.position();
        }

        @Override
        protected double range() {
            return 1.2;
        }

        @Override
        protected void arrive(Entity young) {
            young.startRiding(MyrmexWorker.this, true, true);
        }
    }

    /** O que está largado por perto; resina dada por um jogador é presente para a colônia. */
    private final class Gather extends Reach<ItemEntity> {
        @Override
        protected @Nullable ItemEntity find() {
            List<ItemEntity> all = MyrmexWorker.this.level().getEntitiesOfClass(ItemEntity.class, MyrmexWorker.this.getBoundingBox().inflate(SEARCH, 4.0, SEARCH), this::stands);
            return all.stream().min(java.util.Comparator.comparingDouble(MyrmexWorker.this::distanceToSqr)).orElse(null);
        }

        @Override
        protected boolean stands(ItemEntity item) {
            // o que já está no celeiro fica onde está
            Nest nest = MyrmexWorker.this.nest();
            if (!item.isAlive() || item.hasPickUpDelay() || nest == null) return false;
            int food = nest.nearest(Nest.Spot.FOOD, item.position());
            return food < 0 || nest.at(food).distanceToSqr(item.position()) > 36.0;
        }

        @Override
        protected Vec3 place(ItemEntity item) {
            return item.position();
        }

        @Override
        protected double range() {
            return 1.2;
        }

        @Override
        protected void arrive(ItemEntity item) {
            ItemStack stack = item.getItem();
            Hive hive = MyrmexWorker.this.hive();
            ItemStack load = stack.copy();
            MyrmexWorker.this.take(item, stack.getCount());
            MyrmexWorker.this.load(load);
            item.discard();
            if (hive != null && load.is(MyrmexItems.RESIN_TAG) && item.getOwner() instanceof Player giver) {
                hive.regard(giver, 5);
                MyrmexWorker.this.heal(5.0F);
                MyrmexWorker.this.puff(ParticleTypes.HEART, 4);
            }
        }
    }

    /** Corta a planta que achar e fica com o que ela dá. */
    private final class Harvest extends Reach<BlockPos> {
        @Override
        protected @Nullable BlockPos find() {
            if (!(MyrmexWorker.this.level() instanceof ServerLevel level) || !level.getGameRules().get(GameRules.MOB_GRIEFING) || !MyrmexWorker.this.isDaytime() || MyrmexWorker.this.isInside() || MyrmexWorker.this.hive() == null) return null;
            BlockPos from = MyrmexWorker.this.blockPosition();
            for (int i = 0; i < 60; i++) {
                BlockPos pos = from.offset(MyrmexWorker.this.random.nextInt(SEARCH * 2 + 1) - SEARCH, MyrmexWorker.this.random.nextInt(5) - 1, MyrmexWorker.this.random.nextInt(SEARCH * 2 + 1) - SEARCH);
                if (this.stands(pos)) return pos;
            }
            return null;
        }

        @Override
        protected boolean stands(BlockPos pos) {
            return MyrmexWorker.this.level().getBlockState(pos).is(HARVEST);
        }

        @Override
        protected Vec3 place(BlockPos pos) {
            return Vec3.atCenterOf(pos);
        }

        @Override
        protected double range() {
            return 1.8;
        }

        @Override
        protected void arrive(BlockPos pos) {
            if (!(MyrmexWorker.this.level() instanceof ServerLevel level)) return;
            BlockState state = level.getBlockState(pos);
            List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), MyrmexWorker.this, ItemStack.EMPTY);
            level.destroyBlock(pos, false, MyrmexWorker.this);
            MyrmexWorker.this.cry("myrmex_bite", 1.0F, 1.0F);
            for (ItemStack drop : drops) {
                if (drop.isEmpty()) continue;
                if (MyrmexWorker.this.getMainHandItem().isEmpty()) MyrmexWorker.this.load(drop);
                else Block.popResource(level, pos, drop);
            }
        }
    }
}
