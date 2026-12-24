package net.mysticalcreatures.block;

import java.util.EnumMap;
import java.util.Map;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.tags.BlockTags;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.PathBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.DragonEgg;
import net.mysticalcreatures.entity.ice.Element;

/**
 * Os blocos dos dragões: o chão que cada sopro estraga (e que volta ao que era com o tempo, se foi o sopro que o mudou),
 * a cinza, as lascas e o gelo de dragão, os tesouros dos covis, o ninho, os lírios e o ovo de gelo congelado.
 */
public final class IceBlocks {
    /** O chão foi mudado por um sopro: um dia volta ao que era. */
    public static final BooleanProperty REVERTS = BooleanProperty.create("reverts");

    /** O que um elemento faz de cada chão. */
    public record Ground(Block grass, Block dirt, Block gravel, Block stone, Block cobblestone, Block path) {}

    public static final Map<Element, Ground> GROUND = new EnumMap<>(Element.class);
    /** O tesouro de cada covil: ouro, prata e cobre. */
    public static final Map<Element, Block> PILES = new EnumMap<>(Element.class);
    public static final Map<Element, Block> LILIES = new EnumMap<>(Element.class);
    public static Block ASH, FROZEN_SPLINTERS, DRAGON_ICE, DRAGON_ICE_SPIKES, DRAGON_NEST, EGG_IN_ICE;
    public static BlockEntityType<FrozenEgg> FROZEN_EGG;

    /** O tilintar do tesouro. */
    private static final ResourceKey<BlockSoundSet> COINS = ResourceKey.create(Registries.BLOCK_SOUND_SET, MysticalCreatures.id("coins"));

    private IceBlocks() {}

    public static void register() {
        for (Element element : Element.values()) {
            boolean ice = element == Element.ICE;
            ResourceKey<BlockSoundSet> soft = ice ? BlockSoundSets.GLASS : BlockSoundSets.GRAVEL, hard = ice ? BlockSoundSets.GLASS : BlockSoundSets.STONE;
            float tough = element == Element.FIRE ? 10.0F : 1.0F, tougher = element == Element.FIRE ? 10.0F : 2.0F;
            String name = element.ground + "_";
            Block dirt = add(name + "dirt", p -> new Returning(Blocks.DIRT, p), ground(ice, 0.5F, 0.0F, soft, MapColor.DIRT));
            Block grass = add(name + "grass", p -> new Returning(Blocks.GRASS_BLOCK, p), ground(ice, 0.6F, 0.0F, soft, MapColor.GRASS));
            Block stone = add(name + "stone", p -> new Returning(Blocks.STONE, p), ground(ice, 1.5F, tough, hard, MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops());
            Block cobblestone = add(name + "cobblestone", p -> new Returning(Blocks.COBBLESTONE, p), ground(ice, 2.0F, tougher, hard, MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops());
            Block gravel = add(name + "gravel", p -> new ReturningGravel(p), ground(ice, 0.6F, 0.0F, soft, MapColor.DIRT));
            Block path = add(name + "dirt_path", p -> new ReturningPath(dirt, p), ground(ice, 0.6F, 0.0F, soft, MapColor.PLANT));
            GROUND.put(element, new Ground(grass, dirt, gravel, stone, cobblestone, path));
        }
        ASH = add("ash", p -> new ColoredFallingBlock(new ColorRGBA(0xFF8A8580), p), ground(false, 0.5F, 0.0F, BlockSoundSets.SAND, MapColor.SAND).instrument(NoteBlockInstrument.SNARE));
        FROZEN_SPLINTERS = add("frozen_splinters", Block::new, ground(true, 2.0F, 1.0F, BlockSoundSets.GLASS, MapColor.WOOD).instrument(NoteBlockInstrument.BASS).ignitedByLava());
        DRAGON_ICE = add("dragon_ice", Block::new, ground(true, 0.5F, 0.0F, BlockSoundSets.GLASS, MapColor.ICE));
        DRAGON_ICE_SPIKES = add("dragon_ice_spikes", Spikes::new, BlockBehaviour.Properties.of().mapColor(MapColor.ICE).noOcclusion().strength(2.5F).sound(BlockSoundSets.GLASS).requiresCorrectToolForDrops());
        String[] metals = {"gold", "silver", "copper"};
        for (Element element : Element.values()) {
            PILES.put(element, add(metals[element.ordinal()] + "_pile", Pile::new, BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.3F, 1.0F).sound(COINS)));
        }
        DRAGON_NEST = add("dragon_nest", Block::new, ground(false, 0.5F, 0.0F, BlockSoundSets.GRAVEL, MapColor.COLOR_YELLOW).pushReaction(PushReaction.POPPED));
        for (Element element : Element.values()) {
            LILIES.put(element, add((element == Element.ICE ? "frost" : element.id) + "_lily", p -> new Lily(element, p),
                    BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().instabreak().noOcclusion().sound(BlockSoundSets.GRASS).pushReaction(PushReaction.POPPED)));
        }
        // o ovo congelado só existe onde alguém deixou um ovo de gelo na água; quebrado, o que volta é o ovo
        EGG_IN_ICE = ModBlocks.registerWithItem("egg_in_ice", EggInIce::new, BlockBehaviour.Properties.of().mapColor(MapColor.ICE).noOcclusion().strength(0.5F).sound(BlockSoundSets.GLASS), new Item.Properties());
        FROZEN_EGG = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("egg_in_ice"), new BlockEntityType<>(FrozenEgg::new, Set.of(EGG_IN_ICE)));
    }

    private static Block add(String id, java.util.function.Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        return ModBlocks.registerWithItem(id, factory, properties, new Item.Properties());
    }

    private static BlockBehaviour.Properties ground(boolean slippery, float hardness, float resistance, ResourceKey<BlockSoundSet> sound, MapColor color) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(color).strength(hardness, resistance).sound(sound);
        return slippery ? properties.friction(0.98F) : properties;
    }

    /** Um chão que já é de algum dragão. */
    public static boolean isSpoiled(Block block) {
        return block instanceof Returning || block instanceof ReturningGravel || block instanceof ReturningPath;
    }

    /** Uma vez em três, o chão estragado pelo sopro volta ao que era. */
    private static void revert(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Block original) {
        if (state.getValue(REVERTS) && random.nextInt(3) == 0) level.setBlockAndUpdate(pos, original.defaultBlockState());
    }

    /** O chão estragado: posto por mão ou pela geração, fica; pelo sopro, volta. */
    private static final class Returning extends Block {
        private final Block original;

        Returning(Block original, Properties properties) {
            super(properties.randomTicks());
            this.original = original;
            this.registerDefaultState(this.stateDefinition.any().setValue(REVERTS, false));
        }

        @Override
        protected boolean isRandomlyTicking(BlockState state) {
            return state.getValue(REVERTS);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            revert(state, level, pos, random, this.original);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(REVERTS);
        }
    }

    private static final class ReturningGravel extends ColoredFallingBlock {
        ReturningGravel(Properties properties) {
            super(new ColorRGBA(0xFF7F7B78), properties.randomTicks());
            this.registerDefaultState(this.stateDefinition.any().setValue(REVERTS, false));
        }

        @Override
        protected boolean isRandomlyTicking(BlockState state) {
            return state.getValue(REVERTS);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            revert(state, level, pos, random, Blocks.GRAVEL);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(REVERTS);
        }
    }

    /** O caminho: com um bloco em cima, vira a terra do mesmo elemento. */
    private static final class ReturningPath extends PathBlock {
        ReturningPath(Block dirt, Properties properties) {
            super(dirt, properties.randomTicks());
            this.registerDefaultState(this.stateDefinition.any().setValue(REVERTS, false));
        }

        @Override
        protected boolean isRandomlyTicking(BlockState state) {
            return state.getValue(REVERTS);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            revert(state, level, pos, random, Blocks.DIRT_PATH);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(REVERTS);
        }
    }

    /** Os espetos de gelo: furam e empurram quem pisa, menos o dragão de gelo. */
    private static final class Spikes extends Block {
        private static final VoxelShape SHAPE = Block.column(14.0, 0.0, 8.0);

        Spikes(Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
            return !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
        }

        @Override
        protected boolean isPathfindable(BlockState state, PathComputationType type) {
            return false;
        }

        @Override
        public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
            if (!(level instanceof ServerLevel server) || entity instanceof Dragon dragon && dragon.element() == Element.ICE) return;
            entity.hurtServer(server, level.damageSources().cactus(), 1.0F);
            Vec3 way = entity.getKnownMovement();
            if (entity instanceof LivingEntity living && way.x != 0.0 && way.z != 0.0) {
                living.knockback(0.5, way.x, way.z, level.damageSources().cactus(), 1.0F);
                living.needsSync = true;
            }
        }
    }

    /** O tesouro: camadas de moedas, como a neve; o clique com mais dele o faz crescer. */
    public static final class Pile extends Block {
        public static final IntegerProperty LAYERS = BlockStateProperties.LAYERS;
        private static final VoxelShape[] SHAPES = Block.boxes(8, layers -> Block.column(16.0, 0.0, layers * 2));

        Pile(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(LAYERS, 1));
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPES[state.getValue(LAYERS)];
        }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPES[state.getValue(LAYERS) - 1];
        }

        @Override
        protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
            return SHAPES[state.getValue(LAYERS)];
        }

        @Override
        protected boolean useShapeForLightOcclusion(BlockState state) {
            return true;
        }

        @Override
        protected boolean isPathfindable(BlockState state, PathComputationType type) {
            return type == PathComputationType.LAND && state.getValue(LAYERS) < 5;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            BlockState below = level.getBlockState(pos.below());
            if (below.is(BlockTags.CANNOT_SUPPORT_SNOW_LAYER)) return false;
            return below.is(BlockTags.SUPPORT_OVERRIDE_SNOW_LAYER) || Block.isFaceFull(below.getCollisionShape(level, pos.below()), Direction.UP)
                    || below.getBlock() instanceof Pile && below.getValue(LAYERS) == 8;
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
            return !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
        }

        @Override
        public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState there = context.getLevel().getBlockState(context.getClickedPos());
            return there.is(this) ? there.setValue(LAYERS, Math.min(8, there.getValue(LAYERS) + 1)) : super.getStateForPlacement(context);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!stack.is(this.asItem()) || state.getValue(LAYERS) >= 8) return super.useItemOn(stack, state, level, pos, player, hand, hit);
            if (!level.isClientSide()) {
                level.setBlockAndUpdate(pos, state.setValue(LAYERS, state.getValue(LAYERS) + 1));
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(LAYERS);
        }
    }

    /** O lírio de cada elemento, cada um no chão que lhe cabe. */
    private static final class Lily extends VegetationBlock {
        private static final VoxelShape SHAPE = Block.column(12.0, 0.0, 13.0);
        private final Element element;

        Lily(Element element, Properties properties) {
            super(properties);
            this.element = element;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            if (super.mayPlaceOn(state, level, pos)) return true;
            return switch (this.element) {
                case FIRE -> state.is(BlockTags.SAND) || state.is(Blocks.NETHERRACK);
                case ICE -> state.is(BlockTags.ICE) || state.is(BlockTags.SNOW);
                case LIGHTNING -> state.is(BlockTags.SAND) || state.is(BlockTags.TERRACOTTA);
            };
        }
    }

    /** O ovo de gelo dentro do bloco de gelo que ele mesmo fez da água: quebrado, devolve o ovo; no tempo, choca. */
    private static final class EggInIce extends BaseEntityBlock {
        EggInIce(Properties properties) {
            super(properties);
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.MODEL;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new FrozenEgg(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() ? null : createTickerHelper(type, FROZEN_EGG, (tickLevel, pos, tickState, egg) -> egg.brood((ServerLevel) tickLevel, pos));
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof FrozenEgg egg) egg.release(server, pos);
            return super.playerWillDestroy(level, pos, state, player);
        }
    }

    public static final class FrozenEgg extends BlockEntity {
        private int egg = Element.ICE.egg(0), age;
        private @Nullable UUID owner;

        public FrozenEgg(BlockPos pos, BlockState state) {
            super(FROZEN_EGG, pos, state);
        }

        /** A cor do ovo, de 0 a 11. */
        public int egg() {
            return this.egg;
        }

        public int age() {
            return this.age;
        }

        public void hold(int egg, int age, @Nullable UUID owner) {
            this.egg = egg;
            this.age = age;
            this.owner = owner;
            this.setChanged();
        }

        void brood(ServerLevel level, BlockPos pos) {
            if (++this.age < DragonEgg.HATCHING) return;
            level.destroyBlock(pos, false);
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            DragonEgg.hatch(level, this.egg, new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5), this.owner);
        }

        void release(ServerLevel level, BlockPos pos) {
            DragonEgg.lay(level, new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5), this.egg, this.owner);
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("Egg", this.egg);
            output.putInt("Age", this.age);
            output.storeNullable("Owner", UUIDUtil.CODEC, this.owner);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            this.egg = Math.clamp(input.getIntOr("Egg", Element.ICE.egg(0)), 0, 11);
            this.age = input.getIntOr("Age", 0);
            this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
            return this.saveCustomOnly(registries);
        }
    }
}
