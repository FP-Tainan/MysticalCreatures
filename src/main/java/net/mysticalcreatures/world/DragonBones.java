package net.mysticalcreatures.world;

import com.mojang.serialization.MapCodec;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.Element;

/** O esqueleto de um dragão que morreu ali faz tempo, de qualquer idade; e, junto dele, onde nascem os três lírios. */
public record DragonBones(Element element) implements Feature {
    public static final MapCodec<DragonBones> CODEC = Element.CODEC.fieldOf("element").xmap(DragonBones::new, DragonBones::element);

    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, MysticalCreatures.id("dragon_bones"), CODEC);
        Predicate<BiomeSelectionContext> snow = BiomeSelectors.includeByKey(Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.SNOWY_TAIGA, Biomes.SNOWY_BEACH, Biomes.GROVE, Biomes.SNOWY_SLOPES, Biomes.JAGGED_PEAKS, Biomes.FROZEN_PEAKS);
        Predicate<BiomeSelectionContext> savanna = BiomeSelectors.tag(BiomeTags.IS_SAVANNA);
        add("fire_dragon_bones", BiomeSelectors.includeByKey(Biomes.DESERT), GenerationStep.Decoration.SURFACE_STRUCTURES);
        add("ice_dragon_bones", snow, GenerationStep.Decoration.SURFACE_STRUCTURES);
        add("lightning_dragon_bones", savanna, GenerationStep.Decoration.SURFACE_STRUCTURES);
        add("fire_lily", savanna.or(BiomeSelectors.tag(BiomeTags.IS_JUNGLE)).or(BiomeSelectors.includeByKey(Biomes.DESERT, Biomes.MANGROVE_SWAMP, Biomes.STONY_PEAKS, Biomes.ERODED_BADLANDS)), GenerationStep.Decoration.VEGETAL_DECORATION);
        add("frost_lily", snow, GenerationStep.Decoration.VEGETAL_DECORATION);
        add("lightning_lily", savanna, GenerationStep.Decoration.VEGETAL_DECORATION);
    }

    private static void add(String id, Predicate<BiomeSelectionContext> biomes, GenerationStep.Decoration step) {
        BiomeModifications.addFeature(biomes, step, ResourceKey.create(Registries.PLACED_FEATURE, MysticalCreatures.id(id)));
    }

    @Override
    public MapCodec<DragonBones> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!level.getFluidState(origin.below()).isEmpty() || !(this.element.dragon().type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Dragon dragon)) return false;
        int days = 10 + random.nextInt(100);
        dragon.snapTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, random.nextInt(360), 0.0F);
        dragon.yBodyRot = dragon.yHeadRot = dragon.getYRot();
        dragon.born(random.nextInt(4), random.nextBoolean(), days);
        dragon.layDead(days / 5 / 2);
        level.addFreshEntity(dragon);
        return true;
    }
}
