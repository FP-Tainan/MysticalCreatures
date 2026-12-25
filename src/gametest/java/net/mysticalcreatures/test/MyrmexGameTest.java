package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.MyrmexBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.*;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.MyrmexItems;
import net.mysticalcreatures.world.MyrmexNest;

/** A colônia dos myrmex do Ice and Fire (fatia 23): castas, ovos, confiança, trabalho, casamento e o formigueiro. */
public class MyrmexGameTest {
    private static final String CALM = "mysticalcreatures:ice", SKY = "mysticalcreatures:ice_sky", GUEST = "mysticalcreatures:ice_guest", DIG = "mysticalcreatures:ice_dig", HALL = "mysticalcreatures:ice_hall";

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

    /** Põe um valor num campo que é de uma classe de cima. */
    private static void put(Object target, Class<?> owner, String name, Object value) {
        try {
            var field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    // ---------------------------------------------------------------- os myrmex

    /** Uma colônia pelos pontos da planta: lugar, tipo, lugar, tipo... Todos saem do primeiro. */
    private static Hive hive(GameTestHelper helper, boolean jungle, Object... spots) {
        List<Nest.Node> nodes = new ArrayList<>();
        for (int i = 0; i < spots.length; i += 2) nodes.add(new Nest.Node(helper.absolutePos((BlockPos) spots[i]), i == 0 ? -1 : 0, (Nest.Spot) spots[i + 1]));
        return Hives.of(helper.getLevel()).found(new Nest(UUID.randomUUID(), jungle, nodes));
    }

    private static Hive hive(GameTestHelper helper) {
        return hive(helper, false, new BlockPos(3, 1, 3), Nest.Spot.QUEEN);
    }

    /** Um morador da colônia dada, ou de nenhuma: a prova ao lado também pode ter a dela. */
    private static <T extends Myrmex> T ant(GameTestHelper helper, String caste, double x, double z, Hive hive) {
        T ant = born(helper, "myrmex_" + caste, x, z);
        ant.setVariant(hive != null && hive.nest().jungle() ? Myrmex.JUNGLE : Myrmex.DESERT);
        ant.join(hive == null ? null : hive.id());
        return ant;
    }

    private static void over(GameTestHelper helper, Hive hive) {
        Hives.of(helper.getLevel()).end(hive.id());
    }

    /** Sem teto, para quem precisa do céu. */
    private static void yard(GameTestHelper helper) {
        room(helper);
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 7, z), Blocks.AIR);
    }

    /** Larva, pupa e adulta: cada fase com o seu tamanho, e as duas primeiras sem sair do lugar. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void myrmexGrowsInThreeStages(GameTestHelper helper) {
        room(helper);
        Hive hive = hive(helper, true, new BlockPos(3, 1, 3), Nest.Spot.QUEEN);
        MyrmexWorker worker = ant(helper, "worker", 2.5, 2.5, hive);
        float width = worker.getBbWidth();
        worker.setStage(Myrmex.Stage.LARVA);
        helper.assertTrue(Math.abs(worker.getBbWidth() - width / 2.0F) < 0.01F && worker.isBaby(), "a larva tem " + worker.getBbWidth());
        MyrmexWorker copy = reloaded(helper, worker);
        helper.assertTrue(copy.stage() == Myrmex.Stage.LARVA && hive.id().equals(copy.hiveId()) && copy.isJungle(), "voltou " + copy.stage() + " de " + copy.hiveId());
        copy.discard();
        Vec3 from = worker.position();
        put(worker, Myrmex.class, "grown", 11980);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(worker.stage() == Myrmex.Stage.PUPA, "ainda é larva")).thenExecute(() -> {
            helper.assertTrue(worker.position().distanceTo(from) < 0.1, "a larva andou");
            put(worker, Myrmex.class, "grown", 11998);
        }).thenWaitUntil(() -> helper.assertTrue(worker.isGrown(), "ainda é pupa")).thenExecute(() -> {
            helper.assertTrue(Math.abs(worker.getBbWidth() - width) < 0.01F, "a adulta tem " + worker.getBbWidth());
            over(helper, hive);
        }).thenSucceed();
    }

    /** Debaixo de um teto o ovo choca, e sai uma larva da mesma casta, raça e colônia. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void myrmexEggHatchesUnderARoof(GameTestHelper helper) {
        room(helper);
        Hive hive = hive(helper, true, new BlockPos(3, 1, 3), Nest.Spot.QUEEN);
        MyrmexEgg egg = MyrmexEgg.lay(helper.getLevel(), helper.absoluteVec(new Vec3(4.5, 1, 4.5)), MyrmexEgg.Caste.SENTINEL, true, hive.id(), null);
        set(egg, "age", MyrmexEgg.HATCHING - 3);
        helper.startSequence().thenWaitUntil(() -> {
            List<MyrmexSentinel> born = near(helper, MyrmexSentinel.class);
            helper.assertTrue(born.size() == 1 && egg.isRemoved(), "nasceram " + born.size());
            helper.assertTrue(born.getFirst().stage() == Myrmex.Stage.LARVA && born.getFirst().isJungle() && hive.id().equals(born.getFirst().hiveId()), "nasceu outra coisa");
        }).thenExecute(() -> over(helper, hive)).thenSucceed();
    }

    /** Ao ar livre ele espera; com um golpe volta a ser item, com a casta, e o item o põe de novo no chão. */
    @GameTest(environment = SKY, maxTicks = 1500, skyAccess = true)
    public void myrmexEggWaitsUnderTheSky(GameTestHelper helper) {
        yard(helper);
        Hive hive = hive(helper);
        Player player = player(helper, 2, 2);
        hive.regard(player, 40);
        MyrmexEgg egg = MyrmexEgg.lay(helper.getLevel(), helper.absoluteVec(new Vec3(4.5, 1, 4.5)), MyrmexEgg.Caste.ROYAL, false, hive.id(), null);
        set(egg, "age", MyrmexEgg.HATCHING - 3);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(egg.tickCount > 30, "ainda dorme")).thenExecute(() -> {
            helper.assertFalse(egg.isRemoved(), "chocou ao sol");
            egg.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
            List<ItemEntity> drops = near(helper, ItemEntity.class);
            helper.assertTrue(egg.isRemoved() && drops.size() == 1, "largou " + drops.size());
            ItemStack stack = drops.getFirst().getItem();
            helper.assertTrue(stack.is(MyrmexItems.EGGS.get(0)) && stack.get(MyrmexItems.CASTE) == MyrmexEgg.Caste.ROYAL.ordinal(), "largou " + stack);
            helper.assertTrue(hive.regard(player.getUUID()) == 35, "o roubo custou " + hive.regard(player.getUUID()));
            player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(helper.absoluteVec(new Vec3(3.5, 1, 3.5)), net.minecraft.core.Direction.UP, helper.absolutePos(new BlockPos(3, 0, 3)), false)));
            List<MyrmexEgg> laid = near(helper, MyrmexEgg.class);
            helper.assertTrue(laid.size() == 1 && laid.getFirst().caste() == MyrmexEgg.Caste.ROYAL && !laid.getFirst().isJungle(), "pôs " + laid.size());
            over(helper, hive);
        }).thenSucceed();
    }

    /** A colônia guarda o que cada um faz: odeia, tolera, negocia; e quem bate nela volta para trás. */
    @GameTest(environment = GUEST, maxTicks = 100)
    public void myrmexHiveKeepsCount(GameTestHelper helper) {
        room(helper);
        Hive hive = hive(helper);
        ServerPlayer player = guest(helper, 5, 5);
        MyrmexSoldier soldier = ant(helper, "soldier", 3.0, 3.0, hive);
        MyrmexWorker worker = ant(helper, "worker", 5.0, 2.5, hive);
        soldier.setNoAi(true);
        worker.setNoAi(true);
        hive.hears(worker.getUUID());
        hive.hears(soldier.getUUID());
        helper.assertTrue(hive.hates(player) && soldier.isEnemy(player), "não odeia quem nunca viu");
        hive.regard(player, 30);
        helper.assertFalse(soldier.isEnemy(player), "ainda odeia com " + hive.regard(player.getUUID()));
        use(soldier, player, ItemStack.EMPTY);
        helper.assertTrue(soldier.getTradingPlayer() == null, "negociou cedo demais");
        hive.regard(player, 30);
        use(soldier, player, ItemStack.EMPTY);
        helper.assertTrue(soldier.getTradingPlayer() == player && player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu, "não abriu a loja");
        soldier.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
        helper.assertTrue(hive.regard(player.getUUID()) == 55 && soldier.getTradingPlayer() == null, "depois do soco: " + hive.regard(player.getUUID()));
        worker.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1000.0F);
        helper.assertTrue(hive.regard(player.getUUID()) == 35, "depois da morte: " + hive.regard(player.getUUID()));
        leave(player);
        over(helper, hive);
        helper.succeed();
    }

    /** Cada casta com o seu golpe, e a ferroada com o veneno dela. */
    @GameTest(environment = CALM, maxTicks = 600)
    public void myrmexStrikes(GameTestHelper helper) {
        room(helper);
        record Blow(String caste, MowzAnim anim, float hurt, boolean venom) {}
        List<Blow> blows = List.of(new Blow("worker", MowzAnim.MYRMEX_BITE, 3.0F, false), new Blow("worker", MowzAnim.MYRMEX_STING, 3.0F, true), new Blow("soldier", MowzAnim.MYRMEX_BITE, 6.0F, false),
                new Blow("royal", MowzAnim.MYRMEX_STING, 12.0F, true), new Blow("queen", MowzAnim.MYRMEX_STING, 21.0F, true), new Blow("queen", MowzAnim.MYRMEX_BITE, 10.0F, false), new Blow("sentinel", MowzAnim.MYRMEX_STAB, 9.0F, true));
        Mob[] who = new Mob[2];
        float[] first = {0.0F};
        helper.onEachTick(() -> {
            if (who[1] != null && first[0] == 0.0F) first[0] = 30.0F - who[1].getHealth();
        });
        var sequence = helper.startSequence();
        for (Blow blow : blows) {
            sequence.thenExecute(() -> {
                Myrmex ant = ant(helper, blow.caste, 2.6, 3.5, null);
                Will.remove(ant);
                who[0] = ant;
                who[1] = dummy(helper, 5.0, 3.5);
                first[0] = 0.0F;
                face(ant, who[1]);
                ant.setTarget(who[1]);
                ant.animate(blow.anim);
            }).thenWaitUntil(() -> helper.assertTrue(first[0] > 0.0F, blow + " não acertou, a " + who[0].distanceTo(who[1]))).thenExecute(() -> {
                helper.assertTrue(Math.abs(first[0] - blow.hurt) < 0.01F, blow + " tirou " + first[0]);
                helper.assertTrue(who[1].hasEffect(MobEffects.POISON) == blow.venom, blow + ": veneno " + who[1].hasEffect(MobEffects.POISON));
                who[0].discard();
                who[1].discard();
                who[1] = null;
            });
        }
        sequence.thenSucceed();
    }

    /** A sentinela agarra, ergue e vai roendo; e o talho dela corta quatro vezes. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void myrmexSentinelGrabs(GameTestHelper helper) {
        room(helper);
        MyrmexSentinel sentinel = ant(helper, "sentinel", 2.5, 3.5, null);
        Will.remove(sentinel);
        Mob bear = dummy(helper, 4.8, 3.5);
        face(sentinel, bear);
        sentinel.setTarget(bear);
        sentinel.animate(MowzAnim.MYRMEX_SLASH);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(sentinel.tickCount > 24 && sentinel.idle(), "ainda corta")).thenExecute(() -> {
            helper.assertTrue(bear.getHealth() == 22.0F, "os quatro cortes deixaram " + bear.getHealth());
            bear.damageCooldownTime = 0;
            sentinel.animate(MowzAnim.MYRMEX_GRAB);
        }).thenWaitUntil(() -> helper.assertTrue(bear.getVehicle() == sentinel, "não agarrou")).thenExecute(() -> helper.assertTrue(bear.getHealth() == 18.0F, "o bote deixou " + bear.getHealth()))
                .thenWaitUntil(() -> helper.assertTrue(bear.getHealth() < 16.0F, "não roeu: " + bear.getHealth())).thenExecute(() -> {
                    helper.assertTrue(sentinel.position().distanceTo(bear.position()) < 2.5, "a presa está a " + sentinel.position().distanceTo(bear.position()));
                    helper.assertTrue(sentinel.getControllingPassenger() == null, "a presa manda nela");
                }).thenSucceed();
    }

    /** Quem fere uma briga com a colônia inteira, e só com ela. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void myrmexDefendsTheHive(GameTestHelper helper) {
        room(helper);
        Hive hive = hive(helper), rival = hive(helper, true, new BlockPos(5, 1, 5), Nest.Spot.QUEEN);
        MyrmexWorker worker = ant(helper, "worker", 2.0, 2.0, hive);
        worker.setNoAi(true);
        // dois seguidos: o jogo só pensa pelos de número par num tick e pelos de ímpar no outro
        MyrmexSoldier soldier = ant(helper, "soldier", 5.5, 2.0, hive), other = ant(helper, "soldier", 4.0, 1.8, hive), stranger = ant(helper, "soldier", 2.0, 5.5, rival);
        stranger.setNoAi(true);
        Mob zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(5.5, 1, 5.5));
        zombie.setNoAi(true);
        helper.assertTrue(soldier.isAlliedTo(worker) && !soldier.isAlliedTo(stranger) && !soldier.canAttack(worker) && soldier.canAttack(stranger), "trocou amigo por rival");
        worker.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 1.0F);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(soldier.getTarget() == zombie && other.getTarget() == zombie, "os soldados miram " + soldier.getTarget() + " e " + other.getTarget())).thenWaitUntil(() -> helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "não bateu"))
                .thenExecute(() -> {
                    helper.assertTrue(stranger.getTarget() != zombie, "o rival tomou as dores");
                    over(helper, hive);
                    over(helper, rival);
                }).thenSucceed();
    }

    /** A larva largada longe do berçário volta para ele na boca de uma operária. */
    @GameTest(environment = CALM, maxTicks = 800)
    public void myrmexWorkerCarriesTheYoung(GameTestHelper helper) {
        room(helper);
        Hive hive = hive(helper, false, new BlockPos(5, 1, 5), Nest.Spot.QUEEN, new BlockPos(1, 1, 1), Nest.Spot.NURSERY);
        MyrmexWorker worker = ant(helper, "worker", 4.0, 4.0, hive);
        MyrmexSoldier larva = ant(helper, "soldier", 6.3, 6.3, hive);
        larva.setStage(Myrmex.Stage.LARVA);
        Vec3 bed = helper.absoluteVec(new Vec3(1.5, 1, 1.5));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(larva.getVehicle() == worker, "ninguém a pegou"))
                .thenWaitUntil(() -> helper.assertTrue(larva.getVehicle() == null && larva.position().distanceTo(bed) < 4.5, "está a " + larva.position().distanceTo(bed) + " do berçário"))
                .thenExecuteAfter(60, () -> {
                    helper.assertTrue(larva.getVehicle() == null, "pegou de novo quem já estava no lugar");
                    over(helper, hive);
                }).thenSucceed();
    }

    /** O que está largado vai para o casulo; resina dada por um jogador é presente. */
    @GameTest(environment = GUEST, maxTicks = 1000)
    public void myrmexWorkerFillsTheLarder(GameTestHelper helper) {
        room(helper);
        Hive hive = hive(helper, false, new BlockPos(5, 1, 5), Nest.Spot.QUEEN, new BlockPos(1, 1, 1), Nest.Spot.FOOD);
        BlockPos larder = new BlockPos(1, 1, 2);
        helper.setBlock(larder, MyrmexBlocks.COCOON.get(0));
        ServerPlayer giver = guest(helper, 6, 2);
        hive.regard(giver, 30);
        MyrmexWorker worker = ant(helper, "worker", 4.0, 4.0, hive);
        ItemEntity gift = new ItemEntity(helper.getLevel(), helper.absoluteVec(new Vec3(6.4, 1, 6.4)).x, helper.absoluteVec(new Vec3(6.4, 1, 6.4)).y, helper.absoluteVec(new Vec3(6.4, 1, 6.4)).z, new ItemStack(MyrmexItems.RESIN.get(0), 3));
        gift.setThrower(giver);
        gift.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(gift);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(worker.getMainHandItem().is(MyrmexItems.RESIN.get(0)), "não pegou o presente")).thenExecute(() -> helper.assertTrue(hive.regard(giver.getUUID()) == 35, "o presente valeu " + hive.regard(giver.getUUID())))
                .thenWaitUntil(() -> {
                    helper.assertTrue(worker.getMainHandItem().isEmpty(), "ainda carrega");
                    helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(larder)) instanceof net.minecraft.world.Container cocoon && cocoon.countItem(MyrmexItems.RESIN.get(0)) == 3, "o casulo ficou sem a resina");
                }).thenExecute(() -> {
                    leave(giver);
                    over(helper, hive);
                }).thenSucceed();
    }

    /** Ela sobe a parede atrás do que está do outro lado, e desce quando desiste. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void myrmexLetsGoOfTheWall(GameTestHelper helper) {
        room(helper);
        MyrmexWorker worker = ant(helper, "worker", 3.5, 3.5, null);
        Will.remove(worker);
        Vec3 beyond = helper.absoluteVec(new Vec3(3.5, 1.0, 12.5));
        double floor = worker.getY();
        helper.startSequence().thenWaitUntil(() -> {
            if (worker.getNavigation().isDone() && worker.tickCount % 20 == 0) worker.getNavigation().moveTo(beyond.x, beyond.y, beyond.z, 1.0);
            helper.assertTrue(worker.getY() > floor + 3.0, "não sobe: " + (worker.getY() - floor));
        }).thenExecute(() -> worker.getNavigation().stop()).thenExecuteAfter(200, () ->
            helper.assertTrue(worker.getY() < floor + 0.1, "ficou na parede, a " + (worker.getY() - floor))
        ).thenSucceed();
    }

    /** Do lado de fora, de dia, ela corta as plantas e fica com o que elas dão. */
    @GameTest(environment = DIG, maxTicks = 4000, padding = 16)
    public void myrmexWorkerHarvests(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x <= 6; x++) for (int z : new int[] {1, 6}) helper.setBlock(new BlockPos(x, 1, z), Blocks.PUMPKIN);
        Hive hive = hive(helper, false, new BlockPos(3, -40, 3), Nest.Spot.QUEEN, new BlockPos(3, 1, 3), Nest.Spot.GATE);
        MyrmexWorker worker = ant(helper, "worker", 3.5, 3.5, hive);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(worker.getMainHandItem().is(Items.PUMPKIN), "não colheu: " + worker.getMainHandItem() + ", vê o céu: " + helper.getLevel().canSeeSky(worker.blockPosition()) + ", em " + helper.relativePos(worker.blockPosition()))).thenExecute(() -> {
            int left = 0;
            for (int x = 1; x <= 6; x++) for (int z : new int[] {1, 6}) if (helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.PUMPKIN)) left++;
            helper.assertTrue(left == 11, "sobraram " + left);
            worker.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 2.0F);
            helper.assertTrue(worker.getMainHandItem().isEmpty() && near(helper, ItemEntity.class).size() == 1, "não largou a carga");
            over(helper, hive);
        }).thenSucceed();
    }

    /** A rainha põe ovos da colônia dela, até quem ela obedece mandar parar com o cajado. */
    @GameTest(environment = GUEST, maxTicks = 300)
    public void myrmexQueenLaysAndObeys(GameTestHelper helper) {
        room(helper);
        Hive hive = hive(helper);
        ServerPlayer keeper = guest(helper, 6, 6);
        MyrmexQueen queen = ant(helper, "queen", 3.5, 3.5, hive);
        hive.regard(keeper, 60);
        set(queen, "laying", 2495);
        Runnable order = () -> {
            keeper.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MyrmexItems.STAFFS.get(0)));
            keeper.setShiftKeyDown(true);
            MyrmexItems.STAFFS.get(0).use(helper.getLevel(), keeper, InteractionHand.MAIN_HAND);
            keeper.setShiftKeyDown(false);
        };
        helper.startSequence().thenWaitUntil(() -> {
            List<MyrmexEgg> eggs = near(helper, MyrmexEgg.class);
            helper.assertTrue(eggs.size() == 1 && !eggs.getFirst().isJungle() && eggs.getFirst().caste() != MyrmexEgg.Caste.QUEEN, "ovos: " + eggs.size());
        }).thenExecute(() -> {
            order.run();
            helper.assertTrue(hive.breeds(), "obedeceu a quem não confia");
            hive.regard(keeper, 30);
            order.run();
            helper.assertFalse(hive.breeds() || !queen.isKeptBy(keeper), "não obedeceu");
            set(queen, "laying", 2495);
        }).thenExecuteAfter(40, () -> {
            helper.assertTrue(near(helper, MyrmexEgg.class).size() == 1, "continuou pondo");
            leave(keeper);
            over(helper, hive);
        }).thenSucceed();
    }

    /** Duas princesas que se encontram: uma vira rainha, sem colônia, e a outra segue a vida. */
    @GameTest(environment = SKY, maxTicks = 1500, skyAccess = true)
    public void myrmexRoyalsWed(GameTestHelper helper) {
        yard(helper);
        MyrmexRoyal one = ant(helper, "royal", 2.5, 2.5, null), other = ant(helper, "royal", 5.0, 5.0, null);
        for (MyrmexRoyal royal : List.of(one, other)) {
            call(royal, "setFlying", true);
            set(royal, "mate", royal == one ? other : one);
            set(royal, "wed", 1);
        }
        helper.startSequence().thenWaitUntil(() -> {
            List<MyrmexQueen> queens = near(helper, MyrmexQueen.class);
            helper.assertTrue(queens.size() == 1, "rainhas: " + queens.size() + ", voando " + one.isFlying() + " " + other.isFlying() + ", a " + one.distanceTo(other));
            helper.assertTrue(one.isRemoved() != other.isRemoved(), "sobraram as duas");
            MyrmexRoyal left = one.isRemoved() ? other : one;
            helper.assertFalse(left.isFlying(), "ainda voa");
        }).thenSucceed();
    }

    /** O enxame briga por quem o soltou, não o ataca, e se desfaz. */
    @GameTest(environment = GUEST, maxTicks = 300)
    public void myrmexSwarmFightsForItsMaster(GameTestHelper helper) {
        room(helper);
        ServerPlayer master = guest(helper, 3, 3);
        Mob zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(5.5, 1, 5.5));
        zombie.setNoAi(true);
        ItemStack stack = new ItemStack(MyrmexItems.SWARMS.get(1), 2);
        master.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.getItem().use(helper.getLevel(), master, InteractionHand.MAIN_HAND);
        List<MyrmexSwarmer> swarm = near(helper, MyrmexSwarmer.class);
        helper.assertTrue(swarm.size() == 5 && stack.getCount() == 1 && swarm.stream().allMatch(one -> one.isJungle() && one.isAlliedTo(master) && !one.canAttack(master)), "saíram " + swarm.size() + ", sobraram " + stack.getCount());
        master.setLastHurtMob(zombie);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(zombie.getHealth() < 14.0F, "o zumbi tem " + zombie.getHealth())).thenExecute(() -> swarm.forEach(one -> set(one, "age", 1799)))
                .thenWaitUntil(() -> helper.assertTrue(near(helper, MyrmexSwarmer.class).isEmpty(), "o enxame não se desfez")).thenExecute(() -> leave(master)).thenSucceed();
    }

    /** Toda casta tem o que trocar, sempre na resina da raça dela. */
    @GameTest(environment = CALM)
    public void myrmexTradesInItsOwnResin(GameTestHelper helper) {
        for (String caste : List.of("worker", "soldier", "sentinel", "royal", "queen")) {
            for (int breed = 0; breed < 2; breed++) {
                Myrmex ant = still(helper, "myrmex_" + caste, 3.5, 3.5);
                ant.setVariant(breed);
                Item own = MyrmexItems.RESIN.get(breed), foreign = MyrmexItems.RESIN.get(1 - breed);
                var offers = ant.getOffers();
                helper.assertTrue(offers.size() == (caste.equals("queen") ? 6 : 5), caste + " tem " + offers.size());
                for (var offer : offers) {
                    helper.assertTrue(!offer.getResult().isEmpty() && (offer.getCostA().is(own) || offer.getResult().is(own)), caste + ": " + offer.getCostA() + " por " + offer.getResult());
                    helper.assertFalse(offer.getCostA().is(foreign) || offer.getResult().is(foreign), caste + " cobra na resina da outra raça");
                }
                ant.discard();
            }
        }
        helper.succeed();
    }

    /** Os saques vêm na quitina e na resina de cada raça. */
    @GameTest(environment = CALM)
    public void myrmexDropsItsOwnBreed(GameTestHelper helper) {
        Player player = player(helper, 1, 1);
        for (int breed = 0; breed < 2; breed++) {
            for (String caste : List.of("worker", "soldier", "sentinel", "royal", "queen")) {
                Myrmex ant = still(helper, "myrmex_" + caste, 3.5, 3.5);
                Set<Item> loot = loot(helper, ant, "myrmex_" + caste + (breed == 0 ? "_desert" : "_jungle"), player);
                Set<Item> wanted = new HashSet<>(List.of(MyrmexItems.CHITIN.get(breed), MyrmexItems.RESIN.get(breed)));
                if (!caste.equals("royal")) wanted.add(MyrmexItems.STINGER);
                helper.assertTrue(loot.equals(wanted), caste + " largou " + loot);
                ant.discard();
            }
        }
        helper.succeed();
    }

    /** Sem ninguém por perto, a sentinela se enterra; quando a presa chega, sai de uma vez. */
    @GameTest(environment = SKY, maxTicks = 2500, skyAccess = true, padding = 24)
    public void myrmexSentinelLiesInWait(GameTestHelper helper) {
        yard(helper);
        Hive hive = hive(helper, false, new BlockPos(3, -40, 3), Nest.Spot.QUEEN, new BlockPos(3, 1, 3), Nest.Spot.GATE);
        MyrmexSentinel sentinel = ant(helper, "sentinel", 3.5, 3.5, hive);
        Mob[] prey = new Mob[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(sentinel.isHiding(), "não se enterrou, mirando " + sentinel.getTarget())).thenExecuteAfter(20, () -> {
            helper.assertTrue(sentinel.isHiding(), "saiu sozinha");
            prey[0] = dummy(helper, sentinel.getX() - helper.absoluteVec(Vec3.ZERO).x > 3.5 ? 1.8 : 5.8, 3.5);
        }).thenWaitUntil(() -> helper.assertTrue(!sentinel.isHiding() && prey[0] != null && prey[0].getHealth() < prey[0].getMaxHealth(), "não atacou")).thenExecute(() -> over(helper, hive)).thenSucceed();
    }

    /** A resina grudenta segura quem não é da casa; a bioluz só fica pendurada; o casulo guarda e larga o que tem. */
    @GameTest(environment = CALM, maxTicks = 60)
    public void myrmexBlocksWork(GameTestHelper helper) {
        BlockPos roof = new BlockPos(3, 5, 3), light = roof.below(), tip = light.below(), larder = new BlockPos(5, 1, 5);
        helper.setBlock(roof, MyrmexBlocks.RESIN.get(1));
        helper.setBlock(light, MyrmexBlocks.BIOLIGHT.get(1));
        helper.setBlock(tip, MyrmexBlocks.BIOLIGHT.get(1));
        helper.assertTrue(!helper.getBlockState(light).getValue(MyrmexBlocks.Biolight.TIP) && helper.getBlockState(tip).getValue(MyrmexBlocks.Biolight.TIP), "a ponta não é a de baixo");
        helper.setBlock(roof, Blocks.AIR);
        helper.assertTrue(helper.getBlockState(light).isAir() && helper.getBlockState(tip).isAir(), "ficou no ar");
        helper.setBlock(larder, MyrmexBlocks.COCOON.get(1));
        ((net.minecraft.world.Container) helper.getLevel().getBlockEntity(helper.absolutePos(larder))).setItem(4, new ItemStack(Items.DIAMOND, 3));
        helper.getLevel().destroyBlock(helper.absolutePos(larder), true);
        Set<Item> dropped = new HashSet<>();
        near(helper, ItemEntity.class).forEach(item -> dropped.add(item.getItem().getItem()));
        helper.assertTrue(dropped.contains(Items.DIAMOND) && dropped.contains(MyrmexBlocks.COCOON.get(1).asItem()), "largou " + dropped);
        helper.succeed();
    }

    // ---------------------------------------------------------------- o formigueiro

    /** Um bloco de arenito no alto, com o chão em {@code top}; vazio, desfaz o que foi feito. */
    private static void hill(GameTestHelper helper, int reach, int top, int deep, boolean clear) {
        BlockPos at = helper.absolutePos(new BlockPos(3, top, 3));
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-reach, -deep, -reach), at.offset(reach, clear ? 16 : -1, reach)))
            if (clear ? !helper.getLevel().getBlockState(pos).isAir() : true) helper.getLevel().setBlock(pos, (clear ? Blocks.AIR : Blocks.SANDSTONE).defaultBlockState(), 2 | 16 | 32);
        if (clear) for (Entity entity : helper.getLevel().getEntities((Entity) null, new net.minecraft.world.phys.AABB(at).inflate(reach + 20, deep + 20, reach + 20), entity -> entity instanceof Myrmex || entity instanceof MyrmexEgg || entity instanceof ItemEntity)) entity.discard();
    }

    private static void hold(GameTestHelper helper) {
        var center = net.minecraft.world.level.ChunkPos.containing(helper.absolutePos(new BlockPos(3, 1, 3)));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) helper.getLevel().setChunkForced(center.x() + x, center.z() + z, true);
    }

    /** Todo ponto da planta tem chão, altura para passar e caminho até o salão. */
    private static void walkable(GameTestHelper helper, Nest nest) {
        ServerLevel level = helper.getLevel();
        for (int i = 0; i < nest.nodes().size(); i++) {
            BlockPos pos = nest.nodes().get(i).pos();
            helper.assertTrue(level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty(), "o ponto " + i + " (" + nest.spot(i) + ") está tapado");
            helper.assertFalse(level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() && level.getBlockState(pos.below(2)).getCollisionShape(level, pos.below(2)).isEmpty(), "o ponto " + i + " (" + nest.spot(i) + ") não tem chão");
            int parent = nest.nodes().get(i).parent();
            helper.assertTrue(i == 0 ? parent == -1 : parent >= 0 && parent < i, "o ponto " + i + " sai de " + parent);
        }
    }

    /** A rainha sem casa cava a dela, desce, e as primeiras operárias acham a saída. */
    @GameTest(environment = DIG, maxTicks = 8000, skyAccess = true)
    public void myrmexQueenDigsHerNest(GameTestHelper helper) {
        hold(helper);
        int top = 90;
        hill(helper, 21, top, 17, false);
        MyrmexQueen queen = (MyrmexQueen) helper.spawn(Kind.byId("myrmex_queen").type(), new Vec3(3.5, top, 3.5), EntitySpawnReason.SPAWN_ITEM_USE);
        queen.join(null);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(queen.hive() != null && queen.hive().nest().rooms() == 4, "ainda não cavou: " + queen.position() + " " + queen.anim())).thenExecute(() -> {
            Nest nest = queen.hive().nest();
            walkable(helper, nest);
            helper.assertTrue(queen.position().distanceTo(nest.at(0)) < 3.0, "a rainha ficou a " + queen.position().distanceTo(nest.at(0)));
            helper.assertTrue(helper.getLevel().getBlockState(nest.nodes().getFirst().pos().below()).is(MyrmexBlocks.HOUSE), "o chão do salão não é de resina");
        }).thenWaitUntil(() -> {
            Nest nest = queen.hive().nest();
            List<MyrmexWorker> workers = helper.getLevel().getEntitiesOfClass(MyrmexWorker.class, queen.getBoundingBox().inflate(40.0), worker -> worker.isHiveMate(queen));
            helper.assertTrue(workers.size() == 3 && queen.hive().size() == 4, "operárias: " + workers.size() + ", moradores: " + queen.hive().size() + ", ticks vividos: " + workers.stream().map(worker -> worker.tickCount).toList());
            int gate = nest.nearest(Nest.Spot.GATE, queen.position());
            helper.assertTrue(workers.stream().anyMatch(worker -> worker.position().distanceTo(nest.at(gate)) < 6.0), "ninguém saiu; estão perto dos pontos " + workers.stream().map(worker -> nest.nearest(worker.position())).toList() + " e a boca é o " + gate);
        }).thenExecute(() -> {
            Hives.of(helper.getLevel()).end(queen.hiveId());
            hill(helper, 21, top, 17, true);
        }).thenSucceed();
    }

    /** O formigueiro grande da geração do mundo: salas, moradores, ovos e casulos com o que guardar. */
    @GameTest(environment = HALL, maxTicks = 400, skyAccess = true)
    public void myrmexNestIsWhole(GameTestHelper helper) {
        hold(helper);
        int top = 90, reach = 26;
        hill(helper, reach, top, 27, false);
        BlockPos at = helper.absolutePos(new BlockPos(3, top, 3));
        MyrmexNest piece = MyrmexNest.under(MyrmexNest.Size.BIG, at, true, 77L, (x, z) -> at.getY());
        BoundingBox all = new BoundingBox(at.getX() - reach, at.getY() - 40, at.getZ() - reach, at.getX() + reach, at.getY() + 20, at.getZ() + reach);
        piece.postProcess(helper.getLevel(), null, null, helper.getLevel().getRandom(), all, null, at);
        Nest nest = piece.nest();
        walkable(helper, nest);
        int cocoons = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-reach, -27, -reach), at.offset(reach, 0, reach))) if (helper.getLevel().getBlockEntity(pos) instanceof MyrmexBlocks.Larder larder) {
            cocoons++;
            larder.unpackLootTable(null);
            helper.assertTrue(!larder.isEmpty(), "casulo vazio em " + pos);
        }
        helper.assertTrue(cocoons >= 10, "casulos: " + cocoons);
        helper.startSequence().thenWaitUntil(() -> {
            java.util.Map<String, Integer> who = new java.util.TreeMap<>();
            for (Entity entity : helper.getLevel().getEntities((Entity) null, new net.minecraft.world.phys.AABB(at).inflate(40.0), entity -> entity instanceof Myrmex || entity instanceof MyrmexEgg))
                who.merge(entity instanceof Myrmex ant ? ant.kind().id + (ant.isGrown() ? "" : "*") : "egg", 1, Integer::sum);
            helper.assertTrue(who.toString().equals("{egg=4, myrmex_queen=1, myrmex_royal=2, myrmex_sentinel=2, myrmex_soldier=4, myrmex_soldier*=1, myrmex_worker=6, myrmex_worker*=1}"), "moram lá " + who);
            Hive hive = Hives.of(helper.getLevel()).get(nest.id());
            helper.assertTrue(hive != null && hive.nest().jungle() && hive.limit() == 30, "a colônia não nasceu com a rainha");
        }).thenExecute(() -> {
            over(helper, Hives.of(helper.getLevel()).get(nest.id()));
            hill(helper, reach, top, 27, true);
        }).thenSucceed();
    }
}
