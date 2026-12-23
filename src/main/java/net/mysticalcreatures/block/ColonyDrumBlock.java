package net.mysticalcreatures.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.DwarfColony;
import org.jspecify.annotations.Nullable;

/**
 * O tambor da colônia (Dwarfs Tyranny, fatia 14): os anões a até 64 blocos vivem em volta dele. Tocado por um jogador,
 * chama todos para perto; tocado por um anão assustado, é o alarme da vila. No original a pele do tambor vibrava.
 */
public class ColonyDrumBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape X_SHAPE = Block.box(2.0, 0.0, 0.0, 14.0, 16.0, 16.0), Z_SHAPE = Block.box(0.0, 0.0, 2.0, 16.0, 16.0, 14.0);

    public ColonyDrumBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? X_SHAPE : Z_SHAPE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level instanceof ServerLevel server) {
            strike(server, pos);
            DwarfColony.gather(server, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** A batida, ouvida a 64 blocos. */
    public static void strike(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, java.util.Objects.requireNonNull(MysticalCreatures.sound("dwarfs.drum")), SoundSource.BLOCKS, 4.0F, 1.0F);
    }
}
