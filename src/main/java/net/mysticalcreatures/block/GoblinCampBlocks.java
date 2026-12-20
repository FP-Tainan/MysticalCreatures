package net.mysticalcreatures.block;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.GoblinFaction;

/**
 * Os blocos do acampamento goblin (Goblins Tyranny): o chão de podzol, as toras da cabana, os muros, a paliçada de
 * estacas, as tochas, os totens, os banquinhos, a louça da taverna, a prateleira, o barril armadilha, o chifre de
 * alarme e a bancada do engenheiro. As formas são as do original, direção por direção.
 */
public final class GoblinCampBlocks {
    /** Todos, na ordem de registro (para os testes e o cliente). */
    public static final Map<String, Block> ALL = new LinkedHashMap<>();
    public static Block GOBLIN_PODZOL, PODZOL_PATH, HUT_LOGS, MOSSY_HUT_LOGS, TOTEM_BLOCK, MOSSY_TOTEM_BLOCK, HUT_LOGS_SLAB, HUT_LOGS_WALL,
            MOSSY_HUT_LOGS_WALL, HUT_SPIKE, HUT_TORCH, HUT_WINDOW, HUT_SHELF, TRAPPED_BARREL, ALARM_HORN, ENGINEER_WORKBENCH_1, ENGINEER_WORKBENCH_2,
            BLAZING_BARREL, DEADLY_BARREL, MUSHROOM_PAD;

    private GoblinCampBlocks() {}

    private static ResourceKey<BlockSoundSet> sound(String id) {
        return ResourceKey.create(Registries.BLOCK_SOUND_SET, MysticalCreatures.id(id));
    }

    private static BlockBehaviour.Properties wood(float strength) {
        return BlockBehaviour.Properties.of().ignitedByLava().instrument(NoteBlockInstrument.BASS).sound(BlockSoundSets.WOOD).strength(strength, 10.0F);
    }

    /** Enfeite de madeira sem tampar a luz (banquinhos, louça): o que todos os pequenos do original têm em comum. */
    private static BlockBehaviour.Properties smallWood(float strength) {
        return wood(strength).noOcclusion().isRedstoneConductor((s, l, p) -> false);
    }

    private static <T extends Block> T block(String id, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties) {
        T block = ModBlocks.registerWithItem(id, factory, properties, new Item.Properties());
        ALL.put(id, block);
        return block;
    }

    private static VoxelShape box(double x1, double y1, double z1, double x2, double y2, double z2) {
        return Block.box(x1, y1, z1, x2, y2, z2);
    }

    /** A mesma forma nas quatro direções. */
    private static Map<Direction, VoxelShape> same(VoxelShape shape) {
        return shapes(shape, shape, shape, shape);
    }

    private static Map<Direction, VoxelShape> shapes(VoxelShape north, VoxelShape east, VoxelShape south, VoxelShape west) {
        Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        map.put(Direction.NORTH, north);
        map.put(Direction.EAST, east);
        map.put(Direction.SOUTH, south);
        map.put(Direction.WEST, west);
        return map;
    }

    public static void register() {
        // chão: o podzol do acampamento e o caminho batido (os dois soltam terra, como no original)
        GOBLIN_PODZOL = block("goblin_podzol", Block::new, BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.BASEDRUM).mapColor(MapColor.DIRT)
                .sound(BlockSoundSets.GRAVEL).strength(0.5F, 3.0F));
        PODZOL_PATH = block("podzol_path", FacingBlock::new, BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.BASEDRUM).mapColor(MapColor.DIRT)
                .sound(sound("podzol_path")).strength(0.5F, 3.0F));

        // toras e totens (com eixo, como tronco), a laje e os muros
        HUT_LOGS = block("hut_logs", RotatedPillarBlock::new, wood(1.0F));
        MOSSY_HUT_LOGS = block("mossy_hut_logs", RotatedPillarBlock::new, wood(1.0F));
        TOTEM_BLOCK = block("totem_block", RotatedPillarBlock::new, wood(1.0F));
        MOSSY_TOTEM_BLOCK = block("mossy_totem_block", RotatedPillarBlock::new, wood(1.0F));
        HUT_LOGS_SLAB = block("hut_logs_slab", SlabBlock::new, wood(1.0F));
        HUT_LOGS_WALL = block("hut_logs_wall", WallBlock::new, wood(1.0F).forceSolidOn());
        MOSSY_HUT_LOGS_WALL = block("mossy_hut_logs_wall", WallBlock::new, wood(1.0F).forceSolidOn());

        // a paliçada fere quem passa; a tocha ilumina e queima quem pisa
        HUT_SPIKE = block("hut_spike", SpikeBlock::new, BlockBehaviour.Properties.of().ignitedByLava().instrument(NoteBlockInstrument.BASS)
                .sound(BlockSoundSets.WOOD).strength(0.0F, 10.0F).noCollision().noOcclusion().isRedstoneConductor((s, l, p) -> false));
        HUT_TORCH = block("hut_torch", TorchBlock::new, BlockBehaviour.Properties.of().sound(BlockSoundSets.CANDLE).strength(0.2F, 10.0F)
                .lightLevel(s -> 15).noOcclusion().isRedstoneConductor((s, l, p) -> false));
        HUT_WINDOW = block("hut_window", p -> new DecorBlock(p, shapes(
                Shapes.or(box(0, 0, 7, 16, 2, 9), box(7, 2, 7, 9, 14, 9), box(0, 14, 7, 16, 16, 9), box(0, 2, 7, 2, 14, 9), box(14, 2, 7, 16, 14, 9)),
                Shapes.or(box(7, 0, 0, 9, 2, 16), box(7, 2, 7, 9, 14, 9), box(7, 14, 0, 9, 16, 16), box(7, 2, 0, 9, 14, 2), box(7, 2, 14, 9, 14, 16)),
                Shapes.or(box(0, 0, 7, 16, 2, 9), box(7, 2, 7, 9, 14, 9), box(0, 14, 7, 16, 16, 9), box(0, 2, 7, 2, 14, 9), box(14, 2, 7, 16, 14, 9)),
                Shapes.or(box(7, 0, 0, 9, 2, 16), box(7, 2, 7, 9, 14, 9), box(7, 14, 0, 9, 16, 16), box(7, 2, 14, 9, 14, 16), box(7, 2, 0, 9, 14, 2)))),
                BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.BASEDRUM).sound(BlockSoundSets.WOOD).strength(0.5F, 10.0F).noOcclusion()
                        .isRedstoneConductor((s, l, p) -> false));

        // os banquinhos de couro e o barril de moedas (que solta 9 moedas)
        for (String stool : new String[] {"bear_stool", "cow_stool", "goat_stool", "wolf_stool"}) {
            block(stool, p -> new DecorBlock(p, same(box(2, 0, 2, 14, 7, 14))), smallWood(1.0F));
        }
        block("coin_barrel", p -> new DecorBlock(p, same(box(5, 0, 5, 11, 6, 11))), BlockBehaviour.Properties.of().sound(BlockSoundSets.WOOD)
                .strength(0.5F, 10.0F).noOcclusion().isRedstoneConductor((s, l, p) -> false).dynamicShape().offsetType(BlockBehaviour.OffsetType.XZ));

        // a louça das cabanas: canecas, pratos e garrafas (os três últimos aceitam água)
        block("mugs", p -> new DecorBlock(p, same(box(6.5, 0, 6.5, 9.5, 4, 9.5))), smallWood(0.0F).dynamicShape().offsetType(BlockBehaviour.OffsetType.XZ));
        block("mugs_2", p -> new DecorBlock(p, shapes(box(3, 0, 3, 12, 4, 12), box(4, 0, 3, 13, 4, 12), box(4, 0, 4, 13, 4, 13), box(3, 0, 4, 12, 4, 13))), smallWood(0.0F));
        double[] plates = {1.5, 3.0, 4.5};
        for (int i = 0; i < 3; i++) {
            double height = plates[i];
            block(i == 0 ? "plates" : "plates_" + (i + 1), p -> new WetDecorBlock(p, same(box(2, 0, 2, 14, height, 14))), tableware());
        }
        block("liquor_bottles", p -> new WetDecorBlock(p, same(box(6, 0, 6, 10, 13, 10))), tableware().dynamicShape().offsetType(BlockBehaviour.OffsetType.XZ));
        block("liquor_bottles_2", p -> new WetDecorBlock(p, shapes(box(2, 0, 5, 15, 13, 14), box(2, 0, 2, 11, 13, 15), box(1, 0, 2, 14, 13, 11), box(5, 0, 1, 14, 13, 14))),
                tableware());
        block("liquor_bottles_3", p -> new WetDecorBlock(p, same(box(2, 0, 2, 14, 13, 14))), tableware());

        // a prateleira presa na parede, o barril armadilha (um goblin miúdo sai de dentro) e o chifre de alarme
        HUT_SHELF = block("hut_shelf", ShelfBlock::new, smallWood(0.7F));
        TRAPPED_BARREL = block("trapped_barrel", TrappedBarrelBlock::new, wood(1.0F));
        ALARM_HORN = block("alarm_horn", AlarmHornBlock::new, BlockBehaviour.Properties.of().sound(sound("alarm_horn")).strength(0.5F, 10.0F).noOcclusion()
                .isRedstoneConductor((s, l, p) -> false));

        // a bancada do engenheiro: duas metades lado a lado; o item põe as duas
        ENGINEER_WORKBENCH_1 = block("engineer_workbench_1", p -> new WorkbenchBlock(p, true), smallWood(0.6F).pushReaction(PushReaction.IGNORE_ENTITY));
        ResourceKey<Block> second = ResourceKey.create(Registries.BLOCK, MysticalCreatures.id("engineer_workbench_2"));
        ENGINEER_WORKBENCH_2 = net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK, second,
                new WorkbenchBlock(smallWood(0.6F).pushReaction(PushReaction.IGNORE_ENTITY).setId(second), false));
        ALL.put("engineer_workbench_2", ENGINEER_WORKBENCH_2);

        // a taverna (fatia 12): as pilhas de 3 e 4 canecas (a caneca as empilha), a de 4 pratos, os barris de bebida, que
        // explodem com projétil, e o cogumelo-trampolim que o mercador vira ao morrer
        block("mugs_3", p -> new DecorBlock(p, same(box(2, 0, 2, 14, 4, 14))), smallWood(0.0F));
        block("mugs_4", p -> new DecorBlock(p, same(box(1, 0, 1, 15, 4, 15))), smallWood(0.0F));
        block("plates_4", p -> new WetDecorBlock(p, same(box(2, 0, 2, 14, 6, 14))), tableware());
        BLAZING_BARREL = block("blazing_barrel", p -> new LiquorBarrelBlock(p, true), wood(1.0F));
        DEADLY_BARREL = block("deadly_barrel", p -> new LiquorBarrelBlock(p, false), wood(1.0F));
        net.fabricmc.fabric.api.registry.FlammableBlockRegistry.getDefaultInstance().add(BLAZING_BARREL, 20, 0);
        net.fabricmc.fabric.api.registry.FlammableBlockRegistry.getDefaultInstance().add(DEADLY_BARREL, 20, 0);
        MUSHROOM_PAD = block("mushroom_pad", MushroomPadBlock::new, BlockBehaviour.Properties.of().sound(BlockSoundSets.GRAVEL).strength(0.6F, 10.0F)
                .jumpFactor(2.0F).noOcclusion().isRedstoneConductor((s, l, p) -> false));
    }

    private static BlockBehaviour.Properties tableware() {
        return smallWood(0.0F).pushReaction(PushReaction.POPPED);
    }

    // ---------------------------------------------------------------- tipos de bloco

    /** Bloco inteiro virado para quem pôs (o caminho de podzol). */
    public static class FacingBlock extends Block {
        public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

        public FacingBlock(BlockBehaviour.Properties properties) {
            super(properties);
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
    }

    /** Enfeite pequeno virado para quem pôs, com a forma do original em cada direção (e o deslocamento, quando tem). */
    public static class DecorBlock extends FacingBlock {
        private final Map<Direction, VoxelShape> shapes;

        public DecorBlock(BlockBehaviour.Properties properties, Map<Direction, VoxelShape> shapes) {
            super(properties);
            this.shapes = shapes;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            VoxelShape shape = this.shapes.get(state.getValue(FACING));
            Vec3 offset = state.getOffset(pos);
            return offset == Vec3.ZERO ? shape : shape.move(offset.x, offset.y, offset.z);
        }

        @Override
        protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.empty();
        }

        @Override
        protected boolean propagatesSkylightDown(BlockState state) {
            return true;
        }
    }

    /** Louça que aceita água (pratos e garrafas). */
    public static class WetDecorBlock extends DecorBlock implements SimpleWaterloggedBlock {
        public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

        public WetDecorBlock(BlockBehaviour.Properties properties, Map<Direction, VoxelShape> shapes) {
            super(properties, shapes);
            this.registerDefaultState(this.defaultBlockState().setValue(WATERLOGGED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, WATERLOGGED);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return super.getStateForPlacement(context).setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).isSourceOfType(Fluids.WATER));
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
                BlockState neighborState, RandomSource random) {
            if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
        }
    }

    /** A estaca da paliçada: sem colisão, 1 de dano a quem vive e encosta; aceita água. */
    public static class SpikeBlock extends Block implements SimpleWaterloggedBlock {
        public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
        private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 8, 12);

        public SpikeBlock(BlockBehaviour.Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(WATERLOGGED);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return this.defaultBlockState().setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).isSourceOfType(Fluids.WATER));
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
            if (level instanceof ServerLevel server && entity instanceof LivingEntity living) living.hurtServer(server, level.damageSources().generic(), 1.0F);
        }
    }

    /** A tocha da cabana: luz 15 e fogo por 1 s em quem pisa. */
    public static class TorchBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 3, 12);

        public TorchBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
            if (entity instanceof LivingEntity) entity.igniteForSeconds(1.0F);
            super.stepOn(level, pos, state, entity);
        }
    }

    /**
     * A prateleira: só na parede, virada para longe dela (em pé ou deitada, como o original deixava no molde, mas o jogador
     * só a põe na parede); sem a parede, cai.
     */
    public static class ShelfBlock extends Block {
        public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
        private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
                Direction.NORTH, Shapes.or(box(0, 14, 0, 16, 16, 16), box(6, 4, 13, 10, 9, 16)),
                Direction.EAST, Shapes.or(box(0, 14, 0, 16, 16, 16), box(0, 4, 6, 3, 9, 10)),
                Direction.WEST, Shapes.or(box(0, 14, 0, 16, 16, 16), box(13, 4, 6, 16, 9, 10)),
                Direction.SOUTH, Shapes.or(box(0, 14, 0, 16, 16, 16), box(6, 4, 0, 10, 9, 3)),
                Direction.UP, Shapes.or(box(0, 0, 14, 16, 16, 16), box(6, 0, 4, 10, 3, 9)),
                Direction.DOWN, Shapes.or(box(0, 0, 0, 16, 16, 2), box(6, 13, 7, 10, 16, 12))));

        public ShelfBlock(BlockBehaviour.Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            if (face.getAxis() == Direction.Axis.Y) return null;
            BlockState state = this.defaultBlockState().setValue(FACING, face);
            return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPES.get(state.getValue(FACING));
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            Direction facing = state.getValue(FACING);
            if (facing.getAxis() == Direction.Axis.Y) return true;
            BlockPos wall = pos.relative(facing.getOpposite());
            return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
                BlockState neighborState, RandomSource random) {
            if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            return state.rotate(mirror.getRotation(state.getValue(FACING)));
        }
    }

    /** O barril armadilha: aberto ou quebrado, some com um estalo de madeira e solta um goblin miúdo. */
    public static class TrappedBarrelBlock extends FacingBlock {
        public TrappedBarrelBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            spring(level, pos);
            return InteractionResult.SUCCESS;
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            BlockState result = super.playerWillDestroy(level, pos, state, player);
            if (level instanceof ServerLevel server) spawnRunt(server, pos);
            return result;
        }

        /** Some, estala e solta o goblin. */
        public static void spring(Level level, BlockPos pos) {
            if (!(level instanceof ServerLevel server)) return;
            level.destroyBlock(pos, false);
            spawnRunt(server, pos);
        }

        private static void spawnRunt(ServerLevel level, BlockPos pos) {
            level.playSound(null, pos, SoundEvents.WOOD.breakSound().orElseThrow().value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
            Kind.byId("goblin_runt").type().spawn(level, pos, EntitySpawnReason.MOB_SUMMONED);
        }
    }

    /**
     * O chifre de alarme: toca o chifre de cabra (o 7º som, bem alto), acorda os goblins a até 32 blocos e põe todos
     * atrás do jogador mais perto (a até 32 em cada eixo); depois, 5 s de descanso.
     */
    public static class AlarmHornBlock extends FacingBlock {
        public static final BooleanProperty SOUNDING = BooleanProperty.create("sounding");
        private static final Map<Direction, VoxelShape> SHAPES = shapes(box(5, 0, 1, 11, 12, 15), box(1, 0, 5, 15, 12, 11), box(5, 0, 1, 11, 12, 15),
                box(1, 0, 5, 15, 12, 11));

        public AlarmHornBlock(BlockBehaviour.Properties properties) {
            super(properties);
            this.registerDefaultState(this.defaultBlockState().setValue(SOUNDING, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, SOUNDING);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPES.get(state.getValue(FACING));
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            if (state.getValue(SOUNDING)) {
                player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.alarm_horn.wait"));
                return InteractionResult.SUCCESS;
            }
            sound(server, pos);
            return InteractionResult.SUCCESS;
        }

        /** O toque: a cabra, o acordar e o alvo. */
        public static void sound(ServerLevel level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            if (!state.hasProperty(SOUNDING) || state.getValue(SOUNDING)) return;
            level.setBlock(pos, state.setValue(SOUNDING, true), Block.UPDATE_ALL);
            level.scheduleTick(pos, state.getBlock(), 100);
            level.playSound(null, pos, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(6).value(), SoundSource.AMBIENT, 6.0F, 1.0F);
            Vec3 center = Vec3.atCenterOf(pos);
            rally(level, pos, level.getEntitiesOfClass(Player.class, AABB.ofSize(center, 64.0, 64.0, 64.0), GoblinFaction::validTarget).stream()
                    .min(Comparator.comparingDouble(player -> player.distanceToSqr(center))).orElse(null));
        }

        /** Acorda os goblins a até 32 blocos do chifre e, havendo alvo, põe todos atrás dele. */
        public static void rally(ServerLevel level, BlockPos pos, @org.jspecify.annotations.Nullable Player target) {
            Vec3 center = Vec3.atCenterOf(pos);
            for (Mob goblin : level.getEntitiesOfClass(Mob.class, new AABB(center, center).inflate(32.0), mob -> mob.isAlive() && mob.is(GoblinFaction.GOBLINS))) {
                goblin.setShiftKeyDown(false);
                if (target != null && goblin.canAttack(target)) goblin.setTarget(target);
            }
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (state.getValue(SOUNDING)) level.setBlock(pos, state.setValue(SOUNDING, false), Block.UPDATE_ALL);
        }
    }

    /**
     * A bancada do engenheiro, de duas metades: a primeira e, à direita de quem olha de frente, a segunda. O item põe as
     * duas; sem a outra metade, a que sobra se desfaz. Só enfeite: a tela de bombas e de drone do original não veio.
     */
    public static class WorkbenchBlock extends FacingBlock {
        private final boolean first;
        private final Map<Direction, VoxelShape> shapes;

        public WorkbenchBlock(BlockBehaviour.Properties properties, boolean first) {
            super(properties);
            this.first = first;
            this.shapes = first
                    ? shapes(Shapes.or(box(1, 0, 1, 4, 13.5, 15), box(4, 11, 1, 28, 13, 15), box(4, 8.5, 7.5, 28, 10.5, 8.5), box(28, 0, 1, 31, 13.5, 15)),
                            Shapes.or(box(1, 0, 1, 15, 13.5, 4), box(1, 11, 4, 15, 13, 28), box(7.5, 8.5, 4, 8.5, 10.5, 28), box(1, 0, 28, 15, 13.5, 31)),
                            Shapes.or(box(12, 0, 1, 15, 13.5, 15), box(-12, 11, 1, 12, 13, 15), box(-12, 8.5, 7.5, 12, 10.5, 8.5), box(-15, 0, 1, -12, 13.5, 15)),
                            Shapes.or(box(1, 0, 12, 15, 13.5, 15), box(1, 11, -12, 15, 13, 12), box(7.5, 8.5, -12, 8.5, 10.5, 12), box(1, 0, -15, 15, 13.5, -12)))
                    : shapes(Shapes.or(box(12, 0, 1, 15, 13.5, 15), box(-12, 11, 1, 12, 13, 15), box(-15, 0, 1, -12, 13.5, 15)),
                            Shapes.or(box(1, 0, 12, 15, 13.5, 15), box(1, 11, -12, 15, 13, 12), box(1, 0, -15, 15, 13.5, -12)),
                            Shapes.or(box(1, 0, 1, 4, 13.5, 15), box(4, 11, 1, 28, 13, 15), box(28, 0, 1, 31, 13.5, 15)),
                            Shapes.or(box(1, 0, 1, 15, 13.5, 4), box(1, 11, 4, 15, 13, 28), box(1, 0, 28, 15, 13.5, 31)));
        }

        /** Onde fica a outra metade: a segunda à direita da primeira (o sentido horário de para onde ela olha). */
        private BlockPos partner(BlockState state, BlockPos pos) {
            Direction facing = state.getValue(FACING);
            return pos.relative(this.first ? facing.getClockWise() : facing.getCounterClockWise());
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return this.shapes.get(state.getValue(FACING));
        }

        @Override
        protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.empty();
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState state = super.getStateForPlacement(context);
            BlockPos other = this.partner(state, context.getClickedPos());
            return context.getLevel().getBlockState(other).canBeReplaced(context) ? state : null;
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
            if (this.first) level.setBlock(this.partner(state, pos), ENGINEER_WORKBENCH_2.defaultBlockState().setValue(FACING, state.getValue(FACING)), Block.UPDATE_ALL);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
                BlockState neighborState, RandomSource random) {
            if (neighborPos.equals(this.partner(state, pos)) && !(neighborState.getBlock() instanceof WorkbenchBlock)) {
                return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            }
            return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
        }
    }

    /**
     * Os barris de bebida da taverna. Um projétil que bate quebra o barril (sem soltar nada). O ardente vira fogo,
     * põe 6 s de fogo em tudo a até 7 blocos e espalha 30 bolas de fogo que caem em volta; o mortal dá Cegueira II e
     * Veneno II por 4 s a tudo a até 6 blocos.
     */
    public static class LiquorBarrelBlock extends Block {
        private final boolean blazing;

        public LiquorBarrelBlock(BlockBehaviour.Properties properties, boolean blazing) {
            super(properties);
            this.blazing = blazing;
        }

        @Override
        protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, net.minecraft.world.entity.projectile.Projectile projectile) {
            if (level instanceof ServerLevel server) burst(server, hit.getBlockPos(), this.blazing);
        }

        public static void burst(ServerLevel level, BlockPos pos, boolean blazing) {
            level.destroyBlock(pos, false);
            Vec3 at = Vec3.atLowerCornerOf(pos);
            AABB box = new AABB(at, at);
            if (blazing) {
                level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());
                // no original, uma partícula própria de explosão de fogo
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, at.x, at.y + 2.0, at.z, 30, 2.0, 2.0, 2.0, 0.1);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 1.0, 1.0, 1.0, 0.0);
                level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 3.0F, 0.8F);
                for (Entity entity : level.getEntities((Entity) null, box.inflate(7.0), entity -> true)) entity.igniteForSeconds(6.0F);
                RandomSource random = level.getRandom();
                for (int i = 0; i < 30; i++) {
                    net.mysticalcreatures.entity.BeastBall ball = new net.mysticalcreatures.entity.BeastBall(level, at.x, at.y, at.z,
                            net.mysticalcreatures.entity.BeastBall.Type.BARREL_FIRE);
                    double up = i < 15 ? 0.3 + random.nextDouble() * 0.5 : random.nextDouble() * 0.5;
                    ball.shoot(random.nextDouble() * 2.0 - 1.0, up, random.nextDouble() * 2.0 - 1.0, 1.0F, 0.0F);
                    level.addFreshEntity(ball);
                }
            } else {
                // no original, uma nuvem própria
                level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x7A9A3A, 2.0F), at.x, at.y + 2.0, at.z, 60, 3.0, 1.0, 3.0, 0.0);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 1.0, 1.0, 1.0, 0.0);
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 3.0F, 0.5F);
                level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box.inflate(6.0))) {
                    victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 80, 1, false, false));
                    victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 80, 1, false, false));
                }
            }
        }
    }

    /**
     * O cogumelo-trampolim: pula o dobro e faz o som de cogumelo em quem cai nele sem estar agachado. No original ele
     * também se mexia (um modelo animado); aqui fica parado.
     */
    public static class MushroomPadBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 7, 16);

        public MushroomPadBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
            if (!entity.isShiftKeyDown() && !level.isClientSide()) {
                net.minecraft.sounds.SoundEvent sound = MysticalCreatures.sound("goblins.mushroom_landing");
                if (sound != null) level.playSound(null, pos, sound, SoundSource.NEUTRAL, 1.0F, 1.0F);
            }
            super.fallOn(level, state, pos, entity, fallDistance);
        }
    }
}
