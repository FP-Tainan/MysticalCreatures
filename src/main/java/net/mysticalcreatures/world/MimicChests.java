package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.storage.loot.LootTable;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.prim.ChestMimic;
import net.mysticalcreatures.item.PrimItems;

/**
 * Os baús suspeitos das cavernas: ao abrir, um terço é um mímico, um terço é uma armadilha (com saque pobre) e um terço é um
 * tesouro. O orbe do mímico marca um baú vazio para sempre trazer um mímico.
 */
public final class MimicChests {
    /** O que o baú marcado guarda: a surpresa das cavernas ou o mímico certo do orbe. */
    public static final int SURPRISE = 1, MIMIC = 2;
    public static AttachmentType<Integer> MARK;
    public static final ResourceKey<LootTable> TRAP = ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/mimic_trap")), TREASURE = ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/mimic_treasure"));

    private MimicChests() {}

    public static void register() {
        MARK = AttachmentRegistry.createPersistent(MysticalCreatures.id("mimic_chest"), Codec.INT);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, MysticalCreatures.id("mimic_chest"), Placer.CODEC);
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_STRUCTURES, ResourceKey.create(Registries.PLACED_FEATURE, MysticalCreatures.id("mimic_chest")));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> open(player, level, hand, hit.getBlockPos()));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
            // no criativo, bater com o orbe marca uma surpresa
            if (!player.isCreative() || !player.getMainHandItem().is(PrimItems.MIMIC_ORB) || !(single(level, pos) instanceof ChestBlockEntity chest)) return InteractionResult.PASS;
            if (level instanceof ServerLevel server && chest.isEmpty() && !chest.hasAttached(MARK)) mark(server, chest, SURPRISE);
            return InteractionResult.SUCCESS;
        });
    }

    /** O baú simples nesta posição; os duplos não contam. */
    private static net.minecraft.world.level.block.entity.@org.jspecify.annotations.Nullable BlockEntity single(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) == ChestType.SINGLE ? level.getBlockEntity(pos) : null;
    }

    private static void mark(ServerLevel level, ChestBlockEntity chest, int mark) {
        chest.setAttached(MARK, mark);
        chest.setChanged();
        puff(level, chest.getBlockPos());
    }

    private static void puff(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.02);
    }

    static InteractionResult open(Player player, Level world, InteractionHand hand, BlockPos pos) {
        if (!(world instanceof ServerLevel level) || player.isSpectator() || hand != InteractionHand.MAIN_HAND || !(single(level, pos) instanceof ChestBlockEntity chest)) return InteractionResult.PASS;
        int mark = chest.getAttachedOrElse(MARK, 0);
        if (mark == 0) {
            if (!player.getMainHandItem().is(PrimItems.MIMIC_ORB) || !chest.isEmpty()) return InteractionResult.PASS;
            player.getMainHandItem().consume(1, player);
            mark(level, chest, MIMIC);
            return InteractionResult.SUCCESS;
        }
        return spring(level, pos, chest, mark == MIMIC ? 0 : level.getRandom().nextInt(3), mark == SURPRISE);
    }

    /** 0 = mímico, 1 = armadilha, 2 = tesouro. */
    public static InteractionResult spring(ServerLevel level, BlockPos pos, ChestBlockEntity chest, int surprise, boolean mayExplode) {
        chest.removeAttached(MARK);
        chest.setChanged();
        if (surprise == 2) {
            chest.setLootTable(TREASURE, level.getRandom().nextLong());
            return InteractionResult.PASS;
        }
        puff(level, pos);
        if (surprise == 0) {
            float turn = level.getBlockState(pos).getValue(ChestBlock.FACING).toYRot();
            level.removeBlock(pos, false);
            if (Kind.byId("primitive_mimic").type().create(level, EntitySpawnReason.TRIGGERED) instanceof ChestMimic mimic) {
                mimic.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, turn, 0.0F);
                mimic.yBodyRot = mimic.yHeadRot = turn;
                if (mayExplode && level.getRandom().nextInt(10) == 0) mimic.lightFuse();
                mimic.setPersistenceRequired();
                level.addFreshEntity(mimic);
            }
            return InteractionResult.SUCCESS;
        }
        chest.setLootTable(TRAP, level.getRandom().nextLong());
        switch (level.getRandom().nextInt(4)) {
            case 0 -> release(level, pos, Kind.byId("skeleton_warrior").type());
            case 1 -> {
                for (int i = 0; i < 3; i++) release(level, pos, EntityTypes.BAT);
            }
            default -> release(level, pos, Kind.byId("haunted_tool").type());
        }
        return InteractionResult.SUCCESS;
    }

    private static void release(ServerLevel level, BlockPos pos, EntityType<? extends Mob> type) {
        type.spawn(level, pos.above(), EntitySpawnReason.TRIGGERED);
    }

    /** Na coluna sorteada, de baixo para cima, o primeiro vão de ar sobre chão firme recebe um baú marcado. */
    public record Placer(int maxY) implements Feature {
        public static final MapCodec<Placer> CODEC = Codec.INT.fieldOf("max_y").xmap(Placer::new, Placer::maxY);

        @Override
        public MapCodec<Placer> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            BlockPos.MutableBlockPos pos = origin.mutable();
            for (int y = level.getMinY() + 5; y < this.maxY; y++) {
                pos.setY(y);
                if (!level.isEmptyBlock(pos)) continue;
                BlockState floor = level.getBlockState(pos.below());
                if (!floor.isFaceSturdy(level, pos.below(), Direction.UP) || floor.is(BlockTags.LEAVES)) continue;
                level.setBlock(pos, Blocks.CHEST.defaultBlockState().rotate(Rotation.getRandom(random)), 2);
                if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) return false;
                chest.setAttached(MARK, SURPRISE);
                return true;
            }
            return false;
        }
    }
}
