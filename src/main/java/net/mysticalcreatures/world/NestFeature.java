package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.mysticalcreatures.MysticalCreatures;

/**
 * Os ninhos e ovos soltos das feras raras do Luminous Beasts (fatia 12): põe um molde (sem o ar dele) no ponto que a
 * colocação escolheu, deslocado de {@code offset}, com a chance extra do original ({@code chance}) e, para o ninho
 * da fênix do vento, só acima de {@code min_y}. Os de serpente de coral giram e espelham ao acaso.
 */
public record NestFeature(Identifier template, Vec3i offset, float chance, int minY, boolean randomTurn) implements Feature {
    public static final MapCodec<NestFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Identifier.CODEC.fieldOf("template").forGetter(NestFeature::template),
            Vec3i.CODEC.optionalFieldOf("offset", Vec3i.ZERO).forGetter(NestFeature::offset),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(NestFeature::chance),
            Codec.INT.optionalFieldOf("min_y", Integer.MIN_VALUE).forGetter(NestFeature::minY),
            Codec.BOOL.optionalFieldOf("random_turn", false).forGetter(NestFeature::randomTurn)
    ).apply(i, NestFeature::new));

    /**
     * O tipo e onde cada ninho entra: o de fênix nas badlands, o da fênix do vento nos picos, o ovo de serpente nos
     * oceanos frios e o de coral no oceano quente (o original pede os mesmos biomas).
     */
    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, MysticalCreatures.id("nest"), CODEC);
        add("phoenix_nest", BiomeSelectors.tag(BiomeTags.IS_BADLANDS), GenerationStep.Decoration.SURFACE_STRUCTURES);
        add("wind_phoenix_nest", BiomeSelectors.includeByKey(Biomes.FROZEN_PEAKS, Biomes.JAGGED_PEAKS, Biomes.STONY_PEAKS), GenerationStep.Decoration.SURFACE_STRUCTURES);
        add("sea_viper_egg", BiomeSelectors.includeByKey(Biomes.COLD_OCEAN, Biomes.DEEP_COLD_OCEAN, Biomes.DEEP_FROZEN_OCEAN, Biomes.FROZEN_OCEAN),
                GenerationStep.Decoration.SURFACE_STRUCTURES);
        add("coral_sea_viper_egg", BiomeSelectors.includeByKey(Biomes.WARM_OCEAN), GenerationStep.Decoration.TOP_LAYER_MODIFICATION);
    }

    private static void add(String id, java.util.function.Predicate<BiomeSelectionContext> biomes, GenerationStep.Decoration step) {
        BiomeModifications.addFeature(biomes, step, ResourceKey.create(Registries.PLACED_FEATURE, MysticalCreatures.id(id)));
    }

    @Override
    public MapCodec<NestFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
        if (origin.getY() <= this.minY || random.nextFloat() >= this.chance) return false;
        StructureTemplate template = level.getLevel().getServer().getStructureTemplateManager().getOrEmpty(this.template);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRandom(random).setIgnoreEntities(false)
                .addProcessor(new BlockIgnoreProcessor(java.util.List.of(Blocks.AIR, Blocks.STRUCTURE_BLOCK)));
        if (this.randomTurn) settings.setRotation(Rotation.getRandom(random)).setMirror(Mirror.values()[random.nextInt(2)]);
        BlockPos at = origin.offset(this.offset);
        return template.placeInWorld(level, at, at, settings, random, 4);
    }
}
