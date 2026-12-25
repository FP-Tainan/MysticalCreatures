package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.prim.*;
import net.mysticalcreatures.item.PrimItems;
import net.mysticalcreatures.world.MimicChests;

/** As 23 criaturas do Primitive Mobs (fatias 17 e 18): números, golpes, truques, comércio e itens. */
public class PrimGameTest {
    private static final String CALM = "mysticalcreatures:prim", DAY = "mysticalcreatures:prim_day", NIGHT = "mysticalcreatures:prim_night", SUPPORT = "mysticalcreatures:prim_support", GUEST = "mysticalcreatures:prim_guest", GROVE = "mysticalcreatures:prim_grove";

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

    private static void set(Object target, String name, int value) {
        try {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.setInt(target, value);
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
        Object[][] table = {{"trollager", 50.0, 8.0, 0.23, 0.0, 2.25, 3.0}, {"primitive_goblin", 20.0, 3.0, 0.23, 0.0, 0.6, 1.95}, {"harpy", 20.0, 3.0, 0.2, 0.0, 0.8, 1.0}, {"flame_spewer", 20.0, 6.0, 0.23, 0.0, 1.0, 1.25},
                {"bewitched_tome", 20.0, 2.0, 0.23, 0.0, 0.5, 1.0}, {"primitive_mimic", 40.0, 7.0, 0.4, 10.0, 0.9, 0.9}, {"blazing_juggernaut", 20.0, 5.0, 0.23, 0.0, 0.6, 1.95}, {"void_eye", 15.0, 5.0, 0.3, 0.0, 0.6, 0.6},
                {"mother_spider", 30.0, 4.0, 0.3, 0.0, 1.4, 0.9}, {"baby_spider", 8.0, 2.0, 0.3, 0.0, 0.5, 0.3}, {"rocket_creeper", 20.0, 2.0, 0.35, 0.0, 0.6, 1.7}, {"festive_creeper", 20.0, 2.0, 0.35, 0.0, 0.6, 1.7},
                {"support_creeper", 20.0, 2.0, 0.25, 0.0, 0.6, 1.7}, {"lost_miner", 20.0, 0.0, 0.5, 0.0, 0.6, 1.95}, {"traveling_merchant", 20.0, 0.0, 0.5, 0.0, 0.6, 1.95}, {"sheepman", 20.0, 0.0, 0.5, 0.0, 0.6, 1.95},
                {"filch_lizard", 8.0, 0.0, 0.25, 0.0, 0.6, 0.3}, {"grovesprite", 20.0, 3.0, 0.23, 0.0, 0.5, 1.0}, {"skeleton_warrior", 25.0, 2.0, 0.25, 0.0, 0.6, 1.99}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            if (!(mob instanceof PrimCreature)) wrong.add(row[0] + ": classe");
            double[] got = {mob.getAttributeBaseValue(Attributes.MAX_HEALTH), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ARMOR), mob.getBbWidth(), mob.getBbHeight()};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            near(helper, PrimCreature.class).forEach(Entity::discard);
        }
        for (String id : List.of("flame_spewer", "blazing_juggernaut", "festive_creeper")) if (!Kind.byId(id).type().fireImmune()) wrong.add(id + " queima");
        // a gosma de tamanho n tem n² de vida e n vezes o corpo
        for (String id : List.of("brain_slime", "treasure_slime")) {
            PrimSlime slime = still(helper, id, 3.5, 3.5);
            slime.setSize(4, true);
            if (slime.getHealth() != 16.0F || slime.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) != 4.0 || Math.abs(slime.getBbWidth() - 2.08) > 1.0E-3) wrong.add(id + ": " + slime.getHealth() + ", " + slime.getBbWidth());
            slime.discard();
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void lootMatchesTheOriginal(GameTestHelper helper) {
        Player killer = player(helper, 2, 2);
        Object[][] table = {{"trollager", "trollager", Set.of(Items.OBSIDIAN, Items.EMERALD, Items.GOLDEN_APPLE)}, {"trollager", "trollager_stone", Set.of(Items.STONE)}, {"primitive_goblin", "primitive_goblin", Set.of(Items.IRON_INGOT, Items.EMERALD)},
                {"flame_spewer", "flame_spewer", Set.of(Items.GUNPOWDER, Items.DIAMOND)}, {"blazing_juggernaut", "blazing_juggernaut", Set.of(Items.BLAZE_POWDER, Items.BLAZE_ROD)}, {"void_eye", "void_eye", Set.of(Items.COAL, Items.ENDER_EYE)},
                {"mother_spider", "mother_spider", Set.of(Items.STRING, Items.SPIDER_EYE, PrimItems.SPIDER_EGG)}, {"lily_lurker", "lily_lurker", Set.of(Items.LILY_PAD, Items.SLIME_BALL)}, {"skeleton_warrior", "skeleton_warrior", Set.of(Items.BONE, Items.ARROW)}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            Set<Item> got = loot(helper, mob, (String) row[1], killer);
            if (!got.equals(row[2])) wrong.add(row[1] + ": " + got);
            near(helper, PrimCreature.class).forEach(Entity::discard);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** O que cada uma lembra depois de gravada. */
    @GameTest(environment = CALM)
    public void savedStateComesBack(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Trollager troll = still(helper, "trollager", 3.5, 3.5);
        troll.setStone(true);
        if (!reloaded(helper, troll).isStone()) wrong.add("troll de pedra");
        BrainSlime brain = still(helper, "brain_slime", 3.5, 3.5);
        brain.setSize(2, true);
        brain.setSaturation(7);
        BrainSlime brainCopy = reloaded(helper, brain);
        if (brainCopy.size() != 2 || brainCopy.saturation() != 7) wrong.add("gosma: " + brainCopy.size() + ", " + brainCopy.saturation());
        ChestMimic mimic = still(helper, "primitive_mimic", 3.5, 3.5);
        mimic.lightFuse();
        if (!reloaded(helper, mimic).isFused()) wrong.add("mímico aceso");
        BabySpider baby = still(helper, "baby_spider", 3.5, 3.5);
        baby.setGrowth(3);
        baby.setEyes(DyeColor.LIME);
        BabySpider babyCopy = reloaded(helper, baby);
        if (babyCopy.growth() != 3 || babyCopy.eyes() != DyeColor.LIME) wrong.add("filhote: " + babyCopy.growth() + ", " + babyCopy.eyes());
        PrimCreeper creeper = still(helper, "support_creeper", 3.5, 3.5);
        creeper.setPowered(true);
        creeper.setBaby(true);
        PrimCreeper creeperCopy = reloaded(helper, creeper);
        if (!creeperCopy.isPowered() || !creeperCopy.isBaby()) wrong.add("creeper");
        Sheepman sheepman = still(helper, "sheepman", 3.5, 3.5);
        sheepman.setCareer(2);
        use(sheepman, player(helper, 3, 3), new ItemStack(Items.SHEARS));
        int offers = sheepman.getOffers().size();
        Sheepman sheepmanCopy = reloaded(helper, sheepman);
        if (sheepmanCopy.career() != 2 || !sheepmanCopy.isSheared() || sheepmanCopy.getOffers().size() != offers) wrong.add("homem-ovelha");
        GroveSprite sprite = still(helper, "grovesprite", 3.5, 3.5);
        sprite.setTree(Blocks.CHERRY_LOG.defaultBlockState(), Blocks.CHERRY_LEAVES.defaultBlockState(), BlockPos.ZERO);
        sprite.burnToCinder();
        GroveSprite spriteCopy = reloaded(helper, sprite);
        if (!spriteCopy.isCinder() || !spriteCopy.log().is(Blocks.CHERRY_LOG) || !spriteCopy.leaves().is(Blocks.CHERRY_LEAVES)) wrong.add("espírito");
        helper.assertTrue(wrong.isEmpty(), "não voltou: " + String.join("; ", wrong));
        helper.succeed();
    }

    // ---------------------------------------------------------------- troll, goblin e harpia

    @GameTest(environment = DAY, maxTicks = 80, skyAccess = true)
    public void trollTurnsToStoneInTheSun(GameTestHelper helper) {
        Skylight.settle(helper);
        Trollager bare = puppet(helper, "trollager", 1.5, 1.5), helmeted = puppet(helper, "trollager", 6.5, 1.5), helped = puppet(helper, "trollager", 4.0, 6.0);
        helmeted.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        call(helped, "support");
        Player player = player(helper, 2, 3);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(bare.isStone(), "o sol não petrificou");
            helper.assertTrue(!helmeted.isStone() && !helped.isStone(), "petrificou de capacete ou com o creeper de apoio");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            helper.assertFalse(bare.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 6.0F), "a espada feriu a pedra");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(bare.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 6.0F), "a picareta não feriu a pedra");
            bare.setPermanentlyInvulnerable(false);
            bare.damageCooldownTime = 0;
            kill(helper, bare, player);
            helper.assertTrue(onGround(helper).equals(List.of(Items.STONE)), "a estátua largou " + onGround(helper));
            helper.succeed();
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 120)
    public void trollThrowsTheGround(GameTestHelper helper) {
        room(helper);
        Trollager troll = puppet(helper, "trollager", 2.2, 2.2);
        Mob bear = dummy(helper, 5.5, 5.5);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(troll.grabbed().is(Blocks.BEDROCK), "ele não viu o chão: " + troll.grabbed());
            call(troll, "toss", helper.getLevel(), bear);
            helper.assertTrue(near(helper, ThrownGround.class).size() == 1, "não arremessou");
        });
        helper.succeedWhen(() -> helper.assertTrue(bear.getHealth() == 20.0F, "o bloco tira 10, e a vida é " + bear.getHealth()));
    }

    /** Uma em cada quatro investidas começa pela martelada: a prova espera a pancada sair. */
    /** Com um goblin nas costas o troll continua andando e batendo. */
    @GameTest(environment = NIGHT, maxTicks = 400)
    public void riddenTrollStillFights(GameTestHelper helper) {
        room(helper);
        Trollager troll = born(helper, "trollager", 2.2, 2.2);
        Mob bear = dummy(helper, 4.6, 4.6);
        if (!troll.isVehicle()) puppet(helper, "primitive_goblin", 2.2, 2.2).startRiding(troll, true, false);
        helper.succeedWhen(() -> {
            helper.assertTrue(troll.isVehicle(), "o goblin desceu");
            if (troll.getTarget() != bear) troll.setTarget(bear);
            helper.assertTrue(bear.getHealth() < 30.0F, "não bateu: " + troll.state());
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 600)
    public void trollSwingsAndSmashes(GameTestHelper helper) {
        room(helper);
        Trollager troll = born(helper, "trollager", 2.2, 2.2);
        Mob bear = dummy(helper, 4.6, 4.6);
        troll.setTarget(bear);
        Set<Integer> seen = new HashSet<>();
        float[] lowest = {30.0F};
        helper.onEachTick(() -> {
            // o fim da tarde ainda o faz pedra por um instante, e aí ele larga o alvo
            if (troll.getTarget() != bear && !troll.isNoAi()) troll.setTarget(bear);
            // o urso não morre antes da hora, e o que conta é a pancada, não a martelada
            if (troll.state() != Trollager.SWING && troll.state() != Trollager.SWING_END) bear.setHealth(30.0F);
            else lowest[0] = Math.min(lowest[0], bear.getHealth());
            seen.add(troll.state());
        });
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(seen.contains(Trollager.SWING) && seen.contains(Trollager.SWING_END), "gestos: " + seen + ", viveu " + troll.tickCount + " ticks, pedra " + troll.isStone() + ", alvo " + troll.getTarget() + ", em " + helper.relativeVec(troll.position()));
            helper.assertTrue(lowest[0] <= 22.0F, "a pancada tira 8, e a vida é " + lowest[0]);
        }).thenExecute(() -> {
            troll.removeFreeWill();
            bear.setHealth(30.0F);
            bear.damageCooldownTime = 0;
            face(troll, bear);
            call(troll, "smash", helper.getLevel());
            helper.assertTrue(bear.getHealth() < 30.0F, "a martelada não feriu");
        }).thenSucceed();
    }

    @GameTest(environment = CALM)
    public void goblinMaceWearsArmor(GameTestHelper helper) {
        PrimGoblin goblin = still(helper, "primitive_goblin", 3.5, 3.5);
        helper.assertTrue(goblin.getMainHandItem().is(PrimItems.GOBLIN_MACE), "o goblin nasceu com " + goblin.getMainHandItem());
        Mob victim = helper.spawn(EntityTypes.ZOMBIE, new Vec3(5.5, 1, 3.5));
        victim.setNoAi(true);
        victim.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        PrimItems.GOBLIN_MACE.hurtEnemy(new ItemStack(PrimItems.GOBLIN_MACE), victim, goblin);
        ItemStack plate = victim.getItemBySlot(EquipmentSlot.CHEST);
        helper.assertTrue(plate.getDamageValue() == plate.getMaxDamage() / 10, "a peça gastou " + plate.getDamageValue());
        helper.succeed();
    }

    @GameTest(environment = CALM, maxTicks = 240, skyAccess = true)
    public void harpyLiftsAndDrops(GameTestHelper helper) {
        Harpy one = puppet(helper, "harpy", 2.0, 3.5), two = puppet(helper, "harpy", 6.0, 3.5);
        Mob high = helper.spawn(EntityTypes.PIG, new Vec3(2.0, 1, 3.5)), low = helper.spawn(EntityTypes.PIG, new Vec3(6.0, 1, 3.5));
        high.removeFreeWill();
        low.removeFreeWill();
        double ground = high.getY();
        call(one, "grab", high);
        call(two, "grab", low);
        helper.assertTrue(high.getVehicle() == one && low.getVehicle() == two, "não agarrou");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(low.getY() > ground + 2.0 && low.getY() < two.getY(), "não subiu com a presa embaixo: " + (low.getY() - ground));
            two.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
            helper.assertTrue(low.getVehicle() == null, "ferida, não soltou");
        });
        double[] top = {0.0};
        helper.onEachTick(() -> top[0] = Math.max(top[0], high.getY() - ground));
        helper.succeedWhen(() -> helper.assertTrue(high.getVehicle() == null && top[0] > Harpy.DROP_HEIGHT - 3.0, "largou a " + top[0] + " blocos"));
    }

    // ---------------------------------------------------------------- gosmas

    @GameTest(environment = CALM, maxTicks = 80)
    public void brainSlimeFeedsOnHeads(GameTestHelper helper) {
        room(helper);
        BrainSlime eater = puppet(helper, "brain_slime", 2.0, 2.0), stopped = puppet(helper, "brain_slime", 5.5, 1.5), picky = puppet(helper, "brain_slime", 1.5, 5.5), full = puppet(helper, "brain_slime", 5.5, 5.5);
        eater.setSize(1, true);
        stopped.setSize(2, true);
        picky.setSize(1, true);
        full.setSize(1, true);
        full.setSaturation(BrainSlime.GROWN - 5);
        Mob bear = dummy(helper, 2.0, 2.0), villager = helper.spawn(EntityTypes.VILLAGER, new Vec3(5.5, 1, 1.5)), zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
        villager.setNoAi(true);
        villager.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.setNoAi(true);
        // sem isto o sol às vezes o queimava antes da conferência
        zombie.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400));
        call(eater, "latch", bear);
        call(stopped, "latch", villager);
        call(picky, "latch", zombie);
        helper.assertTrue(eater.getVehicle() == bear, "não subiu na cabeça");
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(bear.getHealth() == 24.0F && eater.saturation() == 1 && eater.getVehicle() == bear, "sugou " + (30.0F - bear.getHealth()) + ", saciedade " + eater.saturation());
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() && villager.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() == 1, "o capacete não segurou");
            helper.assertTrue(picky.getVehicle() == null && zombie.getHealth() == zombie.getMaxHealth(), "sugou um morto-vivo: em " + picky.getVehicle() + ", vida dele " + zombie.getHealth());
            helper.assertTrue(full.size() == 2 && full.saturation() < BrainSlime.FULL, "saciada, não cresceu: " + full.size());
            eater.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 0.1F);
            helper.assertTrue(eater.getVehicle() == null, "ferida, não largou");
            helper.succeed();
        });
    }

    /** Num jogador também, que o jogo por regra não deixa ninguém montar; ferida, ela o larga. */
    @GameTest(environment = GUEST, maxTicks = 2000)
    public void brainSlimeFeedsOnPlayers(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 3.5, 3.5);
        BrainSlime eater = puppet(helper, "brain_slime", 2.0, 2.0);
        eater.setSize(1, true);
        helper.startSequence().thenWaitUntil(() -> {
            if (eater.getVehicle() == null) call(eater, "latch", player);
            helper.assertTrue(eater.getVehicle() == player && player.getHealth() < player.getMaxHealth(), "em " + eater.getVehicle() + ", vida " + player.getHealth());
        }).thenExecute(() -> {
            eater.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 0.1F);
            helper.assertTrue(eater.getVehicle() == null, "ferida, não largou");
            player.level().getServer().getPlayerList().remove(player);
        }).thenSucceed();
    }

    @GameTest(environment = CALM, maxTicks = 80)
    public void treasureSlimeCarriesItsPrize(GameTestHelper helper) {
        room(helper);
        TreasureSlime small = still(helper, "treasure_slime", 1.5, 1.5), big = still(helper, "treasure_slime", 4.5, 4.5);
        Player player = player(helper, 2, 2);
        small.setTreasure(new ItemStack(Items.SADDLE));
        small.setSize(1, true);
        big.setTreasure(new ItemStack(Items.DIAMOND));
        big.setSize(4, true);
        kill(helper, small, player);
        kill(helper, big, player);
        helper.assertTrue(onGround(helper).equals(List.of(Items.SADDLE)), "largou " + onGround(helper));
        helper.runAfterDelay(30, () -> {
            List<TreasureSlime> pieces = near(helper, TreasureSlime.class);
            helper.assertTrue(pieces.size() >= 2 && pieces.stream().allMatch(piece -> piece.size() == 2 && piece.getMainHandItem().is(Items.DIAMOND)), "dividiu-se em " + pieces.size());
            pieces.forEach(Entity::discard);
            TreasureSlime pet = still(helper, "treasure_slime", 3.5, 3.5);
            pet.setTreasure(ItemStack.EMPTY);
            use(pet, player, new ItemStack(Items.SLIME_BALL));
            helper.assertTrue(pet.isOwnedBy(player) && pet.getMaxHealth() == 20.0F, "não domou");
            use(pet, player, new ItemStack(Items.EMERALD));
            helper.assertTrue(pet.getMainHandItem().is(Items.EMERALD) && player.getMainHandItem().isEmpty(), "não guardou");
            use(pet, player, ItemStack.EMPTY);
            helper.assertTrue(pet.isOrderedToSit(), "não sentou");
            // nascida pelo caminho de sempre, tem algo dentro quase sempre
            int filled = 0;
            for (int i = 0; i < 40; i++) {
                TreasureSlime wild = still(helper, "treasure_slime", 3.5, 3.5);
                if (!wild.getMainHandItem().isEmpty()) filled++;
                wild.discard();
            }
            helper.assertTrue(filled >= 28, "só " + filled + " de 40 com tesouro");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- lava, água e feitiço

    @GameTest(environment = NIGHT, maxTicks = 400)
    public void flameSpewerBurstsFromTheLava(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), x <= 3 && z <= 3 ? Blocks.LAVA : Blocks.BEDROCK);
        FlameSpewer mob = born(helper, "flame_spewer", 2.5, 2.5);
        Mob bear = helper.spawn(EntityTypes.POLAR_BEAR, new Vec3(5.5, 2, 5.5));
        bear.setNoAi(true);
        FlameSpewer dry = puppet(helper, "flame_spewer", 1.5, 5.5);
        dry.setPos(helper.absoluteVec(new Vec3(1.5, 2, 5.5)));
        mob.setTarget(bear);
        boolean[] seen = new boolean[2];
        helper.onEachTick(() -> {
            if (!near(helper, FlameSpit.class).isEmpty()) seen[0] = true;
            if (mob.isSpewing() && !seen[1]) seen[1] = !mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(bear), 1.0F);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0] && seen[1], "cuspiu: " + seen[0] + ", aceso não se fere: " + seen[1]);
            helper.assertTrue(bear.getHealth() < 30.0F, "não acertou");
            helper.assertTrue(mob.getHealth() == 20.0F && dry.getHealth() < 20.0F, "na lava " + mob.getHealth() + ", no seco " + dry.getHealth());
        });
    }

    @GameTest(environment = CALM, maxTicks = 60)
    public void hauntedToolIsItsTool(GameTestHelper helper) {
        HauntedTool pick = still(helper, "haunted_tool", 2.5, 2.5), wood = still(helper, "haunted_tool", 5.5, 2.5), empty = puppet(helper, "haunted_tool", 2.5, 5.5);
        helper.assertTrue(!pick.getMainHandItem().isEmpty(), "nasceu sem ferramenta");
        pick.possess(new ItemStack(Items.DIAMOND_PICKAXE));
        wood.possess(new ItemStack(Items.WOODEN_SWORD));
        helper.assertTrue(pick.getMaxHealth() == 100.0F && Math.abs(wood.getMaxHealth() - 5.9F) < 0.01F, "vidas " + pick.getMaxHealth() + " e " + wood.getMaxHealth());
        kill(helper, pick, player(helper, 2, 2));
        List<ItemEntity> drops = near(helper, ItemEntity.class);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(Items.DIAMOND_PICKAXE) && drops.getFirst().getItem().isDamaged(), "largou " + onGround(helper));
        empty.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(empty.isRemoved(), "sem ferramenta, ficou no mundo");
            helper.succeed();
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 160)
    public void lurkerHidesAsALilyPad(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) for (int y = 1; y <= 2; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        LilyLurker lurker = born(helper, "lily_lurker", 2.5, 2.5);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(lurker.isDisguised(), "não ficou disfarçado");
            helper.assertTrue(lurker.getY() - helper.absolutePos(BlockPos.ZERO).getY() > 1.4, "não subiu à flor d'água");
            Mob bear = dummy(helper, 3.5, 2.5);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(!lurker.isDisguised() && lurker.getTarget() == bear, "não acordou com a presa ao lado");
                bear.discard();
                lurker.setTarget(null);
                set(lurker, "calm", 249);
                helper.succeedWhen(() -> helper.assertTrue(lurker.isDisguised(), "não voltou a se disfarçar"));
            });
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 160)
    public void voidEyeStaresUntilItHurts(GameTestHelper helper) {
        room(helper);
        VoidEye eye = born(helper, "void_eye", 2.5, 2.5);
        Mob bear = dummy(helper, 5.5, 5.5);
        eye.setTarget(bear);
        helper.runAfterDelay(30, () -> helper.assertTrue(eye.victim() == bear && eye.sees() && bear.getHealth() == 30.0F, "ainda não mira: " + eye.victim()));
        helper.succeedWhen(() -> {
            helper.assertTrue(bear.hasEffect(MobEffects.BLINDNESS) && bear.hasEffect(MobEffects.MINING_FATIGUE) && bear.hasEffect(MobEffects.HUNGER), "sem os efeitos");
            helper.assertTrue(bear.getHealth() == 25.0F, "a vida é " + bear.getHealth());
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 200)
    public void tomeAndJuggernautStrike(GameTestHelper helper) {
        room(helper);
        for (int z = 1; z <= 6; z++) for (int y = 1; y <= 6; y++) helper.setBlock(new BlockPos(3, y, z), Blocks.BEDROCK);
        BewitchedTome tome = born(helper, "bewitched_tome", 1.5, 1.5);
        BlazingJuggernaut juggernaut = born(helper, "blazing_juggernaut", 5.5, 1.5);
        Mob first = dummy(helper, 1.9, 5.5), second = dummy(helper, 5.4, 5.5);
        tome.setTarget(first);
        juggernaut.setTarget(second);
        helper.succeedWhen(() -> helper.assertTrue(first.getHealth() < 30.0F && second.getHealth() < 30.0F, "tomo " + first.getHealth() + ", colosso " + second.getHealth()));
    }

    // ---------------------------------------------------------------- baús

    @GameTest(environment = CALM, maxTicks = 100)
    public void markedChestsHideAMimic(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 2, 2);
        BlockPos pos = new BlockPos(3, 1, 3), far = new BlockPos(5, 1, 5);
        helper.setBlock(pos, Blocks.CHEST);
        helper.setBlock(far, Blocks.CHEST);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PrimItems.MIMIC_ORB));
        helper.assertTrue(open(helper, player, pos) == InteractionResult.SUCCESS && player.getMainHandItem().isEmpty(), "o orbe não marcou");
        helper.assertBlockPresent(Blocks.CHEST, pos);
        open(helper, player, pos);
        List<ChestMimic> mimics = near(helper, ChestMimic.class);
        helper.assertTrue(mimics.size() == 1 && !mimics.getFirst().isFused(), "saíram " + mimics.size() + " mímicos");
        helper.assertBlockPresent(Blocks.AIR, pos);
        ChestBlockEntity chest = helper.getBlockEntity(far, ChestBlockEntity.class);
        MimicChests.spring(helper.getLevel(), helper.absolutePos(far), chest, 2, false);
        helper.assertTrue(chest.getLootTable() == MimicChests.TREASURE, "o tesouro é " + chest.getLootTable());
        chest.setLootTable(null);
        MimicChests.spring(helper.getLevel(), helper.absolutePos(far), chest, 1, false);
        helper.assertTrue(chest.getLootTable() == MimicChests.TRAP && near(helper, Mob.class).size() > 1, "a armadilha não soltou ninguém");
        near(helper, Mob.class).stream().filter(mob -> !(mob instanceof ChestMimic)).forEach(Entity::discard);
        // o de pavio aceso explode e some
        ChestMimic mimic = mimics.getFirst();
        Mob bear = dummy(helper, 4.5, 3.5);
        mimic.lightFuse();
        helper.runAfterDelay(ChestMimic.FUSE - 10, () -> helper.assertTrue(mimic.isAlive() && bear.getHealth() == 30.0F, "explodiu antes da hora"));
        helper.runAfterDelay(ChestMimic.FUSE + 5, () -> {
            helper.assertTrue(mimic.isRemoved() && bear.getHealth() < 30.0F, "não explodiu");
            helper.succeed();
        });
    }

    private static InteractionResult open(GameTestHelper helper, Player player, BlockPos pos) {
        try {
            var open = MimicChests.class.getDeclaredMethod("open", Player.class, net.minecraft.world.level.Level.class, InteractionHand.class, BlockPos.class);
            open.setAccessible(true);
            return (InteractionResult) open.invoke(null, player, helper.getLevel(), InteractionHand.MAIN_HAND, helper.absolutePos(pos));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    // ---------------------------------------------------------------- aranhas

    @GameTest(environment = NIGHT, maxTicks = 60)
    public void motherSpiderAvengesHerBabies(GameTestHelper helper) {
        room(helper);
        MotherSpider mother = puppet(helper, "mother_spider", 3.5, 3.5);
        helper.runAfterDelay(3, () -> {
            List<BabySpider> babies = near(helper, BabySpider.class);
            helper.assertTrue(babies.size() >= 4 && babies.size() <= 6 && babies.stream().allMatch(baby -> baby.mother() == mother), "nasceram " + babies.size());
            helper.assertTrue(mother.getFirstPassenger() instanceof BabySpider, "nenhuma nas costas");
            helper.assertFalse(mother.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(babies.getFirst()), 2.0F), "o filhote feriu a mãe");
            babies.getFirst().hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(dummy(helper, 1.5, 1.5)), 1.0F);
            helper.assertTrue(mother.isAngry(), "não ficou furiosa");
        });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(mother.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) == 6.0, "a mordida furiosa é 6");
            helper.succeed();
        });
    }

    @GameTest(environment = CALM)
    public void babySpiderGrowsIntoAMount(GameTestHelper helper) {
        Player player = player(helper, 2, 2);
        BabySpider newborn = still(helper, "baby_spider", 2.5, 5.5), baby = still(helper, "baby_spider", 3.5, 3.5);
        use(newborn, player, new ItemStack(PrimItems.SPIDER_EGGSHELL));
        helper.assertTrue(newborn.isRemoved() && player.getInventory().contains(new ItemStack(PrimItems.SPIDER_EGG)), "não voltou ao ovo");
        baby.tame(player);
        for (int i = 0; i < BabySpider.GROWN; i++) use(baby, player, new ItemStack(Items.FERMENTED_SPIDER_EYE));
        helper.assertTrue(baby.growth() == BabySpider.GROWN && baby.getMaxHealth() == 30.0F && Math.abs(baby.getBbWidth() - 1.5F) < 1.0E-3, "cresceu até " + baby.growth() + ", largura " + baby.getBbWidth());
        DyeColor dye = baby.eyes() == DyeColor.RED ? DyeColor.BLUE : DyeColor.RED;
        use(baby, player, new ItemStack(Items.DYE.pick(dye)));
        helper.assertTrue(baby.eyes() == dye, "os olhos ficaram " + baby.eyes());
        player.setShiftKeyDown(true);
        use(baby, player, ItemStack.EMPTY);
        helper.assertTrue(baby.isOrderedToSit() && player.getVehicle() == null, "agachado, ela senta");
        player.setShiftKeyDown(false);
        use(baby, player, ItemStack.EMPTY);
        helper.assertTrue(player.getVehicle() == baby, "não levou o dono");
        player.stopRiding();
        helper.succeed();
    }

    // ---------------------------------------------------------------- creepers e esqueleto

    @GameTest(environment = NIGHT, maxTicks = 200)
    public void rocketCreeperFlies(GameTestHelper helper) {
        room(helper);
        RocketCreeper wild = born(helper, "rocket_creeper", 2.0, 2.0);
        Mob bear = dummy(helper, 4.0, 4.0);
        wild.setTarget(bear);
        boolean[] flew = {false};
        helper.onEachTick(() -> flew[0] |= wild.isRocket());
        helper.succeedWhen(() -> helper.assertTrue(flew[0] && wild.isRemoved() && bear.getHealth() < 30.0F, "voou: " + flew[0] + ", sumiu: " + wild.isRemoved() + ", vida " + bear.getHealth()));
    }

    @GameTest(environment = NIGHT, maxTicks = 120)
    public void tameRocketSurvivesItsLanding(GameTestHelper helper) {
        room(helper);
        RocketCreeper pet = puppet(helper, "rocket_creeper", 2.0, 2.0);
        Mob bear = dummy(helper, 4.0, 4.0);
        pet.tame(player(helper, 1, 1));
        helper.runAfterDelay(3, () -> call(pet, "launch", bear));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(pet.isAlive() && !pet.isRocket() && pet.getHealth() == 19.0F, "vida " + pet.getHealth());
            helper.assertTrue(bear.getHealth() < 30.0F, "não feriu o alvo");
            helper.succeed();
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 160)
    public void festiveCreeperTossesTnt(GameTestHelper helper) {
        room(helper);
        FestiveCreeper creeper = born(helper, "festive_creeper", 1.5, 1.5);
        Mob bear = dummy(helper, 5.0, 5.0);
        creeper.setTarget(bear);
        boolean[] seen = {false};
        helper.onEachTick(() -> seen[0] |= !near(helper, SmallTnt.class).isEmpty());
        helper.succeedWhen(() -> helper.assertTrue(seen[0] && bear.getHealth() < 30.0F && creeper.isAlive(), "TNT: " + seen[0] + ", vida " + bear.getHealth()));
    }

    @GameTest(environment = SUPPORT, maxTicks = 100)
    public void supportCreeperHelpsMonsters(GameTestHelper helper) {
        room(helper);
        born(helper, "support_creeper", 1.5, 1.5);
        Mob zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(5.0, 1, 5.0));
        zombie.setNoAi(true);
        helper.succeedWhen(() -> helper.assertTrue(zombie.hasEffect(MobEffects.STRENGTH) && zombie.hasEffect(MobEffects.SPEED) && zombie.hasEffect(MobEffects.FIRE_RESISTANCE), "sem ajuda"));
    }

    @GameTest(environment = NIGHT, maxTicks = 80)
    public void creeperFuseAndLightning(GameTestHelper helper) {
        room(helper);
        SupportCreeper creeper = puppet(helper, "support_creeper", 2.5, 2.5);
        FestiveCreeper charged = still(helper, "festive_creeper", 5.5, 5.5);
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        charged.thunderHit(helper.getLevel(), bolt);
        helper.assertTrue(charged.isPowered(), "o raio não carregou");
        call(creeper, "support", helper.getLevel(), puppet(helper, "rocket_creeper", 5.5, 1.5));
        helper.assertTrue(near(helper, RocketCreeper.class).getFirst().isPowered(), "o de apoio não carregou o outro");
        near(helper, RocketCreeper.class).forEach(Entity::discard);
        use(creeper, player(helper, 2, 2), new ItemStack(Items.FLINT_AND_STEEL));
        helper.assertTrue(creeper.isIgnited(), "não acendeu");
        helper.runAfterDelay(PrimCreeper.FUSE + 5, () -> {
            helper.assertTrue(creeper.isRemoved(), "não explodiu");
            helper.succeed();
        });
    }

    @GameTest(environment = CALM, maxTicks = 60)
    public void thrownEggsHatchPets(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 2, 2);
        List<Item> eggs = List.of(PrimItems.SPIDER_EGG, PrimItems.MYSTERY_EGG_1, PrimItems.MYSTERY_EGG_2, PrimItems.MYSTERY_EGG_3);
        for (int i = 0; i < eggs.size(); i++) {
            ThrownPetEgg egg = new ThrownPetEgg(helper.getLevel(), player, new ItemStack(eggs.get(i)));
            egg.setPos(helper.absoluteVec(new Vec3(1.5 + i % 2 * 4.0, 2.5, 1.5 + i / 2 * 4.0)));
            egg.setDeltaMovement(0.0, -0.4, 0.0);
            helper.getLevel().addFreshEntity(egg);
        }
        helper.runAfterDelay(20, () -> {
            for (Class<? extends Creature> type : List.of(BabySpider.class, FestiveCreeper.class, SupportCreeper.class, RocketCreeper.class)) {
                List<? extends Creature> pets = near(helper, type);
                helper.assertTrue(pets.size() == 1 && pets.getFirst().isOwnedBy(player) && (!(pets.getFirst() instanceof PrimCreeper creeper) || creeper.isBaby()), type.getSimpleName() + ": " + pets.size());
            }
            helper.assertTrue(onGround(helper).contains(PrimItems.SPIDER_EGGSHELL), "sem a casca");
            helper.succeed();
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 200)
    public void skeletonSwapsBowAndSword(GameTestHelper helper) {
        room(helper);
        SkeletonWarrior skeleton = puppet(helper, "skeleton_warrior", 1.5, 1.5);
        Mob bear = dummy(helper, 3.5, 3.0);
        helper.assertTrue(skeleton.getMainHandItem().is(Items.BOW) && !skeleton.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "nasceu com " + skeleton.getMainHandItem());
        skeleton.setTarget(bear);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(skeleton.hasSword(), "de perto não sacou a espada");
            bear.setPos(helper.absoluteVec(new Vec3(6.3, 1, 6.3)));
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(skeleton.getMainHandItem().is(Items.BOW), "de longe não voltou ao arco");
            bear.setPos(helper.absoluteVec(new Vec3(5.0, 1, 5.0)));
            skeleton.setTarget(null);
        });
        for (int i = 0; i < 12; i++) {
            helper.runAfterDelay(30 + i * 12, () -> {
                face(skeleton, bear);
                skeleton.performRangedAttack(bear, 1.0F);
            });
        }
        helper.succeedWhen(() -> helper.assertTrue(bear.hasEffect(MobEffects.WEAKNESS), "a flecha não enfraqueceu; flechas: " + near(helper, AbstractArrow.class).size()));
    }

    // ---------------------------------------------------------------- mercadores

    @GameTest(environment = CALM)
    public void lostMinerIsSavedUnderTheSky(GameTestHelper helper) {
        LostMiner miner = still(helper, "lost_miner", 3.5, 3.5);
        Player player = player(helper, 2, 2);
        use(miner, player, ItemStack.EMPTY);
        helper.assertTrue(!miner.isSafe() && !miner.isSaved(), "salvou-se no fundo");
        miner.setPos(miner.getX(), 200.0, miner.getZ());
        use(miner, player, ItemStack.EMPTY);
        helper.assertTrue(miner.isSaved(), "não se salvou a céu aberto");
        List<ItemEntity> thanks = helper.getLevel().getEntitiesOfClass(ItemEntity.class, miner.getBoundingBox().inflate(3.0));
        helper.assertTrue(thanks.size() == 1 && thanks.getFirst().getItem().is(Items.EMERALD) && thanks.getFirst().getItem().getCount() >= 2, "agradeceu com " + thanks);
        thanks.forEach(Entity::discard);
        use(miner, player, ItemStack.EMPTY);
        helper.assertTrue(miner.getTradingPlayer() == player && !miner.getOffers().isEmpty(), "não abriu a loja");
        miner.setTradingPlayer(null);
        miner.discard();
        // as duas profissões têm o que vender em todos os níveis
        helper.succeed();
    }

    @GameTest(environment = CALM, maxTicks = 200)
    public void merchantOpensItsLevels(GameTestHelper helper) {
        TravelingMerchant merchant = puppet(helper, "traveling_merchant", 3.5, 3.5);
        helper.assertTrue(merchant.getOffers().size() == 3 && merchant.shopLevel() == 1, "começou com " + merchant.getOffers().size());
        helper.assertTrue(merchant.getOffers().stream().noneMatch(offer -> offer.getResult().isEmpty() || offer.getBaseCostA().isEmpty()), "há troca vazia");
        merchant.notifyTrade(merchant.getOffers().getFirst());
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(merchant.shopLevel() == 2 && merchant.getOffers().size() == 5, "nível " + merchant.shopLevel() + ", " + merchant.getOffers().size() + " trocas");
            merchant.notifyTrade(merchant.getOffers().get(3));
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(merchant.shopLevel() == 3 && merchant.getOffers().size() == 7, "nível " + merchant.shopLevel() + ", " + merchant.getOffers().size() + " trocas");
            TravelingMerchant passing = (TravelingMerchant) Kind.byId("traveling_merchant").type().create(helper.getLevel(), EntitySpawnReason.NATURAL);
            passing.snapTo(helper.absoluteVec(new Vec3(5.5, 1, 5.5)));
            helper.assertTrue(passing.removeWhenFarAway(200.0), "o de passagem tem de sumir de longe");
            use(passing, player(helper, 2, 2), new ItemStack(Items.EMERALD_BLOCK));
            helper.assertFalse(passing.removeWhenFarAway(200.0), "pago com um bloco, tem de ficar");
            helper.succeed();
        });
    }

    @GameTest(environment = CALM, maxTicks = 60)
    public void sheepmanIsStillASheep(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 2, 2);
        DyeColor[] fleece = {DyeColor.RED, DyeColor.ORANGE, DyeColor.BLACK};
        for (int i = 0; i < 3; i++) {
            Sheepman sheepman = still(helper, "sheepman", 3.5, 3.5);
            sheepman.setCareer(i);
            use(sheepman, player, new ItemStack(Items.SHEARS));
            helper.assertTrue(sheepman.isSheared() && !onGround(helper).isEmpty() && onGround(helper).stream().allMatch(new ItemStack(Blocks.WOOL.pick(fleece[i])).getItem()::equals), "a lã " + i + ": " + onGround(helper));
            helper.assertFalse(sheepman.getOffers().isEmpty(), "sem trocas na profissão " + i);
            near(helper, ItemEntity.class).forEach(Entity::discard);
            if (i == 0) kill(helper, sheepman, player);
            else sheepman.thunderHit(helper.getLevel(), EntityTypes.LIGHTNING_BOLT.create(helper.getLevel(), EntitySpawnReason.TRIGGERED));
            if (i == 0) helper.assertTrue(onGround(helper).contains(Items.MUTTON), "largou " + onGround(helper));
            else helper.assertTrue(near(helper, Sheep.class).size() == 1 && near(helper, Sheep.class).getFirst().getColor() == fleece[i], "o raio não o fez ovelha");
            near(helper, Sheep.class).forEach(Entity::discard);
            near(helper, ItemEntity.class).forEach(Entity::discard);
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- lagarto e espírito

    @GameTest(environment = CALM, maxTicks = 300)
    public void filchLizardGrabsShinyThings(GameTestHelper helper) {
        room(helper);
        FilchLizard lizard = born(helper, "filch_lizard", 1.5, 1.5);
        lizard.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        helper.spawnItem(Items.STICK, new Vec3(2.5, 1, 2.5));
        helper.spawnItem(Items.DIAMOND, new Vec3(5.5, 1, 5.5));
        boolean[] done = {false};
        helper.succeedWhen(() -> {
            if (!done[0]) {
                helper.assertTrue(lizard.getMainHandItem().is(Items.DIAMOND) && !onGround(helper).contains(Items.DIAMOND) && onGround(helper).contains(Items.STICK), "na boca: " + lizard.getMainHandItem());
                lizard.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
                done[0] = true;
            }
            helper.assertTrue(onGround(helper).contains(Items.DIAMOND), "ferido, não largou");
        });
    }

    @GameTest(environment = GUEST, maxTicks = 300)
    public void filchLizardPicksPockets(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 5.5, 5.5);
        player.getInventory().setItem(5, new ItemStack(Items.EMERALD, 3));
        FilchLizard lizard = born(helper, "filch_lizard", 1.5, 1.5);
        lizard.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        helper.succeedWhen(() -> {
            helper.assertTrue(lizard.getMainHandItem().is(Items.EMERALD) && player.getInventory().getItem(5).getCount() == 2, "ainda não furtou");
            leave(player);
        });
        helper.runAfterDelay(295, () -> {
            if (!player.hasDisconnected()) leave(player);
        });
    }

    @GameTest(environment = GROVE, maxTicks = 4000)
    public void groveSpriteTendsItsTree(GameTestHelper helper) {
        room(helper, Blocks.GRASS_BLOCK);
        for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(2, y, 2), Blocks.BIRCH_LOG);
        helper.setBlock(new BlockPos(2, 4, 2), Blocks.BIRCH_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        GroveSprite sprite = born(helper, "grovesprite", 4.5, 4.5);
        helper.assertTrue(sprite.log().is(Blocks.BIRCH_LOG) && sprite.leaves().is(Blocks.BIRCH_LEAVES) && sprite.getMainHandItem().is(Items.BIRCH_SAPLING), "adotou " + sprite.log() + ", " + sprite.getMainHandItem());
        int start = sprite.saplings();
        helper.assertTrue(start >= 1 && start <= 4, "mudas " + start);
        helper.succeedWhen(() -> {
            boolean planted = false;
            for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) planted |= helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.BIRCH_SAPLING) || !(x == 2 && z == 2) && helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.BIRCH_LOG);
            helper.assertTrue(planted, "não plantou; mudas " + sprite.saplings());
        });
    }

    @GameTest(environment = CALM, maxTicks = 60)
    public void groveSpriteGivesSapAndBurns(GameTestHelper helper) {
        room(helper);
        GroveSprite giver = still(helper, "grovesprite", 2.5, 2.5), burning = puppet(helper, "grovesprite", 5.5, 5.5);
        Player player = player(helper, 2, 2);
        BlockState log = Blocks.CHERRY_LOG.defaultBlockState();
        giver.setTree(log, Blocks.CHERRY_LEAVES.defaultBlockState(), BlockPos.ZERO);
        int saplings = giver.saplings();
        use(giver, player, new ItemStack(Items.BONE_MEAL));
        List<ItemEntity> sap = near(helper, ItemEntity.class);
        helper.assertTrue(giver.saplings() == saplings - 1 && sap.size() == 1 && sap.getFirst().getItem().get(PrimItems.SAP_LOG) == Blocks.CHERRY_LOG, "deu " + onGround(helper));
        giver.setHealth(3.0F);
        use(giver, player, new ItemStack(Items.WHEAT_SEEDS));
        helper.assertTrue(giver.getHealth() == giver.getMaxHealth(), "a semente não curou");
        // a seiva troca o tronco
        CraftingInput input = CraftingInput.of(2, 1, List.of(PrimItems.sapOf(log), new ItemStack(Items.OAK_LOG)));
        ItemStack made = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(made.is(Items.CHERRY_LOG), "a seiva fez " + made);
        // toda folha do jogo tem a sua muda
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!block.defaultBlockState().is(net.minecraft.tags.BlockTags.LEAVES) || !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft")) continue;
            Item sapling = GroveSprite.saplingOf(block.defaultBlockState());
            helper.assertTrue(sapling != Items.AIR && (sapling != Items.OAK_SAPLING || block == Blocks.OAK_LEAVES), "sem muda: " + block);
        }
        burning.igniteForSeconds(3.0F);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(burning.isCinder() && burning.getMainHandItem().is(Items.TORCH) && burning.isAlive(), "não virou brasa");
            helper.assertFalse(burning.hurtServer(helper.getLevel(), helper.getLevel().damageSources().inFire(), 2.0F), "a brasa queimou");
            Mob bear = dummy(helper, 4.5, 5.5);
            burning.doHurtTarget(helper.getLevel(), bear);
            helper.assertTrue(bear.isOnFire(), "a brasa não pôs fogo");
            helper.succeed();
        });
    }
}
