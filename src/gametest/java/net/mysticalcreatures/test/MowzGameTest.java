package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.*;
import net.mysticalcreatures.item.MowzItems;

/** As criaturas do Mowzie's Mobs (fatias 19 e 20): números, golpes, truques, itens e covis. */
public class MowzGameTest {
    private static final String CALM = "mysticalcreatures:mowz", DAY = "mysticalcreatures:mowz_day", NIGHT = "mysticalcreatures:mowz_night", GUEST = "mysticalcreatures:mowz_guest", STRUCTURES = "mysticalcreatures:structures";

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
        mob.removeFreeWill();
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
        Object[][] table = {{"ferrous_wroughtnaut", 40.0, 30.0, 0.7, 0.0, 2.5, 3.5}, {"frostmaw", 250.0, 10.0, 0.3, 0.0, 4.0, 4.0}};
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
        Object[][] table = {{"ferrous_wroughtnaut", "ferrous_wroughtnaut", Set.of(MowzItems.WROUGHT_AXE, MowzItems.WROUGHT_HELMET)}, {"frostmaw", "frostmaw", Set.of(MowzItems.ICE_CRYSTAL)}};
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
    @GameTest(environment = CALM, maxTicks = 60)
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
    @GameTest(environment = CALM, maxTicks = 100)
    public void frostmawBreathFreezes(GameTestHelper helper) {
        Frostmaw maw = puppet(helper, "frostmaw", 2.5, 2.5);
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

    @GameTest(environment = CALM, maxTicks = 80)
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
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(far.getHealth() < 30.0F, "a onda de choque não chegou");
            helper.succeed();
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
        Object[][] table = {{"frostmaw_spawn", "frostmaw_spawns", 25, 8, Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA}, {"wrought_chamber", "wrought_chambers", 15, 5, Biomes.PLAINS, Biomes.OCEAN}};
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
}
