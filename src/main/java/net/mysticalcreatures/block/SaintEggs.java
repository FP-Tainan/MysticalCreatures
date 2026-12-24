package net.mysticalcreatures.block;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.saint.Breed;
import net.mysticalcreatures.entity.saint.SaintDragon;

/** Os ovos dos dragões do Saint's Dragons: postos no chão, racham duas vezes e chocam sozinhos, cada raça no seu tempo. */
public final class SaintEggs {
    public static final Map<Breed, Block> EGGS = new EnumMap<>(Breed.class);
    public static BlockEntityType<Clutch> CLUTCH;

    private SaintEggs() {}

    public static void register() {
        for (Breed breed : Breed.values()) {
            if (!breed.laysEggs()) continue;
            EGGS.put(breed, ModBlocks.registerWithItem(breed.id + "_egg", properties -> new Egg(breed, properties), BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F, 9.0F)
                    .sound(BlockSoundSets.METAL).noOcclusion().pushReaction(PushReaction.IMMOVEABLE), new Item.Properties().stacksTo(16)));
        }
        CLUTCH = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("saint_egg"), new BlockEntityType<>(Clutch::new, Set.copyOf(EGGS.values())));
    }

    /** Põe o ovo no lugar livre mais perto; sem nenhum, ele cai como item. */
    public static void lay(ServerLevel level, BlockPos near, Breed breed, @Nullable UUID owner, int variant) {
        Block egg = EGGS.get(breed);
        for (BlockPos pos : BlockPos.withinBoxByManhattanDistance(near, 3, 2, 3)) {
            if (!level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty() || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) continue;
            level.setBlockAndUpdate(pos, egg.defaultBlockState());
            if (level.getBlockEntity(pos) instanceof Clutch clutch) clutch.hold(owner, variant);
            return;
        }
        level.addFreshEntity(new ItemEntity(level, near.getX() + 0.5, near.getY() + 0.5, near.getZ() + 0.5, new ItemStack(egg)));
    }

    public static final class Egg extends BaseEntityBlock {
        public static final IntegerProperty HATCH = BlockStateProperties.HATCH;
        private static final VoxelShape SHAPE = Block.column(12.0, 0.0, 15.0);
        public final Breed breed;

        Egg(Breed breed, Properties properties) {
            super(properties);
            this.breed = breed;
            this.registerDefaultState(this.stateDefinition.any().setValue(HATCH, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(HATCH);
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
            return new Clutch(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level instanceof ServerLevel server ? createTickerHelper(type, CLUTCH, (l, pos, now, clutch) -> clutch.brood(server, pos, now)) : null;
        }

        /** Quem o põe no chão fica dono do filhote. */
        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
            super.setPlacedBy(level, pos, state, by, stack);
            if (by instanceof Player player && level.getBlockEntity(pos) instanceof Clutch clutch) clutch.hold(player.getUUID(), 0);
        }
    }

    /** O que está dentro do ovo: de quem é, de que cor e há quanto tempo choca. */
    public static final class Clutch extends BlockEntity {
        private int age, variant;
        private @Nullable UUID owner;

        public Clutch(BlockPos pos, BlockState state) {
            super(CLUTCH, pos, state);
        }

        void hold(@Nullable UUID owner, int variant) {
            this.owner = owner;
            this.variant = variant;
            this.setChanged();
        }

        public int age() {
            return this.age;
        }

        public void setAge(int age) {
            this.age = age;
            this.setChanged();
        }

        private void brood(ServerLevel level, BlockPos pos, BlockState state) {
            if (!(state.getBlock() instanceof Egg egg)) return;
            // o da tempestade choca quase duas vezes mais depressa enquanto troveja
            this.age += egg.breed == Breed.RAEVYX && level.isThundering() && level.getRandom().nextInt(8) != 0 ? 2 : 1;
            if (this.age % 20 == 0) this.setChanged();
            int crack = Math.min(2, this.age * 3 / egg.breed.hatch);
            if (this.age >= egg.breed.hatch) {
                level.removeBlock(pos, false);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.3, 0.3, 0.3, 0.05);
                level.playSound(null, pos, SoundEvents.SNIFFER_EGG_HATCH, SoundSource.BLOCKS, 0.9F, 0.9F);
                SaintDragon.hatch(level, Vec3.atBottomCenterOf(pos), egg.breed, this.owner, this.variant);
            } else if (crack != state.getValue(Egg.HATCH)) {
                level.setBlock(pos, state.setValue(Egg.HATCH, crack), Block.UPDATE_CLIENTS);
                level.playSound(null, pos, SoundEvents.SNIFFER_EGG_CRACK, SoundSource.BLOCKS, 0.7F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            }
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("Age", this.age);
            output.putInt("Variant", this.variant);
            output.storeNullable("Owner", UUIDUtil.CODEC, this.owner);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            this.age = input.getIntOr("Age", 0);
            this.variant = input.getIntOr("Variant", 0);
            this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        }
    }
}
