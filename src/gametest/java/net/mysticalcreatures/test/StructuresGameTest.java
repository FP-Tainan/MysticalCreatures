package net.mysticalcreatures.test;

import java.util.List;
import java.util.Optional;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.GnomeStatueBlock;
import net.mysticalcreatures.block.LizardBannerBlock;
import net.mysticalcreatures.block.LizardBannerBlockEntity;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.entity.Creature;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.ConstantHeight;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.phys.AABB;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.world.CampStructure;

/**
 * As estruturas da fatia 11. A estátua de gnomo (Gnyfty Gnomes) aparece na plantação das aldeias do jogo e guarda o
 * gnomo. O acampamento dos orcs (The Orcs) é o molde do original com os nossos ids: 6 orcs fixos, o
 * aldeão preso, 3 geradores e os baús do jogo; só nasce em chão quase plano perto do nível do mar.
 */
public class StructuresGameTest {
    private static final String STRUCTURES = "mysticalcreatures:structures";

    private static CompoundTag saved(GameTestHelper helper, int x, int y, int z) {
        BlockEntity entity = helper.getBlockEntity(new BlockPos(x, y, z), BlockEntity.class);
        return entity.saveWithoutMetadata(helper.getLevel().registryAccess());
    }

    private static void spawner(GameTestHelper helper, int x, int y, int z, String creature) {
        helper.assertBlockPresent(Blocks.SPAWNER, new BlockPos(x, y, z));
        CompoundTag data = saved(helper, x, y, z).getCompoundOrEmpty("SpawnData");
        String id = data.getCompoundOrEmpty("entity").getStringOr("id", "");
        helper.assertTrue(id.equals("mysticalcreatures:" + creature), "o gerador em " + x + "," + y + "," + z + " solta " + id);
        // a qualquer luz, como no original (lá os orcs não tinham regra de spawn); a regra 0..15 grava vazia, por ser a padrão
        helper.assertTrue(data.contains("custom_spawn_rules"), "o gerador do " + creature + " só solta no escuro");
    }

    private static void loot(GameTestHelper helper, int x, int y, int z, String table) {
        RandomizableContainerBlockEntity box = helper.getBlockEntity(new BlockPos(x, y, z), RandomizableContainerBlockEntity.class);
        String got = box.getLootTable() == null ? "nenhuma" : box.getLootTable().identifier().toString();
        helper.assertTrue(got.equals("minecraft:chests/" + table), "o baú em " + x + "," + y + "," + z + " tem a tabela " + got);
    }

    /** O molde do acampamento, como o original o deixa: blocos convertidos, geradores, baús e os orcs fixos. */
    @GameTest(environment = STRUCTURES, structure = "mysticalcreatures:orc_camp")
    public void orcCampHasItsOrcs(GameTestHelper helper) {
        spawner(helper, 7, 0, 7, "orc_grunt");
        spawner(helper, 25, 2, 5, "orc_shaman");
        spawner(helper, 3, 7, 13, "orc_ranger");
        loot(helper, 12, 1, 29, "end_city_treasure");
        loot(helper, 2, 2, 8, "village/village_weaponsmith");
        loot(helper, 3, 3, 25, "pillager_outpost");
        loot(helper, 22, 0, 20, "simple_dungeon");

        // o barril do tesouro: a picareta encantada passou do formato do 1.19 para o de agora
        BarrelBlockEntity treasure = helper.getBlockEntity(new BlockPos(17, 0, 3), BarrelBlockEntity.class);
        ItemStack pickaxe = ItemStack.EMPTY;
        int diamonds = 0;
        for (int i = 0; i < treasure.getContainerSize(); i++) {
            ItemStack stack = treasure.getItem(i);
            if (stack.is(Items.DIAMOND_PICKAXE)) pickaxe = stack;
            if (stack.is(Items.DIAMOND)) diamonds += stack.getCount();
        }
        helper.assertTrue(diamonds == 8, "o barril do tesouro tem " + diamonds + " diamantes");
        Holder<net.minecraft.world.item.enchantment.Enchantment> fortune = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(fortune, pickaxe) == 3, "a picareta do tesouro perdeu a Fortuna III");

        // blocos que mudaram de nome depois do 1.19: o jogo converte ao ler o molde
        int chains = 0, grass = 0;
        for (int x = 0; x < 32; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 32; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (helper.getBlockState(pos).is(Blocks.IRON_CHAIN)) chains++;
                    if (helper.getBlockState(pos).is(Blocks.SHORT_GRASS)) grass++;
                }
            }
        }
        helper.assertTrue(chains == 9, "o acampamento tem " + chains + " correntes, e não 9");
        helper.assertTrue(grass > 100, "o mato do acampamento sumiu (" + grass + ")");

        // os 6 orcs fixos, que não somem, e o aldeão na jaula alta
        AABB camp = helper.getBounds();
        int grunts = 0, rangers = 0, shamans = 0, warlords = 0, villagers = 0;
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, camp)) {
            String id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
            switch (id) {
                case "mysticalcreatures:orc_grunt" -> grunts++;
                case "mysticalcreatures:orc_ranger" -> rangers++;
                case "mysticalcreatures:orc_shaman" -> shamans++;
                case "mysticalcreatures:orc_warlord" -> warlords++;
                default -> { }
            }
            if (entity.getType() == EntityTypes.VILLAGER) {
                villagers++;
                helper.assertTrue(helper.relativePos(entity.blockPosition()).getY() >= 5, "o aldeão saiu da jaula");
            }
            if (id.startsWith("mysticalcreatures:orc_")) helper.assertTrue(((Mob) entity).isPersistenceRequired(), "um " + id + " do acampamento pode sumir");
        }
        helper.assertTrue(grunts == 3 && rangers == 1 && shamans == 1 && warlords == 1 && villagers == 1,
                "o acampamento tem " + grunts + " grunts, " + rangers + " batedores, " + shamans + " xamãs, " + warlords + " chefes e " + villagers + " aldeões");
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, camp.inflate(2.0))) entity.discard();
        helper.succeed();
    }

    private static Structure.GenerationContext context(ServerLevel level, ChunkPos chunk) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        return new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(), random.createClimateSampler(SamplerContext.builder().build()), random,
                level.getStructureTemplateManager(), level.getSeed(), chunk, level, biome -> true);
    }

    /** O acampamento só sai com o centro entre Y 65 e 70 e o chão em volta a no máximo 5 blocos dessa altura. */
    @GameTest(environment = STRUCTURES)
    public void orcCampNeedsFlatGroundNearTheSea(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CampStructure camp = (CampStructure) level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(MysticalCreatures.id("orc_camp"));
        helper.assertTrue(camp != null, "a estrutura orc_camp não carregou");
        StructureSet set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(MysticalCreatures.id("orc_camp"));
        helper.assertTrue(set != null && set.placement() instanceof RandomSpreadStructurePlacement spread && spread.spacing() == 40 && spread.separation() == 30,
                "o espaçamento do acampamento não é o do original");

        ChunkPos chunk = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO));
        BlockPos middle = chunk.getMiddleBlockPosition(0);
        int ground = level.getChunkSource().getGenerator().getFirstOccupiedHeight(middle.getX(), middle.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level,
                level.getChunkSource().randomState());
        helper.assertTrue(ground < 60 || ground > 75, "o mundo de teste já está na altura do acampamento (" + ground + ")");
        helper.assertTrue(camp.findGenerationPoint(context(level, chunk)).isEmpty(), "o acampamento nasceu longe do nível do mar");

        // o mesmo acampamento, com a faixa de altura deste chão: aqui é plano, então ele sai, um bloco abaixo do chão
        Holder<StructureTemplatePool> pool = level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL)
                .getOrThrow(ResourceKey.create(Registries.TEMPLATE_POOL, MysticalCreatures.id("orc_camp")));
        Structure.StructureSettings settings = new Structure.StructureSettings(camp.biomes(), camp.spawnOverrides(), camp.step(), camp.terrainAdaptation());
        CampStructure here = new CampStructure(settings, pool, 2, ConstantHeight.of(VerticalAnchor.absolute(-2)), Optional.of(Heightmap.Types.WORLD_SURFACE_WG), 80,
                Optional.of(new CampStructure.Terrain(ground - 1, ground - 1, 5, true, List.of(16, 32))));
        Optional<Structure.GenerationStub> stub = here.findGenerationPoint(context(level, chunk));
        helper.assertTrue(stub.isPresent(), "o acampamento não nasceu no chão plano");
        helper.assertTrue(stub.get().position().getY() == ground - 1, "o acampamento ficou na altura " + stub.get().position().getY() + ", e não " + (ground - 1));
        CampStructure steep = new CampStructure(settings, pool, 2, ConstantHeight.of(VerticalAnchor.absolute(-2)), Optional.of(Heightmap.Types.WORLD_SURFACE_WG), 80,
                Optional.of(new CampStructure.Terrain(ground - 1, ground - 1, 0, true, List.of(16, 32))));
        helper.assertTrue(steep.findGenerationPoint(context(level, chunk)).isEmpty(), "o acampamento ignorou o degrau do chão");
        helper.succeed();
    }
    private static final String LIZARD_CAMP = "mysticalcreatures:lizard_camp/build";

    /** As torres do acampamento dos lagartos (tral): 4 estandartes virados para fora, 4 baús e os 6 lagartos fixos. */
    @GameTest(environment = STRUCTURES, structure = LIZARD_CAMP)
    public void lizardCampHasItsLizards(GameTestHelper helper) {
        int[][] banners = {{5, 7, 12}, {15, 7, 22}, {25, 15, 10}, {5, 16, 23}};
        net.minecraft.core.Direction[] facings = {net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.WEST,
                net.minecraft.core.Direction.SOUTH};
        for (int i = 0; i < banners.length; i++) {
            BlockPos pos = new BlockPos(banners[i][0], banners[i][1], banners[i][2]);
            BlockState state = helper.getBlockState(pos);
            helper.assertTrue(state.is(ModBlocks.LIZARD_BANNER) && state.getValue(LizardBannerBlock.FACING) == facings[i],
                    "em " + pos.toShortString() + " devia haver um estandarte virado para " + facings[i] + ", e há " + state);
            helper.getBlockEntity(pos, LizardBannerBlockEntity.class);
        }
        for (int[] chest : new int[][] {{7, 0, 13}, {16, 0, 21}, {24, 8, 9}, {6, 9, 24}}) {
            RandomizableContainerBlockEntity box = helper.getBlockEntity(new BlockPos(chest[0], chest[1], chest[2]), RandomizableContainerBlockEntity.class);
            String got = box.getLootTable() == null ? "nenhuma" : box.getLootTable().identifier().toString();
            helper.assertTrue(got.equals("mysticalcreatures:chests/lizard_camp"), "o baú em " + chest[0] + "," + chest[1] + "," + chest[2] + " tem a tabela " + got);
        }
        int lizards = 0, warriors = 0, engineers = 0, women = 0;
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds())) {
            if (!(entity instanceof Creature creature)) continue;
            switch (creature.kind().id) {
                case "lizard" -> lizards++;
                case "lizard_warrior" -> {
                    warriors++;
                    helper.assertTrue(creature.getItemBySlot(EquipmentSlot.SADDLE).is(ModBlocks.LIZARD_BANNER.asItem()), "o porta-estandarte veio sem o estandarte nas costas");
                }
                case "lizard_engineer" -> engineers++;
                case "lizard_woman" -> women++;
                default -> { }
            }
            helper.assertTrue(creature.isPersistenceRequired(), "um " + creature.kind().id + " do acampamento pode sumir");
        }
        helper.assertTrue(lizards == 2 && warriors == 1 && engineers == 2 && women == 1,
                "o acampamento tem " + lizards + " lagartos, " + warriors + " guerreiros, " + engineers + " engenheiros e " + women + " mulheres-lagarto");
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0))) entity.discard();
        helper.succeed();
    }

    /** O acampamento sai no pântano e no mangue: o chão (que acompanha o terreno) puxa as torres pelo encaixe. */
    @GameTest(environment = STRUCTURES)
    public void lizardCampGrowsFromItsGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Structure camp = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(MysticalCreatures.id("lizard_camp"));
        helper.assertTrue(camp != null, "a estrutura lizard_camp não carregou");
        StructureSet set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(MysticalCreatures.id("lizard_camp"));
        helper.assertTrue(set != null && set.placement() instanceof RandomSpreadStructurePlacement spread && spread.spacing() == 40 && spread.separation() == 20,
                "o espaçamento do acampamento dos lagartos mudou");
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        helper.assertTrue(camp.biomes().contains(biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.SWAMP))
                && camp.biomes().contains(biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP))
                && !camp.biomes().contains(biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS)), "o acampamento dos lagartos saiu dos pântanos");

        ChunkPos chunk = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO));
        Optional<Structure.GenerationStub> stub = camp.findValidGenerationPoint(context(level, chunk));
        helper.assertTrue(stub.isPresent(), "o acampamento dos lagartos não nasceu");
        List<String> pieces = stub.get().getPiecesBuilder().build().pieces().stream()
                .map(piece -> ((net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece) piece).getElement().toString()).toList();
        helper.assertTrue(pieces.size() == 2 && pieces.get(0).contains("mysticalcreatures:lizard_camp/ground") && pieces.get(1).contains("mysticalcreatures:lizard_camp/build"),
                "as peças do acampamento dos lagartos são " + pieces);
        helper.succeed();
    }

    /** O estandarte: o bloco solta a si mesmo, e o porta-estandarte morto por jogador sempre o solta. */
    @GameTest(environment = STRUCTURES)
    public void bannerBearerDropsItsBanner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 6; x++) for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlock(at, ModBlocks.LIZARD_BANNER.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockEntity(at) instanceof LizardBannerBlockEntity, "o estandarte ficou sem a block entity que o desenha");
        level.destroyBlock(at, true);
        helper.assertTrue(banners(helper) == 1, "o estandarte quebrado não se soltou");
        for (Entity entity : level.getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0))) entity.discard();

        Creature bearer = (Creature) helper.spawnWithNoFreeWill(Kind.byId("lizard_warrior").type(), new Vec3(4.5, 2, 4.5));
        bearer.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(ModBlocks.LIZARD_BANNER));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            bearer.hurtServer(level, level.damageSources().playerAttack(player), 10000.0F);
            helper.assertTrue(bearer.isDeadOrDying(), "o porta-estandarte não morreu");
            helper.assertTrue(banners(helper) == 1, "o porta-estandarte morreu sem soltar o estandarte");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        for (Entity entity : level.getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) entity.discard();
        helper.succeed();
    }

    private static int banners(GameTestHelper helper) {
        int count = 0;
        for (net.minecraft.world.entity.item.ItemEntity item : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, helper.getBounds().inflate(2.0))) {
            if (item.getItem().is(ModBlocks.LIZARD_BANNER.asItem())) count += item.getItem().getCount();
        }
        return count;
    }

    private static final String FARM = "minecraft:village/plains/houses/plains_small_farm_1";

    /**
     * A fazenda da aldeia ganha uma estátua só, no lugar de uma plantação, mesmo posta em dois pedaços (como acontece
     * quando a peça cai em dois chunks): o pedaço que não tem a plantação escolhida não inventa outra.
     */
    @GameTest(environment = STRUCTURES, structure = FARM)
    public void villageFarmGetsOneGnomeStatue(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate template = level.getStructureTemplateManager().get(Identifier.parse(FARM)).orElseThrow();
        Vec3i size = template.getSize();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        SinglePoolElement piece = StructurePoolElement.single(FARM).apply(StructureTemplatePool.Projection.RIGID);
        int half = size.getX() / 2;
        for (BoundingBox part : List.of(new BoundingBox(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + half - 1, origin.getY() + size.getY() - 1, origin.getZ() + size.getZ() - 1),
                new BoundingBox(origin.getX() + half, origin.getY(), origin.getZ(), origin.getX() + size.getX() - 1, origin.getY() + size.getY() - 1, origin.getZ() + size.getZ() - 1))) {
            piece.place(level.getStructureTemplateManager(), level, level.structureManager(), level.getChunkSource().getGenerator(), origin, origin, Rotation.NONE, part,
                    level.getRandom(), LiquidSettings.APPLY_WATERLOGGING, false);
        }
        int statues = 0, wheat = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
            BlockState state = helper.getBlockState(pos);
            if (state.getBlock() instanceof GnomeStatueBlock) statues++;
            if (state.is(Blocks.WHEAT)) wheat++;
        }
        helper.assertTrue(statues == 1, "a fazenda ficou com " + statues + " estátuas");
        helper.assertTrue(wheat == 26, "a fazenda ficou com " + wheat + " pés de trigo, e não 26");
        helper.succeed();
    }

    /** Clicar acorda o gnomo, domado por quem clicou; agachado, o dono o põe para dormir de novo, e ele volta igual. */
    @GameTest(environment = STRUCTURES)
    public void gnomeSleepsInTheStatue(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        BlockPos at = new BlockPos(2, 2, 2);
        GnomeStatueBlock block = (GnomeStatueBlock) ModBlocks.GNOME_STATUES.get("warrior_gnome");
        helper.setBlock(at, block.defaultBlockState());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setPos(helper.absoluteVec(new Vec3(0.5, 2, 0.5)));
            Creature gnome = block.wake(level, helper.absolutePos(at), helper.getBlockState(at), player);
            helper.assertTrue(gnome != null && gnome.isAlive() && gnome.kind().id.equals("warrior_gnome"), "a estátua não acordou o gnomo guerreiro");
            helper.assertBlockNotPresent(block, at);
            helper.assertTrue(gnome.isTame() && gnome.isOwnedBy(player), "o gnomo acordou sem dono");
            gnome.setCustomName(Component.literal("Zé"));
            gnome.setHealth(11.0F);

            // o dono, agachado, põe o gnomo para dormir onde ele está
            player.setShiftKeyDown(true);
            gnome.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(gnome.isRemoved(), "o gnomo não virou estátua");
            BlockPos statuePos = gnome.blockPosition();
            helper.assertTrue(level.getBlockState(statuePos).is(block), "no lugar do gnomo não ficou a estátua");
            Creature again = block.wake(level, statuePos, level.getBlockState(statuePos), player);
            helper.assertTrue(again != null && "Zé".equals(again.getCustomName().getString()) && again.getHealth() == 11.0F && again.isOwnedBy(player),
                    "o gnomo voltou diferente da estátua");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        for (Entity entity : level.getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) entity.discard();
        helper.succeed();
    }

    /** Paradas, as estátuas ajudam: o curandeiro faz o trigo crescer, o guerreiro dá Força e o arqueiro atira no monstro. */
    @GameTest(environment = STRUCTURES, maxTicks = 140)
    public void statuesHelpAround(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        helper.setBlock(new BlockPos(1, 2, 1), ModBlocks.GNOME_STATUES.get("healing_gnome"));
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.FARMLAND);
        helper.setBlock(new BlockPos(3, 2, 1), Blocks.WHEAT);
        helper.setBlock(new BlockPos(1, 2, 6), ModBlocks.GNOME_STATUES.get("warrior_gnome"));
        helper.setBlock(new BlockPos(6, 2, 6), ModBlocks.GNOME_STATUES.get("archer_gnome"));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(6.5, 2, 2.5));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        zombie.setHealth(200.0F);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        Creature tamed = (Creature) helper.spawnWithNoFreeWill(Kind.byId("archer_gnome").type(), new Vec3(6.5, 2, 4.5));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2, 6.5)));
        tamed.tame(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(new BlockPos(3, 2, 1)).getValue(CropBlock.AGE) > 0, "o curandeiro não fez o trigo crescer");
            helper.assertTrue(player.hasEffect(MobEffects.STRENGTH), "o guerreiro não deu Força");
            helper.assertTrue(zombie.getHealth() < 200.0F, "o arqueiro não acertou o zumbi");
            helper.assertTrue(tamed.getHealth() == tamed.getMaxHealth(), "o arqueiro atirou no gnomo domado");
            helper.getLevel().getServer().getPlayerList().remove(player);
            for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(2.0), entity -> !(entity instanceof Player))) entity.discard();
        });
    }
}
