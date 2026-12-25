package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;

/**
 * As criaturas grandes demais para nascer a toda hora: cada uma já vem com o pedaço do mundo em que mora e não some. O
 * ciclope que anda pelos campos traz as ovelhas dele.
 */
public record WildBeasts(String kind, int min, int max, boolean sea, int sheep, boolean shunsVillages) implements Feature {
    public static final MapCodec<WildBeasts> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("creature").forGetter(WildBeasts::kind),
            Codec.intRange(1, 16).optionalFieldOf("min", 1).forGetter(WildBeasts::min),
            Codec.intRange(1, 16).optionalFieldOf("max", 1).forGetter(WildBeasts::max),
            Codec.BOOL.optionalFieldOf("sea", false).forGetter(WildBeasts::sea),
            Codec.intRange(0, 16).optionalFieldOf("sheep", 0).forGetter(WildBeasts::sheep),
            Codec.BOOL.optionalFieldOf("shuns_villages", false).forGetter(WildBeasts::shunsVillages)
    ).apply(i, WildBeasts::new));
    /** Nenhuma nasce a menos disto do centro do mundo. */
    private static final int CALM = 400, SPREAD = 5;

    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, MysticalCreatures.id("wild_beasts"), CODEC);
        add("wild_death_worm", BiomeSelectors.includeByKey(Biomes.DESERT));
        add("wild_sea_serpent", BiomeSelectors.tag(BiomeTags.IS_OCEAN));
        add("wild_stymphalian_birds", BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP));
        add("wild_cyclops", BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS));
        add("wild_purple_worm", BiomeSelectors.includeByKey(Biomes.DESERT, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS));
    }

    private static void add(String id, Predicate<BiomeSelectionContext> biomes) {
        BiomeModifications.addFeature(biomes, GenerationStep.Decoration.SURFACE_STRUCTURES, ResourceKey.create(Registries.PLACED_FEATURE, MysticalCreatures.id(id)));
    }

    @Override
    public MapCodec<WildBeasts> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if ((long) origin.getX() * origin.getX() + (long) origin.getZ() * origin.getZ() < (long) CALM * CALM) return false;
        if (this.shunsVillages && nearVillage(level, origin)) return false;
        int born = 0, many = this.min + random.nextInt(Math.max(1, this.max - this.min + 1));
        for (int i = 0; i < many; i++) if (this.born(level, random, origin, Kind.byId(this.kind).type(), many == 1 ? 0 : SPREAD, this.sea)) born++;
        for (int i = 0; born > 0 && i < this.sheep; i++) this.born(level, random, origin, EntityTypes.SHEEP, SPREAD, false);
        return born > 0;
    }

    /** Se há uma vila neste pedaço do mundo ou num dos oito em volta. */
    private static boolean nearVillage(WorldGenLevel level, BlockPos origin) {
        Registry<Structure> structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        int x = SectionPos.blockToSectionCoord(origin.getX()), z = SectionPos.blockToSectionCoord(origin.getZ());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (Map.Entry<Structure, LongSet> there : level.getChunk(x + dx, z + dz, ChunkStatus.STRUCTURE_REFERENCES).getAllReferences().entrySet()) {
                    if (!there.getValue().isEmpty() && structures.wrapAsHolder(there.getKey()).is(StructureTags.VILLAGE)) return true;
                }
            }
        }
        return false;
    }

    private boolean born(WorldGenLevel level, RandomSource random, BlockPos origin, EntityType<?> type, int spread, boolean sea) {
        int x = origin.getX() + (spread == 0 ? 0 : random.nextInt(spread * 2 + 1) - spread), z = origin.getZ() + (spread == 0 ? 0 : random.nextInt(spread * 2 + 1) - spread);
        BlockPos at = level.getHeightmapPos(sea ? Heightmap.Types.OCEAN_FLOOR_WG : Heightmap.Types.WORLD_SURFACE_WG, new BlockPos(x, 0, z));
        if (sea) at = at.above(1 + random.nextInt(30));
        // no mar, dentro da água; na terra, com chão firme e o corpo livre
        if (sea ? !level.getFluidState(at).is(FluidTags.WATER) : !level.getFluidState(at.below()).isEmpty() || !level.getBlockState(at.below()).isSolidRender()) return false;
        if (!(type.create(level.getLevel(), EntitySpawnReason.CHUNK_GENERATION) instanceof Mob mob)) return false;
        mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
        if (!sea && !level.noCollision(mob)) {
            mob.discard();
            return false;
        }
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.CHUNK_GENERATION, null);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return true;
    }
}
