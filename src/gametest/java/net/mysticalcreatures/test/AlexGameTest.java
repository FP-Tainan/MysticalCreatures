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
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest", GRIEF = "mysticalcreatures:ice_grief";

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
                {"murmur", 30.0, 3.0, 0.2, 0.0, 0.7, 1.45}, {"underminer", 20.0, 3.0, 0.2, 0.0, 0.8, 1.8}, {"skreecher", 2.0, 1.0, 0.2, 0.0, 0.99, 0.95}, {"mungus", 15.0, 1.0, 0.25, 0.0, 0.75, 1.45}, {"cosmic_cod", 4.0, 1.0, 0.35, 0.0, 0.85, 0.4}};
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
                {"murmur", "murmur", Set.of(AlexItems.UNSETTLING_KIMONO, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.RED).asItem(), AlexItems.ELASTIC_TENDON)}, {"skreecher", "skreecher", Set.of(AlexItems.SKREECHER_SOUL)}, {"cosmic_cod", "cosmic_cod", Set.of(AlexItems.COSMIC_COD, Items.BONE_MEAL)}};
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
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            var blow = level.damageSources().generic();
            helper.assertTrue(worm.hurtPart(level, blow, 20.0F, 10) && worm.pieceHealth(10) == 10.0F, "o pedaço ficou com " + worm.pieceHealth(10));
            helper.assertTrue(worm.getHealth() == worm.getMaxHealth(), "a cabeça sentiu");
            helper.assertTrue(!worm.hurtPart(level, blow, 20.0F, 10), "bateu duas vezes no mesmo instante");
        }).thenIdle(12).thenExecute(() -> {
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
        }).thenWaitUntil(() -> helper.assertTrue(there[0], "não atravessou: " + worm.position().distanceTo(exit))).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(widest[0] > 10.0, "o corpo não ficou dividido entre os dois lados: " + widest[0]);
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
        }).thenWaitUntil(() -> helper.assertTrue(!phage.isEyeless(), "não achou outro olho: " + phage + " alvo " + phage.getTarget())).thenExecute(() -> {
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
        }).thenWaitUntil(() -> helper.assertTrue(ghost.work() != null && ghost.work().distSqr(gold) <= 4.0, "não achou o ouro: " + ghost.work())).thenExecute(() -> {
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
        var was = level.getBiome(here);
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
            helper.assertTrue(level.getBiome(here).is(net.minecraft.world.level.biome.Biomes.WARPED_FOREST), "o bioma é " + level.getBiome(here));
            healer.snapTo(Vec3.atBottomCenterOf(here), 0.0F, 0.0F);
            use(healer, player, new ItemStack(Items.POISONOUS_POTATO));
        }).thenWaitUntil(() -> helper.assertTrue(level.getBiome(here).is(was), "o bioma ainda é " + level.getBiome(here))).thenExecute(() -> {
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
}
