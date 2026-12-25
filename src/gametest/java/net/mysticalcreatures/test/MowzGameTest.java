package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.MonasteryBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.*;
import net.mysticalcreatures.item.EarthItems;
import net.mysticalcreatures.item.MowzItems;
import net.mysticalcreatures.item.TribeItems;
import net.mysticalcreatures.item.WildItems;

/** As criaturas do Mowzie's Mobs (fatias 19 e 20): números, golpes, truques, itens e covis. */
public class MowzGameTest {
    private static final String CALM = "mysticalcreatures:mowz", DAY = "mysticalcreatures:mowz_day", NIGHT = "mysticalcreatures:mowz_night", GUEST = "mysticalcreatures:mowz_guest", ALONE = "mysticalcreatures:mowz_alone", CRANE = "mysticalcreatures:mowz_crane", NOVA = "mysticalcreatures:mowz_nova", BLESSING = "mysticalcreatures:mowz_blessing", MOON = "mysticalcreatures:mowz_moon", SUN = "mysticalcreatures:mowz_sun", TREE = "mysticalcreatures:mowz_tree", PACK = "mysticalcreatures:mowz_pack", PAWS = "mysticalcreatures:mowz_paws", MASTER = "mysticalcreatures:mowz_master", DUEL = "mysticalcreatures:mowz_duel", EARTH = "mysticalcreatures:mowz_earth", ROBE = "mysticalcreatures:mowz_robe", PLACES = "mysticalcreatures:mowz_places", STRUCTURES = "mysticalcreatures:structures";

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

    /** O mesmo, com a resposta. */
    private static Object got(Object target, String name, Object... args) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != args.length || method.isBridge()) continue;
                try {
                    method.setAccessible(true);
                    return method.invoke(target, args);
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

    private static void kill(GameTestHelper helper, LivingEntity mob, Player killer) {
        mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(killer), 1000.0F);
    }

    // ---------------------------------------------------------------- números

    @GameTest(environment = CALM)
    public void numbersMatchTheOriginal(GameTestHelper helper) {
        // vida, dano, velocidade, armadura, largura, altura
        Object[][] table = {{"ferrous_wroughtnaut", 40.0, 30.0, 0.7, 0.0, 2.5, 3.5}, {"frostmaw", 250.0, 10.0, 0.3, 0.0, 4.0, 4.0},
                {"umvuthana", 8.0, 3.0, 0.7, 0.0, 0.8, 1.8}, {"umvuthana_raptor", 10.0, 6.0, 0.7, 0.0, 0.9, 2.0}, {"umvuthana_crane", 8.0, 3.0, 0.7, 0.0, 0.9, 2.0}, {"umvuthi", 150.0, 2.0, 0.7, 0.0, 1.5, 3.2},
                {"foliaath", 10.0, 8.0, 0.0, 0.0, 0.5, 2.5}, {"grottol", 20.0, 0.0, 0.7, 0.0, 0.9, 1.2}, {"lantern", 4.0, 0.0, 0.2, 0.0, 1.0, 1.0},
                {"naga", 30.0, 4.0, 12.0, 0.0, 3.0, 1.0}, {"bluff", 45.0, 18.0, 0.23, 0.0, 0.6, 1.8}, {"sculptor", 140.0, 10.0, 0.0, 0.0, 1.0, 2.3}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            if (!(mob instanceof MowzieCreature)) wrong.add(row[0] + ": classe");
            double[] got = {mob.getAttributeBaseValue(Attributes.MAX_HEALTH), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ARMOR), mob.getBbWidth(), mob.getBbHeight()};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            near(helper, MowzieCreature.class).forEach(Entity::discard);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void lootMatchesTheOriginal(GameTestHelper helper) {
        Player killer = player(helper, 2, 2);
        Object[][] table = {{"ferrous_wroughtnaut", "ferrous_wroughtnaut", Set.of(MowzItems.WROUGHT_AXE, MowzItems.WROUGHT_HELMET)}, {"frostmaw", "frostmaw", Set.of(MowzItems.ICE_CRYSTAL)},
                {"umvuthana", "umvuthana_rage", Set.of(TribeItems.mask(Umvuthana.Mask.RAGE), Items.FEATHER)}, {"umvuthi", "umvuthi", Set.of(TribeItems.SOL_VISAGE, Items.FEATHER)}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            Set<Item> got = loot(helper, mob, (String) row[1], killer);
            if (!got.equals(row[2])) wrong.add(row[1] + ": " + got);
            near(helper, MowzieCreature.class).forEach(Entity::discard);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** O que cada uma lembra depois de gravada. */
    @GameTest(environment = CALM)
    public void savedStateComesBack(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Wroughtnaut naut = still(helper, "ferrous_wroughtnaut", 3.5, 3.5);
        call(naut, "mark", 1, true);
        if (!reloaded(helper, naut).isAwake()) wrong.add("forjonauta acordado");
        Frostmaw maw = still(helper, "frostmaw", 3.5, 3.5);
        maw.setCrystal(false);
        Frostmaw mawCopy = reloaded(helper, maw);
        if (mawCopy.hasCrystal() || mawCopy.isAwake()) wrong.add("congedíbula sem cristal");
        Umvuthana one = still(helper, "umvuthana", 3.5, 3.5);
        one.setMask(Umvuthana.Mask.MISERY);
        call(one, "mark", 1, true);
        Umvuthana oneCopy = reloaded(helper, one);
        if (oneCopy.mask() != Umvuthana.Mask.MISERY || oneCopy.role() != Umvuthana.Role.NATIVE || !oneCopy.isAwake()) wrong.add("umvuthana");
        Umvuthi chief = still(helper, "umvuthi", 3.5, 3.5);
        chief.setDirection(3);
        if (reloaded(helper, chief).direction() != 3) wrong.add("umvuthi");
        helper.assertTrue(wrong.isEmpty(), "não voltou: " + String.join("; ", wrong));
        helper.succeed();
    }

    // ---------------------------------------------------------------- o Forjonauta

    private static boolean hit(GameTestHelper helper, LivingEntity mob, Player player, double x, double z, float damage) {
        player.snapTo(helper.absoluteVec(new Vec3(x, 1, z)), 0.0F, 0.0F);
        mob.damageCooldownTime = 0;
        mob.setInvulnerableTime(0);
        return mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), damage);
    }

    /** Só sangra pelas costas, e só com o machado preso no chão. */
    @GameTest(environment = CALM, maxTicks = 80)
    public void wroughtnautBleedsOnlyFromBehind(GameTestHelper helper) {
        Wroughtnaut naut = puppet(helper, "ferrous_wroughtnaut", 4.0, 4.0);
        Player player = player(helper, 4, 7);
        face(naut, player);
        call(naut, "mark", 1, true);
        set(naut, "awake", true);
        helper.assertFalse(hit(helper, naut, player, 4, 1, 8.0F), "sangrou de pé");
        naut.setTarget(null);
        naut.animate(MowzAnim.NAUT_VERTICAL_ATTACK);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(naut.isVulnerable(), "o machado não ficou preso: " + naut.anim() + " " + naut.animTick());
            helper.assertFalse(hit(helper, naut, player, 4, 7, 8.0F), "sangrou pela frente");
            helper.assertFalse(hit(helper, naut, player, 7, 4, 8.0F), "sangrou pelo lado");
            helper.assertTrue(hit(helper, naut, player, 4, 1, 8.0F), "não sangrou pelas costas");
            helper.assertTrue(naut.getHealth() == 32.0F, "vida " + naut.getHealth());
            helper.assertFalse(naut.isVulnerable(), "continuou de costas abertas");
            helper.succeed();
        });
    }

    /** Dorme até alguém chegar; levanta, bate com 30 de dano, e volta a dormir sem ninguém. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void wroughtnautWakesFightsAndSleeps(GameTestHelper helper) {
        Wroughtnaut naut = born(helper, "ferrous_wroughtnaut", 3.0, 3.0);
        Mob golem = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(5.5, 1, 5.5));
        golem.setNoAi(true);
        helper.startSequence().thenExecuteAfter(5, () -> {
            helper.assertFalse(naut.isAwake(), "nasceu acordado");
            naut.setTarget(golem);
        }).thenWaitUntil(() -> {
            if (naut.getTarget() == null) naut.setTarget(golem);
            helper.assertTrue(naut.isAwake() && golem.getHealth() < 100.0F, "não bateu: " + naut.anim());
        }).thenExecute(() -> {
            golem.discard();
            naut.setTarget(null);
        }).thenWaitUntil(() -> helper.assertFalse(naut.isAwake(), "não voltou a dormir")).thenSucceed();
    }

    /** O pisão abre quatro anéis: fere, joga longe e levanta o chão. */
    @GameTest(environment = CALM, maxTicks = 140)
    public void wroughtnautStompRipples(GameTestHelper helper) {
        room(helper, Blocks.DIRT);
        Wroughtnaut naut = puppet(helper, "ferrous_wroughtnaut", 3.0, 3.0);
        Mob bear = helper.spawn(EntityTypes.POLAR_BEAR, new Vec3(5.5, 1, 5.5));
        bear.removeFreeWill();
        naut.animate(MowzAnim.NAUT_STOMP_ATTACK);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(!near(helper, PopBlock.class).isEmpty(), "o chão não saltou"))
                .thenWaitUntil(() -> helper.assertTrue(bear.getHealth() < 30.0F, "o pisão não feriu"))
                .thenWaitUntil(() -> helper.assertTrue(near(helper, PopBlock.class).isEmpty(), "os blocos não voltaram")).thenExecute(() -> helper.assertBlockPresent(Blocks.DIRT, new BlockPos(5, 0, 5))).thenSucceed();
    }

    /** O golpe largo pega 100 graus à frente; o de cima, só 40, com uma vez e meia a força. */
    @GameTest(environment = CALM, maxTicks = 60)
    public void wroughtnautAxeHasItsArcs(GameTestHelper helper) {
        Wroughtnaut naut = puppet(helper, "ferrous_wroughtnaut", 2.0, 4.0);
        Mob front = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(6.0, 1, 4.0)), side = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(4.4, 1, 1.2));
        front.setNoAi(true);
        side.setNoAi(true);
        face(naut, front);
        naut.animate(MowzAnim.NAUT_VERTICAL_ATTACK);
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(front.getHealth() == 55.0F, "o golpe de cima deixou " + front.getHealth());
            helper.assertTrue(side.getHealth() == 100.0F, "o golpe de cima pegou o lado");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- a Congedíbula

    /** Dorme e sara; flecha não fere, mas acorda; o fogo dói um quarto a mais e a queda não dói. */
    @GameTest(environment = CALM, maxTicks = 160)
    public void frostmawWakesWhenHurt(GameTestHelper helper) {
        Frostmaw maw = puppet(helper, "frostmaw", 4.0, 4.0);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(maw.isAwake(), "nasceu acordada");
            var arrow = EntityTypes.ARROW.create(level, EntitySpawnReason.TRIGGERED);
            helper.assertFalse(maw.hurtServer(level, level.damageSources().arrow(arrow, dummy(helper, 1.5, 1.5)), 9.0F), "a flecha feriu");
            helper.assertTrue(maw.isAwake() && maw.getHealth() == 250.0F && maw.anim() == MowzAnim.FROST_ACTIVATE, "a flecha não acordou: " + maw.anim());
            helper.assertFalse(maw.hurtServer(level, level.damageSources().fall(), 9.0F), "a queda feriu");
            maw.setInvulnerableTime(0);
            maw.damageCooldownTime = 0;
            maw.hurtServer(level, level.damageSources().inFire(), 8.0F);
            helper.assertTrue(maw.getHealth() == 240.0F, "o fogo deixou " + maw.getHealth());
        });
        helper.runAfterDelay(130, () -> {
            helper.assertTrue(maw.anim() != MowzAnim.FROST_ACTIVATE, "não terminou de levantar");
            helper.succeed();
        });
    }

    /** A patada pega 135 graus com 10 de dano; as duas mãos no chão, quatro vezes isso. */
    @GameTest(environment = CALM, maxTicks = 150)
    public void frostmawSwipesAndSlams(GameTestHelper helper) {
        Frostmaw maw = puppet(helper, "frostmaw", 2.5, 2.5);
        Mob golem = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(5.6, 1, 5.6));
        golem.setNoAi(true);
        face(maw, golem);
        call(maw, "mark", 1, true);
        maw.animate(MowzAnim.FROST_SWIPE);
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(golem.getHealth() == 90.0F, "a patada deixou " + golem.getHealth());
            face(maw, golem);
            maw.animate(MowzAnim.FROST_SLAM);
        });
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(golem.getHealth() == 50.0F, "as duas mãos deixaram " + golem.getHealth());
            helper.succeed();
        });
    }

    /** Cinco baforadas do sopro prendem a presa no gelo. */
    @GameTest(environment = CALM, maxTicks = 160)
    public void frostmawBreathFreezes(GameTestHelper helper) {
        // longe o bastante para ficar no cone que sai da boca, e não embaixo dela
        Frostmaw maw = puppet(helper, "frostmaw", 2.1, 2.1);
        Mob golem = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(6.2, 1, 6.2));
        golem.setNoAi(true);
        face(maw, golem);
        call(maw, "mark", 1, true);
        maw.setTarget(golem);
        maw.animate(MowzAnim.FROST_ICE_BREATH);
        helper.succeedWhen(() -> helper.assertTrue(golem.hasEffect(net.mysticalcreatures.entity.fangs.FangEffects.FROZEN) && golem.getHealth() < 100.0F, "não congelou: " + golem.getTicksFrozen()));
    }

    @GameTest(environment = CALM, maxTicks = 80)
    public void frostmawSpitsIce(GameTestHelper helper) {
        Frostmaw maw = puppet(helper, "frostmaw", 2.5, 2.5);
        Mob golem = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(6.2, 1, 6.2));
        golem.setNoAi(true);
        face(maw, golem);
        call(maw, "mark", 1, true);
        maw.setTarget(golem);
        maw.animate(MowzAnim.FROST_ICE_BALL);
        helper.succeedWhen(() -> helper.assertTrue(golem.getHealth() == 97.0F && golem.hasEffect(net.mysticalcreatures.entity.fangs.FangEffects.FROZEN), "a bola não pegou: " + golem.getHealth()));
    }

    /** Quem chega invisível pega o cristal da boca dela, e ela acorda. */
    @GameTest(environment = GUEST, maxTicks = 100)
    public void frostmawCrystalCanBeStolen(GameTestHelper helper) {
        Frostmaw maw = puppet(helper, "frostmaw", 3.0, 3.0);
        ServerPlayer thief = guest(helper, 6.5, 6.5);
        thief.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 200));
        helper.runAfterDelay(25, () -> {
            try {
                helper.assertFalse(maw.isAwake(), "acordou com o invisível longe");
                Vec3 mouth = (Vec3) got(maw, "ahead", 1.6, 1.8, 0.4);
                thief.snapTo(mouth, 0.0F, 0.0F);
                call(maw, "sleep", helper.getLevel(), null);
                helper.assertTrue(!maw.hasCrystal() && maw.isAwake() && maw.anim() == MowzAnim.FROST_ACTIVATE_NO_CRYSTAL, "não perdeu o cristal: " + maw.anim());
                helper.assertTrue(thief.getInventory().contains(new ItemStack(MowzItems.ICE_CRYSTAL)), "o cristal não foi para o ladrão");
            } finally {
                leave(thief);
            }
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- os itens dos dois

    @GameTest(environment = CALM, maxTicks = 140)
    public void wroughtAxeSweepsAndSlams(GameTestHelper helper) {
        room(helper, Blocks.DIRT);
        Player player = player(helper, 1.6, 1.6);
        ItemStack axe = new ItemStack(MowzItems.WROUGHT_AXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        axe.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> player.getAttribute(attribute).addOrUpdateTransientModifier(modifier));
        helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == 9.0 && Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - 0.9) < 1.0E-3, "dano " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        helper.assertFalse(axe.isDamageableItem(), "o machado quebra");
        Mob front = dummy(helper, 4.0, 4.0), far = helper.spawn(EntityTypes.POLAR_BEAR, new Vec3(6.0, 1, 6.0));
        far.removeFreeWill();
        face(player, front);
        AxeAttack.swing(helper.getLevel(), player, axe, false);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(Math.abs(front.getHealth() - 23.0F) < 0.01F, "o arco deixou " + front.getHealth());
            helper.assertTrue(far.getHealth() == 30.0F, "o arco foi longe demais");
            front.discard();
            AxeAttack.swing(helper.getLevel(), player, axe, true);
            helper.succeedWhen(() -> helper.assertTrue(far.getHealth() < 30.0F, "a onda de choque não chegou"));
        });
    }

    @GameTest(environment = CALM)
    public void iceCrystalSpendsAndRecharges(GameTestHelper helper) {
        Player player = player(helper, 2, 2);
        ItemStack crystal = new ItemStack(MowzItems.ICE_CRYSTAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, crystal);
        crystal.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.isUsingItem() && near(helper, IceBreath.class).size() == 1 && crystal.getDamageValue() == 5, "não soprou: " + crystal.getDamageValue());
        crystal.getItem().onUseTick(helper.getLevel(), player, crystal, 100);
        helper.assertTrue(crystal.getDamageValue() == 10, "gastou " + crystal.getDamageValue());
        crystal.setDamageValue(590);
        crystal.getItem().onUseTick(helper.getLevel(), player, crystal, 100);
        helper.assertFalse(player.isUsingItem(), "soprou sem carga");
        crystal.inventoryTick(helper.getLevel(), player, null);
        helper.assertTrue(crystal.getDamageValue() == 594, "não recarregou: " + crystal.getDamageValue());
        helper.succeed();
    }

    // ---------------------------------------------------------------- os covis

    @GameTest(environment = STRUCTURES, structure = "mysticalcreatures:mowz/wrought_chamber")
    public void wroughtChamberHoldsItsKnight(GameTestHelper helper) {
        List<Wroughtnaut> inside = near(helper, Wroughtnaut.class);
        helper.assertTrue(inside.size() == 1 && !inside.getFirst().removeWhenFarAway(1.0E6) && !inside.getFirst().isAwake(), "a câmara tem " + inside.size() + " forjonautas");
        helper.assertBlockPresent(Blocks.TORCH, torch(helper));
        inside.forEach(Entity::discard);
        helper.succeed();
    }

    private static BlockPos torch(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 18, 6, 18)) if (helper.getBlockState(pos).is(Blocks.TORCH)) return pos.immutable();
        return BlockPos.ZERO;
    }

    @GameTest(environment = STRUCTURES, structure = "mysticalcreatures:mowz/frostmaw_spawn")
    public void lairsAreRegistered(GameTestHelper helper) {
        helper.assertTrue(near(helper, Frostmaw.class).size() == 1, "a toca não tem a congedíbula");
        near(helper, Frostmaw.class).forEach(Entity::discard);
        ServerLevel level = helper.getLevel();
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var sets = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        Object[][] table = {{"frostmaw_spawn", "frostmaw_spawns", 25, 8, Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA}, {"wrought_chamber", "wrought_chambers", 15, 5, Biomes.PLAINS, Biomes.OCEAN}, {"umvuthana_grove", "umvuthana_groves", 25, 8, Biomes.SAVANNA, Biomes.PLAINS}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Structure lair = structures.getValue(MysticalCreatures.id((String) row[0]));
            StructureSet set = sets.getValue(MysticalCreatures.id((String) row[1]));
            if (lair == null || set == null || !(set.placement() instanceof RandomSpreadStructurePlacement spread) || spread.spacing() != (int) row[2] || spread.separation() != (int) row[3]) {
                wrong.add((String) row[0]);
                continue;
            }
            @SuppressWarnings("unchecked") ResourceKey<Biome> in = (ResourceKey<Biome>) row[4], out = (ResourceKey<Biome>) row[5];
            if (!lair.biomes().contains(biomes.getOrThrow(in)) || lair.biomes().contains(biomes.getOrThrow(out))) wrong.add(row[0] + ": biomas");
        }
        helper.assertTrue(wrong.isEmpty(), "covis errados: " + String.join("; ", wrong));
        helper.succeed();
    }

    // ---------------------------------------------------------------- a tribo do sol

    /** Todo golpe da tribo e do chefe tem a animação dele no arquivo do modelo. */
    @GameTest(environment = CALM)
    public void sunPeopleHaveEveryClip(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (String model : List.of("umvuthana", "umvuthi")) {
            try (var in = MysticalCreatures.class.getResourceAsStream("/assets/mysticalcreatures/models_entity/mowz_" + model + ".json")) {
                var clips = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("anims");
                List<String> names = new ArrayList<>(model.equals("umvuthi") ? List.of("idle", "blink", "mask_twitch", "death") : List.of("idle_neutral", "idle_aggressive", "walk_neutral", "walk_aggressive", "inactive", "tumble", "mask_twitch", "death",
                        "hurt_left_neutral", "hurt_right_neutral", "hurt_left_aggressive", "hurt_right_aggressive", "attack_slash_left", "attack_slash_right"));
                for (MowzAnim anim : MowzAnim.values()) {
                    if (anim.name().startsWith(model.equals("umvuthi") ? "CHIEF_" : "TRIBE_") && !anim.name().endsWith("_DIE") && anim != MowzAnim.TRIBE_HURT && anim != MowzAnim.TRIBE_ATTACK) names.add(anim.clip());
                }
                for (String name : names) if (!clips.has(name)) wrong.add(model + "." + name);
            } catch (java.io.IOException e) {
                wrong.add(model);
            }
        }
        helper.assertTrue(wrong.isEmpty(), "faltam animações: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Cai enrolado na máscara, abre-se no chão, vai até o alvo e o arranha. */
    // a hora do bote é sorteada; o prazo é longo para o sorteio não derrubar a prova
    @GameTest(environment = NIGHT, maxTicks = 1000)
    public void nativeUnfoldsAndClaws(GameTestHelper helper) {
        room(helper);
        Umvuthana one = born(helper, "umvuthana", 2.5, 2.5);
        Mob bear = dummy(helper, 5.0, 5.0);
        helper.assertFalse(one.isAwake(), "nasceu de pé");
        helper.assertTrue(!one.mask().elite(), "nativo com máscara de " + one.mask());
        helper.onEachTick(() -> {
            if (one.isAwake()) one.setTarget(bear);
        });
        helper.succeedWhen(() -> helper.assertTrue(one.isAwake() && bear.getHealth() < bear.getMaxHealth(), "não arranhou: " + one.anim() + " a " + one.distanceTo(bear) + " alvo " + one.getTarget() + " em " + one.position() + " indo " + one.getNavigation().getPath() + " " + one.getDeltaMovement()));
    }

    /** A Fúria apara tudo o que vem pela frente, e só isso. */
    @GameTest(environment = CALM)
    public void furyParriesTheFront(GameTestHelper helper) {
        Umvuthana raptor = still(helper, "umvuthana_raptor", 4.0, 4.0);
        near(helper, Umvuthana.class).stream().filter(one -> one != raptor).forEach(Entity::discard);
        call(raptor, "mark", 1, true);
        Player player = player(helper, 4, 7);
        face(raptor, player);
        helper.assertFalse(hit(helper, raptor, player, 4, 7, 4.0F), "não aparou");
        helper.assertTrue(raptor.anim() == MowzAnim.TRIBE_BLOCK && raptor.getTarget() == player, "não reagiu: " + raptor.anim());
        helper.assertTrue(hit(helper, raptor, player, 4, 1, 4.0F), "aparou pelas costas");
        helper.succeed();
    }

    /** O Falcão nasce com quatro ou cinco caçadores, que atacam o alvo dele e o perdem de vista quando ele morre. */
    @GameTest(environment = CALM, maxTicks = 120)
    public void raptorLeadsAPack(GameTestHelper helper) {
        room(helper);
        Umvuthana raptor = born(helper, "umvuthana_raptor", 4.0, 4.0);
        List<Umvuthana> pack = near(helper, Umvuthana.class).stream().filter(one -> one != raptor).toList();
        helper.assertTrue(pack.size() >= 4 && pack.size() <= 5, "bando de " + pack.size());
        helper.assertTrue(raptor.mask() == Umvuthana.Mask.FURY && pack.stream().allMatch(one -> one.role() == Umvuthana.Role.PACK && !one.mask().elite()), "máscaras trocadas");
        Mob bear = dummy(helper, 2.0, 2.0);
        bear.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        bear.setHealth(1000.0F);
        helper.onEachTick(() -> {
            if (raptor.isAlive()) raptor.setTarget(bear);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(pack.stream().allMatch(one -> one.getTarget() == bear), "o bando não foi junto");
            raptor.setHealth(0.5F);
            raptor.setPermanentlyInvulnerable(false);
            raptor.hurtServer(helper.getLevel(), helper.getLevel().damageSources().genericKill(), 1000.0F);
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(!raptor.isAlive() && pack.stream().allMatch(one -> got(one, "packSize").equals(-1)), "o bando não se desfez");
            helper.succeed();
        });
    }

    /** A Garça dá ao Umvuthi ferido a proteção do sol, que nenhum golpe passa. */
    @GameTest(environment = CRANE, maxTicks = 4000)
    public void craneShieldsTheChief(GameTestHelper helper) {
        room(helper);
        Umvuthi chief = still(helper, "umvuthi", 2.5, 2.5);
        chief.setHealth(100.0F);
        Umvuthana crane = born(helper, "umvuthana_crane", 5.5, 5.5);
        // ela pode se mudar para até 25 blocos dali, e lá o mundo de provas não anda sozinho
        net.minecraft.world.level.ChunkPos center = net.minecraft.world.level.ChunkPos.containing(chief.blockPosition());
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) helper.getLevel().setChunkForced(center.x() + x, center.z() + z, true);
        helper.succeedWhen(() -> {
            helper.assertTrue(chief.hasEffect(MowzEffects.SUNBLOCK), "sem proteção: " + crane.anim() + " " + crane.getTarget());
            float before = chief.getHealth();
            chief.damageCooldownTime = 0;
            helper.assertFalse(chief.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 20.0F) || chief.getHealth() < before, "o golpe passou");
        });
    }

    /** Para os outros a proteção do sol corta dois quintos do dano. */
    @GameTest(environment = CALM)
    public void sunblockSoftensBlows(GameTestHelper helper) {
        Mob bear = dummy(helper, 3.5, 3.5);
        bear.addEffect(new MobEffectInstance(MowzEffects.SUNBLOCK, 100));
        bear.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10.0F);
        helper.assertTrue(Math.abs(bear.getHealth() - 24.0F) < 0.01F, "vida " + bear.getHealth());
        helper.succeed();
    }

    /** Quando o Umvuthi cai, a tribo cai logo atrás. */
    @GameTest(environment = ALONE, maxTicks = 80)
    public void tribeFallsWithTheChief(GameTestHelper helper) {
        room(helper);
        Umvuthi chief = still(helper, "umvuthi", 2.5, 2.5);
        List<Umvuthana> tribe = List.of(puppet(helper, "umvuthana", 5.5, 5.5), puppet(helper, "umvuthana", 5.5, 3.0));
        tribe.forEach(one -> call(one, "mark", 1, true));
        chief.hurtServer(helper.getLevel(), helper.getLevel().damageSources().genericKill(), 1000.0F);
        helper.succeedWhen(() -> helper.assertTrue(!chief.isAlive() && tribe.stream().noneMatch(LivingEntity::isAlive), "ainda de pé"));
    }

    /** Com uma máscara no rosto passa por gente deles, até mexer no que não deve. */
    @GameTest(environment = GUEST)
    public void masksPassUntilYouMisbehave(GameTestHelper helper) {
        Umvuthana one = still(helper, "umvuthana", 3.5, 3.5);
        Umvuthi chief = still(helper, "umvuthi", 5.5, 5.5);
        Player player = player(helper, 2, 2);
        helper.assertTrue((boolean) got(one, "angryAt", player) && (boolean) got(chief, "angryAt", player), "deixou passar sem máscara");
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(TribeItems.mask(Umvuthana.Mask.BLISS)));
        helper.assertFalse((boolean) got(one, "angryAt", player) || (boolean) got(chief, "angryAt", player), "não reconheceu a máscara");
        Umvuthana.anger(player);
        helper.assertTrue((boolean) got(one, "angryAt", player) && (boolean) got(chief, "angryAt", player), "não se irritou");
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void masksGiveTheirGifts(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Umvuthana.Mask mask : Umvuthana.Mask.values()) {
            Player player = player(helper, 2, 2);
            ItemStack stack = new ItemStack(TribeItems.mask(mask));
            stack.getItem().inventoryTick(stack, helper.getLevel(), player, EquipmentSlot.MAINHAND);
            if (!player.getActiveEffects().isEmpty()) wrong.add(mask + ": na mão");
            stack.getItem().inventoryTick(stack, helper.getLevel(), player, EquipmentSlot.HEAD);
            if (!player.hasEffect(mask.gift)) wrong.add(mask + ": sem efeito");
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** Com a Máscara do Sol, a máscara da mão vira um seguidor; chamado de volta, ele devolve a máscara com o desgaste dos golpes que levou. */
    @GameTest(environment = GUEST, maxTicks = 160)
    public void solVisageCallsAndRecalls(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 3.5, 3.5);
        ItemStack mask = new ItemStack(TribeItems.mask(Umvuthana.Mask.RAGE));
        player.setItemInHand(InteractionHand.MAIN_HAND, mask);
        mask.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        // sem a Máscara do Sol, ela só vai para o rosto
        helper.assertTrue(near(helper, Umvuthana.class).isEmpty() && TribeItems.isMask(player.getItemBySlot(EquipmentSlot.HEAD)), "saiu sem a Máscara do Sol");
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(TribeItems.SOL_VISAGE));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TribeItems.mask(Umvuthana.Mask.RAGE)));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        List<Umvuthana> with = Umvuthana.followers(player);
        helper.assertTrue(with.size() == 1 && player.getMainHandItem().isEmpty(), "não saiu da máscara");
        Umvuthana one = with.getFirst();
        helper.assertTrue(one.mask() == Umvuthana.Mask.RAGE && one.getMaxHealth() == 20.0F && one.getAttributeValue(Attributes.ATTACK_DAMAGE) == 7.0, "seguidor errado");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.isAwake() && one.idle(), "não se abriu"))
                .thenExecute(() -> {
                    one.setHealth(10.0F);
                    use(one, player, ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> helper.assertTrue(one.isRemoved(), "não voltou"))
                .thenExecute(() -> {
                    // cai do lado do dono, que já pode ter apanhado
                    ItemStack back = near(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> stack.is(TribeItems.mask(Umvuthana.Mask.RAGE))).findFirst()
                            .orElseGet(() -> player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(TribeItems.mask(Umvuthana.Mask.RAGE))).findFirst().orElse(ItemStack.EMPTY));
                    helper.assertTrue(!back.isEmpty() && Math.abs(back.getDamageValue() - back.getMaxDamage() / 2.0) <= 1.0, "máscara " + back + " gasta em " + back.getDamageValue());
                    leave(player);
                }).thenSucceed();
    }

    /** Eles trocam com quem usa máscara. */
    @GameTest(environment = GUEST, maxTicks = 60)
    public void nativesTradeWithTheMasked(GameTestHelper helper) {
        Umvuthana one = puppet(helper, "umvuthana", 3.5, 3.5);
        call(one, "mark", 1, true);
        ServerPlayer player = guest(helper, 2, 2);
        helper.runAfterDelay(10, () -> {
            one.setTarget(null);
            use(one, player, ItemStack.EMPTY);
            helper.assertFalse(player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu, "trocou sem máscara");
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(TribeItems.mask(Umvuthana.Mask.BLISS)));
            use(one, player, ItemStack.EMPTY);
            helper.assertTrue(player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu && one.getOffers().size() == 1, "não abriu a troca");
            player.closeContainer();
            leave(player);
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- o Umvuthi

    /** O raio cai depois do aviso, queima quem está embaixo e poupa o povo do sol. */
    @GameTest(environment = CALM, maxTicks = 80, skyAccess = true)
    public void sunstrikeSparesTheTribe(GameTestHelper helper) {
        Umvuthi chief = still(helper, "umvuthi", 6.5, 6.5);
        Mob bear = dummy(helper, 2.5, 2.5);
        Umvuthana one = still(helper, "umvuthana", 3.5, 2.5);
        Sunstrike.call(helper.getLevel(), chief, helper.absolutePos(new BlockPos(2, 0, 2)));
        helper.runAfterDelay(25, () -> helper.assertTrue(bear.getHealth() == bear.getMaxHealth(), "caiu cedo"));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(bear.getHealth() < bear.getMaxHealth() && bear.isOnFire(), "não queimou: " + bear.getHealth());
            helper.assertTrue(one.getHealth() == one.getMaxHealth(), "queimou a tribo");
            near(helper, Sunstrike.class).forEach(Entity::discard);
            helper.succeed();
        });
    }

    @GameTest(environment = CALM, maxTicks = 60)
    public void flareThrowsEveryoneBack(GameTestHelper helper) {
        room(helper);
        Umvuthi chief = still(helper, "umvuthi", 2.5, 2.5);
        Mob bear = dummy(helper, 4.5, 2.5);
        chief.animate(MowzAnim.CHIEF_FLARE);
        helper.succeedWhen(() -> helper.assertTrue(bear.getHealth() < bear.getMaxHealth() && bear.getDeltaMovement().x > 0.5, "não empurrou: " + bear.getHealth() + " " + bear.getDeltaMovement()));
    }

    /** A barriga solta três nativos, um de cada vez. */
    @GameTest(environment = CALM, maxTicks = 120)
    public void chiefSpitsThreeNatives(GameTestHelper helper) {
        room(helper);
        Umvuthi chief = still(helper, "umvuthi", 3.5, 2.0);
        chief.setDirection(1);
        call(chief, "spit", false);
        helper.runAfterDelay(20, () -> helper.assertTrue(near(helper, Umvuthana.class).size() == 1, "saíram " + near(helper, Umvuthana.class).size()));
        helper.runAfterDelay(80, () -> {
            List<Umvuthana> tribe = near(helper, Umvuthana.class);
            helper.assertTrue(tribe.size() == 3 && tribe.stream().allMatch(one -> one.role() == Umvuthana.Role.NATIVE && one.hasHome()), "saíram " + tribe.size());
            helper.succeed();
        });
    }

    @GameTest(environment = CALM, maxTicks = 100)
    public void solarBeamBurnsAhead(GameTestHelper helper) {
        room(helper);
        Umvuthi chief = still(helper, "umvuthi", 2.0, 3.5);
        Mob bear = dummy(helper, 6.0, 3.5), aside = dummy(helper, 2.0, 6.0);
        chief.setDirection(4);
        chief.setTarget(bear);
        face(chief, bear);
        SolarBeam.shoot(helper.getLevel(), chief);
        helper.runAfterDelay(15, () -> helper.assertTrue(bear.getHealth() == bear.getMaxHealth(), "queimou cedo"));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(bear.getHealth() < bear.getMaxHealth(), "não queimou");
            helper.assertTrue(aside.getHealth() == aside.getMaxHealth(), "queimou de lado");
            near(helper, SolarBeam.class).forEach(Entity::discard);
            helper.succeed();
        });
    }

    @GameTest(environment = NOVA, maxTicks = 120)
    public void supernovaPullsAndBlasts(GameTestHelper helper) {
        room(helper);
        Umvuthi chief = still(helper, "umvuthi", 2.0, 2.0);
        Mob bear = dummy(helper, 5.0, 5.0);
        chief.animate(MowzAnim.CHIEF_SUPERNOVA);
        helper.runAfterDelay(40, () -> helper.assertTrue(bear.getHealth() == bear.getMaxHealth(), "explodiu cedo"));
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(bear.getHealth() < bear.getMaxHealth(), "não explodiu");
            helper.assertTrue(chief.getHealth() == chief.getMaxHealth(), "feriu o próprio Umvuthi");
            near(helper, SuperNova.class).forEach(Entity::discard);
            helper.succeed();
        });
    }

    /** Sete blocos de ouro, uma vez só: depois ele renova de graça. */
    @GameTest(environment = GUEST, maxTicks = 140)
    public void goldBuysTheBlessing(GameTestHelper helper) {
        Umvuthi chief = still(helper, "umvuthi", 4.0, 4.0);
        ServerPlayer player = guest(helper, 2, 2);
        use(chief, player, new ItemStack(Items.GOLD_BLOCK, 10));
        helper.assertFalse(player.hasEffect(MowzEffects.SUNS_BLESSING), "abençoou quem não usa máscara");
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(TribeItems.mask(Umvuthana.Mask.BLISS)));
        use(chief, player, new ItemStack(Items.GOLD_BLOCK, 6));
        helper.assertTrue(!player.hasEffect(MowzEffects.SUNS_BLESSING) && player.getMainHandItem().getCount() == 6, "aceitou seis");
        use(chief, player, new ItemStack(Items.GOLD_BLOCK, 10));
        helper.assertTrue(player.hasEffect(MowzEffects.SUNS_BLESSING) && player.getMainHandItem().getCount() == 3 && chief.anim() == MowzAnim.CHIEF_BLESS, "não abençoou");
        player.removeEffect(MowzEffects.SUNS_BLESSING);
        helper.runAfterDelay(100, () -> {
            use(chief, player, ItemStack.EMPTY);
            helper.assertTrue(player.hasEffect(MowzEffects.SUNS_BLESSING), "não renovou de graça");
            leave(player);
            helper.succeed();
        });
    }

    /** Os poderes na mão de quem os recebeu: cada golpe grande gasta o tempo dele. */
    @GameTest(environment = BLESSING, maxTicks = 260, skyAccess = true)
    public void blessingCastsTheSun(GameTestHelper helper) {
        ServerPlayer player = guest(helper, 3.5, 3.5);
        player.snapTo(player.getX(), player.getY(), player.getZ(), 0.0F, 60.0F);
        helper.assertFalse(SunPower.cast(player, SunPower.Move.STRIKE), "golpeou sem o poder");
        SunPower.bless(player, SunPower.HOUR);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.assertFalse(SunPower.cast(player, SunPower.Move.STRIKE), "golpeou de mão cheia");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(SunPower.cast(player, SunPower.Move.STRIKE) && near(helper, Sunstrike.class).size() == 1, "sem raio do céu");
        helper.assertFalse(SunPower.cast(player, SunPower.Move.FLARE), "dois golpes de uma vez");
        helper.runAfterDelay(20, () -> helper.assertTrue(SunPower.cast(player, SunPower.Move.BEAM) && near(helper, SolarBeam.class).size() == 1, "sem raio solar"));
        helper.runAfterDelay(110, () -> {
            int left = player.getEffect(MowzEffects.SUNS_BLESSING).getDuration();
            helper.assertTrue(left > 54 * SunPower.MINUTE && left <= 55 * SunPower.MINUTE, "sobraram " + left);
            // o clarão vira supernova quando o outro clique vem logo depois
            helper.assertTrue(SunPower.cast(player, SunPower.Move.FLARE) && SunPower.cast(player, SunPower.Move.NOVA), "sem supernova");
        });
        helper.runAfterDelay(165, () -> {
            helper.assertTrue(near(helper, SuperNova.class).size() == 1 && !player.hasEffect(MowzEffects.SUNS_BLESSING), "a supernova não gastou o poder");
            near(helper, Sunstrike.class).forEach(Entity::discard);
            near(helper, SuperNova.class).forEach(Entity::discard);
            leave(player);
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- o bosque

    /** Um bosque inteiro no mundo plano, longe das outras provas: as peças certas, sem se encostar, e quem mora nele. */
    @GameTest(environment = STRUCTURES, maxTicks = 4000)
    public void groveHoldsTheTribe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var generator = level.getChunkSource().getGenerator();
        var noise = level.getChunkSource().randomState();
        var grove = new net.mysticalcreatures.world.UmvuthanaGrove(new Structure.StructureSettings(net.minecraft.core.HolderSet.empty()), -64, 320);
        List<String> wrong = new ArrayList<>();
        net.minecraft.world.level.levelgen.structure.StructureStart start = null;
        for (int i = 0; i < 12; i++) {
            var chunk = new net.minecraft.world.level.ChunkPos(400 + i * 8, 400);
            start = grove.generate(net.minecraft.core.Holder.direct(grove), level.dimension(), level.registryAccess(), generator, generator.getBiomeSource(), noise.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED), noise,
                    level.getStructureTemplateManager(), 1234L + i, chunk, level, biome -> true);
            var count = new java.util.HashMap<String, Integer>();
            start.getPieces().forEach(piece -> count.merge(((net.mysticalcreatures.world.UmvuthanaGrove.Piece) piece).shape().replaceAll("_.*", ""), 1, Integer::sum));
            int houses = (int) start.getPieces().stream().filter(piece -> ((net.mysticalcreatures.world.UmvuthanaGrove.Piece) piece).shape().matches("platform_[12]")).count();
            if (count.getOrDefault("throne", 0) != 1 || houses < 1 || houses > 3 || count.getOrDefault("tree", 0) < 1 || count.getOrDefault("spike", 0) < 3) wrong.add(i + ": " + count);
        }
        helper.assertTrue(wrong.isEmpty(), "bosques errados: " + String.join("; ", wrong));
        BoundingBox box = start.getBoundingBox();
        AABB all = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).inflate(16.0);
        List<net.minecraft.world.level.ChunkPos> chunks = net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(box.minX() >> 4, box.minZ() >> 4), new net.minecraft.world.level.ChunkPos(box.maxX() >> 4, box.maxZ() >> 4)).toList();
        chunks.forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), true));
        var grown = start;
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(chunks.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking), "o mundo ainda carrega")).thenExecute(() -> {
            // o mundo das provas fica de uma vez para a outra
            level.getEntitiesOfClass(Entity.class, all, other -> !(other instanceof Player)).forEach(Entity::discard);
            for (var chunk : chunks) grown.placeInChunk(level, level.structureManager(), generator, level.getRandom(), new BoundingBox(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY() + 1, chunk.getMaxBlockZ()), chunk);
        }).thenIdle(5).thenExecute(() -> {
            List<Umvuthi> chiefs = level.getEntitiesOfClass(Umvuthi.class, all);
            List<Umvuthana> tribe = level.getEntitiesOfClass(Umvuthana.class, all);
            int masks = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, all, frame -> TribeItems.isMask(frame.getItem())).size(), marks = 0;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) if (level.getBlockState(pos).is(Blocks.STRUCTURE_BLOCK)) marks++;
            level.getEntitiesOfClass(Entity.class, all, other -> !(other instanceof Player)).forEach(Entity::discard);
            chunks.forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), false));
            helper.assertTrue(chiefs.size() == 1 && tribe.size() >= 5 && tribe.size() <= 9 && marks == 0, "umvuthis " + chiefs.size() + ", tribo " + tribe.size() + ", máscaras " + masks + ", marcas " + marks + ", dificuldade " + level.getDifficulty() + ", ouro " + BlockPos.betweenClosedStream(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).filter(pos -> level.getBlockState(pos).is(Blocks.GOLD_BLOCK)).count() + " em " + box);
            Umvuthi chief = chiefs.getFirst();
            // a fogueira fica na frente do trono, para onde ele olha
            Vec3 way = Vec3.atCenterOf(chief.getHomePosition()).subtract(chief.position()).multiply(1.0, 0.0, 1.0).normalize();
            helper.assertTrue(Vec3.directionFromRotation(0.0F, chief.getYRot()).dot(way) > 0.95, "de costas para a fogueira");
            helper.assertTrue(tribe.stream().allMatch(one -> one.hasHome() && one.requiresCustomPersistence()), "nativos soltos");
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os bichos soltos

    /** Recolhida nada a fere; com alguém perto ela se ergue, morde e se cura do que matou. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void foliaathRisesAndBites(GameTestHelper helper) {
        room(helper, Blocks.GRASS_BLOCK);
        Foliaath plant = born(helper, "foliaath", 3.5, 3.5);
        Mob bear = dummy(helper, 3.5, 5.5);
        Player player = player(helper, 5, 2);
        helper.assertFalse(hit(helper, plant, player, 5, 2, 5.0F), "ferida ainda no chão");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(plant.isAwake(), "não se ergueu"))
                .thenWaitUntil(() -> helper.assertTrue(bear.getHealth() <= 22.0F, "não mordeu: " + plant.anim() + " " + bear.getHealth()))
                .thenExecute(() -> {
                    helper.assertTrue(hit(helper, plant, player, 5, 2, 5.0F), "de pé ela sangra");
                    helper.assertTrue(plant.position().distanceTo(helper.absoluteVec(new Vec3(3.5, 1, 3.5))) < 0.05, "saiu do lugar");
                    bear.setHealth(1.0F);
                })
                .thenWaitUntil(() -> helper.assertTrue(plant.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), "não se curou da presa"))
                .thenWaitUntil(() -> helper.assertFalse(plant.isAwake(), "não se recolheu")).thenSucceed();
    }

    /** A semente só pega na terra; o broto pede carne, come uma e no fim vira adulto. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void sproutEatsMeatAndGrowsUp(GameTestHelper helper) {
        room(helper, Blocks.GRASS_BLOCK);
        helper.setBlock(new BlockPos(5, 0, 5), Blocks.STONE);
        Player player = player(helper, 2, 2);
        ItemStack seeds = new ItemStack(WildItems.FOLIAATH_SEED, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, seeds);
        plant(helper, player, seeds, 5, 5);
        helper.assertTrue(seeds.getCount() == 2 && near(helper, FoliaathBaby.class).isEmpty(), "pegou na pedra");
        plant(helper, player, seeds, 3, 3);
        helper.assertValueEqual(near(helper, FoliaathBaby.class).size(), 1, "brotos");
        helper.assertValueEqual(seeds.getCount(), 1, "sementes");
        FoliaathBaby baby = near(helper, FoliaathBaby.class).getFirst();
        baby.setGrowth(FoliaathBaby.MEAL);
        player.discard();
        ItemEntity bread = helper.spawnItem(Items.BREAD, new Vec3(3.5, 1.1, 3.5));
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            helper.assertTrue(baby.isBig() && baby.isHungry() && bread.isAlive(), "sem fome, ou comeu pão");
            bread.discard();
            ItemEntity meat = helper.spawnItem(Items.BEEF, new Vec3(3.5, 1.1, 3.5));
            meat.setItem(new ItemStack(Items.BEEF, 3));
            meat.setDeltaMovement(Vec3.ZERO);
        }).thenWaitUntil(() -> helper.assertTrue(!baby.isHungry() && baby.growth() > FoliaathBaby.MEAL, "não comeu")).thenIdle(3).thenExecute(() -> {
            helper.assertValueEqual(near(helper, ItemEntity.class).stream().mapToInt(item -> item.getItem().getCount()).sum(), 2, "carnes que sobraram");
            baby.setGrowth(FoliaathBaby.GROWN - 1);
        }).thenWaitUntil(() -> helper.assertTrue(baby.isRemoved() && near(helper, Foliaath.class).size() == 1, "não cresceu"))
                .thenExecute(() -> helper.assertTrue(near(helper, Foliaath.class).getFirst().isPersistenceRequired(), "a adulta plantada some")).thenSucceed();
    }

    private static void plant(GameTestHelper helper, Player player, ItemStack stack, int x, int z) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, 0, z));
        stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos).add(0.0, 0.5, 0.0), net.minecraft.core.Direction.UP, pos, false)));
    }

    /** Só picareta de minério de diamante o quebra, de um golpe; a sorte dobra o saque e o toque suave o leva vivo. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void grottolCracksOnlyToThePick(GameTestHelper helper) {
        room(helper, Blocks.STONE);
        Player player = player(helper, 2, 2);
        Grottol one = still(helper, "grottol", 4, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        helper.assertFalse(hit(helper, one, player, 2, 2, 50.0F), "a espada feriu");
        helper.assertFalse(one.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(dummy(helper, 5.5, 5.5)), 50.0F), "o urso feriu");
        helper.assertTrue(got(one, "lootName").equals(""), "saque sem picareta");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(hit(helper, one, player, 2, 2, 1.0F) && one.isDeadOrDying() && got(one, "lootName") == null, "a picareta não o quebrou");
        Grottol two = still(helper, "grottol", 4, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.IRON_PICKAXE, net.minecraft.world.item.enchantment.Enchantments.FORTUNE));
        hit(helper, two, player, 2, 2, 1.0F);
        helper.assertTrue("grottol_fortune".equals(got(two, "lootName")), "a sorte não valeu");
        helper.assertTrue(loot(helper, two, "grottol", player).equals(Set.of(Items.DIAMOND)), "saque");
        Grottol three = still(helper, "grottol", 3, 5);
        three.setVariant(1);
        three.setCustomName(net.minecraft.network.chat.Component.literal("Pedrita"));
        player.setItemInHand(InteractionHand.MAIN_HAND, enchanted(helper, Items.IRON_PICKAXE, net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH));
        player.attack(three);
        helper.assertTrue(three.isRemoved(), "o toque suave não o pegou");
        ItemStack stack = near(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(item -> item.is(WildItems.CAPTURED_GROTTOL)).findFirst().orElse(ItemStack.EMPTY).copy();
        near(helper, Grottol.class).forEach(Entity::discard);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        plant(helper, player, stack, 5, 2);
        List<Grottol> back = near(helper, Grottol.class);
        helper.assertTrue(back.size() == 1 && back.getFirst().getVariant() == 1 && back.getFirst().hasCustomName() && back.getFirst().position().distanceTo(helper.absoluteVec(new Vec3(5.5, 1, 2.5))) < 0.6, "não voltou como era: " + back);
        helper.assertTrue(stack.isEmpty(), "o item ficou na mão");
        helper.succeed();
    }

    private static ItemStack enchanted(GameTestHelper helper, Item item, ResourceKey<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), 1);
        return stack;
    }

    /** Fugindo há tempo demais ele cava e some; e com um carrinho no trilho, vai embora nele. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void grottolDigsOrTakesTheMinecart(GameTestHelper helper) {
        room(helper, Blocks.STONE);
        Grottol digger = puppet(helper, "grottol", 2, 2);
        set(digger, "fleeing", 60);
        set(digger, "calm", 0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(digger.isRemoved(), "não cavou: " + digger.anim())).thenExecute(() -> {
            for (int z = 1; z <= 6; z++) helper.setBlock(new BlockPos(5, 1, z), Blocks.RAIL);
            helper.spawn(EntityTypes.MINECART, new Vec3(5.5, 1.1, 3.5));
            Grottol rider = born(helper, "grottol", 3.0, 3.5);
            set(rider, "fleeing", 5);
            set(rider, "calm", -200);
        }).thenWaitUntil(() -> helper.assertTrue(near(helper, Grottol.class).stream().anyMatch(Entity::isPassenger), "não subiu no carrinho")).thenSucceed();
    }

    /** O Lanterno sobe a cada sopro e não cai; a geleia dele deixa ver no escuro. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void lanternPuffsItselfUp(GameTestHelper helper) {
        room(helper);
        Lantern lantern = born(helper, "lantern", 3.5, 3.5);
        double floor = lantern.getY();
        helper.assertTrue(loot(helper, lantern, "lantern", player(helper, 2, 2)).equals(Set.of(WildItems.GLOWING_JELLY)), "saque");
        helper.succeedWhen(() -> {
            helper.assertTrue(lantern.getY() > floor + 1.0, "não subiu: " + (lantern.getY() - floor));
            helper.assertTrue(lantern.getHealth() == lantern.getMaxHealth(), "se machucou");
        });
    }

    /** Fora do bioma, da altura e da hora certos eles não nascem. */
    @GameTest(environment = PLACES)
    public void wildOnesKeepTheirPlaces(GameTestHelper helper) {
        room(helper, Blocks.STONE);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.assertTrue((boolean) natural("foliaath", helper, pos), "a foliata num canto vazio");
        helper.spawnWithNoFreeWill(EntityTypes.COW, new Vec3(5.5, 1, 5.5));
        helper.assertFalse((boolean) natural("foliaath", helper, pos), "a foliata com um bicho manso perto");
        helper.assertTrue((boolean) natural("grottol", helper, pos), "o grutáceo na pedra");
        still(helper, "grottol", 5.5, 2);
        helper.assertFalse((boolean) natural("grottol", helper, pos), "dois grutáceos juntos");
        near(helper, Grottol.class).forEach(Entity::discard);
        helper.setBlock(new BlockPos(3, 0, 3), Blocks.OAK_PLANKS);
        helper.assertFalse((boolean) natural("grottol", helper, pos), "o grutáceo na madeira");
        helper.succeed();
    }

    private static boolean natural(String id, GameTestHelper helper, BlockPos pos) {
        Kind kind = Kind.byId(id);
        return MowzieCreature.mayBeBorn(kind, kind.type(), helper.getLevel(), pos);
    }

    /** O dardo quase não fere e envenena; a adaga vale por dois pelas costas; e quem tomou a poção não pega veneno. */
    @GameTest(environment = CALM, maxTicks = 60)
    public void nagaFangArmsPoison(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 3.5, 1.5);
        ItemStack dagger = new ItemStack(WildItems.NAGA_FANG_DAGGER);
        player.setItemInHand(InteractionHand.MAIN_HAND, dagger);
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(3.0);
        Mob bear = dummy(helper, 3.5, 3.5);
        bear.setYRot(180.0F);
        var source = helper.getLevel().damageSources().playerAttack(player);
        helper.assertTrue(dagger.getItem().getAttackDamageBonus(bear, 3.0F, source) == 0.0F, "bônus pela frente");
        bear.setYRot(0.0F);
        helper.assertTrue(dagger.getItem().getAttackDamageBonus(bear, 3.0F, source) == 3.0F, "sem bônus pelas costas");
        helper.assertTrue(dagger.getItem().getAttackDamageBonus(bear, 1.0F, source) == 0.0F, "bônus com a barra vazia");
        dagger.getItem().hurtEnemy(dagger, bear, player);
        helper.assertTrue(bear.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "a adaga não envenenou");
        bear.addEffect(new MobEffectInstance(MowzEffects.POISON_RESIST, 200));
        helper.assertFalse(bear.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "a poção não tirou o veneno");
        dagger.getItem().hurtEnemy(dagger, bear, player);
        helper.assertFalse(bear.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "a poção não barrou o veneno");
        Mob other = dummy(helper, 3.5, 5.5);
        bear.discard();
        ItemStack blowgun = new ItemStack(WildItems.UMVUTHANA_BLOWGUN);
        player.setItemInHand(InteractionHand.MAIN_HAND, blowgun);
        player.getInventory().add(new ItemStack(WildItems.NAGA_DART, 2));
        player.setXRot(15.0F);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        blowgun.releaseUsing(helper.getLevel(), player, 72000 - 5);
        helper.assertValueEqual(player.getInventory().countItem(WildItems.NAGA_DART), 1, "dardos");
        helper.succeedWhen(() -> helper.assertTrue(other.hasEffect(net.minecraft.world.effect.MobEffects.POISON) && other.getHealth() >= 15.0F && other.getHealth() < 30.0F && other.getArrowCount() == 0,
                "o dardo: " + other.getHealth() + " " + other.getActiveEffects()));
    }

    /** No ar, de frente para o urso; sem metas, só faz o que a prova mandar. */
    private static Naga aloft(GameTestHelper helper, double y, @org.jspecify.annotations.Nullable Mob prey) {
        Naga naga = puppet(helper, "naga", 3.5, 2.8);
        naga.setPos(helper.absoluteVec(new Vec3(3.5, y, 2.8)));
        naga.setTarget(prey);
        set(naga, "spitWait", 10000);
        set(naga, "swoopWait", 10000);
        return naga;
    }

    /** O cuspe cai na presa e a envenena, mas não pega outra naga; e a naga não sente veneno. */
    @GameTest(environment = CALM, maxTicks = 90)
    public void nagaSpitsPoison(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 3.5, 5.5);
        Naga naga = aloft(helper, 4.5, bear), other = still(helper, "naga", 3.5, 5.0);
        naga.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
        helper.assertFalse(naga.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "a naga envenenada");
        helper.assertTrue(loot(helper, naga, "naga", player(helper, 2, 2)).equals(Set.of(WildItems.NAGA_FANG)), "saque");
        naga.animate(MowzAnim.NAGA_SPIT);
        helper.succeedWhen(() -> {
            helper.assertTrue(bear.hasEffect(net.minecraft.world.effect.MobEffects.POISON) && bear.getHealth() <= 27.0F, "não pegou: " + bear.getHealth());
            helper.assertTrue(other.getHealth() == other.getMaxHealth() && naga.getHealth() == naga.getMaxHealth(), "pegou uma naga");
        });
    }

    /** O mergulho só fere na descida, com os 4 de dano dela. */
    @GameTest(environment = CALM, maxTicks = 80)
    public void nagaSwoopsThroughThePrey(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 3.5, 5.5);
        Naga naga = aloft(helper, 4.0, bear);
        naga.animate(MowzAnim.NAGA_SWOOP);
        helper.onEachTick(() -> {
            if (naga.anim() == MowzAnim.NAGA_SWOOP && naga.animTick() < 23) helper.assertTrue(bear.getHealth() == 30.0F, "feriu antes do mergulho");
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bear.getHealth() == 26.0F, "não pegou: " + bear.getHealth() + " " + naga.animTick()))
                .thenExecute(() -> helper.assertTrue(naga.anim() == MowzAnim.NAGA_SWOOP && naga.getHealth() == naga.getMaxHealth(), "fora do mergulho")).thenSucceed();
    }

    /** Ferida à toa ela segue voando; ferida enquanto prepara o cuspe, cai, fica no chão e só depois levanta voo. */
    @GameTest(environment = CALM, maxTicks = 260)
    public void nagaFallsWhenInterrupted(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 5.5, 5.5);
        Naga naga = aloft(helper, 5.0, null);
        helper.assertTrue(hit(helper, naga, player, 5.5, 5.5, 2.0F) && naga.anim() != MowzAnim.NAGA_HURT_TO_FALL, "caiu à toa");
        naga.animate(MowzAnim.NAGA_SPIT);
        int[] at = {0};
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            hit(helper, naga, player, 5.5, 5.5, 2.0F);
            helper.assertTrue(naga.anim() == MowzAnim.NAGA_HURT_TO_FALL, "não perdeu o voo: " + naga.anim());
        }).thenWaitUntil(() -> helper.assertTrue(naga.isGrounded() && naga.onGround(), "não chegou ao chão: " + naga.anim()))
                .thenExecute(() -> {
                    helper.assertTrue(near(helper, PoisonBall.class).isEmpty(), "cuspiu mesmo assim");
                    at[0] = naga.tickCount;
                })
                .thenWaitUntil(() -> helper.assertTrue(naga.anim() == MowzAnim.NAGA_GET_UP, "não se levantou"))
                .thenExecute(() -> helper.assertTrue(naga.tickCount - at[0] >= 55, "levantou cedo: " + (naga.tickCount - at[0])))
                .thenWaitUntil(() -> helper.assertTrue(!naga.isDown() && naga.getY() > helper.absoluteVec(new Vec3(0, 2.5, 0)).y, "não voltou ao ar")).thenSucceed();
    }

    /** Caçando, ela sai de lado da flecha que vem na direção dela. */
    @GameTest(environment = CALM, maxTicks = 60)
    public void nagaDodgesArrows(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 5.5, 5.5);
        Naga naga = aloft(helper, 3.0, bear);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(naga.isHovering(), "não paira")).thenExecute(() -> {
            Vec3 from = helper.absoluteVec(new Vec3(3.5, 3.2, 6.8));
            var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(helper.getLevel(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
            arrow.setNoGravity(true);
            arrow.setDeltaMovement(naga.position().subtract(from).normalize().scale(0.4));
            helper.getLevel().addFreshEntity(arrow);
        }).thenWaitUntil(() -> helper.assertTrue(naga.anim() == MowzAnim.NAGA_DODGE, "não desviou")).thenSucceed();
    }

    /** Ela não nasce a três pedaços ou menos de uma vila, e longe das vilas e dos postos nasce. */
    @GameTest(environment = CALM)
    public void nagaKeepsAwayFromVillages(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var sets = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        var villages = (RandomSpreadStructurePlacement) sets.getOrThrow(BuiltinStructureSets.VILLAGES).value().placement();
        var village = villages.getPotentialStructureChunk(level.getChunkSource().getGeneratorState().getLevelSeed(), 0, 0);
        for (int[] off : new int[][] {{0, 0}, {3, 0}, {0, -3}, {-3, 3}}) {
            BlockPos beside = new BlockPos((village.x() + off[0] << 4) + 8, 64, (village.z() + off[1] << 4) + 8);
            helper.assertTrue(Naga.nearPeople(level, beside), "não viu a vila a " + off[0] + ", " + off[1]);
        }
        int free = 0;
        for (int x = 0; x < 34; x++) for (int z = 0; z < 34; z++) if (!Naga.nearPeople(level, new BlockPos(x << 4, 64, z << 4))) free++;
        helper.assertTrue(free > 34 * 34 / 2, "quase não sobra lugar para ela: " + free);
        helper.succeed();
    }

    /** Com a cabeça ligada e sem presa, ela levanta voo do chão e segue no ar. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true)
    public void nagaTakesOffAndGlides(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        Naga[] flyer = {null};
        double[] floor = {0.0};
        // o servidor sorteia onde ficam as arenas, e de vez em quando esta cai ao lado de uma vila, onde ela não nasce
        boolean free = !Naga.nearPeople(helper.getLevel(), pos);
        // a luz do céu pode levar uns ticks para chegar aqui
        helper.startSequence().thenWaitUntil(() -> {
            Skylight.settle(helper);
            helper.assertTrue(natural("naga", helper, pos) == free, "a naga a céu aberto na pedra, longe das vilas: " + free);
        }).thenExecute(() -> {
            helper.setBlock(new BlockPos(3, 0, 3), Blocks.OAK_PLANKS);
            helper.assertFalse((boolean) natural("naga", helper, pos), "a naga na madeira");
            Naga naga = born(helper, "naga", 3.5, 3.5), wild = helper.spawn((net.minecraft.world.entity.EntityType<Naga>) (Object) Kind.byId("naga").type(), new Vec3(3.5, 1, 6.5), EntitySpawnReason.NATURAL);
            helper.assertTrue(wild.getY() - naga.getY() == 5.0 && wild.hasHome() && wild.getHomeRadius() == 50, "não nasceu no ar, ou sem casa");
            wild.discard();
            flyer[0] = naga;
            floor[0] = naga.getY();
            helper.setBlock(new BlockPos(3, 0, 3), Blocks.STONE);
        }).thenWaitUntil(() -> {
            Naga naga = flyer[0];
            helper.assertTrue(naga.getY() > floor[0] + 4.0, "não subiu: " + (naga.getY() - floor[0]) + " " + naga.getNavigation().getTargetPos());
            helper.assertTrue(naga.getHealth() == naga.getMaxHealth(), "se machucou");
        }).thenExecute(() -> {
            flyer[0].discard();
            helper.assertTrue(natural("naga", helper, pos) == free, "a naga a céu aberto, de novo, longe das vilas: " + free);
            for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 6, z), Blocks.STONE);
        }).thenWaitUntil(() -> {
            Skylight.settle(helper);
            helper.assertFalse((boolean) natural("naga", helper, pos), "a naga embaixo de um teto");
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o Rochedo

    /** O baque abre uma fenda até o alvo, que passa por outro Rochedo e termina num espinho do chão de lá. */
    @GameTest(environment = CALM, maxTicks = 80)
    public void bluffSplitsTheGround(GameTestHelper helper) {
        room(helper, Blocks.GRASS_BLOCK);
        Bluff bluff = still(helper, "bluff", 2.0, 2.0), friend = still(helper, "bluff", 3.2, 3.2);
        Mob far = dummy(helper, 5.8, 5.8);
        bluff.setTarget(far);
        helper.assertTrue(loot(helper, bluff, "bluff", player(helper, 2, 2)).equals(Set.of(WildItems.BLUFF_ROD)) && loot(helper, bluff, "bluff", null).isEmpty(), "saque");
        call(bluff, "leap");
        helper.startSequence().thenIdle(9).thenExecute(() -> helper.assertTrue(near(helper, Fissure.class).isEmpty(), "bateu antes da hora"))
                .thenWaitUntil(() -> helper.assertTrue(near(helper, Fissure.class).size() == 1, "não abriu a fenda"))
                .thenExecute(() -> helper.assertTrue(bluff.anim() == MowzAnim.BLUFF_ATTACK_END && far.getHealth() == 30.0F, "fora do baque: " + bluff.anim()))
                .thenWaitUntil(() -> helper.assertTrue(far.getHealth() == 12.0F, "a fenda não chegou: " + far.getHealth()))
                .thenExecute(() -> {
                    List<EarthSpike> spikes = near(helper, EarthSpike.class);
                    helper.assertTrue(spikes.size() == 1 && spikes.getFirst().block().is(Blocks.DIRT) && spikes.getFirst().distanceTo(far) < 2.5F, "o espinho: " + spikes);
                    helper.assertTrue(near(helper, Fissure.Crack.class).size() >= 2 && friend.getHealth() == friend.getMaxHealth(), "a rachadura");
                }).thenSucceed();
    }

    /** Quem está encostado leva o baque inteiro, na hora. */
    @GameTest(environment = CALM, maxTicks = 40)
    public void bluffSlamHurtsWhoStandsClose(GameTestHelper helper) {
        room(helper);
        Bluff bluff = still(helper, "bluff", 2.5, 2.5);
        Mob bear = dummy(helper, 3.8, 2.5);
        call(bluff, "leap");
        helper.onEachTick(() -> helper.assertTrue(bluff.anim() != MowzAnim.BLUFF_ATTACK_START || bear.getHealth() == 30.0F, "bateu antes da hora"));
        helper.succeedWhen(() -> helper.assertTrue(bluff.anim() == MowzAnim.BLUFF_ATTACK_END && bear.getHealth() == 12.0F, "o baque não pegou: " + bear.getHealth()));
    }

    /** Desaba logo que vê a presa; e se ela está onde não se chega a pé, vai voando, e pousa quando a perde. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void bluffFliesWhereItCannotWalk(GameTestHelper helper) {
        room(helper);
        for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(5, y, 5), Blocks.STONE);
        Mob bear = dummy(helper, 5.5, 5.5);
        bear.setPos(helper.absoluteVec(new Vec3(5.5, 4.0, 5.5)));
        bear.setNoGravity(true);
        Bluff bluff = born(helper, "bluff", 2.0, 2.0);
        double floor = bluff.getY();
        boolean[] seen = {false};
        helper.onEachTick(() -> {
            if (!seen[0]) bluff.setTarget(bear);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bluff.isNoGravity() && bluff.getY() > floor + 1.5, "não voou: " + bluff.position() + " " + bluff.anim()))
                .thenExecute(() -> {
                    seen[0] = true;
                    bear.discard();
                    bluff.setTarget(null);
                }).thenWaitUntil(() -> helper.assertTrue(!bluff.isNoGravity() && bluff.onGround() && bluff.getHealth() == bluff.getMaxHealth(), "não pousou")).thenSucceed();
    }

    /** Rondando a presa no chão, ela desaba sozinha. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void bluffStalksAndSlams(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 5.5, 5.5);
        Bluff bluff = born(helper, "bluff", 2.0, 2.0);
        helper.onEachTick(() -> bluff.setTarget(bear));
        helper.succeedWhen(() -> helper.assertTrue(bear.getHealth() < 30.0F, "não bateu: " + bluff.anim() + " " + bluff.position()));
    }

    // ---------------------------------------------------------------- a Elokosa

    /** Uma Elokosa sem o bando, presa na forma pedida. */
    private static Elokosa elokosa(GameTestHelper helper, String id, double x, double z, boolean night) {
        Elokosa one = born(helper, id, x, z);
        if (one.howls()) for (Elokosa other : near(helper, Elokosa.class)) if (!other.howls()) other.discard();
        one.keepForm();
        one.become(night);
        return one;
    }

    /** De dia ela é menor e mais fraca, e a parte da vida que tinha vai junto; de noite a lua a chama de volta, menos sob o Eclipse. */
    @GameTest(environment = MOON, maxTicks = 200)
    public void elokosaChangesWithTheMoon(GameTestHelper helper) {
        room(helper);
        Elokosa howler = elokosa(helper, "elokosa_howler", 2.5, 2.5, true);
        howler.setNoAi(true);
        helper.assertTrue(howler.getMaxHealth() == 20.0F && howler.getBbHeight() == 1.7F && howler.getBbWidth() == 0.95F && howler.getAttributeValue(Attributes.ATTACK_DAMAGE) == 6.0, "a Uivante da noite");
        howler.setHealth(10.0F);
        howler.become(false);
        helper.assertTrue(howler.getMaxHealth() == 6.0F && howler.getHealth() == 3.0F && howler.getBbHeight() == 0.7F && Math.abs(howler.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.17) < 1.0E-6, "a Uivante do dia: " + howler.getHealth());
        Elokosa small = elokosa(helper, "elokosa", 5.5, 2.5, false), copy = reloaded(helper, small);
        small.setNoAi(true);
        helper.assertTrue(small.getMaxHealth() == 3.0F && !copy.isNight() && copy.getMaxHealth() == 3.0F && copy.getHealth() == 3.0F && copy.getBbHeight() == 0.7F, "a cópia do dia: " + copy.getHealth());
        copy.discard();
        Elokosa one = born(helper, "elokosa", 4.0, 5.5);
        helper.assertTrue(one.isNight() && one.getMaxHealth() == 17.0F, "nasceu na forma errada");
        one.become(false);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.anim() == MowzAnim.ELOKOSA_TRANSFORM_DAY_TO_NIGHT && one.animTick() == 14 && !one.isNight(), "não começou a virar: " + one.anim()))
                .thenIdle(1).thenExecute(() -> helper.assertTrue(one.isNight() && one.getHealth() == 17.0F, "não virou"))
                .thenWaitUntil(() -> helper.assertTrue(one.idle(), "não acabou")).thenExecute(() -> {
                    helper.assertTrue(!small.isNight(), "a presa na forma virou");
                    one.addEffect(new MobEffectInstance(MowzEffects.ECLIPSED, 400));
                }).thenWaitUntil(() -> helper.assertTrue(!one.isNight(), "o Eclipse não a desfez: " + one.anim())).thenSucceed();
    }

    /** De dia ela senta, e um golpe a levanta. */
    @GameTest(environment = SUN, maxTicks = 120)
    public void elokosaSitsByDay(GameTestHelper helper) {
        room(helper);
        Elokosa one = born(helper, "elokosa", 3.5, 3.5);
        helper.assertTrue(!one.isNight(), "nasceu na forma da noite");
        one.setSilent(false);
        set(one, "sitWait", 0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.anim() == MowzAnim.ELOKOSA_SIT, "não sentou: " + one.anim())).thenExecute(() -> {
            one.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
            helper.assertTrue(one.anim() == MowzAnim.ELOKOSA_HURT_GROUND, "não se levantou: " + one.anim());
        }).thenIdle(15).thenExecute(() -> helper.assertTrue(!one.anim().name().startsWith("ELOKOSA_SIT"), "sentou de novo logo: " + one.anim())).thenSucceed();
    }

    /** De dia ela foge de quem tem força para bater. */
    @GameTest(environment = SUN, maxTicks = 200)
    public void elokosaFleesByDay(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 2.0, 2.0);
        Elokosa one = born(helper, "elokosa", 3.4, 3.4);
        helper.succeedWhen(() -> helper.assertTrue(one.distanceTo(bear) > 4.5F && one.getTarget() == null, "não fugiu: " + one.distanceTo(bear)));
    }

    /** Nasce na copa das árvores, de dia, longe de bicho manso. */
    @GameTest(environment = TREE, maxTicks = 40)
    public void elokosaIsBornOnTreetops(GameTestHelper helper) {
        room(helper, Blocks.STONE);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.assertFalse((boolean) natural("elokosa_howler", helper, pos), "na pedra");
        helper.setBlock(new BlockPos(3, 0, 3), Blocks.JUNGLE_LEAVES);
        helper.assertTrue((boolean) natural("elokosa_howler", helper, pos), "na folha");
        helper.setBlock(new BlockPos(3, 0, 3), Blocks.JUNGLE_LOG);
        helper.assertTrue((boolean) natural("elokosa_howler", helper, pos), "no tronco");
        dummy(helper, 5.5, 5.5);
        helper.assertFalse((boolean) natural("elokosa_howler", helper, pos), "perto de um bicho manso");
        helper.succeed();
    }

    /** A Uivante traz três ou quatro, que caçam o que ela caça; sem ela, cada uma escolhe por si. */
    @GameTest(environment = PACK, maxTicks = 200)
    public void howlerLeadsThePack(GameTestHelper helper) {
        room(helper);
        Elokosa howler = born(helper, "elokosa_howler", 2.0, 2.0);
        List<Elokosa> pack = near(helper, Elokosa.class).stream().filter(one -> !one.howls()).toList();
        helper.assertTrue(pack.size() >= 3 && pack.size() <= 4 && pack.stream().allMatch(Elokosa::isNight), "o bando: " + pack.size());
        helper.assertFalse((boolean) got(pack.getFirst(), "hunts"), "caça por conta própria com a Uivante viva");
        ServerPlayer guest = guest(helper, 5.5, 5.5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(howler.getTarget() == guest && pack.stream().allMatch(one -> one.getTarget() == guest), "não caçam juntas: " + howler.getTarget()))
                .thenExecute(() -> {
                    helper.assertTrue(howler.isStalking(), "não espreita");
                    leave(guest);
                    kill(helper, howler, player(helper, 5.5, 5.5));
                    helper.assertTrue(pack.stream().allMatch(one -> (boolean) got(one, "hunts")), "seguem quem morreu");
                }).thenWaitUntil(() -> helper.assertTrue(howler.isRemoved() && pack.stream().allMatch(LivingEntity::isAlive), "o corpo não sumiu, ou levou o bando"))
                .thenExecute(() -> pack.forEach(Entity::discard)).thenSucceed();
    }

    /** Espreita calada enquanto não é vista; encarada, grita e passa a atacar. */
    @GameTest(environment = MOON, maxTicks = 200)
    public void elokosaStalksUntilSeen(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 5.5, 5.5);
        Elokosa one = elokosa(helper, "elokosa", 2.0, 2.0, true);
        boolean[] watching = {false};
        helper.onEachTick(() -> {
            one.setTarget(bear);
            bear.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, one.getEyePosition());
            if (!watching[0]) bear.setYHeadRot(bear.getYHeadRot() + 180.0F);
        });
        helper.startSequence().thenIdle(50).thenExecute(() -> {
            helper.assertTrue(one.isStalking() && bear.getHealth() == 30.0F, "atacou sem ser vista: " + one.anim());
            watching[0] = true;
        }).thenWaitUntil(() -> helper.assertTrue(!one.isStalking() && one.anim().name().startsWith("ELOKOSA_SCREAM"), "não gritou: " + one.anim())).thenSucceed();
    }

    /** Rondando a presa, ela entra para bater. */
    @GameTest(environment = MOON, maxTicks = 600)
    public void elokosaCirclesAndStrikes(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 4.0, 4.0);
        Elokosa one = elokosa(helper, "elokosa", 2.0, 2.0, true);
        set(one, "stalking", false);
        helper.onEachTick(() -> one.setTarget(bear));
        helper.succeedWhen(() -> helper.assertTrue(bear.getHealth() < 30.0F, "não bateu: " + one.anim() + " " + one.position()));
    }

    /** O golpe só pega no tick certo; a sequência de garras da Uivante emenda na foice da cauda. */
    @GameTest(environment = MOON, maxTicks = 160)
    public void howlerEndsWithTheScythe(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 4.4, 2.5);
        Elokosa howler = elokosa(helper, "elokosa_howler", 2.0, 2.5, true);
        howler.setNoAi(true);
        howler.setTarget(bear);
        howler.animate(MowzAnim.ELOKOSA_ATTACK_SINGLE);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(howler.animTick() == 15, "")).thenExecute(() -> helper.assertTrue(bear.getHealth() == 30.0F, "bateu antes da hora"))
                .thenIdle(1).thenExecute(() -> helper.assertTrue(bear.getHealth() == 24.0F, "não bateu: " + bear.getHealth()))
                .thenWaitUntil(() -> helper.assertTrue(howler.idle(), "não acabou")).thenExecute(() -> howler.animate(MowzAnim.ELOKOSA_ATTACK_COMBO))
                .thenWaitUntil(() -> helper.assertTrue(howler.anim() == MowzAnim.ELOKOSA_ATTACK_TAIL_SCYTHE, "não emendou: " + howler.anim()))
                .thenExecute(() -> helper.assertTrue(bear.getHealth() == 12.0F, "as garras: " + bear.getHealth()))
                .thenWaitUntil(() -> helper.assertTrue(bear.getHealth() == 3.0F, "a foice: " + bear.getHealth())).thenSucceed();
    }

    /** Salta para a parede e fica nela, de costas, até o apoio sumir. */
    @GameTest(environment = MOON, maxTicks = 200)
    public void elokosaClingsToTheWall(GameTestHelper helper) {
        room(helper);
        Elokosa one = puppet(helper, "elokosa", 2.0, 3.5);
        Vec3 to = helper.absoluteVec(new Vec3(6.5, 3.0, 3.5));
        Vec3[] spot = {null};
        Object way = got(one, "arc", to);
        helper.assertTrue(way != null, "não achou o arco");
        call(one, "leap", to, way, false);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.cling() == net.minecraft.core.Direction.EAST, "não se agarrou: " + one.cling() + " " + one.position())).thenExecute(() -> {
            helper.assertTrue(one.anim() == MowzAnim.ELOKOSA_LEAP_END_WALL && helper.getLevel().noCollision(one) && one.getBbHeight() == 1.6F, "mal agarrada: " + one.anim());
            spot[0] = one.position();
        }).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(one.position().distanceTo(spot[0]) < 0.01 && one.clings() && Math.abs(net.minecraft.util.Mth.wrapDegrees(one.yBodyRot - 90.0F)) < 1.0F, "escorregou: " + one.position() + " " + one.yBodyRot);
            Elokosa copy = reloaded(helper, one);
            helper.assertTrue(copy.cling() == one.cling(), "a cópia caiu");
            copy.discard();
            for (int y = 1; y <= 6; y++) for (int z = 1; z <= 6; z++) helper.setBlock(new BlockPos(7, y, z), Blocks.AIR);
        }).thenWaitUntil(() -> helper.assertTrue(!one.clings() && one.onGround() && one.getHealth() == one.getMaxHealth(), "não caiu, ou se machucou")).thenSucceed();
    }

    /** Também se pendura no teto; e de lá cai em cima do alvo, já batendo. */
    @GameTest(environment = MOON, maxTicks = 200)
    public void elokosaDropsFromTheCeiling(GameTestHelper helper) {
        room(helper);
        Mob bear = dummy(helper, 5.8, 5.8);
        Elokosa one = puppet(helper, "elokosa", 1.6, 1.6);
        Vec3 to = helper.absoluteVec(new Vec3(3.5, 7.0 - 1.6 + 0.5, 3.5));
        Object way = got(one, "arc", to);
        helper.assertTrue(way != null, "não achou o arco");
        call(one, "leap", to, way, false);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.cling() == net.minecraft.core.Direction.UP && one.anim() == MowzAnim.ELOKOSA_LEAP_END_CEILING, "não se pendurou: " + one.cling() + " " + one.position()))
                .thenIdle(20).thenExecute(() -> {
                    helper.assertTrue(one.clings() && Math.abs(one.getY() + 1.6 - helper.absoluteVec(new Vec3(0, 7, 0)).y) < 0.02, "não ficou no teto: " + one.position());
                    set(one, "stalking", false);
                    one.setTarget(bear);
                    helper.assertTrue((boolean) got(one, "leapAt", bear), "não achou o arco até o alvo");
                }).thenWaitUntil(() -> helper.assertTrue(bear.getHealth() == 23.5F && one.anim() == MowzAnim.ELOKOSA_LEAP_END_SLASH, "não caiu batendo: " + one.anim() + " " + bear.getHealth())).thenSucceed();
    }

    /** Morta, ela voa para trás e só se estatela no chão; o saque é a pata da lua da hora, uma vez em três. */
    @GameTest(environment = MOON, maxTicks = 100)
    public void elokosaFallsAndLeavesAPaw(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 5.5, 3.5);
        Elokosa one = puppet(helper, "elokosa", 3.5, 3.5);
        helper.assertTrue("elokosa_night_full".equals(got(one, "lootName")), "a lua: " + got(one, "lootName"));
        Set<Item> none = loot(helper, one, "elokosa", player);
        helper.assertTrue(none.equals(Set.of(WildItems.PAWS.get(WildItems.Moon.NEW))) && none.equals(loot(helper, one, "elokosa_howler", player)), "a pata do dia: " + none);
        for (WildItems.Moon moon : WildItems.Moon.values()) {
            if (moon != WildItems.Moon.NEW) helper.assertTrue(loot(helper, one, "elokosa_night_" + moon.id(), player).equals(Set.of(WildItems.PAWS.get(moon))), "a pata " + moon);
        }
        kill(helper, one, player);
        helper.assertTrue(one.anim() == MowzAnim.ELOKOSA_DEATH_START, "a queda: " + one.anim());
        double x = one.getX();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.anim() == MowzAnim.ELOKOSA_DEATH_SPLAT && one.onGround() && one.getX() < x - 0.5, "não se estatelou: " + one.anim() + " " + one.position()))
                .thenIdle(12).thenExecute(() -> helper.assertTrue(!one.isRemoved(), "sumiu cedo")).thenWaitUntil(() -> helper.assertTrue(one.isRemoved(), "não sumiu")).thenSucceed();
    }

    /** Cada pata joga o efeito dela em volta e fecha todas; o Eclipse guarda os outros efeitos e os devolve. */
    @GameTest(environment = PAWS, maxTicks = 60)
    public void pawsCurseWhoIsAround(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 2.5, 2.5);
        Mob bear = dummy(helper, 5.0, 5.0);
        for (WildItems.Moon moon : WildItems.Moon.values()) {
            ItemStack paw = new ItemStack(WildItems.PAWS.get(moon));
            player.setItemInHand(InteractionHand.MAIN_HAND, paw);
            paw.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(bear.hasEffect(moon.effect()) && bear.getEffect(moon.effect()).getDuration() == 600 && player.getActiveEffects().isEmpty() && paw.getDamageValue() == 1, "a pata " + moon);
            if (moon != WildItems.Moon.CRESCENT) continue;
            bear.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10.0F);
            helper.assertTrue(bear.getHealth() == 18.0F, "a Fragilidade: " + bear.getHealth());
        }
        for (Item paw : WildItems.PAWS.values()) helper.assertTrue(player.getCooldowns().isOnCooldown(new ItemStack(paw)), "uma pata ficou aberta");
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            helper.assertTrue(bear.getActiveEffects().size() == 1 && bear.hasEffect(MowzEffects.ECLIPSED), "o Eclipse não cobriu: " + bear.getActiveEffects());
            helper.assertFalse(bear.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 100)), "pegou outro efeito");
            bear.removeEffect(MowzEffects.ECLIPSED);
        }).thenIdle(3).thenExecute(() -> helper.assertTrue(bear.getActiveEffects().size() == 4 && bear.hasEffect(MowzEffects.FRAGILITY), "não devolveu: " + bear.getActiveEffects())).thenSucceed();
    }

    // ---------------------------------------------------------------- o Escultor

    /** Um terreiro de pedra no ar, com o Escultor no meio: o desafio pede sessenta blocos livres para cima. */
    private static Sculptor master(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(3, 30, 3));
        yard(helper, true);
        return (Sculptor) Kind.byId("sculptor").type().spawn(helper.getLevel(), at.above(), EntitySpawnReason.SPAWN_ITEM_USE);
    }

    private static void yard(GameTestHelper helper, boolean on) {
        BlockPos at = helper.absolutePos(new BlockPos(3, 30, 3));
        ChunkPos center = ChunkPos.containing(at);
        // depois não se destravam: as arenas vizinhas podem estar nos mesmos chunks
        if (on) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) helper.getLevel().setChunkForced(center.x() + x, center.z() + z, true);
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) helper.getLevel().setBlockAndUpdate(at.offset(x, 0, z), (on ? Blocks.STONE : Blocks.AIR).defaultBlockState());
    }

    private static List<CourseRock> course(GameTestHelper helper, Sculptor master) {
        return helper.getLevel().getEntitiesOfClass(CourseRock.class, master.getBoundingBox().inflate(20.0, 80.0, 20.0));
    }

    /** O desafio inteiro: o caminho travado, o preço, a coluna, a trapaça, a subida e a manopla. */
    @GameTest(environment = MASTER, maxTicks = 2400, skyAccess = true)
    public void sculptorTestsWhoClimbs(GameTestHelper helper) {
        Sculptor master = master(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = guest(helper, 3.5, 3.5);
        double ground = master.getY();
        player.snapTo(master.getX() + 1.3, ground, master.getZ(), 0.0F, 0.0F);
        BlockPos inTheWay = master.blockPosition().above(5);
        level.setBlockAndUpdate(inTheWay, Blocks.STONE.defaultBlockState());
        ItemStack rods = new ItemStack(WildItems.BLUFF_ROD, 3);
        Runnable top = () -> helper.assertTrue(master.pillar() != null && master.pillar().height() >= 60.0F && !master.pillar().isRising(), "a coluna: " + master.anim() + " " + (master.pillar() == null ? "nada" : master.pillar().height()));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(master.isObstructed(), "não viu o bloco no caminho")).thenExecute(() -> {
            use(master, player, rods);
            helper.assertTrue(!master.isTesting() && rods.getCount() == 3, "começou com o caminho travado");
            level.setBlockAndUpdate(inTheWay, Blocks.AIR.defaultBlockState());
        }).thenWaitUntil(() -> helper.assertFalse(master.isObstructed(), "ainda acha que está travado")).thenExecute(() -> {
            use(master, player, new ItemStack(Items.STICK));
            helper.assertFalse(master.isTesting(), "aceitou um graveto");
            use(master, player, rods);
            helper.assertTrue(master.isTesting() && rods.getCount() == 2 && master.anim() == MowzAnim.SCULPTOR_TEST_START, "não começou: " + master.anim() + " " + rods);
        }).thenWaitUntil(top).thenWaitUntil(() -> {
            List<CourseRock> rocks = course(helper, master);
            double high = rocks.stream().mapToDouble(rock -> rock.getBoundingBox().maxY).max().orElse(0.0) - ground;
            helper.assertTrue(rocks.size() > 20 && high > 54.0 && master.getY() > ground + 59.0, "o percurso: " + rocks.size() + " pedras até " + high);
        }).thenExecute(() -> {
            player.gameMode.destroyBlock(master.blockPosition().atY((int) Math.floor(ground) - 1).offset(5, 0, 5));
            helper.assertTrue(master.anim() == MowzAnim.SCULPTOR_TEST_FAIL_START && master.pillar().isFalling(), "a trapaça passou: " + master.anim());
        }).thenWaitUntil(() -> helper.assertTrue(!master.isTesting() && master.getY() < ground + 1.5 && course(helper, master).isEmpty(), "não voltou ao chão: " + master.anim() + " " + master.getY() + " " + course(helper, master).size())).thenExecute(() -> {
            use(master, player, rods);
            helper.assertTrue(master.isTesting() && rods.getCount() == 1, "não recomeçou");
        }).thenWaitUntil(top).thenExecute(() -> {
            // o jogador da prova não sobe pulando: põe-se ele lá em cima, sem que isso conte como teleporte
            set(master, "lastPlace", null);
            player.snapTo(master.getX() + 1.5, master.getY(), master.getZ(), 0.0F, 0.0F);
        }).thenIdle(3).thenExecute(() -> {
            helper.assertTrue(master.progress() >= 0.99F && master.isTesting() && !master.isPassed(), "o progresso: " + master.progress() + " " + master.anim());
            use(master, player, ItemStack.EMPTY);
            helper.assertTrue(master.isPassed() && player.hasEffect(MobEffects.SLOW_FALLING), "não passou: " + master.anim());
        }).thenWaitUntil(() -> helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(master.getX(), ground, master.getZ())).inflate(8.0)).stream().anyMatch(item -> item.getItem().is(EarthItems.GAUNTLET)), "sem manopla: " + master.anim()))
                .thenWaitUntil(() -> helper.assertTrue(master.isRemoved(), "não foi embora: " + master.anim())).thenExecute(() -> {
                    leave(player);
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(master.getX(), ground, master.getZ())).inflate(8.0)).forEach(Entity::discard);
                    yard(helper, false);
                }).thenSucceed();
    }

    /** Ele devolve o que atiram, e quem o machuca leva as pedras do percurso; morto, larga uma das peças geomantes. */
    @GameTest(environment = DUEL, maxTicks = 2400, skyAccess = true)
    public void sculptorDefendsHimself(GameTestHelper helper) {
        Sculptor master = master(helper);
        ServerLevel level = helper.getLevel();
        Mob bear = EntityTypes.POLAR_BEAR.spawn(level, master.blockPosition().offset(5, 0, 0), EntitySpawnReason.SPAWN_ITEM_USE);
        bear.setNoAi(true);
        Player killer = player(helper, 3.5, 3.5);
        Vec3 eye = bear.getEyePosition();
        // no meio de outro gesto ele não se protege: atira de novo até ele estar livre
        Arrow[] last = new Arrow[1];
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> {
            if (master.anim() == MowzAnim.SCULPTOR_GUARD) return;
            helper.assertTrue(master.anim() == MowzAnim.NONE && (last[0] == null || last[0].tickCount > 40), "não se protegeu: " + master.anim());
            if (last[0] != null) last[0].discard();
            master.setHealth(140.0F);
            Arrow arrow = last[0] = new Arrow(level, bear, new ItemStack(Items.ARROW), null);
            arrow.setPos(eye.x - 1.2, eye.y, eye.z);
            Vec3 way = master.getEyePosition().subtract(arrow.position());
            arrow.shoot(way.x, way.y, way.z, 0.9F, 0.0F);
            level.addFreshEntity(arrow);
            helper.assertTrue(false, "atirou");
        }).thenWaitUntil(() -> helper.assertTrue(bear.getHealth() == 20.0F, "não devolveu: " + bear.getHealth())).thenExecute(() -> {
            helper.assertTrue(master.getHealth() == 140.0F, "a flecha passou");
            bear.setHealth(30.0F);
            bear.damageCooldownTime = 0;
            // uma pancada só ele ainda releva
            master.hurtServer(level, level.damageSources().mobAttack(bear), 10.0F);
        }).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(master.getTarget() == null && !master.isFighting(), "perdeu a paciência cedo");
            master.damageCooldownTime = 0;
            master.hurtServer(level, level.damageSources().mobAttack(bear), 40.0F);
        }).thenWaitUntil(() -> helper.assertTrue(master.isFighting() && master.pillar() != null && master.getY() > bear.getY() + 5.0, "não subiu para lutar: " + master.anim() + " " + master.getTarget() + " " + master.getHealth()))
                .thenWaitUntil(() -> helper.assertTrue(bear.getHealth() <= 16.0F, "nenhuma pedra acertou: " + bear.getHealth() + " " + master.anim())).thenExecute(() -> {
                    Set<Item> gear = Set.of(EarthItems.STAFF, EarthItems.BEADS, EarthItems.ROBE, EarthItems.BELT, EarthItems.SANDALS);
                    helper.assertTrue(loot(helper, master, "sculptor", killer).equals(gear) && loot(helper, master, "sculptor", null).isEmpty(), "saque");
                    kill(helper, master, killer);
                    helper.assertTrue(master.anim() == MowzAnim.SCULPTOR_DEATH_START, "a morte: " + master.anim());
                }).thenWaitUntil(() -> helper.assertTrue(master.isRemoved() && course(helper, master).isEmpty(), "não acabou: " + master.anim() + " " + course(helper, master).size())).thenExecute(() -> {
                    bear.discard();
                    level.getEntitiesOfClass(ItemEntity.class, bear.getBoundingBox().inflate(20.0)).forEach(Entity::discard);
                    yard(helper, false);
                }).thenSucceed();
    }

    private static UseOnContext on(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(pos);
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(at.above()), Direction.UP, at, false));
    }

    /** A manopla ergue uma rocha do chão, maior quanto mais se segura, e o soco a arremessa. */
    @GameTest(environment = EARTH, maxTicks = 100)
    public void gauntletLiftsAndThrows(GameTestHelper helper) {
        room(helper, Blocks.DIRT);
        ServerPlayer player = guest(helper, 3.5, 1.5);
        Mob bear = dummy(helper, 3.5, 5.8);
        ItemStack glove = new ItemStack(EarthItems.GAUNTLET);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            helper.assertTrue(glove.useOn(on(helper, player, glove, new BlockPos(3, 0, 3))).consumesAction() && player.isUsingItem(), "não pegou a terra");
            helper.setBlock(new BlockPos(1, 0, 1), Blocks.BEDROCK);
            helper.assertFalse(EarthPower.lift(player, helper.absolutePos(new BlockPos(1, 0, 1)), Direction.UP), "ergueu rocha-matriz");
        }).thenIdle(16).thenExecute(player::stopUsingItem).thenWaitUntil(() -> {
            List<Boulder> rocks = near(helper, Boulder.class);
            helper.assertTrue(rocks.size() == 1 && rocks.getFirst().tier() == Geomancy.Tier.MEDIUM && rocks.getFirst().isRisen() && rocks.getFirst().block().is(Blocks.DIRT), "a rocha: " + rocks);
        }).thenExecute(() -> {
            player.setYRot(0.0F);
            player.setXRot(0.0F);
            player.attack(near(helper, Boulder.class).getFirst());
        }).thenWaitUntil(() -> helper.assertTrue(bear.getHealth() == 16.0F && near(helper, Boulder.class).isEmpty(), "a pedrada: " + bear.getHealth())).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** Agachado, o pulo vira uma coluna que leva o jogador; ela gasta a manopla, que depois se recupera. */
    @GameTest(environment = EARTH, maxTicks = 400)
    public void gauntletRaisesAPillar(GameTestHelper helper) {
        room(helper, Blocks.DIRT);
        ServerPlayer player = guest(helper, 3.5, 3.5);
        ItemStack glove = new ItemStack(EarthItems.GAUNTLET);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), glove);
        double floor = player.getY();
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            player.jumpFromGround();
            helper.assertFalse(EarthPower.busy(player), "subiu sem agachar");
            player.setShiftKeyDown(true);
            player.jumpFromGround();
            helper.assertTrue(EarthPower.busy(player), "não começou a coluna");
        }).thenWaitUntil(() -> {
            List<Pillar> pillars = near(helper, Pillar.class);
            helper.assertTrue(pillars.size() == 1 && pillars.getFirst().height() >= 2.5F && player.getY() > floor + 2.0 && glove.getDamageValue() > 0, "a coluna: " + pillars.size() + " " + player.getY() + " " + glove.getDamageValue());
            player.setShiftKeyDown(false);
        }).thenIdle(3).thenExecute(() -> helper.assertTrue(!EarthPower.busy(player) && !near(helper, Pillar.class).getFirst().isRising(), "não parou"))
                .thenWaitUntil(() -> {
                    // o jogador da prova não faz o próprio tick
                    player.doTick();
                    helper.assertTrue(near(helper, Pillar.class).isEmpty() && near(helper, Pillar.Piece.class).isEmpty() && glove.getDamageValue() == 0, "ficou de pé ou não se recuperou: " + glove.getDamageValue());
                })
                .thenExecute(() -> leave(player)).thenSucceed();
    }

    /** Olhando para baixo ele abre a terra, que se fecha sozinha depois que ele sai. */
    @GameTest(environment = EARTH, maxTicks = 200)
    public void gauntletTunnels(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(x, y, z), y == 1 ? Blocks.STONE : Blocks.DIRT);
        ServerPlayer player = guest(helper, 3.5, 3.5);
        Vec3 top = helper.absoluteVec(new Vec3(3.5, 4.0, 3.5));
        player.snapTo(top.x, top.y, top.z, 0.0F, 90.0F);
        ItemStack glove = new ItemStack(EarthItems.GAUNTLET);
        java.util.function.IntSupplier open = () -> {
            int air = 0;
            for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) for (int y = 1; y <= 3; y++) if (helper.getBlockState(new BlockPos(x, y, z)).isAir()) air++;
            return air;
        };
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, glove);
            helper.assertTrue(glove.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && EarthPower.busy(player), "não mergulhou");
        }).thenWaitUntil(() -> {
            player.setKnownMovement(new Vec3(0.0, -0.8, 0.0));
            helper.assertTrue(open.getAsInt() > 6 && EarthPower.buried(player) && glove.getDamageValue() > 0, "não cavou: " + open.getAsInt() + " " + glove.getDamageValue());
        }).thenExecute(() -> {
            player.stopUsingItem();
            leave(player);
        }).thenWaitUntil(() -> helper.assertTrue(open.getAsInt() == 0 && helper.getBlockState(new BlockPos(3, 1, 3)).is(Blocks.STONE) == !helper.getBlockState(new BlockPos(3, 1, 3)).isAir(), "não se fechou: " + open.getAsInt())).thenSucceed();
    }

    /** O cajado tira três pedras do chão, que partem para onde se olhava. */
    @GameTest(environment = EARTH, maxTicks = 100)
    public void sculptorStaffSlingsRocks(GameTestHelper helper) {
        room(helper, Blocks.STONE);
        ServerPlayer player = guest(helper, 3.5, 1.5);
        Mob bear = dummy(helper, 3.5, 5.8);
        ItemStack staff = new ItemStack(EarthItems.STAFF);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, staff);
            staff.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(near(helper, RockSling.class).size() == 3 && staff.getDamageValue() == 2 && player.getCooldowns().isOnCooldown(staff), "as pedras: " + near(helper, RockSling.class).size());
        }).thenIdle(10).thenExecute(() -> helper.assertTrue(near(helper, RockSling.class).size() == 3 && bear.getHealth() == 30.0F, "partiram cedo"))
                .thenWaitUntil(() -> helper.assertTrue(bear.getHealth() <= 27.0F && near(helper, RockSling.class).isEmpty(), "não acertaram: " + bear.getHealth())).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** O colar no soco, o cinto na Lentidão, as sandálias na queda e o manto na pancada. */
    @GameTest(environment = ROBE, maxTicks = 100)
    public void geomancerArmorHelps(GameTestHelper helper) {
        room(helper, Blocks.DIRT);
        ServerPlayer player = guest(helper, 3.5, 3.5);
        Mob bear = dummy(helper, 5.5, 5.5);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(EarthItems.BEADS));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(EarthItems.BELT));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(EarthItems.SANDALS));
        // o jogador da prova não faz o próprio tick
        for (int i = 1; i < 100; i++) helper.runAfterDelay(i, () -> {
            if (!player.hasDisconnected()) player.doTick();
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == 4.0 && player.getAttributeValue(Attributes.ARMOR) == 10.0, "o colar: " + player.getAttributeValue(Attributes.ATTACK_DAMAGE)))
                .thenExecute(() -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(EarthItems.GAUNTLET))).thenWaitUntil(() -> helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == 9.0, "com a manopla: " + player.getAttributeValue(Attributes.ATTACK_DAMAGE)))
                .thenExecute(() -> {
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                    player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200));
                }).thenWaitUntil(() -> helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == 6.0 && player.getAttributeValue(Attributes.ARMOR) == 14.0 && player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1.0,
                        "com a espada e lento: " + player.getAttributeValue(Attributes.ATTACK_DAMAGE) + " " + player.getAttributeValue(Attributes.ARMOR)))
                .thenExecute(() -> player.removeEffect(MobEffects.SLOWNESS)).thenWaitUntil(() -> helper.assertTrue(player.getAttributeValue(Attributes.ARMOR) == 10.0, "o cinto não soltou")).thenExecute(() -> {
                    player.causeFallDamage(3.0, 1.0F, helper.getLevel().damageSources().fall());
                    helper.assertFalse(player.hasEffect(MobEffects.SPEED), "embalou em queda curta");
                    player.causeFallDamage(5.0, 1.0F, helper.getLevel().damageSources().fall());
                    helper.assertTrue(player.hasEffect(MobEffects.SPEED), "as sandálias não embalaram");
                    player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(EarthItems.ROBE));
                    for (int i = 0; i < 24; i++) {
                        bear.damageCooldownTime = 0;
                        bear.setHealth(30.0F);
                        bear.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
                    }
                }).thenIdle(1).thenExecute(() -> {
                    List<Boulder> rocks = helper.getLevel().getEntitiesOfClass(Boulder.class, player.getBoundingBox().inflate(16.0));
                    helper.assertTrue(!rocks.isEmpty() && rocks.stream().allMatch(rock -> rock.tier() == Geomancy.Tier.SMALL), "o manto: " + rocks.size());
                    leave(player);
                }).thenSucceed();
    }

    /** O gongo ocupa nove blocos, toca de frente, de longe e pela redstone, e cai inteiro. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void gongRings(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 3.5, 1.5);
        ItemStack stack = new ItemStack(MonasteryBlocks.GONG);
        BlockItem item = (BlockItem) stack.getItem();
        item.place(new BlockPlaceContext(on(helper, player, stack, new BlockPos(1, 0, 3))));
        helper.assertTrue(helper.getBlockState(new BlockPos(1, 1, 3)).isAir() && stack.getCount() == 1, "coube dentro da parede");
        item.place(new BlockPlaceContext(on(helper, player, stack, new BlockPos(3, 0, 3))));
        BlockPos base = new BlockPos(3, 1, 3), far = new BlockPos(4, 3, 3);
        int parts = 0;
        for (int x = 2; x <= 4; x++) for (int y = 1; y <= 3; y++) if (helper.getBlockState(new BlockPos(x, y, 3)).is(MonasteryBlocks.GONG_PART)) parts++;
        helper.assertTrue(helper.getBlockState(base).is(MonasteryBlocks.GONG) && parts == 8, "as partes: " + parts);
        MonasteryBlocks.GongEntity gong = helper.getBlockEntity(base, MonasteryBlocks.GongEntity.class);
        BlockPos at = helper.absolutePos(far);
        BlockState part = helper.getBlockState(far);
        part.useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atCenterOf(at), Direction.EAST, at, false));
        helper.assertFalse(gong.isSwinging(), "tocou de lado");
        part.useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
        helper.assertTrue(gong.isSwinging(), "não tocou");
        set(gong, "ticks", -1);
        helper.setBlock(new BlockPos(5, 1, 3), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(gong.isSwinging(), "a redstone não o tocou");
        helper.getLevel().destroyBlock(at, true);
        helper.succeedWhen(() -> {
            for (int x = 2; x <= 4; x++) for (int y = 1; y <= 3; y++) helper.assertTrue(helper.getBlockState(new BlockPos(x, y, 3)).isAir(), "sobrou um pedaço em " + x + " " + y);
            helper.assertTrue(onGround(helper).equals(List.of(MonasteryBlocks.GONG.asItem())), "o que caiu: " + onGround(helper));
        });
    }

    /** O rastelo desenha na areia, os sulcos se emendam em curva, e a que cai volta a ser areia. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void rakeDrawsOnSand(GameTestHelper helper) {
        room(helper, Blocks.SAND);
        Player player = player(helper, 3.5, 1.5);
        ItemStack rake = new ItemStack(EarthItems.SAND_RAKE);
        for (BlockPos pos : List.of(new BlockPos(2, 0, 2), new BlockPos(2, 0, 3), new BlockPos(3, 0, 3))) rake.useOn(on(helper, player, rake, pos));
        BlockState raked = MonasteryBlocks.RAKED_SAND.defaultBlockState();
        helper.assertTrue(rake.getDamageValue() == 3 && helper.getBlockState(new BlockPos(2, 0, 2)) == raked && helper.getBlockState(new BlockPos(2, 0, 3)) == raked.setValue(MonasteryBlocks.RakedSand.SHAPE, MonasteryBlocks.Shape.NORTH_EAST)
                && helper.getBlockState(new BlockPos(3, 0, 3)) == raked.setValue(MonasteryBlocks.RakedSand.SHAPE, MonasteryBlocks.Shape.EAST_WEST), "os sulcos: " + helper.getBlockState(new BlockPos(2, 0, 3)) + " " + helper.getBlockState(new BlockPos(3, 0, 3)));
        helper.assertFalse(rake.useOn(on(helper, player, rake, new BlockPos(3, 0, 3))).consumesAction(), "rastelou duas vezes");
        helper.setBlock(new BlockPos(5, 4, 5), MonasteryBlocks.RED_RAKED_SAND);
        helper.succeedWhen(() -> helper.assertTrue(helper.getBlockState(new BlockPos(5, 1, 5)).is(Blocks.RED_SAND), "não caiu como areia: " + helper.getBlockState(new BlockPos(5, 1, 5))));
    }

    // ---------------------------------------------------------------- o mosteiro

    private static net.mysticalcreatures.world.Monastery monastery(ServerLevel level, int low, int high) {
        var start = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.TEMPLATE_POOL).getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.TEMPLATE_POOL, MysticalCreatures.id("monastery/start")));
        return new net.mysticalcreatures.world.Monastery(new Structure.StructureSettings(net.minecraft.core.HolderSet.empty()), start, low, high);
    }

    /** Quantas peças de cada molde o mosteiro tem. */
    private static java.util.Map<String, Integer> pieces(net.minecraft.world.level.levelgen.structure.StructureStart start) {
        var count = new java.util.TreeMap<String, Integer>();
        start.getPieces().forEach(piece -> count.merge(((net.mysticalcreatures.world.MonasteryPiece) ((net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece) piece).getElement()).getTemplateLocation().getPath().replace("mowz/monastery/", ""), 1, Integer::sum));
        return count;
    }

    private static int sum(java.util.Map<String, Integer> pieces, String names) {
        return pieces.entrySet().stream().filter(entry -> entry.getKey().matches(names)).mapToInt(java.util.Map.Entry::getValue).sum();
    }

    /** O mosteiro desenhado em cima de montanhas de verdade: um pátio, muros, torres e salas mobiliadas, sem passar de onde o jogo constrói. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void monasteryTakesShape(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registries = level.registryAccess();
        var generator = registries.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL).value().overworld().orElseThrow().generator();
        var noise = net.minecraft.world.level.levelgen.RandomState.createForGenerator(registries.lookupOrThrow(net.minecraft.core.registries.Registries.NOISE), 1234L, generator, level);
        var sampler = noise.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED);
        var monastery = registries.lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getValueOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, MysticalCreatures.id("monastery")));
        var biomes = generator.getBiomeSource().createUncachedResolver(noise);
        List<String> wrong = new ArrayList<>();
        int found = 0, bluffs = 0, crowns = 0;
        for (int i = 0; i < 40000 && found < 12; i++) {
            var chunk = new net.minecraft.world.level.ChunkPos((i % 200) * 8, (i / 200) * 8);
            if (!biomes.getNoiseBiome(chunk.x() * 4, 40, chunk.z() * 4).is(net.minecraft.tags.BiomeTags.IS_MOUNTAIN)) continue;
            var start = monastery.generate(net.minecraft.core.Holder.direct(monastery), level.dimension(), registries, generator, generator.getBiomeSource(), sampler, noise, level.getStructureTemplateManager(), 1234L, chunk, level, biome -> monastery.biomes().contains(biome));
            if (start == null) continue;
            found++;
            var pieces = pieces(start);
            BoundingBox box = start.getBoundingBox();
            boolean near = box.minX() >= chunk.getMinBlockX() - 128 && box.maxX() <= chunk.getMaxBlockX() + 128 && box.minZ() >= chunk.getMinBlockZ() - 128 && box.maxZ() <= chunk.getMaxBlockZ() + 128;
            // cada torre e cada sala tem um telhado, e cada lanço de escada tem os dois lados
            boolean whole = sum(pieces, "center") == 1 && sum(pieces, "test_zone") == 1 && sum(pieces, "center_doorway") == 1 && sum(pieces, "center_back.*") == 1
                    && sum(pieces, "tower|tower_top|room_roof_tower") == sum(pieces, "tower_roof") && sum(pieces, "room|room_top") == sum(pieces, "room_roof.*") && sum(pieces, "wall_.*") >= 8;
            boolean furnished = sum(pieces, "interior/(barrels.*|shelf|desk.*|bookshelf.*|dummies.*|statue.*|training.*|punching.*|shrine|weapons|dojo)") >= 5;
            if (!near || !whole || !furnished) wrong.add(chunk + " " + near + whole + furnished + " " + pieces);
            bluffs += sum(pieces, "interior/bluff");
            crowns += sum(pieces, "crown");
        }
        helper.assertTrue(found == 12 && wrong.isEmpty() && bluffs > 12 && crowns > 0, found + " mosteiros, " + bluffs + " ninhos de Rochedo, " + crowns + " coroas; errados: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Construído: o Escultor no pátio, os Rochedos nas salas, gongos inteiros, saque nos baús e nenhum bloco de marcação sobrando. */
    @GameTest(environment = PLACES, maxTicks = 4000)
    public void monasteryStands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var generator = level.getChunkSource().getGenerator();
        var noise = level.getChunkSource().randomState();
        var monastery = monastery(level, -64, 320);
        var chunk = new net.minecraft.world.level.ChunkPos(900, 400);
        net.minecraft.world.level.levelgen.structure.StructureStart start = null;
        // um que tenha de tudo um pouco
        for (long seed = 0; seed < 200; seed++) {
            start = monastery.generate(net.minecraft.core.Holder.direct(monastery), level.dimension(), level.registryAccess(), generator, generator.getBiomeSource(), noise.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED), noise,
                    level.getStructureTemplateManager(), seed, chunk, level, biome -> true);
            var pieces = pieces(start);
            if (sum(pieces, "interior/bluff") > 0 && sum(pieces, "interior/gong") > 0 && sum(pieces, "interior/(shrine|weapons)") > 0 && sum(pieces, "interior/dummies.*") > 0 && sum(pieces, "interior/shelf") > 0 && start.getPieces().size() < 400) break;
        }
        var pieces = pieces(start);
        BoundingBox box = start.getBoundingBox();
        AABB all = new AABB(box.minX(), box.minY() - 8, box.minZ(), box.maxX(), box.maxY(), box.maxZ()).inflate(16.0);
        List<net.minecraft.world.level.ChunkPos> chunks = net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(box.minX() >> 4, box.minZ() >> 4), new net.minecraft.world.level.ChunkPos(box.maxX() >> 4, box.maxZ() >> 4)).toList();
        chunks.forEach(one -> level.setChunkForced(one.x(), one.z(), true));
        var grown = start;
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(chunks.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking), "o mundo ainda carrega")).thenExecute(() -> {
            // o mundo das provas guarda o mosteiro da vez passada
            for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY(), box.minZ() - 4, box.maxX() + 4, box.maxY() + 2, box.maxZ() + 4)) {
                BlockState old = level.getBlockState(pos);
                if (!old.isAir() && !old.is(Blocks.GRASS_BLOCK) && !old.is(Blocks.DIRT) && !old.is(Blocks.STONE) && !old.is(Blocks.BEDROCK)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
            }
            level.getEntitiesOfClass(Entity.class, all, other -> !(other instanceof Player)).forEach(Entity::discard);
            for (var one : chunks) grown.placeInChunk(level, level.structureManager(), generator, level.getRandom(), new BoundingBox(one.getMinBlockX(), level.getMinY(), one.getMinBlockZ(), one.getMaxBlockX(), level.getMaxY() + 1, one.getMaxBlockZ()), one);
        }).thenIdle(20).thenExecute(() -> {
            List<Sculptor> masters = level.getEntitiesOfClass(Sculptor.class, all);
            int bluffs = level.getEntitiesOfClass(Bluff.class, all).size();
            var stands = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, all);
            var frames = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, all);
            var drops = level.getEntitiesOfClass(ItemEntity.class, all).stream().map(drop -> drop.getItem().toString()).toList();
            int gongs = 0, parts = 0, sand = 0, chests = 0, bare = 0, spawners = 0, roots = 0;
            java.util.Set<String> marks = new java.util.TreeSet<>();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY(), box.minZ() - 4, box.maxX() + 4, box.maxY(), box.maxZ() + 4)) {
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) continue;
                if (state.is(MonasteryBlocks.GONG)) gongs++;
                else if (state.is(MonasteryBlocks.GONG_PART)) parts++;
                else if (state.is(MonasteryBlocks.RAKED_SAND)) sand++;
                else if (state.is(Blocks.HANGING_ROOTS)) roots++;
                else if (state.is(Blocks.JIGSAW) || state.is(Blocks.STRUCTURE_BLOCK) || state.is(Blocks.STRUCTURE_VOID) || state.is(Blocks.SPONGE) || state.is(Blocks.PURPUR_STAIRS) || state.is(Blocks.CRIMSON_TRAPDOOR) || state.is(Blocks.BARRIER)) marks.add(state.getBlock().toString());
                else if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity chest) {
                    if (chest.getLootTable() == null) bare++;
                    else if (chest.getLootTable().identifier().equals(MysticalCreatures.id("chests/monastery"))) chests++;
                    else marks.add(chest.getLootTable().toString());
                } else if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SpawnerBlockEntity spawner && spawner.getSpawner().getOrCreateDisplayEntity(level, pos) instanceof Bluff) spawners++;
            }
            String seen = "escultores " + masters.size() + ", rochedos " + bluffs + ", gongos " + gongs + " com " + parts + " partes, areia " + sand + ", baús " + chests + " e " + bare + " sem saque, geradores " + spawners + ", raízes " + roots
                    + ", armaduras " + stands.size() + ", molduras " + frames.stream().map(frame -> frame.getItem().toString()).toList() + ", caídos " + drops + ", marcas " + marks + " em " + box + " " + pieces;
            level.getEntitiesOfClass(Entity.class, all, other -> !(other instanceof Player)).forEach(Entity::discard);
            chunks.forEach(one -> level.setChunkForced(one.x(), one.z(), false));
            helper.assertTrue(masters.size() == 1 && !masters.getFirst().removeWhenFarAway(1000.0) && gongs >= 2 && parts == gongs * 8 && sand > 200 && chests > 0 && bare == sum(pieces, "interior/barrels_1") && roots > 0 && drops.isEmpty() && marks.isEmpty()
                    && bluffs + spawners > 0 && !stands.isEmpty() && !frames.isEmpty() && frames.stream().allMatch(frame -> frame.getItem().is(EarthItems.STAFF)), seen);
        }).thenSucceed();
    }
}
