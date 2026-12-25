package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.TagKey;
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
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.saint.*;
import net.mysticalcreatures.entity.sea.*;
import net.mysticalcreatures.item.SeaItems;
import net.mysticalcreatures.world.BeastLair;
import net.mysticalcreatures.world.SeaHome;

/** O mar (fatia 25): onde nascem, como caçam, o filhote do Colossoteus, os baldes, os pedidos do dragão, o povo do mar e as moradas. */
public class SeaGameTest {
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest", GRIEF = "mysticalcreatures:ice_grief", HALL = "mysticalcreatures:ice_hall";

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

    /** Chama um golpe que só a própria criatura aciona. */
    private static void call(Object target, String name, Object... args) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != args.length || method.isBridge()) continue;
                try {
                    method.setAccessible(true);
                    method.invoke(target, args);
                    return;
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(name, e);
                }
            }
        }
        throw new AssertionError("não há " + name + " em " + target.getClass());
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

    /** Um tanque de água funda, de paredes de pedra, que passa muito da arena: os maiores não cabem nela. */
    private static void tank(GameTestHelper helper) {
        hold(helper);
        for (int x = -12; x <= 19; x++) for (int z = -12; z <= 19; z++) for (int y = 0; y <= 15; y++) {
            boolean wall = x == -12 || x == 19 || z == -12 || z == 19;
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y == 0 ? Blocks.SAND : wall ? Blocks.SMOOTH_STONE : y <= 13 ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2);
        }
        for (int x = -12; x <= 19; x++) for (int z = -12; z <= 19; z++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, -1, z)), Blocks.BEDROCK.defaultBlockState(), 2);
    }

    /** Um aquário do tamanho da arena. */
    private static void pool(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) for (int y = 0; y <= 6; y++) {
            boolean wall = x == 0 || x == 7 || z == 0 || z == 7;
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y == 0 ? Blocks.SAND : wall ? Blocks.SMOOTH_STONE : y <= 5 ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2);
        }
    }

    /** Um alvo que respira na água, aguenta tudo e não sai do lugar. */
    private static Mob buoy(GameTestHelper helper, double x, double y, double z) {
        Mob turtle = helper.spawn(EntityTypes.TURTLE, new Vec3(x, y, z));
        turtle.setNoAi(true);
        turtle.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        turtle.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        turtle.setHealth(1000.0F);
        return turtle;
    }

    /** Um jogador dentro d'água, com fôlego e vida de sobra; quem o mexe é a prova, porque ninguém joga por ele. */
    private static ServerPlayer diver(GameTestHelper helper, double x, double y, double z) {
        ServerPlayer player = guest(helper, x, z);
        player.snapTo(helper.absoluteVec(new Vec3(x, y, z)), 0.0F, 0.0F);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        player.setHealth(1000.0F);
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 100000));
        player.doTick();
        return player;
    }

    private static <T extends Creature> T afloat(GameTestHelper helper, String id, double x, double y, double z) {
        T mob = born(helper, id, x, z);
        mob.snapTo(helper.absoluteVec(new Vec3(x, y, z)), 0.0F, 0.0F);
        return mob;
    }

    // ---------------------------------------------------------------- onde nascem

    private static final List<String> SEA = List.of("colossoteus", "gran_maja", "alpha_reaverfish", "reaverfish", "bathotrap", "cnidaria", "maka_maka", "megastar", "octus", "riffhead", "sea_phantom", "sea_sludge", "vertebrat", "zapfin", "ocean_dragon", "mermorph");

    /** Quem nasce na água, nadando ou andando no fundo, nasce dentro dela; e na poça rasa não nascem os grandes. */
    @GameTest(environment = CALM)
    public void seaIsBornInWater(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Kind kind : Kind.all()) if (kind.spawnRule == Kind.SpawnRule.WATER && net.minecraft.world.entity.SpawnPlacements.getPlacementType(kind.type()) != net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER) wrong.add(kind.id);
        for (String id : SEA) if (!id.equals("ocean_dragon") && Kind.byId(id).spawnRule != Kind.SpawnRule.WATER) wrong.add(id + " sem regra");
        helper.assertTrue(wrong.isEmpty(), "não nascem na água: " + wrong);
        pool(helper);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 4, 4));
        for (String id : List.of("colossoteus", "gran_maja", "alpha_reaverfish", "riffhead")) if (SeaCreature.mayBeBorn(Kind.byId(id), helper.getLevel(), pos)) wrong.add(id);
        for (String id : List.of("reaverfish", "octus", "sea_sludge", "megastar", "vertebrat")) if (!SeaCreature.mayBeBorn(Kind.byId(id), helper.getLevel(), pos)) wrong.add(id + " não");
        helper.assertTrue(wrong.isEmpty(), "na poça: " + wrong);
        helper.succeed();
    }

    // ---------------------------------------------------------------- caça

    /** Solto no tanque com o alvo longe: chega nele e o fere; o que dá choque deixa o choque. */
    private static void hunts(GameTestHelper helper, String id, boolean shocks) {
        tank(helper);
        SeaCreature hunter = afloat(helper, id, -6.0, 5.0, 4.0);
        if (hunter instanceof MakaMaka maka) call(maka, "become", enumOf(MakaMaka.class, "Shape", "SWIMMING"));
        hunter.setPersistenceRequired();
        Mob buoy = buoy(helper, 13.0, 6.0, 4.0);
        helper.onEachTick(() -> {
            if (hunter.getTarget() != buoy) hunter.setTarget(buoy);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(buoy.getHealth() < 1000.0F, id + " não o alcançou: " + hunter.distanceTo(buoy) + " " + hunter.anim())).thenExecute(() -> {
            helper.assertTrue(buoy.hasEffect(SeaEffects.ELECTRIC_SHOCK) == shocks, "o choque de " + id);
            hunter.discard();
            buoy.discard();
        }).thenSucceed();
    }

    private static Object enumOf(Class<?> owner, String type, String name) {
        for (Class<?> inner : owner.getDeclaredClasses()) if (inner.getSimpleName().equals(type)) for (Object one : inner.getEnumConstants()) if (one.toString().equals(name)) return one;
        throw new AssertionError(type + "." + name);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaColossoteusHunts(GameTestHelper helper) {
        hunts(helper, "colossoteus", false);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaGranMajaHunts(GameTestHelper helper) {
        hunts(helper, "gran_maja", false);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaAlphaHunts(GameTestHelper helper) {
        hunts(helper, "alpha_reaverfish", false);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaReaverfishHunts(GameTestHelper helper) {
        hunts(helper, "reaverfish", false);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaVertebratHunts(GameTestHelper helper) {
        hunts(helper, "vertebrat", false);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaZapfinHunts(GameTestHelper helper) {
        hunts(helper, "zapfin", true);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaPhantomHunts(GameTestHelper helper) {
        hunts(helper, "sea_phantom", true);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaMakaMakaHunts(GameTestHelper helper) {
        hunts(helper, "maka_maka", false);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaMermorphHunts(GameTestHelper helper) {
        hunts(helper, "mermorph", false);
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaDragonHunts(GameTestHelper helper) {
        hunts(helper, "ocean_dragon", false);
    }

    /** Os que caçam gente vão atrás de quem está na água; os outros, nem se encostam nele. */
    @GameTest(environment = GUEST, maxTicks = 900, skyAccess = true, padding = 24)
    public void seaHuntersGoAfterDivers(GameTestHelper helper) {
        tank(helper);
        ServerPlayer diver = diver(helper, 4.0, 6.0, 4.0);
        List<SeaCreature> fierce = new ArrayList<>(), meek = new ArrayList<>();
        for (String id : List.of("reaverfish", "vertebrat", "gran_maja")) fierce.add(afloat(helper, id, -5.0 + fierce.size() * 7.0, 6.0, -5.0));
        for (String id : List.of("octus", "zapfin", "riffhead", "mermorph", "ocean_dragon", "sea_sludge")) meek.add(afloat(helper, id, -8.0 + meek.size() * 4.0, 5.0, 13.0));
        Set<SeaCreature> after = new HashSet<>();
        helper.onEachTick(() -> {
            diver.doTick();
            for (SeaCreature one : fierce) if (one.getTarget() == diver) after.add(one);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(after.size() == fierce.size() && diver.getHealth() < 1000.0F, "só foram atrás dele: " + after)).thenExecute(() -> {
            for (SeaCreature one : meek) helper.assertTrue(one.getTarget() != diver, one.kind().id + " o atacou");
            for (SeaCreature one : fierce) one.discard();
            for (SeaCreature one : meek) one.discard();
            leave(diver);
        }).thenSucceed();
    }

    /** A boca do leviatã parte o barco e morde todos que couberem nela. */
    @GameTest(environment = CALM, skyAccess = true, padding = 24)
    public void seaLeviathanWrecksBoats(GameTestHelper helper) {
        tank(helper);
        Leviathan maja = afloat(helper, "gran_maja", 4.0, 5.0, -4.0);
        maja.setNoAi(true);
        Vec3 mouth = ask(maja, "mouth");
        Mob one = buoy(helper, 0, 5, 0), two = buoy(helper, 0, 5, 0);
        one.setPos(mouth.add(1.2, 0.0, 0.0));
        two.setPos(mouth.add(-1.2, 0.0, 0.0));
        AbstractBoat boat = helper.spawn(EntityTypes.BIRCH_BOAT, new Vec3(4.0, 5.0, 4.0));
        boat.setPos(mouth);
        call(maja, "snap", helper.getLevel());
        helper.assertTrue(one.getHealth() < 1000.0F && two.getHealth() < 1000.0F, "não mordeu os dois");
        helper.assertTrue(boat.isRemoved(), "o barco está inteiro");
        var planks = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(BlockPos.containing(mouth)).inflate(4.0), item -> item.getItem().is(Items.BIRCH_PLANKS));
        helper.assertTrue(planks.size() == 1 && planks.getFirst().getItem().getCount() == 3, "tábuas: " + planks);
        maja.discard();
        one.discard();
        two.discard();
        helper.succeed();
    }

    /** O sonar vai reto dentro d'água e fere; fora dela se desfaz. */
    @GameTest(environment = CALM, maxTicks = 200, skyAccess = true, padding = 24)
    public void seaSonarRunsOnlyInWater(GameTestHelper helper) {
        tank(helper);
        Colossoteus one = afloat(helper, "colossoteus", 4.0, 4.0, -6.0);
        one.setNoAi(true);
        Mob buoy = buoy(helper, 4.0, 6.0, 12.0);
        ServerLevel level = helper.getLevel();
        try {
            var send = Sonar.class.getDeclaredMethod("send", ServerLevel.class, LivingEntity.class, Vec3.class, Vec3.class);
            send.setAccessible(true);
            send.invoke(null, level, one, helper.absoluteVec(new Vec3(4.0, 6.0, 0.0)), buoy.getBoundingBox().getCenter());
            send.invoke(null, level, one, helper.absoluteVec(new Vec3(4.0, 15.5, 0.0)), helper.absoluteVec(new Vec3(4.0, 15.5, 12.0)));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        helper.startSequence().thenExecuteAfter(8, () -> {
            int left = level.getEntitiesOfClass(Sonar.class, new AABB(helper.absolutePos(new BlockPos(4, 6, 4))).inflate(14.0)).size();
            helper.assertTrue(left == 1 && buoy.getHealth() == 1000.0F, "pulsos: " + left);
        }).thenWaitUntil(() -> helper.assertTrue(buoy.getHealth() < 1000.0F, "não chegou")).thenExecute(() -> {
            helper.assertTrue(Math.abs(1000.0F - buoy.getHealth() - 18.0F) < 0.1F, "feriu " + (1000.0F - buoy.getHealth()));
            one.discard();
            buoy.discard();
        }).thenSucceed();
    }

    /** O filhote tem a medida, a vida e o saque dele; quem o fere fica marcado, e a mãe vem de longe. */
    @GameTest(environment = GUEST, maxTicks = 300, skyAccess = true, padding = 24)
    public void seaMotherHearsTheCalf(GameTestHelper helper) {
        tank(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer diver = diver(helper, 12.0, 6.0, 12.0);
        Colossoteus mother = afloat(helper, "colossoteus", -4.0, 5.0, -4.0), calf = afloat(helper, "colossoteus", 12.0, 6.0, 9.0);
        calf.setBaby(true);
        helper.assertTrue(calf.getBbWidth() == 1.0F && calf.getMaxHealth() == 60.0F && mother.getBbWidth() == 6.0F, "medidas: " + calf.getBbWidth() + " " + calf.getMaxHealth());
        helper.assertTrue(loot(helper, calf, "colossoteus_calf", diver).equals(Set.of(SeaItems.RAW_FISH_MEAT, SeaItems.SEA_SCALE, SeaItems.SEA_TOOTH, SeaItems.SEA_PEARL)), "o saque do filhote");
        calf.hurtServer(level, level.damageSources().playerAttack(diver), 3.0F);
        helper.assertTrue(diver.hasEffect(SeaEffects.MOTHERS_CALL) && mother.getTarget() == diver && calf.getTarget() == null, "ninguém ouviu: " + mother.getTarget());
        Colossoteus copy = reloaded(helper, calf);
        helper.assertTrue(copy.isBaby() && copy.getMaxHealth() == 60.0F && copy.getBbWidth() == 1.0F, "a cópia cresceu");
        put(copy, Colossoteus.class, "childhood", 1);
        call(copy, "tickMind", level);
        helper.assertTrue(!copy.isBaby() && copy.getMaxHealth() == 600.0F && copy.getBbWidth() == 6.0F, "não cresceu");
        for (Creature one : List.of(mother, calf, copy)) one.discard();
        leave(diver);
        helper.succeed();
    }

    /** O salto põe o corpo na tona, segura-o lá até o fim, e o devolve ao fundo. */
    @GameTest(environment = CALM, maxTicks = 400, skyAccess = true, padding = 24)
    public void seaColossoteusBreaches(GameTestHelper helper) {
        tank(helper);
        Colossoteus one = afloat(helper, "colossoteus", 4.0, 3.0, 4.0);
        one.setPersistenceRequired();
        call(one, "leap");
        double top = helper.absolutePos(new BlockPos(0, 14, 0)).getY();
        helper.assertTrue(one.isBreaching() && Math.abs(one.getY() + 4.0 - top) < 0.3, "não foi para a tona: " + (one.getY() + 4.0 - top));
        double[] y = {one.getY()};
        helper.startSequence().thenExecuteAfter(60, () -> helper.assertTrue(one.isBreaching() && Math.abs(one.getY() - y[0]) < 0.1, "saiu do lugar")).thenWaitUntil(() -> helper.assertFalse(one.isBreaching(), "não acabou"))
                .thenExecute(() -> helper.assertTrue(one.getY() < y[0] - 5.0 && one.isInWater(), "não voltou para o fundo")).thenExecute(one::discard).thenSucceed();
    }

    /** O alfa sara e fortalece a matilha, e ela caça o que ele caça. */
    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaAlphaLeadsThePack(GameTestHelper helper) {
        tank(helper);
        AlphaReaverfish alpha = afloat(helper, "alpha_reaverfish", 4.0, 5.0, 4.0);
        Reaverfish one = afloat(helper, "reaverfish", 12.0, 5.0, 12.0);
        Mob buoy = buoy(helper, -6.0, 6.0, -6.0);
        alpha.setTarget(buoy);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.hasEffect(MobEffects.STRENGTH) && one.hasEffect(MobEffects.RESISTANCE) && one.getTarget() == buoy, "sem as bênçãos: " + one.getActiveEffects())).thenExecute(() -> {
            alpha.discard();
            one.discard();
            buoy.discard();
        }).thenSucceed();
    }

    /** O que estorva o leviatã se quebra onde o mundo deixa, e só o que é fraco. */
    @GameTest(environment = GRIEF, maxTicks = 200, skyAccess = true, padding = 24)
    public void seaLeviathanBreaksOnlyWeakThings(GameTestHelper helper) {
        tank(helper);
        Leviathan maja = afloat(helper, "gran_maja", 4.0, 5.0, 4.0);
        Mob buoy = buoy(helper, 4.0, 6.0, 17.0);
        BlockPos glass = helper.absolutePos(new BlockPos(7, 6, 4)), stone = glass.above();
        helper.getLevel().setBlock(glass, Blocks.GLASS.defaultBlockState(), 2);
        helper.getLevel().setBlock(stone, Blocks.STONE.defaultBlockState(), 2);
        maja.removeFreeWill();
        helper.startSequence().thenWaitUntil(() -> {
            maja.setTarget(buoy);
            maja.horizontalCollision = true;
            for (int i = 0; i < 8; i++) {
                maja.tickCount++;
                call(maja, "tickMind", helper.getLevel());
            }
            helper.assertTrue(!helper.getLevel().getBlockState(glass).is(Blocks.GLASS) && helper.getLevel().getBlockState(stone).is(Blocks.STONE), "vidro: " + helper.getLevel().getBlockState(glass));
        }).thenExecute(() -> {
            maja.discard();
            buoy.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os outros

    /** Fora d'água falta ar aos peixes; o dragão e o povo do mar aguentam. */
    @GameTest(environment = CALM, maxTicks = 900)
    public void seaFishNeedWater(GameTestHelper helper) {
        room(helper);
        List<Creature> fish = new ArrayList<>(), others = new ArrayList<>();
        for (String id : List.of("octus", "zapfin", "vertebrat", "sea_sludge")) fish.add(born(helper, id, 2.0 + fish.size() * 1.2, 2.0));
        others.add(born(helper, "mermorph", 5.5, 5.5));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(fish.stream().noneMatch(LivingEntity::isAlive), "aguentaram fora d'água: " + fish.stream().filter(LivingEntity::isAlive).toList()))
                .thenExecute(() -> helper.assertTrue(others.stream().allMatch(one -> one.isAlive() && one.getHealth() == one.getMaxHealth()), "o mermorfo secou")).thenSucceed();
    }

    /** O bathotrap suga quem nada por perto até a boca, e morde. */
    @GameTest(environment = CALM, maxTicks = 600)
    public void seaBathotrapPullsPrey(GameTestHelper helper) {
        pool(helper);
        Bathotrap trap = afloat(helper, "bathotrap", 2.0, 1.0, 2.0);
        Vec3 stand = trap.position();
        Creature prey = afloat(helper, "octus", 5.0, 3.0, 5.0);
        prey.setPersistenceRequired();
        prey.removeFreeWill();
        double[] far = {prey.distanceTo(trap)};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.distanceTo(trap) < far[0] - 1.5, "não a puxou: " + prey.distanceTo(trap))).thenWaitUntil(() -> helper.assertTrue(prey.getHealth() < prey.getMaxHealth(), "não a mordeu"))
                .thenExecute(() -> helper.assertTrue(trap.position().distanceTo(stand) < 0.2, "saiu do lugar")).thenSucceed();
    }

    /** Quem encosta na água-viva se queima e leva choque; ela pulsa e não fica parada no lugar. */
    @GameTest(environment = CALM, maxTicks = 600)
    public void seaCnidariaStings(GameTestHelper helper) {
        pool(helper);
        Cnidaria one = afloat(helper, "cnidaria", 4.0, 2.0, 4.0), other = afloat(helper, "cnidaria", 2.0, 2.0, 2.0);
        other.setNoAi(true);
        Mob buoy = buoy(helper, 2.0, 3.0, 2.0);
        buoy.setNoAi(true);
        call(other, "tickMind", helper.getLevel());
        other.tickCount = 10;
        call(other, "tickMind", helper.getLevel());
        helper.assertTrue(buoy.getHealth() == 998.0F && buoy.hasEffect(SeaEffects.ELECTRIC_SHOCK) && !one.hasEffect(SeaEffects.ELECTRIC_SHOCK), "a queimadura: " + buoy.getHealth());
        Vec3 from = one.position();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.position().distanceTo(from) > 0.6, "não saiu do lugar")).thenWaitUntil(() -> helper.assertTrue(buoy.getHealth() < 997.5F, "o choque não teve espasmo")).thenExecute(() -> {
            helper.assertTrue(one.isInWater(), "saiu da água");
            buoy.discard();
        }).thenSucceed();
    }

    /** O maka maka: enterrado, ergue-se para o que passa; ferido, larga o buraco; sossegado, enterra-se de novo e sara. */
    @GameTest(environment = CALM, maxTicks = 1500)
    public void seaMakaMakaHasThreeShapes(GameTestHelper helper) {
        pool(helper);
        ServerLevel level = helper.getLevel();
        MakaMaka maka = afloat(helper, "maka_maka", 4.0, 1.0, 4.0);
        maka.setPersistenceRequired();
        helper.assertTrue(maka.shape().toString().equals("BURIED") && maka.getBbHeight() < 0.4F, "não nasceu enterrado: " + maka.shape());
        Mob buoy = buoy(helper, 5.6, 1.0, 4.0);
        boolean[] on = {true};
        helper.onEachTick(() -> {
            if (on[0] && maka.getTarget() != buoy) maka.setTarget(buoy);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(maka.shape().toString().equals("STANDING") && maka.getBbHeight() > 2.0F, "não se ergueu"))
                .thenWaitUntil(() -> helper.assertTrue(buoy.getHealth() < 1000.0F, "não deu o bote")).thenExecute(() -> {
                    maka.damageCooldownTime = 0;
                    maka.hurtServer(level, level.damageSources().genericKill(), 25.0F);
                }).thenWaitUntil(() -> helper.assertTrue(maka.shape().toString().equals("SWIMMING") && maka.isAlive(), "não largou o buraco: " + maka.getHealth())).thenExecute(() -> {
                    MakaMaka copy = reloaded(helper, maka);
                    helper.assertTrue(copy.shape() == maka.shape(), "a cópia mudou de forma");
                    copy.discard();
                    on[0] = false;
                    buoy.discard();
                    maka.setTarget(null);
                }).thenWaitUntil(() -> helper.assertTrue(maka.shape().toString().equals("BURIED") && maka.getHealth() == maka.getMaxHealth(), "não se enterrou: " + maka.shape() + " " + maka.getHealth())).thenSucceed();
    }

    /** As duas que andam no fundo andam mesmo, sem boiar; a megastar fecha os braços em quem a toca, e a lesma foge dela. */
    @GameTest(environment = GUEST, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaFloorWalkersWalk(GameTestHelper helper) {
        tank(helper);
        SeaSludge slug = afloat(helper, "sea_sludge", 12.0, 1.0, 12.0);
        Megastar star = afloat(helper, "megastar", -4.0, 1.0, -4.0);
        slug.setPersistenceRequired();
        star.setPersistenceRequired();
        Vec3 one = slug.position(), two = star.position();
        double[] far = new double[3];
        ServerPlayer[] diver = {null};
        helper.onEachTick(() -> {
            far[0] = Math.max(far[0], slug.position().distanceTo(one));
            far[1] = Math.max(far[1], star.position().distanceTo(two));
            far[2] = Math.max(far[2], Math.max(slug.getY() - one.y, star.getY() - two.y));
            if (diver[0] == null) return;
            diver[0].doTick();
            // quem acabou de entrar no jogo é intocável por três segundos, e nesse tempo a megastar já andou
            if (star.tickCount % 40 == 0 && diver[0].getHealth() == 1000.0F) diver[0].snapTo(star.position(), 0.0F, 0.0F);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(far[0] > 2.0 && far[1] > 1.0, "andaram " + far[0] + " e " + far[1] + " " + star.getNavigation().getPath() + " " + star.position().subtract(two) + " " + star.tickCount + " " + net.minecraft.world.entity.ai.util.DefaultRandomPos.getPos(star, 10, 7) + " " + star.isInWater() + star.onGround())).thenExecute(() -> {
            helper.assertTrue(far[2] < 1.2, "boiaram " + far[2]);
            diver[0] = diver(helper, 0.0, 1.0, 0.0);
            diver[0].snapTo(star.position(), 0.0F, 0.0F);
            slug.snapTo(star.position().add(3.0, 0.0, 0.0), 0.0F, 0.0F);
        }).thenWaitUntil(() -> helper.assertTrue(diver[0].getHealth() < 1000.0F, "a megastar não fechou os braços: " + star.distanceTo(diver[0]) + " " + star.anim() + " " + star.getTarget() + " " + diver[0].isAlive() + " " + star.isAlive())).thenWaitUntil(() -> helper.assertTrue(slug.distanceTo(star) > 5.0F, "a lesma não fugiu: " + slug.distanceTo(star))).thenExecute(() -> {
            leave(diver[0]);
            slug.discard();
            star.discard();
        }).thenSucceed();
    }

    /** De dia o fantasma do mar se desfaz; o que alguém guardou, não. */
    @GameTest(environment = CALM, maxTicks = 1500)
    public void seaPhantomLeavesByDay(GameTestHelper helper) {
        pool(helper);
        SeaPhantom wild = afloat(helper, "sea_phantom", 2.5, 3.0, 2.5), kept = afloat(helper, "sea_phantom", 5.5, 3.0, 5.5);
        // o ajudante das provas marca todo mundo para ficar
        put(wild, Mob.class, "persistenceRequired", false);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(wild.isRemoved(), "ficou de dia")).thenExecuteAfter(60, () -> helper.assertFalse(kept.isRemoved(), "sumiu o que era para ficar")).thenSucceed();
    }

    /** O riffhead passeia sem sair da água nem ferir ninguém. */
    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void seaRiffheadGlides(GameTestHelper helper) {
        tank(helper);
        Riffhead one = afloat(helper, "riffhead", 4.0, 9.0, 4.0);
        one.setPersistenceRequired();
        Vec3 from = one.position();
        double top = helper.absolutePos(new BlockPos(0, 14, 0)).getY();
        double[] far = {0.0}, high = {0.0};
        helper.onEachTick(() -> {
            far[0] = Math.max(far[0], one.position().distanceTo(from));
            high[0] = Math.max(high[0], one.getY() + one.getBbHeight() - top);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(far[0] > 4.0, "não passeou: " + far[0])).thenExecute(() -> {
            helper.assertTrue(high[0] <= 0.5, "saiu da água " + high[0]);
            one.discard();
        }).thenSucceed();
    }

    /** Os quatro do balde: entram, saem com a mesma cor e não somem mais. */
    @GameTest(environment = CALM)
    public void seaSmallOnesFitInABucket(GameTestHelper helper) {
        pool(helper);
        Player player = player(helper, 5.5, 5.5);
        helper.assertTrue(SeaItems.BUCKETS.size() == 4, "baldes: " + SeaItems.BUCKETS.keySet());
        SeaItems.BUCKETS.forEach((id, item) -> {
            Creature one = still(helper, id, 3.0, 3.0);
            int color = one.kind().variants.size() - 1;
            one.setVariant(color);
            use(one, player, new ItemStack(Items.WATER_BUCKET));
            ItemStack bucket = player.getMainHandItem();
            helper.assertTrue(one.isRemoved() && bucket.is(item), id + " não entrou no balde: " + bucket);
            ((net.minecraft.world.item.MobBucketItem) item).checkExtraContent(player, helper.getLevel(), bucket, helper.absolutePos(new BlockPos(3, 2, 3)));
            List<BucketFish> all = near(helper, BucketFish.class);
            helper.assertTrue(all.size() == 1 && all.getFirst().fromBucket() && all.getFirst().getVariant() == color && !all.getFirst().removeWhenFarAway(1.0E6), id + " saiu outro: " + all);
            BucketFish copy = reloaded(helper, all.getFirst());
            helper.assertTrue(copy.fromBucket() && copy.getVariant() == color, id + " perdeu a marca");
            copy.discard();
            all.getFirst().discard();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        Creature star = still(helper, "megastar", 3.0, 3.0);
        use(star, player, new ItemStack(Items.WATER_BUCKET));
        helper.assertFalse(star.isRemoved(), "a megastar coube no balde");
        helper.succeed();
    }

    /** O capim-do-mar vira bola de slime, uma por digestão. */
    @GameTest(environment = CALM)
    public void seaSludgeTradesSlime(GameTestHelper helper) {
        Player player = player(helper, 1.5, 1.5);
        SeaSludge slug = still(helper, "sea_sludge", 4.0, 4.0);
        ItemStack grass = new ItemStack(Items.SEAGRASS, 5);
        use(slug, player, grass);
        use(slug, player, grass);
        helper.assertTrue(grass.getCount() == 4 && onGround(helper).equals(List.of(Items.SLIME_BALL)), "sobraram " + grass.getCount() + ", no chão " + onGround(helper));
        helper.succeed();
    }

    // ---------------------------------------------------------------- o dragão do oceano

    /** Os dez pedidos, na ordem: o errado não serve, o certo é pago, e depois do último ele é amigo e cuida de quem está na água. */
    @GameTest(environment = GUEST, maxTicks = 300, skyAccess = true, padding = 24)
    public void seaDragonAsksTenThings(GameTestHelper helper) {
        tank(helper);
        ServerPlayer diver = diver(helper, 7.0, 5.0, 4.0);
        OceanDragon dragon = afloat(helper, "ocean_dragon", 3.0, 5.0, 4.0);
        ItemStack junk = new ItemStack(Items.DIRT, 3);
        for (int i = 1; i <= OceanDragon.REQUESTS; i++) {
            dragon.animate(MowzAnim.NONE);
            use(dragon, diver, junk);
            helper.assertTrue(junk.getCount() == 3 && dragon.served() == i - 1, "aceitou terra no pedido " + i);
            dragon.animate(MowzAnim.NONE);
            var wanted = BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, net.mysticalcreatures.MysticalCreatures.id("dragon_request_" + i))).iterator();
            helper.assertTrue(wanted.hasNext(), "o pedido " + i + " não tem resposta");
            ItemStack gift = new ItemStack(wanted.next(), 2);
            diver.getInventory().clearContent();
            use(dragon, diver, gift);
            helper.assertTrue(dragon.served() == i && gift.getCount() == 1, "recusou o pedido " + i + ": " + gift);
            helper.assertTrue(diver.getInventory().getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty()).count() >= 2, "não pagou o pedido " + i);
        }
        helper.assertTrue(dragon.isFriend(diver), "não ficou amigo");
        OceanDragon copy = reloaded(helper, dragon);
        helper.assertTrue(copy.served() == 10 && copy.isFriend(diver), "a cópia esqueceu");
        copy.discard();
        dragon.setTarget(diver);
        helper.assertTrue(dragon.getTarget() == null, "atacaria o amigo");
        helper.onEachTick(diver::doTick);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(diver.hasEffect(MobEffects.CONDUIT_POWER), "a água não cuida dele")).thenExecute(() -> {
            dragon.discard();
            leave(diver);
        }).thenSucceed();
    }

    /** Ferido ele não quer conversa, e a flecha não o fere. */
    @GameTest(environment = CALM)
    public void seaDragonShrugsOffArrows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper, 1.5, 1.5);
        OceanDragon dragon = still(helper, "ocean_dragon", 4.0, 4.0);
        var arrow = helper.spawn(EntityTypes.ARROW, new Vec3(4.0, 6.0, 1.0));
        helper.assertFalse(dragon.hurtServer(level, level.damageSources().arrow(arrow, player), 10.0F), "a flecha o feriu");
        arrow.discard();
        helper.assertTrue(dragon.hurtServer(level, level.damageSources().generic(), 10.0F), "nada o fere");
        ItemStack fish = new ItemStack(Items.COD, 2);
        use(dragon, player, fish);
        helper.assertTrue(fish.getCount() == 2 && dragon.served() == 0 && dragon.anim() == MowzAnim.OCEANDRAGON_NO, "ferido, aceitou o peixe");
        helper.succeed();
    }

    // ---------------------------------------------------------------- o povo do mar

    /** Cada ofício quer uma coisa e entrega outra; o estoque acaba; e por um troféu ele abre o cofre. */
    @GameTest(environment = CALM)
    public void seaMermorphsTrade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper, 1.5, 1.5);
        Map<Mermorph.Job, Item> wants = Map.of(Mermorph.Job.FISHER, Items.COD, Mermorph.Job.FARMER, Items.PRISMARINE_CRYSTALS, Mermorph.Job.SMITH, Items.IRON_INGOT, Mermorph.Job.MASON, Items.PRISMARINE_SHARD, Mermorph.Job.COLLECTOR, SeaItems.SEA_PEARL, Mermorph.Job.HUNTER, SeaItems.SEA_TOOTH);
        for (Mermorph.Job job : Mermorph.Job.values()) {
            Mermorph one = still(helper, "mermorph", 4.0, 4.0);
            one.settle(Mermorph.Water.COLD, job);
            helper.assertTrue(one.job() == job && one.water() == Mermorph.Water.COLD, "é " + one.job());
            ItemStack junk = new ItemStack(Items.DIRT, 2), pay = new ItemStack(wants.get(job), 40);
            use(one, player, junk);
            helper.assertTrue(junk.getCount() == 2 && one.anim() == MowzAnim.MERMORPH_NO, job + " aceitou terra");
            int times = 0;
            Set<Item> got = new HashSet<>();
            for (int i = 0; i < 20; i++) {
                one.animate(MowzAnim.NONE);
                player.getInventory().clearContent();
                int before = pay.getCount();
                use(one, player, pay);
                if (pay.getCount() == before) continue;
                times++;
                call(one, "onAnim", level, MowzAnim.MERMORPH_TRADE, 22);
                for (ItemStack stack : player.getInventory().getNonEquipmentItems()) if (!stack.isEmpty() && stack != pay) got.add(stack.getItem());
            }
            helper.assertTrue(times == 16 && got.size() >= 3, job + " trocou " + times + " vezes: " + got);
            Mermorph copy = reloaded(helper, one);
            helper.assertTrue(copy.getVariant() == one.getVariant(), "a cópia mudou de ofício");
            copy.discard();
            one.discard();
        }
        Mermorph collector = still(helper, "mermorph", 4.0, 4.0);
        collector.settle(Mermorph.Water.WARM, Mermorph.Job.COLLECTOR);
        Set<Item> safe = Set.of(Items.HEART_OF_THE_SEA, Items.DIAMOND, Items.TRIDENT, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.ENCHANTED_BOOK, Items.EMERALD_BLOCK);
        ItemStack trophy = new ItemStack(SeaItems.COLOSSOTEUS_FOSSIL, 4);
        player.getInventory().clearContent();
        use(collector, player, trophy);
        call(collector, "onAnim", level, MowzAnim.MERMORPH_TRADE, 22);
        var given = player.getInventory().getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty() && stack != trophy).map(ItemStack::getItem).toList();
        helper.assertTrue(!given.isEmpty() && safe.containsAll(given), "pelo troféu deu " + given);
        helper.succeed();
    }

    /** Bater num deles, ou quebrar o que é deles, põe os de perto contra a pessoa; e com raiva ninguém troca. */
    @GameTest(environment = GUEST, maxTicks = 400, skyAccess = true, padding = 24)
    public void seaMermorphsHoldAGrudge(GameTestHelper helper) {
        tank(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer diver = diver(helper, 4.0, 6.0, 4.0);
        Mermorph one = afloat(helper, "mermorph", 8.0, 5.0, 8.0), other = afloat(helper, "mermorph", 0.0, 5.0, 8.0);
        for (Mermorph each : List.of(one, other)) {
            each.settle(Mermorph.Water.WARM, Mermorph.Job.FISHER);
            each.setHome(each.position());
        }
        BlockPos lamp = helper.absolutePos(new BlockPos(5, 6, 5)), dirt = helper.absolutePos(new BlockPos(3, 6, 5));
        level.setBlock(lamp, Blocks.SEA_LANTERN.defaultBlockState(), 2);
        level.setBlock(dirt, Blocks.DIRT.defaultBlockState(), 2);
        diver.gameMode.destroyBlock(dirt);
        helper.assertFalse(diver.hasEffect(SeaEffects.TIDE_WRATH), "a terra não era deles");
        diver.gameMode.destroyBlock(lamp);
        helper.assertTrue(diver.hasEffect(SeaEffects.TIDE_WRATH), "ninguém viu a lanterna quebrar");
        ItemStack fish = new ItemStack(Items.COD, 3);
        use(one, diver, fish);
        helper.assertTrue(fish.getCount() == 3, "trocou com raiva");
        diver.removeEffect(SeaEffects.TIDE_WRATH);
        one.hurtServer(level, level.damageSources().playerAttack(diver), 2.0F);
        helper.assertTrue(diver.hasEffect(SeaEffects.TIDE_WRATH), "bateu e nada");
        helper.onEachTick(diver::doTick);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.getTarget() == diver && other.getTarget() == diver && diver.getHealth() < 1000.0F, "atrás dele: " + one.getTarget() + " " + other.getTarget())).thenExecute(() -> {
            one.discard();
            other.discard();
            leave(diver);
        }).thenSucceed();
    }

    /** O Coração do Mar leva o aldeão para a água, com o ofício mais parecido, e o traz de volta. */
    @GameTest(environment = CALM)
    public void seaHeartTurnsVillagers(GameTestHelper helper) {
        Player player = player(helper, 1.5, 1.5);
        Villager farmer = helper.spawn(EntityTypes.VILLAGER, new Vec3(4.0, 1.0, 4.0));
        farmer.setVillagerData(farmer.getVillagerData().withProfession(helper.getLevel().registryAccess().getOrThrow(VillagerProfession.FARMER)));
        ItemStack heart = new ItemStack(Items.HEART_OF_THE_SEA, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, heart);
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, farmer, null);
        List<Mermorph> sea = near(helper, Mermorph.class);
        helper.assertTrue(farmer.isRemoved() && sea.size() == 1 && sea.getFirst().job() == Mermorph.Job.FARMER && heart.getCount() == 2, "virou " + sea);
        use(sea.getFirst(), player, heart);
        helper.assertTrue(sea.getFirst().isRemoved() && near(helper, Villager.class).size() == 1 && heart.getCount() == 1, "não voltou");
        helper.succeed();
    }

    // ---------------------------------------------------------------- itens e saques

    /** A presa do alfa cura quem fere com ela; a concha de eco mostra o mar em volta, só dentro d'água. */
    @GameTest(environment = GUEST, maxTicks = 100)
    public void seaItemsWork(GameTestHelper helper) {
        pool(helper);
        ServerPlayer diver = diver(helper, 3.0, 2.0, 3.0);
        Creature octus = still(helper, "octus", 5.0, 5.0);
        Mob cow = helper.spawn(EntityTypes.COW, new Vec3(5.0, 3.0, 3.0));
        cow.setNoAi(true);
        diver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SeaItems.ECHO_SHELL));
        SeaItems.ECHO_SHELL.use(helper.getLevel(), diver, InteractionHand.MAIN_HAND);
        helper.assertTrue(octus.hasEffect(MobEffects.GLOWING) && !cow.hasEffect(MobEffects.GLOWING) && diver.getCooldowns().isOnCooldown(diver.getMainHandItem()), "o eco não achou o octus");
        diver.setHealth(500.0F);
        ItemStack fang = new ItemStack(SeaItems.ALPHA_FANG);
        fang.getItem().postHurtEnemy(fang, cow, diver);
        helper.assertTrue(diver.getHealth() == 502.0F, "a presa deu " + (diver.getHealth() - 500.0F));
        leave(diver);
        helper.succeed();
    }

    /** O que cada um deixa ao morrer. */
    @GameTest(environment = CALM)
    public void seaLoot(GameTestHelper helper) {
        Player killer = player(helper, 1.5, 1.5);
        List<String> wrong = new ArrayList<>();
        Map<String, Set<Item>> want = Map.of("colossoteus", Set.of(SeaItems.COLOSSOTEUS_FOSSIL, SeaItems.SONAR_ORGAN, SeaItems.RAW_FISH_MEAT, SeaItems.SEA_SCALE, SeaItems.SEA_TOOTH, SeaItems.SEA_PEARL),
                "alpha_reaverfish", Set.of(SeaItems.ALPHA_FANG, SeaItems.ALPHA_REAVERFISH_SKULL, SeaItems.RAW_FISH_MEAT, SeaItems.SEA_SCALE, SeaItems.SEA_TOOTH, SeaItems.SEA_PEARL),
                "gran_maja", Set.of(SeaItems.BLACK_PEARL, SeaItems.RAW_FISH_MEAT, SeaItems.SEA_SCALE, SeaItems.SEA_TOOTH, SeaItems.SEA_PEARL), "reaverfish", Set.of(SeaItems.REAVER_FIN, SeaItems.SEA_TOOTH, SeaItems.RAW_FISH_MEAT, SeaItems.SEA_SCALE),
                "zapfin", Set.of(SeaItems.SEA_SCALE, SeaItems.IONIC_SCALE, SeaItems.RAW_FISH_MEAT, Items.BONE_MEAL), "cnidaria", Set.of(Items.SLIME_BALL, SeaItems.NATURAL_TOXIN), "octus", Set.of(Items.PRISMARINE_CRYSTALS), "sea_sludge", Set.of(Items.SLIME_BALL));
        want.forEach((id, items) -> {
            Creature mob = still(helper, id, 4.0, 4.0);
            Set<Item> got = loot(helper, mob, id, killer);
            if (!got.equals(items)) wrong.add(id + " deixou " + got);
            mob.discard();
        });
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    // ---------------------------------------------------------------- as moradas

    /** A morada posta de uma vez no fundo de um tanque: os baús cheios e debaixo d'água, e cada morador no lugar, sem sufocar. */
    private static void homeStands(GameTestHelper helper, BeastLair.Home home, int chests, List<String> owners) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        hold(helper);
        for (long seed = 1; seed <= 6; seed++) {
            for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) for (int y = -1; y <= 13; y++) level.setBlock(at.offset(x, y, z), (y == -1 ? Blocks.SAND : Math.max(Math.abs(x), Math.abs(z)) == 20 ? Blocks.SMOOTH_STONE : Blocks.WATER).defaultBlockState(), 2);
            Mermorph.Water water = Mermorph.Water.values()[(int) (seed % 3)];
            SeaHome piece = new SeaHome(home, at, at.getY(), seed, water);
            BoundingBox box = piece.getBoundingBox();
            piece.postProcess(level, null, null, level.getRandom(), box, null, at);
            int found = 0;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)) continue;
                found++;
                chest.unpackLootTable(null);
                helper.assertTrue(!chest.isEmpty() && level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER) && !level.getBlockState(pos.above()).isRedstoneConductor(level, pos.above()), "baú vazio, seco ou preso na semente " + seed);
                chest.clearContent();
            }
            List<Creature> who = level.getEntitiesOfClass(Creature.class, new AABB(at).inflate(22.0));
            helper.assertTrue(found == chests && who.stream().map(one -> one.kind().id).toList().equals(owners), "semente " + seed + ": baús " + found + ", moram lá " + who);
            Set<Mermorph.Job> jobs = new HashSet<>();
            for (Creature mob : who) {
                helper.assertTrue(level.noCollision(mob) && mob.isPersistenceRequired() && level.getFluidState(mob.blockPosition()).is(net.minecraft.tags.FluidTags.WATER), "nasceu dentro da parede ou no seco na semente " + seed);
                helper.assertTrue(mob.home().distanceTo(mob.position()) < 1.0, "sem lar");
                if (mob instanceof Mermorph mermorph) {
                    jobs.add(mermorph.job());
                    helper.assertTrue(mermorph.water() == water, "é de outra água");
                }
                mob.discard();
            }
            helper.assertTrue(home == BeastLair.Home.DRAGON_GROTTO || jobs.size() == 6, "ofícios: " + jobs);
        }
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) for (int y = -1; y <= 13; y++) level.setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        helper.succeed();
    }

    @GameTest(environment = HALL, maxTicks = 100, skyAccess = true, padding = 24)
    public void seaReefVillageStands(GameTestHelper helper) {
        homeStands(helper, BeastLair.Home.MERMORPH_REEF, 2, java.util.Collections.nCopies(6, "mermorph"));
    }

    @GameTest(environment = HALL, maxTicks = 100, skyAccess = true, padding = 24)
    public void seaDragonGrottoStands(GameTestHelper helper) {
        homeStands(helper, BeastLair.Home.DRAGON_GROTTO, 1, List.of("ocean_dragon"));
    }
}
