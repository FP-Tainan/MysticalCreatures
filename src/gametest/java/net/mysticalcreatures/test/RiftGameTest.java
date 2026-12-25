package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.RiftBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.rift.*;
import net.mysticalcreatures.item.RiftItems;

/** Os endermen das fatias 31 e 32: como vivem, o que o golpe de cada um deixa, os mascotes, as pérolas e o resto que eles largam. */
public class RiftGameTest {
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

    // ---------------------------------------------------------------- ajudas das fatias 31 e 32

    /** Onde a prova dos que se teleportam acontece: um terreiro largo o bastante para eles acharem pouso. */
    private static void open(GameTestHelper helper) {
        field(helper, Blocks.SANDSTONE);
    }

    private static void stare(LivingEntity who, Entity mob) {
        who.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mob.getEyePosition());
        who.yHeadRot = who.yHeadRotO = who.getYRot();
    }

    private static void at(GameTestHelper helper, LivingEntity mob, double x, double y, double z) {
        mob.snapTo(helper.absoluteVec(new Vec3(x, y, z)), 0.0F, 0.0F);
    }

    /** Lança uma pérola que cai a pique nesse ponto. */
    private static RiftPearl pearl(GameTestHelper helper, LivingEntity thrower, ItemStack stack, double x, double z) {
        RiftPearl pearl = new RiftPearl(helper.getLevel(), thrower, stack);
        pearl.setPos(helper.absoluteVec(new Vec3(x, 4.0, z)));
        pearl.setDeltaMovement(0.0, -0.6, 0.0);
        helper.getLevel().addFreshEntity(pearl);
        return pearl;
    }

    private static double gap(Entity one, GameTestHelper helper, double x, double z) {
        return one.position().distanceTo(helper.absoluteVec(new Vec3(x, 1.0, z)));
    }

    private static Goal goal(Mob mob, String name) {
        try {
            var field = Mob.class.getDeclaredField("goalSelector");
            field.setAccessible(true);
            return ((net.minecraft.world.entity.ai.goal.GoalSelector) field.get(mob)).getAvailableGoals().stream().map(net.minecraft.world.entity.ai.goal.WrappedGoal::getGoal)
                    .filter(goal -> goal.getClass().getSimpleName().equals(name)).findFirst().orElseThrow();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    // ---------------------------------------------------------------- números, saques e receitas

    @GameTest(environment = CALM)
    public void riftNumbersMatchTheOriginal(GameTestHelper helper) {
        // vida, velocidade, dano, largura, altura, alcance do olhar
        Object[][] table = {{"badlands_enderman", 40.0, 0.216, 8.0, 0.6, 3.0, 64.0}, {"cave_enderman", 40.0, 0.2187, 6.0, 0.6, 2.6, 24.0}, {"coral_enderman", 30.0, 0.13, 6.0, 0.6, 2.0, 64.0},
                {"crimson_forest_enderman", 30.0, 0.216, 8.0, 0.6, 3.1, 32.0}, {"dark_oak_enderman", 50.0, 0.243, 8.0, 0.7, 3.5, 64.0}, {"desert_enderman", 40.0, 0.225, 6.0, 0.6, 3.1, 64.0},
                {"end_enderman", 40.0, 0.38, 10.0, 0.6, 2.5, 16.0}, {"end_islands_enderman", 80.0, 0.21, 10.0, 0.6, 4.4, 32.0}, {"flower_fields_enderman", 20.0, 0.24, 1.0, 0.5, 1.5, 64.0},
                {"ice_spikes_enderman", 60.0, 0.216, 8.0, 0.6, 3.9, 64.0}, {"mushroom_fields_enderman", 40.0, 0.1944, 1.0, 0.6, 2.6, 64.0}, {"nether_wastes_enderman", 40.0, 0.216, 7.0, 0.6, 2.9, 64.0},
                {"savanna_enderman", 40.0, 0.1944, 7.0, 0.6, 2.8, 32.0}, {"snowy_enderman", 35.0, 0.1944, 6.0, 0.6, 2.8, 42.0}, {"soulsand_valley_enderman", 30.0, 0.35, 10.0, 0.6, 2.5, 16.0},
                {"swamp_enderman", 50.0, 0.216, 7.0, 0.6, 3.8, 32.0}, {"warped_forest_enderman", 50.0, 0.2475, 6.0, 0.8, 2.4, 32.0}, {"windswept_hills_enderman", 50.0, 0.2025, 8.0, 0.6, 4.1, 128.0},
                {"pet_enderman", 40.0, 0.27, 7.0, 0.8, 2.8, 64.0}, {"hammerhead_pet_enderman", 50.0, 0.24, 6.0, 1.0, 2.6, 64.0}, {"axolotl_pet_enderman", 30.0, 0.3, 8.0, 0.8, 2.7, 64.0},
                {"scarab", 4.0, 0.25, 2.0, 0.3, 0.5, 16.0}, {"spirit", 2.0, 0.25, 2.0, 0.3, 0.3, 16.0}};
        Set<String> fireproof = Set.of("crimson_forest_enderman", "end_enderman", "end_islands_enderman", "nether_wastes_enderman", "soulsand_valley_enderman", "warped_forest_enderman", "spirit");
        Set<String> dry = Set.of("swamp_enderman", "coral_enderman", "axolotl_pet_enderman", "scarab");
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            double[] got = {mob.getAttributeBaseValue(Attributes.MAX_HEALTH), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getBbWidth(), mob.getBbHeight(),
                    mob.getAttributeBaseValue(Attributes.FOLLOW_RANGE)};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            if (mob.fireImmune() != fireproof.contains((String) row[0])) wrong.add(row[0] + " no fogo");
            if (mob.isSensitiveToWater() == dry.contains((String) row[0])) wrong.add(row[0] + " na água");
            mob.discard();
        }
        helper.assertTrue(wrong.isEmpty(), "" + wrong);
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void riftDropsMatchTheOriginal(GameTestHelper helper) {
        room(helper);
        Player killer = player(helper, 1.5, 1.5);
        Item pearl = Items.ENDER_PEARL;
        Map<String, Set<Item>> table = Map.ofEntries(Map.entry("badlands", Set.of(pearl, RiftBlocks.TINY_SKULL.asItem(), RiftItems.BADLANDS_HOOD)), Map.entry("cave", Set.of(pearl, Items.COAL, Items.RAW_IRON, Items.EMERALD)),
                Map.entry("coral", Set.of(RiftItems.BUBBLE_PEARL)), Map.entry("crimson_forest", Set.of(RiftItems.CRIMSON_PEARL, Items.CRIMSON_FUNGUS)), Map.entry("dark_oak", Set.of(pearl)), Map.entry("desert", Set.of(pearl, Items.EMERALD)),
                Map.entry("end", Set.of(RiftItems.CORRUPTED_PEARL, Items.CHORUS_FRUIT, RiftItems.ENDERMAN_TOOTH)), Map.entry("end_islands", Set.of(pearl, RiftItems.ANCIENT_PEARL)), Map.entry("flower_fields", Set.of(pearl)),
                Map.entry("ice_spikes", Set.of(pearl, RiftItems.ICY_PEARL, Items.PACKED_ICE)), Map.entry("mushroom_fields", Set.of(pearl, Items.RED_MUSHROOM)), Map.entry("nether_wastes", Set.of(pearl, Items.BONE)),
                Map.entry("savanna", Set.of(pearl, Items.ACACIA_LOG, RiftItems.SAVANNA_HOOD)), Map.entry("snowy", Set.of(pearl, RiftItems.ICY_PEARL, Items.SNOWBALL, RiftItems.SNOWY_HOOD)), Map.entry("soulsand_valley", Set.of(RiftItems.SOUL_PEARL, Items.BONE)),
                Map.entry("swamp", Set.of(pearl, RiftItems.SUMMONER_PEARL)), Map.entry("warped_forest", Set.of(RiftItems.WARPED_PEARL, Items.WARPED_FUNGUS)), Map.entry("windswept_hills", Set.of(pearl, RiftItems.SUMMONER_PEARL)),
                Map.entry("pet", Set.of()), Map.entry("hammerhead_pet", Set.of()), Map.entry("axolotl_pet", Set.of()));
        List<String> wrong = new ArrayList<>();
        table.forEach((id, want) -> {
            Creature mob = still(helper, id + "_enderman", 3.5, 3.5);
            Set<Item> got = loot(helper, mob, id + "_enderman", killer);
            if (!got.equals(want)) wrong.add(id + " deu " + got);
            mob.discard();
        });
        helper.assertTrue(wrong.isEmpty(), "" + wrong);
        helper.succeed();
    }

    /** As receitas existem, e qualquer pérola destas vale por uma do jogo. */
    @GameTest(environment = CALM)
    public void riftRecipesLoad(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        List<String> missing = new ArrayList<>();
        for (String id : List.of("corrupted_blade", "corrupted_shield", "ender_pearl_from_rift_pearl", "ender_eye_from_rift_pearl")) if (recipes.byKey(ResourceKey.create(Registries.RECIPE, MysticalCreatures.id(id))).isEmpty()) missing.add(id);
        var pearls = net.minecraft.tags.TagKey.create(Registries.ITEM, MysticalCreatures.id("ender_pearls"));
        for (Item item : List.of(RiftItems.CORRUPTED_PEARL, RiftItems.SOUL_PEARL, RiftItems.ANCIENT_PEARL, RiftItems.BUBBLE_PEARL, RiftItems.SUMMONER_PEARL, RiftItems.ICY_PEARL, RiftItems.CRIMSON_PEARL, RiftItems.WARPED_PEARL))
            if (!new ItemStack(item).is(pearls)) missing.add("" + item);
        helper.assertTrue(missing.isEmpty(), "sem " + missing);
        helper.succeed();
    }

    // ---------------------------------------------------------------- o que todos têm

    /** Encarado, vira inimigo; de capuz, não; e enquanto o olham, para onde está. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void endermenMindTheGaze(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 1.5, 1.0, 1.5);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RiftItems.SAVANNA_HOOD));
        RiftEnderman mob = strong(born(helper, "badlands_enderman", 5.5, 5.5));
        at(helper, mob, 5.5, 1.0, 5.5);
        boolean[] away = {false};
        Vec3[] spot = {null};
        helper.onEachTick(() -> {
            at(helper, player, 1.5, 1.0, 1.5);
            stare(player, mob);
            if (away[0]) player.setYRot(player.getYRot() + 180.0F);
            player.yHeadRot = player.getYRot();
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(mob.tickCount > 120, "cedo")).thenExecute(() -> {
            helper.assertTrue(mob.getTarget() == null, "o capuz não o enganou");
            // ele passeou até aqui; a menos de quatro blocos de quem o encara, em vez de parar, ele some
            at(helper, mob, 5.5, 1.0, 5.5);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        }).thenWaitUntil(() -> helper.assertTrue(mob.getTarget() == player && mob.isAngry(), "não se ofendeu")).thenExecute(() -> {
            helper.assertTrue(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.35, "a raiva não o apressou");
            at(helper, mob, 5.5, 1.0, 5.5);
        }).thenIdle(10).thenExecute(() -> spot[0] = mob.position()).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(mob.position().distanceTo(spot[0]) < 0.3, "andou enquanto o olhavam: " + mob.position().distanceTo(spot[0]));
            away[0] = true;
        }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 1000.0F, "de costas, não apanhou")).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** Das flechas ele some sem se ferir; o do End, que não se teleporta, as leva. */
    @GameTest(environment = CALM, maxTicks = 4000, padding = 16)
    public void arrowsMissTheBlinkers(GameTestHelper helper) {
        open(helper);
        ServerLevel level = helper.getLevel();
        var arrow = EntityTypes.ARROW.create(level, EntitySpawnReason.TRIGGERED);
        for (String id : List.of("badlands_enderman", "windswept_hills_enderman", "flower_fields_enderman")) {
            RiftEnderman mob = still(helper, id, 3.5, 3.5);
            helper.assertTrue(!mob.hurtServer(level, level.damageSources().arrow(arrow, null), 4.0F) && mob.getHealth() == mob.getMaxHealth(), id + " levou a flecha");
            helper.assertTrue(gap(mob, helper, 3.5, 3.5) > 0.5, id + " não saiu do lugar");
            mob.discard();
        }
        for (String id : List.of("end_enderman", "end_islands_enderman")) {
            RiftEnderman mob = still(helper, id, 3.5, 3.5);
            helper.assertTrue(mob.hurtServer(level, level.damageSources().arrow(arrow, null), 4.0F) && gap(mob, helper, 3.5, 3.5) < 0.1, id + " fugiu da flecha");
            mob.discard();
        }
        helper.succeed();
    }

    /** Pega um bloco, guarda ao ser gravado, larga no chão e, morto, o deixa cair. */
    @GameTest(environment = GRIEF, maxTicks = 6000)
    public void endermenCarryBlocks(GameTestHelper helper) {
        room(helper, Blocks.STONE);
        for (int z = 2; z <= 5; z++) for (int x = 2; x <= 5; x += 3) helper.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
        RiftEnderman mob = still(helper, "badlands_enderman", 4.0, 4.0);
        Goal take = goal(mob, "Take"), drop = goal(mob, "Drop");
        java.util.function.IntSupplier dirt = () -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 6, 6, 6)) if (helper.getBlockState(pos).is(Blocks.DIRT)) count++;
            return count;
        };
        boolean wants = false;
        for (int i = 0; i < 400 && !wants; i++) wants = take.canUse();
        helper.assertTrue(wants, "não quer pegar nada");
        for (int i = 0; i < 4000 && mob.carried() == null; i++) take.tick();
        helper.assertTrue(mob.carried() != null && mob.carried().is(Blocks.DIRT) && dirt.getAsInt() == 7, "não pegou: " + mob.carried() + ", sobraram " + dirt.getAsInt());
        helper.assertTrue(!take.canUse() && mob.requiresCustomPersistence(), "de mãos cheias, pegaria outro ou sumiria");
        RiftEnderman copy = reloaded(helper, mob);
        helper.assertTrue(copy.carried() != null && copy.carried().is(Blocks.DIRT), "gravado, perdeu o bloco");
        copy.discard();
        for (int i = 0; i < 4000 && mob.carried() != null; i++) drop.tick();
        helper.assertTrue(mob.carried() == null && dirt.getAsInt() == 8, "não largou: " + dirt.getAsInt());
        mob.setCarried(Blocks.DIRT.defaultBlockState());
        kill(helper, mob, player(helper, 1.5, 1.5));
        helper.assertTrue(onGround(helper).contains(Items.DIRT), "morto, não deixou o bloco: " + onGround(helper));
        helper.succeed();
    }

    /** De dia, a céu aberto, a raiva passa. */
    @GameTest(environment = CALM, maxTicks = 6000, padding = 16, skyAccess = true)
    public void daylightCoolsThem(GameTestHelper helper) {
        open(helper);
        Skylight.settle(helper);
        Mob bear = sturdy(helper, -8.5, 1.0, -8.5);
        RiftEnderman mob = strong(puppet(helper, "swamp_enderman", 15.5, 15.5));
        mob.setTarget(bear);
        helper.assertTrue(mob.isAngry(), "sem raiva");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(mob.getTarget() == null && !mob.isAngry(), "a raiva não passou")).thenExecute(() -> helper.assertTrue(mob.tickCount >= 600, "passou cedo: " + mob.tickCount)).thenSucceed();
    }

    // ---------------------------------------------------------------- os que têm truque próprio

    /** O das cavernas arde no sol e se mete debaixo de um teto; perto de luz, some; e só leva pedra e minério. */
    @GameTest(environment = CALM, maxTicks = 4000, padding = 16, skyAccess = true)
    public void caveEndermanHatesLight(GameTestHelper helper) {
        open(helper);
        ServerLevel level = helper.getLevel();
        for (int x = 5; x <= 9; x++) for (int z = 1; z <= 6; z++) helper.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
        for (int x = -9; x <= -5; x++) for (int z = 1; z <= 5; z++) helper.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
        helper.setBlock(new BlockPos(-7, 1, 2), Blocks.GLOWSTONE);
        Skylight.settle(helper);
        RiftEnderman burnt = strong(puppet(helper, "cave_enderman", 3.5, 3.5));
        RiftEnderman dazzled = still(helper, "cave_enderman", -6.5, 3.5);
        net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> spoils = ask(burnt, "spoils");
        helper.assertTrue(Blocks.DEEPSLATE_COAL_ORE.defaultBlockState().is(spoils) && Blocks.STONE.defaultBlockState().is(spoils) && !Blocks.DIRT.defaultBlockState().is(spoils), "leva o que não devia");
        int sea = level.getSeaLevel();
        BlockPos here = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.assertTrue(RiftEnderman.mayBeBorn(burnt.kind(), level, here.atY(sea - 1)) && !RiftEnderman.mayBeBorn(burnt.kind(), level, here.atY(sea + 1)), "nasce no lugar errado");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(burnt.getHealth() < 1000.0F && !level.canSeeSky(burnt.blockPosition()), "segue no sol, com " + burnt.getHealth()))
                .thenWaitUntil(() -> helper.assertTrue(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, dazzled.blockPosition()) > 6 && !level.canSeeSky(dazzled.blockPosition()), "sem luz")).thenExecute(() -> {
            dazzled.tickCount = 40;
            ask(dazzled, "tickMind", level);
            helper.assertTrue(gap(dazzled, helper, -6.5, 3.5) > 1.0, "ficou na luz");
        }).thenSucceed();
    }

    /** O dos corais nada até quem persegue; no seco, procura água e, sem ela, se afoga. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void coralEndermanSwims(GameTestHelper helper) {
        sea(helper);
        ServerPlayer player = hardy(helper, 10.5, 3.0, 3.5);
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 100000));
        CoralEnderman mob = strong(born(helper, "coral_enderman", -3.5, 3.5));
        at(helper, mob, -3.5, 3.0, 3.5);
        helper.onEachTick(() -> {
            at(helper, player, 10.5, 3.0, 3.5);
            if (mob.getTarget() == null && mob.tickCount > 80) mob.setTarget(player);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 1000.0F, "não alcançou")).thenExecute(() -> {
            helper.assertTrue(mob.isInWater() && mob.dryness() == 0, "saiu da água");
            leave(player);
        }).thenSucceed();
    }

    @GameTest(environment = CALM, maxTicks = 4000, padding = 16)
    public void coralEndermanDriesOut(GameTestHelper helper) {
        open(helper);
        CoralEnderman thirsty = strong(puppet(helper, "coral_enderman", 3.5, 3.5));
        helper.assertTrue(!(boolean) ask(thirsty, "mayBlink"), "some sem motivo");
        put(thirsty, CoralEnderman.class, "dry", 319);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(thirsty.getHealth() <= 998.0F, "não seca: " + thirsty.dryness())).thenExecute(() -> {
            for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.WATER);
            at(helper, thirsty, -3.5, 1.0, -3.5);
        }).thenWaitUntil(() -> {
            // quando não acha a água de primeira ele some para longe, e lá esta poça já não está ao alcance dele
            if (helper.getLevel().getFluidState(thirsty.blockPosition()).isEmpty()) at(helper, thirsty, -3.5, 1.0, -3.5);
            helper.assertTrue(thirsty.isInWater() && thirsty.dryness() == 0, "não achou a água: " + thirsty.dryness());
        }).thenSucceed();
    }

    /** Três escaravelhos saem do enderman do deserto, três espíritos do das almas, e todos vão atrás de quem ele caçava. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void hauntedEndermenAreInhabited(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 1.5, 1.0, 1.5);
        String[][] table = {{"desert_enderman", "scarab"}, {"soulsand_valley_enderman", "spirit"}, {"end_enderman", ""}};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.tickCount > 80, "cedo")).thenExecute(() -> {
            for (String[] row : table) {
                RiftEnderman mob = puppet(helper, row[0], 5.5, 5.5);
                mob.setTarget(player);
                kill(helper, mob, player);
                List<Creature> out = near(helper, Creature.class).stream().filter(other -> other != mob).toList();
                helper.assertTrue(out.size() == (row[1].isEmpty() ? 0 : 3) && out.stream().allMatch(other -> other.kind().id.equals(row[1]) && other.getTarget() == player), row[0] + " soltou " + out);
                out.forEach(Entity::discard);
                mob.discard();
            }
            leave(player);
        }).thenSucceed();
    }

    /** O escaravelho morde pelo chão, e o espírito, pelo ar. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void scarabsAndSpiritsBite(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 1.5, 1.0, 1.5);
        helper.onEachTick(() -> at(helper, player, 1.5, 1.0, 1.5));
        Creature scarab = strong(born(helper, "scarab", 5.5, 5.5));
        double[] high = {0.0};
        Creature[] spirit = {null};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 1000.0F, "o escaravelho não morde")).thenExecute(() -> {
            scarab.discard();
            player.setHealth(1000.0F);
            spirit[0] = strong(born(helper, "spirit", 5.5, 5.5));
        }).thenWaitUntil(() -> {
            high[0] = Math.max(high[0], spirit[0].getY() - helper.absolutePos(BlockPos.ZERO).getY() - 1.0);
            helper.assertTrue(player.getHealth() < 1000.0F && high[0] > 0.4, "o espírito não morde, a " + high[0]);
        }).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** O do End atira longe quem morde, metade das vezes. */
    @GameTest(environment = CALM, padding = 16)
    public void endEndermanHurlsItsPrey(GameTestHelper helper) {
        open(helper);
        RiftEnderman mob = puppet(helper, "end_enderman", 3.5, 3.5);
        Mob bear = sturdy(helper, 4.5, 1.0, 3.5);
        int hurls = 0;
        for (int i = 0; i < 60; i++) {
            at(helper, bear, 4.5, 1.0, 3.5);
            bear.damageCooldownTime = 0;
            helper.assertTrue(mob.doHurtTarget(helper.getLevel(), bear), "não acertou");
            if (gap(bear, helper, 4.5, 3.5) > 0.5) hurls++;
        }
        helper.assertTrue(hurls > 12 && hurls < 48, "atirou longe " + hurls + " de 60");
        helper.succeed();
    }

    /** O das ilhas não espera o olhar: ergue-se, manda os outros atacarem e lança três projéteis, que ferem e atiram longe. */
    @GameTest(environment = GUEST, maxTicks = 6000, padding = 16)
    public void islandsEndermanCommands(GameTestHelper helper) {
        open(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hardy(helper, 9.5, 1.0, 3.5);
        EndIslandsEnderman mob = strong(born(helper, "end_islands_enderman", -4.5, 3.5));
        RiftEnderman soldier = still(helper, "savanna_enderman", -8.5, 8.5), meek = still(helper, "mushroom_fields_enderman", -8.5, -1.5);
        Mob vanilla = helper.spawn(EntityTypes.ENDERMAN, new Vec3(-8.5, 1.0, 3.5));
        vanilla.setNoAi(true);
        int[] most = {0};
        helper.onEachTick(() -> {
            if (most[0] < 3) at(helper, player, 9.5, 1.0, 3.5);
            player.setYRot(90.0F);
            player.yHeadRot = 90.0F;
            most[0] = Math.max(most[0], about(helper, EnderBullet.class, 24.0).size());
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(mob.getTarget() == player, "não atacou por conta própria")).thenExecute(() -> put(mob, EndIslandsEnderman.class, "nextCall", 0))
                .thenWaitUntil(() -> helper.assertTrue(mob.isCalling(), "não chamou")).thenWaitUntil(() -> helper.assertTrue(most[0] >= 3, "sem projéteis"))
                .thenExecute(() -> {
                    helper.assertTrue(soldier.getTarget() == player && vanilla.getTarget() == player, "não obedeceram: " + soldier.getTarget() + " e " + vanilla.getTarget());
                    helper.assertTrue(meek.getTarget() == null, "o manso obedeceu");
                    // o golpe do próprio enderman não conta
                    mob.discard();
                    player.setHealth(1000.0F);
                }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 1000.0F && gap(player, helper, 9.5, 3.5) > 1.0, "o projétil não atirou longe")).thenExecute(() -> {
            // morto, solta mais três
            about(helper, EnderBullet.class, 40.0).forEach(Entity::discard);
            EndIslandsEnderman last = puppet(helper, "end_islands_enderman", 3.5, 3.5);
            last.setTarget(player);
            kill(helper, last, player);
            helper.assertTrue(about(helper, EnderBullet.class, 24.0).size() == 3, "ao morrer, soltou " + about(helper, EnderBullet.class, 24.0).size());
            EnderBullet bullet = about(helper, EnderBullet.class, 24.0).getFirst();
            bullet.hurtServer(level, level.damageSources().playerAttack(player), 1.0F);
            helper.assertTrue(bullet.isRemoved(), "um golpe não o desfaz");
            leave(player);
        }).thenSucceed();
    }

    /** Os mansos não brigam nem com quem bate neles: somem. */
    @GameTest(environment = CALM, padding = 16)
    public void meekEndermenFlee(GameTestHelper helper) {
        open(helper);
        Mob bear = sturdy(helper, 5.5, 1.0, 3.5);
        for (String id : List.of("flower_fields_enderman", "mushroom_fields_enderman")) {
            RiftEnderman mob = strong(puppet(helper, id, 3.5, 3.5));
            mob.setTarget(bear);
            helper.assertTrue(mob.getTarget() == null && !mob.isAngry(), id + " quis briga");
            boolean gone = false;
            for (int i = 0; i < 40 && !gone; i++) {
                mob.damageCooldownTime = 0;
                mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(bear), 1.0F);
                gone = gap(mob, helper, 3.5, 3.5) > 0.5;
            }
            helper.assertTrue(gone, id + " não sumiu");
            mob.discard();
        }
        helper.succeed();
    }

    /** Veneno do do brejo, frio do da neve, escuridão do do carvalho e peso do das colinas. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void riftBlowsLeaveTheirMark(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Mob bear = sturdy(helper, 5.5, 1.0, 1.5), cow = helper.spawn(EntityTypes.COW, new Vec3(1.5, 1.0, 5.5));
        cow.setNoAi(true);
        strong(cow);
        RiftEnderman swamp = puppet(helper, "swamp_enderman", 3.5, 3.5), snowy = puppet(helper, "snowy_enderman", 3.5, 5.5);
        swamp.doHurtTarget(level, bear);
        snowy.doHurtTarget(level, cow);
        helper.assertTrue(bear.hasEffect(MobEffects.POISON), "sem veneno");
        helper.assertTrue(cow.hasEffect(MobEffects.SLOWNESS) && cow.getTicksFrozen() >= 100, "sem frio: " + cow.getTicksFrozen());
        helper.assertTrue(swamp.anim() == net.mysticalcreatures.entity.mowz.MowzAnim.RIFT_ATTACK, "não balança o braço");
        swamp.discard();
        snowy.discard();
        bear.removeAllEffects();
        RiftEnderman oak = puppet(helper, "dark_oak_enderman", 3.5, 3.5), hills = puppet(helper, "windswept_hills_enderman", 3.5, 5.5);
        oak.setTarget(bear);
        hills.setTarget(bear);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bear.hasEffect(MobEffects.DARKNESS) && bear.hasEffect(MobEffects.SLOWNESS), "sem o peso da presença: " + bear.getActiveEffects())).thenSucceed();
    }

    /** A água congela em volta dos pés do da neve. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void snowyEndermanFreezesWater(GameTestHelper helper) {
        room(helper);
        helper.setBlock(new BlockPos(5, 0, 3), Blocks.WATER);
        RiftEnderman mob = puppet(helper, "snowy_enderman", 3.5, 3.5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(new BlockPos(5, 0, 3)).is(Blocks.FROSTED_ICE), "não congelou, no chão = " + mob.onGround())).thenSucceed();
    }

    // ---------------------------------------------------------------- os mascotes

    /** A pérola antiga solta um dos três, já com dono; ele briga pelo dono e volta para dentro dela como estava. */
    @GameTest(environment = GUEST, maxTicks = 6000, padding = 16)
    public void ancientPearlHoldsAPet(GameTestHelper helper) {
        open(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hardy(helper, 3.5, 1.0, 3.5);
        Mob bear = sturdy(helper, 8.5, 1.0, 3.5);
        String[] breed = {""};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.tickCount > 80, "cedo")).thenExecute(() -> pearl(helper, player, new ItemStack(RiftItems.ANCIENT_PEARL), 3.5, 6.5))
                .thenWaitUntil(() -> helper.assertTrue(!about(helper, PetEnderman.class, 24.0).isEmpty(), "nada saiu")).thenExecute(() -> {
            PetEnderman pet = about(helper, PetEnderman.class, 24.0).getFirst();
            helper.assertTrue(pet.isOwnedBy(player), "sem dono");
            breed[0] = pet.kind().id;
            player.setLastHurtMob(bear);
        }).thenWaitUntil(() -> helper.assertTrue(bear.getHealth() < 1000.0F, "não brigou pelo dono")).thenExecute(() -> {
            PetEnderman pet = about(helper, PetEnderman.class, 24.0).getFirst();
            pet.setHealth(7.0F);
            pet.setCustomName(Component.literal("Zeca"));
            use(pet, player, ItemStack.EMPTY);
            helper.assertTrue(pet.isRemoved(), "não entrou na pérola");
            ItemStack pearl = about(helper, ItemEntity.class, 24.0).stream().map(ItemEntity::getItem).filter(stack -> stack.is(RiftItems.ANCIENT_PEARL)).findFirst().orElse(ItemStack.EMPTY).copy();
            about(helper, ItemEntity.class, 24.0).forEach(Entity::discard);
            helper.assertTrue(RiftItems.holdsPet(pearl) && pearl.hasFoil(), "a pérola voltou vazia: " + pearl);
            // lá dentro ele sara devagar
            player.tickCount = 5000 - player.getId() % 2500;
            pearl.getItem().inventoryTick(pearl, level, player, null);
            pearl(helper, player, pearl, 3.5, 6.5);
        }).thenWaitUntil(() -> helper.assertTrue(!about(helper, PetEnderman.class, 24.0).isEmpty(), "não saiu de novo")).thenExecute(() -> {
            PetEnderman pet = about(helper, PetEnderman.class, 24.0).getFirst();
            helper.assertTrue(pet.kind().id.equals(breed[0]) && pet.getHealth() == 8.0F && pet.isOwnedBy(player) && pet.getCustomName() != null, "voltou outro: " + pet.kind().id + " com " + pet.getHealth());
            leave(player);
        }).thenSucceed();
    }

    /** O que sai do ovo fica com quem encostar nele; quem não é dono não o guarda. */
    @GameTest(environment = CALM)
    public void strayPetsAdoptAPlayer(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 1.5, 1.5), other = player(helper, 5.5, 1.5);
        for (String id : PetEnderman.BREEDS) {
            PetEnderman pet = puppet(helper, id, 3.5, 3.5);
            helper.assertTrue(!pet.isTame(), id + " já nasceu com dono");
            use(pet, player, ItemStack.EMPTY);
            helper.assertTrue(pet.isOwnedBy(player) && !pet.isRemoved(), id + " não ficou com ninguém");
            use(pet, other, ItemStack.EMPTY);
            helper.assertTrue(!pet.isRemoved(), "outro o guardou");
            helper.assertTrue(pet.wantsToAttack(dummy(helper, 5.5, 5.5), player) && !pet.wantsToAttack(helper.spawn(EntityTypes.CREEPER, new Vec3(5.5, 1.0, 5.5)), player), "briga com quem não devia");
            pet.discard();
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- as pérolas

    /** As que levam quem lança: a carmesim, a distorcida e a de bolha. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void travellingPearlsCarryTheThrower(GameTestHelper helper) {
        open(helper);
        ServerPlayer player = hardy(helper, 0.5, 1.0, 0.5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.tickCount > 80, "cedo")).thenExecute(() -> pearl(helper, player, new ItemStack(RiftItems.CRIMSON_PEARL), 8.5, 8.5))
                .thenWaitUntil(() -> helper.assertTrue(gap(player, helper, 8.5, 8.5) < 1.5 && player.hasEffect(MobEffects.STRENGTH), "a carmesim não levou")).thenExecute(() -> {
            helper.assertTrue(player.getHealth() == 1000.0F && player.getEffect(MobEffects.STRENGTH).getAmplifier() == 1, "a viagem feriu");
            pearl(helper, player, new ItemStack(RiftItems.WARPED_PEARL), 0.5, 8.5);
        }).thenWaitUntil(() -> helper.assertTrue(gap(player, helper, 0.5, 8.5) < 1.5 && player.hasEffect(MobEffects.RESISTANCE), "a distorcida não levou")).thenExecute(() -> {
            player.setAirSupply(5);
            RiftPearl bubble = pearl(helper, player, new ItemStack(RiftItems.BUBBLE_PEARL), 8.5, 0.5);
            helper.assertTrue(bubble.getGravity() == 0.0, "a de bolha cai");
        }).thenWaitUntil(() -> helper.assertTrue(gap(player, helper, 8.5, 0.5) < 1.5, "a de bolha não levou")).thenExecute(() -> {
            helper.assertTrue(player.getAirSupply() >= player.getMaxAirSupply() - 5, "sem fôlego: " + player.getAirSupply());
            // na mão, gasta uma e a lança
            ItemStack stack = new ItemStack(RiftItems.CRIMSON_PEARL, 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(stack.getCount() == 2 && !about(helper, RiftPearl.class, 24.0).isEmpty(), "não lançou");
            leave(player);
        }).thenSucceed();
    }

    /** A gélida congela em volta e leva quem a lançou; a do invocador junta todo mundo ali; a corrompida atira longe quem ela acerta. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void harmfulPearlsStrike(GameTestHelper helper) {
        open(helper);
        ServerPlayer player = hardy(helper, -6.5, 1.0, -6.5);
        Mob bear = sturdy(helper, 10.5, 1.0, 8.5), other = sturdy(helper, 4.5, 1.0, 12.5);
        helper.setBlock(new BlockPos(8, 0, 9), Blocks.WATER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.tickCount > 80, "cedo")).thenExecute(() -> pearl(helper, player, new ItemStack(RiftItems.ICY_PEARL), 8.5, 8.5))
                .thenWaitUntil(() -> helper.assertTrue(bear.hasEffect(MobEffects.SLOWNESS) && bear.hasEffect(MobEffects.WEAKNESS) && bear.getHealth() <= 992.0F, "não congelou")).thenExecute(() -> {
            helper.assertTrue(helper.getBlockState(new BlockPos(8, 0, 9)).is(Blocks.FROSTED_ICE), "a água não congelou");
            helper.assertTrue(gap(player, helper, 8.5, 8.5) < 1.6 && player.getHealth() == 995.0F, "quem lançou ficou para trás, com " + player.getHealth());
            at(helper, player, -6.5, 1.0, -6.5);
            pearl(helper, player, new ItemStack(RiftItems.SUMMONER_PEARL), 5.5, 7.5);
        }).thenWaitUntil(() -> helper.assertTrue(gap(bear, helper, 5.5, 7.5) < 1.5 && gap(other, helper, 5.5, 7.5) < 1.5, "não juntou")).thenExecute(() -> {
            helper.assertTrue(gap(player, helper, -6.5, -6.5) < 1.0, "a do invocador levou quem a lançou");
            other.discard();
            at(helper, bear, 3.5, 1.0, 3.5);
            bear.setHealth(1000.0F);
            bear.damageCooldownTime = 0;
            pearl(helper, player, new ItemStack(RiftItems.CORRUPTED_PEARL), 3.5, 3.5);
        }).thenWaitUntil(() -> helper.assertTrue(gap(bear, helper, 3.5, 3.5) > 1.0 && bear.getHealth() == 995.0F, "não atirou longe: " + gap(bear, helper, 3.5, 3.5) + ", " + bear.getHealth())).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** A das almas: agachado, liga; depois traz quem foi ligado. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void soulPearlBindsAndPulls(GameTestHelper helper) {
        open(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hardy(helper, 0.5, 1.0, 0.5);
        Mob bear = sturdy(helper, 2.5, 1.0, 0.5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.tickCount > 80, "cedo")).thenExecute(() -> {
            ItemStack pearls = new ItemStack(RiftItems.SOUL_PEARL, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, pearls);
            pearls.use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(about(helper, RiftPearl.class, 24.0).isEmpty() && player.getMainHandItem().getCount() == 2, "sem ninguém ligado, saiu voando");
            player.setShiftKeyDown(true);
            player.interactOn(bear, InteractionHand.MAIN_HAND, bear.position());
            player.setShiftKeyDown(false);
            ItemStack bound = ItemStack.EMPTY;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (bear.getUUID().equals(player.getInventory().getItem(i).get(RiftItems.BOUND))) bound = player.getInventory().getItem(i);
            helper.assertTrue(!bound.isEmpty() && bound.getCount() == 1 && player.getMainHandItem().getCount() == 1 && RiftItems.bound(level, bound) == bear, "não ligou: " + bound);
            pearl(helper, player, bound.copy(), 8.5, 8.5);
        }).thenWaitUntil(() -> helper.assertTrue(gap(bear, helper, 8.5, 8.5) < 1.5 && bear.getHealth() == 995.0F, "não veio: " + bear.getHealth())).thenExecute(() -> leave(player)).thenSucceed();
    }

    // ---------------------------------------------------------------- lâmina, escudo e craniozinho

    /** Três vezes em quatro, a lâmina e o escudo atiram longe. */
    @GameTest(environment = GUEST, maxTicks = 4000, padding = 16)
    public void corruptedGearHurls(GameTestHelper helper) {
        open(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hardy(helper, 3.5, 1.0, 3.5);
        Mob bear = sturdy(helper, 4.5, 1.0, 3.5);
        ItemStack blade = new ItemStack(RiftItems.CORRUPTED_BLADE);
        int cuts = 0;
        for (int i = 0; i < 60; i++) {
            at(helper, bear, 4.5, 1.0, 3.5);
            blade.getItem().hurtEnemy(blade, bear, player);
            if (gap(bear, helper, 4.5, 3.5) > 0.5) cuts++;
        }
        helper.assertTrue(cuts > 30 && cuts < 58, "a lâmina atirou " + cuts + " de 60");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(RiftItems.CORRUPTED_SHIELD));
        int[] parries = {0, 0};
        helper.onEachTick(() -> {
            at(helper, player, 3.5, 1.0, 3.5);
            at(helper, bear, 3.5, 1.0, 4.7);
            stare(player, bear);
            if (!player.isUsingItem()) player.startUsingItem(InteractionHand.OFF_HAND);
            // um jogador de mentira não passa o tempo sozinho
            player.doTick();
            if (!player.isBlocking() || player.tickCount < 90 || player.tickCount % 10 != 0) return;
            bear.damageCooldownTime = 0;
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().mobAttack(bear), 1.0F);
            parries[1]++;
            if (gap(bear, helper, 3.5, 4.7) > 0.5) parries[0]++;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(parries[0] >= 3, "o escudo atirou " + parries[0] + " de " + parries[1])).thenExecute(() -> {
            helper.assertTrue(player.getHealth() == 1000.0F && bear.getHealth() < 1000.0F, "o escudo não aparou: " + player.getHealth());
            leave(player);
        }).thenSucceed();
    }

    @GameTest(environment = CALM)
    public void tinySkullTurnsAndDrops(GameTestHelper helper) {
        room(helper);
        BlockPos pos = new BlockPos(3, 1, 3);
        var rotation = net.minecraft.world.level.block.state.properties.BlockStateProperties.ROTATION_16;
        for (int i = 0; i < 16; i++) helper.setBlock(pos, RiftBlocks.TINY_SKULL.defaultBlockState().setValue(rotation, i));
        helper.assertTrue(helper.getBlockState(pos).rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90).getValue(rotation) == 3, "não gira");
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        helper.assertTrue(onGround(helper).contains(RiftBlocks.TINY_SKULL.asItem()), "não cai: " + onGround(helper));
        helper.succeed();
    }
}
