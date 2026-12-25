package net.mysticalcreatures.entity.small;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.alex.Liquid;
import net.mysticalcreatures.item.SmallItems;
import org.jspecify.annotations.Nullable;

/**
 * O minipad: uma folha de nenúfar com pernas, que boia nos brejos aos bandos. De noite a flor dele acende e solta pólen; tosquiado de
 * noite, dá a flor acesa.
 */
public final class Minipad extends SmallCreature implements Shearable {
    private static final int GLOWING = NEXT, FLOWER = 18000;
    private int search;

    public Minipad(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        this.goalSelector.addGoal(3, new RandomStrollGoal(this, 1.0, 90));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    // ---------------------------------------------------------------- boiar

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            public boolean isStableDestination(BlockPos pos) {
                return this.level.getFluidState(pos).is(FluidTags.WATER) || super.isStableDestination(pos);
            }
        };
    }

    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return fluid.is(FluidTags.WATER);
    }

    @Override
    public VoxelShape getLiquidCollisionShape() {
        return Block.column(16.0, 0.0, 8.0);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Firme como um bloco. */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return this.isAlive();
    }

    @Override
    protected void tickBody() {
        super.tickBody();
        if (this.level().isClientSide()) {
            if (!this.isGlowing() || this.isShorn()) return;
            if (this.random.nextInt(10) == 0) this.pollen(0.25, this.getY() + 0.8, 0.05);
            if (this.random.nextInt(14) == 0) this.pollen(12.0, this.getY() + 3.75, 3.75);
            return;
        }
        if (!this.isInWater()) return;
        if (CollisionContext.of(this).isAbove(this.getLiquidCollisionShape(), this.blockPosition(), true) && !this.level().getFluidState(this.blockPosition().above()).is(FluidTags.WATER)) this.setOnGround(true);
        else this.setDeltaMovement(this.getDeltaMovement().scale(0.5).add(0.0, 0.1, 0.0));
    }

    private void pollen(double wide, double y, double high) {
        this.level().addParticle(SmallEffects.MINIPAD_POLLEN.get(Math.floorMod(this.getVariant(), 3)), this.getX() + (this.random.nextDouble() * 2.0 - 1.0) * wide, y + (this.random.nextDouble() * 2.0 - 1.0) * high,
                this.getZ() + (this.random.nextDouble() * 2.0 - 1.0) * wide, 0.0, 0.0, 0.0);
    }

    // ---------------------------------------------------------------- a cabeça

    public boolean isGlowing() {
        return this.marked(GLOWING);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 20 == 0) this.mark(GLOWING, level.isDarkOutside());
        if (this.isInWater() || --this.search > 0 || !this.navigation.isDone()) return;
        this.search = 100;
        BlockPos water = Liquid.closest(this, 12, 6, pos -> this.level().getFluidState(pos).is(FluidTags.WATER) && this.level().getBlockState(pos.above()).isAir());
        if (water != null) this.navigation.moveTo(water.getX() + 0.5, water.getY() + 0.5, water.getZ() + 0.5, 1.0);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        InteractionResult result = this.clip(player, hand);
        return result != null ? result : super.mobInteract(player, hand);
    }

    @Override
    public boolean readyForShearing() {
        return this.isAlive() && !this.isShorn();
    }

    @Override
    public void shear(ServerLevel level, SoundSource source, ItemStack tool) {
        level.playSound(null, this, SoundEvents.SHEEP_SHEAR, source, 1.0F, 1.0F);
        this.spawnAtLocation(level, new ItemStack((level.isDarkOutside() ? SmallItems.GLOWING_FLOWERS : SmallItems.FLOWERS).get(Math.floorMod(this.getVariant(), 3))), 0.7F);
        this.shear(FLOWER);
    }

    // ---------------------------------------------------------------- pose e voz

    @Override
    protected String pose() {
        return this.isInWater() ? this.moves() ? "swim" : "float" : this.moves() ? "walk" : "idle";
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.say(this.isInWater() ? "minipad_swim" : "minipad_step", 0.15F, 1.0F);
    }

    @Override
    protected @Nullable SoundEvent getSwimSound() {
        return smallSound("minipad_swim");
    }
}
