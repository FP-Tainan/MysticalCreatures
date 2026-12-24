package net.mysticalcreatures.block;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Ghost;

/** O que assombra os cemitérios: o baú com um fantasma dentro e a terra de onde eles saem à noite. */
public final class GraveyardBlocks {
    public static Block GHOST_CHEST, GRAVEYARD_SOIL;
    public static BlockEntityType<HauntedChest> HAUNTED_CHEST;
    /** Quantos fantasmas em volta já bastam para a terra. */
    private static final int CROWD = 10;

    private GraveyardBlocks() {}

    public static void register() {
        GHOST_CHEST = ModBlocks.registerWithItem("ghost_chest", GhostChest::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.5F)
                .sound(BlockSoundSets.WOOD).ignitedByLava(), new Item.Properties());
        HAUNTED_CHEST = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MysticalCreatures.id("ghost_chest"), new BlockEntityType<>(HauntedChest::new, Set.of(GHOST_CHEST)));
        GRAVEYARD_SOIL = ModBlocks.registerWithItem("graveyard_soil", Soil::new, BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(5.0F, 1.0F).sound(BlockSoundSets.GRAVEL).randomTicks(), new Item.Properties());
    }

    /** Dá sinal de redstone como o baú-armadilha. */
    private static final class GhostChest extends ChestBlock {
        GhostChest(Properties properties) {
            super(() -> HAUNTED_CHEST, SoundEvents.CHEST_OPEN, SoundEvents.CHEST_CLOSE, properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new HauntedChest(pos, state);
        }

        @Override
        protected Stat<Identifier> getOpenChestStat() {
            return Stats.CUSTOM.get(Stats.TRIGGER_TRAPPED_CHEST);
        }

        @Override
        protected boolean isSignalSource(BlockState state) {
            return true;
        }

        @Override
        protected int ownSignal(BlockState state, BlockGetter level, BlockPos pos) {
            return Math.clamp(ChestBlockEntity.getOpenCount(level, pos), 0, 15);
        }

        @Override
        protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
            return direction == Direction.UP ? state.getSignal(level, pos, direction) : 0;
        }
    }

    /** Cada vez que alguém o abre, um fantasma sai de dentro. */
    public static final class HauntedChest extends ChestBlockEntity {
        public HauntedChest(BlockPos pos, BlockState state) {
            super(HAUNTED_CHEST, pos, state);
        }

        @Override
        public void startOpen(ContainerUser user) {
            super.startOpen(user);
            if (!(this.level instanceof ServerLevel server) || this.isRemoved() || server.getDifficulty() == Difficulty.PEACEFUL || !(user.getLivingEntity() instanceof Player player) || player.isSpectator()) return;
            Ghost ghost = Ghost.haunt(server, Vec3.atCenterOf(this.worldPosition), server.getRandom().nextFloat() * 360.0F, 4, true);
            if (ghost != null && !player.isCreative()) ghost.setTarget(player);
        }

        @Override
        protected void signalOpenCount(Level level, BlockPos pos, BlockState state, int previous, int current) {
            super.signalOpenCount(level, pos, state, previous, current);
            if (previous == current) return;
            level.updateNeighborsAt(pos, state.getBlock());
            level.updateNeighborsAt(pos.below(), state.getBlock());
        }
    }

    /** À noite, com o ar livre em cima, às vezes solta um fantasma. */
    private static final class Soil extends Block {
        Soil(Properties properties) {
            super(properties);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (level.isBrightOutside() || level.getBlockState(pos.above()).isSolidRender() || random.nextInt(9) != 0 || level.getDifficulty() == Difficulty.PEACEFUL) return;
            if (level.getEntitiesOfClass(Ghost.class, new AABB(pos).inflate(32.0)).size() < CROWD) Ghost.haunt(level, Vec3.atCenterOf(pos), random.nextFloat() * 360.0F, 16, false);
        }
    }
}
