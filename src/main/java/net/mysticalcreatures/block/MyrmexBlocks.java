package net.mysticalcreatures.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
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
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Myrmex;

/** De que os myrmex fazem a casa: a resina, a resina grudenta, a luz que pende do teto e o casulo onde guardam comida. Uma de cada raça. */
public final class MyrmexBlocks {
    /** Na ordem das raças: a do deserto e a da selva. */
    public static final List<String> BREEDS = List.of("desert", "jungle");
    public static final List<Block> RESIN = new ArrayList<>(), STICKY_RESIN = new ArrayList<>(), BIOLIGHT = new ArrayList<>(), COCOON = new ArrayList<>();
    /** De que é feita a casa: em cima disto eles se curam. */
    public static final TagKey<Block> HOUSE = TagKey.create(Registries.BLOCK, MysticalCreatures.id("myrmex_resin_blocks"));
    public static BlockEntityType<Larder> LARDER;

    private MyrmexBlocks() {}

    public static void register() {
        for (String breed : BREEDS) {
            MapColor color = breed.equals("desert") ? MapColor.TERRACOTTA_ORANGE : MapColor.TERRACOTTA_GREEN;
            RESIN.add(ModBlocks.registerWithItem("myrmex_" + breed + "_resin_block", Block::new, BlockBehaviour.Properties.of().mapColor(color).strength(2.5F).sound(BlockSoundSets.GRAVEL), new Item.Properties()));
            STICKY_RESIN.add(ModBlocks.registerWithItem("myrmex_" + breed + "_sticky_resin", Sticky::new, BlockBehaviour.Properties.of().mapColor(color).strength(2.5F).sound(BlockSoundSets.SLIME_BLOCK), new Item.Properties()));
            BIOLIGHT.add(ModBlocks.registerWithItem("myrmex_" + breed + "_biolight", Biolight::new, BlockBehaviour.Properties.of().mapColor(color).noCollision().instabreak().sound(BlockSoundSets.GRASS)
                    .lightLevel(state -> state.getValue(Biolight.TIP) ? 10 : 5).pushReaction(PushReaction.POPPED), new Item.Properties()));
            COCOON.add(ModBlocks.registerWithItem("myrmex_" + breed + "_cocoon", Cocoon::new, BlockBehaviour.Properties.of().mapColor(color).strength(2.5F).noOcclusion().sound(BlockSoundSets.SLIME_BLOCK), new Item.Properties()));
        }
        LARDER = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("myrmex_cocoon"), new BlockEntityType<>(Larder::new, Set.copyOf(COCOON)));
    }

    /** Segura o passo de quem não é da casa. */
    private static final class Sticky extends Block {
        Sticky(Properties properties) {
            super(properties);
        }

        @Override
        public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
            if (!(entity instanceof Myrmex) && Math.abs(entity.getDeltaMovement().y) < 0.1) entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.4, 1.0, 0.4));
            super.stepOn(level, pos, state, entity);
        }
    }

    /** Pende do teto, uma debaixo da outra; a da ponta brilha mais. */
    public static final class Biolight extends Block {
        public static final BooleanProperty TIP = BooleanProperty.create("tip");
        private static final VoxelShape SHAPE = Block.column(12.0, 0.0, 16.0);

        Biolight(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(TIP, true));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(TIP);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return this.defaultBlockState().setValue(TIP, !context.getLevel().getBlockState(context.getClickedPos().below()).is(this));
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            BlockPos above = pos.above();
            BlockState held = level.getBlockState(above);
            return held.is(this) || held.isFaceSturdy(level, above, Direction.DOWN);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos nextTo, BlockState next, RandomSource random) {
            if (side == Direction.UP && !this.canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
            if (side == Direction.DOWN) return state.setValue(TIP, !next.is(this));
            return super.updateShape(state, level, ticks, pos, side, nextTo, next, random);
        }
    }

    /** O casulo: uma despensa de duas fileiras. */
    public static final class Cocoon extends BaseEntityBlock {
        private static final VoxelShape SHAPE = Block.column(14.0, 0.0, 16.0);

        Cocoon(Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.MODEL;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Larder(pos, state);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof Larder larder) player.openMenu(larder);
            return InteractionResult.SUCCESS;
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            Containers.updateNeighboursAfterDestroy(state, level, pos);
        }

        @Override
        protected boolean hasAnalogOutputSignal(BlockState state) {
            return true;
        }

        @Override
        protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
            return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
        }
    }

    public static final class Larder extends RandomizableContainerBlockEntity {
        private NonNullList<ItemStack> items = NonNullList.withSize(18, ItemStack.EMPTY);

        public Larder(BlockPos pos, BlockState state) {
            super(LARDER, pos, state);
        }

        @Override
        public int getContainerSize() {
            return 18;
        }

        @Override
        protected NonNullList<ItemStack> getItems() {
            return this.items;
        }

        @Override
        protected void setItems(NonNullList<ItemStack> items) {
            this.items = items;
        }

        @Override
        protected Component getDefaultName() {
            return Component.translatable("container.mysticalcreatures.myrmex_cocoon");
        }

        @Override
        protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
            return new ChestMenu(MenuType.GENERIC_9x2, id, inventory, this, 2);
        }

        @Override
        public void startOpen(ContainerUser user) {
            this.squish(user, 0.8F);
        }

        @Override
        public void stopOpen(ContainerUser user) {
            this.squish(user, 0.6F);
        }

        private void squish(ContainerUser user, float pitch) {
            if (this.level != null && !this.remove && !user.getLivingEntity().isSpectator()) this.level.playSound(null, this.worldPosition, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 0.6F, pitch);
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            if (!this.trySaveLootTable(output)) ContainerHelper.saveAllItems(output, this.items);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
            if (!this.tryLoadLootTable(input)) ContainerHelper.loadAllItems(input, this.items);
        }
    }
}
