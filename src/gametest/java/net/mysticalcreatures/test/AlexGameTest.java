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
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.saint.*;
import net.mysticalcreatures.item.AlexItems;

/** As criaturas do Alex's Mobs (fatias 26 a 28): onde nascem, como caçam, o que largam, o verme que se parte e os itens deles. */
public class AlexGameTest {
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest";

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
                {"warped_mosco", 100.0, 10.0, 0.3, 10.0, 1.99, 3.25}, {"crimson_mosquito", 10.0, 5.0, 0.25, 0.0, 1.25, 1.15}, {"soul_vulture", 12.0, 4.0, 0.25, 0.0, 0.9, 1.3}, {"straddler", 28.0, 2.0, 0.3, 5.0, 1.65, 3.0}, {"stradpole", 4.0, 1.0, 0.3, 0.0, 0.5, 0.5}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            double[] got = {mob.getAttributeBaseValue(Attributes.MAX_HEALTH), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ARMOR), mob.getBbWidth(), mob.getBbHeight()};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            mob.discard();
        }
        for (String id : List.of("bone_serpent", "laviathan", "void_worm", "soul_vulture", "straddler", "stradpole")) if (!Kind.byId(id).type().fireImmune()) wrong.add(id + " queima");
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
                {"soul_vulture", "soul_vulture_heart", Set.of(Items.BONE, Items.COAL, AlexItems.SOUL_HEART)}, {"straddler", "straddler", Set.of(AlexItems.STRADDLITE, Items.BASALT)}, {"stradpole", "stradpole", Set.of()}};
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
    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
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
    @GameTest(environment = GUEST, maxTicks = 1500, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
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
    @GameTest(environment = GUEST, maxTicks = 900, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 1200)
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
    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void alexLaviathanLuresMosquitoes(GameTestHelper helper) {
        lake(helper);
        Laviathan laviathan = at(helper, born(helper, "laviathan", 4.0, 4.0), 4.0, 5.5, 2.0, 0.0F);
        CrimsonMosquito mosquito = at(helper, born(helper, "crimson_mosquito", 4.0, 4.0), -9.0, 11.0, 14.0, 0.0F);
        mosquito.setPersistenceRequired();
        helper.startSequence().thenIdle(5).thenExecute(() -> laviathan.chill(1400)).thenWaitUntil(() -> helper.assertTrue(mosquito.isDeadOrDying(), "não foi comido: " + mosquito.distanceTo(laviathan) + " " + mosquito)).thenExecute(laviathan::discard).thenSucceed();
    }

    /** Duas larvas de mosquito, um filhote; ele não leva sela, e o creme de magma cura. */
    @GameTest(environment = CALM, maxTicks = 1200, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 2000, skyAccess = true, padding = 24)
    public void alexMosquitoDrinksAndSpits(GameTestHelper helper) {
        field(helper, Blocks.CRIMSON_NYLIUM);
        CrimsonMosquito mosquito = at(helper, puppet(helper, "crimson_mosquito", 4.0, 4.0), 0.0, 1.0, 4.0, 0.0F);
        Mob prey = sturdy(helper, 6.0, 1.0, 4.0);
        int[] most = {0};
        boolean[] spat = {false};
        helper.onEachTick(() -> {
            if (mosquito.isRemoved()) return;
            mosquito.setTarget(prey);
            if (mosquito.prey() == prey) most[0] = Math.max(most[0], mosquito.store());
            if (!about(helper, AlexShot.class, 24.0).isEmpty()) spat[0] = true;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(mosquito.prey() == prey, "não se agarrou: " + mosquito)).thenWaitUntil(() -> {
            if (mosquito.prey() != null) helper.assertTrue(mosquito.distanceTo(prey) < 3.0F, "agarrado de longe");
            helper.assertTrue(most[0] >= CrimsonMosquito.ENOUGH && mosquito.prey() == null, "bebeu " + most[0]);
        }).thenWaitUntil(() -> helper.assertTrue(spat[0] && mosquito.store() < most[0], "não cuspiu: " + mosquito.store())).thenExecute(() -> {
            helper.assertTrue(prey.getHealth() <= 994.0F, "tirou só " + (1000.0F - prey.getHealth()));
            mosquito.setStore(2);
            helper.assertTrue("crimson_mosquito_full".equals(ask(mosquito, "lootName")), "cheio, larga como vazio");
            mosquito.discard();
            prey.discard();
        }).thenSucceed();
    }

    /** O golpe o arranca da presa; a mistura distorcida o adoece, e oito segundos depois ele é um mosco. */
    @GameTest(environment = CALM, maxTicks = 1500)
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

    @GameTest(environment = CALM, maxTicks = 900, skyAccess = true, padding = 24)
    public void alexMoscoPunches(GameTestHelper helper) {
        blow(helper, MowzAnim.WARPED_MOSCO_PUNCH_R, 8, 10);
    }

    @GameTest(environment = CALM, maxTicks = 900, skyAccess = true, padding = 24)
    public void alexMoscoSlams(GameTestHelper helper) {
        blow(helper, MowzAnim.WARPED_MOSCO_SLAM, 9, 18);
    }

    @GameTest(environment = CALM, maxTicks = 900, skyAccess = true, padding = 24)
    public void alexMoscoSucks(GameTestHelper helper) {
        blow(helper, MowzAnim.WARPED_MOSCO_SUCK, 6, 45);
    }

    @GameTest(environment = CALM, maxTicks = 900, skyAccess = true, padding = 24)
    public void alexMoscoSpits(GameTestHelper helper) {
        blow(helper, MowzAnim.WARPED_MOSCO_SPIT, 7, 90);
    }

    /** Quem está longe demais o vê levantar voo e cair em cima; ali perto, ele luta no chão sozinho. */
    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 3000, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 2000, skyAccess = true, padding = 24)
    public void alexVulturePerches(GameTestHelper helper) {
        field(helper, Blocks.SOUL_SAND);
        for (int y = 1; y <= 4; y++) helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(9, y, 9)), Blocks.BONE_BLOCK.defaultBlockState());
        SoulVulture vulture = at(helper, puppet(helper, "soul_vulture", 4.0, 4.0), 2.0, 1.0, 2.0, 0.0F);
        BlockPos perch = helper.absolutePos(new BlockPos(9, 4, 9));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(perch.equals(vulture.perch()), "não achou o poleiro")).thenWaitUntil(() -> helper.assertTrue(!vulture.isAloft() && vulture.blockPosition().equals(perch.above()), "não pousou: " + vulture)).thenExecute(vulture::discard).thenSucceed();
    }

    // ---------------------------------------------------------------- o cavaleiro de basalto

    /** Atira um filhote, que fere quem encontra, quica e, esquecido, some. */
    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 1200, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 600, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 300, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 600, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 900, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 32)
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
    @GameTest(environment = CALM, maxTicks = 600, skyAccess = true, padding = 24)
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
    @GameTest(environment = GUEST, maxTicks = 900, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 300, skyAccess = true, padding = 24)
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
    @GameTest(environment = CALM, maxTicks = 400, skyAccess = true, padding = 24)
    public void alexVoidShotsHome(GameTestHelper helper) {
        field(helper, Blocks.STONE);
        Mob prey = sturdy(helper, 10.0, 1.0, 10.0), owner = dummy(helper, 0.5, 0.5);
        AlexShot.shoot(helper.getLevel(), AlexShot.Flavor.VOID, owner, helper.absoluteVec(new Vec3(4.0, 6.0, 4.0)), new Vec3(0.0, 1.0, 0.0), 0.4, prey);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(prey.getHealth() < 1000.0F, "não o achou")).thenExecute(() -> {
            prey.discard();
            owner.discard();
        }).thenSucceed();
    }
}
