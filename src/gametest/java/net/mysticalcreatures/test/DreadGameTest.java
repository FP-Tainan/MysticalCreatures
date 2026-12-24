package net.mysticalcreatures.test;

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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.mysticalcreatures.entity.ice.*;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.DreadItems;

/** O pavor e os myrmex do Ice and Fire (fatia 23): golpes, senhores e seguidores, a luta da rainha e a colônia. */
public class DreadGameTest {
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

    // ---------------------------------------------------------------- o pavor

    /** Quem é chamado sai da terra e só depois anda; o guarda da morada já está de pé. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void dreadRisesFromTheGround(GameTestHelper helper) {
        room(helper);
        DreadThrall risen = born(helper, "dread_thrall", 2.5, 2.5);
        DreadGhoul guard = (DreadGhoul) helper.spawn(Kind.byId("dread_ghoul").type(), new Vec3(5.5, 1, 5.5), EntitySpawnReason.STRUCTURE);
        helper.assertTrue(risen.isRising() && !guard.isRising(), "saiu da terra quem não devia, ou não saiu quem devia");
        Vec3 from = risen.position();
        Mob pig = dummy(helper, 5.5, 2.5);
        risen.setTarget(pig);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(risen.tickCount >= 30, "ainda dorme")).thenExecute(() -> helper.assertTrue(risen.position().distanceTo(from) < 0.1, "andou enquanto saía da terra"))
                .thenWaitUntil(() -> helper.assertFalse(risen.isRising(), "não acabou de sair")).thenSucceed();
    }

    /** O servo vem armado pela metade das vezes e meia, com um de oito trajes; o tamanho dos outros varia e se guarda. */
    @GameTest(environment = CALM)
    public void dreadComesInManyLooks(GameTestHelper helper) {
        Set<Integer> looks = new HashSet<>();
        int armed = 0, mailed = 0;
        for (int i = 0; i < 60; i++) {
            DreadThrall thrall = still(helper, "dread_thrall", 3.5, 3.5);
            looks.add(thrall.getVariant());
            if (!thrall.getMainHandItem().isEmpty()) armed++;
            if (!thrall.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) mailed++;
            thrall.discard();
        }
        helper.assertTrue(looks.size() >= 5 && looks.stream().allMatch(look -> look >= 0 && look < DreadThrall.LOOKS), "trajes " + looks);
        helper.assertTrue(armed > 25 && armed < 60 && mailed > 25 && mailed < 60, "armados " + armed + ", de cota " + mailed);
        DreadBeast beast = still(helper, "dread_beast", 2.5, 2.5);
        helper.assertTrue(beast.getScale() >= 0.85F && beast.getScale() <= 1.35F, "a fera tem " + beast.getScale());
        helper.assertTrue(Math.abs(reloaded(helper, beast).getScale() - beast.getScale()) < 0.001F, "a fera mudou de tamanho ao voltar");
        helper.succeed();
    }

    /** O carniçal rasga duas vezes por golpe e escancara a boca; a fera e o rastejador mordem uma. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void dreadStrikes(GameTestHelper helper) {
        room(helper);
        DreadGhoul ghoul = standing(helper, "dread_ghoul", 2.0, 2.0);
        DreadBeast beast = standing(helper, "dread_beast", 5.5, 2.0);
        DreadScuttler scuttler = standing(helper, "dread_scuttler", 3.5, 5.5);
        Mob first = dummy(helper, 2.0, 3.6), second = dummy(helper, 5.5, 3.8), third = dummy(helper, 5.9, 5.5);
        ghoul.setTarget(first);
        beast.setTarget(second);
        scuttler.setTarget(third);
        ghoul.setAggressive(true);
        for (Creature mob : new Creature[] {ghoul, beast, scuttler}) mob.doHurtTarget(helper.getLevel(), mob.getTarget());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ghoul.tickCount >= 22 && beast.tickCount >= 22 && scuttler.tickCount >= 22, "ainda dormem")).thenExecute(() -> {
            helper.assertTrue(first.getHealth() == 20.0F, "o carniçal deixou " + first.getHealth());
            helper.assertTrue(second.getHealth() == 26.0F, "a fera deixou " + second.getHealth());
            helper.assertTrue(third.getHealth() == 23.0F, "o rastejador deixou " + third.getHealth());
            helper.assertTrue(ghoul.mouth() == 2, "a boca do carniçal está em " + ghoul.mouth());
        }).thenSucceed();
    }

    /** Encostado na parede, o rastejador sobe; veneno e gelo não lhe fazem nada. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void dreadScuttlerClimbs(GameTestHelper helper) {
        room(helper);
        DreadScuttler scuttler = standing(helper, "dread_scuttler", 4.0, 4.0);
        double floor = scuttler.getY();
        helper.assertFalse(scuttler.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "o veneno pegou");
        helper.assertFalse(scuttler.canFreeze(), "ele gela");
        helper.onEachTick(() -> scuttler.setDeltaMovement(0.3, scuttler.getDeltaMovement().y, 0.0));
        helper.succeedWhen(() -> helper.assertTrue(scuttler.getY() > floor + 2.0, "não subiu: " + (scuttler.getY() - floor)));
    }

    /** Eles não se atacam nem se ferem uns aos outros; quem fere um tem todos os do mesmo senhor em cima. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void dreadFollowsItsLord(GameTestHelper helper) {
        room(helper);
        DreadLich lich = standing(helper, "dread_lich", 2.0, 2.0);
        DreadThrall thrall = standing(helper, "dread_thrall", 5.0, 2.0);
        DreadBeast beast = standing(helper, "dread_beast", 2.0, 5.0);
        thrall.follow(lich);
        beast.follow(thrall);
        helper.assertTrue(lich.getUUID().equals(beast.lordId()), "a fera não serve ao senhor do servo");
        helper.assertTrue(thrall.isAlliedTo(lich) && lich.isAlliedTo(beast), "não são aliados");
        helper.assertTrue(lich.getUUID().equals(reloaded(helper, beast).lordId()), "esqueceu o senhor ao voltar");
        Mob bear = dummy(helper, 5.0, 5.0);
        lich.setTarget(bear);
        helper.succeedWhen(() -> helper.assertTrue(thrall.getTarget() == bear && beast.getTarget() == bear, "não ajudaram: " + thrall.getTarget() + " " + beast.getTarget()));
    }

    /** Quem um seguidor derruba levanta como um deles: cada morto vira o que lhe cabe. O solto não ergue ninguém. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void dreadRaisesItsVictims(GameTestHelper helper) {
        room(helper);
        DreadLich lich = still(helper, "dread_lich", 1.5, 1.5);
        DreadThrall servant = still(helper, "dread_thrall", 2.5, 1.5), loose = still(helper, "dread_thrall", 3.5, 1.5);
        servant.follow(lich);
        ServerLevel level = helper.getLevel();
        Mob pig = helper.spawn(EntityTypes.PIG, new Vec3(5.5, 1, 1.5));
        pig.hurtServer(level, level.damageSources().mobAttack(loose), 1000.0F);
        helper.assertTrue(near(helper, DreadBeast.class).isEmpty(), "o solto ergueu a presa");
        record Fate(EntityType<? extends Mob> victim, Class<? extends Mob> risen) {}
        for (Fate fate : new Fate[] {new Fate(EntityTypes.PIG, DreadBeast.class), new Fate(EntityTypes.SPIDER, DreadScuttler.class), new Fate(EntityTypes.VILLAGER, DreadGhoul.class), new Fate(EntityTypes.HORSE, DreadHorse.class)}) {
            Mob victim = helper.spawn(fate.victim, new Vec3(4.5, 1, 4.5));
            victim.setNoAi(true);
            victim.hurtServer(level, level.damageSources().mobAttack(servant), 1000.0F);
            List<? extends Mob> risen = near(helper, fate.risen);
            helper.assertTrue(risen.size() == 1, fate.victim + " virou " + risen);
            if (risen.getFirst() instanceof Dread dread) helper.assertTrue(lich.getUUID().equals(dread.lordId()) && dread.isRising(), fate.victim + " não serve ao lich");
            risen.getFirst().discard();
        }
        // o esqueleto armado volta com o que usava, mas isso não cai duas vezes
        Mob archer = helper.spawn(EntityTypes.SKELETON, new Vec3(4.5, 1, 4.5));
        archer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        archer.hurtServer(level, level.damageSources().mobAttack(servant), 1000.0F);
        DreadThrall risen = near(helper, DreadThrall.class).stream().filter(one -> one != servant && one != loose).findFirst().orElseThrow();
        helper.assertTrue(risen.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET), "perdeu o elmo");
        helper.succeed();
    }

    /** O cavaleiro monta, ergue o escudo entre um golpe e outro, e deixa o cavalo para quem o vencer. */
    @GameTest(environment = CALM, maxTicks = 400)
    public void dreadKnightRidesAndGuards(GameTestHelper helper) {
        room(helper);
        DreadKnight rider = standing(helper, "dread_knight", 2.0, 2.0), guard = standing(helper, "dread_knight", 5.0, 5.0);
        if (rider.isPassenger()) rider.stopRiding();
        near(helper, DreadHorse.class).forEach(Entity::discard);
        helper.assertTrue(rider.getMainHandItem().is(DreadItems.KNIGHT_SWORD), "veio com " + rider.getMainHandItem());
        DreadHorse horse = rider.saddleUp(helper.getLevel());
        helper.assertTrue(horse != null && rider.getVehicle() == horse && horse.isAlliedTo(guard) && !horse.isTamed(), "não montou");
        guard.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        Mob bear = dummy(helper, 5.0, 2.8);
        guard.setTarget(bear);
        Player player = player(helper, 6, 6);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(guard.isGuarding(), "não ergueu o escudo")).thenExecute(() -> helper.assertFalse(guard.doHurtTarget(helper.getLevel(), bear), "golpeou de escudo erguido"))
                .thenWaitUntil(() -> helper.assertFalse(guard.isGuarding(), "não baixou o escudo")).thenExecute(() -> kill(helper, rider, player))
                .thenWaitUntil(() -> helper.assertTrue(horse.isTamed(), "o cavalo não ficou")).thenSucceed();
    }

    /** O lich chama servos, até cinco, e entre um e outro manda a caveira, que acha a presa mesmo de lado. */
    @GameTest(environment = CALM, maxTicks = 900)
    public void dreadLichSummonsAndShoots(GameTestHelper helper) {
        room(helper);
        DreadLich lich = standing(helper, "dread_lich", 2.0, 2.0);
        Mob bear = dummy(helper, 5.5, 5.5);
        bear.setPermanentlyInvulnerable(false);
        lich.setTarget(bear);
        boolean[] shot = new boolean[1];
        helper.onEachTick(() -> {
            shot[0] |= !near(helper, DreadSkull.class).isEmpty();
            for (Dread one : near(helper, Dread.class)) if (one != lich) one.setNoAi(true);
        });
        helper.succeedWhen(() -> {
            long host = near(helper, Dread.class).stream().filter(one -> lich.getUUID().equals(one.lordId())).count();
            helper.assertTrue(host >= 2 && shot[0] && bear.getHealth() <= 24.0F, "servos " + host + ", caveira " + shot[0] + ", o urso tem " + bear.getHealth());
            helper.assertTrue(host <= 5, "chamou " + host);
        });
    }

    /** O cajado do lich na mão do jogador: a caveira desvia sozinha até o monstro. */
    @GameTest(environment = GUEST, maxTicks = 300)
    public void lichStaffSkullSeeksMonsters(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = guest(helper, 1.5, 1.5);
        Mob zombie = helper.spawn(EntityTypes.HUSK, new Vec3(5.5, 1, 5.5));
        zombie.setNoAi(true);
        zombie.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        float full = zombie.getHealth();
        // olha para o lado errado: quem acerta é a caveira
        player.setYRot(0.0F);
        player.setXRot(-10.0F);
        ItemStack staff = new ItemStack(DreadItems.LICH_STAFF);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        staff.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(staff.getDamageValue() == 1 && player.getCooldowns().isOnCooldown(staff), "o cajado não se gastou");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(zombie.getHealth() < full, "a caveira não o achou")).thenExecute(() -> {
            // a espada da rainha gela
            Mob bear = dummy(helper, 3.5, 5.5);
            ItemStack sword = new ItemStack(DreadItems.QUEEN_SWORD);
            sword.hurtEnemy(bear, player);
            helper.assertTrue(bear.hasEffect(MobEffects.SLOWNESS), "a espada não atrasou");
            leave(player);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- a rainha

    /** No trono ela dorme, intocável e sem barra; só a chave a acorda, e a chave se gasta. */
    @GameTest(environment = GUEST, maxTicks = 200)
    public void dreadQueenWakesWithTheKey(GameTestHelper helper) {
        room(helper);
        DreadQueen queen = (DreadQueen) helper.spawn(Kind.byId("dread_queen").type(), new Vec3(4.0, 1, 4.0), EntitySpawnReason.STRUCTURE);
        ServerPlayer player = guest(helper, 2.0, 2.0);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(queen.isAsleep(), "nasceu acordada");
        helper.assertFalse(queen.hurtServer(level, level.damageSources().playerAttack(player), 10.0F), "foi ferida dormindo");
        DreadQueen copy = reloaded(helper, queen);
        copy.setNoAi(false);
        helper.assertTrue(copy.isAsleep(), "acordou ao voltar");
        copy.setAsleep(false);
        helper.assertFalse(copy.isNoAi(), "ficou sem cabeça");
        copy.discard();
        use(queen, player, new ItemStack(Items.STICK));
        helper.assertTrue(queen.isAsleep(), "o graveto a acordou");
        ItemStack keys = new ItemStack(DreadItems.KEY, 1);
        use(queen, player, keys);
        helper.assertTrue(!queen.isAsleep() && keys.isEmpty() && queen.anim() == MowzAnim.DREAD_WAKE, "a chave não a acordou");
        helper.assertFalse(queen.hurtServer(level, level.damageSources().playerAttack(player), 10.0F), "foi ferida despertando");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(queen.anim() != MowzAnim.DREAD_WAKE, "não acabou de acordar")).thenExecute(() -> {
            queen.damageCooldownTime = 0;
            float before = queen.getHealth();
            queen.hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
            helper.assertTrue(queen.getHealth() >= before - 30.0F && queen.getHealth() < before, "o golpe tirou " + (before - queen.getHealth()));
            leave(player);
            queen.discard();
        }).thenSucceed();
    }

    /** A espada corta quem está à frente e os cravos correm até quem está longe. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void dreadQueenStrikes(GameTestHelper helper) {
        room(helper);
        DreadQueen queen = standing(helper, "dread_queen", 1.8, 4.0);
        Mob near = dummy(helper, 4.0, 4.0);
        queen.setTarget(near);
        face(queen, near);
        set(queen, "rest", 10000);
        queen.animate(MowzAnim.DREAD_SWEEP);
        StringBuilder way = new StringBuilder();
        float[] last = {30.0F};
        helper.onEachTick(() -> {
            if (near.getHealth() == last[0]) return;
            last[0] = near.getHealth();
            way.append(' ').append(queen.anim()).append(queen.animTick()).append('=').append(last[0]);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(queen.idle(), "ainda corta")).thenExecute(() -> {
            helper.assertTrue(near.getHealth() == 16.0F && near.hasEffect(MobEffects.SLOWNESS), "a espada deixou " + near.getHealth());
            near.snapTo(helper.absoluteVec(new Vec3(6.0, 1, 4.0)));
            near.damageCooldownTime = 0;
            queen.animate(MowzAnim.DREAD_SPIKES);
        }).thenWaitUntil(() -> helper.assertTrue(queen.idle(), "ainda crava")).thenExecute(() -> {
            helper.assertTrue(near.getHealth() == 10.0F, "os cravos deixaram " + near.getHealth() + way);
            queen.animate(MowzAnim.DREAD_VOLLEY);
        }).thenWaitUntil(() -> helper.assertTrue(near.getHealth() <= 4.0F, "as caveiras deixaram " + near.getHealth())).thenSucceed();
    }

    /** Ela chama reforços, e a nevasca fere quem ela enxerga, mas não quem está atrás da parede. */
    @GameTest(environment = CALM, maxTicks = 400)
    public void dreadQueenCallsAndStorms(GameTestHelper helper) {
        room(helper);
        DreadQueen queen = standing(helper, "dread_queen", 2.0, 2.0);
        for (int z = 4; z <= 6; z++) for (int y = 1; y <= 4; y++) helper.setBlock(new BlockPos(4, y, z), Blocks.STONE);
        for (int x = 5; x <= 6; x++) for (int y = 1; y <= 4; y++) helper.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
        Mob open = dummy(helper, 5.5, 2.0), hidden = dummy(helper, 6.0, 6.0);
        hidden.snapTo(helper.absoluteVec(new Vec3(6.0, 1, 6.0)));
        queen.setTarget(open);
        set(queen, "rest", 10000);
        queen.animate(MowzAnim.DREAD_CALL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(queen.idle(), "ainda chama")).thenExecute(() -> {
            List<Dread> host = near(helper, Dread.class).stream().filter(one -> queen.getUUID().equals(one.lordId())).toList();
            helper.assertTrue(host.size() == 3, "chamou " + host.size());
            host.forEach(Entity::discard);
            queen.animate(MowzAnim.DREAD_STORM);
        }).thenWaitUntil(() -> helper.assertTrue(queen.idle(), "ainda neva")).thenExecute(() -> {
            helper.assertTrue(open.getHealth() < 30.0F || open.hasEffect(MobEffects.SLOWNESS), "a nevasca não alcançou quem estava à vista: " + open.position().subtract(queen.position()) + " vê " + queen.hasLineOfSight(open) + " " + queen.anim() + " " + open.isAlive());
            helper.assertTrue(hidden.getHealth() == 30.0F && !hidden.hasEffect(MobEffects.SLOWNESS), "a nevasca atravessou a parede: " + hidden.getHealth());
        }).thenSucceed();
    }

    /** Sem a rainha, quem a servia volta ao pó; o que ela larga é a espada, o cajado e cacos. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void dreadQueenTakesHerHostWithHer(GameTestHelper helper) {
        room(helper);
        DreadQueen queen = still(helper, "dread_queen", 2.0, 2.0);
        DreadThrall servant = still(helper, "dread_thrall", 5.0, 5.0), stranger = still(helper, "dread_thrall", 5.0, 2.0);
        servant.follow(queen);
        Player player = player(helper, 4, 4);
        helper.assertTrue(loot(helper, queen, "dread_queen", player).containsAll(Set.of(DreadItems.QUEEN_SWORD, DreadItems.QUEEN_STAFF, DreadItems.SHARD)), "a rainha não larga o que é dela");
        helper.assertTrue(loot(helper, queen, "dread_lich", player).contains(DreadItems.KEY), "o lich não larga a chave");
        queen.setHealth(1.0F);
        kill(helper, queen, player);
        helper.assertTrue(queen.isDeadOrDying() && servant.isDeadOrDying() && !stranger.isDeadOrDying(), "o séquito: " + servant.getHealth() + " " + stranger.getHealth());
        helper.succeed();
    }

    /** De pé, com a cabeça ligada e sem metas. */
    @SuppressWarnings("unchecked")
    private static <T extends Creature> T standing(GameTestHelper helper, String id, double x, double z) {
        T mob = (T) helper.spawn(Kind.byId(id).type(), new Vec3(x, 1, z), EntitySpawnReason.STRUCTURE);
        Will.remove(mob);
        if (mob instanceof DreadQueen queen) queen.setAsleep(false);
        if (mob instanceof Dread) mob.getAttribute(Attributes.SCALE).setBaseValue(1.0);
        return mob;
    }
}
