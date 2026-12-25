package net.mysticalcreatures.block;

import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PlaceOnFluidBlockItem;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LilyPadBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.ModItems;

/** Os blocos da fatia 29: o forno do cindershell, as vitórias-régias do lilytad, a felpa do snuffle e o que os ribbits vendem. */
public final class SmallBlocks {
    /** Na ordem das cores do lilytad e do minipad. */
    public static final List<String> COLORS = List.of("pink", "light_pink", "yellow");
    public static Block CINDER_FURNACE, SNUFFLE_FLUFF, FROSTY_FLUFF, SNUFFLE_CARPET, FROSTY_CARPET, BROWN_TOADSTOOL, RED_TOADSTOOL, TOADSTOOL_STEM, MOSSY_OAK_PLANKS, SWAMP_LANTERN;
    public static List<Block> WATERLILIES, POTTED;

    private SmallBlocks() {}

    public static void register() {
        CINDER_FURNACE = ModBlocks.registerWithItem("cinder_furnace", CinderFurnace::new, BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(3.5F).sound(BlockSoundSets.NETHER_BRICKS),
                new Item.Properties().fireResistant().component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures.cinder_furnace").withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false))))));
        WATERLILIES = COLORS.stream().map(color -> waterlily(color + "_waterlily")).toList();
        POTTED = WATERLILIES.stream().map(lily -> potted(BuiltInRegistries.BLOCK.getKey(lily).getPath(), lily)).toList();
        SNUFFLE_FLUFF = ModBlocks.registerWithItem("snuffle_fluff", properties -> new Fluff(properties, false), fluff(0.8F), fuel(100));
        FROSTY_FLUFF = ModBlocks.registerWithItem("frosty_fluff", properties -> new Fluff(properties, true), fluff(0.8F), new Item.Properties());
        SNUFFLE_CARPET = ModBlocks.registerWithItem("snuffle_fluff_carpet", CarpetBlock::new, fluff(0.1F), fuel(67));
        FROSTY_CARPET = ModBlocks.registerWithItem("frosty_fluff_carpet", CarpetBlock::new, fluff(0.1F), new Item.Properties());
        for (Block block : List.of(SNUFFLE_FLUFF, SNUFFLE_CARPET)) FlammableBlockRegistry.getDefaultInstance().add(block, 30, 60);
        BROWN_TOADSTOOL = ModBlocks.registerWithItem("brown_toadstool", HugeMushroomBlock::new, toadstool(MapColor.DIRT), new Item.Properties());
        RED_TOADSTOOL = ModBlocks.registerWithItem("red_toadstool", HugeMushroomBlock::new, toadstool(MapColor.COLOR_RED), new Item.Properties());
        TOADSTOOL_STEM = ModBlocks.registerWithItem("toadstool_stem", HugeMushroomBlock::new, toadstool(MapColor.WOOL), new Item.Properties());
        MOSSY_OAK_PLANKS = ModBlocks.registerWithItem("mossy_oak_planks", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F).sound(BlockSoundSets.WOOD).ignitedByLava(), new Item.Properties());
        FlammableBlockRegistry.getDefaultInstance().add(MOSSY_OAK_PLANKS, 5, 20);
        SWAMP_LANTERN = ModBlocks.registerWithItem("swamp_lantern", LanternBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).forceSolidOn().strength(0.5F).sound(BlockSoundSets.LANTERN).lightLevel(state -> 15).noOcclusion().pushReaction(PushReaction.POPPED), new Item.Properties());
    }

    private static BlockBehaviour.Properties fluff(float strength) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).instrument(NoteBlockInstrument.GUITAR).strength(strength).sound(BlockSoundSets.WOOL);
    }

    private static BlockBehaviour.Properties toadstool(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASS).strength(0.2F).sound(BlockSoundSets.WOOD).ignitedByLava();
    }

    private static Item.Properties fuel(int time) {
        return new Item.Properties().component(DataComponents.COOKING_FUEL, new CookingFuel(new ResolvableInt.Constant(time), new ResolvableFloat.Constant(1.0F)));
    }

    private static <T extends Block> T block(String id, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MysticalCreatures.id(id));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
    }

    /** Só se põe em cima da água, como a do jogo. */
    private static Block waterlily(String id) {
        Block lily = block(id, Waterlily::new, BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(BlockSoundSets.LILY_PAD).noOcclusion().pushReaction(PushReaction.POPPED));
        ModItems.register(id, properties -> new PlaceOnFluidBlockItem(lily, properties), new Item.Properties().useBlockDescriptionPrefix());
        return lily;
    }

    private static Block potted(String id, Block plant) {
        return block("potted_" + id, properties -> new FlowerPotBlock(plant, properties), BlockBehaviour.Properties.of().instabreak().noOcclusion().pushReaction(PushReaction.POPPED));
    }

    private static final class Waterlily extends LilyPadBlock {
        Waterlily(Properties properties) {
            super(properties);
        }
    }

    /** O forno que só acende nas costas de um cindershell; no chão é enfeite. */
    private static final class CinderFurnace extends HorizontalDirectionalBlock {
        CinderFurnace(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }
    }

    /** A felpa afunda um pouco debaixo dos pés e apara metade da queda; a comum gela se nevar nela, e o creme de magma degela a gelada. */
    private static final class Fluff extends Block {
        private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 15.0);
        private final boolean frosty;

        Fluff(Properties properties, boolean frosty) {
            super(frosty ? properties : properties.randomTicks());
            this.frosty = frosty;
        }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
            entity.causeFallDamage(fallDistance, 0.5F, level.damageSources().fall());
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (!this.frosty && level.isRaining() && level.canSeeSky(pos.above()) && level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel())) level.setBlockAndUpdate(pos, FROSTY_FLUFF.defaultBlockState());
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!this.frosty || !stack.is(Items.MAGMA_CREAM)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
            if (level instanceof ServerLevel server) {
                server.setBlockAndUpdate(pos, SNUFFLE_FLUFF.defaultBlockState());
                server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.01);
                level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.6F);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
