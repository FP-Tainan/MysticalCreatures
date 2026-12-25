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
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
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
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.alex.*;
import net.mysticalcreatures.entity.ice.BodyPart;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.saint.*;
import net.mysticalcreatures.item.AlexItems;

/** As criaturas do Alex's Mobs (fatias 26 a 28): onde nascem, como caçam, o que largam, o verme que se parte e os itens deles. */
public class AlexGameTest {
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest", GRIEF = "mysticalcreatures:ice_grief", NIGHT = "mysticalcreatures:ice_night", RAIN = "mysticalcreatures:ice_rain";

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

    // ---------------------------------------------------------------- números e nascimento

    @GameTest(environment = CALM)
    public void alexNumbersMatchTheOriginal(GameTestHelper helper) {
        // vida, dano, velocidade, armadura, largura, altura
        Object[][] table = {{"bone_serpent", 25.0, 5.0, 0.3, 0.0, 1.2, 1.15}, {"farseer", 70.0, 4.5, 0.35, 6.0, 0.99, 1.5}, {"laviathan", 60.0, 1.0, 0.3, 10.0, 3.3, 2.4}, {"void_worm", 160.0, 5.0, 0.3, 4.0, 3.4, 3.0},
                {"warped_mosco", 100.0, 10.0, 0.3, 10.0, 1.99, 3.25}, {"crimson_mosquito", 10.0, 5.0, 0.25, 0.0, 1.25, 1.15}, {"soul_vulture", 12.0, 4.0, 0.25, 0.0, 0.9, 1.3}, {"straddler", 28.0, 2.0, 0.3, 5.0, 1.65, 3.0}, {"stradpole", 4.0, 1.0, 0.3, 0.0, 0.5, 0.5},
                {"enderiophage", 20.0, 2.0, 0.15, 0.0, 0.85, 1.95}, {"endergrade", 20.0, 2.0, 0.15, 0.0, 0.95, 0.85}, {"cosmaw", 20.0, 1.0, 0.3, 0.0, 1.95, 1.8}, {"mimicube", 30.0, 2.0, 0.45, 0.0, 0.9, 0.9}, {"warped_toad", 30.0, 2.0, 0.2, 0.0, 0.9, 1.4}, {"spectre", 50.0, 2.0, 1.0, 0.0, 3.15, 0.8},
                {"murmur", 30.0, 3.0, 0.2, 0.0, 0.7, 1.45}, {"underminer", 20.0, 3.0, 0.2, 0.0, 0.8, 1.8}, {"skreecher", 2.0, 1.0, 0.2, 0.0, 0.99, 0.95}, {"mungus", 15.0, 1.0, 0.25, 0.0, 0.75, 1.45}, {"cosmic_cod", 4.0, 1.0, 0.35, 0.0, 0.85, 0.4},
                {"sunbird", 20.0, 2.0, 0.3, 0.0, 2.75, 1.5}, {"centipede", 35.0, 8.0, 0.22, 6.0, 0.9, 0.9}, {"guster", 16.0, 1.0, 0.2, 0.0, 1.42, 2.35}, {"dropbear", 22.0, 2.0, 0.25, 0.0, 1.65, 1.5}, {"tusklin", 40.0, 9.0, 0.3, 0.0, 2.2, 1.9},
                {"rocky_roller", 10.0, 2.0, 0.25, 20.0, 1.2, 1.45}, {"flutter", 8.0, 1.0, 0.21, 0.0, 0.5, 0.7}, {"bunfungus", 80.0, 8.0, 0.21, 0.0, 1.85, 2.1}, {"sea_bear", 200.0, 6.0, 0.325, 0.0, 2.4, 1.99}, {"skelewag", 20.0, 3.0, 0.45, 0.0, 2.0, 1.2}, {"froststalker", 24.0, 4.5, 0.3, 12.0, 0.95, 1.15}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            double[] got = {mob.getAttributeBaseValue(Attributes.MAX_HEALTH), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ARMOR), mob.getBbWidth(), mob.getBbHeight()};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            mob.discard();
        }
        for (String id : List.of("bone_serpent", "laviathan", "void_worm", "soul_vulture", "straddler", "stradpole", "warped_toad")) if (!Kind.byId(id).type().fireImmune()) wrong.add(id + " queima");
        helper.assertTrue(wrong.isEmpty(), "difere do original: " + wrong);
        helper.succeed();
    }

    /** O vidente só longe do começo do mundo, o abutre só em cima do poleiro ou da areia das almas, e quem nada na lava nasce nela. */
    @GameTest(environment = CALM)
    public void alexBirthplaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = level.getRespawnData().pos(), here = helper.absolutePos(new BlockPos(3, 2, 3));
        Kind farseer = Kind.byId("farseer"), vulture = Kind.byId("soul_vulture");
        helper.assertTrue(!IceCreature.mayBeBorn(farseer, farseer.type(), level, start.offset(300, 0, 300)), "nasceu perto do começo");
        helper.assertTrue(!IceCreature.mayBeBorn(farseer, farseer.type(), level, start.offset(1000, 0, -1000)), "nasceu a 1400 blocos do começo");
        helper.assertTrue(IceCreature.mayBeBorn(farseer, farseer.type(), level, start.offset(-1500, 0, 1500)), "não nasce a 2100 blocos do começo");
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.STONE);
        helper.assertTrue(!IceCreature.mayBeBorn(vulture, vulture.type(), level, here), "o abutre nasceu na pedra");
        for (var block : List.of(Blocks.BONE_BLOCK, Blocks.SOUL_SAND, Blocks.SOUL_SOIL, Blocks.WARPED_STEM)) {
            helper.setBlock(new BlockPos(3, 1, 3), block);
            helper.assertTrue(IceCreature.mayBeBorn(vulture, vulture.type(), level, here), "o abutre não nasce em " + block);
        }
        for (String id : List.of("bone_serpent", "laviathan", "stradpole")) helper.assertTrue(net.minecraft.world.entity.SpawnPlacements.getPlacementType(Kind.byId(id).type()) == net.minecraft.world.entity.SpawnPlacementTypes.IN_LAVA, id + " não nasce na lava");
        helper.assertTrue(Kind.byId("void_worm").weight == 0, "o verme nasce sozinho");
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void alexSpoils(GameTestHelper helper) {
        room(helper);
        Player killer = player(helper, 5.5, 5.5);
        Object[][] table = {{"bone_serpent", "bone_serpent", Set.of(AlexItems.BONE_SERPENT_TOOTH, Items.BONE, Items.BONE_BLOCK)}, {"farseer", "farseer", Set.of(AlexItems.FARSEER_ARM)}, {"laviathan", "laviathan", Set.of(Items.MAGMA_BLOCK, Items.BLACKSTONE)},
                {"laviathan", "laviathan_obsidian", Set.of(Items.OBSIDIAN, Items.BLACKSTONE)}, {"void_worm", "void_worm", Set.of(AlexItems.VOID_WORM_EYE, AlexItems.VOID_WORM_MANDIBLE)}, {"warped_mosco", "warped_mosco", Set.of(AlexItems.WARPED_MUSCLE, AlexItems.HEMOLYMPH_SAC)},
                {"crimson_mosquito", "crimson_mosquito", Set.of(AlexItems.MOSQUITO_PROBOSCIS)}, {"crimson_mosquito", "crimson_mosquito_full", Set.of(AlexItems.MOSQUITO_PROBOSCIS, AlexItems.BLOOD_SAC)}, {"soul_vulture", "soul_vulture", Set.of(Items.BONE, Items.COAL)},
                {"soul_vulture", "soul_vulture_heart", Set.of(Items.BONE, Items.COAL, AlexItems.SOUL_HEART)}, {"straddler", "straddler", Set.of(AlexItems.STRADDLITE, Items.BASALT)}, {"stradpole", "stradpole", Set.of()},
                {"enderiophage", "enderiophage", Set.of(AlexItems.CAPSID)}, {"cosmaw", "cosmaw", Set.of(Items.CHORUS_FRUIT)}, {"mimicube", "mimicube", Set.of(AlexItems.MIMICREAM)}, {"warped_toad", "warped_toad", Set.of(Items.SHROOMLIGHT, Items.NETHER_WART)},
                {"murmur", "murmur", Set.of(AlexItems.UNSETTLING_KIMONO, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.RED).asItem(), AlexItems.ELASTIC_TENDON)}, {"skreecher", "skreecher", Set.of(AlexItems.SKREECHER_SOUL)}, {"cosmic_cod", "cosmic_cod", Set.of(AlexItems.COSMIC_COD, Items.BONE_MEAL)},
                {"bunfungus", "bunfungus", Set.of(Items.RED_MUSHROOM)}, {"centipede", "centipede", Set.of(AlexItems.CENTIPEDE_LEG)}, {"dropbear", "dropbear", Set.of(AlexItems.DROPBEAR_CLAW)}, {"flutter", "flutter", Set.of(Items.SPORE_BLOSSOM)},
                {"skelewag", "skelewag", Set.of(AlexItems.SKELEWAG_SWORD, AlexItems.FISH_BONES, Items.BONE)}, {"guster", "guster", Set.of(AlexItems.GUSTER_EYE, Items.SAND)}, {"guster", "guster_red", Set.of(AlexItems.GUSTER_EYE, Items.RED_SAND)}, {"guster", "guster_soul", Set.of(AlexItems.GUSTER_EYE, Items.SOUL_SAND)},
                {"rocky_roller", "rocky_roller", Set.of(AlexItems.ROCKY_SHELL, Items.TUFF, Items.POINTED_DRIPSTONE)}, {"froststalker", "froststalker", Set.of(AlexItems.FROSTSTALKER_HORN)}, {"froststalker", "froststalker_spikes", Set.of(AlexItems.FROSTSTALKER_HORN, Items.PACKED_ICE, Items.BLUE_ICE)},
                {"tusklin", "tusklin", Set.of(Items.PORKCHOP, Items.SNOWBALL)}};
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

    // ---------------------------------------------------------------- a serpente de ossos

    /** Nada na lava sem se queimar, salta nela atrás de quem está na margem e o morde. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexBoneSerpentLeapsAtPrey(GameTestHelper helper) {
        lake(helper);
        BoneSerpent serpent = at(helper, born(helper, "bone_serpent", 4.0, 4.0), 4.0, 3.0, 4.0, 90.0F);
        Mob prey = sturdy(helper, -10.0, 7.0, 4.0);
        boolean[] leapt = {false};
        helper.onEachTick(() -> {
            if (serpent.isRemoved()) return;
            if (serpent.getTarget() != prey) serpent.setTarget(prey);
            if (serpent.getY() > helper.absoluteVec(new Vec3(0.0, 7.2, 0.0)).y) leapt[0] = true;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.getHealth() < 1000.0F && leapt[0], "não o alcançou: " + serpent + " salto " + leapt[0])).thenExecute(() -> {
            helper.assertTrue(serpent.getHealth() == serpent.getMaxHealth(), "a lava ou a queda a feriu: " + serpent.getHealth());
            helper.assertTrue(serpent.links() >= BoneSerpent.LEAST && serpent.links() <= BoneSerpent.MOST, "tem " + serpent.links() + " pedaços");
            serpent.discard();
            prey.discard();
        }).thenSucceed();
    }

    /** O corpo vem atrás da cabeça, com o espaço certo entre os pedaços, e o golpe em qualquer um a fere; no seco ela volta para a lava. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexBoneSerpentTrailsItsBody(GameTestHelper helper) {
        lake(helper);
        BoneSerpent serpent = at(helper, born(helper, "bone_serpent", 4.0, 4.0), -10.5, 7.0, 4.0, -90.0F);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(serpent.isInLava() && serpent.tickCount > 60, "não voltou para a lava: " + serpent)).thenExecute(() -> {
            Vec3 front = serpent.position();
            for (int i = 0; i < serpent.links(); i++) {
                double gap = serpent.link(i).distanceTo(front);
                helper.assertTrue(gap > 0.4 && gap < 1.3, "o pedaço " + i + " está a " + gap + " do da frente");
                front = serpent.link(i);
            }
            List<BodyPart> parts = about(helper, BodyPart.class, 24.0).stream().filter(part -> part.owner() == serpent).toList();
            helper.assertTrue(parts.size() == serpent.links(), parts.size() + " caixas para " + serpent.links() + " pedaços");
            float before = serpent.getHealth();
            parts.getLast().hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 4.0F);
            helper.assertTrue(serpent.getHealth() < before, "o golpe na cauda não a feriu");
            BoneSerpent copy = reloaded(helper, serpent);
            helper.assertTrue(copy.links() == serpent.links(), "voltou do disco com " + copy.links() + " pedaços");
            copy.discard();
            serpent.discard();
        }).thenIdle(2).thenExecute(() -> helper.assertTrue(about(helper, BodyPart.class, 24.0).stream().noneMatch(part -> part.owner() == serpent || part.owner() == null), "as caixas ficaram sem dona")).thenSucceed();
    }

    // ---------------------------------------------------------------- o vidente

    /** Escondido, nada o toca; quem chega a nove blocos o faz sair do rasgo, e só então ele ataca. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexFarseerComesOutAndBurns(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Farseer farseer = at(helper, born(helper, "farseer", 4.0, 4.0), 4.0, 2.0, 4.0, 0.0F);
        farseer.setPersistenceRequired();
        ServerPlayer player = hardy(helper, 4.0, 1.0, 16.0);
        boolean[] seen = {false};
        helper.onEachTick(player::doTick);
        helper.startSequence().thenExecuteFor(40, () -> helper.assertTrue(!farseer.isOut() && farseer.idle(), "saiu sem ninguém por perto")).thenExecute(() -> {
            farseer.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 20.0F);
            helper.assertTrue(farseer.getHealth() == farseer.getMaxHealth() && !farseer.isPickable(), "escondido, foi ferido");
            player.snapTo(helper.absoluteVec(new Vec3(4.0, 1.0, 12.0)), 180.0F, 0.0F);
        }).thenWaitUntil(() -> {
            if (farseer.anim() == MowzAnim.FARSEER_EMERGE) seen[0] = true;
            helper.assertTrue(farseer.isOut(), "não saiu");
        }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() <= 994.0F, "o raio não queimou: " + player.getHealth() + " " + farseer + " alvo " + farseer.getTarget())).thenExecute(() -> {
            helper.assertTrue(seen[0], "saiu sem o rasgo");
            Farseer copy = reloaded(helper, farseer);
            helper.assertTrue(copy.isOut(), "voltou do disco escondido");
            copy.discard();
            farseer.discard();
            leave(player);
        }).thenSucceed();
    }

    /** De perto são as mãos, uma por vez; cego, ele não atira. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexFarseerMaulsAndGoesBlind(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Farseer farseer = at(helper, puppet(helper, "farseer", 4.0, 4.0), 4.0, 2.0, 4.0, 0.0F);
        Mob prey = sturdy(helper, 4.0, 1.0, 13.0);
        farseer.comeOut();
        farseer.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100000));
        Set<Integer> hands = new HashSet<>();
        helper.onEachTick(() -> {
            if (farseer.isRemoved()) return;
            farseer.setTarget(prey);
            if (farseer.store() != 0) hands.add(farseer.store());
        });
        int[] since = {0};
        helper.startSequence().thenExecute(() -> since[0] = farseer.tickCount).thenWaitUntil(() -> {
            helper.assertTrue(farseer.tickCount - since[0] > 0 && farseer.distanceTo(prey) < 12.0F, "fugiu");
            // enquanto cego só pode ferir de perto
            if (prey.getHealth() < 1000.0F && hands.isEmpty()) helper.fail("atirou cego");
            helper.assertTrue(prey.getHealth() < 980.0F && hands.size() >= 2, "bateu pouco: " + prey.getHealth() + " mãos " + hands);
        }).thenExecute(() -> {
            farseer.discard();
            prey.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o laviatã

    /** Boia na lava, leva quatro com a sela, e só com o cabresto obedece a quem subiu primeiro. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexLaviathanCarriesFour(GameTestHelper helper) {
        lake(helper);
        Laviathan laviathan = at(helper, born(helper, "laviathan", 4.0, 4.0), 4.0, 4.5, 4.0, 0.0F);
        List<ServerPlayer> riders = new ArrayList<>();
        for (int i = 0; i < 5; i++) riders.add(hardy(helper, -10.0, 7.0, 2.0 + i));
        Vec3[] from = {null};
        helper.onEachTick(() -> riders.forEach(ServerPlayer::doTick));
        helper.startSequence().thenIdle(40).thenExecute(() -> {
            double shell = laviathan.getY() - helper.absoluteVec(new Vec3(0.0, 7.0, 0.0)).y;
            helper.assertTrue(shell > -1.6 && shell < -0.6, "não boia: " + shell);
            use(laviathan, riders.getFirst(), ItemStack.EMPTY);
            helper.assertTrue(!laviathan.isVehicle(), "montou sem sela");
            use(laviathan, riders.getFirst(), new ItemStack(AlexItems.STRADDLE_SADDLE));
            helper.assertTrue(laviathan.isSaddled() && riders.getFirst().getMainHandItem().isEmpty(), "a sela não foi posta");
            for (ServerPlayer rider : riders) use(laviathan, rider, ItemStack.EMPTY);
            helper.assertTrue(laviathan.getPassengers().size() == Laviathan.SEATS, "leva " + laviathan.getPassengers().size());
            helper.assertTrue(laviathan.getControllingPassenger() == null, "obedece sem cabresto");
            laviathan.bridle(true);
            helper.assertTrue(laviathan.getControllingPassenger() == riders.getFirst(), "não obedece ao primeiro");
        }).thenIdle(5).thenExecute(() -> {
            Set<BlockPos> seats = new HashSet<>();
            for (Entity rider : laviathan.getPassengers()) {
                Vec3 seat = rider.position().subtract(laviathan.position());
                helper.assertTrue(seat.horizontalDistance() < 1.3 && seat.y > 0.5 && seat.y < 2.2, "assento em " + seat);
                seats.add(BlockPos.containing(seat.scale(2.0)));
            }
            helper.assertTrue(seats.size() == 4, "dois no mesmo lugar");
            from[0] = laviathan.position();
        }).thenExecuteFor(60, () -> {
            // anda só para onde quem guia olha
            ServerPlayer first = riders.getFirst();
            first.setYRot(0.0F);
            first.zza = 1.0F;
            laviathan.setSpeed(ask(laviathan, "getRiddenSpeed", first));
            laviathan.travel(new Vec3(0.0, 0.0, 1.0));
        }).thenExecute(() -> {
            helper.assertTrue(laviathan.getZ() - from[0].z > 2.0, "não andou: " + laviathan.position().subtract(from[0]));
            Laviathan copy = reloaded(helper, laviathan);
            helper.assertTrue(copy.isSaddled() && copy.isBridled() && !copy.isObsidian(), "o disco perdeu os arreios");
            copy.discard();
            laviathan.ejectPassengers();
            kill(helper, laviathan, riders.getFirst());
        }).thenWaitUntil(() -> {
            List<Item> dropped = about(helper, ItemEntity.class, 16.0).stream().map(item -> item.getItem().getItem()).toList();
            helper.assertTrue(dropped.contains(AlexItems.STRADDLE_SADDLE) && dropped.contains(AlexItems.STRADDLE_HELMET), "largou " + dropped);
        }).thenExecute(() -> riders.forEach(rider -> leave(rider))).thenSucceed();
    }

    /** Quinze segundos de água o endurecem para sempre. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void alexLaviathanHardensInWater(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
        Laviathan laviathan = born(helper, "laviathan", 4.0, 4.0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(laviathan.tickCount > 150, "espera")).thenExecute(() -> helper.assertTrue(!laviathan.isObsidian(), "endureceu cedo")).thenWaitUntil(() -> helper.assertTrue(laviathan.isObsidian(), "não endureceu")).thenExecute(() -> {
            helper.assertTrue(laviathan.tickCount >= Laviathan.QUENCH, "endureceu em " + laviathan.tickCount);
            helper.assertTrue(laviathan.getAttributeValue(Attributes.ARMOR) == 30.0, "armadura " + laviathan.getAttributeValue(Attributes.ARMOR));
            helper.assertTrue("laviathan_obsidian".equals(ask(laviathan, "lootName")), "larga o que largava antes");
            Laviathan copy = reloaded(helper, laviathan);
            helper.assertTrue(copy.isObsidian() && copy.getAttributeValue(Attributes.ARMOR) == 30.0, "o disco o amoleceu");
            copy.discard();
            laviathan.discard();
        }).thenSucceed();
    }

    /** A fumaça dele chama os mosquitos, e o que chega à boca é engolido. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexLaviathanLuresMosquitoes(GameTestHelper helper) {
        lake(helper);
        Laviathan laviathan = at(helper, born(helper, "laviathan", 4.0, 4.0), 4.0, 5.5, 2.0, 0.0F);
        CrimsonMosquito mosquito = at(helper, born(helper, "crimson_mosquito", 4.0, 4.0), -9.0, 11.0, 14.0, 0.0F);
        mosquito.setPersistenceRequired();
        helper.startSequence().thenIdle(5).thenExecute(() -> laviathan.chill(1400)).thenWaitUntil(() -> helper.assertTrue(mosquito.isDeadOrDying(), "não foi comido: " + mosquito.distanceTo(laviathan) + " " + mosquito)).thenExecute(laviathan::discard).thenSucceed();
    }

    /** Duas larvas de mosquito, um filhote; ele não leva sela, e o creme de magma cura. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexLaviathansBreed(GameTestHelper helper) {
        lake(helper);
        Laviathan one = at(helper, born(helper, "laviathan", 4.0, 4.0), 0.0, 5.5, 4.0, 0.0F), other = at(helper, born(helper, "laviathan", 4.0, 4.0), 8.0, 5.5, 4.0, 0.0F);
        Player player = player(helper, 4.0, 4.0);
        player.snapTo(helper.absoluteVec(new Vec3(4.0, 8.0, 4.0)), 0.0F, 0.0F);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            one.setHealth(30.0F);
            use(one, player, new ItemStack(Items.MAGMA_CREAM));
            helper.assertTrue(one.getHealth() == 40.0F, "o creme de magma curou para " + one.getHealth());
            for (Laviathan parent : List.of(one, other)) {
                use(parent, player, new ItemStack(AlexItems.MOSQUITO_LARVA));
                helper.assertTrue(parent.isInLove(), "a larva não agradou");
            }
        }).thenWaitUntil(() -> helper.assertTrue(about(helper, Laviathan.class, 24.0).size() == 3, "ainda sem filhote")).thenExecute(() -> {
            Laviathan baby = about(helper, Laviathan.class, 24.0).stream().filter(Laviathan::isBaby).findFirst().orElseThrow(() -> new AssertionError("o terceiro não é filhote"));
            use(baby, player, new ItemStack(AlexItems.STRADDLE_SADDLE));
            helper.assertTrue(!baby.isSaddled(), "selou o filhote");
            helper.assertTrue(!one.isInLove() && !other.isInLove(), "ainda querem outro");
            about(helper, Laviathan.class, 24.0).forEach(Entity::discard);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o mosquito e o mosco

    /** Agarra-se, bebe até se fartar, solta-se e cospe o sangue de volta. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMosquitoDrinksAndSpits(GameTestHelper helper) {
        field(helper, Blocks.CRIMSON_NYLIUM);
        CrimsonMosquito mosquito = at(helper, puppet(helper, "crimson_mosquito", 4.0, 4.0), 0.0, 1.0, 4.0, 0.0F);
        Mob prey = sturdy(helper, 6.0, 1.0, 4.0);
        int[] most = {0};
        boolean[] spat = {false};
        helper.onEachTick(() -> {
            if (mosquito.isRemoved()) return;
            mosquito.setTarget(prey);
            if (mosquito.held() == prey) most[0] = Math.max(most[0], mosquito.store());
            if (!about(helper, AlexShot.class, 24.0).isEmpty()) spat[0] = true;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(mosquito.held() == prey, "não se agarrou: " + mosquito)).thenWaitUntil(() -> {
            if (mosquito.held() != null) helper.assertTrue(mosquito.distanceTo(prey) < 3.0F, "agarrado de longe");
            helper.assertTrue(most[0] >= CrimsonMosquito.ENOUGH && mosquito.held() == null, "bebeu " + most[0]);
        }).thenWaitUntil(() -> helper.assertTrue(spat[0] && mosquito.store() < most[0], "não cuspiu: " + mosquito.store())).thenExecute(() -> {
            helper.assertTrue(prey.getHealth() <= 994.0F, "tirou só " + (1000.0F - prey.getHealth()));
            mosquito.setStore(2);
            helper.assertTrue("crimson_mosquito_full".equals(ask(mosquito, "lootName")), "cheio, larga como vazio");
            mosquito.discard();
            prey.discard();
        }).thenSucceed();
    }

    /** O golpe o arranca da presa; a mistura distorcida o adoece, e oito segundos depois ele é um mosco. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void alexMosquitoTurnsIntoMosco(GameTestHelper helper) {
        room(helper);
        CrimsonMosquito mosquito = puppet(helper, "crimson_mosquito", 3.5, 3.5);
        Player player = player(helper, 5.5, 5.5);
        mosquito.setCustomName(net.minecraft.network.chat.Component.literal("Zé"));
        int[] since = {0};
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            use(mosquito, player, new ItemStack(AlexItems.WARPED_MIXTURE));
            helper.assertTrue(mosquito.isSick() && player.getMainHandItem().isEmpty(), "não bebeu a mistura");
            since[0] = mosquito.tickCount;
            CrimsonMosquito copy = reloaded(helper, mosquito);
            helper.assertTrue(copy.isSick(), "o disco o curou");
            copy.discard();
        }).thenWaitUntil(() -> helper.assertTrue(mosquito.isRemoved(), "ainda é mosquito")).thenExecute(() -> {
            helper.assertTrue(mosquito.tickCount - since[0] >= CrimsonMosquito.SICKENS - 2, "virou em " + (mosquito.tickCount - since[0]));
            List<WarpedMosco> grown = near(helper, WarpedMosco.class);
            helper.assertTrue(grown.size() == 1 && "Zé".equals(grown.getFirst().getName().getString()), "virou " + grown);
            grown.getFirst().discard();
        }).thenSucceed();
    }

    private static void blow(GameTestHelper helper, MowzAnim anim, int least, int most) {
        field(helper, Blocks.WARPED_NYLIUM);
        WarpedMosco mosco = at(helper, puppet(helper, "warped_mosco", 4.0, 4.0), 4.0, 1.0, 2.0, 0.0F);
        Mob prey = sturdy(helper, 4.0, 1.0, 5.0);
        boolean spits = anim == MowzAnim.WARPED_MOSCO_SPIT, sucks = anim == MowzAnim.WARPED_MOSCO_SUCK;
        if (spits) prey.snapTo(helper.absoluteVec(new Vec3(4.0, 1.0, 10.0)), 0.0F, 0.0F);
        boolean[] held = {false};
        helper.onEachTick(() -> {
            if (mosco.isRemoved()) return;
            set(mosco, "wait", 1000);
            set(mosco, "lost", 0);
            mosco.setTarget(prey);
            if (prey.getVehicle() == mosco) held[0] = true;
        });
        helper.startSequence().thenIdle(3).thenExecute(() -> mosco.animate(anim)).thenWaitUntil(() -> helper.assertTrue(mosco.idle() && mosco.tickCount > anim.ticks, "ainda golpeia")).thenIdle(spits ? 30 : 5).thenExecute(() -> {
            float hurt = 1000.0F - prey.getHealth();
            helper.assertTrue(hurt >= least && hurt <= most, anim + " tirou " + hurt);
            helper.assertTrue(held[0] == sucks, "agarrou: " + held[0]);
            helper.assertTrue(prey.getVehicle() == null, "não soltou a presa");
            mosco.discard();
            prey.discard();
        }).thenSucceed();
    }

    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMoscoPunches(GameTestHelper helper) {
        blow(helper, MowzAnim.WARPED_MOSCO_PUNCH_R, 8, 10);
    }

    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMoscoSlams(GameTestHelper helper) {
        blow(helper, MowzAnim.WARPED_MOSCO_SLAM, 9, 18);
    }

    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMoscoSucks(GameTestHelper helper) {
        blow(helper, MowzAnim.WARPED_MOSCO_SUCK, 6, 45);
    }

    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMoscoSpits(GameTestHelper helper) {
        blow(helper, MowzAnim.WARPED_MOSCO_SPIT, 7, 90);
    }

    /** Quem está longe demais o vê levantar voo e cair em cima; ali perto, ele luta no chão sozinho. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMoscoFliesToDistantPrey(GameTestHelper helper) {
        field(helper, Blocks.WARPED_NYLIUM);
        WarpedMosco mosco = at(helper, born(helper, "warped_mosco", 4.0, 4.0), -10.0, 1.0, 4.0, -90.0F);
        Mob prey = sturdy(helper, 16.0, 1.0, 4.0);
        boolean[] flew = {false};
        Set<MowzAnim> blows = new HashSet<>();
        helper.onEachTick(() -> {
            if (mosco.isRemoved()) return;
            mosco.setTarget(prey);
            if (mosco.isAloft() && mosco.getY() > prey.getY() + 2.0) flew[0] = true;
            if (!mosco.idle()) blows.add(mosco.anim());
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(flew[0] && !mosco.isAloft() && mosco.distanceTo(prey) < 8.0F && blows.size() >= 2 && prey.getHealth() < 980.0F, "voou " + flew[0] + " golpes " + blows + " a " + mosco.distanceTo(prey))).thenExecute(() -> {
            helper.assertTrue(mosco.getHealth() == mosco.getMaxHealth(), "feriu-se na queda");
            mosco.discard();
            prey.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o abutre

    /** Gira por cima, mergulha, e cada bicada lhe dá vida e uma alma; com três, o coração arde. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexVultureStealsSouls(GameTestHelper helper) {
        field(helper, Blocks.SOUL_SAND);
        SoulVulture vulture = at(helper, puppet(helper, "soul_vulture", 4.0, 4.0), 4.0, 1.0, 4.0, 0.0F);
        Mob prey = sturdy(helper, 8.0, 1.0, 4.0);
        vulture.setHealth(5.0F);
        double[] top = {0.0};
        helper.onEachTick(() -> {
            if (vulture.isRemoved()) return;
            vulture.setTarget(prey);
            top[0] = Math.max(top[0], vulture.getY() - prey.getY());
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(vulture.store() > 0, "não bicou: " + vulture)).thenExecute(() -> {
            helper.assertTrue(vulture.getHealth() == 8.0F && prey.getHealth() < 1000.0F, "não roubou vida: " + vulture.getHealth());
            helper.assertTrue(top[0] > 4.0, "atacou rasteiro: " + top[0]);
            helper.assertTrue(!vulture.hasHeart(), "o coração já arde");
        }).thenWaitUntil(() -> helper.assertTrue(vulture.hasHeart(), "só tem " + vulture.store() + " almas")).thenExecute(() -> {
            helper.assertTrue("soul_vulture_heart".equals(ask(vulture, "lootName")), "larga como se não tivesse coração");
            helper.assertTrue(reloaded(helper, vulture).hasHeart(), "o disco levou as almas");
            about(helper, SoulVulture.class, 24.0).forEach(Entity::discard);
            prey.discard();
        }).thenSucceed();
    }

    /** Sem presa, procura um osso e pousa nele. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexVulturePerches(GameTestHelper helper) {
        field(helper, Blocks.SOUL_SAND);
        for (int y = 1; y <= 4; y++) helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(9, y, 9)), Blocks.BONE_BLOCK.defaultBlockState());
        SoulVulture vulture = at(helper, puppet(helper, "soul_vulture", 4.0, 4.0), 2.0, 1.0, 2.0, 0.0F);
        BlockPos perch = helper.absolutePos(new BlockPos(9, 4, 9));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(perch.equals(vulture.perch()), "não achou o poleiro")).thenWaitUntil(() -> helper.assertTrue(!vulture.isAloft() && vulture.blockPosition().equals(perch.above()), "não pousou: " + vulture)).thenExecute(vulture::discard).thenSucceed();
    }

    // ---------------------------------------------------------------- o cavaleiro de basalto

    /** Atira um filhote, que fere quem encontra, quica e, esquecido, some. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexStraddlerSlingsStradpoles(GameTestHelper helper) {
        field(helper, Blocks.BASALT);
        // um cercado: o filhote quica longe, e fora do mapa carregado ele pararia no ar
        for (int x = -14; x <= 21; x++) for (int z = -14; z <= 21; z++) for (int y = 1; y <= 16; y++) if (x == -14 || x == 21 || z == -14 || z == 21 || y == 16) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.BARRIER.defaultBlockState(), 2);
        Straddler straddler = at(helper, puppet(helper, "straddler", 4.0, 4.0), 4.0, 1.0, -6.0, 0.0F);
        Mob prey = sturdy(helper, 4.0, 1.0, 6.0);
        List<Stradpole> thrown = new ArrayList<>();
        helper.onEachTick(() -> {
            if (!straddler.isRemoved()) straddler.setTarget(prey);
            for (Stradpole pole : about(helper, Stradpole.class, 40.0)) if (!thrown.contains(pole)) thrown.add(pole);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.getHealth() < 1000.0F, "não acertou: " + thrown.size() + " atirados, " + straddler)).thenExecute(() -> {
            helper.assertTrue(!thrown.isEmpty() && straddler.getHealth() == straddler.getMaxHealth(), "o próprio filhote o feriu");
            straddler.discard();
        }).thenWaitUntil(() -> helper.assertTrue(thrown.stream().allMatch(Entity::isRemoved), "o filhote atirado não sumiu: " + thrown.stream().filter(pole -> !pole.isRemoved()).map(pole -> pole.position() + " " + pole.isLaunched() + " " + pole.tickCount).toList())).thenExecute(prey::discard).thenSucceed();
    }

    /** Anda por cima da lava sem afundar nem se queimar. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexStraddlerWalksOnLava(GameTestHelper helper) {
        lake(helper);
        Straddler straddler = at(helper, puppet(helper, "straddler", 4.0, 4.0), -10.5, 7.0, 4.0, -90.0F);
        Vec3 there = helper.absoluteVec(new Vec3(12.0, 7.0, 4.0));
        double[] lowest = {100.0};
        helper.onEachTick(() -> {
            if (straddler.isRemoved()) return;
            if (straddler.getNavigation().isDone()) straddler.getNavigation().moveTo(there.x, there.y, there.z, 1.0);
            if (straddler.tickCount > 5) lowest[0] = Math.min(lowest[0], straddler.getY() - helper.absoluteVec(Vec3.ZERO).y);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(straddler.position().subtract(there).horizontalDistance() < 3.0, "não atravessou: " + straddler.position().subtract(there) + " fundo " + lowest[0])).thenExecute(() -> {
            helper.assertTrue(lowest[0] > 5.8, "afundou até " + lowest[0]);
            helper.assertTrue(straddler.getHealth() == straddler.getMaxHealth(), "queimou-se");
            straddler.discard();
        }).thenSucceed();
    }

    /** No balde de lava ele cabe, e do balde ele sai; com larvas, um dia cresce. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexStradpoleBucketAndGrowth(GameTestHelper helper) {
        lake(helper);
        Stradpole pole = at(helper, born(helper, "stradpole", 4.0, 4.0), 4.0, 4.0, 4.0, 0.0F);
        Player player = player(helper, 4.0, 4.0);
        pole.setCustomName(net.minecraft.network.chat.Component.literal("Chaminha"));
        helper.startSequence().thenIdle(30).thenExecute(() -> {
            helper.assertTrue(pole.isInLava() && pole.getHealth() == pole.getMaxHealth(), "não nada na lava: " + pole);
            use(pole, player, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(pole.isAlive(), "coube num balde de água");
            use(pole, player, new ItemStack(Items.LAVA_BUCKET));
            ItemStack bucket = player.getMainHandItem();
            helper.assertTrue(pole.isRemoved() && bucket.is(AlexItems.STRADPOLE_BUCKET), "no balde veio " + bucket);
            ((net.minecraft.world.item.MobBucketItem) bucket.getItem()).checkExtraContent(player, helper.getLevel(), bucket, helper.absolutePos(new BlockPos(4, 4, 4)));
        }).thenExecute(() -> {
            List<Stradpole> out = about(helper, Stradpole.class, 16.0);
            helper.assertTrue(out.size() == 1 && out.getFirst().fromBucket() && "Chaminha".equals(out.getFirst().getName().getString()), "do balde saiu " + out);
            Stradpole again = out.getFirst();
            for (int i = 0; i < 60 && !again.isRemoved(); i++) use(again, player, new ItemStack(AlexItems.MOSQUITO_LARVA));
            List<Straddler> grown = about(helper, Straddler.class, 16.0);
            helper.assertTrue(again.isRemoved() && grown.size() == 1 && "Chaminha".equals(grown.getFirst().getName().getString()), "não cresceu: " + grown);
            grown.getFirst().discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o verme do vazio

    /** A isca que cai abaixo do End o acorda; é um chefe, com a barra e o céu escuro. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexVoidWormTakesTheBait(GameTestHelper helper) {
        hold(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = helper.absoluteVec(new Vec3(4.0, 20.0, 4.0));
        ItemEntity bait = new ItemEntity(level, at.x, level.getMinY() - 12.0, at.z, new ItemStack(AlexItems.MYSTERIOUS_WORM)), high = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(AlexItems.MYSTERIOUS_WORM)), other = new ItemEntity(level, at.x, level.getMinY() - 12.0, at.z, new ItemStack(Items.CHORUS_FRUIT));
        helper.assertTrue(AlexItems.isBait(level, bait) && !AlexItems.isBait(level, high) && !AlexItems.isBait(level, other), "a isca é outra coisa");
        VoidWorm worm = VoidWorm.summon(level, at);
        helper.assertTrue(worm != null && worm.links() >= VoidWorm.LEAST && worm.links() <= VoidWorm.MOST, "veio " + worm);
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            helper.assertTrue(worm.isAlive() && (Boolean) ask(worm, "barShown") && (Boolean) ask(worm, "barDarkens"), "sem barra de chefe");
            helper.assertTrue(!worm.removeWhenFarAway(1.0E6), "some de longe");
            VoidWorm copy = reloaded(helper, worm);
            helper.assertTrue(copy.links() == worm.links() && !copy.isSplinter(), "o disco o encurtou");
            copy.discard();
            worm.discard();
        }).thenSucceed();
    }

    /** O golpe num pedaço só fere o pedaço; quebrado, o que vinha atrás vira outro verme, com metade da vida e sem despojos. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexVoidWormSplits(GameTestHelper helper) {
        hold(helper);
        ServerLevel level = helper.getLevel();
        VoidWorm worm = VoidWorm.summon(level, helper.absoluteVec(new Vec3(4.0, 40.0, 4.0)));
        Will.remove(worm);
        worm.setStore(30);
        int[] when = {0};
        // conta pelos ticks do verme: o pedaço do mapa pode demorar a andar
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(worm.tickCount > 20, "espera")).thenExecute(() -> {
            when[0] = worm.tickCount;
            var blow = level.damageSources().generic();
            helper.assertTrue(worm.hurtPart(level, blow, 20.0F, 10) && worm.pieceHealth(10) == 10.0F, "o pedaço ficou com " + worm.pieceHealth(10));
            helper.assertTrue(worm.getHealth() == worm.getMaxHealth(), "a cabeça sentiu");
            helper.assertTrue(!worm.hurtPart(level, blow, 20.0F, 10), "bateu duas vezes no mesmo instante");
        }).thenWaitUntil(() -> helper.assertTrue(worm.tickCount > when[0] + 12, "espera")).thenExecute(() -> {
            worm.hurtPart(level, level.damageSources().generic(), 20.0F, 10);
            helper.assertTrue(worm.links() == 10, "sobraram " + worm.links());
            List<VoidWorm> half = about(helper, VoidWorm.class, 60.0).stream().filter(VoidWorm::isSplinter).toList();
            helper.assertTrue(half.size() == 1 && half.getFirst().links() == 18, "a outra metade é " + half);
            VoidWorm other = half.getFirst();
            helper.assertTrue(other.getMaxHealth() == 80.0F && "".equals(ask(other, "lootName")) && !(Boolean) ask(other, "barShown"), "a metade é um chefe inteiro");
            VoidWorm copy = reloaded(helper, other);
            helper.assertTrue(copy.isSplinter() && copy.links() == 18, "o disco juntou as metades");
            copy.discard();
            other.discard();
            worm.discard();
        }).thenSucceed();
    }

    /** Entra num rasgo, sai pelo outro, e a cauda vem pelo mesmo caminho. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexVoidWormGoesThroughRifts(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        ServerLevel level = helper.getLevel();
        VoidWorm worm = VoidWorm.summon(level, helper.absoluteVec(new Vec3(-6.0, 24.0, 4.0)));
        Will.remove(worm);
        Vec3 exit = helper.absoluteVec(new Vec3(14.0, 10.0, 4.0));
        boolean[] there = {false};
        double[] widest = {0.0};
        helper.onEachTick(() -> {
            if (worm.isRemoved()) return;
            if (worm.position().distanceToSqr(exit) < 9.0) there[0] = true;
            for (int i = 1; i < worm.links(); i++) widest[0] = Math.max(widest[0], worm.link(i).distanceTo(worm.link(i - 1)));
        });
        helper.startSequence().thenIdle(10).thenExecute(() -> {
            worm.openWay(level, exit);
            helper.assertTrue(about(helper, VoidPortal.class, 40.0).size() == 2, "abriu " + about(helper, VoidPortal.class, 40.0).size());
        }).thenWaitUntil(() -> helper.assertTrue(there[0], "não atravessou: " + worm.position().distanceTo(exit)))
                .thenWaitUntil(() -> helper.assertTrue(widest[0] > 10.0, "o corpo não ficou dividido entre os dois lados: " + widest[0])).thenExecute(() -> {
            worm.discard();
            about(helper, VoidPortal.class, 60.0).forEach(Entity::discard);
        }).thenSucceed();
    }

    /** Cospe, sobe e cai de boca aberta em cima da presa; morto, o olho e as mandíbulas ficam no ar. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 32)
    public void alexVoidWormFightsAndFalls(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        ServerLevel level = helper.getLevel();
        VoidWorm worm = VoidWorm.summon(level, helper.absoluteVec(new Vec3(4.0, 14.0, 4.0)));
        Will.remove(worm);
        Mob prey = sturdy(helper, 4.0, 1.0, 4.0);
        Set<VoidWorm.Mode> modes = new HashSet<>();
        boolean[] spat = {false};
        helper.onEachTick(() -> {
            if (worm.isRemoved() || worm.isDeadOrDying()) return;
            worm.setTarget(prey);
            put(worm, VoidWorm.class, "nextGate", 1000);
            modes.add(worm.mode());
            if (!about(helper, AlexShot.class, 30.0).isEmpty()) spat[0] = true;
        });
        Player killer = player(helper, 4.0, 4.0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(modes.size() == 3 && spat[0] && prey.getHealth() < 992.0F, "fez " + modes + " cuspiu " + spat[0] + " tirou " + (1000.0F - prey.getHealth()))).thenExecute(() -> {
            worm.snapTo(helper.absoluteVec(new Vec3(4.0, 8.0, 4.0)), 0.0F, 0.0F);
            kill(helper, worm, killer);
            helper.assertTrue(worm.isDeadOrDying(), "não morreu");
        }).thenWaitUntil(() -> helper.assertTrue(worm.isRemoved(), "ainda se desfaz")).thenExecute(() -> {
            List<ItemEntity> left = about(helper, ItemEntity.class, 30.0);
            int eyes = left.stream().filter(item -> item.getItem().is(AlexItems.VOID_WORM_EYE)).mapToInt(item -> item.getItem().getCount()).sum(), jaws = left.stream().filter(item -> item.getItem().is(AlexItems.VOID_WORM_MANDIBLE)).mapToInt(item -> item.getItem().getCount()).sum();
            helper.assertTrue(eyes == 1 && jaws == 2 && left.stream().allMatch(ItemEntity::isNoGravity), "largou " + eyes + " olhos e " + jaws + " mandíbulas");
            left.forEach(Entity::discard);
            prey.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os rasgos e os itens

    /** Quem entra num rasgo sai pelo outro, e o rasgo se fecha no fim da vida dele. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexRiftsCarryPeople(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        ServerLevel level = helper.getLevel();
        VoidPortal in = VoidPortal.open(level, helper.absoluteVec(new Vec3(-4.0, 2.0, 4.0)), net.minecraft.core.Direction.EAST, 120), out = VoidPortal.open(level, helper.absoluteVec(new Vec3(14.0, 6.0, 4.0)), net.minecraft.core.Direction.DOWN, 120);
        VoidPortal.pair(in, out);
        Mob sheep = helper.spawn(EntityTypes.SHEEP, new Vec3(-4.0, 1.0, 4.0));
        Will.remove(sheep);
        helper.startSequence().thenIdle(10).thenExecute(() -> helper.assertTrue(sheep.distanceTo(in) < 3.0F, "passou antes de abrir")).thenWaitUntil(() -> helper.assertTrue(sheep.position().distanceTo(helper.absoluteVec(new Vec3(14.0, 4.0, 4.0))) < 5.0, "não passou: " + sheep.position())).thenWaitUntil(() -> helper.assertTrue(in.isRemoved() && out.isRemoved(), "não se fecharam")).thenExecute(sheep::discard).thenSucceed();
    }

    /** O talhador leva cinco segundos e abre o caminho de casa. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexCarverOpensTheWayHome(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 4.0);
        ItemStack carver = new ItemStack(AlexItems.DIMENSIONAL_CARVER);
        player.setItemInHand(InteractionHand.MAIN_HAND, carver);
        helper.assertTrue(carver.getUseDuration(player) == 100, "leva " + carver.getUseDuration(player));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            carver.finishUsingItem(helper.getLevel(), player);
            helper.assertTrue(carver.getDamageValue() == 1 && player.getCooldowns().isOnCooldown(carver), "não gastou");
            List<VoidPortal> rift = about(helper, VoidPortal.class, 16.0);
            helper.assertTrue(rift.size() == 1, "abriu " + rift.size());
            player.setPos(rift.getFirst().position().subtract(0.0, 0.9, 0.0));
        }).thenWaitUntil(() -> {
            player.doTick();
            helper.assertTrue(player.position().distanceTo(helper.absoluteVec(new Vec3(4.0, 1.0, 4.0))) > 30.0, "ainda está aqui");
        }).thenExecute(() -> {
            BlockPos start = player.level().getServer().overworld().getRespawnData().pos();
            helper.assertTrue(Vec3.atBottomCenterOf(start).subtract(player.position()).horizontalDistance() < 40.0, "foi parar a " + Vec3.atBottomCenterOf(start).distanceTo(player.position()) + " de casa");
            about(helper, VoidPortal.class, 16.0).forEach(Entity::discard);
            leave(player);
        }).thenSucceed();
    }

    /** As duas armas atiram, não quebram quando acabam e se enchem com a bolsa certa. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexSprayersShootAndRefill(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Player player = player(helper, 4.0, 0.0);
        Mob prey = sturdy(helper, 4.0, 1.0, 6.0);
        face(player, prey);
        player.setXRot(6.0F);
        for (Object[] row : new Object[][] {{AlexItems.BLOOD_SPRAYER, AlexItems.BLOOD_SAC, AlexItems.HEMOLYMPH_SAC}, {AlexItems.HEMOLYMPH_BLASTER, AlexItems.HEMOLYMPH_SAC, AlexItems.BLOOD_SAC}}) {
            ItemStack gun = new ItemStack((Item) row[0]);
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);
            gun.setDamageValue(gun.getMaxDamage() - 1);
            player.getInventory().setItem(9, new ItemStack((Item) row[2], 3));
            helper.assertTrue(!gun.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && gun.getDamageValue() == gun.getMaxDamage() - 1, gun + " encheu com a bolsa errada");
            player.getInventory().setItem(10, new ItemStack((Item) row[1], 3));
            helper.assertTrue(gun.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && gun.getDamageValue() == 0 && player.getInventory().getItem(10).getCount() == 2, gun + " não encheu");
            gun.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(gun.getDamageValue() == 1, gun + " não gastou o tiro");
            player.getInventory().setItem(10, ItemStack.EMPTY);
        }
        helper.assertTrue(about(helper, AlexShot.class, 24.0).size() == 2, "saíram " + about(helper, AlexShot.class, 24.0).size());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.getHealth() < 1000.0F && about(helper, AlexShot.class, 24.0).isEmpty(), "nenhum acertou: " + prey.getHealth() + " " + about(helper, AlexShot.class, 24.0))).thenExecute(prey::discard).thenSucceed();
    }

    /** O tiro do verme persegue por um tempo, e o escudo que o apara fica cinco segundos sem servir. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexVoidShotsHome(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Mob prey = sturdy(helper, 10.0, 1.0, 10.0), owner = dummy(helper, 0.5, 0.5);
        AlexShot.shoot(helper.getLevel(), AlexShot.Flavor.VOID, owner, helper.absoluteVec(new Vec3(4.0, 6.0, 4.0)), new Vec3(0.0, 1.0, 0.0), 0.4, prey);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.getHealth() < 1000.0F, "não o achou")).thenExecute(() -> {
            prey.discard();
            owner.discard();
        }).thenSucceed();
    }

    // ================================================================ fatia 27: o End, os fundos e os cogumelos

    /** Um terreiro com teto de pedra a tantos blocos do chão. */
    private static void cave(GameTestHelper helper, net.minecraft.world.level.block.Block floor, int roof) {
        field(helper, floor);
        for (int x = -14; x <= 21; x++) for (int z = -14; z <= 21; z++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, roof, z)), Blocks.DEEPSLATE.defaultBlockState(), 2);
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

    // ---------------------------------------------------------------- o enderiófago e a gripe

    /** Prende-se à presa e pica até passar a gripe, que lhe custa o olho; depois rouba o de um enderman. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexPhageInfectsAndStealsEyes(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Enderiophage phage = at(helper, born(helper, "enderiophage", 4.0, 4.0), 4.0, 2.0, 4.0, 0.0F);
        Creature prey = strong(still(helper, "endergrade", 9.0, 4.0));
        boolean[] held = {false};
        double[] off = {0.0};
        helper.onEachTick(() -> {
            if (phage.held() != prey) return;
            held[0] = true;
            off[0] = Math.max(off[0], phage.distanceTo(prey));
        });
        net.minecraft.world.entity.monster.Enderman[] tall = {null};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.hasEffect(AlexEffects.ENDER_FLU) && phage.isEyeless(), "não passou a gripe: " + phage + " alvo " + phage.getTarget() + " preso " + held[0])).thenExecute(() -> {
            helper.assertTrue(held[0] && off[0] < 2.0, "picou de longe: " + off[0]);
            helper.assertTrue(prey.getHealth() < 1000.0F && prey.getEffect(AlexEffects.ENDER_FLU).getDuration() > 11000, "a gripe dura " + prey.getEffect(AlexEffects.ENDER_FLU));
            helper.assertTrue(phage.held() == null, "continuou preso");
            Enderiophage copy = reloaded(helper, phage);
            helper.assertTrue(copy.isEyeless(), "o disco devolveu o olho");
            copy.discard();
            prey.discard();
            tall[0] = strong(helper.spawn(EntityTypes.ENDERMAN, new Vec3(6.0, 1.0, 8.0)));
            tall[0].setNoAi(true);
        }).thenWaitUntil(() -> {
            // à toa ele voa para qualquer lado, e de longe não vê o enderman
            if (phage.distanceTo(tall[0]) > 14.0F) at(helper, phage, 4.0, 3.0, 4.0, 0.0F);
            helper.assertTrue(!phage.isEyeless(), "não achou outro olho: " + phage + " alvo " + phage.getTarget() + ", enderman " + tall[0].position() + ", idade " + phage.tickCount + " e " + tall[0].tickCount + ", vê " + phage.hasLineOfSight(tall[0]));
        }).thenExecute(() -> {
            helper.assertTrue(tall[0].hasEffect(MobEffects.BLINDNESS), "o enderman ainda enxerga");
            phage.discard();
            tall[0].discard();
        }).thenSucceed();
    }

    /** Quando a gripe acaba, saem do doente tantos quantos os níveis dela, ainda pequenos. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexFluBursts(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Mob sick = sturdy(helper, 4.0, 1.0, 4.0);
        sick.addEffect(new MobEffectInstance(AlexEffects.ENDER_FLU, 40, 2));
        helper.startSequence().thenIdle(20).thenExecute(() -> helper.assertTrue(sick.getHealth() == 1000.0F && about(helper, Enderiophage.class, 16.0).isEmpty(), "adiantou-se")).thenWaitUntil(() -> helper.assertTrue(!sick.hasEffect(AlexEffects.ENDER_FLU), "ainda doente")).thenExecute(() -> {
            List<Enderiophage> out = about(helper, Enderiophage.class, 16.0);
            helper.assertTrue(out.size() == 3 && sick.getHealth() == 970.0F, "saíram " + out.size() + ", ficou com " + sick.getHealth());
            helper.assertTrue(out.stream().allMatch(phage -> phage.growth() < 0.5F && phage.getVariant() == Enderiophage.OVERWORLD), "nasceram crescidos ou de outra dimensão");
        }).thenWaitUntil(() -> helper.assertTrue(about(helper, Enderiophage.class, 30.0).stream().allMatch(phage -> phage.growth() == 1.0F), "não cresceram")).thenExecute(() -> {
            about(helper, Enderiophage.class, 40.0).forEach(Entity::discard);
            sick.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o endergrade

    /** Come a flor do coro, sara com a fruta, e dois bem alimentados têm um filhote. */
    @GameTest(environment = GRIEF, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexEndergradeGrazesAndBreeds(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Endergrade one = at(helper, born(helper, "endergrade", 4.0, 4.0), 4.0, 2.0, 4.0, 0.0F), other = at(helper, born(helper, "endergrade", 4.0, 4.0), 6.0, 2.0, 4.0, 0.0F);
        BlockPos flower = helper.absolutePos(new BlockPos(8, 2, 8));
        helper.getLevel().setBlock(flower.below(), Blocks.CHORUS_PLANT.defaultBlockState(), 2);
        // já velha: a nova pode crescer e virar caule antes de ele chegar
        helper.getLevel().setBlock(flower, Blocks.CHORUS_FLOWER.defaultBlockState().setValue(net.minecraft.world.level.block.ChorusFlowerBlock.AGE, net.minecraft.world.level.block.ChorusFlowerBlock.DEAD_AGE), 2);
        Player player = player(helper, 4.0, 4.0);
        one.starve();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(helper.getLevel().isEmptyBlock(flower), "a flor continua lá: " + one)).thenExecute(() -> {
            one.addEffect(new MobEffectInstance(AlexEffects.ENDER_FLU, 5000));
            one.setHealth(5.0F);
            use(one, player, new ItemStack(Items.CHORUS_FRUIT));
            helper.assertTrue(!one.hasEffect(AlexEffects.ENDER_FLU) && one.getHealth() == 13.0F, "a fruta não curou: " + one.getHealth());
            for (Endergrade parent : List.of(one, other)) {
                parent.setHealth(parent.getMaxHealth());
                use(parent, player, new ItemStack(Items.CHORUS_FRUIT));
                helper.assertTrue(parent.isInLove(), "a fruta não agradou");
            }
        }).thenWaitUntil(() -> helper.assertTrue(about(helper, Endergrade.class, 24.0).stream().filter(Endergrade::isBaby).count() == 1, "sem filhote")).thenExecute(() -> about(helper, Endergrade.class, 40.0).forEach(Entity::discard)).thenSucceed();
    }

    /** Sem a vara ele vai para onde quer; com ela, para onde se olha, até para cima; morto, larga a sela. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexEndergradeFollowsTheChorus(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Endergrade beast = at(helper, born(helper, "endergrade", 4.0, 4.0), 4.0, 2.0, 0.0, 0.0F);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 0.0);
        Vec3[] from = {null};
        helper.onEachTick(player::doTick);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            use(beast, player, ItemStack.EMPTY);
            helper.assertTrue(!beast.isVehicle(), "montou sem sela");
            use(beast, player, new ItemStack(Items.SADDLE));
            use(beast, player, ItemStack.EMPTY);
            helper.assertTrue(beast.isSaddled() && player.getVehicle() == beast && beast.getControllingPassenger() == null, "não montou, ou guia sem a vara");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AlexItems.CHORUS_ON_A_STICK));
            helper.assertTrue(beast.getControllingPassenger() == player, "a vara não guia");
            from[0] = beast.position();
        }).thenExecuteFor(60, () -> {
            player.setYRot(0.0F);
            player.setXRot(-45.0F);
            player.zza = 1.0F;
            beast.setSpeed(ask(beast, "getRiddenSpeed", player));
            beast.travel(ask(beast, "getRiddenInput", player, Vec3.ZERO));
        }).thenExecute(() -> {
            Vec3 went = beast.position().subtract(from[0]);
            helper.assertTrue(went.z > 1.5 && went.y > 0.8 && Math.abs(went.x) < 0.5, "foi para " + went);
            Endergrade copy = reloaded(helper, beast);
            helper.assertTrue(copy.isSaddled(), "o disco tirou a sela");
            copy.discard();
            beast.ejectPassengers();
            kill(helper, beast, player);
        }).thenWaitUntil(() -> helper.assertTrue(about(helper, ItemEntity.class, 24.0).stream().anyMatch(item -> item.getItem().is(Items.SADDLE)), "a sela sumiu")).thenExecute(() -> leave(player)).thenSucceed();
    }

    // ---------------------------------------------------------------- o cosmaw e o bacalhau

    /** O bacalhau na boca: mastiga, engole e escolhe o amigo; depois obedece. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexCosmawMakesFriends(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Cosmaw whale = at(helper, born(helper, "cosmaw", 4.0, 4.0), 4.0, 3.0, 4.0, 0.0F);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 0.0);
        int[] fed = {0};
        helper.onEachTick(player::doTick);
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> {
            if (!whale.isTame() && whale.getMainHandItem().isEmpty()) {
                use(whale, player, new ItemStack(AlexItems.COSMIC_COD, 2));
                helper.assertTrue(whale.getMainHandItem().is(AlexItems.COSMIC_COD) && player.getMainHandItem().getCount() == 1, "não pegou o peixe");
                fed[0]++;
            }
            helper.assertTrue(whale.isTame(), "não gostou de nenhum dos " + fed[0]);
        }).thenExecute(() -> {
            helper.assertTrue(whale.isOwnedBy(player) && whale.petMode() == IceMount.ESCORT, "não segue o amigo: " + whale.petMode());
            use(whale, player, ItemStack.EMPTY);
            helper.assertTrue(whale.petMode() == IceMount.SIT, "não ficou: " + whale.petMode());
            whale.setHealth(whale.getMaxHealth());
            use(whale, player, new ItemStack(AlexItems.COSMIC_COD));
            helper.assertTrue(whale.isInLove(), "o peixe não agradou");
            whale.discard();
            leave(player);
        }).thenSucceed();
    }

    /** O dono que cai no vazio é apanhado no ar e levado ao último chão firme que ela viu. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexCosmawCatchesTheFalling(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Cosmaw whale = at(helper, puppet(helper, "cosmaw", 4.0, 4.0), 4.0, 4.0, 4.0, 0.0F);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 0.0);
        whale.tame(player);
        ask(whale, "command", IceMount.ESCORT);
        int[] step = {0};
        helper.onEachTick(() -> {
            player.doTick();
            if (step[0] != 1) return;
            // quem joga de longe manda a queda pronta: aqui ela é feita à mão
            if (player.getVehicle() == null) {
                player.setPos(player.getX(), player.getY() - 0.4, player.getZ());
                player.fallDistance += 0.4;
                player.setOnGround(false);
            } else {
                step[0] = 2;
            }
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(whale.tickCount > 20, "espera")).thenExecute(() -> {
            player.setPos(helper.absoluteVec(new Vec3(10.0, 30.0, 10.0)));
            step[0] = 1;
        }).thenWaitUntil(() -> helper.assertTrue(player.getVehicle() == whale, "não o apanhou: a " + whale.distanceTo(player))).thenExecute(() -> {
            helper.assertTrue(player.fallDistance == 0.0 && player.getY() < whale.getY(), "carrega por cima, ou a queda continua");
        }).thenWaitUntil(() -> helper.assertTrue(player.getVehicle() == null, "ainda o carrega: " + whale)).thenExecute(() -> {
            double high = player.getY() - helper.absoluteVec(new Vec3(0.0, 1.0, 0.0)).y;
            helper.assertTrue(high > -0.1 && high < 2.5 && player.getHealth() == 1000.0F, "largou a " + high + " blocos do chão");
            whale.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Caça o bacalhau vivo. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexCosmawHuntsCod(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Cosmaw whale = at(helper, born(helper, "cosmaw", 4.0, 4.0), 4.0, 3.0, 4.0, 0.0F);
        CosmicCod cod = strong(still(helper, "cosmic_cod", 11.0, 4.0));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cod.getHealth() < 1000.0F, "não o mordeu: " + whale.getTarget())).thenExecute(() -> {
            whale.discard();
            cod.discard();
        }).thenSucceed();
    }

    /** O cardume tem um só guia; ferido um, somem todos juntos. No balde, guarda o nome. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 32)
    public void alexCodSchoolVanishes(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        hold(helper);
        List<CosmicCod> school = new ArrayList<>();
        for (int i = 0; i < 6; i++) school.add(at(helper, born(helper, "cosmic_cod", 4.0, 4.0), 2.0 + i, 5.0, 4.0 + i % 2, 0.0F));
        Player player = player(helper, 4.0, 4.0);
        Vec3[] from = {null};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(school.getFirst().tickCount > 60, "espera")).thenExecute(() -> {
            helper.assertTrue(school.stream().map(CosmicCod::leader).distinct().count() == 1 && school.stream().allMatch(cod -> cod.distanceTo(cod.leader()) < 14.0F), "cardume sem guia, ou espalhado");
            from[0] = school.get(3).position();
            school.get(3).hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
        }).thenIdle(CosmicCod.VANISH + 2).thenExecute(() -> {
            helper.assertTrue(school.stream().allMatch(cod -> cod.position().distanceTo(from[0]) > 5.0), "ficou algum: " + school.stream().map(cod -> cod.position().distanceTo(from[0])).toList());
            Vec3 middle = school.get(3).position();
            helper.assertTrue(school.stream().allMatch(cod -> cod.position().distanceTo(middle) < 24.0), "cada um foi para um lado");
            CosmicCod named = school.getFirst();
            named.setCustomName(net.minecraft.network.chat.Component.literal("Escama"));
            use(named, player, new ItemStack(Items.BUCKET));
            ItemStack bucket = player.getMainHandItem();
            helper.assertTrue(named.isRemoved() && bucket.is(AlexItems.COSMIC_COD_BUCKET), "na mão ficou " + bucket);
            ((net.minecraft.world.item.MobBucketItem) bucket.getItem()).checkExtraContent(null, helper.getLevel(), bucket, helper.absolutePos(new BlockPos(4, 3, 4)));
            List<CosmicCod> out = about(helper, CosmicCod.class, 4.0).stream().filter(CosmicCod::fromBucket).toList();
            helper.assertTrue(out.size() == 1 && "Escama".equals(out.getFirst().getName().getString()), "do balde saiu " + out);
            out.getFirst().discard();
            school.forEach(Entity::discard);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o espectro

    /** Atravessa a parede atrás do coração de alma; a espada não o alcança, a magia sim; a guia puxa quem a segura. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexSpectreComesToTheHeart(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        for (int x = -4; x <= 12; x++) for (int y = 1; y <= 10; y++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, 6)), Blocks.END_STONE.defaultBlockState(), 2);
        Spectre ray = at(helper, born(helper, "spectre", 4.0, 4.0), 4.0, 5.0, 15.0, 0.0F);
        ServerPlayer player = hardy(helper, 4.0, 1.0, -2.0);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AlexItems.SOUL_HEART));
        helper.onEachTick(player::doTick);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ray.distanceTo(player) < 6.0F, "não veio: a " + ray.distanceTo(player))).thenExecute(() -> {
            var sources = helper.getLevel().damageSources();
            helper.assertTrue(!ray.hurtServer(helper.getLevel(), sources.playerAttack(player), 10.0F) && ray.getHealth() == 50.0F, "a espada o feriu");
            helper.assertTrue(ray.hurtServer(helper.getLevel(), sources.magic(), 10.0F) && ray.getHealth() == 40.0F, "a magia não o feriu");
            use(ray, player, new ItemStack(Items.LEAD));
            helper.assertTrue(ray.getLeashHolder() == player, "não aceitou a guia");
            ray.dropLeash();
            Mob cow = helper.spawn(EntityTypes.COW, new Vec3(4.0, 1.0, -8.0));
            ray.snapTo(helper.absoluteVec(new Vec3(4.0, 14.0, 4.0)), 0.0F, 0.0F);
            cow.setDeltaMovement(Vec3.ZERO);
            ask(ray, "tow", cow);
            helper.assertTrue(cow.getDeltaMovement().y > 0.1 && cow.getDeltaMovement().z > 0.05, "não puxou: " + cow.getDeltaMovement());
            cow.discard();
            ray.discard();
            leave(player);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o sapo distorcido

    /** A língua busca o mosquito e ele o engole inteiro; ferido, sara. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexToadEatsMosquitoes(GameTestHelper helper) {
        field(helper, Blocks.WARPED_NYLIUM);
        WarpedToad toad = born(helper, "warped_toad", 4.0, 4.0);
        CrimsonMosquito mosquito = strong(still(helper, "crimson_mosquito", 10.0, 4.0));
        toad.setHealth(10.0F);
        boolean[] lashed = {false};
        helper.onEachTick(() -> {
            if (toad.held() == mosquito && toad.distanceTo(mosquito) > 3.0F) lashed[0] = true;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(mosquito.getHealth() < 1000.0F && lashed[0], "a língua não o alcançou: " + toad.getTarget())).thenExecute(() -> mosquito.snapTo(toad.position().add(1.5, 0.0, 0.0), 0.0F, 0.0F)).thenWaitUntil(() -> helper.assertTrue(mosquito.isDeadOrDying(), "não o engoliu")).thenExecute(() -> {
            helper.assertTrue(toad.getHealth() == 15.0F, "ficou com " + toad.getHealth());
            toad.discard();
        }).thenSucceed();
    }

    /** Com a larva faz um amigo, que obedece; nada na lava sem se queimar e sai dela. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexToadIsAFriendAtHomeInLava(GameTestHelper helper) {
        lake(helper);
        WarpedToad toad = at(helper, born(helper, "warped_toad", 4.0, 4.0), 4.0, 5.0, 4.0, 0.0F);
        ServerPlayer player = hardy(helper, -11.0, 7.0, 4.0);
        double[] deep = {1000.0};
        helper.onEachTick(() -> {
            player.doTick();
            deep[0] = Math.min(deep[0], toad.getY());
        });
        helper.startSequence().thenIdle(60).thenExecute(() -> {
            helper.assertTrue(toad.isInLava() && toad.getHealth() == toad.getMaxHealth() && deep[0] > helper.absoluteVec(new Vec3(0.0, 1.5, 0.0)).y, "afundou ou se queimou: " + toad.getHealth());
            for (int i = 0; i < 80 && !toad.isTame(); i++) use(toad, player, new ItemStack(AlexItems.MOSQUITO_LARVA));
            helper.assertTrue(toad.isOwnedBy(player) && toad.petMode() == IceMount.ESCORT, "nenhuma larva agradou");
        }).thenWaitUntil(() -> helper.assertTrue(!toad.isInLava() && toad.distanceTo(player) < 8.0F, "não veio até o dono: a " + toad.distanceTo(player))).thenExecute(() -> {
            use(toad, player, ItemStack.EMPTY);
            helper.assertTrue(toad.petMode() == IceMount.SIT, "não se sentou");
            float before = toad.getHealth();
            toad.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 8.0F);
            helper.assertTrue(before - toad.getHealth() <= 3.01F, "domado, sentiu " + (before - toad.getHealth()));
            toad.setHealth(10.0F);
            use(toad, player, new ItemStack(Items.SPIDER_EYE));
            helper.assertTrue(toad.getHealth() == 15.0F, "o olho de aranha curou para " + toad.getHealth());
            toad.discard();
            leave(player);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o mimicubo

    /** Copia o que o atacante usa, novo em folha; atira com o arco copiado, come a comida e não larga nada disso. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMimicubeCopiesAndShoots(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Mimicube cube = puppet(helper, "mimicube", 4.0, 4.0);
        Mob foe = sturdy(helper, 4.0, 1.0, 12.0);
        ItemStack bow = new ItemStack(Items.BOW);
        bow.setDamageValue(300);
        foe.setItemSlot(EquipmentSlot.MAINHAND, bow);
        foe.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.BREAD, 5));
        foe.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        helper.startSequence().thenIdle(10).thenExecute(() -> {
            cube.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(foe), 10.0F);
            helper.assertTrue(cube.getMainHandItem().is(Items.BOW) && !cube.getMainHandItem().isDamaged() && cube.getOffhandItem().is(Items.BREAD) && cube.getOffhandItem().getCount() == 1 && cube.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "copiou " + cube.getMainHandItem() + " " + cube.getOffhandItem());
            helper.assertTrue(foe.getMainHandItem().is(Items.BOW), "tirou o do dono");
            cube.setTarget(foe);
        }).thenWaitUntil(() -> {
            cube.setTarget(foe);
            helper.assertTrue(foe.getHealth() < 1000.0F && cube.getOffhandItem().isEmpty(), "não atirou ou não comeu: " + foe.getHealth() + " " + cube.getOffhandItem());
        }).thenExecute(() -> {
            helper.assertTrue(cube.distanceTo(foe) > 3.0F, "foi para cima com o arco");
            cube.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            cube.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            kill(helper, cube, player(helper, 1.0, 1.0));
        }).thenWaitUntil(() -> helper.assertTrue(cube.isRemoved(), "ainda morre")).thenExecute(() -> {
            helper.assertTrue(about(helper, ItemEntity.class, 24.0).stream().allMatch(item -> item.getItem().is(AlexItems.MIMICREAM)), "largou as cópias");
            about(helper, ItemEntity.class, 24.0).forEach(Entity::discard);
            foe.discard();
        }).thenSucceed();
    }

    /** Com a espada e o escudo copiados, vai para cima aos pulos, bate e se cobre. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMimicubeFightsBehindAShield(GameTestHelper helper) {
        field(helper, Blocks.END_STONE);
        Mimicube cube = puppet(helper, "mimicube", 4.0, 4.0);
        Mob foe = sturdy(helper, 4.0, 1.0, 12.0);
        cube.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        cube.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        boolean[] saw = {false, false};
        helper.onEachTick(() -> {
            if (cube.isRemoved()) return;
            cube.setTarget(foe);
            if (cube.isBlocking()) saw[0] = true;
            if (!cube.onGround()) saw[1] = true;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(foe.getHealth() <= 993.0F && saw[0] && saw[1], "tirou " + (1000.0F - foe.getHealth()) + " cobriu-se " + saw[0] + " pulou " + saw[1])).thenExecute(() -> {
            cube.discard();
            foe.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o murmur e o quimono

    /** A cabeça se solta, dá a volta e morde de longe, com o corpo no lugar; o golpe nela vale metade; sem presa, volta aos ombros. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMurmurSendsItsHead(GameTestHelper helper) {
        field(helper, Blocks.DEEPSLATE);
        Murmur murmur = puppet(helper, "murmur", 4.0, -6.0);
        Mob prey = sturdy(helper, 4.0, 1.0, 5.0);
        Vec3 stood = murmur.position();
        boolean[] hunting = {true};
        helper.onEachTick(() -> {
            if (!murmur.isRemoved() && !murmur.isDeadOrDying()) murmur.setTarget(hunting[0] ? prey : null);
        });
        helper.startSequence().thenIdle(10).thenExecute(() -> helper.assertTrue(!murmur.isAngry() && prey.getHealth() == 1000.0F, "mordeu sem dar a volta")).thenWaitUntil(() -> helper.assertTrue(prey.getHealth() < 1000.0F, "a cabeça está em " + murmur.head())).thenExecute(() -> {
            helper.assertTrue(murmur.isAngry() && murmur.head().horizontalDistance() > 6.0, "mordeu com a cabeça em " + murmur.head());
            helper.assertTrue(murmur.position().distanceTo(stood) < 1.0, "o corpo andou " + murmur.position().distanceTo(stood));
            List<BodyPart> skull = about(helper, BodyPart.class, 24.0).stream().filter(part -> part.owner() == murmur).toList();
            helper.assertTrue(skull.size() == 1 && skull.getFirst().position().distanceTo(murmur.position().add(murmur.head())) < 1.5, "a caixa da cabeça está noutro lugar");
            skull.getFirst().hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 8.0F);
            helper.assertTrue(murmur.getHealth() == 26.0F, "o golpe na cabeça deixou " + murmur.getHealth());
            hunting[0] = false;
        }).thenWaitUntil(() -> helper.assertTrue(murmur.head().horizontalDistance() < 0.1 && !murmur.isAngry(), "a cabeça não voltou: " + murmur.head())).thenExecute(() -> kill(helper, murmur, player(helper, 0.0, 0.0))).thenIdle(2).thenExecute(() -> {
            helper.assertTrue(about(helper, BodyPart.class, 24.0).stream().noneMatch(part -> part.owner() == murmur), "a cabeça ficou sem dona");
            prey.discard();
        }).thenSucceed();
    }

    /** De quimono, os mortos-vivos só enxergam como inimigo quem os feriu. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void alexKimonoCalmsTheDead(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 2.5, 1.0, 2.5);
        Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(5.5, 1.0, 5.5));
        Mob spider = helper.spawn(EntityTypes.SPIDER, new Vec3(5.5, 1.0, 2.5));
        zombie.setNoAi(true);
        spider.setNoAi(true);
        helper.assertTrue(zombie.canAttack(player), "nem sem o quimono");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(AlexItems.UNSETTLING_KIMONO));
        helper.assertTrue(!zombie.canAttack(player) && spider.canAttack(player), "o quimono engana quem não devia");
        zombie.setLastHurtByMob(player);
        helper.assertTrue(zombie.canAttack(player), "perdoou quem o feriu");
        zombie.discard();
        spider.discard();
        leave(player);
        helper.succeed();
    }

    // ---------------------------------------------------------------- o subminerador

    /** Bate na pedra que esconde o minério sem gastá-la; some quando chega um jogador; com o presente, só quer aquele minério. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexUnderminerPointsAtOre(GameTestHelper helper) {
        cave(helper, Blocks.DEEPSLATE, 5);
        for (int z = 0; z <= 8; z++) for (int y = 1; y <= 4; y++) for (int x = 9; x <= 12; x++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.STONE.defaultBlockState(), 2);
        BlockPos iron = helper.absolutePos(new BlockPos(10, 2, 2)), gold = helper.absolutePos(new BlockPos(10, 2, 6));
        helper.getLevel().setBlock(iron, Blocks.IRON_ORE.defaultBlockState(), 2);
        Underminer ghost = puppet(helper, "underminer", 4.0, 3.0);
        ServerPlayer player = hardy(helper, 4.0, 1.0, -12.0);
        helper.onEachTick(player::doTick);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ghost.work() != null && (Boolean) ask(ghost, "marked", 4), "não achou o veio: " + ghost.work())).thenExecute(() -> {
            helper.assertTrue(ghost.getMainHandItem().is(AlexItems.GHOSTLY_PICKAXE) && ghost.work().distSqr(iron) <= 4.0 && helper.getLevel().getBlockState(ghost.work()).is(Blocks.STONE), "bate em " + ghost.work());
            player.snapTo(ghost.position().add(-4.0, 0.0, 0.0), 0.0F, 0.0F);
        }).thenWaitUntil(() -> helper.assertTrue(ghost.isGone(), "não sumiu")).thenExecute(() -> {
            helper.assertTrue(!ghost.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 5.0F) && ghost.work() == null, "sumido, ainda apanha ou bate");
            player.snapTo(helper.absoluteVec(new Vec3(4.0, 1.0, -12.0)), 0.0F, 0.0F);
        }).thenWaitUntil(() -> helper.assertTrue(!ghost.isHiding(), "não voltou")).thenExecute(() -> {
            helper.getLevel().setBlock(gold, Blocks.GOLD_ORE.defaultBlockState(), 2);
            use(ghost, player, new ItemStack(Items.GOLD_ORE));
            helper.assertTrue(ghost.wanted() == Blocks.GOLD_ORE, "não aceitou o ouro");
            Underminer copy = reloaded(helper, ghost);
            helper.assertTrue(copy.wanted() == Blocks.GOLD_ORE, "o disco esqueceu o presente");
            copy.discard();
            // de presente aceito, já não foge
            player.snapTo(ghost.position().add(-3.0, 0.0, 0.0), 0.0F, 0.0F);
        }).thenWaitUntil(() -> helper.assertTrue(ghost.work() != null && ghost.work().distSqr(gold) <= 4.0, "não achou o ouro: " + ghost.work() + ", a " + ghost.position().subtract(Vec3.atCenterOf(gold)) + ", escondido " + ghost.isHiding() + ", alvo " + ghost.getTarget() + ", mão " + ghost.getMainHandItem() + ", ouro " + helper.getLevel().getBlockState(gold) + ", quer " + ghost.wanted())).thenExecute(() -> {
            helper.assertTrue(!ghost.isHiding(), "fugiu de quem o presenteou");
            int left = 0;
            for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(9, 1, 0)), helper.absolutePos(new BlockPos(12, 4, 8)))) if (!helper.getLevel().isEmptyBlock(pos)) left++;
            helper.assertTrue(left == 144, "quebrou " + (144 - left) + " blocos");
            ghost.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Cheia a mochila, a picareta guarda o que quebra e devolve quando há lugar. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void alexGhostlyPickaxeKeepsTheSpoils(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 2.5, 1.0, 2.5);
        ItemStack pickaxe = new ItemStack(AlexItems.GHOSTLY_PICKAXE);
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        BlockPos ore = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.getLevel().setBlockAndUpdate(ore, Blocks.IRON_ORE.defaultBlockState());
        player.gameMode.destroyBlock(ore);
        helper.assertTrue(helper.getLevel().isEmptyBlock(ore), "não quebrou");
        ItemStack held = player.getMainHandItem();
        helper.assertTrue(AlexItems.GhostlyPickaxe.kept(held).stream().anyMatch(stack -> stack.is(Items.RAW_IRON)) && near(helper, ItemEntity.class).stream().noneMatch(item -> item.getItem().is(Items.RAW_IRON)), "o ferro não entrou nela: " + AlexItems.GhostlyPickaxe.kept(held));
        player.getInventory().setItem(20, ItemStack.EMPTY);
        helper.startSequence().thenWaitUntil(() -> {
            player.doTick();
            helper.assertTrue(player.getInventory().getItem(20).is(Items.RAW_IRON) && AlexItems.GhostlyPickaxe.kept(player.getMainHandItem()).stream().allMatch(ItemStack::isEmpty), "não devolveu: " + player.getInventory().getItem(20));
        }).thenExecute(() -> leave(player)).thenSucceed();
    }

    // ---------------------------------------------------------------- o skreecher

    /** Pendurado no teto, segue quem passa e bate palmas até o guardião vir, uma vez só; o golpe o derruba. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexSkreecherCallsTheWarden(GameTestHelper helper) {
        cave(helper, Blocks.SCULK, 7);
        ServerLevel level = helper.getLevel();
        var deep = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(net.minecraft.world.level.biome.Biomes.DEEP_DARK);
        net.minecraft.server.commands.FillBiomeCommand.fill(level, helper.absolutePos(new BlockPos(-12, 0, -12)), helper.absolutePos(new BlockPos(18, 8, 18)), deep);
        Skreecher scout = born(helper, "skreecher", 4.0, 4.0);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 14.0);
        boolean[] clapped = {false};
        helper.onEachTick(() -> {
            player.doTick();
            if (scout.isClapping()) clapped[0] = true;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(scout.isClinging() && scout.getY() > helper.absoluteVec(new Vec3(0.0, 2.0, 0.0)).y, "não subiu ao teto: " + scout + " pula " + scout.isJumping())).thenWaitUntil(() -> helper.assertTrue(clapped[0], "não bateu palmas: a " + scout.distanceTo(player))).thenWaitUntil(() -> helper.assertTrue(about(helper, net.minecraft.world.entity.monster.warden.Warden.class, 24.0).size() == 1, "o guardião não veio")).thenExecute(() -> {
            helper.assertTrue(scout.isClinging(), "chamou do chão");
            Skreecher copy = reloaded(helper, scout);
            helper.assertTrue(copy.isClinging() && (Boolean) get(copy, "summoned"), "o disco deixa chamar outro");
            copy.discard();
            scout.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
            scout.setHealth(100.0F);
            scout.hurtServer(level, level.damageSources().playerAttack(player), 1.0F);
            helper.assertTrue(!scout.isClinging() && !scout.isClapping(), "ferido, continuou no teto");
            about(helper, net.minecraft.world.entity.monster.warden.Warden.class, 40.0).forEach(Entity::discard);
        }).thenWaitUntil(() -> helper.assertTrue(scout.onGround(), "não caiu")).thenExecute(() -> {
            scout.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Só nasce em cima do sculk. */
    @GameTest(environment = CALM)
    public void alexSkreecherIsBornOnSculk(GameTestHelper helper) {
        Kind kind = Kind.byId("skreecher");
        for (Object[] row : new Object[][] {{Blocks.SCULK, true}, {Blocks.DEEPSLATE, false}}) {
            helper.setBlock(new BlockPos(3, 1, 3), (net.minecraft.world.level.block.Block) row[0]);
            helper.assertTrue(IceCreature.mayBeBorn(kind, kind.type(), helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 3))) == (Boolean) row[1], "em " + row[0]);
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- o mungo

    /** Leva até cinco do mesmo cogumelo, que a tesoura colhe; o raio faz crescer um gigante e gasta um. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMungusGrowsMushrooms(GameTestHelper helper) {
        field(helper, Blocks.MYCELIUM);
        hold(helper);
        Mungus mungus = born(helper, "mungus", 4.0, 4.0);
        Player player = player(helper, 4.0, 4.0);
        mungus.carry(Mungus.Shroom.RED, 0);
        for (int i = 0; i < 6; i++) use(mungus, player, new ItemStack(Items.RED_MUSHROOM));
        helper.assertTrue(mungus.store() == Mungus.MOST && !player.getMainHandItem().isEmpty(), "leva " + mungus.store());
        use(mungus, player, new ItemStack(Items.BROWN_MUSHROOM));
        helper.assertTrue(mungus.shroom() == Mungus.Shroom.RED && mungus.store() == 5, "misturou");
        use(mungus, player, new ItemStack(Items.SHEARS));
        helper.assertTrue(mungus.store() == 4 && about(helper, ItemEntity.class, 4.0).stream().anyMatch(item -> item.getItem().is(Items.RED_MUSHROOM)), "a tesoura não colheu");
        about(helper, ItemEntity.class, 4.0).forEach(Entity::discard);
        BlockPos sprout = helper.absolutePos(new BlockPos(10, 1, 4));
        helper.getLevel().setBlock(sprout, Blocks.RED_MUSHROOM.defaultBlockState(), 2);
        helper.startSequence().thenWaitUntil(() -> {
            if (mungus.beam() == null) mungus.refresh();
            helper.assertTrue(sprout.equals(mungus.beam()), "não mira nele: " + mungus.beam());
        }).thenExecute(() -> {
            Mungus copy = reloaded(helper, mungus);
            helper.assertTrue(copy.store() == 4 && copy.shroom() == Mungus.Shroom.RED, "o disco mudou os cogumelos");
            copy.discard();
        }).thenWaitUntil(() -> helper.assertTrue(mungus.store() == 3, "o raio não acabou")).thenExecute(() -> {
            int found = 0;
            for (BlockPos pos : BlockPos.betweenClosed(sprout.offset(-6, -2, -6), sprout.offset(6, 10, 6))) if (helper.getLevel().getBlockState(pos).is(Blocks.RED_MUSHROOM_BLOCK) || helper.getLevel().getBlockState(pos).is(Blocks.RED_MUSHROOM)) found++;
            helper.assertTrue(found > 1, "nada cresceu");
            mungus.discard();
        }).thenSucceed();
    }

    /** Morto de costas cheias, estoura e o chão e o bioma viram os do cogumelo dele; a batata venenosa desfaz o bioma. */
    @GameTest(environment = GRIEF, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMungusBurstsAndUndoes(GameTestHelper helper) {
        field(helper, Blocks.NETHERRACK);
        ServerLevel level = helper.getLevel();
        BlockPos here = helper.absolutePos(new BlockPos(4, 1, 4));
        // o do pedaço dele mesmo: o jogo mistura as beiradas com as do vizinho
        java.util.function.Supplier<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> biome = () -> level.getChunkAt(here).getBiome(here.getX(), here.getY(), here.getZ());
        var was = biome.get();
        Mungus full = still(helper, "mungus", 4.0, 4.0), healer = born(helper, "mungus", 5.0, 5.0);
        healer.carry(Mungus.Shroom.RED, 0);
        full.carry(Mungus.Shroom.WARPED, 5);
        helper.assertTrue(full.willBurst() && !healer.willBurst(), "quem estoura é o outro");
        Player player = player(helper, 4.0, 4.0);
        kill(helper, full, player);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(full.isRemoved(), "ainda incha")).thenExecute(() -> {
            int soil = 0;
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(-3, -2, -3), here.offset(3, 0, 3))) if (level.getBlockState(pos).is(Blocks.WARPED_NYLIUM)) soil++;
            helper.assertTrue(soil >= 3, "só " + soil + " blocos viraram");
            helper.assertTrue(biome.get().is(net.minecraft.world.level.biome.Biomes.WARPED_FOREST), "o bioma é " + biome.get());
            healer.snapTo(Vec3.atBottomCenterOf(here), 0.0F, 0.0F);
            use(healer, player, new ItemStack(Items.POISONOUS_POTATO));
        }).thenWaitUntil(() -> {
            // passeando, ele desfaria o do pedaço vizinho
            healer.snapTo(Vec3.atBottomCenterOf(here), 0.0F, 0.0F);
            helper.assertTrue(biome.get().is(was), "o bioma ainda é " + biome.get());
        }).thenExecute(() -> {
            about(helper, Mungus.class, 24.0).forEach(Entity::discard);
        }).thenSucceed();
    }

    /** O mosquito carmesim bebe dos cinco cogumelos distorcidos e adoece; o mungo, seco, já não estoura. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMosquitoDrinksFromTheMungus(GameTestHelper helper) {
        field(helper, Blocks.WARPED_NYLIUM);
        Mungus mungus = strong(still(helper, "mungus", 8.0, 4.0));
        mungus.carry(Mungus.Shroom.WARPED, 5);
        CrimsonMosquito mosquito = at(helper, born(helper, "crimson_mosquito", 4.0, 4.0), 4.0, 3.0, 4.0, 0.0F);
        helper.assertTrue(mungus.isRipe(), "não está no ponto");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(mosquito.isSick() && mungus.isSpent(), "não bebeu: alvo " + mosquito.getTarget() + " preso " + mosquito.held())).thenExecute(() -> {
            helper.assertTrue(!mungus.willBurst() && !mungus.isRipe(), "seco, ainda estoura");
            mungus.discard();
            mosquito.discard();
        }).thenSucceed();
    }

    /** Os esporos fazem um filhote, com o cogumelo de um dos dois. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexMungusesBreed(GameTestHelper helper) {
        field(helper, Blocks.MYCELIUM);
        List<Mungus> parents = List.of(born(helper, "mungus", 3.0, 4.0), born(helper, "mungus", 6.0, 4.0));
        Player player = player(helper, 4.0, 1.0);
        for (Mungus parent : parents) {
            parent.carry(Mungus.Shroom.CRIMSON, 2);
            use(parent, player, new ItemStack(AlexItems.MUNGAL_SPORES));
            helper.assertTrue(parent.isInLove(), "os esporos não agradaram");
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(about(helper, Mungus.class, 16.0).size() == 3, "sem filhote")).thenExecute(() -> {
            Mungus baby = about(helper, Mungus.class, 16.0).stream().filter(Mungus::isBaby).findFirst().orElseThrow(() -> new AssertionError("o terceiro não é filhote"));
            helper.assertTrue(baby.shroom() == Mungus.Shroom.CRIMSON && baby.store() == 0, "nasceu com " + baby.store() + " " + baby.shroom());
            about(helper, Mungus.class, 24.0).forEach(Entity::discard);
        }).thenSucceed();
    }

    /** O mimicreme devolve um quarto do que o item da outra mão perdeu. */
    @GameTest(environment = CALM)
    public void alexMimicreamMends(GameTestHelper helper) {
        Player player = player(helper, 4.0, 4.0);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD), cream = new ItemStack(AlexItems.MIMICREAM, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, cream);
        player.setItemInHand(InteractionHand.OFF_HAND, sword);
        helper.assertTrue(!cream.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && cream.getCount() == 3, "gastou num item novo");
        sword.setDamageValue(1000);
        cream.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(sword.getDamageValue() == 1000 - sword.getMaxDamage() / 4 && cream.getCount() == 2, "ficou em " + sword.getDamageValue());
        helper.succeed();
    }

    // ---------------------------------------------------------------- bunfungo, centopeia, dropbear e os outros da fatia 28

    /** Um mar de água de margens de pedra, com areia no fundo. */
    private static void sea(GameTestHelper helper) {
        hold(helper);
        for (int x = -12; x <= 19; x++) for (int z = -12; z <= 19; z++) for (int y = -1; y <= 14; y++) {
            boolean shore = x < -8 || x > 15 || z < -8 || z > 15;
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y < 0 ? Blocks.BEDROCK : y == 0 ? Blocks.SAND : y > 7 ? Blocks.AIR : shore ? Blocks.STONE : Blocks.WATER).defaultBlockState(), 2);
        }
    }

    private static float bearLeft(Mob bear) {
        return 1000.0F - bear.getHealth();
    }

    /** Um coelho que come os esporos do mungo cresce até virar bunfungo, e guarda o nome. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void alexSporesMakeABunfungus(GameTestHelper helper) {
        room(helper);
        hold(helper);
        Player player = player(helper, 2.0, 2.0);
        Mob rabbit = helper.spawnWithNoFreeWill(EntityTypes.RABBIT, new BlockPos(4, 1, 4));
        rabbit.setCustomName(net.minecraft.network.chat.Component.literal("Bola de Neve"));
        ItemStack spores = new ItemStack(AlexItems.MUNGAL_SPORES, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, spores);
        spores.interactLivingEntity(player, rabbit, InteractionHand.MAIN_HAND);
        Bunfungus grown = near(helper, Bunfungus.class).stream().findFirst().orElseThrow(() -> new AssertionError("não virou nada"));
        helper.assertTrue(rabbit.isRemoved() && spores.getCount() == 1 && grown.hasCustomName() && grown.store() > 0, "coelho " + rabbit.isRemoved() + ", esporos " + spores.getCount() + ", falta " + grown.store());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(grown.store() == 0, "ainda cresce: " + grown.store())).thenExecute(() -> {
            helper.assertTrue(grown.tickCount >= Bunfungus.GROWS - 2, "cresceu cedo: " + grown.tickCount);
            grown.discard();
        }).thenSucceed();
    }

    /** Vai até quem tem uma cenoura na mão, pede, come e fica mais forte. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexBunfungusBegsForCarrots(GameTestHelper helper) {
        field(helper, Blocks.MYCELIUM);
        Bunfungus rabbit = born(helper, "bunfungus", 4.0, 4.0);
        ServerPlayer player = hardy(helper, 13.0, 1.0, 4.0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 3));
        helper.onEachTick(player::doTick);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(rabbit.isBegging() && rabbit.distanceTo(player) < 4.0F, "não pede: a " + rabbit.distanceTo(player))).thenExecute(() -> {
            rabbit.setHealth(20.0F);
            player.interactOn(rabbit, InteractionHand.MAIN_HAND, rabbit.position());
            helper.assertTrue(rabbit.getMainHandItem().is(Items.CARROT) && player.getMainHandItem().getCount() == 2, "não pegou a cenoura");
        }).thenWaitUntil(() -> helper.assertTrue(rabbit.isCarroted(), "não comeu")).thenExecute(() -> {
            helper.assertTrue(rabbit.hasEffect(MobEffects.STRENGTH) && rabbit.hasEffect(MobEffects.REGENERATION) && rabbit.getHealth() >= 28.0F && rabbit.getMainHandItem().isEmpty(), "a cenoura não fez efeito: " + rabbit.getHealth());
            Bunfungus copy = reloaded(helper, rabbit);
            helper.assertTrue(copy.isCarroted(), "o disco esqueceu a cenoura");
            copy.discard();
            rabbit.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Defende o mungo ferido, salta na presa e a joga longe; dos creepers não quer saber. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexBunfungusGuardsTheMungus(GameTestHelper helper) {
        field(helper, Blocks.MYCELIUM);
        Bunfungus rabbit = strong(born(helper, "bunfungus", 2.0, 4.0));
        Mungus mungus = still(helper, "mungus", 4.0, 7.0);
        Mob foe = sturdy(helper, 11.0, 1.0, 4.0);
        Mob creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new BlockPos(3, 1, 9)), zombie = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(5, 1, 9));
        helper.assertTrue(!(boolean) ask(rabbit, "despises", creeper) && (boolean) ask(rabbit, "despises", zombie), "despreza quem não deve");
        creeper.discard();
        zombie.discard();
        Set<MowzAnim> blows = new HashSet<>();
        helper.onEachTick(() -> {
            if (rabbit.isRemoved()) return;
            blows.add(rabbit.anim());
            if (rabbit.tickCount > 5 && rabbit.getTarget() == null) mungus.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(foe), 0.5F);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bearLeft(foe) > 20.0F && blows.contains(MowzAnim.BUNFUNGUS_SLAM) && blows.contains(MowzAnim.BUNFUNGUS_BELLY), "alvo " + rabbit.getTarget() + ", dano " + bearLeft(foe) + ", golpes " + blows)).thenExecute(() -> {
            rabbit.discard();
            mungus.discard();
            foe.discard();
        }).thenSucceed();
    }

    /** De cinco a oito pedaços, a mordida envenena, e as calças feitas das pernas dela sobem paredes. */
    @GameTest(environment = NIGHT, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexCentipedePoisons(GameTestHelper helper) {
        field(helper, Blocks.DEEPSLATE);
        Centipede centipede = strong(born(helper, "centipede", 3.0, 4.0));
        Mob prey = sturdy(helper, 9.0, 1.0, 4.0);
        helper.onEachTick(() -> {
            if (!centipede.isRemoved() && centipede.getTarget() != prey) centipede.setTarget(prey);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.hasEffect(MobEffects.POISON) && bearLeft(prey) > 4.0F, "não envenenou: a " + centipede.distanceTo(prey))).thenExecute(() -> {
            helper.assertTrue(centipede.links() >= Centipede.LEAST && centipede.links() <= Centipede.MOST, "tem " + centipede.links() + " pedaços");
            List<BodyPart> parts = about(helper, BodyPart.class, 24.0).stream().filter(part -> part.owner() == centipede).toList();
            helper.assertTrue(parts.size() == centipede.links(), parts.size() + " caixas");
            float before = centipede.getHealth();
            parts.getLast().hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 9.0F);
            helper.assertTrue(centipede.getHealth() < before, "o golpe na cauda não a feriu");
            Centipede copy = reloaded(helper, centipede);
            helper.assertTrue(copy.links() == centipede.links(), "voltou do disco com " + copy.links());
            copy.discard();
            centipede.discard();
            prey.discard();
            Player player = player(helper, 4.0, 4.0);
            player.horizontalCollision = true;
            helper.assertTrue(!player.onClimbable(), "sobe sem as calças");
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(AlexItems.CENTIPEDE_LEGGINGS));
            helper.assertTrue(player.onClimbable(), "as calças não sobem");
        }).thenSucceed();
    }

    /** Agarrado ao teto, anda até ficar em cima da presa e se solta; a queda fere quem está embaixo, e não a ele. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexDropBearFallsOnPrey(GameTestHelper helper) {
        cave(helper, Blocks.NETHERRACK, 12);
        DropBear bear = at(helper, born(helper, "dropbear", 4.0, 4.0), 2.0, 10.4, 4.0, 0.0F);
        bear.hang(true);
        Mob prey = sturdy(helper, 9.0, 1.0, 4.0);
        boolean[] seen = {false};
        helper.onEachTick(() -> {
            if (bear.isRemoved()) return;
            if (bear.getTarget() != prey) bear.setTarget(prey);
            if (bear.isDropping() && bear.getY() > prey.getY() + 1.0) seen[0] = true;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(seen[0] && bearLeft(prey) > 1.5F, "caiu " + seen[0] + ", dano " + bearLeft(prey) + ", " + bear)).thenExecute(() -> {
            helper.assertTrue(bear.getHealth() == bear.getMaxHealth() && !bear.isHanging(), "a queda o feriu");
            bear.discard();
            prey.discard();
        }).thenSucceed();
    }

    /** Sem ninguém para caçar, pula de volta para o teto e fica lá. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexDropBearClimbsBack(GameTestHelper helper) {
        cave(helper, Blocks.NETHERRACK, 10);
        DropBear bear = born(helper, "dropbear", 4.0, 4.0);
        int[] hung = {0};
        helper.onEachTick(() -> {
            if (!bear.isRemoved()) hung[0] = bear.isHanging() ? hung[0] + 1 : 0;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bear.tickCount > 5 && bear.onGround(), "espera")).thenExecute(() -> {
            helper.assertTrue(bear.canClimb(), "não vê o teto");
            bear.animate(MowzAnim.DROPBEAR_JUMPUP);
        }).thenWaitUntil(() -> helper.assertTrue(hung[0] > 60, "não ficou no teto: " + hung[0] + " " + bear)).thenExecute(() -> {
            double top = bear.getY() + bear.getBbHeight() - helper.absoluteVec(new Vec3(0.0, 10.0, 0.0)).y;
            helper.assertTrue(Math.abs(top) < 0.35, "longe do teto: " + top);
            DropBear copy = reloaded(helper, bear);
            helper.assertTrue(copy.isHanging(), "o disco o soltou");
            copy.discard();
            bear.discard();
        }).thenSucceed();
    }

    /** Só flores diferentes o conquistam; no vaso fica mais duro, cabe na mão e sai de lá o mesmo. */
    @GameTest(environment = CALM, maxTicks = 400)
    public void alexFlutterWantsNewFlowers(GameTestHelper helper) {
        room(helper);
        Flutter flutter = born(helper, "flutter", 4.0, 4.0);
        Player player = player(helper, 4.0, 4.0);
        use(flutter, player, new ItemStack(Items.DANDELION, 2));
        use(flutter, player, new ItemStack(Items.DANDELION, 2));
        helper.assertTrue(flutter.isShaking() && flutter.flowersEaten() == 1 && player.getMainHandItem().getCount() == 2, "quis a mesma flor");
        for (Item flower : List.of(Items.POPPY, Items.BLUE_ORCHID)) use(flutter, player, new ItemStack(flower));
        helper.assertTrue(!flutter.isTame() && flutter.flowersEaten() == 3, "domado com três flores");
        for (Item flower : List.of(Items.ALLIUM, Items.AZURE_BLUET, Items.RED_TULIP, Items.CORNFLOWER)) if (!flutter.isTame()) use(flutter, player, new ItemStack(flower));
        helper.assertTrue(flutter.isTame() && flutter.isOwnedBy(player), "sete flores e nada");
        use(flutter, player, new ItemStack(Items.FLOWER_POT));
        helper.assertTrue(flutter.isPotted() && flutter.getArmorValue() == 16, "no vaso tem " + flutter.getArmorValue());
        use(flutter, player, new ItemStack(Items.SHEARS));
        helper.assertTrue(!flutter.isPotted() && flutter.getArmorValue() == 0 && onGround(helper).contains(Items.FLOWER_POT), "a tesoura não o tirou do vaso");
        use(flutter, player, new ItemStack(Items.FLOWER_POT));
        flutter.setCustomName(net.minecraft.network.chat.Component.literal("Petúnia"));
        flutter.setHealth(5.0F);
        player.setShiftKeyDown(true);
        use(flutter, player, ItemStack.EMPTY);
        ItemStack potted = player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(AlexItems.POTTED_FLUTTER)).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(flutter.isRemoved() && !potted.isEmpty(), "não coube na mão");
        Flutter back = Flutter.unpack(helper.getLevel(), potted, helper.absoluteVec(new Vec3(5.0, 1.0, 5.0)), 0.0F, player);
        helper.assertTrue(back != null && back.isPotted() && back.getOwnerReference() != null && back.getOwnerReference().getUUID().equals(player.getUUID()) && back.hasCustomName() && back.getHealth() == 5.0F && back.flowersEaten() == flutter.flowersEaten(), "saiu outro do vaso: " + back + ", vaso " + back.isPotted() + ", dono " + back.getOwnerReference() + ", vida " + back.getHealth() + ", flores " + back.flowersEaten());
        back.discard();
        helper.succeed();
    }

    /** Domado, luta voando, com bolas de pólen que vão atrás do alvo. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexFlutterThrowsPollen(GameTestHelper helper) {
        field(helper, Blocks.MOSS_BLOCK);
        Flutter flutter = strong(born(helper, "flutter", 4.0, 4.0));
        ServerPlayer player = hardy(helper, 4.0, 1.0, 1.0);
        flutter.tame(player);
        ask(flutter, "command", IceMount.WANDER);
        Mob foe = sturdy(helper, 10.0, 1.0, 4.0);
        boolean[] flew = {false}, thrown = {false};
        helper.onEachTick(() -> {
            player.doTick();
            if (flutter.isRemoved()) return;
            if (flutter.tickCount > 5 && flutter.getTarget() == null) flutter.setTarget(foe);
            flew[0] |= flutter.isFlying();
            thrown[0] |= about(helper, AlexShot.class, 24.0).stream().anyMatch(shot -> shot.flavor() == AlexShot.Flavor.POLLEN && shot.getOwner() == flutter);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(flew[0] && thrown[0] && bearLeft(foe) >= 3.0F, "voou " + flew[0] + ", atirou " + thrown[0] + ", dano " + bearLeft(foe))).thenExecute(() -> {
            flutter.discard();
            foe.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Do casal nasce um filhote e florescem as azaleias em volta. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 16)
    public void alexFluttersMakeAzaleasBloom(GameTestHelper helper) {
        field(helper, Blocks.MOSS_BLOCK);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 2.0);
        List<Flutter> parents = List.of(born(helper, "flutter", 3.0, 4.0), born(helper, "flutter", 5.0, 4.0));
        for (Flutter flutter : parents) {
            flutter.tame(player);
            ask(flutter, "command", IceMount.WANDER);
        }
        for (int x = -8; x <= 16; x += 2) for (int z = -8; z <= 16; z += 2) if (Math.abs(x - 4) + Math.abs(z - 4) > 1) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.AZALEA.defaultBlockState(), 2);
        helper.onEachTick(() -> {
            player.doTick();
            for (Flutter flutter : parents) if (!flutter.isRemoved() && flutter.age() == 0 && !flutter.isInLove()) ask(flutter, "fallInLove", helper.getLevel());
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(about(helper, Flutter.class, 24.0).size() == 3, "sem filhote: " + parents)).thenExecute(() -> {
            helper.assertTrue(about(helper, Flutter.class, 24.0).stream().anyMatch(Flutter::isBaby), "o terceiro não é filhote");
            boolean bloomed = false;
            for (int x = -10; x <= 18; x++) for (int z = -10; z <= 18; z++) bloomed |= helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, 1, z))).is(Blocks.FLOWERING_AZALEA);
            helper.assertTrue(bloomed, "nenhuma azaleia floresceu");
            about(helper, Flutter.class, 24.0).forEach(Entity::discard);
            leave(player);
        }).thenSucceed();
    }

    /** Ferido, sacode os espinhos e os atira; na água, eles crescem de novo; e a água sob os pés vira gelo. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexFroststalkerShedsSpikes(GameTestHelper helper) {
        field(helper, Blocks.SNOW_BLOCK);
        Froststalker stalker = strong(puppet(helper, "froststalker", 4.0, 4.0));
        Mob foe = sturdy(helper, 7.0, 1.0, 4.0);
        helper.assertTrue(stalker.hasSpikes() && stalker.getArmorValue() == 12, "nasceu com armadura " + stalker.getArmorValue());
        boolean[] thrown = {false};
        helper.onEachTick(() -> {
            if (stalker.isRemoved() || !stalker.hasSpikes()) return;
            thrown[0] |= about(helper, AlexShot.class, 24.0).stream().anyMatch(shot -> shot.flavor() == AlexShot.Flavor.ICE);
            if (stalker.tickCount > 3 && !stalker.isShaking() && !foe.isRemoved()) stalker.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(foe), 1.0F);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(!stalker.hasSpikes(), "não perdeu os espinhos")).thenExecute(() -> {
            helper.assertTrue(thrown[0] && stalker.getArmorValue() == 0, "atirou " + thrown[0] + ", armadura " + stalker.getArmorValue());
            Froststalker copy = reloaded(helper, stalker);
            helper.assertTrue(!copy.hasSpikes() && copy.getArmorValue() == 0, "o disco lhe devolveu os espinhos");
            copy.discard();
            foe.discard();
            for (int x = 8; x <= 12; x++) for (int z = 2; z <= 6; z++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.WATER.defaultBlockState(), 2);
            stalker.snapTo(helper.absoluteVec(new Vec3(10.5, 0.0, 4.5)), 0.0F, 0.0F);
        }).thenWaitUntil(() -> helper.assertTrue(stalker.hasSpikes(), "molhado, não cresceram")).thenExecute(() -> {
            stalker.snapTo(helper.absoluteVec(new Vec3(7.5, 1.0, 4.5)), 0.0F, 0.0F);
        }).thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(9, 0, 4))).is(Blocks.FROSTED_ICE), "a água não congelou: " + helper.relativeVec(stalker.position())  + ", no chão " + stalker.onGround() + ", espinhos " + stalker.hasSpikes() + ", água " + helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(9, 0, 4))) + ", em cima " + helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(9, 1, 4))))).thenExecute(stalker::discard).thenSucceed();
    }

    /** Caça em bando: rodeia, pula e morde; o que um caça, os outros caçam. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexFroststalkersHuntTogether(GameTestHelper helper) {
        field(helper, Blocks.SNOW_BLOCK);
        List<Froststalker> pack = new ArrayList<>();
        for (int i = 0; i < 4; i++) pack.add(strong(born(helper, "froststalker", 1.0 + i * 1.5, 2.0)));
        Mob prey = sturdy(helper, 9.0, 1.0, 9.0);
        Froststalker first = pack.getFirst();
        helper.onEachTick(() -> {
            if (!first.isRemoved() && first.tickCount > 5 && first.getTarget() != prey) first.setTarget(prey);
        });
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(pack.stream().skip(1).allMatch(other -> other.leader() == first), "sem chefe: " + pack.stream().map(Froststalker::leader).toList());
            helper.assertTrue(pack.stream().allMatch(other -> other.getTarget() == prey), "nem todos caçam");
            helper.assertTrue(bearLeft(prey) > 15.0F, "dano " + bearLeft(prey));
        }).thenExecute(() -> {
            pack.forEach(Entity::discard);
            prey.discard();
        }).thenSucceed();
    }

    /** Quem veste o elmo de gelo manda no bando e pode criá-los; do fogo eles fogem. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexFroststalkersObeyTheHelmet(GameTestHelper helper) {
        field(helper, Blocks.SNOW_BLOCK);
        ServerPlayer chief = hardy(helper, 4.0, 1.0, 4.0);
        chief.setItemSlot(EquipmentSlot.HEAD, new ItemStack(AlexItems.FROSTSTALKER_HELMET));
        List<Froststalker> pair = List.of(born(helper, "froststalker", 2.0, 4.0), born(helper, "froststalker", 6.0, 4.0));
        helper.onEachTick(() -> {
            chief.doTick();
            for (Froststalker stalker : pair) if (!stalker.isRemoved() && stalker.age() == 0 && !stalker.isInLove()) use(stalker, chief, new ItemStack(Items.PORKCHOP));
        });
        helper.startSequence().thenWaitUntil(() -> {
            for (Froststalker stalker : pair) helper.assertTrue(stalker.leader() == chief && stalker.getTarget() == null, "não o segue: " + stalker.leader() + " alvo " + stalker.getTarget());
            helper.assertTrue(about(helper, Froststalker.class, 24.0).stream().anyMatch(Froststalker::isBaby), "sem filhote");
        }).thenExecute(() -> {
            helper.assertTrue(chief.getHealth() == 1000.0F, "atacaram o chefe");
            for (Froststalker other : about(helper, Froststalker.class, 24.0)) if (other != pair.getFirst()) other.discard();
            leave(chief);
            BlockPos fire = pair.getFirst().blockPosition().east(2);
            helper.getLevel().setBlock(fire, Blocks.CAMPFIRE.defaultBlockState(), 2);
        }).thenWaitUntil(() -> helper.assertTrue(pair.getFirst().isScared(), "não tem medo do fogo"))
                .thenWaitUntil(() -> helper.assertTrue(!pair.getFirst().isScared(), "não fugiu: " + pair.getFirst())).thenExecute(pair.getFirst()::discard).thenSucceed();
    }

    /** Levanta a presa, gira com ela e a solta; gira também o que está caído no chão. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexGusterSpinsPrey(GameTestHelper helper) {
        field(helper, Blocks.SANDSTONE);
        Guster guster = strong(born(helper, "guster", 4.0, 4.0));
        Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(6, 1, 4));
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        cow.setHealth(1000.0F);
        double floor = helper.absoluteVec(new Vec3(0.0, 1.0, 0.0)).y;
        double[] top = {0.0};
        boolean[] held = {false, false};
        helper.onEachTick(() -> {
            if (guster.isRemoved()) return;
            if (!cow.isRemoved()) {
                if (guster.getTarget() != cow) guster.setTarget(cow);
                top[0] = Math.max(top[0], cow.getY() - floor);
            } else guster.setTarget(null);
            held[0] |= guster.cargo() == cow;
            held[1] |= guster.cargo() instanceof ItemEntity;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(held[0] && top[0] > 1.5 && cow.getHealth() < 1000.0F, "girou " + held[0] + ", subiu " + top[0] + ", vida " + cow.getHealth())).thenExecute(() -> {
            cow.discard();
            Vec3 at = guster.position();
            ItemEntity bone = new ItemEntity(helper.getLevel(), at.x, at.y + 0.1, at.z, new ItemStack(Items.BONE));
            bone.setNoPickUpDelay();
            helper.getLevel().addFreshEntity(bone);
        }).thenWaitUntil(() -> {
            // ele também passeia, e não pode sair do pedaço do mundo que a prova mantém andando
            if (guster.position().distanceTo(helper.absoluteVec(new Vec3(4.0, 1.0, 4.0))) > 14.0) at(helper, guster, 4.0, 1.0, 4.0, 0.0F);
            if (about(helper, ItemEntity.class, 24.0).stream().noneMatch(item -> guster.distanceTo(item) < 1.4F)) helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), guster.getX(), guster.getY() + 0.1, guster.getZ(), new ItemStack(Items.BONE)));
            helper.assertTrue(held[1], "não girou o osso: " + guster + " de " + helper.absoluteVec(new Vec3(4.0, 1.0, 4.0)) + ", alvo " + guster.getTarget() + ", no chão " + guster.onGround() + ", idade " + guster.tickCount
                    + ", itens " + about(helper, ItemEntity.class, 24.0).stream().map(item -> item.position() + " " + item.onGround()).toList());
        }).thenExecute(() -> {
            guster.setHealth(500.0F);
            float before = guster.getHealth();
            guster.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobProjectile(guster, null), 30.0F);
            helper.assertTrue(Math.abs(before - guster.getHealth() - 10.0F) < 0.1F, "a flecha tirou " + (before - guster.getHealth()));
            about(helper, ItemEntity.class, 24.0).forEach(Entity::discard);
            guster.discard();
        }).thenSucceed();
    }

    /** No deserto só com o tempo fechado; no vale das almas, em qualquer hora. A chuva o fere. */
    @GameTest(environment = RAIN, maxTicks = 4000, skyAccess = true, padding = 16)
    public void alexGusterComesWithTheStorm(GameTestHelper helper) {
        field(helper, Blocks.SANDSTONE);
        for (int x = -4; x <= 12; x++) for (int z = -4; z <= 12; z++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.SAND.defaultBlockState(), 2);
        var plains = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
        net.minecraft.server.commands.FillBiomeCommand.fill(helper.getLevel(), helper.absolutePos(new BlockPos(-4, 0, -4)), helper.absolutePos(new BlockPos(12, 8, 12)), plains);
        BlockPos here = helper.absolutePos(new BlockPos(4, 1, 4));
        Kind kind = Kind.byId("guster"), roller = Kind.byId("rocky_roller");
        Guster guster = puppet(helper, "guster", 6.0, 6.0);
        // a chuva da prova leva uns segundos para engrossar
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(IceCreature.mayBeBorn(kind, kind.type(), helper.getLevel(), here), "não nasce na chuva: chove " + helper.getLevel().isRaining() + " " + helper.getLevel().getRainLevel(1.0F) + ", chão " + helper.getLevel().getBlockState(here.below()) + ", bioma " + helper.getLevel().getBiome(here))).thenExecute(() -> {
            helper.assertTrue(!IceCreature.mayBeBorn(roller, roller.type(), helper.getLevel(), here), "o rolador nasceu na areia");
            helper.getLevel().setBlock(here.below(), Blocks.DRIPSTONE_BLOCK.defaultBlockState(), 2);
            helper.assertTrue(!IceCreature.mayBeBorn(kind, kind.type(), helper.getLevel(), here), "nasce fora da areia");
            helper.assertTrue(IceCreature.mayBeBorn(roller, roller.type(), helper.getLevel(), here), "o rolador não nasce no espeleotema");
        }).thenWaitUntil(() -> helper.assertTrue(guster.isInWaterOrRain() && guster.getHealth() < guster.getMaxHealth(), "a chuva não o fere: " + guster)).thenExecute(guster::discard).thenSucceed();
    }

    /** De dia limpo, a areia do deserto fica sem ele. */
    @GameTest(environment = CALM, maxTicks = 4000)
    public void alexGusterStaysAwayInFairWeather(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 0, 3), Blocks.SAND);
        Kind kind = Kind.byId("guster");
        // a chuva das provas anteriores leva uns ticks para passar
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(!helper.getLevel().isRaining(), "a chuva não passa")).thenExecute(() ->
            helper.assertTrue(!IceCreature.mayBeBorn(kind, kind.type(), helper.getLevel(), helper.absolutePos(new BlockPos(3, 1, 3))), "nasceu com sol")
        ).thenSucceed();
    }

    /** Enrola-se e atropela a presa; parado, a casca fere quem bate nele; o espeleotema não o toca. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexRockyRollerRollsOver(GameTestHelper helper) {
        field(helper, Blocks.DRIPSTONE_BLOCK);
        RockyRoller roller = strong(born(helper, "rocky_roller", 2.0, 4.0));
        Mob prey = sturdy(helper, 10.0, 1.0, 4.0);
        roller.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(prey), 1.0F);
        helper.assertTrue(bearLeft(prey) > 0.0F, "a casca não feriu");
        prey.setHealth(1000.0F);
        float before = roller.getHealth();
        roller.hurtServer(helper.getLevel(), helper.getLevel().damageSources().stalagmite(), 10.0F);
        helper.assertTrue(roller.getHealth() == before, "o espeleotema o feriu");
        boolean[] rolled = {false};
        helper.onEachTick(() -> {
            if (roller.isRemoved()) return;
            if (roller.getTarget() != prey) roller.setTarget(prey);
            rolled[0] |= roller.isRolling() && roller.isAngry();
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(rolled[0] && bearLeft(prey) >= 5.0F, "rolou " + rolled[0] + ", dano " + bearLeft(prey) + ", " + roller)).thenExecute(() -> {
            roller.discard();
            prey.discard();
        }).thenSucceed();
    }

    /** Com raiva, a pancada na parede treme tudo e derruba as estalactites. */
    @GameTest(environment = GRIEF, maxTicks = 4000, padding = 24)
    public void alexRockyRollerShakesTheCave(GameTestHelper helper) {
        cave(helper, Blocks.DRIPSTONE_BLOCK, 7);
        for (int x = 4; x <= 9; x++) for (int z = 2; z <= 6; z++) {
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 7, z)), Blocks.DRIPSTONE_BLOCK.defaultBlockState(), 2);
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 6, z)), Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN), 2);
        }
        for (int y = 1; y <= 4; y++) for (int z = 1; z <= 7; z++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(9, y, z)), Blocks.STONE.defaultBlockState(), 2);
        RockyRoller roller = strong(puppet(helper, "rocky_roller", 3.0, 4.0));
        Mob prey = sturdy(helper, 6.0, 1.0, 8.5);
        helper.onEachTick(() -> {
            if (roller.isRemoved() || roller.tickCount < 5) return;
            roller.setTarget(prey);
            if (roller.isRolling()) return;
            at(helper, roller, 5.5, 1.0, 4.5, -90.0F);
            roller.roll(60);
        });
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(prey.hasEffect(AlexEffects.EARTHQUAKE), "não tremeu: " + roller);
            int left = 0;
            for (int x = 4; x <= 9; x++) for (int z = 2; z <= 6; z++) if (helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, 6, z))).is(Blocks.POINTED_DRIPSTONE)) left++;
            helper.assertTrue(left < 30, "nada caiu do teto");
        }).thenExecute(() -> {
            roller.discard();
            prey.discard();
        }).thenSucceed();
    }

    /** Com o peitoral rochoso, quem corre rola e atropela; agachar para na hora. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 16)
    public void alexRockyChestplateRolls(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 4.0);
        Mob other = sturdy(helper, 5.5, 1.0, 4.0);
        helper.onEachTick(player::doTick);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            player.setSprinting(true);
            player.doTick();
            helper.assertTrue(!net.mysticalcreatures.item.RockRoll.isRolling(player), "rola sem o peitoral");
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(AlexItems.ROCKY_CHESTPLATE));
        }).thenWaitUntil(() -> {
            player.setSprinting(true);
            helper.assertTrue(net.mysticalcreatures.item.RockRoll.isRolling(player) && bearLeft(other) > 1.0F, "dano " + bearLeft(other));
        }).thenExecute(() -> {
            player.doTick();
            helper.assertTrue(player.getPose() == net.minecraft.world.entity.Pose.SWIMMING, "a pose é " + player.getPose());
            player.setSprinting(false);
            player.setShiftKeyDown(true);
            player.doTick();
        }).thenIdle(2).thenExecute(() -> {
            helper.assertTrue(!net.mysticalcreatures.item.RockRoll.isRolling(player), "agachado, ainda rola");
            other.discard();
            leave(player);
        }).thenSucceed();
    }

    /** O graveto risca o círculo na areia, e só na areia; quebrado, devolve a areia. */
    @GameTest(environment = CALM)
    public void alexStickDrawsACircle(GameTestHelper helper) {
        Player player = player(helper, 3.0, 3.0);
        helper.setBlock(new BlockPos(3, 1, 4), Blocks.SAND);
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.RED_SAND);
        helper.setBlock(new BlockPos(5, 1, 4), Blocks.DIRT);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        for (int x = 3; x <= 5; x++) {
            BlockPos pos = helper.absolutePos(new BlockPos(x, 1, 4));
            net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        }
        helper.assertBlockPresent(net.mysticalcreatures.block.AlexBlocks.SAND_CIRCLE, new BlockPos(3, 1, 4));
        helper.assertBlockPresent(net.mysticalcreatures.block.AlexBlocks.RED_SAND_CIRCLE, new BlockPos(4, 1, 4));
        helper.assertBlockPresent(Blocks.DIRT, new BlockPos(5, 1, 4));
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(new BlockPos(3, 1, 4)), helper.getLevel(), helper.absolutePos(new BlockPos(3, 1, 4)), null, null, ItemStack.EMPTY);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(Items.SAND), "quebrado, dá " + drops);
        helper.succeed();
    }

    /** Só ataca quem entra na água de sombreiro; em cima do círculo, aponta, reclama e o deixa em paz. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexSeaBearMindsTheCircle(GameTestHelper helper) {
        sea(helper);
        SeaBear bear = at(helper, born(helper, "sea_bear", 4.0, 4.0), 0.0, 3.0, 4.0, 0.0F);
        ServerPlayer player = hardy(helper, 7.5, 1.0, 4.5);
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 100000));
        BlockPos below = helper.absolutePos(new BlockPos(7, 0, 4));
        helper.getLevel().setBlock(below, net.mysticalcreatures.block.AlexBlocks.SAND_CIRCLE.defaultBlockState(), 2);
        boolean[] pointed = {false};
        helper.onEachTick(() -> {
            player.snapTo(helper.absoluteVec(new Vec3(7.5, 1.0, 4.5)), 0.0F, 0.0F);
            player.doTick();
            pointed[0] |= bear.anim() == MowzAnim.SEABEAR_POINT;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bear.tickCount > 60 && player.isInWater(), "espera")).thenExecute(() -> {
            helper.assertTrue(bear.getTarget() == null, "ataca quem não o ofendeu");
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(AlexItems.SOMBRERO));
        }).thenWaitUntil(() -> helper.assertTrue(pointed[0] && bear.isSulking(), "não apontou: alvo " + bear.getTarget() + ", " + bear)).thenExecute(() -> {
            helper.assertTrue(player.getHealth() == 1000.0F, "feriu quem estava no círculo");
            helper.getLevel().setBlock(below, Blocks.SAND.defaultBlockState(), 2);
        }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 994.0F, "sem o círculo, não ataca: alvo " + bear.getTarget() + ", " + bear)).thenExecute(() -> {
            bear.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Investe com a espada na frente e a sacode de perto; em terra, só se debate. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexSkelewagStabsAndSlashes(GameTestHelper helper) {
        sea(helper);
        Skelewag fish = strong(at(helper, born(helper, "skelewag", 4.0, 4.0), -4.0, 4.0, 4.0, 0.0F));
        Mob prey = sturdy(helper, 10.0, 4.0, 4.0);
        Set<MowzAnim> blows = new HashSet<>();
        boolean[] ashore = {false};
        helper.onEachTick(() -> {
            if (fish.isRemoved() || ashore[0]) return;
            if (prey.isInWater() && fish.getTarget() != prey) fish.setTarget(prey);
            blows.add(fish.anim());
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bearLeft(prey) > 6.0F && blows.contains(MowzAnim.SKELEWAG_STAB) && blows.contains(MowzAnim.SKELEWAG_SLASH), "dano " + bearLeft(prey) + ", golpes " + blows + ", " + fish)).thenExecute(() -> {
            ashore[0] = true;
            prey.discard();
            fish.snapTo(helper.absoluteVec(new Vec3(17.5, 8.0, 4.0)), 0.0F, 0.0F);
        }).thenWaitUntil(() -> helper.assertTrue(!fish.isInWater() && fish.lean(net.mysticalcreatures.entity.ice.Lean.LAND) > 0.0F, "não se debate: " + fish)).thenExecute(fish::discard).thenSucceed();
    }

    /** A espada dele apara como um escudo. */
    @GameTest(environment = GUEST, maxTicks = 4000)
    public void alexSkelewagSwordBlocks(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 4.0);
        Mob foe = dummy(helper, 4.0, 6.0);
        face(player, foe);
        helper.onEachTick(player::doTick);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            face(player, foe);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AlexItems.SKELEWAG_SWORD));
            player.startUsingItem(InteractionHand.MAIN_HAND);
        }).thenWaitUntil(() -> {
            helper.assertTrue(player.isBlocking(), "não apara");
            player.setHealth(500.0F);
            player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(foe), 10.0F);
            helper.assertTrue(player.getHealth() == 500.0F, "o golpe passou: " + player.getHealth());
        }).thenExecute(() -> {
            foe.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Abençoa quem está por perto, amaldiçoa quem o fere, e o brilho dele queima os mortos-vivos. */
    @GameTest(environment = GUEST, maxTicks = 4000, skyAccess = true, padding = 40)
    public void alexSunbirdBlessesAndBurns(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Sunbird bird = strong(at(helper, born(helper, "sunbird", 4.0, 4.0), 4.0, 8.0, 4.0, 0.0F));
        ServerPlayer player = hardy(helper, 4.0, 1.0, 4.0);
        Creature bones = still(helper, "skelewag", 6.0, 6.0);
        boolean[] shone = {false};
        helper.onEachTick(() -> {
            if (bird.isRemoved()) return;
            // o céu fica longe daqui: a prova o prende
            bird.setPos(helper.absoluteVec(new Vec3(4.0, 8.0, 4.0)));
            shone[0] |= bird.isShining();
            player.doTick();
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.hasEffect(AlexEffects.SUNBIRD_BLESSING), "não abençoou")).thenWaitUntil(() -> helper.assertTrue(shone[0] && bones.isOnFire(), "brilhou " + shone[0])).thenExecute(() -> {
            player.fallDistance = 40.0;
            player.setOnGround(false);
            AlexEffects.tick(player);
            helper.assertTrue(player.fallDistance == 0.0 && !player.isOnFire(), "a bênção não amacia a queda");
            bird.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
            helper.assertTrue(player.hasEffect(AlexEffects.SUNBIRD_CURSE) && !player.hasEffect(AlexEffects.SUNBIRD_BLESSING), "não amaldiçoou quem o feriu");
            bird.discard();
            bones.discard();
            leave(player);
        }).thenSucceed();
    }

    /** O farol aceso o chama, e ele fica girando em volta. */
    @GameTest(environment = CALM, maxTicks = 6000, skyAccess = true, padding = 40)
    public void alexSunbirdCirclesTheBeacon(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        for (int x = 3; x <= 5; x++) for (int z = 3; z <= 5; z++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.IRON_BLOCK.defaultBlockState(), 2);
        BlockPos top = helper.absolutePos(new BlockPos(4, 2, 4));
        helper.getLevel().setBlock(top, Blocks.BEACON.defaultBlockState(), 3);
        Sunbird bird = at(helper, born(helper, "sunbird", 4.0, 4.0), 10.0, 12.0, 10.0, 0.0F);
        int[] near = {0};
        helper.onEachTick(() -> {
            if (bird.isRemoved()) return;
            double across = Math.hypot(bird.getX() - top.getX() - 0.5, bird.getZ() - top.getZ() - 0.5);
            near[0] = top.equals(bird.beacon()) && across < 12.0 ? near[0] + 1 : 0;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(near[0] > 200, "gira há " + near[0] + ", farol " + bird.beacon() + ", " + bird)).thenExecute(() -> helper.getLevel().setBlock(top, Blocks.AIR.defaultBlockState(), 3))
                .thenWaitUntil(() -> helper.assertTrue(bird.beacon() == null, "ainda rodeia o farol apagado")).thenExecute(bird::discard).thenSucceed();
    }

    /** Selado, aguenta três segundos quem o monta; ferrado, oito. E então o joga longe. */
    @GameTest(environment = GUEST, maxTicks = 6000, skyAccess = true, padding = 24)
    public void alexTusklinBucksItsRider(GameTestHelper helper) {
        field(helper, Blocks.SNOW_BLOCK);
        Tusklin pig = born(helper, "tusklin", 4.0, 4.0);
        ServerPlayer player = hardy(helper, 4.0, 1.0, 6.5);
        helper.onEachTick(player::doTick);
        int[] start = {0, 0};
        helper.startSequence().thenExecute(() -> {
            use(pig, player, new ItemStack(Items.BROWN_MUSHROOM));
            helper.assertTrue(pig.calm() > 1000, "o cogumelo não o acalmou: " + pig.calm());
            use(pig, player, new ItemStack(Items.SADDLE));
            use(pig, player, ItemStack.EMPTY);
            helper.assertTrue(player.getVehicle() == pig, "não deixou montar");
            start[0] = pig.tickCount;
        }).thenWaitUntil(() -> helper.assertTrue(player.getVehicle() == null, "ainda montado há " + (pig.tickCount - start[0]))).thenExecute(() -> {
            start[1] = pig.tickCount - start[0];
            helper.assertTrue(start[1] >= Tusklin.RIDE && start[1] < Tusklin.RIDE + 20, "aguentou " + start[1]);
            use(pig, player, new ItemStack(AlexItems.PIGSHOES));
            helper.assertTrue(pig.isShod(), "não quis os sapatos");
        }).thenWaitUntil(() -> {
            if (player.getVehicle() == null) use(pig, player, ItemStack.EMPTY);
            helper.assertTrue(player.getVehicle() == pig, "não deixou montar de novo");
        }).thenExecute(() -> start[0] = pig.tickCount).thenWaitUntil(() -> helper.assertTrue(player.getVehicle() == null, "ainda montado há " + (pig.tickCount - start[0]))).thenExecute(() -> {
            start[1] = pig.tickCount - start[0];
            helper.assertTrue(start[1] >= Tusklin.SHOD_RIDE && start[1] < Tusklin.SHOD_RIDE + 20, "ferrado, aguentou " + start[1]);
            Tusklin copy = reloaded(helper, pig);
            helper.assertTrue(copy.isShod() && copy.isSaddled() && copy.calm() == pig.calm(), "o disco o mudou");
            copy.discard();
            kill(helper, pig, player);
        }).thenWaitUntil(() -> helper.assertTrue(about(helper, ItemEntity.class, 24.0).stream().anyMatch(item -> item.getItem().is(AlexItems.PIGSHOES)) && about(helper, ItemEntity.class, 24.0).stream().anyMatch(item -> item.getItem().is(Items.SADDLE)), "não largou a sela e os sapatos")).thenExecute(() -> {
            about(helper, ItemEntity.class, 24.0).forEach(Entity::discard);
            leave(player);
        }).thenSucceed();
    }

    /** As presas ferem; com um cogumelo vermelho o casal faz um filhote, que não ataca ninguém. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexTusklinsGoreAndBreed(GameTestHelper helper) {
        field(helper, Blocks.SNOW_BLOCK);
        List<Tusklin> pair = List.of(strong(born(helper, "tusklin", 2.0, 4.0)), born(helper, "tusklin", 6.0, 4.0));
        Mob foe = sturdy(helper, 3.0, 1.0, 11.0);
        Player player = player(helper, 4.0, 4.0);
        Set<MowzAnim> blows = new HashSet<>();
        helper.onEachTick(() -> {
            Tusklin first = pair.getFirst();
            if (first.isRemoved() || foe.isRemoved()) return;
            if (first.getTarget() != foe) first.setTarget(foe);
            // as presas a jogam para os lados: antes que caia do campo, ela volta
            if (foe.position().distanceTo(helper.absoluteVec(new Vec3(3.0, 1.0, 11.0))) > 7.0) foe.snapTo(helper.absoluteVec(new Vec3(3.0, 1.0, 11.0)), 0.0F, 0.0F);
            blows.add(first.anim());
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bearLeft(foe) > 20.0F && blows.contains(MowzAnim.TUSKLIN_FLING) && (blows.contains(MowzAnim.TUSKLIN_GORE_L) || blows.contains(MowzAnim.TUSKLIN_GORE_R)), "dano " + bearLeft(foe) + ", golpes " + blows)).thenExecute(() -> {
            foe.discard();
            // o segundo passeou enquanto o primeiro brigava, e um par só se vê a oito blocos; o cogumelo marrom é para não caçarem o jogador
            pair.getLast().snapTo(pair.getFirst().position().add(3.0, 0.0, 0.0));
            for (Tusklin pig : pair) {
                pig.setTarget(null);
                use(pig, player, new ItemStack(Items.BROWN_MUSHROOM));
                use(pig, player, new ItemStack(Items.RED_MUSHROOM));
                helper.assertTrue(pig.isInLove(), "o cogumelo não agradou");
            }
        }).thenWaitUntil(() -> helper.assertTrue(about(helper, Tusklin.class, 24.0).size() == 3, "sem filhote: distância " + pair.getFirst().distanceTo(pair.getLast()) + ", alvos " + pair.getFirst().getTarget() + " e " + pair.getLast().getTarget() + ", namoro " + pair.getFirst().isInLove() + " e " + pair.getLast().isInLove())).thenExecute(() -> {
            Tusklin baby = about(helper, Tusklin.class, 24.0).stream().filter(Tusklin::isBaby).findFirst().orElseThrow(() -> new AssertionError("o terceiro não é filhote"));
            use(baby, player, new ItemStack(Items.SADDLE));
            helper.assertTrue(!baby.isSaddled(), "selou o filhote");
            // no Nether vira hoglin; aqui a prova chama a mudança
            Tusklin old = pair.getLast();
            old.saddle(true);
            ask(old, "turnHoglin", helper.getLevel());
            List<? extends Entity> hoglins = helper.getLevel().getEntities(EntityTypes.HOGLIN, helper.getBounds().inflate(24.0), other -> true);
            helper.assertTrue(old.isRemoved() && hoglins.size() == 1 && about(helper, ItemEntity.class, 24.0).stream().anyMatch(item -> item.getItem().is(Items.SADDLE)), "não virou hoglin: " + hoglins);
            hoglins.forEach(Entity::discard);
            about(helper, Tusklin.class, 24.0).forEach(Entity::discard);
            about(helper, ItemEntity.class, 24.0).forEach(Entity::discard);
        }).thenSucceed();
    }

    /** O caminho do jogo termina a um bloco do alvo: quem mede a distância entre os corpos dá o último passo e acerta quem está parado no canto do bloco. */
    @GameTest(environment = CALM, maxTicks = 4000, skyAccess = true, padding = 24)
    public void alexHuntersReachStandingPrey(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        List<Creature> hunters = List.of(born(helper, "tusklin", 11.0, 10.0), born(helper, "skeleton_dwarf_villager", -3.0, 10.0));
        List<Mob> prey = List.of(sturdy(helper, 5.0, 1.0, 5.0), sturdy(helper, -9.0, 1.0, 5.0));
        helper.onEachTick(() -> {
            for (int i = 0; i < 2; i++) {
                if (hunters.get(i).isRemoved() || prey.get(i).isRemoved()) continue;
                hunters.get(i).clearFire();
                if (hunters.get(i).getTarget() != prey.get(i)) hunters.get(i).setTarget(prey.get(i));
                prey.get(i).snapTo(helper.absoluteVec(new Vec3(i == 0 ? 5.0 : -9.0, 1.0, 5.0)), 0.0F, 0.0F);
            }
        });
        helper.startSequence().thenWaitUntil(() -> {
            for (int i = 0; i < 2; i++) helper.assertTrue(bearLeft(prey.get(i)) > 0.0F, hunters.get(i).kind().id + " não alcançou: a " + hunters.get(i).distanceTo(prey.get(i)));
        }).thenExecute(() -> {
            hunters.forEach(Entity::discard);
            prey.forEach(Entity::discard);
        }).thenSucceed();
    }

    /** A areia de bolso gasta a areia do inventário e cega quem ela acerta. */
    @GameTest(environment = CALM, maxTicks = 400)
    public void alexPocketSandBlinds(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 2.0, 4.0);
        Mob foe = sturdy(helper, 5.0, 1.0, 4.0);
        ItemStack pocket = new ItemStack(AlexItems.POCKET_SAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, pocket);
        helper.assertTrue(!pocket.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(), "atira sem areia");
        player.getInventory().add(new ItemStack(Items.RED_SAND, 5));
        face(player, foe);
        player.setXRot(10.0F);
        pocket.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getInventory().countItem(Items.RED_SAND) == 4 && pocket.getDamageValue() == 1, "gastou errado");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(foe.hasEffect(MobEffects.BLINDNESS) && bearLeft(foe) > 0.0F, "não cegou: dano " + bearLeft(foe))).thenExecute(foe::discard).thenSucceed();
    }
}
