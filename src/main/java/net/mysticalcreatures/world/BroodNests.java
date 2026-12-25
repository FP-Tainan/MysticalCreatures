package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.BroodBlocks;
import net.mysticalcreatures.block.BroodBlocks.BirchNest;
import net.mysticalcreatures.entity.brood.Phoenix;
import net.mysticalcreatures.entity.brood.Phoenix.Plume;

/**
 * O que a fatia 30 põe no mundo: o ninho das fênix, com a do lugar em cima do ovo; o ninho de casca das aranhas da bétula, encravado num
 * tronco; e a aranha do brejo que se faz de vitória-régia.
 */
public record BroodNests(Sort sort) implements Feature {
    /** O que se põe. */
    public enum Sort implements StringRepresentable {
        PHOENIX("phoenix"), BIRCH("birch"), LILY("lily");

        static final Codec<Sort> CODEC = StringRepresentable.fromEnum(Sort::values);
        private final String id;

        Sort(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }
    }

    public static final MapCodec<BroodNests> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Sort.CODEC.fieldOf("nest").forGetter(BroodNests::sort)).apply(i, BroodNests::new));
    /** Nenhum ninho de fênix a menos disto do centro do mundo. */
    private static final int CALM = 400;

    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, MysticalCreatures.id("brood_nest"), CODEC);
        Predicate<BiomeSelectionContext> land = BiomeSelectors.foundInOverworld().and(BiomeSelectors.tag(BiomeTags.IS_OCEAN).or(BiomeSelectors.tag(BiomeTags.IS_RIVER))
                .or(BiomeSelectors.includeByKey(Biomes.MUSHROOM_FIELDS, Biomes.DEEP_DARK, Biomes.LUSH_CAVES, Biomes.DRIPSTONE_CAVES)).negate());
        add("phoenix_roost", land, GenerationStep.Decoration.SURFACE_STRUCTURES);
        add("phoenix_roost_cave", BiomeSelectors.includeByKey(Biomes.LUSH_CAVES, Biomes.DRIPSTONE_CAVES), GenerationStep.Decoration.UNDERGROUND_STRUCTURES);
        add("phoenix_roost_nether", BiomeSelectors.foundInTheNether(), GenerationStep.Decoration.UNDERGROUND_DECORATION);
        add("phoenix_roost_end", BiomeSelectors.includeByKey(Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS), GenerationStep.Decoration.SURFACE_STRUCTURES);
        add("birch_nests", BiomeSelectors.includeByKey(Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST), GenerationStep.Decoration.TOP_LAYER_MODIFICATION);
        add("spider_lily_pads", BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP), GenerationStep.Decoration.VEGETAL_DECORATION);
    }

    private static void add(String id, Predicate<BiomeSelectionContext> biomes, GenerationStep.Decoration step) {
        BiomeModifications.addFeature(biomes, step, ResourceKey.create(Registries.PLACED_FEATURE, MysticalCreatures.id(id)));
    }

    @Override
    public MapCodec<BroodNests> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        return switch (this.sort) {
            case PHOENIX -> (long) origin.getX() * origin.getX() + (long) origin.getZ() * origin.getZ() >= (long) CALM * CALM && roost(level, random, origin);
            case BIRCH -> birch(level, random, origin);
            case LILY -> lily(level, origin);
        };
    }

    // ---------------------------------------------------------------- a fênix

    /** A pedra do ninho, a borda, o que forra o fundo e o que brilha nos cantos, para cada plumagem. */
    private record Stuff(Block base, Block rim, Block lining, Block spark) {}

    private static Stuff stuff(Plume plume) {
        return switch (plume) {
            case FIRE, TWILIGHT -> new Stuff(Blocks.COBBLESTONE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.HAY_BLOCK, Blocks.MAGMA_BLOCK);
            case CLOUD -> new Stuff(Blocks.CALCITE, Blocks.STRIPPED_BIRCH_LOG, Blocks.SMOOTH_QUARTZ, Blocks.SEA_LANTERN);
            case DESERT -> new Stuff(Blocks.SMOOTH_SANDSTONE, Blocks.STRIPPED_ACACIA_LOG, Blocks.HAY_BLOCK, Blocks.GLOWSTONE);
            case ENDER -> new Stuff(Blocks.END_STONE_BRICKS, Blocks.PURPUR_PILLAR, Blocks.PURPUR_BLOCK, Blocks.CRYING_OBSIDIAN);
            case NETHER -> new Stuff(Blocks.BLACKSTONE, Blocks.POLISHED_BASALT, Blocks.SOUL_SOIL, Blocks.GLOWSTONE);
            case SKELETON -> new Stuff(Blocks.DEEPSLATE, Blocks.BONE_BLOCK, Blocks.GRAVEL, Blocks.BONE_BLOCK);
            case SNOWY -> new Stuff(Blocks.PACKED_ICE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SNOW_BLOCK, Blocks.SEA_LANTERN);
            case WATER -> new Stuff(Blocks.PRISMARINE_BRICKS, Blocks.STRIPPED_MANGROVE_LOG, Blocks.PRISMARINE, Blocks.SEA_LANTERN);
        };
    }

    /** Uma tigela de três blocos de raio, pousada no chão: a borda alta, o ovo no meio e a fênix do lado dele. */
    private static boolean roost(WorldGenLevel level, RandomSource random, BlockPos origin) {
        BlockPos floor = origin.below();
        // o ninho inteiro num chão mais ou menos plano, seco e com lugar para as asas
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            if (x * x + z * z > 13) continue;
            BlockPos at = floor.offset(x, 0, z);
            if (!level.getFluidState(at).isEmpty() || !level.getBlockState(at.above()).getFluidState().isEmpty()) return false;
            if (level.getBlockState(at.above(2)).isSolidRender() || level.getBlockState(at.above(3)).isSolidRender()) return false;
            if (!solid(level, at) && !solid(level, at.below()) && !solid(level, at.below(2))) return false;
        }
        if (!solid(level, floor)) return false;
        Plume plume = Plume.at(level, origin);
        Stuff stuff = stuff(plume);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            int far = x * x + z * z;
            if (far > 13) continue;
            boolean rim = far > 5;
            for (int y = 0; y >= -2; y--) {
                BlockPos at = floor.offset(x, y, z);
                if (y < 0 && solid(level, at)) break;
                level.setBlock(at, (y == 0 && !rim ? stuff.lining : stuff.base).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            BlockPos above = floor.offset(x, 1, z);
            boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
            // a borda se abre num ponto ou noutro, como um ninho feito aos pedaços
            boolean wall = rim && (corner || random.nextInt(5) != 0);
            level.setBlock(above, (!wall ? Blocks.AIR : corner ? stuff.spark : stuff.rim).defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int y = 2; y <= 4; y++) if (!level.isEmptyBlock(floor.offset(x, y, z)) && !level.getBlockState(floor.offset(x, y, z)).isSolidRender()) level.setBlock(floor.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(origin, BroodBlocks.DORMANT_EGG.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (plume.kind().type().create(level.getLevel(), EntitySpawnReason.CHUNK_GENERATION) instanceof Phoenix mother) {
            mother.snapTo(origin.getX() + 1.6, origin.getY(), origin.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
            mother.finalizeSpawn(level, level.getCurrentDifficultyAt(origin), EntitySpawnReason.CHUNK_GENERATION, null);
            mother.setPersistenceRequired();
            level.addFreshEntity(mother);
        }
        return true;
    }

    private static boolean solid(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isSolidRender() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS);
    }

    // ---------------------------------------------------------------- as aranhas

    /** Procura um tronco de bétula por perto e crava nele o ninho, com o olho para fora; nos troncos altos, às vezes dois. */
    private static boolean birch(WorldGenLevel level, RandomSource random, BlockPos origin) {
        List<BlockPos> trunks = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-6, -4, -6), origin.offset(6, 8, 6)))
            if (level.getBlockState(at).is(Blocks.BIRCH_LOG) && level.getBlockState(at.above()).is(Blocks.BIRCH_LOG) && level.getBlockState(at.below(2)).is(Blocks.BIRCH_LOG)) trunks.add(at.immutable());
        int nests = 0, wanted = 1 + random.nextInt(2);
        while (nests < wanted && !trunks.isEmpty()) {
            BlockPos at = trunks.remove(random.nextInt(trunks.size()));
            Direction face = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            BlockState front = level.getBlockState(at.relative(face));
            if (!front.isAir() && !(front.getBlock() instanceof LeavesBlock)) continue;
            if (front.getBlock() instanceof LeavesBlock) level.setBlock(at.relative(face), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(at, BroodBlocks.BIRCH_NEST.defaultBlockState().setValue(BirchNest.FACING, face), Block.UPDATE_CLIENTS);
            // um pouco de teia nas folhas em volta
            for (int i = 0; i < 6; i++) {
                BlockPos web = at.offset(random.nextInt(5) - 2, random.nextInt(4), random.nextInt(5) - 2);
                if (level.isEmptyBlock(web) && level.getBlockState(web.above()).is(BlockTags.LEAVES)) level.setBlock(web, Blocks.COBWEB.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            trunks.removeIf(other -> other.closerThan(at, 4.0));
            nests++;
        }
        return nests > 0;
    }

    private static boolean lily(WorldGenLevel level, BlockPos origin) {
        BlockState pad = BroodBlocks.SPIDER_LILY_PAD.defaultBlockState();
        // debaixo dela cabe a aranha
        if (!level.isEmptyBlock(origin) || !level.getFluidState(origin.below()).is(FluidTags.WATER) || !pad.canSurvive(level, origin)) return false;
        level.setBlock(origin, pad, Block.UPDATE_CLIENTS);
        return true;
    }
}
