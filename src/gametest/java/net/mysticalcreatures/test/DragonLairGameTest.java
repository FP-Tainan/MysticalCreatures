package net.mysticalcreatures.test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.Element;
import net.mysticalcreatures.world.DragonBones;
import net.mysticalcreatures.world.DragonCave;
import net.mysticalcreatures.world.DragonRoost;

/** Os covis dos dragões: a caverna do adulto, o ninho do jovem, os baús, os esqueletos e os lírios (fatia 21). */
public class DragonLairGameTest {
    private static final String STRUCTURES = "mysticalcreatures:structures", CALM = "mysticalcreatures:ice";
    /** Longe das outras provas e do chão do mundo plano. */
    private static final int FAR = 24000, HIGH = 150;

    private static TagKey<Block> tag(String id) {
        return TagKey.create(Registries.BLOCK, MysticalCreatures.id(id));
    }

    private static AABB around(BoundingBox box) {
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).inflate(8.0);
    }

    private static List<ChunkPos> chunks(BoundingBox box) {
        return ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4)).toList();
    }

    private static void place(ServerLevel level, StructurePiece piece, ChunkPos chunk) {
        BoundingBox all = new BoundingBox(chunk.getMinBlockX(), level.getMinY() + 1, chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY(), chunk.getMaxBlockZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), all, chunk, piece.getBoundingBox().getCenter());
    }

    private static Map<BlockPos, BlockState> photo(ServerLevel level, BoundingBox box) {
        Map<BlockPos, BlockState> all = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) all.put(pos.immutable(), state);
        }
        return all;
    }

    private static int count(Map<BlockPos, BlockState> photo, Block block) {
        return (int) photo.values().stream().filter(state -> state.is(block)).count();
    }

    private static int chests(ServerLevel level, Map<BlockPos, BlockState> photo, String table, List<String> wrong) {
        int chests = 0;
        for (var entry : photo.entrySet()) {
            if (!entry.getValue().is(Blocks.CHEST)) continue;
            chests++;
            if (!(level.getBlockEntity(entry.getKey()) instanceof ChestBlockEntity chest) || chest.getLootTable() == null || !chest.getLootTable().identifier().equals(MysticalCreatures.id("chests/" + table))) wrong.add("baú sem o saque " + table);
        }
        return chests;
    }

    private static void clear(ServerLevel level, BoundingBox box, boolean ground) {
        level.getEntitiesOfClass(Entity.class, around(box), other -> !(other instanceof Player)).forEach(Entity::discard);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            int y = pos.getY() - HIGH;
            Block block = !ground || y >= 0 || y < -12 ? Blocks.AIR : y == -1 ? Blocks.GRASS_BLOCK : y > -4 ? Blocks.DIRT : Blocks.STONE;
            if (!level.getBlockState(pos).is(block)) level.setBlock(pos, block.defaultBlockState(), 2 | 16);
        }
    }

    /** Constrói a peça pedaço por pedaço, numa ordem e depois na outra: tem de sair a mesma. */
    private static Map<BlockPos, BlockState> build(ServerLevel level, StructurePiece piece, boolean ground, List<String> wrong) {
        BoundingBox box = piece.getBoundingBox();
        List<ChunkPos> chunks = new ArrayList<>(chunks(box));
        clear(level, box, ground);
        for (ChunkPos chunk : chunks) level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, chunk.getMinBlockX(), chunk.getMinBlockZ());
        chunks.reversed().forEach(chunk -> place(level, piece, chunk));
        Map<BlockPos, BlockState> before = photo(level, box);
        clear(level, box, ground);
        chunks.forEach(chunk -> place(level, piece, chunk));
        Map<BlockPos, BlockState> after = photo(level, box);
        if (!before.equals(after)) wrong.add("a ordem dos pedaços mudou o covil: " + before.entrySet().stream().filter(entry -> !entry.getValue().equals(after.get(entry.getKey()))).limit(3).toList());
        return after;
    }

    /** Força os pedaços do meio, para o dono contar como carregado. */
    private static void force(ServerLevel level, BlockPos center, boolean on) {
        ChunkPos middle = ChunkPos.containing(center);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.setChunkForced(middle.x() + x, middle.z() + z, on);
    }

    private static void ready(GameTestHelper helper, BlockPos center) {
        helper.assertTrue(helper.getLevel().areEntitiesActuallyLoadedAndTicking(ChunkPos.containing(center)), "o mundo ainda carrega");
    }

    // ---------------------------------------------------------------- as cavernas

    @GameTest(environment = STRUCTURES, maxTicks = 4000)
    public void fireDragonCaveStands(GameTestHelper helper) {
        cave(helper, Element.FIRE);
    }

    @GameTest(environment = STRUCTURES, maxTicks = 4000)
    public void iceDragonCaveStands(GameTestHelper helper) {
        cave(helper, Element.ICE);
    }

    @GameTest(environment = STRUCTURES, maxTicks = 4000)
    public void lightningDragonCaveStands(GameTestHelper helper) {
        cave(helper, Element.LIGHTNING);
    }

    /** Uma casca fechada de pedra do elemento, com minérios, estalactites e tesouro, e o adulto dormindo no meio. */
    private static void cave(GameTestHelper helper, Element element) {
        ServerLevel level = helper.getLevel();
        BlockPos center = new BlockPos(FAR + element.ordinal() * 320, HIGH, FAR);
        DragonCave cave = DragonCave.around(element, center, RandomSource.create(77L + element.ordinal()));
        force(level, center, true);
        helper.startSequence().thenWaitUntil(() -> ready(helper, center)).thenExecute(() -> {
            List<String> wrong = new ArrayList<>();
            BoundingBox box = cave.getBoundingBox().inflatedBy(1);
            Map<BlockPos, BlockState> photo = build(level, cave, false, wrong);
            IceBlocks.Ground ground = IceBlocks.GROUND.get(element);
            int stone = count(photo, ground.stone()), cobble = count(photo, ground.cobblestone()), piles = count(photo, IceBlocks.PILES.get(element));
            var ores = List.of(tag("dragon_cave_common_ores"), tag("dragon_cave_uncommon_ores"), tag("dragon_cave_rare_ores"), tag(element.id + "_dragon_cave_ores"));
            int ore = (int) photo.values().stream().filter(state -> ores.stream().anyMatch(state::is)).count();
            List<Dragon> owners = level.getEntitiesOfClass(Dragon.class, around(box));
            Dragon owner = owners.isEmpty() ? null : owners.getFirst();
            int chests = chests(level, photo, element.id + "_dragon_" + (owner != null && owner.isFemale() ? "female_cave" : "male_cave"), wrong);
            if (stone + cobble + piles + ore + chests != photo.size()) wrong.add("blocos estranhos");
            if (Math.abs(stone - cobble) > (stone + cobble) / 5) wrong.add("pedra " + stone + ", pedregulho " + cobble);
            if (ore < (stone + cobble) / 46 / 2 || ore > (stone + cobble) / 46 * 2) wrong.add("minérios " + ore);
            if (piles < 40 || chests < 1) wrong.add("moedas " + piles + ", baús " + chests);
            // do meio dá para andar pelo salão, mas não sair dele
            var open = new java.util.HashSet<BlockPos>(List.of(center));
            var next = new ArrayDeque<BlockPos>(open);
            boolean leaks = photo.containsKey(center);
            while (!next.isEmpty() && !leaks) {
                BlockPos at = next.poll();
                for (Direction side : Direction.values()) {
                    BlockPos to = at.relative(side);
                    if (!box.isInside(to)) leaks = true;
                    else if (!photo.containsKey(to) && open.add(to)) next.add(to);
                }
            }
            if (leaks || open.size() < 4000) wrong.add("o salão vaza ou é pequeno: " + open.size());
            if (owners.size() != 1 || owner.element() != element || !owner.isAsleep() || !owner.isAgeless() || !owner.isAdult() || owner.days() < 75 || owner.days() > 124 || owner.home() == null || owner.home().distanceTo(Vec3.atBottomCenterOf(center)) > 1.0) wrong.add("o dono: " + owners);
            clear(level, box, false);
            force(level, center, false);
            helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os ninhos

    @GameTest(environment = STRUCTURES, maxTicks = 4000)
    public void fireDragonRoostStands(GameTestHelper helper) {
        roost(helper, Element.FIRE);
    }

    @GameTest(environment = STRUCTURES, maxTicks = 4000)
    public void iceDragonRoostStands(GameTestHelper helper) {
        roost(helper, Element.ICE);
    }

    @GameTest(environment = STRUCTURES, maxTicks = 4000)
    public void lightningDragonRoostStands(GameTestHelper helper) {
        roost(helper, Element.LIGHTNING);
    }

    /** A bacia de terra estragada, os enfeites do elemento em volta, moedas e baús, e um jovem acordado. */
    private static void roost(GameTestHelper helper, Element element) {
        ServerLevel level = helper.getLevel();
        BlockPos center = new BlockPos(FAR + element.ordinal() * 320, HIGH, FAR + 480);
        DragonRoost roost = new DragonRoost(element, center, 16, true, 4242L + element.ordinal());
        force(level, center, true);
        helper.startSequence().thenWaitUntil(() -> ready(helper, center)).thenExecute(() -> {
            List<String> wrong = new ArrayList<>();
            Map<BlockPos, BlockState> photo = build(level, roost, true, wrong);
            IceBlocks.Ground ground = IceBlocks.GROUND.get(element);
            Map<String, Integer> found = new TreeMap<>();
            photo.values().forEach(state -> found.merge(state.getBlock().getDescriptionId().replaceAll(".*\\.", ""), 1, Integer::sum));
            for (Block block : new Block[] {ground.grass(), ground.dirt(), ground.gravel(), ground.cobblestone(), IceBlocks.PILES.get(element), Blocks.CHEST}) if (count(photo, block) == 0) wrong.add("sem " + block);
            Block own = switch (element) { case FIRE -> IceBlocks.ASH; case ICE -> IceBlocks.DRAGON_ICE; case LIGHTNING -> ground.stone(); };
            // no de raio os espigões passam da altura do chão
            long built = photo.entrySet().stream().filter(entry -> entry.getValue().is(own) && entry.getKey().getY() >= HIGH).count();
            if (built < 5) wrong.add("enfeites do elemento: " + built);
            if (photo.values().stream().anyMatch(state -> state.hasProperty(IceBlocks.REVERTS) && state.getValue(IceBlocks.REVERTS))) wrong.add("chão que volta ao que era");
            // de longe para perto a terra vai mudando
            if (!level.getBlockState(center.offset(38, -1, 0)).is(Blocks.GRASS_BLOCK)) wrong.add("a mudança foi longe demais");
            chests(level, photo, element.id + "_dragon_roost", wrong);
            List<Dragon> owners = level.getEntitiesOfClass(Dragon.class, around(roost.getBoundingBox()));
            Dragon owner = owners.isEmpty() ? null : owners.getFirst();
            if (owners.size() != 1 || owner.element() != element || owner.isAsleep() || !owner.isAgeless() || owner.isFemale() || owner.days() != 56 || owner.home() == null) wrong.add("o dono: " + owners);
            clear(level, roost.getBoundingBox(), false);
            force(level, center, false);
            helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong) + " em " + found);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- onde ficam

    /** No mundo de verdade cada covil acha lugar no bioma dele, longe do começo e na altura certa. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void lairsFindTheirPlaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        var generator = registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().overworld().orElseThrow().generator();
        var noise = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), 1234L, generator, level);
        var sampler = noise.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        var biomes = generator.getBiomeSource().createUncachedResolver(noise);
        List<String> wrong = new ArrayList<>();
        for (Element element : Element.values()) for (String shape : new String[] {"cave", "roost"}) {
            var structure = registries.lookupOrThrow(Registries.STRUCTURE).getValueOrThrow(ResourceKey.create(Registries.STRUCTURE, MysticalCreatures.id(element.id + "_dragon_" + shape)));
            if (structure.biomes().size() < 7) wrong.add(element + " " + shape + ": poucos biomas");
            int found = 0;
            for (int i = 0; i < 40000 && found < 8; i++) {
                var chunk = new ChunkPos((i % 200) * 8 - 800, (i / 200) * 8 - 800);
                if (!structure.biomes().contains(biomes.getNoiseBiome(chunk.x() * 4 + 2, 20, chunk.z() * 4 + 2))) continue;
                var start = structure.generate(Holder.direct(structure), level.dimension(), registries, generator, generator.getBiomeSource(), sampler, noise, level.getStructureTemplateManager(), 1234L, chunk, level, biome -> structure.biomes().contains(biome));
                if (start == null) continue;
                found++;
                BoundingBox box = start.getBoundingBox();
                BlockPos center = box.getCenter();
                if (Math.hypot(chunk.getMinBlockX() + 8, chunk.getMinBlockZ() + 8) < 1000.0) wrong.add("perto do começo: " + chunk);
                if (box.minX() < chunk.getMinBlockX() - 128 || box.maxX() > chunk.getMaxBlockX() + 128 || box.minZ() < chunk.getMinBlockZ() - 128 || box.maxZ() > chunk.getMaxBlockZ() + 128) wrong.add("grande demais: " + box);
                if (shape.equals("cave") ? center.getY() > 20 || center.getY() < level.getMinY() + 20 : center.getY() < 60) wrong.add(shape + " na altura " + center.getY());
            }
            if (shape.equals("cave")) wrong.addAll(neighbours(level, structure, generator, noise, sampler, biomes));
            if (found < 8) wrong.add(element + " " + shape + ": só " + found);
        }
        for (String set : new String[] {"dragon_caves", "dragon_roosts"}) if (registries.lookupOrThrow(Registries.STRUCTURE_SET).getValueOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, MysticalCreatures.id(set))).structures().size() != 3) wrong.add(set);
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** As cavernas que nascem mesmo, pelo sorteio do mapa, contra as vilas dos anões e as câmaras de desafio em volta. */
    private static List<String> neighbours(ServerLevel level, net.minecraft.world.level.levelgen.structure.Structure cave, net.minecraft.world.level.chunk.ChunkGenerator generator, RandomState noise,
            net.minecraft.world.level.biome.Climate.Sampler sampler, net.minecraft.world.level.biome.NoiseBiomeResolver biomes) {
        var registries = level.registryAccess();
        var sets = registries.lookupOrThrow(Registries.STRUCTURE_SET);
        List<String> wrong = new ArrayList<>();
        for (int cell = 0, caves = 0; cell < 100 && caves < 10; cell++) {
            var chunk = spread(sets, "mysticalcreatures:dragon_caves").getPotentialStructureChunk(1234L, (cell % 10) * 25 + 100, (cell / 10) * 25 + 100);
            if (!cave.biomes().contains(biomes.getNoiseBiome(chunk.x() * 4 + 2, 20, chunk.z() * 4 + 2))) continue;
            var start = cave.generate(Holder.direct(cave), level.dimension(), registries, generator, generator.getBiomeSource(), sampler, noise, level.getStructureTemplateManager(), 1234L, chunk, level, biome -> cave.biomes().contains(biome));
            if (start == null) continue;
            caves++;
            for (String set : new String[] {"mysticalcreatures:dwarf_village", "minecraft:trial_chambers"}) {
                var placement = spread(sets, set);
                for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
                    var there = new ChunkPos(chunk.x() + x, chunk.z() + z);
                    if (!placement.getPotentialStructureChunk(1234L, there.x(), there.z()).equals(there)) continue;
                    for (var entry : sets.getValueOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, net.minecraft.resources.Identifier.parse(set))).structures()) {
                        var other = entry.structure().value();
                        var found = other.generate(entry.structure(), level.dimension(), registries, generator, generator.getBiomeSource(), sampler, noise, level.getStructureTemplateManager(), 1234L, there, level, biome -> other.biomes().contains(biome));
                        // a caixa da estrutura pronta tem uma folga de rocha em volta; aqui valem as peças
                        if (found != null && BoundingBox.encapsulatingBoxes(found.getPieces().stream().map(StructurePiece::getBoundingBox).toList()).orElseThrow().intersects(start.getBoundingBox())) wrong.add("caverna em " + chunk + " dentro de " + set);
                    }
                }
            }
        }
        return wrong;
    }

    private static net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement spread(net.minecraft.core.Registry<net.minecraft.world.level.levelgen.structure.StructureSet> sets, String id) {
        return (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) sets.getValueOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, net.minecraft.resources.Identifier.parse(id))).placement();
    }

    /** O que sai dos baús: o de macho é o mais rico, e nada do que ficou de fora do porte. */
    @GameTest(environment = CALM)
    public void lairChestsAreFull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        Map<Element, Item[]> own = Map.of(Element.FIRE, new Item[] {Items.GOLD_INGOT, Items.EMERALD}, Element.ICE, new Item[] {Items.PACKED_ICE, Items.IRON_NUGGET}, Element.LIGHTNING, new Item[] {Items.COPPER_INGOT, Items.AMETHYST_SHARD});
        for (Element element : Element.values()) for (String kind : new String[] {"male_cave", "female_cave", "roost"}) {
            var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/" + element.id + "_dragon_" + kind)));
            Map<Item, Integer> got = new HashMap<>();
            boolean enchanted = false;
            for (int i = 0; i < 400; i++) for (ItemStack stack : table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST))) {
                got.merge(stack.getItem(), stack.getCount(), Integer::sum);
                enchanted |= stack.isEnchanted();
            }
            boolean male = kind.equals("male_cave");
            Item[] must = male ? new Item[] {Items.DIAMOND_CHESTPLATE, Items.ENCHANTED_BOOK, Items.BONE, Items.IRON_CHAIN} : own.get(element);
            if (!got.keySet().containsAll(Arrays.asList(must)) || enchanted != male || got.size() < 15) wrong.add(element + " " + kind + ": " + got);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** Os esqueletos nascem já em ossos; eles e os lírios estão nos biomas do original. */
    @GameTest(environment = CALM)
    public void bonesAndLiliesGrow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 2);
        for (Element element : Element.values()) {
            new DragonBones(element).place(level, level.getChunkSource().getGenerator(), level.getRandom(), at);
            List<Dragon> bones = level.getEntitiesOfClass(Dragon.class, new AABB(at).inflate(2.0));
            if (bones.size() != 1 || !bones.getFirst().isSkeletal() || bones.getFirst().element() != element || bones.getFirst().days() < 10) wrong.add("os ossos " + element + ": " + bones);
            bones.forEach(Entity::discard);
        }
        var placed = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        record Home(String feature, ResourceKey<Biome> biome, boolean there) {}
        for (Home home : List.of(new Home("fire_dragon_bones", Biomes.DESERT, true), new Home("ice_dragon_bones", Biomes.SNOWY_PLAINS, true), new Home("lightning_dragon_bones", Biomes.SAVANNA, true), new Home("fire_lily", Biomes.DESERT, true),
                new Home("frost_lily", Biomes.ICE_SPIKES, true), new Home("lightning_lily", Biomes.WINDSWEPT_SAVANNA, true), new Home("fire_lily", Biomes.PLAINS, false), new Home("ice_dragon_bones", Biomes.DESERT, false))) {
            var feature = placed.getValueOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, MysticalCreatures.id(home.feature)));
            if (biomes.getValueOrThrow(home.biome).getGenerationSettings().hasFeature(feature) != home.there) wrong.add(home.toString());
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }
}
