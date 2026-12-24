package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.GraveyardBlocks;
import net.mysticalcreatures.block.PixieBlocks;
import net.mysticalcreatures.block.PixieKeeper;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.*;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.BeastItems;

/** As outras criaturas do Ice and Fire (fatia 22): números, golpes, olhares, estátuas, itens e moradas. */
public class BeastGameTest {
    private static final String CALM = "mysticalcreatures:ice", SKY = "mysticalcreatures:ice_sky", NIGHT = "mysticalcreatures:ice_night", GUEST = "mysticalcreatures:ice_guest", COOP = "mysticalcreatures:ice_coop", SONG = "mysticalcreatures:ice_song", FLOCK = "mysticalcreatures:ice_flock";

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

    private static void kill(GameTestHelper helper, LivingEntity mob, Player killer) {
        mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(killer), 1000.0F);
    }

    // ---------------------------------------------------------------- números

    @GameTest(environment = CALM)
    public void numbersMatchTheOriginal(GameTestHelper helper) {
        // vida, dano, velocidade, armadura, largura, altura
        Object[][] table = {{"troll", 50.0, 10.0, 0.35, 9.0, 1.2, 3.5}, {"graveyard_ghost", 30.0, 3.0, 0.15, 1.0, 0.8, 1.9}, {"pixie", 10.0, 1.0, 0.25, 0.0, 0.4, 0.8}, {"cockatrice", 40.0, 5.0, 0.4, 2.0, 1.1, 1.0},
                {"gorgon", 100.0, 3.0, 0.25, 1.0, 0.8, 1.99}, {"siren", 50.0, 6.0, 0.25, 0.0, 1.6, 0.9}, {"stymphalian_bird", 24.0, 6.0, 0.3, 4.0, 1.3, 1.2}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            if (!(mob instanceof IceCreature)) wrong.add(row[0] + ": classe");
            double[] got = {mob.getAttributeBaseValue(Attributes.MAX_HEALTH), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ARMOR), mob.getBbWidth(), mob.getBbHeight()};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            near(helper, IceCreature.class).forEach(Entity::discard);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** Como anda uma briga, para a mensagem de quem falha. */
    private static String state(MowzieCreature mob, LivingEntity other) {
        return " [" + mob.anim() + " " + mob.animTick() + ", " + mob.tickCount + " e " + other.tickCount + " ticks, alvo " + mob.getTarget() + ", a " + mob.distanceTo(other) + " blocos, em " + mob.position() + " e " + other.position() + ", espera " + other.damageCooldownTime + ", movimento " + mob.getDeltaMovement() + "]";
    }

    private static Item own(String id) {
        return BuiltInRegistries.ITEM.getValue(MysticalCreatures.id(id));
    }

    @GameTest(environment = CALM)
    public void lootMatchesTheOriginal(GameTestHelper helper) {
        Player killer = player(helper, 2, 2);
        Object[][] table = {{"troll", "troll_forest", Set.of(own("troll_leather_forest"), own("troll_tusk"), Items.BROWN_MUSHROOM, Items.RED_MUSHROOM, own("troll_skull"))},
                {"troll", "troll_frost", Set.of(own("troll_leather_frost"), own("troll_tusk"), Items.SNOWBALL, own("sapphire_gem"), own("troll_skull"))},
                {"troll", "troll_mountain", Set.of(own("troll_leather_mountain"), own("troll_tusk"), Items.EMERALD, own("troll_skull"))},
                {"graveyard_ghost", "graveyard_ghost", Set.of(own("ectoplasm"), own("ghost_ingot"))}, {"pixie", "pixie", Set.of(own("pixie_dust"), own("pixie_wings"))},
                {"cockatrice", "cockatrice", Set.of(Items.FEATHER, own("witherbone"), Items.CHICKEN, own("cockatrice_eye"), own("cockatrice_skull"))},
                {"gorgon", "gorgon", Set.of(own("gorgon_head"))}, {"siren", "siren", Set.of(Items.PRISMARINE_CRYSTALS, Items.PRISMARINE_SHARD, own("shiny_scales"), own("siren_tear"))},
                {"stymphalian_bird", "stymphalian_bird", Set.of(Items.COPPER_INGOT, Items.IRON_INGOT, Items.COPPER_NUGGET, own("stymphalian_bird_feather"), own("stymphalian_bird_skull"))}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            Set<Item> got = loot(helper, mob, (String) row[1], killer);
            if (!got.equals(row[2])) wrong.add(row[1] + ": " + got);
            near(helper, IceCreature.class).forEach(Entity::discard);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** O que cada uma lembra depois de gravada. */
    @GameTest(environment = CALM)
    public void beastsComeBackAsTheyWere(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Troll troll = still(helper, "troll", 3.5, 3.5);
        troll.setVariant(Troll.FROST);
        troll.setWeapon(Troll.Weapon.TRUNK_FROST);
        Troll same = reloaded(helper, troll);
        if (same.getVariant() != Troll.FROST || same.weapon() != Troll.Weapon.TRUNK_FROST) wrong.add("troll " + same.getVariant() + " " + same.weapon());
        Ghost ghost = still(helper, "graveyard_ghost", 3.5, 3.5);
        ghost.setShoppingList(true);
        if (!reloaded(helper, ghost).isShoppingList()) wrong.add("fantasma");
        Cockatrice hen = still(helper, "cockatrice", 3.5, 3.5);
        hen.setHen(true);
        hen.setAge(-300);
        set(hen, "taming", 450);
        Cockatrice chick = reloaded(helper, hen);
        if (!chick.isHen() || chick.age() != -300 || chick.taming() != 450) wrong.add("cocatriz " + chick.isHen() + " " + chick.age() + " " + chick.taming());
        Siren siren = still(helper, "siren", 3.5, 3.5);
        siren.setSong(2);
        siren.setAggressive(true);
        Siren again = reloaded(helper, siren);
        if (again.song() != 2 || !again.isAggressive()) wrong.add("sereia " + again.song() + " " + again.isAggressive());
        helper.assertTrue(wrong.isEmpty(), "não voltou: " + String.join("; ", wrong));
        helper.succeed();
    }

    // ---------------------------------------------------------------- o troll

    /** Cada raça só carrega as armas dela, e nasce fundo na caverna. */
    @GameTest(environment = CALM)
    public void trollsCarryTheirOwnWeapons(GameTestHelper helper) {
        List<Set<Troll.Weapon>> arms = List.of(Set.of(Troll.Weapon.TRUNK, Troll.Weapon.COLUMN_FOREST, Troll.Weapon.AXE, Troll.Weapon.HAMMER), Set.of(Troll.Weapon.COLUMN_FROST, Troll.Weapon.TRUNK_FROST, Troll.Weapon.AXE, Troll.Weapon.HAMMER),
                Set.of(Troll.Weapon.COLUMN, Troll.Weapon.AXE, Troll.Weapon.HAMMER));
        Troll troll = still(helper, "troll", 3.5, 3.5);
        List<String> wrong = new ArrayList<>();
        for (int breed = 0; breed < 3; breed++) {
            troll.setVariant(breed);
            Set<Troll.Weapon> got = new HashSet<>();
            for (int i = 0; i < 200; i++) {
                troll.arm();
                got.add(troll.weapon());
            }
            if (!got.equals(arms.get(breed))) wrong.add(breed + ": " + got);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.assertTrue(!natural("troll", helper, helper.absolutePos(new BlockPos(3, 1, 3))), "o troll nasceu na superfície");
        helper.succeed();
    }

    /** Os dois golpes ferem no meio da animação; o de lado joga a presa para onde ele está virado. Flecha não o fere. */
    @GameTest(environment = CALM, maxTicks = 1500)
    public void trollStrikes(GameTestHelper helper) {
        room(helper);
        sheltered(helper, () -> trollStrikesInTheShade(helper));
    }

    /** Espera a sombra do teto chegar ao chão da arena: antes disso ela ainda está a céu aberto. */
    private static void sheltered(GameTestHelper helper, Runnable then) {
        lit(helper, 0, then);
    }

    /** A luz do céu chega quando o jogo tem tempo, às vezes só depois de muitos tiques; espera por ela. */
    private static void lit(GameTestHelper helper, int light, Runnable then) {
        BlockPos middle = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getBrightness(net.minecraft.world.level.LightLayer.SKY, middle) == light, "a luz do céu não mudou")).thenExecute(then);
    }

    /**
     * Mantém vivos os pedaços do mapa em volta da arena: quem sai deles congelaria. Depois não se soltam, que as
     * arenas vizinhas estão neles e parariam no meio; o jogo solta todos no fim do lote.
     */
    private static void hold(GameTestHelper helper) {
        var center = net.minecraft.world.level.ChunkPos.containing(helper.absolutePos(new BlockPos(3, 1, 3)));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) helper.getLevel().setChunkForced(center.x() + x, center.z() + z, true);
    }

    private static void trollStrikesInTheShade(GameTestHelper helper) {
        Troll troll = puppet(helper, "troll", 3.0, 3.5);
        Mob bear = dummy(helper, 4.8, 3.5);
        face(troll, bear);
        troll.setTarget(bear);
        float whole = troll.getHealth();
        troll.hurtServer(helper.getLevel(), helper.getLevel().damageSources().arrow(new net.minecraft.world.entity.projectile.arrow.Arrow(EntityTypes.ARROW, helper.getLevel()), bear), 5.0F);
        helper.assertTrue(troll.getHealth() == whole, "a flecha o feriu");
        troll.animate(MowzAnim.TROLL_STRIKE_HORIZONTAL);
        double[] push = {0.0, 0.0};
        helper.onEachTick(() -> {
            if (bear.getDeltaMovement().horizontalDistance() > push[0]) {
                push[0] = bear.getDeltaMovement().horizontalDistance();
                push[1] = bear.getDeltaMovement().normalize().dot(troll.getForward());
            }
        });
        helper.runAfterDelay(9, () -> helper.assertTrue(bear.getHealth() == bear.getMaxHealth(), "bateu antes da hora"));
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(bear.getHealth() == bear.getMaxHealth() - 10.0F, "vida do urso: " + bear.getHealth() + state(troll, bear));
            helper.assertTrue(push[0] > 0.5 && push[1] > 0.8, "o empurrão: " + push[0] + " " + push[1]);
        });
        helper.runAfterDelay(25, () -> {
            bear.damageCooldownTime = 0;
            bear.setHealth(bear.getMaxHealth());
            troll.animate(MowzAnim.TROLL_STRIKE_VERTICAL);
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(bear.getHealth() < bear.getMaxHealth(), "o golpe de cima não feriu");
            helper.succeed();
        });
    }

    /** Morto, ou larga a arma gasta ou os pedaços dela. */
    @GameTest(environment = CALM, maxTicks = 60)
    public void trollLeavesItsWeapon(GameTestHelper helper) {
        room(helper);
        Player killer = player(helper, 2, 2);
        for (int i = 0; i < 40; i++) {
            Troll troll = still(helper, "troll", 4, 4);
            troll.setVariant(Troll.MOUNTAIN);
            troll.setWeapon(Troll.Weapon.AXE);
            kill(helper, troll, killer);
        }
        helper.runAfterDelay(30, () -> {
            List<Item> got = onGround(helper);
            helper.assertTrue(got.contains(own("troll_weapon_axe")) && got.contains(Items.STICK) && got.contains(Items.COBBLESTONE), "no chão: " + got);
            helper.succeed();
        });
    }

    /** De dia, a céu aberto, vira pedra sem saque; a picareta desfaz a estátua, e com toque suave ela sai inteira e volta ao chão. */
    @GameTest(environment = SKY, maxTicks = 1500, skyAccess = true)
    public void trollTurnsToStoneInDaylight(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.BEDROCK);
        lit(helper, 15, () -> trollMeetsTheSun(helper));
    }

    private static void trollMeetsTheSun(GameTestHelper helper) {
        Troll troll = born(helper, "troll", 3.5, 3.5);
        troll.setVariant(Troll.FROST);
        troll.setWeapon(Troll.Weapon.HAMMER);
        Player miner = player(helper, 5, 5);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(troll.isRemoved(), "o troll não virou pedra")).thenExecute(() -> {
            List<StoneStatue> statues = near(helper, StoneStatue.class);
            helper.assertTrue(statues.size() == 1 && onGround(helper).isEmpty(), "estátuas: " + statues + ", no chão: " + onGround(helper));
            StoneStatue statue = statues.getFirst();
            helper.assertTrue(statue.captive() instanceof Troll inside && inside.getVariant() == Troll.FROST && inside.weapon() == Troll.Weapon.HAMMER, "dentro: " + statue.captive());
            helper.assertTrue(Math.abs(statue.getBbHeight() - troll.getBbHeight()) < 0.01F, "altura " + statue.getBbHeight());
            miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            for (int i = 0; i < 20; i++) statue.skipAttackInteraction(miner);
            helper.assertTrue(statue.cracks() == 0, "o graveto a rachou");
            miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            for (int i = 0; i < 9; i++) statue.skipAttackInteraction(miner);
            helper.assertTrue(statue.cracks() == 9 && !statue.isRemoved(), "rachaduras: " + statue.cracks());
            ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
            silk.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
            miner.setItemInHand(InteractionHand.MAIN_HAND, silk);
            statue.skipAttackInteraction(miner);
            List<ItemEntity> back = near(helper, ItemEntity.class);
            helper.assertTrue(statue.isRemoved() && back.size() == 1 && back.getFirst().getItem().is(BeastItems.STONE_STATUE), "não saiu inteira: " + back);
            ItemStack item = back.getFirst().getItem().copy();
            BlockPos floor = helper.absolutePos(new BlockPos(2, 0, 2));
            item.useOn(new net.minecraft.world.item.context.UseOnContext(helper.getLevel(), miner, InteractionHand.MAIN_HAND, item, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(floor).add(0.0, 0.5, 0.0), Direction.UP, floor, false)) {});
            StoneStatue again = near(helper, StoneStatue.class).getFirst();
            helper.assertTrue(item.isEmpty() && again.captive() instanceof Troll, "não voltou ao chão: " + again.captive());
            miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            for (int i = 0; i < 10; i++) again.skipAttackInteraction(miner);
            helper.assertTrue(again.isRemoved() && onGround(helper).contains(Items.COBBLESTONE), "não virou pedregulho");
        }).thenSucceed();
    }

    /** As criaturas vazias também dão estátua: todas as espécies cabem numa, e voltam dela. */
    @GameTest(environment = CALM)
    public void everyCreatureFitsInAStatue(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Kind kind : Kind.all()) {
            if (!(kind.type().create(helper.getLevel(), EntitySpawnReason.COMMAND) instanceof LivingEntity body)) continue;
            body.setPos(helper.absoluteVec(new Vec3(3.5, 1.0, 3.5)));
            Entity inside = StoneStatue.of(body).captive();
            if (inside == null || inside.getType() != body.getType()) wrong.add(kind.id);
        }
        helper.assertTrue(wrong.isEmpty(), "não couberam: " + wrong);
        helper.succeed();
    }

    // ---------------------------------------------------------------- o fantasma

    /** De noite procura o jogador através da parede e o fere; flecha o atravessa. */
    @GameTest(environment = NIGHT, maxTicks = 900)
    public void ghostGoesThroughWallsToHit(GameTestHelper helper) {
        room(helper);
        hold(helper);
        for (int y = 1; y < 7; y++) for (int z = 1; z < 7; z++) helper.setBlock(new BlockPos(4, y, z), Blocks.STONE);
        Ghost ghost = born(helper, "graveyard_ghost", 2.5, 3.5);
        helper.assertTrue(!ghost.canBeHitByProjectile(), "a flecha o acerta");
        ServerPlayer player = guest(helper, 6, 3.5);
        helper.onEachTick(() -> {
            if (ghost.getTarget() == null) ghost.setTarget(player);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.getHealth() < player.getMaxHealth(), "não o feriu; está em " + ghost.position().subtract(player.position()))).thenExecute(() -> {
            leave(player);
            ghost.discard();
        }).thenSucceed();
    }

    /** De dia, a céu aberto, para, cala e some aos poucos; o do baú não. */
    @GameTest(environment = SKY, maxTicks = 1500, skyAccess = true)
    public void ghostFadesInDaylight(GameTestHelper helper) {
        lit(helper, 15, () -> ghostMeetsTheSun(helper));
    }

    private static void ghostMeetsTheSun(GameTestHelper helper) {
        Ghost ghost = born(helper, "graveyard_ghost", 2.5, 3.5);
        Ghost kept = Ghost.haunt(helper.getLevel(), helper.absoluteVec(new Vec3(5.5, 1.0, 5.5)), 0.0F, 4, true);
        helper.runAfterDelay(20, () -> helper.assertTrue(ghost.isDaytime() && ghost.isNoAi() && !ghost.isInvisible() && kept != null && !kept.isDaytime(), "de dia: " + ghost.isDaytime() + " " + ghost.isInvisible()));
        helper.runAfterDelay(130, () -> {
            helper.assertTrue(ghost.isInvisible() && !kept.isInvisible(), "não sumiu: " + ghost.isInvisible() + " " + kept.isInvisible());
            ghost.discard();
            kept.discard();
            helper.succeed();
        });
    }

    /** Quem abre o baú amaldiçoado solta um fantasma, que guarda o tesouro da masmorra; a terra do cemitério solta outros à noite. */
    @GameTest(environment = NIGHT, maxTicks = 900)
    public void graveyardBlocksReleaseGhosts(GameTestHelper helper) {
        room(helper);
        hold(helper);
        ServerPlayer player = guest(helper, 5, 5);
        BlockPos chest = new BlockPos(2, 1, 2), soil = new BlockPos(3, 0, 5);
        helper.setBlock(chest, GraveyardBlocks.GHOST_CHEST);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(chest)) instanceof GraveyardBlocks.HauntedChest, "sem baú");
        player.openMenu(((GraveyardBlocks.HauntedChest) helper.getLevel().getBlockEntity(helper.absolutePos(chest))));
        List<Ghost> out = near(helper, Ghost.class);
        helper.assertTrue(out.size() == 1 && out.getFirst().isFromChest() && out.getFirst().getTarget() == player, "do baú: " + out);
        Ghost ghost = out.getFirst();
        player.closeContainer();
        kill(helper, ghost, player);
        // o golpe o empurra pela parede, para um pedaço do mapa que pode ainda não ter carregado
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ghost.isRemoved(), "não morreu: vida " + ghost.getHealth() + ", " + ghost.deathTime + " de morte, " + ghost.tickCount + " ticks, em " + ghost.position())).thenExecute(() -> {
            near(helper, ItemEntity.class).forEach(Entity::discard);
            helper.setBlock(soil, GraveyardBlocks.GRAVEYARD_SOIL);
            BlockPos at = helper.absolutePos(soil);
            for (int i = 0; i < 200 && near(helper, Ghost.class).isEmpty(); i++) helper.getLevel().getBlockState(at).randomTick(helper.getLevel(), at, helper.getLevel().getRandom());
            List<Ghost> risen = near(helper, Ghost.class);
            helper.assertTrue(risen.size() == 1 && !risen.getFirst().isFromChest(), "da terra: " + risen);
            use(risen.getFirst(), player, new ItemStack(Items.PAPER));
            helper.assertTrue(risen.getFirst().isShoppingList(), "o papel não virou lista");
            risen.forEach(Entity::discard);
            leave(player);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- a pixie

    /** Leva uma pilha da mochila de quem passa perto, pragueja e foge; o golpe a faz largar tudo. */
    @GameTest(environment = GUEST, maxTicks = 900)
    public void pixieStealsFromThePack(GameTestHelper helper) {
        room(helper);
        Pixie pixie = born(helper, "pixie", 2.5, 2.5);
        pixie.setVariant(2);
        ServerPlayer player = guest(helper, 5.5, 5.5);
        player.getInventory().setItem(20, new ItemStack(Items.GOLD_INGOT, 7));
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(pixie.getMainHandItem().is(Items.GOLD_INGOT), "não furtou: " + pixie.getMainHandItem() + state(pixie, player))).thenExecute(() -> {
            helper.assertTrue(pixie.getMainHandItem().getCount() == 7 && player.getInventory().getItem(20).isEmpty() && player.getInventory().getItem(0).getCount() == 3, "a mochila: " + player.getInventory().getItem(20));
            helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "sem praga: " + player.getActiveEffects());
            for (int i = 0; i < 200 && !pixie.getMainHandItem().isEmpty(); i++) {
                pixie.damageCooldownTime = 0;
                pixie.setHealth(pixie.getMaxHealth());
                pixie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 0.5F);
            }
            helper.assertTrue(onGround(helper).equals(List.of(Items.GOLD_INGOT)), "no chão: " + onGround(helper));
            leave(player);
        }).thenSucceed();
    }

    /** O bolo largado a amansa; de perto, ela dá um bom efeito ao dono, e o açúcar a cura. */
    @GameTest(environment = GUEST, maxTicks = 700)
    public void pixieIsTamedWithCake(GameTestHelper helper) {
        room(helper);
        Pixie pixie = born(helper, "pixie", 2.5, 2.5);
        pixie.setVariant(0);
        ServerPlayer player = guest(helper, 5.5, 5.5);
        ItemEntity cake = new ItemEntity(helper.getLevel(), pixie.getX() + 2.0, pixie.getY(), pixie.getZ(), new ItemStack(Items.CAKE));
        cake.setThrower(player);
        helper.getLevel().addFreshEntity(cake);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(pixie.isOwnedBy(player), "não amansou")).thenExecute(() -> {
            helper.assertTrue(pixie.isOrderedToSit(), "não sentou");
            pixie.setHealth(2.0F);
            use(pixie, player, new ItemStack(Items.SUGAR));
            helper.assertTrue(pixie.getHealth() == 7.0F, "vida " + pixie.getHealth());
            use(pixie, player, ItemStack.EMPTY);
            helper.assertTrue(!pixie.isOrderedToSit(), "não levantou");
        }).thenWaitUntil(() -> helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.STRENGTH), "sem presente: " + player.getActiveEffects())).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** Presa no jarro, brilha e rende pó uma vez por dia; quebrado o jarro, ela sai e o vidro fica. */
    @GameTest(environment = CALM, maxTicks = 80)
    public void pixieLivesInAJar(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 5, 5);
        Pixie pixie = still(helper, "pixie", 2.5, 2.5);
        pixie.setVariant(3);
        use(pixie, player, new ItemStack(PixieBlocks.EMPTY_JAR));
        helper.assertTrue(pixie.isRemoved() && onGround(helper).equals(List.of(PixieBlocks.JARS.get(3).asItem())), "no chão: " + onGround(helper));
        near(helper, ItemEntity.class).forEach(Entity::discard);
        BlockPos pos = new BlockPos(3, 1, 3), at = helper.absolutePos(pos);
        helper.setBlock(pos, PixieBlocks.JARS.get(3));
        PixieKeeper keeper = (PixieKeeper) helper.getLevel().getBlockEntity(at);
        helper.assertTrue(keeper.pixie() == 3 && helper.getLevel().getBlockState(at).getLightEmission() == 10, "o jarro: " + keeper.pixie());
        set(keeper, "age", PixieKeeper.DUST_TIME - 5);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(keeper.hasDust(), "sem pó");
            helper.useBlock(pos, player);
            helper.assertTrue(!keeper.hasDust() && onGround(helper).equals(List.of(own("pixie_dust"))), "o pó: " + onGround(helper));
            near(helper, ItemEntity.class).forEach(Entity::discard);
            helper.getLevel().destroyBlock(at, true);
            List<Pixie> out = near(helper, Pixie.class);
            helper.assertTrue(out.size() == 1 && out.getFirst().color() == 3 && onGround(helper).equals(List.of(PixieBlocks.EMPTY_JAR.asItem())), "quebrado: " + out + " " + onGround(helper));
            helper.succeed();
        });
    }

    /** Entra na casa vazia com o que carrega, e mais tarde sai do mesmo jeito. */
    @GameTest(environment = CALM, maxTicks = 2400)
    public void pixieGoesHomeAndComesOut(GameTestHelper helper) {
        room(helper);
        BlockPos pos = new BlockPos(4, 1, 4), at = helper.absolutePos(pos);
        helper.setBlock(pos, PixieBlocks.HOUSES.get(2));
        Pixie pixie = born(helper, "pixie", 2.5, 2.5);
        pixie.setVariant(4);
        pixie.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 2));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(pixie.isRemoved() && helper.getLevel().getBlockEntity(at) instanceof PixieKeeper keeper && keeper.pixie() == 4, "não entrou")).thenWaitUntil(() -> {
            List<Pixie> out = near(helper, Pixie.class);
            helper.assertTrue(out.size() == 1 && out.getFirst().color() == 4 && out.getFirst().getMainHandItem().getCount() == 2, "não saiu: " + out);
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- a cocatriz

    /** Encara quem a encara: decompõe, enfraquece e, com mil ticks de olhar, se dá por vencida. */
    @GameTest(environment = GUEST, maxTicks = 700)
    public void cockatriceStaresDownItsPrey(GameTestHelper helper) {
        room(helper);
        Cockatrice bird = born(helper, "cockatrice", 1.5, 3.5);
        ((net.mysticalcreatures.mixin.MobAccessor) bird).mysticalcreatures$goalSelector().removeAllGoals(goal -> true);
        tranquil(bird);
        ServerPlayer player = guest(helper, 6.3, 3.5);
        set(bird, "taming", Cockatrice.TAMING - 20);
        helper.onEachTick(() -> {
            if (player.isRemoved()) return;
            face(player, bird);
            player.setXRot(0.0F);
            face(bird, player);
            player.setHealth(player.getMaxHealth());
            if (!bird.isTame()) bird.setTarget(player);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bird.isStaring() && player.hasEffect(net.minecraft.world.effect.MobEffects.WITHER), "não encara: " + bird.isStaring())).thenExecute(() -> {
            helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "sem fraqueza");
        }).thenWaitUntil(() -> helper.assertTrue(bird.isOwnedBy(player), "não amansou: " + bird.taming())).thenExecute(() -> leave(player)).thenSucceed();
    }

    /** Quem está vendado não é pego pelo olhar: ela tem de ir às bicadas. */
    @GameTest(environment = CALM, maxTicks = 120)
    public void blindfoldStopsTheStare(GameTestHelper helper) {
        room(helper);
        Cockatrice bird = puppet(helper, "cockatrice", 1.5, 3.5);
        Mob bear = dummy(helper, 6.0, 3.5);
        face(bird, bear);
        face(bear, bird);
        helper.assertTrue(Gaze.meets(bird, bear, 0.6) && Gaze.meets(bear, bird, 0.6), "não se veem");
        face(bear, dummy(helper, 6.0, 6.0));
        helper.assertTrue(!Gaze.meets(bear, bird, 0.6), "vê de lado");
        LivingEntity zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(3.5, 1.0, 5.5));
        ((Mob) zombie).setNoAi(true);
        helper.assertTrue(!Gaze.isBlind(zombie), "cego sem venda");
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BeastItems.BLINDFOLD));
        helper.assertTrue(Gaze.isBlind(zombie), "a venda não cega");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(zombie.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS), "quem a usa enxerga");
            helper.succeed();
        });
    }

    /** As bicadas ferem na hora certa. */
    @GameTest(environment = CALM, maxTicks = 80)
    public void cockatricePecks(GameTestHelper helper) {
        room(helper);
        Cockatrice bird = puppet(helper, "cockatrice", 2.5, 3.5);
        Mob bear = dummy(helper, 4.0, 3.5);
        bird.setTarget(bear);
        face(bird, bear);
        bird.animate(MowzAnim.COCKATRICE_BITE);
        helper.runAfterDelay(6, () -> helper.assertTrue(bear.getHealth() == bear.getMaxHealth(), "bicou antes da hora"));
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(bear.getHealth() == bear.getMaxHealth() - 5.0F, "a bicada: " + bear.getHealth() + state(bird, bear));
            bear.damageCooldownTime = 0;
            bear.setHealth(bear.getMaxHealth());
        });
        helper.runAfterDelay(20, () -> bird.animate(MowzAnim.COCKATRICE_JUMPAT));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(bear.getHealth() < bear.getMaxHealth(), "o salto não feriu");
            helper.succeed();
        });
    }

    /** A mansa obedece a quatro ordens, come sementes e se deixa marcar um lar. */
    @GameTest(environment = CALM)
    public void cockatriceObeys(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 5, 5);
        Cockatrice bird = still(helper, "cockatrice", 3.5, 3.5);
        bird.tame(owner);
        List<Integer> modes = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            use(bird, owner, ItemStack.EMPTY);
            modes.add(bird.petMode());
        }
        helper.assertTrue(modes.equals(List.of(1, 2, 3, 0)), "ordens " + modes);
        bird.setHealth(10.0F);
        use(bird, owner, new ItemStack(Items.WHEAT_SEEDS));
        helper.assertTrue(bird.getHealth() == 18.0F, "vida " + bird.getHealth());
        owner.setShiftKeyDown(true);
        use(bird, owner, ItemStack.EMPTY);
        helper.assertTrue(bird.home() != null, "sem lar");
        helper.succeed();
    }

    /** O ovo podre às vezes choca uma cocatriz mansa de quem o jogou; e a galinha às vezes bota um. */
    @GameTest(environment = CALM)
    public void rottenEggsHatchCockatrices(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 5, 5);
        ThrownEgg egg = new ThrownEgg(helper.getLevel(), player, new ItemStack(BeastItems.ROTTEN_EGG));
        egg.setPos(helper.absoluteVec(new Vec3(3.5, 1.5, 3.5)));
        int thrown = 0;
        for (; thrown < 400 && near(helper, Cockatrice.class).isEmpty(); thrown++) ((BeastItems.Egg) BeastItems.ROTTEN_EGG).hatch(helper.getLevel(), egg);
        List<Cockatrice> chicks = near(helper, Cockatrice.class);
        helper.assertTrue(!chicks.isEmpty() && chicks.stream().allMatch(chick -> chick.isBaby() && chick.isOwnedBy(player)), "de " + thrown + " ovos: " + chicks);
        chicks.forEach(Entity::discard);
        Mob hen = helper.spawn(EntityTypes.CHICKEN, new Vec3(3.5, 1.0, 3.5));
        hen.setNoAi(true);
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, hen).withParameter(LootContextParams.ORIGIN, hen.position()).create(LootContextParamSets.GIFT);
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.CHICKEN_LAY);
        int rotten = 0;
        for (int i = 0; i < 3100; i++) rotten += (int) table.getRandomItems(params).stream().filter(stack -> stack.is(BeastItems.ROTTEN_EGG)).count();
        helper.assertTrue(rotten > 50 && rotten < 170, "de 3100 botadas, podres: " + rotten);
        helper.succeed();
    }

    /** Quem mexe com uma galinha arranja briga com as cocatrizes de perto; também com as das arenas vizinhas, e por isso ela roda só. */
    @GameTest(environment = COOP)
    public void cockatricesDefendChickens(GameTestHelper helper) {
        room(helper);
        Cockatrice bird = puppet(helper, "cockatrice", 2.0, 2.0);
        Mob hen = helper.spawn(EntityTypes.CHICKEN, new Vec3(4.0, 1.0, 4.0)), fox = helper.spawn(EntityTypes.FOX, new Vec3(6.0, 1.0, 6.0));
        hen.setNoAi(true);
        fox.setNoAi(true);
        fox.setTarget(hen);
        helper.assertTrue(bird.getTarget() == fox, "alvo: " + bird.getTarget());
        bird.setTarget(null);
        hen.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(fox), 1.0F);
        helper.assertTrue(bird.getTarget() == fox, "alvo depois da mordida: " + bird.getTarget());
        bird.setTarget(hen);
        helper.assertTrue(bird.isAlliedTo(hen), "não é amiga das galinhas");
        helper.succeed();
    }

    // ---------------------------------------------------------------- itens

    /** O golpe da arma do troll só sai inteiro, e a estátua de um jogador guarda o rosto dele. */
    @GameTest(environment = CALM)
    public void beastItemsBehave(GameTestHelper helper) {
        room(helper);
        List<String> wrong = new ArrayList<>();
        for (Troll.Weapon weapon : Troll.Weapon.values()) {
            ItemStack stack = new ItemStack(BeastItems.TROLL_WEAPONS.get(weapon));
            if (stack.getMaxDamage() != 300 || stack.getOrDefault(DataComponents.MINIMUM_ATTACK_CHARGE, 0.0F) < 0.9F || stack.get(DataComponents.LORE) == null || !stack.isValidRepairItem(new ItemStack(Items.STONE))) wrong.add(weapon.id);
        }
        Player player = player(helper, 5, 5);
        StoneStatue statue = Stone.turn(helper.getLevel(), player);
        if (statue.captive() == null || statue.captive().getType() != EntityTypes.MANNEQUIN || player.isRemoved()) wrong.add("a estátua do jogador: " + statue.captive());
        Mob warden = helper.spawn(EntityTypes.WARDEN, new Vec3(3.0, 1.0, 3.0));
        warden.setNoAi(true);
        if (Stone.canTurn(warden) || !Stone.canTurn(dummy(helper, 2.0, 5.0))) wrong.add("quem vira pedra");
        ItemStack dust = new ItemStack(own("pixie_dust"));
        dust.finishUsingItem(helper.getLevel(), player);
        if (!player.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION) || !player.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)) wrong.add("o pó: " + player.getActiveEffects());
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void beastRecipesExist(GameTestHelper helper) {
        List<String> all = new ArrayList<>(List.of("blindfold", "earplugs", "pixie_jar_empty", "ghost_chest", "graveyard_soil", "bone_meal_from_troll_tusk"));
        all.removeIf(id -> helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MysticalCreatures.id(id))).isPresent());
        helper.assertTrue(all.isEmpty(), "faltam as receitas " + all);
        helper.succeed();
    }

    private static boolean natural(String id, GameTestHelper helper, BlockPos pos) {
        Kind kind = Kind.byId(id);
        return MowzieCreature.mayBeBorn(kind, kind.type(), helper.getLevel(), pos);
    }

    /** Sem ninguém para caçar. */
    private static void tranquil(Creature mob) {
        ((net.mysticalcreatures.mixin.MobAccessor) mob).mysticalcreatures$targetSelector().removeAllGoals(goal -> true);
    }

    // ---------------------------------------------------------------- a górgona

    /** Quem cruza o olhar com ela vira pedra depois do susto, sem saque nenhum. */
    @GameTest(environment = CALM, maxTicks = 120)
    public void gorgonTurnsWhoMeetsHerEyes(GameTestHelper helper) {
        room(helper);
        Gorgon gorgon = puppet(helper, "gorgon", 2.0, 3.5);
        Mob bear = dummy(helper, 5.5, 3.5);
        face(gorgon, bear);
        face(bear, gorgon);
        gorgon.setTarget(bear);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bear.isRemoved(), "o urso não virou pedra" + state(gorgon, bear))).thenExecute(() -> {
            List<StoneStatue> statues = near(helper, StoneStatue.class);
            helper.assertTrue(statues.size() == 1 && statues.getFirst().captive().getType() == EntityTypes.POLAR_BEAR && onGround(helper).isEmpty(), "estátuas: " + statues + ", no chão: " + onGround(helper));
            helper.assertTrue(gorgon.anim() == MowzAnim.GORGON_SCARE && gorgon.getTarget() == null, "depois:" + state(gorgon, bear));
            statues.forEach(Entity::discard);
        }).thenSucceed();
    }

    /** Quem está cego ou de costas não vira pedra; com o cego ela luta de perto, e envenena. */
    @GameTest(environment = CALM, maxTicks = 120)
    public void gorgonBitesTheBlind(GameTestHelper helper) {
        room(helper);
        Gorgon gorgon = puppet(helper, "gorgon", 2.0, 3.5);
        Mob bear = dummy(helper, 4.0, 3.5);
        face(gorgon, bear);
        face(bear, gorgon);
        bear.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 400));
        gorgon.setTarget(bear);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(!bear.isRemoved() && gorgon.anim() != MowzAnim.GORGON_SCARE, "o cego a viu" + state(gorgon, bear));
            gorgon.doHurtTarget(helper.getLevel(), bear);
            var poison = bear.getEffect(net.minecraft.world.effect.MobEffects.POISON);
            helper.assertTrue(gorgon.anim() == MowzAnim.GORGON_HIT && bear.getHealth() == bear.getMaxHealth() - 3.0F && poison != null && poison.getAmplifier() == 2, "vida " + bear.getHealth() + ", veneno " + poison);
            bear.removeAllEffects();
            bear.setYRot(bear.getYRot() + 180.0F);
            bear.yHeadRot = bear.yBodyRot = bear.getYRot();
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(!bear.isRemoved(), "de costas também virou");
            helper.succeed();
        });
    }

    /** O jogador morre dela e deixa a própria estátua. */
    @GameTest(environment = GUEST, maxTicks = 400)
    public void gorgonLeavesAStatueOfThePlayer(GameTestHelper helper) {
        room(helper);
        Gorgon gorgon = puppet(helper, "gorgon", 2.0, 3.5);
        ServerPlayer player = guest(helper, 5.5, 3.5);
        face(gorgon, player);
        helper.onEachTick(() -> {
            if (player.isRemoved() || !player.isAlive()) return;
            face(player, gorgon);
            player.setXRot(0.0F);
            if (player.tickCount > 70) gorgon.setTarget(player);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(player.isDeadOrDying(), "não morreu" + state(gorgon, player))).thenExecute(() -> {
            List<StoneStatue> statues = near(helper, StoneStatue.class);
            helper.assertTrue(statues.size() == 1 && statues.getFirst().captive().getType() == EntityTypes.MANNEQUIN, "estátuas: " + statues);
            helper.assertTrue(player.getLastDamageSource() != null && player.getLastDamageSource().getMsgId().equals("mysticalcreatures.gorgon") && player.getLastDamageSource().getEntity() == gorgon, "de quê: " + player.getLastDamageSource());
            statues.forEach(Entity::discard);
            leave(player);
        }).thenSucceed();
    }

    /** A cabeça cai na hora e o corpo leva dez segundos; na mão, petrifica quem está na mira, uma vez só. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void gorgonHeadFallsAndServes(GameTestHelper helper) {
        room(helper);
        hold(helper);
        Player player = player(helper, 2.0, 6.0);
        Gorgon gorgon = still(helper, "gorgon", 2.0, 2.0);
        kill(helper, gorgon, player);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(onGround(helper).equals(List.of(BeastItems.GORGON_HEAD)) && !gorgon.isRemoved(), "no chão: " + onGround(helper));
            helper.assertTrue(Math.abs(gorgon.lean(Lean.DEAD) - 10.0F) < 2.0F, "desaba: " + gorgon.lean(Lean.DEAD));
            ItemStack head = near(helper, ItemEntity.class).getFirst().getItem().copy();
            near(helper, ItemEntity.class).forEach(Entity::discard);
            player.setItemInHand(InteractionHand.MAIN_HAND, head);
            player.setYRot(180.0F);
            head.releaseUsing(helper.getLevel(), player, 100);
            helper.assertTrue(head.getCount() == 1 && near(helper, StoneStatue.class).isEmpty(), "gastou à toa");
            Mob bear = dummy(helper, 5.5, 6.0);
            face(player, bear);
            player.setXRot(10.0F);
            helper.assertTrue(head.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && player.isUsingItem(), "não ergueu");
            head.releaseUsing(helper.getLevel(), player, 100);
            helper.assertTrue(head.isEmpty() && bear.isRemoved() && near(helper, StoneStatue.class).size() == 1, "o urso continua: " + bear.isRemoved());
            near(helper, StoneStatue.class).forEach(Entity::discard);
        });
        helper.runAfterDelay(190, () -> helper.assertTrue(!gorgon.isRemoved() && gorgon.lean(Lean.DEAD) == 20.0F, "sumiu cedo: " + gorgon.deathTime));
        helper.runAfterDelay(215, () -> {
            helper.assertTrue(gorgon.isRemoved() && onGround(helper).isEmpty(), "ficou: " + gorgon.deathTime + ", no chão: " + onGround(helper));
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- a sereia

    /** No seco e sem inimigo, canta e puxa quem a ouve; quem usa tampões não escuta. Quando a presa chega, ela ataca. */
    @GameTest(environment = SONG, maxTicks = 1200)
    public void sirenLuresWhoHearsHer(GameTestHelper helper) {
        room(helper);
        Siren siren = puppet(helper, "siren", 1.8, 1.8);
        Mob heard = helper.spawn(EntityTypes.VILLAGER, new Vec3(6.3, 1, 6.3)), deaf = helper.spawn(EntityTypes.VILLAGER, new Vec3(6.3, 1, 1.8));
        heard.removeFreeWill();
        deaf.removeFreeWill();
        deaf.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(BeastItems.EARPLUGS));
        helper.onEachTick(() -> {
            if (Siren.charmer(deaf) != null) throw new net.minecraft.gametest.framework.GameTestAssertException(net.minecraft.network.chat.Component.literal("o de tampões ouviu"), (int) helper.getTick());
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(Siren.charmer(heard) == siren && siren.isHeard(), "não enfeitiçou" + state(siren, heard)))
                .thenWaitUntil(() -> helper.assertTrue(siren.getTarget() == heard && siren.isAggressive() && !siren.isSinging() && Siren.charmer(heard) == null, "não chegou" + state(siren, heard))).thenSucceed();
    }

    /** As duas mordidas ferem no quinto tique, e a segunda puxa; quem fere uma tem todas em cima. */
    @GameTest(environment = SONG, maxTicks = 100)
    public void sirensFightTogether(GameTestHelper helper) {
        room(helper);
        Siren one = puppet(helper, "siren", 2.0, 2.0), other = puppet(helper, "siren", 2.0, 5.5);
        Mob bear = dummy(helper, 4.2, 2.0);
        face(one, bear);
        one.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(bear), 1.0F);
        helper.assertTrue(other.getTarget() == bear && other.isAggressive() && one.isAggressive() && !other.isSinging(), "a outra nem ligou: " + other.getTarget());
        one.setTarget(bear);
        one.animate(MowzAnim.SIREN_BITE);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(bear.getHealth() == bear.getMaxHealth() - 6.0F, "a mordida: " + bear.getHealth() + state(one, bear));
            bear.setDeltaMovement(Vec3.ZERO);
            bear.damageCooldownTime = 0;
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(one.idle(), "não acabou" + state(one, bear));
            one.animate(MowzAnim.SIREN_PULL);
        });
        helper.runAfterDelay(33, () -> {
            helper.assertTrue(bear.getHealth() == bear.getMaxHealth() - 12.0F && bear.getDeltaMovement().x < 0.0, "o puxão: " + bear.getHealth() + state(one, bear));
            helper.succeed();
        });
    }

    /** Quer cantar, mas está na água: nada até a margem, sobe e canta. */
    @GameTest(environment = SONG, maxTicks = 1500)
    public void sirenClimbsAshoreToSing(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(x, y, z), x <= 4 ? Blocks.WATER : Blocks.STONE);
        Siren siren = born(helper, "siren", 2.5, 3.5);
        boolean[] swam = {false};
        helper.onEachTick(() -> swam[0] |= siren.isInWater() && siren.lean(Lean.SWIM) > 5.0F);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(swam[0] && siren.isHeard() && siren.onGround() && siren.lean(Lean.SING) > 10.0F,
                "não canta: nadou " + swam[0] + ", molhada " + siren.isInWater() + ", em " + helper.relativeVec(siren.position()) + ", rumo " + siren.getNavigation().getTargetPos())).thenSucceed();
    }

    /** Sem vontade de cantar, volta para a água. */
    @GameTest(environment = SONG, maxTicks = 1500)
    public void sirenReturnsToTheWater(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(x, y, z), x <= 4 ? Blocks.WATER : Blocks.STONE);
        Siren siren = born(helper, "siren", 6.0, 3.5);
        siren.setPos(helper.absoluteVec(new Vec3(5.9, 4.0, 3.5)));
        set(siren, "rest", 2000);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(siren.isInWater() && !siren.isSinging() && siren.lean(Lean.SWIM) > 5.0F, "continua no seco: em " + helper.relativeVec(siren.position()))).thenSucceed();
    }

    // ---------------------------------------------------------------- a ave estinfália

    /** O bando tem um líder só, ataca quem ele ataca e teme quem matou uma delas. */
    @GameTest(environment = FLOCK, maxTicks = 120)
    public void birdsFlockTogether(GameTestHelper helper) {
        room(helper);
        List<StymphalianBird> birds = new ArrayList<>();
        for (double[] at : new double[][] {{2, 2}, {5.5, 2}, {2, 5.5}, {5.5, 5.5}}) birds.add(puppet(helper, "stymphalian_bird", at[0], at[1]));
        Player killer = player(helper, 3.5, 3.5);
        helper.runAfterDelay(5, () -> {
            StymphalianBird leader = birds.getFirst().flock().leader();
            helper.assertTrue(birds.stream().allMatch(bird -> bird.flock() == birds.getFirst().flock()) && leader.flock().size() == 4, "bandos: " + birds.stream().map(StymphalianBird::flock).distinct().count());
            Mob bear = dummy(helper, 3.5, 3.5);
            leader.setTarget(bear);
            helper.assertTrue(birds.stream().allMatch(bird -> bird.getTarget() == bear), "alvos: " + birds.stream().map(Mob::getTarget).toList());
            bear.discard();
            kill(helper, leader, killer);
            helper.assertTrue(birds.stream().allMatch(bird -> bird.fears(killer)), "não temem");
        });
        helper.runAfterDelay(10, () -> {
            List<StymphalianBird> left = birds.stream().filter(LivingEntity::isAlive).toList();
            helper.assertTrue(left.size() == 3 && left.contains(left.getFirst().flock().leader()) && left.getFirst().flock().size() == 3, "sem líder: " + left.size());
            left.getFirst().setTarget(killer);
            helper.assertTrue(left.getFirst().getTarget() == null, "atacou quem teme");
            helper.assertTrue(reloaded(helper, left.getFirst()).fears(killer), "esqueceu");
            helper.succeed();
        });
    }

    /** De longe, levanta voo e atira quatro penas por vez, e elas somem depois. */
    @GameTest(environment = CALM, maxTicks = 700)
    public void birdShootsItsFeathers(GameTestHelper helper) {
        room(helper);
        StymphalianBird bird = puppet(helper, "stymphalian_bird", 1.8, 3.5);
        Mob bear = dummy(helper, 6.0, 3.5);
        face(bird, bear);
        bird.setTarget(bear);
        int[] most = {0};
        helper.onEachTick(() -> most[0] = Math.max(most[0], near(helper, StymphalianFeather.class).size()));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(most[0] >= 4 && bear.getHealth() < bear.getMaxHealth(), "penas " + most[0] + state(bird, bear))).thenExecute(bird::discard)
                .thenWaitUntil(() -> helper.assertTrue(near(helper, StymphalianFeather.class).isEmpty(), "penas que não somem")).thenSucceed();
    }

    /** De perto, bica no sétimo tique. */
    @GameTest(environment = CALM, maxTicks = 40)
    public void birdPecks(GameTestHelper helper) {
        room(helper);
        StymphalianBird bird = puppet(helper, "stymphalian_bird", 3.0, 3.5);
        Mob villager = helper.spawn(EntityTypes.VILLAGER, new Vec3(4.1, 1, 3.5));
        villager.setNoAi(true);
        face(bird, villager);
        bird.setTarget(villager);
        bird.animate(MowzAnim.STYMPHALIAN_PECK);
        helper.runAfterDelay(5, () -> helper.assertTrue(villager.getHealth() == villager.getMaxHealth(), "bicou cedo"));
        helper.runAfterDelay(9, () -> {
            helper.assertTrue(villager.getHealth() == villager.getMaxHealth() - 6.0F, "vida " + villager.getHealth() + state(bird, villager));
            helper.succeed();
        });
    }

    /** A céu aberto, ganha altura e segue em frente, sem se machucar na volta. */
    @GameTest(environment = SKY, maxTicks = 300, skyAccess = true)
    public void birdFlies(GameTestHelper helper) {
        hold(helper);
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.BEDROCK);
        StymphalianBird bird = puppet(helper, "stymphalian_bird", 3.5, 3.5);
        Vec3 from = bird.position();
        helper.runAfterDelay(5, () -> call(bird, "takeOff"));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bird.isFlying() && bird.getY() > from.y + 5.0 && bird.position().subtract(from).horizontalDistance() > 5.0 && bird.lean(Lean.FLY) == 20.0F,
                "voa " + bird.isFlying() + ", em " + bird.position().subtract(from) + ", asas " + bird.lean(Lean.FLY))).thenExecute(bird::discard).thenSucceed();
    }
}
