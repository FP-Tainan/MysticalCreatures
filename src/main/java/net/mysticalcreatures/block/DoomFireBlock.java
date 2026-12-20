package net.mysticalcreatures.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * O fogo que o devorador de cadáveres deixa ao morrer (Legendary Creatures): queima como o fogo de alma (2 de dano), não
 * se espalha, envelhece um pouco a cada 1,5 a 2 segundos e, velho, apaga sozinho. Só fica em cima de bloco sólido.
 */
public class DoomFireBlock extends BaseFireBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_15;

    public DoomFireBlock(Properties properties) {
        super(properties, 2.0F);
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    /** Dá para pôr fogo aqui: em cima de bloco sólido que não seja água nem outro fogo. */
    public static boolean canSurviveOn(BlockState below, BlockGetter level, BlockPos belowPos) {
        return !below.isAir() && !below.is(Blocks.FIRE) && !below.is(Blocks.SOUL_FIRE) && !(below.getBlock() instanceof DoomFireBlock)
                && !below.is(Blocks.WATER) && below.isFaceSturdy(level, belowPos, Direction.UP);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return canSurviveOn(level.getBlockState(below), level, below);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return this.canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        level.scheduleTick(pos, this, fireTickDelay(level.getRandom()));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, fireTickDelay(level.getRandom()));
        // como o fogo comum, só anda quando a regra do mundo deixa o fogo agir
        if (!level.canSpreadFireAround(pos)) return;
        if (!state.canSurvive(level, pos)) {
            level.removeBlock(pos, false);
            return;
        }
        int age = state.getValue(AGE);
        int newAge = Math.min(15, age + random.nextInt(3) / 2);
        if (age != newAge) level.setBlock(pos, state.setValue(AGE, newAge), Block.UPDATE_INVISIBLE);
        if (age == 15 && random.nextInt(4) == 0) level.removeBlock(pos, false);
    }

    private static int fireTickDelay(RandomSource random) {
        return 30 + random.nextInt(10);
    }

    @Override
    protected boolean canBurn(BlockState state) {
        return true;
    }
}
