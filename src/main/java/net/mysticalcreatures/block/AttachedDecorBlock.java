package net.mysticalcreatures.block;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Enfeite preso a uma face (no chão, na parede ou no teto, como o botão): os couros e o crânio do xamã dos goblins. A
 * colocação e a queda são as do botão do jogo: precisa de apoio firme do lado em que está preso. (No original a queda
 * no chão e no teto olhava o bloco "atrás", e um couro no chão caía na primeira atualização de vizinho.)
 */
public class AttachedDecorBlock extends FaceAttachedHorizontalDirectionalBlock {
    private final Map<AttachFace, Map<Direction, VoxelShape>> shapes;

    /** As formas viradas para o norte, no chão, na parede e no teto; as outras direções saem giradas. */
    public AttachedDecorBlock(Properties properties, VoxelShape floor, VoxelShape wall, VoxelShape ceiling) {
        super(properties);
        this.shapes = Map.of(AttachFace.FLOOR, Shapes.rotateHorizontal(floor), AttachFace.WALL, Shapes.rotateHorizontal(wall),
                AttachFace.CEILING, Shapes.rotateHorizontal(ceiling));
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.get(state.getValue(FACE)).get(state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }
}
