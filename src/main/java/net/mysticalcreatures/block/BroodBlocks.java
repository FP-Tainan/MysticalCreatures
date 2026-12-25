package net.mysticalcreatures.block;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnFluidBlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LilyPadBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.brood.Phoenix;
import net.mysticalcreatures.entity.brood.Phoenix.Plume;
import net.mysticalcreatures.entity.brood.SculkSpider;
import net.mysticalcreatures.item.BroodItems;
import net.mysticalcreatures.item.ModItems;
import org.jspecify.annotations.Nullable;

/** Os blocos da fatia 30: os ovos das fênix, o ninho e o fio das aranhas, a vitória-régia que não é uma e o bambu gigante. */
public final class BroodBlocks {
    public static final Map<Plume, Block> EGGS = new EnumMap<>(Plume.class);
    /** O ovo sem plumagem, que choca a do lugar. */
    public static Block DORMANT_EGG;
    public static Block BIRCH_NEST, SCULK_STRING, SPIDER_LILY_PAD, GIANT_BAMBOO_BLOCK;
    public static BlockEntityType<Clutch> CLUTCH;

    private BroodBlocks() {}

    public static void register() {
        for (Plume plume : Plume.values()) EGGS.put(plume, egg(plume.id + "_egg", plume));
        DORMANT_EGG = egg("dormant_phoenix_egg", null);
        Set<Block> eggs = new HashSet<>(EGGS.values());
        eggs.add(DORMANT_EGG);
        CLUTCH = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("phoenix_clutch"), new BlockEntityType<>(Clutch::new, Set.copyOf(eggs)));
        BIRCH_NEST = ModBlocks.registerWithItem("birch_nest", BirchNest::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.0F).sound(BlockSoundSets.WOOD).noOcclusion().randomTicks().ignitedByLava(), lore("birch_nest"));
        SCULK_STRING = ModBlocks.registerWithItem("sculk_string", SculkString::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.2F).sound(BlockSoundSets.SCULK_VEIN).noOcclusion().noCollision()
                .lightLevel(state -> 1).pushReaction(PushReaction.POPPED), new Item.Properties());
        ResourceKey<Block> pad = ResourceKey.create(Registries.BLOCK, MysticalCreatures.id("spider_lily_pad"));
        SPIDER_LILY_PAD = Registry.register(BuiltInRegistries.BLOCK, pad, new SpiderLilyPad(BlockBehaviour.Properties.of().setId(pad).mapColor(MapColor.PLANT).instabreak().sound(BlockSoundSets.LILY_PAD).noOcclusion().pushReaction(PushReaction.POPPED)));
        ModItems.register("spider_lily_pad", properties -> new PlaceOnFluidBlockItem(SPIDER_LILY_PAD, properties), new Item.Properties().useBlockDescriptionPrefix());
        GIANT_BAMBOO_BLOCK = ModBlocks.registerWithItem("giant_bamboo_block", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(2.0F).sound(BlockSoundSets.BAMBOO).ignitedByLava(), new Item.Properties());
        for (Block block : List.of(BIRCH_NEST, GIANT_BAMBOO_BLOCK)) FlammableBlockRegistry.getDefaultInstance().add(block, 5, 20);
    }

    private static Item.Properties lore(String key) {
        return new Item.Properties().component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.mysticalcreatures." + key).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    private static Block egg(String id, @Nullable Plume plume) {
        Function<BlockBehaviour.Properties, Block> factory = properties -> new PhoenixEgg(plume, properties);
        return ModBlocks.registerWithItem(id, factory, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3.0F, 9.0F).sound(BlockSoundSets.METAL).lightLevel(state -> 7).noOcclusion().pushReaction(PushReaction.IMMOVEABLE),
                lore(plume == null ? "dormant_phoenix_egg" : "phoenix_egg").rarity(Rarity.RARE).stacksTo(16).fireResistant());
    }

    /** Solta uma aranha ali, já atrás de quem a acordou. */
    private static @Nullable Mob rouse(ServerLevel level, String kind, Vec3 at, @Nullable LivingEntity prey) {
        if (!(Kind.byId(kind).type().create(level, EntitySpawnReason.TRIGGERED) instanceof Creature spider)) return null;
        spider.snapTo(at, level.getRandom().nextFloat() * 360.0F, 0.0F);
        if (prey != null) {
            spider.setTarget(prey);
            spider.getNavigation().moveTo(prey, 1.2);
        }
        level.addFreshEntity(spider);
        return spider;
    }

    // ---------------------------------------------------------------- os ovos de fênix

    /** Dois dias parado e ele choca, debaixo d'água também. Tocado, diz quanto falta. */
    public static final class PhoenixEgg extends BaseEntityBlock implements SimpleWaterloggedBlock {
        public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
        /** Em quantos ticks choca. */
        public static final int HATCH = 48000;
        private static final VoxelShape SHAPE = Block.column(14.0, 0.0, 16.0);
        public final @Nullable Plume plume;

        PhoenixEgg(@Nullable Plume plume, Properties properties) {
            super(properties);
            this.plume = plume;
            this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(WATERLOGGED);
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
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return this.defaultBlockState().setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos other, BlockState otherState, RandomSource random) {
            if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, (Fluid) Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return super.updateShape(state, level, ticks, pos, side, other, otherState, random);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Clutch(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level instanceof ServerLevel server ? createTickerHelper(type, CLUTCH, (l, pos, now, clutch) -> clutch.brood(server, pos, now)) : null;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Clutch clutch) {
                int minutes = Math.max(1, (HATCH - clutch.age + 1199) / 1200);
                player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.phoenix_egg", minutes));
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            ParticleOptions spark = Phoenix.spark(this.plume);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (random.nextInt(3) != 0) continue;
                double along = random.nextDouble() - 0.5;
                double x = pos.getX() + 0.5 + side.getStepX() * 0.5 + side.getStepZ() * along, z = pos.getZ() + 0.5 + side.getStepZ() * 0.5 + side.getStepX() * along;
                level.addParticle(spark, x, pos.getY() + 0.15, z, 0.0, random.nextDouble() * 0.03, 0.0);
            }
        }
    }

    /** Há quanto tempo o ovo está ali. */
    public static final class Clutch extends BlockEntity {
        private int age;

        public Clutch(BlockPos pos, BlockState state) {
            super(CLUTCH, pos, state);
        }

        public int age() {
            return this.age;
        }

        public void setAge(int age) {
            this.age = age;
            this.setChanged();
        }

        private void brood(ServerLevel level, BlockPos pos, BlockState state) {
            if (!(state.getBlock() instanceof PhoenixEgg egg)) return;
            if (++this.age % 20 == 0) this.setChanged();
            if (this.age < PhoenixEgg.HATCH) return;
            Plume plume = egg.plume == null ? Plume.hatching(level, pos) : egg.plume;
            level.setBlockAndUpdate(pos, state.getValue(PhoenixEgg.WATERLOGGED) ? net.minecraft.world.level.block.Blocks.WATER.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, pos, SoundEvents.SNIFFER_EGG_HATCH, SoundSource.BLOCKS, 0.9F, 0.9F);
            Vec3 at = Vec3.atBottomCenterOf(pos);
            level.addFreshEntity(new ItemEntity(level, at.x, at.y + 0.3, at.z, new ItemStack(BroodItems.EGGSHELL, 5 + level.getRandom().nextInt(3))));
            if (!(plume.kind().type().create(level, EntitySpawnReason.BREEDING) instanceof Phoenix chick)) return;
            chick.setBaby(true);
            chick.snapTo(at, level.getRandom().nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(chick);
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("Age", this.age);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            this.age = input.getIntOr("Age", 0);
        }
    }

    // ---------------------------------------------------------------- as aranhas

    /** O ninho da aranha da bétula: um olho pisca na casca enquanto ela está dentro. De noite ela sai; de dia o ninho se enche de novo. */
    public static final class BirchNest extends Block {
        public static final BooleanProperty ACTIVE = BooleanProperty.create("active"), BLINK = BooleanProperty.create("blink");
        public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
        private static final int OPEN = 80, SHUT = 2;

        BirchNest(Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, true).setValue(BLINK, false).setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(ACTIVE, BLINK, FACING);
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
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
            super.onPlace(state, level, pos, before, moved);
            if (!level.isClientSide() && state.getValue(ACTIVE) && !before.is(this)) level.scheduleTick(pos, this, OPEN);
        }

        /** Ela pisca. */
        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (!state.getValue(ACTIVE)) return;
            boolean shut = state.getValue(BLINK);
            level.setBlock(pos, state.setValue(BLINK, !shut), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, shut ? OPEN : SHUT);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            boolean night = level.isDarkOutside(), inside = state.getValue(ACTIVE);
            if (night && inside) {
                level.setBlock(pos, state.setValue(ACTIVE, false).setValue(BLINK, false), Block.UPDATE_ALL);
                Vec3 door = this.door(level, pos, state.getValue(FACING));
                if (rouse(level, "birch_spider", door, null) != null) level.sendParticles(ParticleTypes.POOF, door.x, door.y + 0.5, door.z, 10, 0.3, 0.3, 0.3, 0.02);
            } else if (!night && !inside) {
                level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
                level.scheduleTick(pos, this, OPEN);
            } else if (inside && !level.getBlockTicks().hasScheduledTick(pos, this)) {
                level.scheduleTick(pos, this, OPEN);
            }
        }

        /** Por onde ela sai: pela frente, se houver lugar. */
        private Vec3 door(ServerLevel level, BlockPos pos, Direction front) {
            for (Direction side : List.of(front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite(), Direction.UP, Direction.DOWN))
                if (level.getBlockState(pos.relative(side)).getCollisionShape(level, pos.relative(side)).isEmpty()) return Vec3.atBottomCenterOf(pos.relative(side));
            return Vec3.atBottomCenterOf(pos.above());
        }

        /** Quem quebra o ninho cheio leva a aranha na cara. */
        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            if (level instanceof ServerLevel server && state.getValue(ACTIVE) && !player.hasInfiniteMaterials()) {
                rouse(server, "birch_spider", Vec3.atBottomCenterOf(pos), player);
                server.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.05);
                server.playSound(null, pos, SoundEvents.BEEHIVE_SHEAR, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return super.playerWillDestroy(level, pos, state, player);
        }
    }

    /** O fio da aranha do sculk. Cortado, derruba quem pende dele. */
    private static final class SculkString extends Block {
        private static final VoxelShape SHAPE = Block.column(2.0, 0.0, 16.0);

        SculkString(Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.empty();
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            if (level instanceof ServerLevel server) SculkSpider.cut(server, pos);
            return super.playerWillDestroy(level, pos, state, player);
        }
    }

    /** Parece uma vitória-régia; é a aranha do brejo deitada de costas para cima. */
    private static final class SpiderLilyPad extends LilyPadBlock {
        private static final int FUSE = 10;
        private static final double NEAR = 2.5;

        SpiderLilyPad(Properties properties) {
            super(properties);
        }

        private void wake(ServerLevel level, BlockPos pos, @Nullable LivingEntity prey) {
            rouse(level, "swamp_spider", Vec3.atBottomCenterOf(pos), prey);
            level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, pos, SoundEvents.ZOMBIE_CONVERTED_TO_DROWNED, SoundSource.HOSTILE, 1.0F, 1.0F);
        }

        @Override
        protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
            if (level instanceof ServerLevel server) {
                if (entity instanceof AbstractBoat boat) {
                    this.wake(server, pos.immutable(), boat.getControllingPassenger() instanceof Player player && !player.hasInfiniteMaterials() ? player : null);
                } else if (entity instanceof Player player && !player.hasInfiniteMaterials() && !player.isSpectator() && !level.getBlockTicks().hasScheduledTick(pos, this)) {
                    level.scheduleTick(pos.immutable(), this, FUSE);
                }
            }
            // o barco a quebra como quebra a do jogo
            super.entityInside(state, level, pos, entity, effects, precise);
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            Player prey = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, NEAR, true);
            if (prey == null) return;
            level.destroyBlock(pos, false);
            this.wake(level, pos, prey);
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            if (level instanceof ServerLevel server && !player.hasInfiniteMaterials()) this.wake(server, pos, player);
            return super.playerWillDestroy(level, pos, state, player);
        }
    }
}
