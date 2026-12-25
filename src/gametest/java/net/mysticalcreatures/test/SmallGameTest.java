package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.mysticalcreatures.block.SmallBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.small.*;
import net.mysticalcreatures.item.SmallItems;
import net.mysticalcreatures.world.SwampVillage;

/** As criaturas da fatia 29, as do Creatures and Beasts, Ribbits, Snuffles, Familiar Fauna e Bee Queen: como vivem, o que fazem pelo dono, os itens e a vila do brejo. */
public class SmallGameTest {
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest", NIGHT = "mysticalcreatures:ice_night", HALL = "mysticalcreatures:ice_hall", BAND = "mysticalcreatures:ice_band";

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

    // ---------------------------------------------------------------- números, nascimento e saques

    @GameTest(environment = CALM)
    public void smallNumbersMatchTheOriginal(GameTestHelper helper) {
        // vida, velocidade, armadura, largura, altura; o dano só de quem ataca
        Object[][] table = {{"end_whale", 160.0, 1.0, 0.0, 3.0, 1.5}, {"cactem", 30.0, 0.25, 0.0, 0.75, 1.0}, {"cindershell", 80.0, 0.1, 0.0, 1.25, 1.45}, {"lilytad", 20.0, 0.2, 0.0, 0.7, 1.02}, {"minipad", 12.0, 0.2, 0.0, 0.6, 0.7},
                {"sporeling", 16.0, 0.2, 0.0, 0.6, 0.85}, {"glacier_yeti", 120.0, 0.3, 0.0, 1.55, 2.05}, {"ribbit", 15.0, 0.125, 0.0, 0.5, 0.75}, {"snuffle", 20.0, 0.2, 0.0, 1.2, 1.2}, {"meadow_pixie", 2.0, 0.3, 0.0, 0.7, 0.7},
                {"bee_guard", 4.0, 0.3, 0.0, 0.6, 0.8}, {"tamed_bee", 4.0, 0.3, 0.0, 0.6, 0.8}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            double[] got = {mob.getAttributeBaseValue(Attributes.MAX_HEALTH), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ARMOR), mob.getBbWidth(), mob.getBbHeight()};
            if (mob.isBaby()) mob.setBaby(false);
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            mob.discard();
        }
        for (Object[] row : new Object[][] {{"sporeling", 3.0}, {"glacier_yeti", 16.0}, {"bee_guard", 6.0}, {"tamed_bee", 6.0}}) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            if (mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) != (double) row[1]) wrong.add(row[0] + " fere " + mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
            mob.discard();
        }
        helper.assertTrue(wrong.isEmpty(), "difere do original: " + wrong);
        helper.succeed();
    }

    /** O snuffle só no chão dos bichos ou na neve, o sporeling e a fada só no claro, a fada acima do mar; os que vêm de outro jeito não nascem sozinhos. */
    @GameTest(environment = CALM, skyAccess = true)
    public void smallBirthplaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos here = helper.absolutePos(new BlockPos(3, 2, 3));
        Kind snuffle = Kind.byId("snuffle"), sporeling = Kind.byId("sporeling");
        Skylight.settle(helper);
        for (var entry : Map.of(Blocks.STONE, false, Blocks.SNOW_BLOCK, true, Blocks.GRASS_BLOCK, true).entrySet()) {
            helper.setBlock(new BlockPos(3, 1, 3), entry.getKey());
            helper.assertTrue(IceCreature.mayBeBorn(snuffle, snuffle.type(), level, here) == entry.getValue(), "snuffle em " + entry.getKey());
        }
        helper.assertTrue(IceCreature.mayBeBorn(sporeling, sporeling.type(), level, here), "o sporeling não nasce no claro");
        for (String id : List.of("ribbit", "tamed_bee")) helper.assertTrue(Kind.byId(id).weight == 0, id + " nasce sozinho");
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void smallSpoils(GameTestHelper helper) {
        room(helper);
        Player killer = player(helper, 5.5, 5.5);
        Object[][] table = {{"cactem", "cactem", Set.of(SmallItems.CACTEM_SPEAR)}, {"cactem", "cactem_elder", Set.of(SmallItems.CACTEM_SPEAR, SmallItems.HEAL_SPELL_BOOK_1)}, {"cindershell", "cindershell", Set.of(SmallItems.CINDERSHELL_SHELL_SHARD)},
                {"glacier_yeti", "glacier_yeti", Set.of(SmallItems.YETI_ANTLER, SmallItems.YETI_HIDE)}, {"meadow_pixie", "meadow_pixie", Set.of(SmallItems.MEADOW_PIXIE_DUST)}, {"ribbit", "ribbit", Set.of()}, {"end_whale", "end_whale", Set.of()}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            Set<Item> got = loot(helper, mob, (String) row[1], killer);
            if (!got.equals(row[2])) wrong.add(row[1] + " larga " + got);
            mob.discard();
        }
        helper.assertTrue(wrong.isEmpty(), "" + wrong);
        helper.succeed();
    }

    /** O que cada uma tem de seu atravessa o fechar do mundo. */
    @GameTest(environment = CALM)
    public void smallCreaturesRememberThemselves(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 1.5, 1.5);
        EndWhale whale = still(helper, "end_whale", 3.5, 3.5);
        whale.tame(owner);
        whale.saddle(true);
        helper.assertTrue(reloaded(helper, whale).isSaddled(), "a sela da baleia");
        Cactem elder = still(helper, "cactem", 3.5, 3.5);
        elder.setElder(true);
        elder.accept();
        Cactem copy = reloaded(helper, elder);
        helper.assertTrue(copy.isElder() && (int) get(copy, "deal") > 0, "o ancião no meio da troca");
        Cindershell shell = still(helper, "cindershell", 3.5, 3.5);
        shell.setFurnace(true);
        shell.oven().setItem(0, new ItemStack(Items.RAW_IRON, 5));
        helper.assertTrue(reloaded(helper, shell).oven().getItem(0).getCount() == 5, "o que está no forno");
        Minipad pad = still(helper, "minipad", 3.5, 3.5);
        pad.shear(500);
        helper.assertTrue(reloaded(helper, pad).isShorn() && reloaded(helper, pad).growing() == 500, "a flor cortada");
        Snuffle snuffle = still(helper, "snuffle", 3.5, 3.5);
        snuffle.setStore(2);
        snuffle.setFrosty(true);
        Snuffle second = reloaded(helper, snuffle);
        helper.assertTrue(second.hair() == Snuffle.Hair.PORO && second.isFrosty(), "o penteado e o gelo");
        Ribbit merchant = still(helper, "ribbit", 3.5, 3.5);
        merchant.setCraft(Ribbit.Craft.MERCHANT);
        helper.assertTrue(reloaded(helper, merchant).craft() == Ribbit.Craft.MERCHANT, "o ofício");
        GlacierYeti yeti = still(helper, "glacier_yeti", 3.5, 3.5);
        put(yeti, GlacierYeti.class, "trusted", owner.getUUID());
        helper.assertTrue(owner.getUUID().equals(reloaded(helper, yeti).trusted()), "em quem o iéti confia");
        helper.succeed();
    }

    // ---------------------------------------------------------------- a baleia do End

    /** Fruta do coro até ela gostar, sela, e o dono a leva para onde olha; agachado, ele tira a sela. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void smallWhaleIsTamedAndRidden(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        EndWhale whale = at(helper, puppet(helper, "end_whale", 4.0, 4.0), 4.0, 6.0, -6.0, 0.0F);
        ServerPlayer rider = hardy(helper, 4.0, 1.0, 4.0);
        for (int i = 0; i < 300 && !whale.isTame(); i++) use(whale, rider, new ItemStack(Items.CHORUS_FRUIT));
        helper.assertTrue(whale.isTame() && whale.isOwnedBy(rider), "não ficou amiga");
        use(whale, rider, new ItemStack(Items.SADDLE));
        helper.assertTrue(whale.isSaddled(), "não aceitou a sela");
        Player other = player(helper, 6.0, 4.0);
        use(whale, other, ItemStack.EMPTY);
        helper.assertTrue(!whale.isVehicle(), "levou quem não é o dono");
        use(whale, rider, ItemStack.EMPTY);
        helper.assertTrue(whale.getControllingPassenger() == rider && whale.isFlyingVehicle(), "o dono não a conduz");
        Vec3 input = ask(whale, "getRiddenInput", steering(rider, 1.0F, -45.0F), Vec3.ZERO);
        helper.assertTrue(input.z > 0.9 && input.y > 0.5, "olhando para cima não sobe: " + input);
        Vec3 before = whale.position();
        for (int i = 0; i < 20; i++) whale.travel(input);
        helper.assertTrue(whale.getZ() - before.z > 3.0 && whale.getY() - before.y > 1.0, "andou " + whale.position().subtract(before));
        rider.stopRiding();
        rider.setShiftKeyDown(true);
        use(whale, rider, ItemStack.EMPTY);
        helper.assertTrue(!whale.isSaddled() && about(helper, ItemEntity.class, 24.0).stream().anyMatch(item -> item.getItem().is(Items.SADDLE)), "a sela não saiu");
        leave(rider);
        helper.succeed();
    }

    private static ServerPlayer steering(ServerPlayer rider, float ahead, float pitch) {
        rider.zza = ahead;
        rider.setXRot(pitch);
        return rider;
    }

    /** Sozinha, ela nada no ar sem cair, e vem ver quem mostra fruta do coro. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void smallWhaleComesForChorusFruit(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        EndWhale whale = at(helper, born(helper, "end_whale", 4.0, 4.0), -8.0, 9.0, -8.0, 0.0F);
        ServerPlayer player = hardy(helper, 16.0, 1.0, 16.0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHORUS_FRUIT));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(whale.distanceTo(player) < 7.0F, "longe: " + whale.distanceTo(player))).thenExecute(() -> {
            leave(player);
            whale.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os cactens

    /** O guerreiro atira a lança em quem o feriu, com menos força que a de um tridente, e chama os outros. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void smallCactemThrowsItsSpear(GameTestHelper helper) {
        field(helper, Blocks.SANDSTONE);
        Cactem one = born(helper, "cactem", 2.0, 2.0), two = born(helper, "cactem", 3.0, 6.0);
        for (Cactem cactem : List.of(one, two)) {
            cactem.setElder(false);
            cactem.setAge(0);
            strong(cactem);
        }
        Mob foe = sturdy(helper, 10.0, 1.0, 4.0);
        float[] worst = {0.0F, foe.getHealth()};
        boolean[] called = {false};
        helper.onEachTick(() -> {
            called[0] |= two.getTarget() == foe;
            worst[0] = Math.max(worst[0], worst[1] - foe.getHealth());
            worst[1] = foe.getHealth();
        });
        // no primeiro tick de vida o jogo ainda não guarda quem o feriu
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.tickCount > 5, "esperando")).thenExecute(() -> one.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(foe), 1.0F))
                .thenWaitUntil(() -> helper.assertTrue(worst[0] > 0.0F && called[0], "dano " + worst[0] + ", chamou " + called[0])).thenExecute(() -> {
            helper.assertTrue(worst[0] <= CactemSpear.DAMAGE + 0.01F, "a lança fere demais: " + worst[0]);
            helper.assertTrue(onGroundAbout(helper).stream().noneMatch(item -> item == SmallItems.CACTEM_SPEAR), "a lança ficou no chão");
            for (Entity e : List.of(one, two, foe)) e.discard();
        }).thenSucceed();
    }

    private static List<Item> onGroundAbout(GameTestHelper helper) {
        return about(helper, ItemEntity.class, 16.0).stream().map(item -> item.getItem().getItem()).toList();
    }

    /** O ancião cura os feridos em volta. */
    @GameTest(environment = CALM, maxTicks = 2000)
    public void smallCactemElderHealsTheWounded(GameTestHelper helper) {
        room(helper);
        Cactem elder = puppet(helper, "cactem", 2.5, 2.5), warrior = puppet(helper, "cactem", 5.0, 5.0);
        elder.setElder(true);
        warrior.setElder(false);
        warrior.setHealth(8.0F);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(warrior.getHealth() > 10.0F && warrior.hasEffect(MobEffects.REGENERATION), "vida " + warrior.getHealth())).thenSucceed();
    }

    /** Ele apanha o totem do chão, examina e paga por ele. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void smallCactemElderTradesForATotem(GameTestHelper helper) {
        room(helper);
        Cactem elder = born(helper, "cactem", 2.0, 2.0);
        elder.setElder(true);
        elder.setAge(0);
        helper.spawnItem(Items.TOTEM_OF_UNDYING, new Vec3(5.5, 1.0, 5.5));
        helper.startSequence().thenWaitUntil(() -> {
            List<Item> things = onGround(helper);
            helper.assertTrue(!things.contains(Items.TOTEM_OF_UNDYING) && (things.contains(Items.EMERALD) || things.contains(SmallItems.HEAL_SPELL_BOOK_1) || things.contains(Items.DEAD_BUSH)), "no chão: " + things);
        }).thenSucceed();
    }

    /** Quinze segundos sem ancião por perto, e um dos guerreiros, só um, toma o lugar dele. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void smallCactemsChooseANewElder(GameTestHelper helper) {
        room(helper);
        List<Cactem> all = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Cactem cactem = born(helper, "cactem", 2.0 + i, 3.0);
            cactem.setElder(false);
            cactem.setAge(0);
            all.add(cactem);
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(all.getFirst().tickCount > 700, "esperando")).thenExecute(() -> helper.assertTrue(all.stream().filter(Cactem::isElder).count() == 1, "anciãos: " + all.stream().filter(Cactem::isElder).count())).thenSucceed();
    }

    // ---------------------------------------------------------------- o cindershell

    /** Com o forno nas costas ele assa sozinho, fora do Nether com dois terços a mais de tempo, e devolve tudo a quem o desmonta. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void smallCindershellSmelts(GameTestHelper helper) {
        room(helper);
        Cindershell shell = puppet(helper, "cindershell", 3.5, 3.5);
        shell.setAge(0);
        Player player = player(helper, 5.5, 5.5);
        ItemStack furnace = new ItemStack(SmallBlocks.CINDER_FURNACE);
        use(shell, player, furnace);
        helper.assertTrue(shell.hasFurnace() && furnace.isEmpty(), "não levou o forno");
        shell.oven().setItem(0, new ItemStack(Items.RAW_IRON, 2));
        shell.oven().setItem(1, new ItemStack(Items.COAL));
        int start = shell.tickCount;
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(shell.oven().getItem(2).is(Items.IRON_INGOT), "não assou")).thenExecute(() -> {
            int took = shell.tickCount - start;
            helper.assertTrue(took >= 330 && took <= 340, "levou " + took + " ticks");
            helper.assertTrue(shell.oven().getItem(1).isEmpty() && shell.oven().getItem(0).getCount() == 1, "a lenha ou o ferro não foram gastos");
            player.setShiftKeyDown(true);
            use(shell, player, ItemStack.EMPTY);
            List<Item> things = onGround(helper);
            helper.assertTrue(!shell.hasFurnace() && things.containsAll(List.of(SmallBlocks.CINDER_FURNACE.asItem(), Items.IRON_INGOT, Items.RAW_IRON)), "devolveu " + things);
        }).thenSucceed();
    }

    /** Anda por cima da lava sem se queimar; o filhote cabe num balde de lava e sai dele com a mesma idade. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void smallCindershellWalksOnLava(GameTestHelper helper) {
        lake(helper);
        Cindershell shell = at(helper, puppet(helper, "cindershell", 4.0, 4.0), -4.0, 7.2, 4.0, 270.0F);
        shell.setAge(0);
        Vec3 goal = helper.absoluteVec(new Vec3(8.0, 7.0, 4.0));
        helper.startSequence().thenWaitUntil(() -> {
            if (shell.tickCount > 40 && shell.getNavigation().isDone()) shell.getNavigation().moveTo(goal.x, goal.y, goal.z, 2.0);
            helper.assertTrue(shell.distanceToSqr(goal) < 6.0, "parou em " + helper.relativeVec(shell.position()));
        }).thenExecute(() -> {
            helper.assertTrue(helper.relativeVec(shell.position()).y > 6.2 && shell.getHealth() == shell.getMaxHealth(), "afundou ou se queimou: " + helper.relativeVec(shell.position()) + " " + shell.getHealth());
            shell.setAge(-5000);
            Player player = player(helper, 8.0, 4.0);
            use(shell, player, new ItemStack(Items.LAVA_BUCKET));
            ItemStack bucket = player.getMainHandItem();
            helper.assertTrue(shell.isRemoved() && bucket.is(SmallItems.CINDERSHELL_BUCKET), "não coube no balde: " + bucket);
            Cindershell again = still(helper, "cindershell", 4.0, 4.0);
            again.loadFromBucketTag(bucket.get(DataComponents.BUCKET_ENTITY_DATA).copyTag());
            helper.assertTrue(again.isBaby() && Math.abs(again.age() + 5000) < 5, "saiu com a idade " + again.age());
            again.discard();
        }).thenSucceed();
    }

    /** Fungo para os dois, e a ninhada tem de quatro a sete. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void smallCindershellLitter(GameTestHelper helper) {
        room(helper, Blocks.NETHERRACK);
        Cindershell one = born(helper, "cindershell", 2.5, 3.5), two = born(helper, "cindershell", 5.0, 3.5);
        Player player = player(helper, 3.5, 5.5);
        for (Cindershell shell : List.of(one, two)) {
            shell.setAge(0);
            use(shell, player, new ItemStack(Items.WARPED_FUNGUS));
            helper.assertTrue(shell.getMainHandItem().is(Items.WARPED_FUNGUS), "não pegou o fungo");
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(near(helper, Cindershell.class).size() > 2, "sem cria")).thenIdle(20).thenExecute(() -> {
            long young = near(helper, Cindershell.class).stream().filter(Cindershell::isBaby).count();
            helper.assertTrue(young >= 4 && young <= 7, "crias: " + young);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os sapos de flor

    /** O lilytad procura a água rasa e fica nela; a tesoura leva a vitória-régia da cor dele, e a flor volta. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void smallLilytadSettlesAndBlooms(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        for (int x = 8; x <= 11; x++) for (int z = 8; z <= 11; z++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.WATER.defaultBlockState(), 2);
        Lilytad pad = born(helper, "lilytad", 2.0, 2.0);
        pad.setVariant(2);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(pad.isSettled(), "fora da água: " + helper.relativeVec(pad.position()))).thenExecute(() -> {
            Player player = player(helper, 7.0, 7.0);
            use(pad, player, new ItemStack(Items.SHEARS));
            helper.assertTrue(pad.isShorn() && onGroundAbout(helper).contains(SmallBlocks.WATERLILIES.get(2).asItem()), "largou " + onGroundAbout(helper));
            use(pad, player, new ItemStack(Items.SHEARS));
            helper.assertTrue(onGroundAbout(helper).size() == 1, "tosquiado duas vezes");
            pad.shear(30);
        }).thenWaitUntil(() -> helper.assertTrue(!pad.isShorn(), "a flor não voltou")).thenSucceed();
    }

    /** O minipad boia, e de dia a flor é comum. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void smallMinipadFloats(GameTestHelper helper) {
        sea(helper);
        Minipad pad = at(helper, born(helper, "minipad", 4.0, 4.0), 4.0, 8.0, 4.0, 0.0F);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(pad.tickCount > 200, "esperando")).thenExecute(() -> {
            double y = helper.relativeVec(pad.position()).y;
            helper.assertTrue(y > 7.0 && y < 8.2, "não está boiando: " + y);
            helper.assertTrue(!pad.isGlowing(), "brilha de dia");
            pad.shear(helper.getLevel(), net.minecraft.sounds.SoundSource.PLAYERS, new ItemStack(Items.SHEARS));
            helper.assertTrue(onGroundAbout(helper).contains(SmallItems.FLOWERS.get(Math.floorMod(pad.getVariant(), 3))), "largou " + onGroundAbout(helper));
            pad.discard();
        }).thenSucceed();
    }

    /** De noite ele brilha, e a flor cortada também. */
    @GameTest(environment = NIGHT, maxTicks = 2000)
    public void smallMinipadGlowsAtNight(GameTestHelper helper) {
        room(helper);
        Minipad pad = puppet(helper, "minipad", 3.5, 3.5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(pad.isGlowing(), "apagado")).thenExecute(() -> {
            use(pad, player(helper, 5.5, 5.5), new ItemStack(Items.SHEARS));
            helper.assertTrue(onGround(helper).contains(SmallItems.GLOWING_FLOWERS.get(Math.floorMod(pad.getVariant(), 3))), "largou " + onGround(helper));
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os sporelings

    /** Farinha de osso até ele gostar; de mochila nas costas o dono o leva, e agachado o põe no chão. */
    @GameTest(environment = GUEST, maxTicks = 2000)
    public void smallSporelingRidesInTheBackpack(GameTestHelper helper) {
        room(helper);
        Sporeling sporeling = puppet(helper, "sporeling", 3.5, 3.5);
        sporeling.setSkin(Sporeling.Skin.RED);
        ServerPlayer player = guest(helper, 5.0, 5.0);
        for (int i = 0; i < 100 && !sporeling.isTame(); i++) use(sporeling, player, new ItemStack(Items.BONE_MEAL));
        helper.assertTrue(sporeling.isOwnedBy(player), "não ficou amigo");
        player.setShiftKeyDown(true);
        use(sporeling, player, ItemStack.EMPTY);
        helper.assertTrue(!sporeling.isPassenger(), "subiu sem mochila");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SmallItems.SPORELING_BACKPACK));
        use(sporeling, player, ItemStack.EMPTY);
        helper.assertTrue(sporeling.getVehicle() == player, "não subiu na mochila");
        helper.startSequence().thenIdle(10).thenExecute(() -> {
            helper.assertTrue(sporeling.getVehicle() == player && Math.abs(sporeling.getY() - player.getY() - 0.6) < 0.3, "saiu das costas: " + sporeling.position().subtract(player.position()));
            player.setShiftKeyDown(true);
            BlockPos floor = player.blockPosition().below();
            net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor), net.minecraft.core.Direction.UP, floor, false));
            helper.assertTrue(!sporeling.isPassenger() && sporeling.distanceTo(player) < 2.0F && helper.getLevel().noCollision(sporeling), "não desceu");
            leave(player);
        }).thenSucceed();
    }

    /** Ele transforma terra em micélio e tira a maldição de um item, que sai mais gasto. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void smallSporelingMendsThings(GameTestHelper helper) {
        room(helper);
        Sporeling sporeling = born(helper, "sporeling", 2.0, 2.0);
        sporeling.setSkin(Sporeling.Skin.BROWN);
        helper.spawnItem(Items.DIRT, new Vec3(5.0, 1.0, 5.0));
        ItemStack helm = new ItemStack(Items.IRON_HELMET);
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        helm.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.BINDING_CURSE), 1);
        helm.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 2);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(onGround(helper).contains(Items.MYCELIUM), "no chão: " + onGround(helper))).thenExecute(() -> {
            near(helper, ItemEntity.class).forEach(Entity::discard);
            helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), helper.absoluteVec(new Vec3(5.0, 1.0, 2.0)).x, helper.absoluteVec(new Vec3(5.0, 1.0, 2.0)).y, helper.absoluteVec(new Vec3(5.0, 1.0, 2.0)).z, helm));
        }).thenWaitUntil(() -> {
            ItemStack clean = near(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.IRON_HELMET)).findFirst().orElse(ItemStack.EMPTY);
            helper.assertTrue(!clean.isEmpty() && clean.getEnchantments().size() == 1 && clean.getEnchantments().keySet().stream().noneMatch(e -> e.is(net.minecraft.tags.EnchantmentTags.CURSE)), "ainda amaldiçoado: " + near(helper, ItemEntity.class).stream().map(item -> item.getItem() + " em " + helper.relativeVec(item.position()) + " no chão " + item.onGround()).toList() + ", o sporeling em " + helper.relativeVec(sporeling.position()) + " com " + sporeling.getMainHandItem() + ", " + sporeling.anim() + ", anda " + !sporeling.getNavigation().isDone());
        }).thenSucceed();
    }

    /** Os do Nether atacam o jogador à vista; os dos fungos, só quem mexe com eles; os de fora, nunca. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void smallNetherSporelingBites(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 5.0, 1.0, 5.0);
        Sporeling warped = born(helper, "sporeling", 2.0, 5.0), red = born(helper, "sporeling", 5.0, 2.0);
        warped.setSkin(Sporeling.Skin.WARPED);
        red.setSkin(Sporeling.Skin.RED);
        Sporeling[] hostile = {null};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(warped.tickCount > 120, "esperando")).thenExecute(() -> {
            helper.assertTrue(player.getHealth() == 1000.0F && warped.getTarget() == null && red.getTarget() == null, "um dos mansos atacou");
            hostile[0] = born(helper, "sporeling", 2.0, 2.0);
            hostile[0].setSkin(Sporeling.Skin.RED_NETHER);
        }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 1000.0F, "não mordeu")).thenExecute(() -> {
            hostile[0].discard();
            warped.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
        }).thenWaitUntil(() -> helper.assertTrue(warped.getTarget() == player, "o dos fungos não revidou")).thenExecute(() -> {
            leave(player);
            warped.discard();
            red.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o iéti das geleiras

    /** Com filhote por perto os adultos não deixam ninguém chegar, e a pancada pega quem estiver em volta. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void smallGlacierYetiGuardsItsYoung(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 5.5, 1.0, 5.5);
        GlacierYeti yeti = born(helper, "glacier_yeti", 2.5, 2.5);
        yeti.setAge(0);
        Mob bear = sturdy(helper, 5.5, 1.0, 3.5);
        GlacierYeti[] cub = {null};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(yeti.tickCount > 100, "esperando")).thenExecute(() -> {
            helper.assertTrue(yeti.getTarget() == null, "atacou sem motivo");
            cub[0] = still(helper, "glacier_yeti", 2.0, 5.5);
            cub[0].setAge(-24000);
            helper.assertTrue(cub[0].getMaxHealth() == 20.0F, "vida do filhote: " + cub[0].getMaxHealth());
        }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 1000.0F && bear.getHealth() < 1000.0F, "jogador " + player.getHealth() + ", urso " + bear.getHealth() + ", alvo " + yeti.getTarget())).thenExecute(() -> {
            helper.assertTrue(cub[0].getHealth() == cub[0].getMaxHealth(), "bateu no próprio filhote");
            leave(player);
        }).thenSucceed();
    }

    /** O filhote que ganhou melancia cresce confiando em quem deu; um golpe do jogador acaba com a confiança. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void smallGlacierYetiGrowsUpTrusting(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 5.0, 5.0);
        GlacierYeti cub = puppet(helper, "glacier_yeti", 2.5, 2.5), wary = puppet(helper, "glacier_yeti", 5.0, 2.0);
        cub.setAge(-24000);
        wary.setAge(0);
        use(cub, player, new ItemStack(Items.MELON_SLICE));
        use(wary, player, new ItemStack(Items.MELON_SLICE));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cub.isCalm() && wary.isCalm(), "não comeram")).thenExecute(() -> {
            wary.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
            helper.assertTrue(!wary.isCalm() && wary.trusted() == null, "ainda confia em quem o feriu");
            cub.setAge(-2);
        }).thenWaitUntil(() -> helper.assertTrue(cub.isOwnedBy(player) && !cub.isBaby(), "não virou amigo")).thenExecute(() -> {
            helper.assertTrue(cub.getMaxHealth() == 120.0F && !wary.isTame(), "vida " + cub.getMaxHealth());
            leave(player);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os ribbits

    private static Ribbit ribbit(GameTestHelper helper, Ribbit.Craft craft, double x, double z) {
        Ribbit ribbit = born(helper, "ribbit", x, z);
        ribbit.setCraft(craft);
        return ribbit;
    }

    /** Quatro desocupados formam uma banda só, cada um com o seu instrumento, e o quinto fica de fora. */
    @GameTest(environment = BAND, maxTicks = 6000, skyAccess = true, padding = 90)
    public void smallRibbitsFormABand(GameTestHelper helper) {
        field(helper, Blocks.GRASS_BLOCK);
        List<Ribbit> all = new ArrayList<>();
        for (int i = 0; i < 5; i++) all.add(ribbit(helper, Ribbit.Craft.NITWIT, 1.0 + i * 1.5, 2.0 + i % 2 * 3.0));
        helper.startSequence().thenWaitUntil(() -> {
            Set<Ribbit.Instrument> playing = new HashSet<>();
            int count = 0;
            for (Ribbit ribbit : all) if (ribbit.instrument() != null) {
                playing.add(ribbit.instrument());
                count++;
            }
            helper.assertTrue(count == 4 && playing.size() == 4, count + " tocam " + playing);
        }).thenExecute(() -> all.forEach(Entity::discard)).thenSucceed();
    }

    /** O jardineiro rega a horta, que cresce; o pescador para na beira da água. */
    @GameTest(environment = CALM, maxTicks = 6000, skyAccess = true, padding = 24)
    public void smallRibbitsWork(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        for (int x = 8; x <= 10; x++) for (int z = -2; z <= 0; z++) {
            level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.FARMLAND.defaultBlockState(), 2);
            level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.WHEAT.defaultBlockState(), 2);
        }
        for (int x = -8; x <= -5; x++) for (int z = 6; z <= 9; z++) level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.WATER.defaultBlockState(), 2);
        Ribbit gardener = ribbit(helper, Ribbit.Craft.GARDENER, 5.0, 2.0), fisherman = ribbit(helper, Ribbit.Craft.FISHERMAN, 0.0, 5.0);
        helper.startSequence().thenWaitUntil(() -> {
            int grown = 0;
            for (int x = 8; x <= 10; x++) for (int z = -2; z <= 0; z++) {
                var crop = level.getBlockState(helper.absolutePos(new BlockPos(x, 1, z)));
                if (crop.is(Blocks.WHEAT) && crop.getValue(net.minecraft.world.level.block.CropBlock.AGE) > 1) grown++;
            }
            helper.assertTrue(grown >= 3 && ask(fisherman, "pose").equals("fish"), "cresceram " + grown + ", o pescador: " + ask(fisherman, "pose"));
        }).thenExecute(() -> {
            helper.assertTrue(!fisherman.isInWater(), "o pescador caiu na água");
            gardener.discard();
            fisherman.discard();
        }).thenSucceed();
    }

    /** O mercador e o pescador vendem por ametista, um freguês de cada vez; os outros não têm balcão. */
    @GameTest(environment = GUEST, maxTicks = 400)
    public void smallRibbitsTrade(GameTestHelper helper) {
        room(helper);
        ServerPlayer one = guest(helper, 5.0, 5.0), two = guest(helper, 5.0, 4.0);
        Ribbit merchant = ribbit(helper, Ribbit.Craft.MERCHANT, 3.5, 3.5), idler = ribbit(helper, Ribbit.Craft.GARDENER, 2.0, 5.0), fisherman = ribbit(helper, Ribbit.Craft.FISHERMAN, 2.0, 2.0);
        for (Ribbit ribbit : List.of(merchant, idler, fisherman)) ribbit.setNoAi(true);
        use(idler, one, ItemStack.EMPTY);
        helper.assertTrue(!(one.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu), "o jardineiro abriu um balcão");
        use(merchant, one, ItemStack.EMPTY);
        helper.assertTrue(one.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu, "o mercador não atendeu");
        var offers = ((net.minecraft.world.inventory.MerchantMenu) one.containerMenu).getOffers();
        helper.assertTrue(offers.size() == 6 && offers.stream().allMatch(offer -> offer.getBaseCostA().is(Items.AMETHYST_SHARD)) && offers.stream().anyMatch(offer -> offer.getResult().is(SmallItems.MARACA)), "vende " + offers.size());
        use(merchant, two, ItemStack.EMPTY);
        helper.assertTrue(!(two.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu), "atendeu dois de uma vez");
        one.closeContainer();
        use(merchant, two, ItemStack.EMPTY);
        helper.assertTrue(two.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu, "não atendeu o seguinte");
        use(fisherman, one, ItemStack.EMPTY);
        helper.assertTrue(one.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu menu && menu.getOffers().size() == 4, "o pescador não atendeu");
        leave(one);
        leave(two);
        helper.succeed();
    }

    /** O feiticeiro benze quem está por perto, uma vez só, e descansa. */
    @GameTest(environment = GUEST, maxTicks = 2000)
    public void smallRibbitSorcererBlesses(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 5.0, 5.0);
        Ribbit sorcerer = ribbit(helper, Ribbit.Craft.SORCERER, 2.5, 2.5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(!player.getActiveEffects().isEmpty(), "sem bênção")).thenExecute(() -> {
            helper.assertTrue(player.getActiveEffects().size() == 1 && player.getActiveEffects().iterator().next().getDuration() >= 1100, "bênção: " + player.getActiveEffects());
            helper.assertTrue((int) get(sorcerer, "rest") > 11000, "não descansa: " + get(sorcerer, "rest"));
            leave(player);
        }).thenSucceed();
    }

    /** Do alto, desce devagar debaixo do guarda-chuva e não se machuca. */
    @GameTest(environment = CALM, maxTicks = 2000, skyAccess = true, padding = 24)
    public void smallRibbitOpensItsUmbrella(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Ribbit ribbit = at(helper, puppet(helper, "ribbit", 4.0, 4.0), 4.0, 14.0, 4.0, 0.0F);
        boolean[] open = {false};
        helper.onEachTick(() -> open[0] |= ribbit.isUnderUmbrella());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ribbit.onGround(), "no ar")).thenExecute(() -> {
            helper.assertTrue(open[0] && ribbit.getHealth() == ribbit.getMaxHealth() && ribbit.tickCount > 80, "aberto " + open[0] + ", vida " + ribbit.getHealth() + ", " + ribbit.tickCount + " ticks");
        }).thenIdle(3).thenExecute(() -> helper.assertTrue(!ribbit.isUnderUmbrella(), "não fechou")).thenSucceed();
    }

    /** A vila posta de uma vez: três baús, nove moradores nos seus ofícios, ninguém dentro da parede, e do pé da escada se chega à praça e às casas. */
    @GameTest(environment = HALL, maxTicks = 400, skyAccess = true, padding = 40)
    public void smallSwampVillageStands(GameTestHelper helper) {
        hold(helper);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(3, 6, 3));
        for (long seed = 1; seed <= 4; seed++) {
            for (int x = -26; x <= 26; x++) for (int z = -26; z <= 26; z++) for (int y = -6; y <= 10; y++) level.setBlock(at.offset(x, y, z), (y < -3 ? Blocks.MUD : y < 0 && x < 0 ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 2);
            SwampVillage piece = new SwampVillage(at, at.getY() - 3, seed);
            BoundingBox box = piece.getBoundingBox();
            piece.postProcess(level, null, null, level.getRandom(), box, null, at);
            int chests = 0;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)) continue;
                chests++;
                chest.unpackLootTable(null);
                helper.assertFalse(chest.isEmpty(), "baú vazio na semente " + seed);
                chest.clearContent();
            }
            helper.assertTrue(chests == 3, "baús: " + chests);
            List<Ribbit> all = level.getEntitiesOfClass(Ribbit.class, new AABB(at).inflate(30.0));
            Map<Ribbit.Craft, Integer> crafts = new java.util.EnumMap<>(Ribbit.Craft.class);
            for (Ribbit ribbit : all) crafts.merge(ribbit.craft(), 1, Integer::sum);
            helper.assertTrue(crafts.equals(Map.of(Ribbit.Craft.NITWIT, 4, Ribbit.Craft.GARDENER, 2, Ribbit.Craft.FISHERMAN, 1, Ribbit.Craft.MERCHANT, 1, Ribbit.Craft.SORCERER, 1)), "moradores: " + crafts);
            for (Ribbit ribbit : all) {
                helper.assertTrue(level.noCollision(ribbit), ribbit.craft() + " nasceu na parede");
                helper.assertTrue(ribbit.isPersistenceRequired() && ribbit.home() != null, "sem lar");
                // da casa até a fogueira e de volta
                ribbit.setOnGround(true);
                ribbit.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48.0);
                var path = ribbit.getNavigation().createPath(at, 3);
                helper.assertTrue(path != null && path.canReach(), "o " + ribbit.craft() + " não chega à praça a partir de " + ribbit.position().subtract(Vec3.atLowerCornerOf(at)));
            }
            all.forEach(Entity::discard);
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            about(helper, ItemEntity.class, 40.0).forEach(Entity::discard);
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- os snuffles

    /** Slime muda o penteado, a tesoura leva a felpa, o creme de magma tira o gelo e o casal gelado tem cria gelada. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void smallSnuffleCare(GameTestHelper helper) {
        room(helper, Blocks.GRASS_BLOCK);
        Player player = player(helper, 5.5, 5.5);
        Snuffle one = born(helper, "snuffle", 2.5, 3.5), two = born(helper, "snuffle", 5.0, 3.5);
        for (Snuffle snuffle : List.of(one, two)) snuffle.setAge(0);
        Set<Snuffle.Hair> hair = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            use(one, player, new ItemStack(Items.SLIME_BALL));
            hair.add(one.hair());
        }
        helper.assertTrue(hair.size() == 4, "penteados: " + hair);
        one.setFrosty(true);
        two.setFrosty(true);
        use(one, player, new ItemStack(Items.SHEARS));
        helper.assertTrue(one.isShorn() && onGround(helper).contains(SmallBlocks.FROSTY_FLUFF.asItem()), "largou " + onGround(helper));
        Snuffle warm = puppet(helper, "snuffle", 2.0, 5.5);
        warm.setAge(0);
        warm.setFrosty(true);
        use(warm, player, new ItemStack(Items.MAGMA_CREAM));
        helper.assertTrue(!warm.isFrosty(), "ainda gelado");
        warm.discard();
        for (Snuffle snuffle : List.of(one, two)) use(snuffle, player, new ItemStack(Items.BAKED_POTATO));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(near(helper, Snuffle.class).stream().anyMatch(Snuffle::isBaby), "sem cria"))
                .thenExecute(() -> helper.assertTrue(near(helper, Snuffle.class).stream().filter(Snuffle::isBaby).allMatch(Snuffle::isFrosty), "cria sem gelo")).thenSucceed();
    }

    /** Enfiado na neve fofa ele se sacode e fica gelado. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void smallSnuffleGetsFrosty(GameTestHelper helper) {
        room(helper);
        Snuffle snuffle = puppet(helper, "snuffle", 3.5, 3.5);
        snuffle.setAge(0);
        snuffle.setFrosty(false);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.POWDER_SNOW);
        snuffle.snapTo(helper.absoluteVec(new Vec3(3.5, 1.0, 3.5)), 0.0F, 0.0F);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(snuffle.isFrosty(), "não gelou")).thenExecute(() -> helper.assertTrue(snuffle.getHealth() == snuffle.getMaxHealth(), "a neve o feriu")).thenSucceed();
    }

    /** A felpa gelada descongela com creme de magma, e a comum queima no forno. */
    @GameTest(environment = CALM)
    public void smallFluffBlocks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, 3);
        helper.setBlock(pos, SmallBlocks.FROSTY_FLUFF);
        Player player = player(helper, 3.5, 5.0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MAGMA_CREAM, 2));
        helper.useBlock(pos, player);
        helper.assertTrue(helper.getBlockState(pos).is(SmallBlocks.SNUFFLE_FLUFF) && player.getMainHandItem().getCount() == 1, "não descongelou: " + helper.getBlockState(pos));
        for (var block : List.of(SmallBlocks.SNUFFLE_FLUFF, SmallBlocks.SNUFFLE_CARPET)) helper.assertTrue(new ItemStack(block).has(DataComponents.COOKING_FUEL), block + " não queima");
        helper.succeed();
    }

    // ---------------------------------------------------------------- a fada

    /** A rede e um viveiro vazio guardam a fada; no bloco, ela volta com a cor e o nome. */
    @GameTest(environment = GUEST, maxTicks = 400)
    public void smallPixieLivesInAHabitat(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 5.0, 5.0);
        MeadowPixie pixie = still(helper, "meadow_pixie", 3.5, 3.5);
        pixie.setVariant(1);
        pixie.setCustomName(net.minecraft.network.chat.Component.literal("Sininho"));
        ItemStack tool = new ItemStack(SmallItems.BUG_NET);
        use(pixie, player, tool);
        helper.assertTrue(!pixie.isRemoved(), "apanhou sem viveiro");
        player.getInventory().add(new ItemStack(SmallItems.BUG_HABITAT));
        use(pixie, player, tool);
        ItemStack full = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(SmallItems.PIXIE_HABITATS.get(1))) full = player.getInventory().getItem(i);
        helper.assertTrue(pixie.isRemoved() && !full.isEmpty() && tool.getDamageValue() == 1, "não entrou no viveiro");
        player.setItemInHand(InteractionHand.MAIN_HAND, full);
        BlockPos floor = helper.absolutePos(new BlockPos(3, 0, 3));
        full.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor), net.minecraft.core.Direction.UP, floor, false)));
        List<MeadowPixie> free = near(helper, MeadowPixie.class);
        helper.assertTrue(free.size() == 1 && free.getFirst().getVariant() == 1 && free.getFirst().hasCustomName() && free.getFirst().isPersistenceRequired(), "saiu " + free);
        boolean empty = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) empty |= player.getInventory().getItem(i).is(SmallItems.BUG_HABITAT);
        helper.assertTrue(empty, "o viveiro sumiu");
        leave(player);
        helper.succeed();
    }

    /** Ela voa sem parar e não pousa nem cai. */
    @GameTest(environment = CALM, maxTicks = 2000, skyAccess = true, padding = 24)
    public void smallPixieFlutters(GameTestHelper helper) {
        field(helper, Blocks.GRASS_BLOCK);
        MeadowPixie pixie = at(helper, born(helper, "meadow_pixie", 4.0, 4.0), 4.0, 3.0, 4.0, 0.0F);
        double[] flown = {0.0};
        Vec3[] last = {pixie.position()};
        helper.onEachTick(() -> {
            flown[0] += pixie.position().distanceTo(last[0]);
            last[0] = pixie.position();
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(pixie.tickCount > 200, "esperando")).thenExecute(() -> {
            helper.assertTrue(flown[0] > 6.0 && !pixie.onGround(), "voou " + flown[0]);
            pixie.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- as abelhas

    /** Do ninho cheio quebrado sai a guarda, que ferroa com veneno e definhamento; do ninho sem mel, ninguém. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void smallBeeGuardDefendsTheNest(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 5.0, 1.0, 5.0);
        BlockPos nest = helper.absolutePos(new BlockPos(2, 2, 2));
        BeeGuard.alarm(helper.getLevel(), player, nest, Blocks.BEE_NEST.defaultBlockState());
        BeeGuard.alarm(helper.getLevel(), player, nest, Blocks.BEEHIVE.defaultBlockState().setValue(net.minecraft.world.level.block.BeehiveBlock.HONEY_LEVEL, 5));
        helper.assertTrue(near(helper, BeeGuard.class).isEmpty(), "saiu guarda à toa");
        BeeGuard.alarm(helper.getLevel(), player, nest, Blocks.BEE_NEST.defaultBlockState().setValue(net.minecraft.world.level.block.BeehiveBlock.HONEY_LEVEL, 5));
        int guards = near(helper, BeeGuard.class).size();
        helper.assertTrue(guards == 1 || guards == 2, "guardas: " + guards);
        helper.startSequence().thenWaitUntil(() -> {
            for (BeeGuard guard : near(helper, BeeGuard.class)) if (guard.getTarget() == null) guard.setTarget(player);
            helper.assertTrue(player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.WITHER), "não ferroou");
        }).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** Os feromônios fazem da abelha uma companheira que veste armadura, leva flor e briga pelo dono. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void smallTamedBeeSticksWithItsOwner(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 2.0, 1.0, 2.0);
        net.minecraft.world.entity.animal.bee.Bee bee = (net.minecraft.world.entity.animal.bee.Bee) helper.spawn(EntityTypes.BEE, new Vec3(3.5, 2.0, 3.5));
        ItemStack scent = new ItemStack(SmallItems.QUEEN_PHEROMONES);
        player.setItemInHand(InteractionHand.MAIN_HAND, scent);
        scent.interactLivingEntity(player, bee, InteractionHand.MAIN_HAND);
        List<TamedBee> found = near(helper, TamedBee.class);
        helper.assertTrue(bee.isRemoved() && found.size() == 1 && found.getFirst().isOwnedBy(player) && scent.isEmpty(), "não ficou amiga");
        TamedBee friend = found.getFirst();
        for (Item piece : List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.POPPY)) use(friend, player, new ItemStack(piece));
        helper.assertTrue(friend.flower().is(Items.POPPY) && friend.getItemBySlot(EquipmentSlot.LEGS).is(Items.IRON_LEGGINGS), "não vestiu");
        Mob foe = sturdy(helper, 5.0, 1.0, 5.0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(friend.getMaxHealth() > 30.0F && friend.hasEffect(MobEffects.FIRE_RESISTANCE) && friend.hasEffect(MobEffects.RESISTANCE) && friend.hasEffect(MobEffects.STRENGTH), "efeitos: " + friend.getActiveEffects()))
                .thenWaitUntil(() -> helper.assertTrue(player.tickCount > 80, "o jogador ainda não pode ser ferido"))
                .thenWaitUntil(() -> {
                    if (friend.getTarget() == null) player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(foe), 1.0F);
                    helper.assertTrue(foe.getHealth() < 1000.0F && foe.hasEffect(MobEffects.POISON), "não defendeu o dono");
                }).thenExecute(() -> {
                    use(friend, player, new ItemStack(Items.SHEARS));
                    List<Item> things = onGround(helper);
                    helper.assertTrue(friend.flower().isEmpty() && things.containsAll(List.of(Items.POPPY, Items.IRON_HELMET, Items.IRON_BOOTS)), "a tesoura tirou " + things);
                    player.setShiftKeyDown(true);
                    use(friend, player, ItemStack.EMPTY);
                    helper.assertTrue(friend.isInSittingPose() || ask(friend, "pose").equals("sit"), "não ficou parada");
                    leave(player);
                }).thenSucceed();
    }

    // ---------------------------------------------------------------- os itens

    /** Dois livros iguais fazem o seguinte na bigorna, e a pele do iéti forra a armadura até cinco vezes. */
    @GameTest(environment = GUEST)
    public void smallAnvilWork(GameTestHelper helper) {
        ServerPlayer player = guest(helper, 3.5, 3.5);
        player.giveExperienceLevels(100);
        var anvil = new net.minecraft.world.inventory.AnvilMenu(0, player.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(3, 1, 3))));
        java.util.function.BiFunction<ItemStack, ItemStack, ItemStack> forge = (first, second) -> {
            anvil.getSlot(0).set(first.copy());
            anvil.getSlot(1).set(second.copy());
            anvil.createResult();
            return anvil.getSlot(2).getItem().copy();
        };
        helper.assertTrue(forge.apply(new ItemStack(SmallItems.HEAL_SPELL_BOOK_1), new ItemStack(SmallItems.HEAL_SPELL_BOOK_1)).is(SmallItems.HEAL_SPELL_BOOK_2), "um e um");
        helper.assertTrue(forge.apply(new ItemStack(SmallItems.HEAL_SPELL_BOOK_2), new ItemStack(SmallItems.HEAL_SPELL_BOOK_2)).is(SmallItems.HEAL_SPELL_BOOK_3), "dois e dois");
        helper.assertTrue(forge.apply(new ItemStack(SmallItems.HEAL_SPELL_BOOK_1), new ItemStack(SmallItems.HEAL_SPELL_BOOK_2)).isEmpty(), "um e dois");
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE), hide = new ItemStack(SmallItems.YETI_HIDE, 16);
        for (int i = 1; i <= 5; i++) {
            chest = forge.apply(chest, hide);
            helper.assertTrue(chest.is(Items.IRON_CHESTPLATE) && SmallItems.lining(chest) == i, "pele " + i + ": " + chest);
        }
        helper.assertTrue(forge.apply(chest, hide).isEmpty(), "aceitou a sexta");
        helper.assertTrue(forge.apply(new ItemStack(Items.IRON_SWORD), hide).isEmpty(), "forrou uma espada");
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.doTick();
        helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ARMOR) - 6.3) < 0.02, "armadura " + player.getAttributeValue(Attributes.ARMOR));
        leave(player);
        helper.succeed();
    }

    /** O livro cura quem lê e os bichos dele, e os três descansam juntos. */
    @GameTest(environment = GUEST)
    public void smallHealingBooks(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 5.0, 5.0);
        Sporeling pet = still(helper, "sporeling", 3.0, 3.0), stray = still(helper, "sporeling", 2.0, 5.0);
        pet.tame(player);
        ItemStack book = new ItemStack(SmallItems.HEAL_SPELL_BOOK_2);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        book.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.hasEffect(MobEffects.REGENERATION) && pet.hasEffect(MobEffects.REGENERATION) && !stray.hasEffect(MobEffects.REGENERATION), "regeneração trocada");
        helper.assertTrue(player.getCooldowns().isOnCooldown(new ItemStack(SmallItems.HEAL_SPELL_BOOK_1)) && player.getCooldowns().isOnCooldown(new ItemStack(SmallItems.HEAL_SPELL_BOOK_3)), "os outros livros não descansam");
        leave(player);
        helper.succeed();
    }

    /** A espada em brasa fere mais e põe fogo; fria, é só uma espada. */
    @GameTest(environment = CALM)
    public void smallCinderSwordBurns(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Player player = player(helper, 2.0, 2.0);
        ItemStack sword = new ItemStack(SmallItems.CINDER_SWORD);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        Mob cow = helper.spawn(EntityTypes.COW, new Vec3(3.5, 1.0, 3.5));
        var source = level.damageSources().playerAttack(player);
        helper.assertTrue(sword.getItem().getAttackDamageBonus(cow, 1.0F, source) == 0.0F, "fria e já fere mais");
        SmallItems.CinderSword.ignite(sword, level);
        helper.assertTrue(sword.getItem().getAttackDamageBonus(cow, 1.0F, source) == 4.0F && SmallItems.CinderSword.heat(sword, level) == 4, "calor " + SmallItems.CinderSword.heat(sword, level));
        sword.getItem().hurtEnemy(sword, cow, player);
        helper.assertTrue(cow.isOnFire(), "não pôs fogo");
        helper.succeed();
    }

    /** Todas as receitas da fatia chegaram ao jogo. */
    @GameTest(environment = CALM)
    public void smallRecipesLoad(GameTestHelper helper) {
        var recipes = helper.getLevel().recipeAccess();
        List<String> missing = new ArrayList<>();
        for (String id : List.of("cinder_furnace", "cinder_sword", "flower_crown", "glowing_flower_crown", "sporeling_backpack", "bone_meal_from_yeti_antler", "bug_net", "bug_habitat", "queen_pheromones", "mossy_oak_planks_from_moss_block", "mossy_oak_planks_from_vine",
                "frosty_fluff_from_snuffle_fluff", "frosty_fluff_carpet_from_snuffle_fluff_carpet", "snuffle_fluff_carpet", "frosty_fluff_carpet", "snuffle_fluff_from_frosty_fluff", "snuffle_fluff_carpet_from_frosty_fluff_carpet"))
            if (recipes.byKey(ResourceKey.create(Registries.RECIPE, MysticalCreatures.id(id))).isEmpty()) missing.add(id);
        helper.assertTrue(missing.isEmpty(), "faltam " + missing);
        helper.succeed();
    }

    /** O ovo usado num adulto dá um filhote de quem cruza (e o da mesma cor); os outros não têm filhote. */
    @GameTest(environment = CALM)
    public void smallEggsMakeYoung(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 4.0, 4.0);
        for (String id : List.of("snuffle", "cindershell", "glacier_yeti", "cactem", "lilytad", "tusklin", "hippogryph")) {
            net.mysticalcreatures.entity.mowz.MowzieCreature adult = still(helper, id, 3.0, 3.0);
            if (adult instanceof SmallCreature small) small.setAge(0);
            adult.setVariant(adult.kind().variants.size() - 1);
            use(adult, player, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(MysticalCreatures.id(id + "_spawn_egg"))));
            List<net.mysticalcreatures.entity.mowz.MowzieCreature> young = near(helper, net.mysticalcreatures.entity.mowz.MowzieCreature.class).stream().filter(mob -> mob != adult && mob.isBaby()).toList();
            helper.assertTrue(young.size() == (id.equals("lilytad") ? 0 : 1) && young.stream().allMatch(mob -> mob.getType() == adult.getType() && mob.getVariant() == adult.getVariant()), id + " deu " + young);
            helper.assertTrue(!adult.isBaby(), id + " virou filhote");
            near(helper, net.mysticalcreatures.entity.mowz.MowzieCreature.class).forEach(Entity::discard);
        }
        helper.succeed();
    }
}
