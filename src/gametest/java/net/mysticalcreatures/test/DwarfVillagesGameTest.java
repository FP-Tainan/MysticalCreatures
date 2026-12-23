package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.loot.LootTable;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.world.DwarfCavern;
import net.mysticalcreatures.world.DwarfVillageStructure;

/**
 * As vilas subterrâneas dos anões (fatia 14): os 58 moldes só com ids que existem, os moradores de cada uma, e as duas
 * nascendo dentro da caverna, com rocha em cima, num mundo com o relevo do jogo.
 */
public class DwarfVillagesGameTest {
    private static final String VILLAGES = "mysticalcreatures:dwarf_villages";

    @GameTest(environment = VILLAGES)
    public void templatesUseOnlyKnownIds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var found = level.getServer().getResourceManager().listResources("structure/dwarf_village", id -> id.getPath().endsWith(".nbt"));
        helper.assertTrue(found.size() == 58, "as vilas têm " + found.size() + " moldes, e não 58");
        var pools = level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        List<String> wrong = new ArrayList<>();
        Map<String, Integer> people = new TreeMap<>();
        int links = 0;
        for (var entry : found.entrySet()) {
            CompoundTag tag;
            try (var in = entry.getValue().open()) {
                tag = net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                tag = net.minecraft.util.datafix.DataFixTypes.STRUCTURE.updateToCurrentVersion(level.getServer().getFixerUpper(), tag, net.minecraft.nbt.NbtUtils.getDataVersion(tag, 500));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            String where = entry.getKey().getPath().replace("structure/dwarf_village/", "") + ": ";
            for (CompoundTag state : tag.getListOrEmpty("palette").compoundStream().toList()) {
                String name = state.getStringOr("Name", state.getStringOr("id", ""));
                if (!BuiltInRegistries.BLOCK.containsKey(Identifier.parse(name))) wrong.add(where + "bloco " + name);
            }
            for (CompoundTag block : tag.getListOrEmpty("blocks").compoundStream().toList()) {
                CompoundTag nbt = block.getCompoundOrEmpty("nbt");
                String table = nbt.getStringOr("LootTable", ""), pool = nbt.getStringOr("pool", "");
                if (!table.isEmpty() && level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(table))) == LootTable.EMPTY) wrong.add(where + "saque " + table);
                if (pool.isEmpty() || pool.equals("minecraft:empty")) continue;
                links++;
                if (!pools.containsKey(Identifier.parse(pool))) wrong.add(where + "conjunto " + pool);
            }
            for (CompoundTag entity : tag.getListOrEmpty("entities").compoundStream().toList()) {
                String id = entity.getCompoundOrEmpty("nbt").getStringOr("id", "");
                if (!BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(id))) wrong.add(where + "criatura " + id);
                people.merge(id.replace("mysticalcreatures:", ""), 1, Integer::sum);
            }
        }
        if (!wrong.isEmpty()) helper.fail(String.join("; ", wrong));
        helper.assertTrue(links > 30, "a planta da vila só tem " + links + " encaixes");
        Map<String, Integer> expected = Map.ofEntries(Map.entry("dwarf_king", 1), Map.entry("dwarf_guard", 11), Map.entry("dwarf_blacksmith", 2), Map.entry("dwarf_innkeeper", 2),
                Map.entry("dwarf_jeweler", 2), Map.entry("dwarf_villager", 9), Map.entry("skeleton_dwarf_king", 1), Map.entry("skeleton_dwarf_guard", 11), Map.entry("skeleton_dwarf_blacksmith", 2),
                Map.entry("skeleton_dwarf_innkeeper", 2), Map.entry("skeleton_dwarf_jeweler", 2), Map.entry("skeleton_dwarf_villager", 21), Map.entry("minecraft:armor_stand", 9), Map.entry("minecraft:item", 1));
        helper.assertTrue(people.equals(expected), "os moradores são " + people);
        for (String part : List.of("village", "abandoned_village", "center", "chief", "church", "houses", "shops", "large_deco", "small_deco")) {
            helper.assertTrue(pools.containsKey(MysticalCreatures.id("dwarf_village/" + part)), "falta o conjunto " + part);
        }
        helper.succeed();
    }

    /** O mundo de teste é plano e raso: a vila não cabe nele, e nasce num gerador com o relevo do jogo. */
    @GameTest(environment = VILLAGES, maxTicks = 100)
    public void villagesGrowUnderTheRock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var access = level.registryAccess();
        StructureSet set = access.lookupOrThrow(Registries.STRUCTURE_SET).getValue(MysticalCreatures.id("dwarf_village"));
        helper.assertTrue(set != null && set.placement() instanceof RandomSpreadStructurePlacement spread && spread.spacing() == 18 && spread.separation() == 10, "o espaçamento das vilas mudou");
        helper.assertTrue(set.structures().size() == 2 && set.structures().getFirst().weight() == 2 && set.structures().getLast().weight() == 1, "a proporção entre as vilas mudou");
        RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) set.placement();

        var settings = access.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        MultiNoiseBiomeSource biomes = MultiNoiseBiomeSource.createFromPreset(access.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(biomes, settings);
        long seed = 14L;
        RandomState random = RandomState.createForGenerator(access.lookupOrThrow(Registries.NOISE), seed, generator, level);
        for (StructureSet.StructureSelectionEntry entry : set.structures()) {
            DwarfVillageStructure village = (DwarfVillageStructure) entry.structure().value();
            helper.assertTrue(village.findGenerationPoint(new Structure.GenerationContext(access, level.getChunkSource().getGenerator(), biomes, random.createClimateSampler(SamplerContext.builder().build()),
                    level.getChunkSource().randomState(), level.getStructureTemplateManager(), seed, new ChunkPos(0, 0), level, biome -> true)).isEmpty(), "a vila nasceu no mundo raso");
            int born = 0, tried = 0;
            for (int gridX = -3; gridX < 3; gridX++) {
                for (int gridZ = -3; gridZ < 3; gridZ++) {
                    ChunkPos chunk = placement.getPotentialStructureChunk(seed, gridX * placement.spacing(), gridZ * placement.spacing());
                    tried++;
                    Optional<Structure.GenerationStub> stub = village.findValidGenerationPoint(new Structure.GenerationContext(access, generator, biomes, random.createClimateSampler(SamplerContext.builder().build()), random,
                            level.getStructureTemplateManager(), seed, chunk, level, village.biomes()::contains));
                    if (stub.isEmpty()) continue;
                    born++;
                    List<StructurePiece> pieces = stub.get().getPiecesBuilder().build().pieces();
                    helper.assertTrue(pieces.getFirst() instanceof DwarfCavern, "a caverna não é escavada primeiro");
                    BoundingBox cavern = pieces.getFirst().getBoundingBox();
                    // a caverna, a planta e os 17 encaixes dela: praça, chefe, igreja, 4 casas, 2 lojas, 2 enfeites grandes e 6 pequenos
                    helper.assertTrue(pieces.size() == 19, "a vila tem " + pieces.size() + " peças, e não 19");
                    for (StructurePiece piece : pieces) {
                        BoundingBox box = piece.getBoundingBox();
                        helper.assertTrue(cavern.minX() <= box.minX() && cavern.maxX() >= box.maxX() && cavern.minZ() <= box.minZ() && cavern.maxZ() >= box.maxZ() && cavern.minY() <= box.minY() && cavern.maxY() >= box.maxY(),
                                "a peça " + box + " saiu da caverna " + cavern);
                    }
                    int ground = generator.getFirstOccupiedHeight(cavern.getCenter().getX(), cavern.getCenter().getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    helper.assertTrue(cavern.maxY() + 10 <= ground && cavern.minY() > level.getMinY(), "a caverna vai de " + cavern.minY() + " a " + cavern.maxY() + " sob o chão " + ground);
                }
            }
            com.mojang.logging.LogUtils.getLogger().info("vilas dos anões: {} de {} lugares serviram", born, tried);
            helper.assertTrue(born >= 6, "só " + born + " de " + tried + " lugares serviram para a vila");
        }
        helper.succeed();
    }
}
