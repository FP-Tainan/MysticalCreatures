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
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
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
import net.mysticalcreatures.block.SaintEggs;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.saint.*;
import net.mysticalcreatures.item.SaintItems;
import net.mysticalcreatures.world.BeastLair;
import net.mysticalcreatures.world.SaintHome;

/** O Saint's Dragons (fatia 24): os golpes de cada raça, a doma, os ovos, a Ivy, os pequenos e as moradas. */
public class SaintGameTest {
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest", NIGHT = "mysticalcreatures:ice_night", SKY = "mysticalcreatures:ice_sky", GRIEF = "mysticalcreatures:ice_grief", HALL = "mysticalcreatures:ice_hall", STORM = "mysticalcreatures:ice_storm";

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

    /** Os pedaços do mapa a até tantos em volta já andam: quem voa para um que ainda carrega fica parado no ar. */
    private static void awake(GameTestHelper helper, int reach) {
        var center = net.minecraft.world.level.ChunkPos.containing(helper.absolutePos(new BlockPos(3, 1, 3)));
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            var chunk = new net.minecraft.world.level.ChunkPos(center.x() + x, center.z() + z);
            helper.getLevel().setChunkForced(chunk.x(), chunk.z(), true);
            helper.assertTrue(helper.getLevel().isPositionEntityTicking(chunk.getMiddleBlockPosition(1)), "ainda carrega " + chunk);
        }
    }

    /** Um campo de pedra além da arena, que os grandes não cabem nela; a prova que o usa pede folga com padding. */
    private static void field(GameTestHelper helper) {
        hold(helper);
        for (int x = -12; x <= 19; x++) for (int z = -12; z <= 19; z++) for (int y = 0; y <= 14; y++) {
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y == 0 ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState(), 2);
        }
    }

    /** Um alvo que aguenta tudo e não sai do lugar. */
    private static Mob post(GameTestHelper helper, double x, double z) {
        Mob bear = dummy(helper, x, z);
        bear.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        bear.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        bear.setHealth(1000.0F);
        return bear;
    }

    private static final int GAP = 2;

    /** Um por um, os golpes do dragão contra o mesmo alvo: todos têm de feri-lo, menos os que não servem para isso. */
    private static void drill(GameTestHelper helper, String id, MowzAnim... harmless) {
        field(helper);
        SaintDragon dragon = puppet(helper, id, 4.0, 4.0);
        List<MowzAnim> left = new ArrayList<>(dragon.repertoire());
        left.removeAll(List.of(harmless));
        helper.assertTrue(left.size() == dragon.repertoire().size() - harmless.length && !left.isEmpty(), "golpes: " + dragon.repertoire());
        Mob post = post(helper, 4.0, 4.0 + dragon.getBbWidth() / 2.0 + GAP);
        Vec3 stand = dragon.position(), there = post.position();
        MowzAnim[] now = {null};
        int[] rest = {0};
        List<String> missed = new ArrayList<>();
        helper.onEachTick(() -> {
            if (now[0] != null && dragon.idle() && !dragon.isBurrowed()) rest[0]++;
            // o que é cuspido leva um tempo no ar
            boolean hurt = post.getHealth() < post.getMaxHealth();
            if (now[0] != null && rest[0] < (hurt ? 3 : 45)) return;
            if (now[0] != null && !hurt) missed.add(now[0].toString());
            if (left.isEmpty()) {
                helper.assertTrue(missed.isEmpty(), "não feriram: " + missed);
                dragon.discard();
                post.discard();
                helper.succeed();
                return;
            }
            now[0] = left.removeFirst();
            rest[0] = 0;
            dragon.setPos(stand);
            dragon.setDeltaMovement(Vec3.ZERO);
            dragon.setHealth(dragon.getMaxHealth());
            face(dragon, post);
            post.setPos(there);
            post.removeAllEffects();
            post.clearFire();
            post.setHealth(post.getMaxHealth());
            dragon.setTarget(post);
            dragon.animate(now[0]);
        });
    }

    private static void press(ServerPlayer rider, boolean jump) {
        rider.setLastClientInput(new Input(false, false, false, false, jump, false, false));
    }

    // ---------------------------------------------------------------- os golpes

    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 24)
    public void saintAtroxiiaStrikes(GameTestHelper helper) {
        drill(helper, "atroxiia");
    }

    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 24)
    public void saintCindervaneStrikes(GameTestHelper helper) {
        drill(helper, "cindervane", MowzAnim.CINDERVANE_FLEX);
    }

    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 24)
    public void saintIgnivorusStrikes(GameTestHelper helper) {
        drill(helper, "ignivorus", MowzAnim.IGNIVORUS_ROAR, MowzAnim.IGNIVORUS_SKYFALL);
    }

    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 24)
    public void saintNulljawStrikes(GameTestHelper helper) {
        drill(helper, "nulljaw");
    }

    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 24)
    public void saintRaevyxStrikes(GameTestHelper helper) {
        drill(helper, "raevyx", MowzAnim.RAEVYX_SUMMON_STORM, MowzAnim.RAEVYX_SUMMON_STORM_AIR);
    }

    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 24)
    public void saintStegonautStrikes(GameTestHelper helper) {
        drill(helper, "stegonaut");
    }

    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 24)
    public void saintVarasuchusStrikes(GameTestHelper helper) {
        drill(helper, "varasuchus", MowzAnim.VARASUCHUS_TAILGUARD, MowzAnim.VARASUCHUS_PHASE1, MowzAnim.VARASUCHUS_PHASE2);
    }

    @GameTest(environment = CALM, maxTicks = 2500, skyAccess = true, padding = 24)
    public void saintVolitansStrikes(GameTestHelper helper) {
        drill(helper, "volitans");
    }

    /** Sozinhos, com o alvo longe: cada um chega nele e o fere sem ninguém mandar. */
    private static void hunts(GameTestHelper helper, String id) {
        field(helper);
        SaintDragon dragon = born(helper, id, 4.0, -2.0);
        Mob post = post(helper, 4.0, 14.0);
        dragon.setTarget(post);
        helper.onEachTick(() -> {
            if (dragon.getTarget() == null) dragon.setTarget(post);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(post.getHealth() < 1000.0F, id + " não o alcançou: " + dragon.distanceTo(post) + " " + dragon.anim())).thenExecute(() -> {
            dragon.discard();
            post.discard();
        }).thenSucceed();
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void saintAtroxiiaHunts(GameTestHelper helper) {
        hunts(helper, "atroxiia");
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void saintCindervaneHunts(GameTestHelper helper) {
        hunts(helper, "cindervane");
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void saintIgnivorusHunts(GameTestHelper helper) {
        hunts(helper, "ignivorus");
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void saintNulljawHunts(GameTestHelper helper) {
        hunts(helper, "nulljaw");
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void saintRaevyxHunts(GameTestHelper helper) {
        hunts(helper, "raevyx");
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void saintStegonautHunts(GameTestHelper helper) {
        hunts(helper, "stegonaut");
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void saintVarasuchusHunts(GameTestHelper helper) {
        hunts(helper, "varasuchus");
    }

    @GameTest(environment = CALM, maxTicks = 1500, skyAccess = true, padding = 24)
    public void saintVolitansHunts(GameTestHelper helper) {
        hunts(helper, "volitans");
    }

    /** O giro que vai do zero negativo ao zero não derruba o servidor, como a conta do jogo derruba. */
    @GameTest(environment = CALM)
    public void saintTurnsThroughZero(GameTestHelper helper) {
        helper.assertTrue(Nudge.to(-0.0F, 0.0F, 2.0F) == 0.0F && Nudge.to(0.0F, -0.0F, 2.0F) == 0.0F && Nudge.degrees(-0.0F, 0.0F, 2.0F) == 0.0F && Nudge.degrees(-0.0F, 360.0F, 2.0F) == 0.0F, "saiu do zero");
        helper.assertTrue(Nudge.to(5.0F, 0.0F, 2.0F) == 3.0F && Nudge.degrees(170.0F, -170.0F, 5.0F) == 175.0F, "não andou");
        helper.succeed();
    }

    // ---------------------------------------------------------------- doma e vida com o dono

    /** O manso se rende à comida; o arisco a recusa de pé, cai com pouca vida e só então aceita. */
    @GameTest(environment = CALM)
    public void saintIsTamedByHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper, 1.5, 1.5);
        SaintDragon meek = still(helper, "stegonaut", 4.0, 4.0);
        use(meek, player, new ItemStack(Items.WHEAT));
        helper.assertFalse(meek.isTame(), "se rendeu ao trigo");
        use(meek, player, new ItemStack(Items.BEEF));
        helper.assertTrue(meek.isOwnedBy(player) && meek.isOrderedToSit(), "o Stegonaut não se rendeu à carne");
        SaintDragon wild = still(helper, "raevyx", 4.0, 4.0);
        ItemStack fish = new ItemStack(Items.SALMON, 64);
        for (int i = 0; i < 40; i++) use(wild, player, fish);
        helper.assertTrue(!wild.isTame() && fish.getCount() == 64, "o arisco comeu de pé: " + fish.getCount());
        wild.hurtServer(level, level.damageSources().generic(), 60.0F);
        helper.assertFalse(wild.isStunned(), "caiu cedo demais, com " + wild.getHealth());
        wild.damageCooldownTime = 0;
        wild.setHealth(62.0F);
        wild.hurtServer(level, level.damageSources().genericKill(), 10.0F);
        helper.assertTrue(wild.isStunned() && wild.isAlive(), "não caiu, com " + wild.getHealth());
        for (int i = 0; i < 63 && !wild.isTame(); i++) use(wild, player, fish);
        helper.assertTrue(wild.isOwnedBy(player) && !wild.isStunned() && wild.isOrderedToSit() && wild.getHealth() >= 90.0F, "não se rendeu derrubado: " + fish.getCount() + " " + wild.getHealth());
        helper.succeed();
    }

    /** Quem fica no chão sem comida se levanta, e por um tempo não cai de novo. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void saintGetsUpAgain(GameTestHelper helper) {
        room(helper);
        SaintDragon dragon = puppet(helper, "volitans", 4.0, 4.0);
        dragon.setHealth(40.0F);
        dragon.collapse();
        put(dragon, SaintDragon.class, "stun", 5);
        helper.assertFalse(dragon.canMove(), "anda derrubado");
        helper.startSequence().thenWaitUntil(() -> helper.assertFalse(dragon.isStunned(), "não se levantou")).thenExecute(() -> {
            dragon.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
            helper.assertFalse(dragon.isStunned(), "caiu de novo na mesma hora");
            helper.assertTrue(dragon.canMove(), "não anda");
        }).thenSucceed();
    }

    /** Só o Varasuchus e o Volitans atacam quem passa; dono de um não é presa dele. */
    @GameTest(environment = GUEST, maxTicks = 400, skyAccess = true, padding = 24)
    public void saintFierceOnesHuntPeople(GameTestHelper helper) {
        field(helper);
        ServerPlayer guest = guest(helper, 4.0, 4.0);
        guest.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 4));
        SaintDragon fierce = born(helper, "varasuchus", 4.0, 14.0), calm = born(helper, "stegonaut", 14.0, 4.0), mine = born(helper, "varasuchus", -6.0, 4.0);
        mine.win(guest);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(fierce.getTarget() == guest, "não o caçou")).thenExecuteAfter(40, () -> {
            helper.assertTrue(calm.getTarget() == null && mine.getTarget() != guest, "o manso ou o dele o atacou");
            for (SaintDragon one : List.of(fierce, calm, mine)) one.discard();
            leave(guest);
        }).thenSucceed();
    }

    /** Com o dono em cima: pula e voa, morde na tecla de golpe, segura o raio enquanto ele segura a outra, e pousa. */
    @GameTest(environment = GUEST, maxTicks = 500, skyAccess = true, padding = 24)
    public void saintHeedsItsRider(GameTestHelper helper) {
        field(helper);
        SaintDragon dragon = born(helper, "raevyx", 4.0, 2.0);
        Mob post = post(helper, 4.0, 6.6);
        ServerPlayer owner = guest(helper, 1.0, 2.0);
        use(dragon, owner, ItemStack.EMPTY);
        helper.assertTrue(owner.getVehicle() == null, "montou um selvagem");
        dragon.win(owner);
        use(dragon, owner, ItemStack.EMPTY);
        helper.assertTrue(dragon.getControllingPassenger() == owner, "não montou");
        owner.setYRot(0.0F);
        owner.setXRot(10.0F);
        face(dragon, post);
        press(owner, true);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(dragon.isFlying(), "não decolou")).thenWaitUntil(() -> helper.assertTrue(dragon.idle(), "não acabou de decolar")).thenExecute(() -> {
            press(owner, false);
            dragon.setKeys(IceMount.KEY_STRIKE);
        }).thenWaitUntil(() -> helper.assertTrue(post.getHealth() < 1000.0F, "não mordeu: " + dragon.anim())).thenExecute(() -> dragon.setKeys(IceMount.KEY_BREATH))
                .thenWaitUntil(() -> helper.assertTrue(dragon.anim() == MowzAnim.RAEVYX_LIGHTNING_BEAMING && dragon.animTick() > 12, "não abriu o raio: " + dragon.anim())).thenExecute(() -> dragon.setKeys(0))
                .thenWaitUntil(() -> helper.assertTrue(dragon.anim() != MowzAnim.RAEVYX_LIGHTNING_BEAMING && dragon.idle(), "não fechou o raio")).thenExecute(() -> {
                    // quem conta onde ele está é o cliente de quem monta; aqui não há um
                    dragon.setOnGround(true);
                    helper.assertFalse(dragon.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(owner), 5.0F), "o dono o feriu de cima");
                }).thenWaitUntil(() -> helper.assertFalse(dragon.isFlying(), "não pousou")).thenExecute(() -> {
                    leave(owner);
                    dragon.discard();
                }).thenSucceed();
    }

    /** O de sela só se monta com ela; no Cindervane cabem o dono e mais um, e um estranho não vai na frente. */
    @GameTest(environment = GUEST, maxTicks = 200, skyAccess = true, padding = 12)
    public void saintSaddlesAndSeats(GameTestHelper helper) {
        field(helper);
        ServerPlayer owner = guest(helper, 1.0, 1.0), friend = guest(helper, 1.0, 6.0);
        SaintDragon dragon = puppet(helper, "cindervane", 4.0, 4.0);
        dragon.win(owner);
        use(dragon, owner, ItemStack.EMPTY);
        helper.assertTrue(owner.getVehicle() == null, "montou sem sela");
        use(dragon, owner, new ItemStack(Items.SADDLE));
        use(dragon, owner, new ItemStack(Items.CHEST));
        helper.assertTrue(dragon.isSaddled() && dragon.isChested(), "não pegou a sela e o baú");
        use(dragon, friend, ItemStack.EMPTY);
        helper.assertTrue(friend.getVehicle() == null, "o estranho montou sozinho");
        use(dragon, owner, ItemStack.EMPTY);
        use(dragon, friend, ItemStack.EMPTY);
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertTrue(dragon.getPassengers().equals(List.of(owner, friend)), "vão nele " + dragon.getPassengers());
            helper.assertTrue(owner.distanceTo(friend) > 0.6F && owner.distanceTo(friend) < 1.2F, "um em cima do outro: " + owner.distanceTo(friend));
            leave(owner);
            leave(friend);
            dragon.discard();
        }).thenSucceed();
    }

    /** Agachado e de mão vazia, o dono troca a ordem; tudo o que é dele volta com o mundo. */
    @GameTest(environment = CALM)
    public void saintObeysAndIsRemembered(GameTestHelper helper) {
        Player owner = player(helper, 1.5, 1.5), other = player(helper, 6.5, 1.5);
        SaintDragon dragon = still(helper, "stegonaut", 4.0, 4.0);
        dragon.win(owner);
        dragon.setFemale(true);
        owner.setShiftKeyDown(true);
        other.setShiftKeyDown(true);
        use(dragon, other, ItemStack.EMPTY);
        helper.assertTrue(dragon.petMode() == IceMount.SIT, "obedeceu a um estranho");
        use(dragon, owner, ItemStack.EMPTY);
        helper.assertTrue(dragon.petMode() == IceMount.ESCORT && dragon.followsOwner() && !dragon.isOrderedToSit(), "ordem " + dragon.petMode());
        owner.setShiftKeyDown(false);
        use(dragon, owner, new ItemStack(Items.SADDLE));
        dragon.pack().setItem(4, new ItemStack(Items.DIAMOND, 7));
        SaintDragon copy = reloaded(helper, dragon);
        helper.assertTrue(copy.isFemale() && copy.isSaddled() && copy.petMode() == IceMount.ESCORT && copy.pack().getItem(4).getCount() == 7 && copy.getOwnerReference().getUUID().equals(owner.getUUID()), "não voltou como era");
        dragon.collapse();
        helper.assertTrue(reloaded(helper, dragon).isStunned(), "voltou de pé");
        helper.succeed();
    }

    /** O casal de sexos diferentes põe o ovo; ele racha, choca, e o filhote já é do dono. */
    @GameTest(environment = GUEST, maxTicks = 200)
    public void saintEggsHatch(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = guest(helper, 1.5, 1.5);
        SaintDragon one = still(helper, "cindervane", 3.0, 3.0), two = still(helper, "cindervane", 5.0, 5.0);
        for (SaintDragon parent : List.of(one, two)) {
            parent.win(owner);
            parent.setVariant(1);
            parent.setFemale(true);
        }
        helper.assertFalse(SaintGameTest.<Boolean>ask(one, "pairsWith", two), "duas fêmeas");
        two.setFemale(false);
        helper.assertTrue(SaintGameTest.<Boolean>ask(one, "pairsWith", two), "macho e fêmea não se acertam");
        owner.setShiftKeyDown(true);
        use(one, owner, new ItemStack(Items.COD));
        helper.assertTrue(one.isInLove(), "o peixe não a animou");
        call(one, "bear", level, two);
        BlockPos egg = null;
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(7, 7, 7)))) if (level.getBlockState(pos).is(SaintEggs.EGGS.get(Breed.CINDERVANE))) egg = pos.immutable();
        helper.assertTrue(egg != null, "não pôs ovo");
        one.discard();
        two.discard();
        BlockPos at = egg;
        SaintEggs.Clutch clutch = (SaintEggs.Clutch) level.getBlockEntity(at);
        clutch.setAge(Breed.CINDERVANE.hatch / 3 + 5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getBlockState(at).getValue(SaintEggs.Egg.HATCH) == 1, "não rachou")).thenExecute(() -> clutch.setAge(Breed.CINDERVANE.hatch - 5))
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(at).isAir() && near(helper, SaintDragon.class).size() == 1, "não chocou")).thenExecute(() -> {
                    SaintDragon baby = SaintGameTest.<SaintDragon>near(helper, SaintDragon.class).getFirst();
                    helper.assertTrue(baby.isBaby() && baby.breed() == Breed.CINDERVANE && baby.getMaxHealth() == Breed.CINDERVANE.babyHealth && baby.getVariant() == 1 && baby.getOwnerReference().getUUID().equals(owner.getUUID()), "o filhote: " + baby.getMaxHealth() + " " + baby.getVariant());
                    helper.assertTrue(baby.getBbWidth() < 1.4F, "o filhote tem " + baby.getBbWidth());
                    owner.setShiftKeyDown(false);
                    int age = baby.age();
                    use(baby, owner, new ItemStack(Items.COD));
                    helper.assertTrue(baby.age() >= age + Breed.GROWTH - 1, "a comida não o fez crescer: " + age + " -> " + baby.age());
                    baby.setAge(0);
                    helper.assertTrue(baby.getMaxHealth() == 80.0F && baby.getBbWidth() == 2.5F, "adulto: " + baby.getMaxHealth() + " " + baby.getBbWidth());
                    leave(owner);
                }).thenSucceed();
    }

    /** O Nulljaw não põe ovo: o filhote nasce ali mesmo. */
    @GameTest(environment = CALM)
    public void saintNulljawBearsItsYoung(GameTestHelper helper) {
        SaintDragon one = still(helper, "nulljaw", 3.0, 3.0), two = still(helper, "nulljaw", 5.0, 5.0);
        call(one, "bear", helper.getLevel(), two);
        helper.assertTrue(SaintGameTest.<SaintDragon>near(helper, SaintDragon.class).stream().filter(SaintDragon::isBaby).count() == 1, "não nasceu");
        helper.succeed();
    }

    /** O selvagem dorme de noite e acorda se apanha. */
    @GameTest(environment = NIGHT, maxTicks = 3000)
    public void saintSleepsAtNight(GameTestHelper helper) {
        room(helper);
        SaintDragon dragon = puppet(helper, "stegonaut", 4.0, 4.0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(dragon.isAsleep(), "não dormiu: noite " + helper.getLevel().isDarkOutside() + " chuva " + helper.getLevel().isRaining() + " alvo " + dragon.getTarget() + " " + dragon.anim() + " chão " + dragon.onGround())).thenExecute(() -> {
            helper.assertFalse(dragon.canMove(), "anda dormindo");
            dragon.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
            helper.assertFalse(dragon.isAsleep(), "apanhou e não acordou");
        }).thenSucceed();
    }

    /** Solto, voa em volta do lar e volta para o chão perto dele. */
    @GameTest(environment = SKY, maxTicks = 6000, skyAccess = true, padding = 24)
    public void saintFliesAroundItsHome(GameTestHelper helper) {
        field(helper);
        SaintDragon dragon = born(helper, "raevyx", 4.0, 4.0);
        dragon.setHome(dragon.position());
        Vec3 home = dragon.position();
        double[] far = {0.0, 0.0};
        helper.onEachTick(() -> {
            if (dragon.isRemoved()) return;
            far[0] = Math.max(far[0], dragon.getY() - home.y);
            far[1] = Math.max(far[1], dragon.position().subtract(home).horizontalDistance());
        });
        helper.startSequence().thenWaitUntil(() -> awake(helper, 4)).thenExecute(() -> call(dragon, "takeOff")).thenWaitUntil(() -> helper.assertTrue(far[0] > 8.0, "não subiu: " + far[0])).thenExecuteAfter(300, () -> {
            helper.assertTrue(dragon.isFlying(), "pousou cedo");
            put(dragon, SaintDragon.class, "aloft", 1000);
        }).thenWaitUntil(() -> helper.assertTrue(dragon.onGround() && !dragon.isFlying(), "não pousou: " + dragon.position().subtract(home))).thenExecute(() -> {
            helper.assertTrue(far[1] < 60.0 && far[0] < 60.0, "foi longe demais: " + far[0] + " " + far[1]);
            dragon.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- o que cada raça tem de seu

    /** A água em volta dos pés do Atroxiia vira gelo fino. */
    @GameTest(environment = GRIEF, maxTicks = 100, skyAccess = true, padding = 12)
    public void saintAtroxiiaFreezesWater(GameTestHelper helper) {
        field(helper);
        for (int x = -1; x <= 9; x++) for (int z = -1; z <= 9; z++) if (x < 2 || x > 6) helper.setBlock(new BlockPos(x, 0, z), Blocks.WATER);
        SaintDragon dragon = puppet(helper, "atroxiia", 4.0, 4.0);
        BlockPos near = helper.absolutePos(new BlockPos(1, 0, 4)), far = helper.absolutePos(new BlockPos(9, 0, 9));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getBlockState(near).is(Blocks.FROSTED_ICE), "não gelou")).thenExecute(() -> {
            helper.assertTrue(helper.getLevel().getBlockState(far).is(Blocks.WATER), "gelou longe demais");
            dragon.discard();
        }).thenSucceed();
    }

    /** O Cindervane em brasa queima quem chega perto, e a água o apaga. */
    @GameTest(environment = CALM, maxTicks = 300, skyAccess = true, padding = 12)
    public void saintCindervaneKindles(GameTestHelper helper) {
        field(helper);
        SaintDragon dragon = puppet(helper, "cindervane", 4.0, 4.0);
        Mob post = post(helper, 4.0, 7.0);
        dragon.setTarget(post);
        dragon.animate(MowzAnim.CINDERVANE_FLEX);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(dragon.isGlowing() && post.isOnFire(), "não queimou ninguém")).thenExecute(() -> {
            for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
        }).thenWaitUntil(() -> helper.assertFalse(dragon.isGlowing(), "a água não o apagou")).thenExecute(() -> {
            for (int x = -3; x <= 10; x++) for (int z = -3; z <= 10; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
            dragon.discard();
        }).thenSucceed();
    }

    /** Ferido e com um inimigo, o Ignivorus se ergue; sem ele, volta às quatro patas. O rugido faz brotar os pilares. */
    @GameTest(environment = CALM, maxTicks = 500, skyAccess = true, padding = 24)
    public void saintIgnivorusRises(GameTestHelper helper) {
        field(helper);
        SaintDragon dragon = puppet(helper, "ignivorus", 4.0, 4.0);
        Mob post = post(helper, 4.0, 13.0);
        dragon.setTarget(post);
        dragon.setHealth(200.0F);
        int[] pillars = {0};
        helper.onEachTick(() -> pillars[0] = Math.max(pillars[0], helper.getLevel().getEntitiesOfClass(SaintSpike.class, dragon.getBoundingBox().inflate(24.0)).size()));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(dragon.isSecond() && dragon.idle(), "não se ergueu")).thenExecute(() -> {
            float before = post.getHealth();
            helper.assertTrue(SaintGameTest.<Float>ask(dragon, "rage") == 1.25F, "não ficou mais forte");
            dragon.animate(MowzAnim.IGNIVORUS_ROAR);
        }).thenWaitUntil(() -> helper.assertTrue(pillars[0] >= 12, "brotaram " + pillars[0])).thenWaitUntil(() -> helper.assertTrue(dragon.idle(), "ainda ruge")).thenExecute(() -> dragon.setTarget(null))
                .thenWaitUntil(() -> helper.assertFalse(dragon.isSecond(), "não voltou às quatro")).thenExecute(dragon::discard).thenSucceed();
    }

    /** A chuva de fogo do Ignivorus fere todos em volta e custa caro a ele. */
    @GameTest(environment = HALL, maxTicks = 400, skyAccess = true, padding = 24)
    public void saintIgnivorusFalls(GameTestHelper helper) {
        field(helper);
        SaintDragon dragon = puppet(helper, "ignivorus", 4.0, 4.0);
        Mob near = post(helper, 4.0, 10.0), far = post(helper, 17.0, 17.0);
        dragon.setTarget(near);
        dragon.animate(MowzAnim.IGNIVORUS_SKYFALL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(near.getHealth() < 1000.0F, "não caiu nada")).thenExecute(() -> {
            helper.assertTrue(dragon.getHealth() == 400.0F, "custou " + (450.0F - dragon.getHealth()));
            helper.assertTrue(near.getHealth() < far.getHealth() && far.getHealth() < 1000.0F && near.isOnFire(), "perto " + near.getHealth() + ", longe " + far.getHealth());
            dragon.discard();
        }).thenSucceed();
    }

    /** O Raevyx chama o temporal e, carregado, morde mais forte; a faísca salta para o vizinho. */
    @GameTest(environment = STORM, maxTicks = 400, skyAccess = true, padding = 24)
    public void saintRaevyxCallsTheStorm(GameTestHelper helper) {
        field(helper);
        ServerLevel level = helper.getLevel();
        SaintDragon dragon = puppet(helper, "raevyx", 4.0, 4.0);
        Mob post = post(helper, 4.0, 7.5), next = post(helper, 4.0, 13.0);
        dragon.setTarget(post);
        dragon.animate(MowzAnim.RAEVYX_LIGHTNING_BITE);
        float[] lost = {0.0F};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(post.getHealth() < 1000.0F && next.getHealth() < 1000.0F, "não mordeu os dois")).thenExecute(() -> {
            lost[0] = 1000.0F - post.getHealth();
            helper.assertTrue(lost[0] == 15.0F && next.getHealth() == 992.0F, "a mordida tirou " + lost[0] + " e a faísca " + (1000.0F - next.getHealth()));
            dragon.animate(MowzAnim.RAEVYX_SUMMON_STORM);
        }).thenWaitUntil(() -> helper.assertTrue(dragon.isGlowing() && dragon.idle(), "não se carregou")).thenExecute(() -> {
            helper.assertTrue(level.getServer().overworld().getWeatherData().isThundering(), "não trovejou");
            post.setHealth(1000.0F);
            dragon.animate(MowzAnim.RAEVYX_LIGHTNING_BITE);
        }).thenWaitUntil(() -> helper.assertTrue(post.getHealth() < 1000.0F, "não mordeu carregado")).thenExecute(() -> {
            helper.assertTrue(1000.0F - post.getHealth() == 22.5F, "carregado tirou " + (1000.0F - post.getHealth()));
            level.getServer().setWeatherParameters(6000, 0, false, false);
            dragon.discard();
        }).thenSucceed();
    }

    /** O Stegonaut dá a couraça ao dono que está perto. */
    @GameTest(environment = GUEST, maxTicks = 200)
    public void saintStegonautShieldsItsOwner(GameTestHelper helper) {
        room(helper);
        ServerPlayer owner = guest(helper, 6.0, 6.0);
        SaintDragon dragon = puppet(helper, "stegonaut", 3.0, 3.0);
        dragon.win(owner);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(owner.hasEffect(MobEffects.RESISTANCE) && owner.getAbsorptionAmount() > 0.0F, "sem proteção")).thenExecute(() -> leave(owner)).thenSucceed();
    }

    /** Com a cauda em guarda, o Varasuchus leva só um quarto do golpe e o devolve. */
    @GameTest(environment = CALM, maxTicks = 200, skyAccess = true, padding = 12)
    public void saintVarasuchusParries(GameTestHelper helper) {
        field(helper);
        SaintDragon dragon = puppet(helper, "varasuchus", 4.0, 4.0);
        dragon.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        Mob post = post(helper, 4.0, 8.0);
        dragon.setTarget(post);
        dragon.animate(MowzAnim.VARASUCHUS_TAILGUARD);
        helper.startSequence().thenExecuteAfter(4, () -> {
            dragon.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(post), 20.0F);
            helper.assertTrue(dragon.getHealth() == 195.0F && dragon.anim() == MowzAnim.VARASUCHUS_TAILGUARD_PARRY, "levou " + (200.0F - dragon.getHealth()) + ", " + dragon.anim());
        }).thenWaitUntil(() -> helper.assertTrue(post.getHealth() < 1000.0F, "não devolveu")).thenExecute(() -> {
            helper.assertTrue(post.getHealth() == 986.0F, "devolveu " + (1000.0F - post.getHealth()));
            dragon.discard();
        }).thenSucceed();
    }

    /** O Volitans enterrado não apanha de ninguém, corre por baixo e sai embaixo da presa. */
    @GameTest(environment = CALM, maxTicks = 600, skyAccess = true, padding = 24)
    public void saintVolitansBurrows(GameTestHelper helper) {
        field(helper);
        SaintDragon dragon = puppet(helper, "volitans", 4.0, -4.0);
        Mob post = post(helper, 4.0, 12.0);
        dragon.setTarget(post);
        dragon.animate(MowzAnim.VOLITANS_ENTER_BURROW);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(dragon.isBurrowed(), "não se enterrou")).thenExecute(() -> {
            helper.assertFalse(dragon.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(post), 20.0F), "apanhou enterrado");
        }).thenWaitUntil(() -> helper.assertTrue(post.getHealth() < 1000.0F, "não saiu na presa: " + dragon.distanceTo(post))).thenExecute(() -> {
            helper.assertTrue(!dragon.isBurrowed() && dragon.distanceTo(post) < 7.0F, "saiu longe: " + dragon.distanceTo(post));
            dragon.discard();
        }).thenSucceed();
    }

    /** Na água, o Volitans nada solto e não vai para o fundo nem para a praia. */
    @GameTest(environment = CALM, maxTicks = 400, skyAccess = true, padding = 24)
    public void saintVolitansSwims(GameTestHelper helper) {
        field(helper);
        for (int x = -11; x <= 18; x++) for (int z = -11; z <= 18; z++) for (int y = 1; y <= 9; y++) {
            boolean wall = x == -11 || z == -11 || x == 18 || z == 18;
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (wall ? Blocks.BEDROCK : Blocks.WATER).defaultBlockState(), 2);
        }
        SaintDragon dragon = born(helper, "volitans", 4.0, 4.0);
        dragon.setPos(dragon.position().add(0.0, 3.0, 0.0));
        Vec3 from = dragon.position();
        double[] far = {0.0};
        helper.onEachTick(() -> far[0] = Math.max(far[0], dragon.position().distanceTo(from)));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(far[0] > 4.0, "não nadou: " + far[0])).thenExecute(() -> {
            helper.assertTrue(dragon.isInWater() && dragon.adrift() && !dragon.isFlying() && dragon.getHealth() == 160.0F && dragon.getAirSupply() == dragon.getMaxAirSupply(), "na água: " + dragon.position().subtract(from) + " ar " + dragon.getAirSupply());
            dragon.discard();
            field(helper);
        }).thenSucceed();
    }

    /** O Nulljaw paira, leva o dono pendurado, salta no espaço para onde ele olha e some com ele. */
    @GameTest(environment = GUEST, maxTicks = 300, skyAccess = true, padding = 24)
    public void saintNulljawSkipsAndHides(GameTestHelper helper) {
        field(helper);
        SaintDragon dragon = puppet(helper, "nulljaw", 4.0, 0.0);
        dragon.setPos(dragon.position().add(0.0, 4.0, 0.0));
        ServerPlayer owner = guest(helper, 1.0, 0.0);
        dragon.win(owner);
        use(dragon, owner, ItemStack.EMPTY);
        helper.assertTrue(dragon.getControllingPassenger() == owner, "não montou");
        owner.setYRot(0.0F);
        owner.setXRot(0.0F);
        owner.yHeadRot = 0.0F;
        Vec3 from = dragon.position();
        helper.startSequence().thenExecuteAfter(5, () -> {
            helper.assertTrue(dragon.isFlying() && owner.getY() < dragon.getY() - 1.0, "não vai pendurado: " + (owner.getY() - dragon.getY()));
            dragon.setKeys(IceMount.KEY_POWER);
        }).thenWaitUntil(() -> helper.assertTrue(dragon.getZ() > from.z + 12.0, "não saltou: " + dragon.position().subtract(from))).thenExecute(() -> {
            helper.assertTrue(dragon.getControllingPassenger() == owner, "deixou o dono para trás");
            dragon.setKeys(IceMount.KEY_BREATH);
        }).thenWaitUntil(() -> helper.assertTrue(dragon.isInvisible() && owner.isInvisible(), "não sumiram")).thenExecute(() -> {
            dragon.setKeys(0);
            owner.stopRiding();
        }).thenWaitUntil(() -> helper.assertFalse(dragon.isInvisible() || owner.isInvisible(), "não reapareceram")).thenExecute(() -> {
            leave(owner);
            dragon.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- a Ivy

    /** Ela abre o balcão; depois de oito negócios aceita o convite, e aí troca de ordem. */
    @GameTest(environment = GUEST, maxTicks = 200)
    public void ivyTradesAndJoins(GameTestHelper helper) {
        room(helper);
        Ivy ivy = puppet(helper, "ivy", 4.0, 4.0);
        ServerPlayer player = guest(helper, 2.5, 4.0);
        helper.assertTrue(ivy.getOffers().size() == 13, "ofertas: " + ivy.getOffers().size());
        use(ivy, player, ItemStack.EMPTY);
        helper.assertTrue(player.containerMenu instanceof MerchantMenu && ivy.getTradingPlayer() == player, "não abriu o balcão: " + player.containerMenu);
        for (int i = 0; i < Ivy.TRUST - 1; i++) ivy.notifyTrade(ivy.getOffers().getFirst());
        player.closeContainer();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ivy.getTradingPlayer() == null && ivy.idle(), "não fechou o balcão")).thenExecute(() -> {
            player.setShiftKeyDown(true);
            use(ivy, player, ItemStack.EMPTY);
            helper.assertFalse(ivy.isTame(), "foi com sete negócios");
            player.setShiftKeyDown(false);
            use(ivy, player, ItemStack.EMPTY);
            ivy.notifyTrade(ivy.getOffers().getFirst());
            player.closeContainer();
        }).thenWaitUntil(() -> helper.assertTrue(ivy.getTradingPlayer() == null && ivy.idle(), "não fechou de novo")).thenExecute(() -> {
            helper.assertTrue(((Ivy) reloaded(helper, ivy)).dealsWith(player) == Ivy.TRUST, "esqueceu os negócios");
            player.setShiftKeyDown(true);
            use(ivy, player, ItemStack.EMPTY);
            helper.assertTrue(ivy.isOwnedBy(player) && ivy.followsOwner(), "não aceitou o convite");
        }).thenWaitUntil(() -> helper.assertTrue(ivy.idle(), "ainda acena")).thenExecute(() -> {
            use(ivy, player, ItemStack.EMPTY);
            use(ivy, player, ItemStack.EMPTY);
            helper.assertTrue(ivy.isOrderedToSit() && ivy.petMode() == IceMount.SIT, "ordem " + ivy.petMode());
            leave(player);
        }).thenSucceed();
    }

    /** Luta sozinha contra os mortos, com os punhos ou com a espada que o dono deu, e esquiva dos golpes deles. */
    @GameTest(environment = NIGHT, maxTicks = 1500)
    public void ivyFightsTheDead(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Ivy ivy = born(helper, "ivy", 2.5, 2.5);
        Mob zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(5.5, 1, 5.5));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        zombie.setHealth(200.0F);
        helper.assertFalse(ivy.hurtServer(level, level.damageSources().mobAttack(zombie), 5.0F), "não esquivou");
        helper.assertTrue(ivy.getHealth() == 20.0F, "perdeu vida esquivando");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(zombie.getHealth() < 185.0F, "com os punhos deixou " + zombie.getHealth())).thenExecute(() -> {
            ivy.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            ivy.setHealth(20.0F);
            zombie.setHealth(200.0F);
        }).thenWaitUntil(() -> helper.assertTrue(zombie.getHealth() < 175.0F, "com a espada deixou " + zombie.getHealth())).thenExecute(() -> {
            helper.assertTrue(ivy.getMainHandItem().getDamageValue() > 0, "a espada não gastou");
            zombie.discard();
        }).thenSucceed();
    }

    /** A companheira cai em vez de morrer, e só o dono a levanta. */
    @GameTest(environment = GUEST, maxTicks = 300)
    public void ivyFallsAndGetsUp(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Ivy ivy = puppet(helper, "ivy", 4.0, 4.0);
        ServerPlayer owner = guest(helper, 2.5, 4.0), other = guest(helper, 5.5, 4.0);
        ivy.tame(owner);
        ivy.hurtServer(level, level.damageSources().generic(), 1000.0F);
        helper.assertTrue(ivy.isAlive() && ivy.isFallen() && ivy.getHealth() == 1.0F, "não caiu: " + ivy.getHealth());
        helper.assertTrue(((Ivy) reloaded(helper, ivy)).isFallen(), "voltou de pé");
        for (int i = 0; i < 20; i++) use(ivy, other, ItemStack.EMPTY);
        helper.assertTrue(ivy.isFallen(), "um estranho a levantou");
        for (int i = 0; i < 12; i++) use(ivy, owner, ItemStack.EMPTY);
        helper.assertTrue(!ivy.isFallen() && ivy.getHealth() == 7.0F, "não se levantou: " + ivy.getHealth());
        Mob bear = dummy(helper, 6.0, 6.0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ivy.idle(), "ainda se levanta")).thenExecute(() -> {
            ivy.damageCooldownTime = 0;
            ivy.hurtServer(level, level.damageSources().generic(), 1000.0F);
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(ivy.isAlive(), "morreu com " + i);
                ivy.damageCooldownTime = 0;
                ivy.hurtServer(level, level.damageSources().mobAttack(bear), 1.0F);
            }
            helper.assertFalse(ivy.isAlive(), "três golpes não a acabaram");
            leave(owner);
            leave(other);
        }).thenSucceed();
    }

    /** Quem bate nela fica sem negócio; a comida a cura e o leite tira os efeitos. */
    @GameTest(environment = GUEST, maxTicks = 300)
    public void ivyRemembersWhoHitHer(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Ivy ivy = puppet(helper, "ivy", 4.0, 4.0);
        ServerPlayer rude = guest(helper, 2.5, 4.0), kind = guest(helper, 5.5, 4.0);
        ivy.hurtServer(level, level.damageSources().playerAttack(rude), 6.0F);
        helper.assertTrue(ivy.getHealth() == 14.0F, "ficou com " + ivy.getHealth());
        ivy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 2000));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ivy.idle(), "não se aquietou")).thenExecute(() -> {
            use(ivy, rude, ItemStack.EMPTY);
            helper.assertTrue(ivy.getTradingPlayer() == null, "negociou com quem bateu nela");
            use(ivy, kind, new ItemStack(Items.BREAD));
            helper.assertTrue(ivy.getHealth() == 20.0F && kind.getMainHandItem().isEmpty(), "o pão a deixou com " + ivy.getHealth());
        }).thenWaitUntil(() -> helper.assertTrue(ivy.idle(), "ainda come")).thenExecute(() -> {
            use(ivy, kind, new ItemStack(Items.MILK_BUCKET));
            helper.assertTrue(kind.getMainHandItem().is(Items.BUCKET), "ficou com " + kind.getMainHandItem());
        }).thenWaitUntil(() -> helper.assertTrue(ivy.getActiveEffects().isEmpty(), "o leite não fez efeito")).thenWaitUntil(() -> helper.assertTrue(ivy.idle(), "ainda bebe")).thenExecute(() -> {
            use(ivy, kind, ItemStack.EMPTY);
            helper.assertTrue(ivy.getTradingPlayer() == kind, "não negociou com o outro");
            kind.closeContainer();
            leave(rude);
            leave(kind);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- os pequenos

    /** Vai para a mão, volta a ser bicho no ar e solta a nuvem ao cair; o filhote não aguenta a queda. */
    @GameTest(environment = GUEST, maxTicks = 300)
    public void mossbackIsThrown(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 1.5, 1.5);
        Mossback mossback = still(helper, "mossback", 3.0, 1.5), baby = still(helper, "mossback", 3.0, 3.0);
        baby.setAge(-24000);
        helper.assertTrue(baby.getMaxHealth() == 1.0F && baby.getBbWidth() < 0.4F, "o filhote tem " + baby.getMaxHealth() + " e " + baby.getBbWidth());
        use(mossback, player, ItemStack.EMPTY);
        helper.assertTrue(mossback.isRemoved() && player.getInventory().contains(new ItemStack(SaintItems.MOSSBACK)), "não foi para a mão");
        Mob bear = dummy(helper, 5.0, 5.0);
        player.setYRot(-45.0F);
        player.setXRot(20.0F);
        ItemStack held = new ItemStack(SaintItems.MOSSBACK);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        held.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(held.isEmpty() && near(helper, Mossback.class).size() == 2, "não o atirou");
        use(baby, player, ItemStack.EMPTY);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bear.hasEffect(MobEffects.NAUSEA) && bear.hasEffect(MobEffects.BLINDNESS), "sem nuvem")).thenExecute(() -> {
            Mossback landed = SaintGameTest.<Mossback>near(helper, Mossback.class).getFirst();
            helper.assertTrue(landed.isAlive() && landed.getHealth() == 10.0F && !landed.isThrown(), "caiu com " + landed.getHealth());
            landed.discard();
            ItemStack small = player.getInventory().getItem(player.getInventory().findSlotMatchingItem(SaintItems.holding(baby)));
            player.setItemInHand(InteractionHand.MAIN_HAND, small.copy());
            player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(SaintGameTest.<Mossback>near(helper, Mossback.class).getFirst().isBaby(), "atirado, o filhote cresceu");
        }).thenWaitUntil(() -> helper.assertTrue(near(helper, Mossback.class).isEmpty(), "o filhote aguentou a queda")).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** Dois Mossbacks com grãos de cacau se acertam sozinhos. */
    @GameTest(environment = CALM, maxTicks = 600)
    public void mossbacksBreed(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 1.5, 1.5);
        Mossback one = born(helper, "mossback", 3.0, 3.0), two = born(helper, "mossback", 5.0, 5.0);
        use(one, player, new ItemStack(Items.COCOA_BEANS));
        use(two, player, new ItemStack(Items.COCOA_BEANS));
        helper.assertTrue(one.isInLove() && two.isInLove(), "o cacau não os animou");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(SaintGameTest.<Mossback>near(helper, Mossback.class).stream().anyMatch(Mossback::isBaby), "sem filhote")).thenExecuteAfter(10, () -> {
            helper.assertTrue(near(helper, Mossback.class).size() == 3 && !one.isInLove() && !two.isInLove(), "nasceram " + (near(helper, Mossback.class).size() - 2));
        }).thenSucceed();
    }

    /** O moop vai no balde e volta; fora d'água, falta-lhe o ar. */
    @GameTest(environment = CALM, maxTicks = 700)
    public void moopNeedsWater(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) for (int y = 1; y <= 3; y++) if (x < 4) helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        for (int z = 1; z <= 6; z++) for (int y = 1; y <= 4; y++) helper.setBlock(new BlockPos(4, y, z), Blocks.GLASS);
        Player player = player(helper, 5.5, 1.5);
        Moop wet = born(helper, "moop", 2.0, 2.0), dry = born(helper, "moop", 5.5, 5.5), kept = still(helper, "moop", 2.0, 5.0);
        use(kept, player, new ItemStack(Items.WATER_BUCKET));
        ItemStack bucket = player.getMainHandItem();
        helper.assertTrue(kept.isRemoved() && bucket.is(SaintItems.BUCKET_OF_MOOP), "não entrou no balde: " + bucket);
        ((net.minecraft.world.item.MobBucketItem) bucket.getItem()).checkExtraContent(player, helper.getLevel(), bucket, helper.absolutePos(new BlockPos(2, 2, 5)));
        List<Moop> all = near(helper, Moop.class);
        helper.assertTrue(all.size() == 3 && all.stream().filter(Moop::fromBucket).count() == 1, "saíram " + all.size());
        helper.startSequence().thenWaitUntil(() -> helper.assertFalse(dry.isAlive(), "aguentou fora d'água: " + dry.getAirSupply())).thenExecute(() -> helper.assertTrue(wet.isAlive() && wet.getHealth() == 3.0F && wet.isInWater(), "o da água tem " + wet.getHealth())).thenSucceed();
    }

    /** O que cada um deixa ao morrer. */
    @GameTest(environment = CALM)
    public void saintLoot(GameTestHelper helper) {
        Player killer = player(helper, 1.5, 1.5);
        List<String> wrong = new ArrayList<>();
        Map<String, Set<Item>> want = Map.of("raevyx", Set.of(SaintItems.RAEVYX_WINGTALON, SaintItems.RAEVYX_WING_HIDE), "ignivorus", Set.of(SaintItems.IGNIVORUS_WING_HIDE, SaintItems.IGNIVORUS_TOOTH, SaintItems.IGNIVORUS_HEART),
                "volitans", Set.of(Items.SALMON, Items.COD, Items.TROPICAL_FISH), "mossback", Set.of(SaintItems.RAW_MOSSBACK), "moop", Set.of(SaintItems.RAW_MOOP), "atroxiia", Set.of(), "stegonaut", Set.of());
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

    /** A morada posta de uma vez no campo: o baú cheio, o dono no lugar e em casa, e sem sufocar. */
    private static void homeStands(GameTestHelper helper, BeastLair.Home home, String owner) {
        field(helper);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        Set<Boolean> eggs = new HashSet<>();
        // o ovo vem em 4 de cada 10 ninhos, conforme o lugar: se as oito primeiras saírem iguais, sorteia mais
        for (long seed = 1; seed <= 8 || seed <= 40 && eggs.size() < 2 && !owner.equals("ivy"); seed++) {
            SaintHome piece = new SaintHome(home, at, at.getY(), seed);
            BoundingBox box = piece.getBoundingBox();
            piece.postProcess(level, null, null, level.getRandom(), box, null, at);
            int chests = 0;
            boolean egg = false;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
                    chests++;
                    chest.unpackLootTable(null);
                    helper.assertFalse(chest.isEmpty(), "baú vazio na semente " + seed);
                    chest.clearContent();
                }
                egg |= level.getBlockState(pos).getBlock() instanceof SaintEggs.Egg;
            }
            eggs.add(egg);
            List<Creature> who = level.getEntitiesOfClass(Creature.class, new AABB(at).inflate(20.0));
            helper.assertTrue(chests == 1 && who.size() == 1 && who.getFirst().kind().id.equals(owner) && who.getFirst().isPersistenceRequired(), "semente " + seed + ": baús " + chests + ", moram lá " + who);
            Creature mob = who.getFirst();
            helper.assertTrue(level.noCollision(mob), "nasceu dentro da parede na semente " + seed);
            helper.assertTrue(mob.home() != null && mob.home().distanceTo(mob.position()) < 1.0, "sem lar");
            mob.discard();
        }
        helper.assertTrue(eggs.size() == (owner.equals("ivy") ? 1 : 2), "ovos nos ninhos: " + eggs);
        field(helper);
        helper.succeed();
    }

    @GameTest(environment = HALL, skyAccess = true, padding = 24)
    public void saintIgnivorusRoostStands(GameTestHelper helper) {
        homeStands(helper, BeastLair.Home.IGNIVORUS_ROOST, "ignivorus");
    }

    @GameTest(environment = HALL, skyAccess = true, padding = 24)
    public void saintVarasuchusRoostStands(GameTestHelper helper) {
        homeStands(helper, BeastLair.Home.VARASUCHUS_ROOST, "varasuchus");
    }

    @GameTest(environment = HALL, skyAccess = true, padding = 24)
    public void saintIvyHouseStands(GameTestHelper helper) {
        homeStands(helper, BeastLair.Home.IVY_HOUSE, "ivy");
    }
}
