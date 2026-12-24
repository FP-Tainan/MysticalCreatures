package net.mysticalcreatures.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/** O que só há no mosteiro do Escultor: o gongo, de três blocos por três, e a areia rastelada do jardim. */
public final class MonasteryBlocks {
    public static Block GONG, GONG_PART, RAKED_SAND, RED_RAKED_SAND;
    public static BlockEntityType<GongEntity> GONG_ENTITY;

    private MonasteryBlocks() {}

    public static void register() {
        BlockBehaviour.Properties metal = BlockBehaviour.Properties.ofFullCopy(Blocks.GOLD_BLOCK).requiresCorrectToolForDrops().strength(5.0F).sound(net.minecraft.world.level.block.sounds.BlockSoundSets.ANVIL).noOcclusion().pushReaction(PushReaction.POPPED);
        GONG = ModBlocks.registerWithItem("gong", Gong::new, metal, new Item.Properties());
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MysticalCreatures.id("gong_part"));
        GONG_PART = Registry.register(BuiltInRegistries.BLOCK, key, new GongPart(BlockBehaviour.Properties.ofFullCopy(GONG).noLootTable().setId(key)));
        GONG_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("gong"), new BlockEntityType<>(GongEntity::new, Set.of(GONG)));
        RAKED_SAND = ModBlocks.registerWithItem("raked_sand", properties -> new RakedSand(new ColorRGBA(14406560), Blocks.SAND, properties), BlockBehaviour.Properties.ofFullCopy(Blocks.SAND), new Item.Properties());
        RED_RAKED_SAND = ModBlocks.registerWithItem("red_raked_sand", properties -> new RakedSand(new ColorRGBA(11098145), Blocks.RED_SAND, properties), BlockBehaviour.Properties.ofFullCopy(Blocks.RED_SAND), new Item.Properties());
    }

    // ---------------------------------------------------------------- o gongo

    public enum Part implements StringRepresentable {
        SIDE_LEFT, SIDE_RIGHT, CENTER;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** O bloco do meio embaixo ou um dos outros oito: qualquer um toca, e quebrar um leva todos. */
    abstract static class GongPiece extends Block {
        public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
        public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
        private static final VoxelShape NORTH_SOUTH = Block.box(0.0, 0.0, 4.0, 16.0, 16.0, 12.0), EAST_WEST = Block.box(4.0, 0.0, 0.0, 12.0, 16.0, 16.0);

        GongPiece(Properties properties) {
            super(properties);
        }

        /** O lado (-1 esquerda, 0 meio, 1 direita) e a altura deste pedaço. */
        abstract int side(BlockState state);

        abstract int height(BlockState state);

        private static Direction right(BlockState state) {
            return state.getValue(FACING).getCounterClockWise();
        }

        final BlockPos base(BlockState state, BlockPos pos) {
            return pos.below(this.height(state)).relative(right(state), -this.side(state));
        }

        static BlockState piece(Direction facing, int side, int height) {
            return side == 0 && height == 0 ? GONG.defaultBlockState().setValue(FACING, facing)
                    : GONG_PART.defaultBlockState().setValue(FACING, facing).setValue(GongPart.PART, side < 0 ? Part.SIDE_LEFT : side > 0 ? Part.SIDE_RIGHT : Part.CENTER).setValue(GongPart.HEIGHT, height);
        }

        private static boolean same(BlockState one, BlockState other) {
            return one.setValue(POWERED, false) == other.setValue(POWERED, false);
        }

        /** Sem o vizinho que deveria estar ali, este também se desfaz. */
        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction way, BlockPos near, BlockState neighbour, RandomSource random) {
            Direction right = right(state);
            int side = this.side(state) + (way == right ? 1 : way == right.getOpposite() ? -1 : 0), height = this.height(state) + way.getStepY();
            boolean mine = (side != this.side(state) || height != this.height(state)) && Math.abs(side) <= 1 && height >= 0 && height <= 2;
            if (mine && !(neighbour.getBlock() instanceof GongPiece && same(neighbour, piece(state.getValue(FACING), side, height)))) return Blocks.AIR.defaultBlockState();
            return super.updateShape(state, level, ticks, pos, way, near, neighbour, random);
        }

        /** No criativo o meio some antes, para não deixar o item no chão. */
        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            BlockPos base = this.base(state, pos);
            if (!level.isClientSide() && !base.equals(pos) && level.getBlockState(base).is(GONG)) {
                if (player.preventsBlockDrops() || !player.hasCorrectToolForDrops(state)) level.setBlock(base, Blocks.AIR.defaultBlockState(), 35);
            }
            return super.playerWillDestroy(level, pos, state, player);
        }

        @Override
        protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean moved) {
            boolean signal = level.hasNeighborSignal(pos);
            if (signal == state.getValue(POWERED)) return;
            if (signal) this.ring(level, state, pos, null, null);
            level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_ALL);
        }

        @Override
        protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
            if (hit.getDirection().getAxis() == state.getValue(FACING).getAxis()) this.ring(level, state, hit.getBlockPos(), projectile.getOwner(), hit.getDirection());
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (hit.getDirection().getAxis() != state.getValue(FACING).getAxis()) return InteractionResult.PASS;
            this.ring(level, state, pos, player, hit.getDirection());
            return InteractionResult.SUCCESS;
        }

        final void ring(Level level, BlockState state, BlockPos pos, @Nullable Entity ringer, @Nullable Direction from) {
            BlockPos base = this.base(state, pos);
            if (level.isClientSide() || !(level.getBlockEntity(base) instanceof GongEntity gong)) return;
            gong.hit(from == null ? state.getValue(FACING) : from);
            SoundEvent sound = MysticalCreatures.sound("mowz.block.gong");
            if (sound != null) level.playSound(null, base, sound, SoundSource.BLOCKS, 2.0F, 1.0F);
            level.gameEvent(ringer, GameEvent.BLOCK_CHANGE, base);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NORTH_SOUTH : EAST_WEST;
        }

        @Override
        protected boolean isPathfindable(BlockState state, PathComputationType type) {
            return false;
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override
        public BlockState mirror(BlockState state, Mirror mirror) {
            return state.rotate(mirror.getRotation(state.getValue(FACING)));
        }
    }

    public static class Gong extends GongPiece implements EntityBlock {
        public Gong(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
        }

        @Override
        int side(BlockState state) {
            return 0;
        }

        @Override
        int height(BlockState state) {
            return 0;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, POWERED);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new GongEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return type == GONG_ENTITY ? (world, pos, now, gong) -> ((GongEntity) gong).tick() : null;
        }

        @Override
        protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int event, int value) {
            return level.getBlockEntity(pos) instanceof GongEntity gong && gong.triggerEvent(event, value);
        }

        @Override
        public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace(), facing = face.getAxis() == Direction.Axis.Y ? context.getHorizontalDirection() : face.getOpposite();
            for (int side = -1; side <= 1; side++) for (int height = 0; height <= 2; height++) {
                BlockPos pos = context.getClickedPos().above(height).relative(facing.getCounterClockWise(), side);
                if (context.getLevel().isOutsideBuildHeight(pos) || !context.getLevel().getBlockState(pos).canBeReplaced()) return null;
            }
            return this.defaultBlockState().setValue(FACING, facing);
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity owner, ItemStack stack) {
            super.setPlacedBy(level, pos, state, owner, stack);
            if (!level.isClientSide()) build(level, pos, state.getValue(FACING));
        }

        /** Põe os outros oito em volta deste, todos de uma vez aos olhos dos vizinhos. */
        static void build(Level level, BlockPos base, Direction facing) {
            for (int side = -1; side <= 1; side++) for (int height = 0; height <= 2; height++) {
                if (side != 0 || height != 0) level.setBlock(base.above(height).relative(facing.getCounterClockWise(), side), piece(facing, side, height), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    public static class GongPart extends GongPiece {
        public static final EnumProperty<Part> PART = EnumProperty.create("gong_part", Part.class);
        public static final IntegerProperty HEIGHT = IntegerProperty.create("y_offset", 0, 2);

        public GongPart(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(PART, Part.CENTER).setValue(HEIGHT, 1));
        }

        @Override
        int side(BlockState state) {
            return switch (state.getValue(PART)) {
                case SIDE_LEFT -> -1;
                case SIDE_RIGHT -> 1;
                case CENTER -> 0;
            };
        }

        @Override
        int height(BlockState state) {
            return state.getValue(HEIGHT);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, POWERED, PART, HEIGHT);
        }

        @Override
        protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
            return new ItemStack(GONG);
        }
    }

    /** O balanço do gongo depois da batida. */
    public static class GongEntity extends BlockEntity {
        private static final int SWING = 148;
        private int ticks = -1;
        private Direction from = Direction.NORTH;

        public GongEntity(BlockPos pos, BlockState state) {
            super(GONG_ENTITY, pos, state);
        }

        private void hit(Direction from) {
            this.triggerEvent(1, from.get3DDataValue());
            this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), 1, from.get3DDataValue());
        }

        @Override
        public boolean triggerEvent(int event, int value) {
            if (event != 1) return super.triggerEvent(event, value);
            this.from = Direction.from3DDataValue(value);
            this.ticks = 0;
            return true;
        }

        private void tick() {
            if (this.ticks >= 0 && ++this.ticks >= SWING) this.ticks = -1;
        }

        public boolean isSwinging() {
            return this.ticks >= 0;
        }

        /** O ângulo da corrente, em radianos: vai e volta cada vez menos. */
        public float swing(float partialTick) {
            if (this.ticks < 0) return 0.0F;
            float time = this.ticks + partialTick, angle = net.minecraft.util.Mth.sin(time / (float) Math.PI) / (4.0F + time / 2.0F);
            return this.from == Direction.NORTH || this.from == Direction.EAST ? angle : -angle;
        }
    }

    // ---------------------------------------------------------------- a areia rastelada

    public enum Shape implements StringRepresentable {
        NORTH_SOUTH(Direction.NORTH, Direction.SOUTH), EAST_WEST(Direction.EAST, Direction.WEST), SOUTH_EAST(Direction.SOUTH, Direction.EAST), SOUTH_WEST(Direction.SOUTH, Direction.WEST),
        NORTH_WEST(Direction.NORTH, Direction.WEST), NORTH_EAST(Direction.NORTH, Direction.EAST);

        final Direction one, other;

        Shape(Direction one, Direction other) {
            this.one = one;
            this.other = other;
        }

        boolean opens(Direction side) {
            return side == this.one || side == this.other;
        }

        static Shape of(Direction one, Direction other) {
            for (Shape shape : values()) if (one != other && shape.opens(one) && shape.opens(other)) return shape;
            return one.getAxis() == Direction.Axis.X ? EAST_WEST : NORTH_SOUTH;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** O que o rastelo faz deste bloco, com os sulcos no rumo de quem rastela; nada = não é areia. */
    public static @Nullable BlockState raked(BlockState sand, Direction way) {
        Block block = sand.is(Blocks.SAND) ? RAKED_SAND : sand.is(Blocks.RED_SAND) ? RED_RAKED_SAND : null;
        return block == null ? null : block.defaultBlockState().setValue(RakedSand.SHAPE, way.getAxis() == Direction.Axis.X ? Shape.EAST_WEST : Shape.NORTH_SOUTH);
    }

    /** Os sulcos se emendam como trilhos; ao cair, vira areia comum. */
    public static class RakedSand extends ColoredFallingBlock {
        public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);
        private final Block sand;

        public RakedSand(ColorRGBA dust, Block sand, Properties properties) {
            super(dust, properties);
            this.sand = sand;
            this.registerDefaultState(this.stateDefinition.any().setValue(SHAPE, Shape.NORTH_SOUTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(SHAPE);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return this.defaultBlockState().setValue(SHAPE, context.getHorizontalDirection().getAxis() == Direction.Axis.X ? Shape.EAST_WEST : Shape.NORTH_SOUTH);
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (isFree(level.getBlockState(pos.below())) && pos.getY() >= level.getMinY()) this.falling(FallingBlockEntity.fall(level, pos, this.sand.defaultBlockState()));
        }

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
            super.onPlace(state, level, pos, old, moved);
            if (!old.is(this) && !level.isClientSide()) join(level, pos, state);
        }

        private static @Nullable BlockState raked(Level level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            return state.getBlock() instanceof RakedSand ? state : null;
        }

        /** Os lados deste em que o sulco já continua no vizinho. */
        private static List<Direction> links(Level level, BlockPos pos, BlockState state) {
            List<Direction> links = new ArrayList<>();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockState near = state.getValue(SHAPE).opens(side) ? raked(level, pos.relative(side)) : null;
                if (near != null && near.getValue(SHAPE).opens(side.getOpposite())) links.add(side);
            }
            return links;
        }

        private static void join(Level level, BlockPos pos, BlockState state) {
            List<Direction> open = new ArrayList<>();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockState near = raked(level, pos.relative(side));
                if (near != null && links(level, pos.relative(side), near).stream().filter(link -> link != side.getOpposite()).count() < 2) open.add(side);
            }
            boolean north = open.contains(Direction.NORTH), south = open.contains(Direction.SOUTH), east = open.contains(Direction.EAST), west = open.contains(Direction.WEST);
            Shape shape = state.getValue(SHAPE);
            if ((north || south) != (east || west)) shape = north || south ? Shape.NORTH_SOUTH : Shape.EAST_WEST;
            // com sulcos dos dois eixos ele faz a curva, na preferência dos trilhos
            else if (north || south) shape = south && east ? Shape.SOUTH_EAST : south ? Shape.SOUTH_WEST : north && east ? Shape.NORTH_EAST : Shape.NORTH_WEST;
            if (shape != state.getValue(SHAPE)) level.setBlock(pos, state.setValue(SHAPE, shape), Block.UPDATE_ALL);
            for (Direction side : new Direction[] {shape.one, shape.other}) {
                BlockPos at = pos.relative(side);
                BlockState near = raked(level, at);
                if (near == null || !open.contains(side) || near.getValue(SHAPE).opens(side.getOpposite())) continue;
                List<Direction> links = links(level, at, near);
                Direction back = side.getOpposite();
                level.setBlock(at, near.setValue(SHAPE, Shape.of(back, links.isEmpty() ? side : links.getFirst())), Block.UPDATE_ALL);
            }
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            Shape shape = state.getValue(SHAPE);
            return state.setValue(SHAPE, Shape.of(rotation.rotate(shape.one), rotation.rotate(shape.other)));
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            Shape shape = state.getValue(SHAPE);
            return state.setValue(SHAPE, Shape.of(mirror.mirror(shape.one), mirror.mirror(shape.other)));
        }
    }
}
