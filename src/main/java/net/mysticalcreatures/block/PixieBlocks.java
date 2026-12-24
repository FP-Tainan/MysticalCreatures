package net.mysticalcreatures.block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Pixie;
import org.jspecify.annotations.Nullable;

/** As casas de cogumelo e de tronco onde as pixies moram, e os jarros onde alguém as prende. */
public final class PixieBlocks {
    /** Os seis tipos de casa, na ordem das texturas. */
    public static final List<String> HOUSE_TYPES = List.of("mushroom_brown", "mushroom_red", "birch", "oak", "dark_oak", "spruce");
    public static final List<Block> HOUSES = new ArrayList<>();
    /** Um por cor de pixie. */
    public static final List<Block> JARS = new ArrayList<>();
    public static Block EMPTY_JAR;
    public static BlockEntityType<PixieKeeper> KEEPER;

    private PixieBlocks() {}

    public static void register() {
        for (int i = 0; i < HOUSE_TYPES.size(); i++) {
            int type = i;
            HOUSES.add(ModBlocks.registerWithItem("pixie_house_" + HOUSE_TYPES.get(i), properties -> new House(type, properties), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS).ignitedByLava().noOcclusion().strength(2.0F, 5.0F).sound(BlockSoundSets.WOOD), new Item.Properties()));
        }
        EMPTY_JAR = jar("pixie_jar_empty", -1);
        for (int color = 0; color < Pixie.DUST.length; color++) JARS.add(jar("pixie_jar_" + color, color));
        Set<Block> all = new HashSet<>(HOUSES);
        all.addAll(JARS);
        KEEPER = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("pixie_keeper"), new BlockEntityType<>(PixieKeeper::new, Set.copyOf(all)));
    }

    private static Block jar(String id, int color) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(MapColor.NONE).instrument(NoteBlockInstrument.HAT).noOcclusion().strength(1.0F, 2.0F).sound(BlockSoundSets.GLASS);
        if (color < 0) return ModBlocks.registerWithItem(id, JarShape::new, properties, new Item.Properties());
        return ModBlocks.registerWithItem(id, p -> new Jar(color, p), properties.lightLevel(state -> 10), new Item.Properties());
    }

    /** A casa: guarda uma pixie por vez, virada para quem a pôs. */
    public static final class House extends BaseEntityBlock {
        public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
        /** O número da textura. */
        public final int type;

        House(int type, Properties properties) {
            super(properties);
            this.type = type;
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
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
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.MODEL;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new PixieKeeper(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return createTickerHelper(type, KEEPER, PixieKeeper::tick);
        }
    }

    /** O jarro vazio, e a forma dos cheios. */
    private static class JarShape extends Block {
        static final VoxelShape SHAPE = Block.column(10.0, 0.0, 16.0);

        JarShape(Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }

    /** Com uma pixie dentro: brilha, e uma vez por dia rende pó. */
    public static final class Jar extends BaseEntityBlock {
        public final int color;

        Jar(int color, Properties properties) {
            super(properties);
            this.color = color;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return JarShape.SHAPE;
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.MODEL;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new PixieKeeper(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return createTickerHelper(type, KEEPER, PixieKeeper::tick);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof PixieKeeper keeper) || !keeper.hasDust()) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) keeper.collect(server);
            return InteractionResult.SUCCESS;
        }
    }
}
