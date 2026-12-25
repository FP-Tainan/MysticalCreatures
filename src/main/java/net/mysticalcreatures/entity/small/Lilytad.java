package net.mysticalcreatures.entity.small;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.SmallBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.alex.Liquid;
import org.jspecify.annotations.Nullable;

/**
 * O lilytad: um sapinho com uma vitória-régia nas costas. Procura água de um bloco de fundura, para ali e só a flor aparece; dá para pisar
 * em cima dele. A tesoura leva a flor, que volta em um quarto de hora.
 */
public final class Lilytad extends SmallCreature implements Shearable {
    private static final int FLOWER = 18000, FAR = 16;
    private int search;

    public Lilytad(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        this.goalSelector.addGoal(3, new RandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !Lilytad.this.isSettled() && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F) {
            @Override
            public boolean canUse() {
                return !Lilytad.this.isSettled() && super.canUse();
            }
        });
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !Lilytad.this.isSettled() && super.canUse();
            }
        });
    }

    /** Já está na água rasa, com ar por cima. */
    public boolean isSettled() {
        return this.isHome(this.blockPosition());
    }

    private boolean isHome(BlockPos pos) {
        return this.level().getFluidState(pos).is(FluidTags.WATER) && this.level().getBlockState(pos.above()).isAir()
                && this.level().getBlockState(pos.below()).isFaceSturdy(this.level(), pos.below(), net.minecraft.core.Direction.UP);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.isSettled() || --this.search > 0 || !this.onGround() && !this.isInWater()) return;
        this.search = 40;
        BlockPos water = Liquid.closest(this, FAR, 8, this::isHome);
        if (water != null) this.navigation.moveTo(water.getX() + 0.5, water.getY(), water.getZ() + 0.5, 1.0);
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
        this.spawnAtLocation(level, new ItemStack(SmallBlocks.WATERLILIES.get(Math.floorMod(this.getVariant(), 3))), 0.7F);
        this.shear(FLOWER);
    }

    @Override
    protected String pose() {
        double x = this.getX() - this.xo, z = this.getZ() - this.zo;
        return new Vec3(x, 0.0, z).lengthSqr() > 2.0E-4 ? "walk" : "idle";
    }
}
