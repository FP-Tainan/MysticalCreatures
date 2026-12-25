package net.mysticalcreatures.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** O craniozinho que o enderman do ermo às vezes larga: enfeite, em dezesseis posições como as cabeças do jogo. */
public final class RiftBlocks {
    public static Block TINY_SKULL;

    private RiftBlocks() {}

    public static void register() {
        TINY_SKULL = ModBlocks.registerWithItem("tiny_skull", TinySkull::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.0F).sound(BlockSoundSets.BONE_BLOCK).noOcclusion().pushReaction(PushReaction.POPPED), new Item.Properties().stacksTo(16));
    }

    static final class TinySkull extends Block {
        static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;
        private static final VoxelShape SHAPE = Block.box(6.0, 0.0, 6.0, 10.0, 3.0, 10.0);

        TinySkull(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(ROTATION, 0));
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return this.defaultBlockState().setValue(ROTATION, RotationSegment.convertToSegment(context.getRotation()));
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 16));
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 16));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(ROTATION);
        }
    }
}
