package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.BroodBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.brood.*;
import net.mysticalcreatures.item.BroodItems;
import net.mysticalcreatures.world.BroodNests;

/** As criaturas da fatia 30, as fênix do Exotic Birds e as aranhas do Spider Overhaul e do Realistic Spider: como vivem, o que as picadas deixam, os itens e os ninhos. */
public class BroodGameTest {
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest", NIGHT = "mysticalcreatures:ice_night", GRIEF = "mysticalcreatures:ice_grief";

    /** Uma caixa que nem a pancada do hobgoblin quebra, com o chão pedido. */
    private static void room(GameTestHelper helper, net.minecraft.world.level.block.Block floor) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                boolean wall = x == 0 || z == 0 || x == 7 || z == 7;
                for (int y = 0; y <= 7; y++) helper.setBlock(new BlockPos(x, y, z), wall || y == 7 ? Blocks.BEDROCK : y == 0 ? floor : Blocks.AIR);
            }
        }
    }

    private static void room(GameTestHelper helper) {
        room(helper, Blocks.BEDROCK);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Creature> T born(GameTestHelper helper, String id, double x, double z) {
        return (T) helper.spawn(Kind.byId(id).type(), new Vec3(x, 1, z), EntitySpawnReason.SPAWN_ITEM_USE);
    }

    private static <T extends Creature> T still(GameTestHelper helper, String id, double x, double z) {
        T mob = born(helper, id, x, z);
        mob.setNoAi(true);
        return mob;
    }

    /** Com a cabeça ligada, mas sem metas: só faz o que a prova mandar. */
    private static <T extends Creature> T puppet(GameTestHelper helper, String id, double x, double z) {
        T mob = born(helper, id, x, z);
        Will.remove(mob);
        return mob;
    }

    /** Um urso-polar parado: 30 de vida e nenhuma armadura. */
    private static Mob dummy(GameTestHelper helper, double x, double z) {
        Mob bear = helper.spawn(EntityTypes.POLAR_BEAR, new Vec3(x, 1, z));
        bear.setNoAi(true);
        return bear;
    }

    private static void face(LivingEntity mob, LivingEntity target) {
        float yaw = (float) Math.toDegrees(Math.atan2(target.getZ() - mob.getZ(), target.getX() - mob.getX())) - 90.0F;
        mob.setYRot(yaw);
        mob.yHeadRot = mob.yHeadRotO = mob.yBodyRot = mob.yBodyRotO = mob.yRotO = yaw;
    }

    private static ServerPlayer guest(GameTestHelper helper, double x, double z) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());
        player.snapTo(helper.absoluteVec(new Vec3(x, 1, z)), 0.0F, 0.0F);
        Guests.welcome(helper, player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }

    private static Player player(GameTestHelper helper, double x, double z) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(x, 1, z)), 0.0F, 0.0F);
        return player;
    }

    private static void use(LivingEntity target, Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(target, InteractionHand.MAIN_HAND, target.position());
    }

    private static <T extends Entity> List<T> near(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, helper.getBounds().inflate(1.0));
    }

    private static List<Item> onGround(GameTestHelper helper) {
        return near(helper, ItemEntity.class).stream().map(item -> item.getItem().getItem()).toList();
    }

    private static Set<Item> loot(GameTestHelper helper, LivingEntity mob, String table, Player killer) {
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, mob).withParameter(LootContextParams.ORIGIN, mob.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().playerAttack(killer)).withParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer).create(LootContextParamSets.ENTITY);
        Set<Item> all = new HashSet<>();
        var loot = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/" + table)));
        for (int i = 0; i < 400; i++) loot.getRandomItems(params).stream().filter(stack -> !stack.isEmpty()).forEach(stack -> all.add(stack.getItem()));
        return all;
    }

    /** Grava uma criatura e lê a cópia em outra da mesma espécie. */
    private static <T extends Creature> T reloaded(GameTestHelper helper, T mob) {
        try (var problems = new net.minecraft.util.ProblemReporter.ScopedCollector(com.mojang.logging.LogUtils.getLogger())) {
            var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(problems, helper.getLevel().registryAccess());
            mob.saveWithoutId(output);
            T copy = still(helper, mob.kind().id, 5.5, 5.5);
            copy.load(net.minecraft.world.level.storage.TagValueInput.create(problems, helper.getLevel().registryAccess(), output.buildResult()));
            return copy;
        }
    }

    private static void set(Object target, String name, Object value) {
        try {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static void kill(GameTestHelper helper, LivingEntity mob, Player killer) {
        mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(killer), 1000.0F);
    }


    // ---------------------------------------------------------------- ajudas

    /** O mesmo que call, com a resposta. */
    @SuppressWarnings("unchecked")
    private static <T> T ask(Object target, String name, Object... args) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != args.length || method.isBridge()) continue;
                try {
                    method.setAccessible(true);
                    return (T) method.invoke(target, args);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(name, e);
                }
            }
        }
        throw new AssertionError("não há " + name + " em " + target.getClass());
    }

    /** Muda um campo que é da classe de cima. */
    private static void put(Object target, Class<?> owner, String name, Object value) {
        try {
            var field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    /** Mantém vivos os pedaços do mapa em volta da arena. */
    private static void hold(GameTestHelper helper) {
        var center = net.minecraft.world.level.ChunkPos.containing(helper.absolutePos(new BlockPos(3, 1, 3)));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) helper.getLevel().setChunkForced(center.x() + x, center.z() + z, true);
    }

    /** Um lago de lava de paredes de basalto, que passa da arena; em volta dele, uma margem. */
    private static void lake(GameTestHelper helper) {
        hold(helper);
        for (int x = -12; x <= 19; x++) for (int z = -12; z <= 19; z++) for (int y = -1; y <= 14; y++) {
            boolean shore = x < -8 || x > 15 || z < -8 || z > 15;
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y < 1 ? Blocks.BEDROCK : y > 6 ? Blocks.AIR : shore ? Blocks.BASALT : Blocks.LAVA).defaultBlockState(), 2);
        }
    }

    /** Um terreiro aberto de basalto, sem paredes. */
    private static void field(GameTestHelper helper, net.minecraft.world.level.block.Block floor) {
        hold(helper);
        for (int x = -14; x <= 21; x++) for (int z = -14; z <= 21; z++) for (int y = -1; y <= 16; y++)
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y < 1 ? floor : Blocks.AIR).defaultBlockState(), 2);
    }

    private static <T extends Creature> T at(GameTestHelper helper, T mob, double x, double y, double z, float yaw) {
        mob.snapTo(helper.absoluteVec(new Vec3(x, y, z)), yaw, 0.0F);
        mob.yBodyRot = mob.yBodyRotO = mob.yHeadRot = mob.yHeadRotO = yaw;
        return mob;
    }

    /** Um alvo que aguenta tudo e não arde. */
    private static Mob sturdy(GameTestHelper helper, double x, double y, double z) {
        Mob bear = dummy(helper, x, z);
        bear.snapTo(helper.absoluteVec(new Vec3(x, y, z)), 0.0F, 0.0F);
        bear.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        bear.setHealth(1000.0F);
        bear.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        return bear;
    }

    private static ServerPlayer hardy(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = guest(helper, x, z);
        player.snapTo(helper.absoluteVec(new Vec3(x, y, z)), 0.0F, 0.0F);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        player.setHealth(1000.0F);
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        player.doTick();
        return player;
    }

    private static <T extends Entity> List<T> about(GameTestHelper helper, Class<T> type, double reach) {
        return helper.getLevel().getEntitiesOfClass(type, helper.getBounds().inflate(reach));
    }

    /** Um mar de água de margens de pedra, com areia no fundo. */
    private static void sea(GameTestHelper helper) {
        hold(helper);
        for (int x = -12; x <= 19; x++) for (int z = -12; z <= 19; z++) for (int y = -1; y <= 14; y++) {
            boolean shore = x < -8 || x > 15 || z < -8 || z > 15;
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y < 0 ? Blocks.BEDROCK : y == 0 ? Blocks.SAND : y > 7 ? Blocks.AIR : shore ? Blocks.STONE : Blocks.WATER).defaultBlockState(), 2);
        }
    }

    private static Object get(Object target, String name) {
        try {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static <T extends LivingEntity> T strong(T mob) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        mob.setHealth(1000.0F);
        return mob;
    }

    // ---------------------------------------------------------------- ajudas da fatia 30

    private static ServerPlayer steering(ServerPlayer rider, float ahead, float pitch) {
        rider.zza = ahead;
        rider.setXRot(pitch);
        return rider;
    }

    private static final List<String> BIRDS = Arrays.stream(Phoenix.Plume.values()).map(plume -> plume.id).toList();
    private static final List<String> SPIDERS = List.of("cavern_spider", "desert_spider", "ice_spider", "jungle_spider", "mushroom_spider", "spider_crab", "sculk_spider", "taiga_spider", "birch_spider", "savanna_spider", "swamp_spider", "realistic_spider");

    /** Uma picada certeira, sem esperar a pausa entre um golpe e outro. */
    private static void bite(GameTestHelper helper, Creature spider, LivingEntity victim) {
        victim.damageCooldownTime = 0;
        helper.assertTrue(spider.doHurtTarget(helper.getLevel(), victim), spider.kind().id + " não acertou");
    }

    private static void at(GameTestHelper helper, LivingEntity mob, double x, double y, double z) {
        mob.snapTo(helper.absoluteVec(new Vec3(x, y, z)), 0.0F, 0.0F);
    }

    // ---------------------------------------------------------------- números e saques

    @GameTest(environment = CALM)
    public void broodNumbersMatchTheOriginal(GameTestHelper helper) {
        // vida, velocidade, dano, largura, altura
        Object[][] table = {{"cavern_spider", 18.0, 0.28, 2.5, 1.4, 0.9}, {"desert_spider", 16.0, 0.35, 2.0, 1.4, 0.9}, {"ice_spider", 18.0, 0.28, 2.0, 1.4, 0.9}, {"jungle_spider", 16.0, 0.32, 2.0, 1.4, 0.9},
                {"mushroom_spider", 14.0, 0.25, 1.0, 1.4, 0.9}, {"spider_crab", 28.0, 0.24, 5.0, 1.4, 0.9}, {"sculk_spider", 20.0, 0.3, 3.0, 1.4, 0.9}, {"taiga_spider", 14.0, 0.32, 2.0, 1.4, 0.9},
                {"birch_spider", 12.0, 0.28, 2.0, 1.12, 0.72}, {"savanna_spider", 16.0, 0.38, 2.0, 1.4, 0.9}, {"swamp_spider", 12.0, 0.28, 2.0, 0.7, 0.5}, {"realistic_spider", 32.0, 0.3, 5.0, 1.7, 0.95},
                {"fire_phoenix", 50.0, 0.25, 1.0, 1.5, 1.5}, {"water_phoenix", 50.0, 0.25, 1.0, 1.5, 1.5}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            double[] got = {mob.getAttributeBaseValue(Attributes.MAX_HEALTH), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getBbWidth(), mob.getBbHeight()};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            mob.discard();
        }
        for (Phoenix.Plume plume : Phoenix.Plume.values()) {
            Creature bird = still(helper, plume.id, 3.5, 3.5);
            boolean cold = plume == Phoenix.Plume.FIRE || plume == Phoenix.Plume.DESERT || plume == Phoenix.Plume.NETHER || plume == Phoenix.Plume.SKELETON;
            if (bird.fireImmune() != cold) wrong.add(plume.id + " no fogo");
            bird.discard();
        }
        for (String id : SPIDERS) {
            Creature spider = still(helper, id, 3.5, 3.5);
            if (!spider.is(net.minecraft.tags.EntityTypeTags.ARTHROPOD)) wrong.add(id + " não é artrópode");
            if (spider.addEffect(new MobEffectInstance(MobEffects.POISON, 100)) || spider.addEffect(new MobEffectInstance(BroodEffects.WEBBED, 100))) wrong.add(id + " se envenena ou se enreda");
            spider.discard();
        }
        helper.assertTrue(wrong.isEmpty(), "" + wrong);
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void broodDropsMatchTheOriginal(GameTestHelper helper) {
        room(helper);
        Player killer = player(helper, 1.5, 1.5);
        Map<String, Set<Item>> table = Map.ofEntries(Map.entry("cavern_spider", Set.of(Items.STRING, Items.SPIDER_EYE)), Map.entry("desert_spider", Set.of(Items.STRING, Items.SPIDER_EYE, Items.SAND, BroodItems.CACTUS_SPINE)),
                Map.entry("ice_spider", Set.of(Items.STRING, BroodItems.ICE_SHARD)), Map.entry("jungle_spider", Set.of(Items.STRING, Items.SPIDER_EYE, Items.BAMBOO)), Map.entry("mushroom_spider", Set.of(Items.STRING, Items.RED_MUSHROOM, Items.BROWN_MUSHROOM)),
                Map.entry("spider_crab", Set.of(BroodItems.CRAB_LEG)), Map.entry("sculk_spider", Set.of(Items.STRING, Items.ECHO_SHARD)), Map.entry("taiga_spider", Set.of(Items.STRING, Items.SPIDER_EYE, Items.STICK)),
                Map.entry("birch_spider", Set.of(Items.STRING, Items.SPIDER_EYE, Items.BIRCH_LOG)), Map.entry("savanna_spider", Set.of(Items.STRING, Items.SPIDER_EYE)), Map.entry("swamp_spider", Set.of(Items.STRING, Items.SPIDER_EYE, Items.LILY_PAD)),
                Map.entry("realistic_spider", Set.of(Items.STRING, Items.SPIDER_EYE, Items.COBWEB)));
        List<String> wrong = new ArrayList<>();
        table.forEach((id, want) -> {
            Creature mob = still(helper, id, 3.5, 3.5);
            Set<Item> got = loot(helper, mob, id, killer);
            if (!got.equals(want)) wrong.add(id + " deu " + got);
            mob.discard();
        });
        for (Phoenix.Plume plume : Phoenix.Plume.values()) {
            Creature mob = still(helper, plume.id, 3.5, 3.5);
            Set<Item> got = loot(helper, mob, plume.id, killer);
            if (!got.equals(Set.of(BroodBlocks.EGGS.get(plume).asItem()))) wrong.add(plume.id + " deu " + got);
            mob.discard();
        }
        helper.assertTrue(wrong.isEmpty(), "" + wrong);
        helper.succeed();
    }

    /** As receitas e as poções existem: uma receita com erro de escrita some calada. */
    @GameTest(environment = CALM)
    public void broodRecipesLoad(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        List<String> missing = new ArrayList<>();
        for (String id : List.of("ambrosia_from_sweet_berries", "ambrosia_from_glow_berries", "bone_meal_from_eggshell", "dormant_phoenix_egg", "ice_snowball", "bamboo_from_giant_bamboo_block", "cooked_crab", "cooked_crab_from_smoking", "cooked_crab_from_campfire_cooking",
                "brewing/potion_awkward_ice_shard", "brewing/potion_icy_redstone", "brewing/splash_potion_awkward_ice_shard", "brewing/potion_icy_gunpowder", "brewing/splash_potion_long_icy_dragon_breath"))
            if (recipes.byKey(ResourceKey.create(Registries.RECIPE, MysticalCreatures.id(id))).isEmpty()) missing.add(id);
        helper.assertTrue(missing.isEmpty(), "sem " + missing);
        helper.succeed();
    }

    // ---------------------------------------------------------------- as fênix

    /** O ovo de cada uma choca a dela, com casca no chão; o adormecido escolhe pelo lugar. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 16)
    public void phoenixEggsHatch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        BlockPos own = new BlockPos(1, 1, 1), wet = new BlockPos(6, 1, 6);
        helper.setBlock(own, BroodBlocks.EGGS.get(Phoenix.Plume.TWILIGHT));
        helper.setBlock(wet, BroodBlocks.EGGS.get(Phoenix.Plume.WATER).defaultBlockState().setValue(BroodBlocks.PhoenixEgg.WATERLOGGED, true));
        Player player = player(helper, 3.5, 3.5);
        helper.assertTrue(level.getBlockState(helper.absolutePos(own)).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(own)), Direction.UP, helper.absolutePos(own), false)).consumesAction(), "o ovo não conta quanto falta");
        for (BlockPos at : List.of(own, wet)) {
            BroodBlocks.Clutch clutch = (BroodBlocks.Clutch) level.getBlockEntity(helper.absolutePos(at));
            helper.assertTrue(clutch.age() < 20, "nasceu velho: " + clutch.age());
            clutch.setAge(BroodBlocks.PhoenixEgg.HATCH - 20);
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(near(helper, Phoenix.class).size() == 2, "chocaram " + near(helper, Phoenix.class).size())).thenExecute(() -> {
            Set<Phoenix.Plume> plumes = new HashSet<>();
            for (Phoenix chick : near(helper, Phoenix.class)) {
                helper.assertTrue(chick.isBaby(), "não nasceu filhote");
                plumes.add(chick.plume());
                chick.discard();
            }
            helper.assertTrue(plumes.equals(Set.of(Phoenix.Plume.TWILIGHT, Phoenix.Plume.WATER)), "nasceram " + plumes);
            helper.assertTrue(helper.getBlockState(own).isAir() && helper.getBlockState(wet).is(Blocks.WATER), "o ovo ficou");
            int shells = near(helper, ItemEntity.class).stream().filter(item -> item.getItem().is(BroodItems.EGGSHELL)).mapToInt(item -> item.getItem().getCount()).sum();
            helper.assertTrue(shells >= 10 && shells <= 14, "cascas: " + shells);
            helper.setBlock(wet, Blocks.AIR);
        }).thenSucceed();
    }

    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 8)
    public void phoenixPlumesFollowThePlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        Skylight.settle(helper);
        Object[][] places = {{Biomes.DESERT, "DESERT"}, {Biomes.BADLANDS, "DESERT"}, {Biomes.SNOWY_PLAINS, "SNOWY"}, {Biomes.OCEAN, "WATER"}, {Biomes.RIVER, "WATER"}, {Biomes.LUSH_CAVES, "SKELETON"}, {Biomes.NETHER_WASTES, "NETHER"}, {Biomes.END_HIGHLANDS, "ENDER"}, {Biomes.PLAINS, "FIRE"}};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.canSeeSky(pos), "a luz ainda não chegou")).thenExecute(() -> {
            List<String> wrong = new ArrayList<>();
            for (Object[] place : places) {
                @SuppressWarnings("unchecked") ResourceKey<net.minecraft.world.level.biome.Biome> biome = (ResourceKey<net.minecraft.world.level.biome.Biome>) place[0];
                helper.setBiome(biome);
                Phoenix.Plume got = Phoenix.Plume.at(level, pos);
                if (!got.name().equals(place[1]) && !(got == Phoenix.Plume.CLOUD && place[1].equals("FIRE") && pos.getY() > 127)) wrong.add(place[0] + " deu " + got);
            }
            helper.setBiome(Biomes.PLAINS);
            helper.assertTrue(wrong.isEmpty(), "" + wrong);
        }).thenSucceed();
    }

    /** Qualquer um a sela e monta; ela vai para onde o cavaleiro anda e sobe com o pulo; a tesoura devolve a sela. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void phoenixIsSaddledAndFlown(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Phoenix bird = at(helper, puppet(helper, "cloud_phoenix", 4.0, 4.0), 4.0, 8.0, -6.0, 0.0F);
        ServerPlayer rider = hardy(helper, 4.0, 1.0, 4.0);
        use(bird, rider, ItemStack.EMPTY);
        helper.assertTrue(!bird.isVehicle(), "levou sem sela");
        ItemStack saddle = new ItemStack(Items.SADDLE);
        use(bird, rider, saddle);
        helper.assertTrue(bird.isSaddled() && saddle.isEmpty() && !bird.isTame(), "não aceitou a sela");
        use(bird, rider, ItemStack.EMPTY);
        helper.assertTrue(bird.getControllingPassenger() == rider && bird.isFlyingVehicle() && bird.isNoGravity(), "o cavaleiro não a conduz");
        Vec3 level = ask(bird, "getRiddenInput", steering(rider, 1.0F, -45.0F), Vec3.ZERO);
        helper.assertTrue(level.z > 0.9 && level.y == 0.0, "o olhar mexeu na altura: " + level);
        Vec3 before = bird.position();
        for (int i = 0; i < 20; i++) bird.travel(new Vec3(0.0, 0.5, 1.0));
        Vec3 went = bird.position().subtract(before);
        helper.assertTrue(went.z > 6.0 && went.y > 3.0, "andou " + went);
        rider.stopRiding();
        helper.assertTrue(rider.hasEffect(MobEffects.SLOW_FALLING), "quem saltou no alto cai de vez");
        ItemStack shears = new ItemStack(Items.SHEARS);
        use(bird, rider, shears);
        helper.assertTrue(!bird.isSaddled() && shears.getDamageValue() == 1 && about(helper, ItemEntity.class, 24.0).stream().anyMatch(item -> item.getItem().is(Items.SADDLE)), "a sela não saiu");
        Phoenix chick = born(helper, "fire_phoenix", 4.0, 4.0);
        chick.setBaby(true);
        use(chick, rider, new ItemStack(Items.SADDLE));
        helper.assertTrue(!chick.isSaddled(), "o filhote aceitou sela");
        bird.saddle(true);
        helper.assertTrue(reloaded(helper, bird).isSaddled(), "a sela se perdeu ao gravar");
        leave(rider);
        for (Entity e : about(helper, Entity.class, 24.0)) if (e instanceof Phoenix || e instanceof ItemEntity) e.discard();
        helper.succeed();
    }

    /** A ambrosia cura dez, apressa o filhote e junta o casal, que tem filhote da mesma plumagem. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void phoenixesLoveAmbrosia(GameTestHelper helper) {
        room(helper);
        Player keeper = player(helper, 1.5, 1.5);
        Phoenix one = born(helper, "desert_phoenix", 2.5, 3.5), two = born(helper, "desert_phoenix", 5.0, 3.5);
        one.setHealth(20.0F);
        use(one, keeper, new ItemStack(BroodItems.AMBROSIA));
        helper.assertTrue(one.getHealth() == 30.0F, "ficou com " + one.getHealth());
        one.setHealth(50.0F);
        for (Phoenix bird : List.of(one, two)) use(bird, keeper, new ItemStack(BroodItems.AMBROSIA));
        helper.startSequence().thenWaitUntil(() -> {
            // fora do alcance um do outro o namoro acaba
            if (one.distanceTo(two) > 5.0F) at(helper, two, 5.0, 1.0, 3.5);
            helper.assertTrue(near(helper, Phoenix.class).size() == 3, "são " + near(helper, Phoenix.class).size());
        }).thenExecute(() -> {
            Phoenix chick = near(helper, Phoenix.class).stream().filter(Phoenix::isBaby).findFirst().orElseThrow();
            helper.assertTrue(chick.plume() == Phoenix.Plume.DESERT, "nasceu " + chick.plume());
            int before = chick.age();
            use(chick, keeper, new ItemStack(BroodItems.AMBROSIA));
            helper.assertTrue(chick.age() > before + 2000, "não cresceu: " + before + " -> " + chick.age());
        }).thenSucceed();
    }

    /** A água fere a de fogo e não a das nuvens, que respira nela; ferida na água, a do End some dali; a da neve deixa neve. */
    @GameTest(environment = GRIEF, maxTicks = 4000, padding = 24)
    public void phoenixesFaceWaterAndSnow(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Phoenix snowy = at(helper, puppet(helper, "snowy_phoenix", 1.5, 1.5), 1.5, 1.0, 1.5, 0.0F);
        helper.assertTrue(((Phoenix) still(helper, "cloud_phoenix", 5.5, 5.5)).canBreatheUnderwater(), "a das nuvens se afoga");
        List<Phoenix> wet = new ArrayList<>();
        int x = -8;
        for (String id : List.of("fire_phoenix", "nether_phoenix", "cloud_phoenix")) {
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 1; y <= 3; y++)
                helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x + dx, y, -8 + dz)), (Math.abs(dx) == 2 || Math.abs(dz) == 2 ? Blocks.GLASS : y == 3 ? Blocks.AIR : Blocks.WATER).defaultBlockState(), 2);
            wet.add(at(helper, puppet(helper, id, 3.5, 3.5), x + 0.5, 1.0, -7.5, 0.0F));
            x += 6;
        }
        helper.startSequence().thenWaitUntil(() -> {
            for (int i = 0; i < 2; i++) helper.assertTrue(wet.get(i).getHealth() < 49.0F, wet.get(i).kind().id + " não sente a água: " + wet.get(i).getHealth());
            helper.assertTrue(helper.getBlockState(new BlockPos(1, 1, 1)).is(Blocks.SNOW), "não deixou neve");
        }).thenExecute(() -> {
            helper.assertTrue(wet.get(2).getHealth() == 50.0F, "a das nuvens se feriu: " + wet.get(2).getHealth());
            wet.get(0).discard();
            wet.set(0, at(helper, puppet(helper, "ender_phoenix", 3.5, 3.5), -7.5, 1.0, -7.5, 0.0F));
        }).thenWaitUntil(() -> helper.assertTrue(wet.getFirst().isInWater(), "a do End não se molhou")).thenExecute(() -> {
            Phoenix ender = wet.getFirst();
            Vec3 from = ender.position();
            for (int i = 0; i < 20 && ender.position().distanceTo(from) < 0.5; i++) {
                ender.damageCooldownTime = 0;
                ender.setHealth(50.0F);
                ender.hurtServer(helper.getLevel(), helper.getLevel().damageSources().drown(), 1.0F);
            }
            helper.assertTrue(ender.position().distanceTo(from) > 0.5, "a do End ficou na água");
            for (Phoenix bird : about(helper, Phoenix.class, 48.0)) bird.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- as picadas

    /** O que cada picada faz além do dano. */
    @GameTest(environment = GUEST)
    public void spiderBitesLeaveTheirMark(GameTestHelper helper) {
        room(helper);
        Mob bear = sturdy(helper, 5.0, 1.0, 3.5);
        Object[][] marks = {{"ice_spider", BroodEffects.ICY, 60}, {"jungle_spider", MobEffects.POISON, 100}, {"swamp_spider", BroodEffects.BOG, 160}, {"sculk_spider", MobEffects.DARKNESS, 160}, {"realistic_spider", BroodEffects.NECROSIS, 140}};
        for (Object[] row : marks) {
            Creature spider = still(helper, (String) row[0], 3.0, 3.5);
            bite(helper, spider, bear);
            @SuppressWarnings("unchecked") net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> mark = (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) row[1];
            helper.assertTrue(bear.hasEffect(mark) && bear.getEffect(mark).getDuration() == (int) row[2], row[0] + ": " + bear.getEffect(mark));
            bear.removeEffect(mark);
            spider.discard();
        }
        // a das grutas enreda uma em cada quatro
        Creature cavern = still(helper, "cavern_spider", 3.0, 3.5);
        int webs = 0;
        for (int i = 0; i < 200; i++) {
            bear.removeEffect(BroodEffects.WEBBED);
            bite(helper, cavern, bear);
            if (bear.hasEffect(BroodEffects.WEBBED)) webs++;
        }
        helper.assertTrue(webs > 25 && webs < 80, "enredou " + webs + " de 200");
        cavern.discard();
        // o caranguejo tira o fôlego que a poção deu
        Creature crab = still(helper, "spider_crab", 3.0, 3.5);
        bear.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 1000));
        bite(helper, crab, bear);
        helper.assertTrue(!bear.hasEffect(MobEffects.WATER_BREATHING), "o fôlego ficou");
        helper.succeed();
    }

    /** No escuro elas caçam quem passa, com salto e tudo; a do cogumelo, só quem a fere. */
    @GameTest(environment = NIGHT, maxTicks = 4000, padding = 16)
    public void spidersHuntInTheDark(GameTestHelper helper) {
        room(helper);
        ServerPlayer prey = hardy(helper, 5.5, 1.0, 5.5);
        Creature mushroom = born(helper, "mushroom_spider", 2.0, 5.5), ice = born(helper, "ice_spider", 2.0, 2.0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.hasEffect(BroodEffects.ICY), "a do gelo não atacou: " + ice.getTarget() + " luz " + ice.getLightLevelDependentMagicValue())).thenExecute(() -> {
            helper.assertTrue(mushroom.getTarget() == null, "a do cogumelo atacou à toa");
            ice.discard();
        }).thenWaitUntil(() -> helper.assertTrue(mushroom.tickCount > 5, "esperando")).thenExecute(() -> mushroom.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(prey), 1.0F))
                .thenWaitUntil(() -> helper.assertTrue(mushroom.getTarget() == prey, "não se defendeu")).thenExecute(() -> leave(prey)).thenSucceed();
    }

    // ---------------------------------------------------------------- o que cada uma tem de seu

    /** Quem bate na do deserto se fura; morta, ela solta dez espinhos. */
    @GameTest(environment = CALM, maxTicks = 4000, padding = 16)
    public void desertSpiderPricks(GameTestHelper helper) {
        room(helper);
        Creature spider = still(helper, "desert_spider", 3.5, 3.5);
        strong(spider);
        Mob foe = sturdy(helper, 1.5, 1.0, 1.5);
        for (int i = 0; i < 20; i++) {
            foe.damageCooldownTime = 0;
            spider.damageCooldownTime = 0;
            float before = foe.getHealth();
            spider.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(foe), 1.0F);
            float hurt = before - foe.getHealth();
            helper.assertTrue(hurt >= 0.99F && hurt <= 3.01F, "furou " + hurt);
        }
        foe.damageCooldownTime = 0;
        float before = foe.getHealth();
        spider.damageCooldownTime = 0;
        spider.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1.0F);
        helper.assertTrue(foe.getHealth() == before, "a magia furou alguém");
        spider.damageCooldownTime = 0;
        spider.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 5000.0F);
        helper.assertTrue(near(helper, CactusSpine.class).size() == 10, "soltou " + near(helper, CactusSpine.class).size());
        helper.succeed();
    }

    /** O espinho fere dois e só dois, e a bola de gelo três, com o escorregão junto. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void broodProjectilesHurt(GameTestHelper helper) {
        room(helper);
        Mob bear = sturdy(helper, 3.5, 1.0, 5.5);
        ServerPlayer thrower = guest(helper, 3.5, 1.5);
        thrower.setYRot(0.0F);
        thrower.setXRot(5.0F);
        ItemStack spines = new ItemStack(BroodItems.CACTUS_SPINE, 4), balls = new ItemStack(BroodItems.ICE_SNOWBALL, 4);
        thrower.setItemInHand(InteractionHand.MAIN_HAND, spines);
        thrower.gameMode.useItem(thrower, helper.getLevel(), spines, InteractionHand.MAIN_HAND);
        helper.assertTrue(thrower.getMainHandItem().getCount() == 3 && thrower.getCooldowns().isOnCooldown(spines), "não gastou ou não cansou");
        float[] health = {bear.getHealth()};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bear.getHealth() < health[0], "o espinho não acertou")).thenExecute(() -> {
            helper.assertTrue(Math.abs(health[0] - bear.getHealth() - 2.0F) <= 1.01F, "o espinho feriu " + (health[0] - bear.getHealth()));
            health[0] = bear.getHealth();
        }).thenWaitUntil(() -> helper.assertTrue(!bear.isInvulnerable() && bear.hurtTime == 0, "ainda no golpe")).thenExecute(() -> {
            bear.damageCooldownTime = 0;
            thrower.setItemInHand(InteractionHand.MAIN_HAND, balls);
            thrower.gameMode.useItem(thrower, helper.getLevel(), balls, InteractionHand.MAIN_HAND);
        }).thenWaitUntil(() -> helper.assertTrue(bear.hasEffect(BroodEffects.ICY), "a bola não acertou")).thenExecute(() -> {
            helper.assertTrue(health[0] - bear.getHealth() == 3.0F, "a bola feriu " + (health[0] - bear.getHealth()));
            leave(thrower);
        }).thenSucceed();
    }

    /** Morta na terra viva, a do cogumelo planta alguns. */
    @GameTest(environment = GRIEF, padding = 16)
    public void mushroomSpiderSprouts(GameTestHelper helper) {
        room(helper, Blocks.MYCELIUM);
        Creature spider = still(helper, "mushroom_spider", 3.5, 3.5);
        kill(helper, spider, player(helper, 1.5, 1.5));
        int sprouts = 0;
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) if (helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.RED_MUSHROOM) || helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.BROWN_MUSHROOM)) sprouts++;
        helper.assertTrue(sprouts >= 1 && sprouts <= 3, "plantou " + sprouts);
        helper.succeed();
    }

    /** As da taiga batem mais forte juntas, e quem fere uma tem todas atrás. */
    @GameTest(environment = CALM, padding = 16)
    public void taigaSpidersHuntInPacks(GameTestHelper helper) {
        room(helper);
        TaigaSpider alone = still(helper, "taiga_spider", 2.0, 2.0);
        Mob bear = sturdy(helper, 5.0, 1.0, 5.0);
        float whole = bear.getHealth();
        bite(helper, alone, bear);
        float weak = whole - bear.getHealth();
        for (int i = 0; i < 4; i++) still(helper, "taiga_spider", 2.0 + i, 3.0);
        whole = bear.getHealth();
        bite(helper, alone, bear);
        helper.assertTrue(weak == 2.0F && whole - bear.getHealth() == 5.0F, "sozinha " + weak + ", no bando " + (whole - bear.getHealth()));
        alone.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(bear), 1.0F);
        long angry = near(helper, TaigaSpider.class).stream().filter(other -> other != alone && other.getTarget() == bear).count();
        helper.assertTrue(angry == 4, "vieram " + angry);
        helper.succeed();
    }

    /** Lá no fundo há mais das raras; a pedra delas só cai para quem as mata. */
    @GameTest(environment = CALM, padding = 16)
    public void cavernSpidersWearGems(GameTestHelper helper) {
        room(helper);
        int[] high = new int[3], low = new int[3];
        var random = net.minecraft.util.RandomSource.create(7L);
        for (int i = 0; i < 20000; i++) {
            high[CavernSpider.Gem.pick(random, 60).ordinal()]++;
            low[CavernSpider.Gem.pick(random, -60).ordinal()]++;
        }
        helper.assertTrue(high[0] > high[2] && high[2] > high[1] && low[2] > high[2], "em cima " + Arrays.toString(high) + ", no fundo " + Arrays.toString(low));
        Player killer = player(helper, 1.5, 1.5);
        List<Item> stones = List.of(Items.AMETHYST_SHARD, Items.EMERALD, Items.DIAMOND);
        int[] got = new int[3];
        for (int gem = 0; gem < 3; gem++) for (int i = 0; i < 150; i++) {
            CavernSpider spider = still(helper, "cavern_spider", 3.5, 3.5);
            spider.setVariant(gem);
            ask(spider, "dropCustomDeathLoot", helper.getLevel(), helper.getLevel().damageSources().playerAttack(killer), true);
            spider.discard();
            for (ItemEntity item : near(helper, ItemEntity.class)) {
                helper.assertTrue(item.getItem().is(stones.get(gem)), gem + " soltou " + item.getItem());
                got[gem]++;
                item.discard();
            }
        }
        helper.assertTrue(got[0] > got[1] && got[1] > got[2] && got[1] > 8, "pedras " + Arrays.toString(got));
        CavernSpider spider = still(helper, "cavern_spider", 3.5, 3.5);
        spider.setVariant(0);
        for (int i = 0; i < 50; i++) ask(spider, "dropCustomDeathLoot", helper.getLevel(), helper.getLevel().damageSources().magic(), false);
        helper.assertTrue(near(helper, ItemEntity.class).isEmpty(), "caiu pedra sem ninguém");
        helper.succeed();
    }

    /** O pólen da aranha da selva cabe num frasco, e engrossa o bambu inteiro, nó por nó. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void junglePollenThickensBamboo(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = guest(helper, 1.5, 1.5);
        Creature spider = still(helper, "jungle_spider", 3.5, 3.5);
        kill(helper, spider, player);
        BlockPos floor = helper.absolutePos(new BlockPos(3, 0, 3));
        helper.assertTrue(Pollen.lies(level, floor.above()), "não derramou");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(floor).add(0.0, 0.5, 0.0), Direction.UP, floor, false));
        helper.assertTrue(player.getMainHandItem().is(BroodItems.BOTTLE_OF_SPIDER_POLLEN) && !Pollen.lies(level, floor.above()), "na mão: " + player.getMainHandItem());
        helper.setBlock(new BlockPos(5, 0, 5), Blocks.DIRT);
        for (int y = 1; y <= 5; y++) helper.setBlock(new BlockPos(5, y, 5), Blocks.BAMBOO);
        BlockPos node = helper.absolutePos(new BlockPos(5, 3, 5));
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(node), Direction.NORTH, node, false));
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "não devolveu o frasco");
        helper.startSequence().thenWaitUntil(() -> {
            for (int y = 1; y <= 5; y++) helper.assertTrue(helper.getBlockState(new BlockPos(5, y, 5)).is(BroodBlocks.GIANT_BAMBOO_BLOCK), "o nó " + y + " é " + helper.getBlockState(new BlockPos(5, y, 5)));
        }).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** Preso na teia, o jogador não anda nem bate, até rasgá-la; a espada rasga quatro vezes mais; bicho se solta em três golpes. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void webbedPlayersStruggle(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 2.5, 2.5);
        Mob bear = sturdy(helper, 5.0, 1.0, 5.0);
        int[] swings = {0, 0};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.tickCount >= 0, "")).thenExecute(() -> {
            player.addEffect(new MobEffectInstance(BroodEffects.WEBBED, 100000));
            helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0, "anda preso: " + player.getAttributeValue(Attributes.MOVEMENT_SPEED));
            float before = bear.getHealth();
            player.attack(bear);
            helper.assertTrue(net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, bear, null) == net.minecraft.world.InteractionResult.FAIL, "bate preso");
            bear.setHealth(before);
            Vec3 pace = player.getDeltaMovement();
            player.jumpFromGround();
            helper.assertTrue(player.getDeltaMovement().equals(pace), "pula preso");
            for (int tool = 0; tool < 2; tool++) {
                player.setItemInHand(InteractionHand.MAIN_HAND, tool == 0 ? ItemStack.EMPTY : new ItemStack(Items.IRON_SWORD));
                player.addEffect(new MobEffectInstance(BroodEffects.WEBBED, 100000));
                while (player.hasEffect(BroodEffects.WEBBED) && swings[tool] < 100) {
                    player.tickCount += 10;
                    BroodEffects.swung(player);
                    swings[tool]++;
                }
            }
            helper.assertTrue(swings[0] == 16 && swings[1] == 4, "com a mão " + swings[0] + ", com a espada " + swings[1]);
            bear.addEffect(new MobEffectInstance(BroodEffects.WEBBED, 100000));
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(bear.hasEffect(BroodEffects.WEBBED), "o urso se soltou no golpe " + i);
                bear.damageCooldownTime = 0;
                bear.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
            }
            helper.assertTrue(!bear.hasEffect(BroodEffects.WEBBED), "o urso segue preso");
            leave(player);
        }).thenSucceed();
    }

    /** Com o escorregão o passo não para onde devia; a do gelo anda no gelo como na pedra; o lodo puxa para o fundo. */
    @GameTest(environment = CALM, maxTicks = 4000, padding = 24)
    public void icyFeetSlideAndBogSinks(GameTestHelper helper) {
        sea(helper);
        for (int x = -6; x <= 13; x++) for (int z = -6; z <= 13; z++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 8, z)), (z < 4 ? Blocks.STONE : z < 9 ? Blocks.ICE : Blocks.WATER).defaultBlockState(), 2);
        Creature dry = at(helper, puppet(helper, "taiga_spider", 3.5, 3.5), -4.0, 9.0, -3.0, 0.0F), icy = at(helper, puppet(helper, "taiga_spider", 3.5, 3.5), -4.0, 9.0, 1.0, 0.0F), skater = at(helper, puppet(helper, "ice_spider", 3.5, 3.5), -4.0, 9.0, 6.0, 0.0F);
        icy.addEffect(new MobEffectInstance(BroodEffects.ICY, 100000));
        Mob sunk = sturdy(helper, 3.5, 6.0, 12.0), calm = sturdy(helper, 8.5, 6.0, 12.0);
        for (Mob bear : List.of(sunk, calm)) {
            bear.setNoAi(false);
            Will.remove(bear);
        }
        sunk.addEffect(new MobEffectInstance(BroodEffects.BOG, 100000));
        double[] from = new double[3];
        int[] since = {0, sunk.tickCount};
        double[] low = {100.0, 100.0};
        helper.onEachTick(() -> {
            // só enquanto os dois ainda descem
            if (sunk.tickCount > since[1] + 30) return;
            low[0] = helper.relativeVec(sunk.position()).y;
            low[1] = helper.relativeVec(calm.position()).y;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(dry.onGround() && icy.onGround() && skater.onGround() && skater.tickCount > 10, "ainda no ar")).thenExecute(() -> {
            Creature[] all = {dry, icy, skater};
            for (int i = 0; i < 3; i++) {
                from[i] = all[i].getX();
                all[i].setDeltaMovement(0.4, 0.0, 0.0);
            }
            since[0] = dry.tickCount;
        }).thenWaitUntil(() -> helper.assertTrue(dry.tickCount > since[0] + 25, "deslizando")).thenExecute(() -> {
            double plain = dry.getX() - from[0], slip = icy.getX() - from[1], grip = skater.getX() - from[2];
            helper.assertTrue(slip > plain * 3.0 && Math.abs(grip - plain) < 0.35, "na pedra " + plain + ", com o escorregão " + slip + ", a do gelo no gelo " + grip);
        }).thenWaitUntil(() -> helper.assertTrue(sunk.tickCount > since[1] + 30, "afundando")).thenExecute(() -> helper.assertTrue(low[0] < low[1] - 0.5, "o lodo não puxou: " + low[0] + " e " + low[1])).thenSucceed();
    }

    /** Pendurada no fio, a do sculk ouve; no segundo barulho ela cai em cima, e o fio some. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 24)
    public void sculkSpiderHangsAndListens(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        SculkSpider spider = born(helper, "sculk_spider", 3.5, 3.5);
        helper.assertTrue(spider.hang(level, helper.absolutePos(new BlockPos(3, 1, 3)), level.getRandom()), "não achou teto");
        helper.assertTrue(spider.isHanging() && spider.isNoAi() && strings(helper) >= 1, "não pende: " + strings(helper));
        helper.assertTrue(reloaded(helper, spider).isHanging(), "gravada, não pende mais");
        near(helper, SculkSpider.class).stream().filter(other -> other != spider).forEach(Entity::discard);
        int[] knocks = {0, 0};
        helper.onEachTick(() -> {
            if (!spider.isHanging() || spider.tickCount - knocks[1] < 30 || spider.isAlert()) return;
            knocks[1] = spider.tickCount;
            knocks[0]++;
            level.gameEvent(null, net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE, helper.absolutePos(new BlockPos(1, 1, 3)));
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(!spider.isHanging(), "segue pendurada depois de " + knocks[0])).thenExecute(() -> {
            helper.assertTrue(knocks[0] >= 2, "caiu no primeiro barulho");
            helper.assertTrue(strings(helper) == 0 && !spider.isNoAi(), "o fio ficou: " + strings(helper));
        }).thenWaitUntil(() -> helper.assertTrue(spider.onGround(), "não chegou ao chão")).thenExecute(() -> {
            helper.assertTrue(spider.getHealth() == spider.getMaxHealth(), "se feriu na queda");
            // cortar o fio também a derruba, e ela não perde o pedaço de quem cortou
            helper.assertTrue(spider.hang(level, helper.absolutePos(new BlockPos(3, 1, 3)), level.getRandom()), "não se pendurou de novo");
            SculkSpider.cut(level, helper.absolutePos(new BlockPos(3, 6, 3)));
            helper.assertTrue(!spider.isHanging(), "o fio foi cortado e ela ficou");
        }).thenSucceed();
    }

    private static int strings(GameTestHelper helper) {
        int count = 0;
        for (int y = 1; y <= 6; y++) if (helper.getBlockState(new BlockPos(3, y, 3)).is(BroodBlocks.SCULK_STRING)) count++;
        return count;
    }

    /** O caranguejo pula em quem está a meio caminho, sem se ferir na queda, e vive debaixo d'água. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void spiderCrabPounces(GameTestHelper helper) {
        field(helper, Blocks.SANDSTONE);
        SpiderCrab crab = at(helper, born(helper, "spider_crab", 3.5, 3.5), 0.0, 1.0, 4.0, 0.0F);
        ServerPlayer prey = hardy(helper, 7.0, 1.0, 4.0);
        float[] worst = {0.0F, prey.getHealth()};
        boolean[] leapt = {false};
        helper.onEachTick(() -> {
            leapt[0] |= crab.isLeaping();
            worst[0] = Math.max(worst[0], worst[1] - prey.getHealth());
            worst[1] = prey.getHealth();
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(leapt[0] && worst[0] > 0.0F, "pulou " + leapt[0] + ", feriu " + worst[0] + ", alvo " + crab.getTarget() + ", em " + helper.relativeVec(crab.position()) + ", chão " + crab.onGround() + ", presa em " + helper.relativeVec(prey.position()) + ", vê " + crab.hasLineOfSight(prey) + ", ticks " + crab.tickCount)).thenExecute(() -> {
            helper.assertTrue(crab.getHealth() == crab.getMaxHealth(), "se feriu no pulo: " + crab.getHealth());
            helper.assertTrue(crab.canBreatheUnderwater() && !crab.isPushedByFluid(), "não é do mar");
            leave(prey);
            crab.discard();
        }).thenSucceed();
    }

    /** A realista chama as outras, prende a presa numa teia, espanta os bichos e arde em dobro. */
    @GameTest(environment = GRIEF, maxTicks = 4000, skyAccess = true, padding = 24)
    public void realisticSpiderRules(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        RealisticSpider queen = at(helper, puppet(helper, "realistic_spider", 3.5, 3.5), 2.0, 1.0, 4.0, 0.0F);
        Mob bear = sturdy(helper, 10.0, 1.0, 4.0);
        Creature sister = still(helper, "taiga_spider", 2.0, 6.5);
        Mob vanilla = helper.spawn(EntityTypes.SPIDER, new Vec3(4.0, 1, 6.5));
        vanilla.setNoAi(true);
        Mob cow = helper.spawn(EntityTypes.COW, new Vec3(2.5, 1, 1.5));
        Vec3 pasture = cow.position();
        queen.setTarget(sister);
        helper.assertTrue(!queen.canAttack(sister) && !queen.canAttack(vanilla), "ataca as outras aranhas");
        queen.setTarget(bear);
        BlockPos feet = bear.blockPosition();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getBlockState(feet).is(Blocks.COBWEB), "não fez teia"))
                .thenWaitUntil(() -> helper.assertTrue(cow.position().distanceTo(queen.position()) > pasture.distanceTo(queen.position()) + 3.0, "a vaca não fugiu: " + cow.position().distanceTo(queen.position()))).thenExecute(() -> {
            level.removeBlock(feet, false);
            sister.setTarget(null);
            vanilla.setTarget(null);
            bear.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            float before = bear.getHealth();
            bite(helper, queen, bear);
            helper.assertTrue(Math.abs(before - bear.getHealth() - 7.0F) < 0.01F, "no envenenado, feriu " + (before - bear.getHealth()));
            helper.assertTrue(sister.getTarget() == bear && vanilla.getTarget() == bear, "ninguém veio");
            queen.damageCooldownTime = 0;
            float whole = queen.getHealth();
            queen.hurtServer(level, level.damageSources().inFire(), 2.0F);
            helper.assertTrue(whole - queen.getHealth() == 4.0F, "o fogo feriu " + (whole - queen.getHealth()));
            for (Entity e : List.of(queen, bear, sister, vanilla, cow)) e.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os ninhos

    /** De noite a da bétula sai do ninho; de dia ele se enche outra vez; quebrado cheio, ela sai em cima de quem quebrou. */
    @GameTest(environment = NIGHT, padding = 16)
    public void birchNestReleasesItsSpider(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        BlockPos spot = new BlockPos(3, 2, 3), pos = helper.absolutePos(spot);
        helper.setBlock(spot, BroodBlocks.BIRCH_NEST);
        helper.assertTrue(level.getBlockTicks().hasScheduledTick(pos, BroodBlocks.BIRCH_NEST), "não pisca");
        level.getBlockState(pos).tick(level, pos, level.getRandom());
        helper.assertTrue(level.getBlockState(pos).getValue(BroodBlocks.BirchNest.BLINK), "não piscou");
        level.getBlockState(pos).randomTick(level, pos, level.getRandom());
        helper.assertTrue(!level.getBlockState(pos).getValue(BroodBlocks.BirchNest.ACTIVE) && near(helper, BirchSpider.class).size() == 1, "não saiu: " + near(helper, BirchSpider.class).size());
        level.getBlockState(pos).randomTick(level, pos, level.getRandom());
        helper.assertTrue(near(helper, BirchSpider.class).size() == 1, "saiu outra do ninho vazio");
        near(helper, BirchSpider.class).forEach(Entity::discard);
        helper.setBlock(spot, BroodBlocks.BIRCH_NEST);
        ServerPlayer player = guest(helper, 1.5, 1.5);
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(helper.getBlockState(spot).isAir() && near(helper, BirchSpider.class).size() == 1 && near(helper, ItemEntity.class).isEmpty(), "quebrado, saíram " + near(helper, BirchSpider.class).size());
        leave(player);
        helper.succeed();
    }

    @GameTest(environment = CALM, padding = 16)
    public void birchNestFillsByDay(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        BlockPos spot = new BlockPos(3, 2, 3), pos = helper.absolutePos(spot);
        helper.setBlock(spot, BroodBlocks.BIRCH_NEST.defaultBlockState().setValue(BroodBlocks.BirchNest.ACTIVE, false));
        level.getBlockState(pos).randomTick(level, pos, level.getRandom());
        helper.assertTrue(level.getBlockState(pos).getValue(BroodBlocks.BirchNest.ACTIVE) && near(helper, BirchSpider.class).isEmpty(), "não voltou para o ninho");
        helper.succeed();
    }

    /** Quem chega perto da vitória-régia errada ganha uma aranha do brejo; quem a quebra leva a planta comum. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 24)
    public void spiderLilyPadWakes(GameTestHelper helper) {
        sea(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 8, 3));
        level.setBlockAndUpdate(pos, BroodBlocks.SPIDER_LILY_PAD.defaultBlockState());
        ServerPlayer player = hardy(helper, 3.5, 8.1, 3.5);
        player.setNoGravity(true);
        helper.startSequence().thenWaitUntil(() -> {
            // no mundo é o passo do jogador que faz isto
            if (level.getBlockState(pos).is(BroodBlocks.SPIDER_LILY_PAD)) level.getBlockState(pos).entityInside(level, pos, player, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
            helper.assertTrue(about(helper, SwampSpider.class, 24.0).size() == 1, "não acordou");
        }).thenExecute(() -> {
            SwampSpider spider = about(helper, SwampSpider.class, 24.0).getFirst();
            helper.assertTrue(level.getBlockState(pos).isAir() && spider.getTarget() == player, "a planta ficou, ou a aranha não viu ninguém: " + spider.getTarget());
            spider.discard();
            level.setBlockAndUpdate(pos, BroodBlocks.SPIDER_LILY_PAD.defaultBlockState());
            player.gameMode.destroyBlock(pos);
            helper.assertTrue(about(helper, SwampSpider.class, 24.0).size() == 1 && about(helper, ItemEntity.class, 24.0).stream().allMatch(item -> item.getItem().is(Items.LILY_PAD)), "quebrada, nada aconteceu");
            about(helper, SwampSpider.class, 24.0).forEach(Entity::discard);
            leave(player);
        }).thenSucceed();
    }

    /** O ninho das fênix sai inteiro no chão plano, com a do lugar, o ovo e a borda; no barranco não sai. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 32)
    public void phoenixRoostStandsOnFlatGround(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.assertTrue((boolean) build("roost", level, net.minecraft.util.RandomSource.create(3L), origin), "não saiu");
        helper.assertTrue(level.getBlockState(origin).is(BroodBlocks.DORMANT_EGG), "sem ovo: " + level.getBlockState(origin));
        List<Phoenix> mothers = about(helper, Phoenix.class, 24.0);
        helper.assertTrue(mothers.size() == 1 && mothers.getFirst().plume() == Phoenix.Plume.at(level, origin) && mothers.getFirst().isPersistenceRequired() && !mothers.getFirst().isBaby(), "fênix: " + mothers);
        int rim = 0, corners = 0;
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!(x == 0 && z == 0) && !level.isEmptyBlock(origin.offset(x, 0, z))) {
            if (Math.abs(x) == 2 && Math.abs(z) == 2) corners++;
            else rim++;
        }
        helper.assertTrue(corners == 4 && rim >= 8, "cantos " + corners + ", borda " + rim);
        mothers.forEach(Entity::discard);
        field(helper, Blocks.STONE);
        for (int x = -3; x <= 3; x++) for (int z = 1; z <= 3; z++) for (int y = 0; y >= -3; y--) level.setBlock(origin.offset(x, y - 1, z), Blocks.AIR.defaultBlockState(), 2);
        helper.assertTrue(!(boolean) build("roost", level, net.minecraft.util.RandomSource.create(3L), origin) && about(helper, Phoenix.class, 24.0).isEmpty(), "saiu no barranco");
        helper.succeed();
    }

    /** O ninho da bétula se crava num tronco, com o olho para fora; a aranha-régia só boia onde há água. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void birchNestsHideInTrunks(GameTestHelper helper) {
        field(helper, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        var random = net.minecraft.util.RandomSource.create(5L);
        BlockPos base = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.assertTrue(!(boolean) build("birch", level, random, base), "achou tronco no campo aberto");
        for (int y = 0; y < 8; y++) level.setBlock(base.above(y), Blocks.BIRCH_LOG.defaultBlockState(), 2);
        helper.assertTrue((boolean) build("birch", level, random, base), "não achou o tronco");
        int nests = 0;
        for (int y = 0; y < 8; y++) if (level.getBlockState(base.above(y)).is(BroodBlocks.BIRCH_NEST)) {
            nests++;
            helper.assertTrue(y >= 2 && level.isEmptyBlock(base.above(y).relative(level.getBlockState(base.above(y)).getValue(BroodBlocks.BirchNest.FACING))), "o olho está tapado, em " + y);
        }
        helper.assertTrue(nests >= 1 && nests <= 2, "ninhos: " + nests);
        helper.assertTrue(!(boolean) build("lily", level, base.offset(5, 0, 0)), "boiou na grama");
        level.setBlock(base.offset(5, -1, 0), Blocks.WATER.defaultBlockState(), 2);
        helper.assertTrue((boolean) build("lily", level, base.offset(5, 0, 0)) && level.getBlockState(base.offset(5, 0, 0)).is(BroodBlocks.SPIDER_LILY_PAD), "não boiou na água");
        level.removeBlock(base.offset(5, 0, 0), false);
        helper.succeed();
    }

    /** Chama um dos construtores de ninho, como a geração do mundo faria. */
    private static Object build(String name, Object... args) {
        for (var method : BroodNests.class.getDeclaredMethods()) {
            if (!method.getName().equals(name) || method.getParameterCount() != args.length) continue;
            try {
                method.setAccessible(true);
                return method.invoke(null, args);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(name, e);
            }
        }
        throw new AssertionError("não há " + name);
    }

    /** Debaixo do céu a das grutas não nasce; a do sculk exige teto para o fio e nenhuma irmã por perto. */
    @GameTest(environment = CALM, maxTicks = 4000, padding = 24)
    public void spidersChooseWhereToBeBorn(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(3, 1, 3));
        near(helper, SculkSpider.class).forEach(Entity::discard);
        helper.assertTrue(WebSpider.mayBeBorn(Kind.byId("sculk_spider"), level, floor), "com teto, não nasce");
        helper.setBlock(new BlockPos(3, 4, 3), Blocks.STONE);
        helper.assertTrue(!WebSpider.mayBeBorn(Kind.byId("sculk_spider"), level, floor), "nasce sem altura para o fio");
        helper.setBlock(new BlockPos(3, 4, 3), Blocks.AIR);
        still(helper, "sculk_spider", 1.5, 1.5);
        helper.assertTrue(!WebSpider.mayBeBorn(Kind.byId("sculk_spider"), level, floor), "nasce ao lado de outra");
        helper.assertTrue(WebSpider.mayBeBorn(Kind.byId("cavern_spider"), level, floor.atY(level.getMinY())), "a das grutas não nasce debaixo da terra");
        helper.assertTrue(!WebSpider.mayBeBorn(Kind.byId("cavern_spider"), level, level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, floor).above(3)), "a das grutas nasce a céu aberto");
        helper.succeed();
    }
}
