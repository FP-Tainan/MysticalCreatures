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
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.*;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.IceItems;

/** As criaturas do Ice and Fire (fatias 21 a 23): números, montaria, voo, itens e covis. */
public class IceGameTest {
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest", SKY = "mysticalcreatures:ice_sky";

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

    // ---------------------------------------------------------------- números

    @GameTest(environment = CALM)
    public void numbersMatchTheOriginal(GameTestHelper helper) {
        // vida, dano, velocidade, armadura, largura, altura
        Object[][] table = {{"hippogryph", 40.0, 5.0, 0.3, 0.0, 1.7, 1.6}, {"amphithere", 50.0, 7.0, 0.4, 0.0, 2.5, 1.25}, {"hippocampus", 40.0, 1.0, 0.3, 0.0, 1.95, 0.95}};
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

    @GameTest(environment = CALM)
    public void lootMatchesTheOriginal(GameTestHelper helper) {
        Player killer = player(helper, 2, 2);
        Object[][] table = {{"hippogryph", Set.of(Items.FEATHER, Items.LEATHER, IceItems.HIPPOGRYPH_TALON)}, {"amphithere", Set.of(IceItems.AMPHITHERE_FEATHER)}, {"hippocampus", Set.of(IceItems.SHINY_SCALES, IceItems.HIPPOCAMPUS_FIN)}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            Set<Item> got = loot(helper, mob, (String) row[0], killer);
            if (!got.equals(row[1])) wrong.add(row[0] + ": " + got);
            near(helper, IceCreature.class).forEach(Entity::discard);
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** O que as montarias lembram depois de gravadas. */
    @GameTest(environment = CALM)
    public void mountsComeBackAsTheyWere(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Player owner = player(helper, 2, 2);
        Hippogryph bird = still(helper, "hippogryph", 3.5, 3.5);
        bird.tame(owner);
        bird.setVariant(Hippogryph.DODO);
        bird.pack().setItem(0, new ItemStack(Items.SADDLE));
        bird.pack().setItem(1, new ItemStack(Items.CHEST));
        bird.pack().setItem(2, new ItemStack(IceItems.GOLDEN_HIPPOGRYPH_ARMOR));
        bird.pack().setItem(7, new ItemStack(Items.EMERALD, 5));
        bird.setHome(new Vec3(1.0, 2.0, 3.0));
        Hippogryph copy = reloaded(helper, bird);
        if (!copy.isTame() || !copy.getOwnerReference().getUUID().equals(owner.getUUID()) || copy.getVariant() != Hippogryph.DODO || !copy.isSaddled() || !copy.isChested() || copy.armor() != 2 || copy.pack().getItem(7).getCount() != 5) wrong.add("hipogrifo " + copy.isOwnedBy(owner) + " " + copy.getVariant() + " " + copy.isSaddled() + " " + copy.isChested() + " " + copy.armor() + " " + copy.pack().getItem(7));
        if (copy.getAttributeValue(Attributes.ARMOR) != 20.0) wrong.add("armadura " + copy.getAttributeValue(Attributes.ARMOR));
        if (!new Vec3(1.0, 2.0, 3.0).equals(copy.home())) wrong.add("lar " + copy.home());
        Amphithere snake = still(helper, "amphithere", 3.5, 3.5);
        snake.setAge(-500);
        Amphithere small = reloaded(helper, snake);
        if (!small.isBaby() || small.age() != -500 || Math.abs(small.getBbWidth() - 1.25F) > 0.01F) wrong.add("filhote " + small.age() + " " + small.getBbWidth());
        helper.assertTrue(wrong.isEmpty(), "não voltou: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Cada um só nasce onde o original o punha, e o hipogrifo tem a cor do lugar. */
    @GameTest(environment = CALM)
    public void mountsAreBornWhereTheyBelong(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        var random = net.minecraft.util.RandomSource.create(7L);
        List<String> wrong = new ArrayList<>();
        Object[][] table = {{Biomes.WOODED_BADLANDS, Set.of(Hippogryph.CHESTNUT)}, {Biomes.BADLANDS, Set.of(Hippogryph.BLACK, Hippogryph.CHESTNUT)}, {Biomes.SAVANNA_PLATEAU, Set.of(Hippogryph.CREAMY)},
                {Biomes.JAGGED_PEAKS, Set.of(Hippogryph.BROWN, Hippogryph.WHITE)}, {Biomes.PLAINS, Set.of(0, 1, 2, 3, 4, 5)}};
        for (Object[] row : table) {
            @SuppressWarnings("unchecked") var biome = biomes.getOrThrow((ResourceKey<Biome>) row[0]);
            Set<Integer> got = new HashSet<>();
            for (int i = 0; i < 200; i++) got.add(Hippogryph.colorOf(biome, random));
            if (!got.equals(row[1])) wrong.add(row[0] + ": " + got);
        }
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        helper.setBlock(new BlockPos(5, 1, 3), Blocks.STONE);
        if (!natural("amphithere", helper, helper.absolutePos(new BlockPos(3, 2, 3)))) wrong.add("o anfíptero não quis a copa");
        if (natural("amphithere", helper, helper.absolutePos(new BlockPos(5, 2, 3)))) wrong.add("o anfíptero quis a pedra");
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    private static boolean natural(String id, GameTestHelper helper, BlockPos pos) {
        Kind kind = Kind.byId(id);
        return MowzieCreature.mayBeBorn(kind, kind.type(), helper.getLevel(), pos);
    }

    // ---------------------------------------------------------------- o hipogrifo

    /** Sem ninguém para caçar. */
    private static void tranquil(Creature mob) {
        try {
            var field = Mob.class.getDeclaredField("targetSelector");
            field.setAccessible(true);
            ((net.minecraft.world.entity.ai.goal.GoalSelector) field.get(mob)).removeAllGoals(goal -> true);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void press(ServerPlayer rider, boolean jump) {
        rider.setLastClientInput(new Input(false, false, false, false, jump, false, false));
    }

    /** Come os pés de coelho largados no chão e, de quatro a oito depois, é de quem os largou. */
    @GameTest(environment = GUEST, maxTicks = 1200)
    public void hippogryphIsTamedWithRabbitFeet(GameTestHelper helper) {
        room(helper);
        Hippogryph bird = born(helper, "hippogryph", 3.5, 3.5);
        tranquil(bird);
        ServerPlayer player = guest(helper, 6, 6);
        helper.onEachTick(() -> {
            if (bird.isTame() || !near(helper, ItemEntity.class).isEmpty() || player.isRemoved()) return;
            ItemEntity food = new ItemEntity(helper.getLevel(), bird.getX() + 1.0, bird.getY(), bird.getZ(), new ItemStack(Items.RABBIT_FOOT));
            food.setThrower(player);
            helper.getLevel().addFreshEntity(food);
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bird.isOwnedBy(player), "não amansou")).thenExecute(() -> {
            helper.assertTrue(bird.isOrderedToSit(), "não se sentou");
            leave(player);
        }).thenSucceed();
    }

    /** O graveto manda sentar e marca o lar, a carne cura, o melão reluzente faz o dodô, e só o dono manda. */
    @GameTest(environment = CALM)
    public void hippogryphObeysItsOwner(GameTestHelper helper) {
        Hippogryph bird = still(helper, "hippogryph", 3.5, 3.5);
        Player owner = player(helper, 2, 2), other = player(helper, 2, 5);
        bird.tame(owner);
        bird.setVariant(Hippogryph.WHITE);
        use(bird, other, new ItemStack(Items.STICK));
        helper.assertFalse(bird.isOrderedToSit(), "obedeceu a um estranho");
        use(bird, owner, new ItemStack(Items.STICK));
        helper.assertTrue(bird.isOrderedToSit(), "não se sentou");
        use(bird, owner, new ItemStack(Items.STICK));
        helper.assertFalse(bird.isOrderedToSit(), "não se levantou");
        owner.setShiftKeyDown(true);
        use(bird, owner, new ItemStack(Items.STICK));
        helper.assertTrue(bird.home() != null && bird.home().closerThan(bird.position(), 1.0), "não marcou o lar");
        use(bird, owner, new ItemStack(Items.STICK));
        helper.assertTrue(bird.home() == null, "não desmarcou o lar");
        owner.setShiftKeyDown(false);
        bird.setHealth(20.0F);
        use(bird, owner, new ItemStack(Items.BEEF));
        helper.assertTrue(bird.getHealth() == 25.0F, "a carne deu " + bird.getHealth());
        use(bird, owner, new ItemStack(Items.GLISTERING_MELON_SLICE));
        helper.assertTrue(bird.getVariant() == Hippogryph.DODO, "não virou dodô");
        helper.succeed();
    }

    /** A sela, o baú e a armadura pelo inventário; tirar o baú derruba a carga. */
    @GameTest(environment = CALM)
    public void hippogryphCarriesAChest(GameTestHelper helper) {
        Hippogryph bird = still(helper, "hippogryph", 3.5, 3.5);
        Player owner = player(helper, 2, 2);
        bird.tame(owner);
        helper.assertFalse(bird.fits(5, new ItemStack(Items.EMERALD)), "guardou sem baú");
        helper.assertTrue(bird.fits(0, new ItemStack(Items.SADDLE)) && bird.fits(1, new ItemStack(Items.CHEST)) && bird.fits(2, new ItemStack(IceItems.DIAMOND_HIPPOGRYPH_ARMOR)), "não aceitou as peças");
        helper.assertFalse(bird.fits(2, new ItemStack(Items.DIAMOND_HORSE_ARMOR)), "vestiu a de cavalo");
        use(bird, owner, ItemStack.EMPTY);
        helper.assertTrue(owner.getVehicle() == null, "montou sem sela");
        bird.pack().setItem(0, new ItemStack(Items.SADDLE));
        bird.pack().setItem(1, new ItemStack(Items.CHEST));
        bird.pack().setItem(2, new ItemStack(IceItems.DIAMOND_HIPPOGRYPH_ARMOR));
        bird.pack().setItem(9, new ItemStack(Items.EMERALD, 3));
        helper.assertTrue(bird.isSaddled() && bird.isChested() && bird.armor() == 3 && bird.getArmorValue() == 30, "não vestiu: " + bird.armor() + " " + bird.getArmorValue());
        bird.pack().setItem(1, ItemStack.EMPTY);
        helper.assertTrue(!bird.isChested() && onGround(helper).equals(List.of(Items.EMERALD)), "a carga não caiu: " + onGround(helper));
        use(bird, owner, ItemStack.EMPTY);
        helper.assertTrue(owner.getVehicle() == bird && bird.getControllingPassenger() == owner, "não montou");
        helper.succeed();
    }

    /** O casal que come ensopado de coelho bota um ovo com a cor de um deles; quem o arremessa ganha o filhote. */
    @GameTest(environment = CALM, maxTicks = 400)
    public void hippogryphsLayAnEgg(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 2, 2);
        List<Hippogryph> pair = List.of(born(helper, "hippogryph", 2.5, 3.5), born(helper, "hippogryph", 5.0, 3.5));
        for (int i = 0; i < 2; i++) {
            Hippogryph bird = pair.get(i);
            bird.tame(owner);
            bird.setVariant(i == 0 ? Hippogryph.WHITE : Hippogryph.DODO);
            use(bird, owner, new ItemStack(Items.RABBIT_STEW));
            helper.assertTrue(bird.isInLove(), "não quis cruzar");
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(onGround(helper).contains(IceItems.HIPPOGRYPH_EGG), "não botou")).thenExecute(() -> {
            ItemStack egg = near(helper, ItemEntity.class).getFirst().getItem();
            int color = egg.getOrDefault(IceItems.EGG_VARIANT, -1);
            helper.assertTrue(color == Hippogryph.WHITE || color == Hippogryph.DODO, "a cor do ovo é " + color);
            helper.assertTrue(pair.getFirst().age() > 5900 && !pair.getFirst().isInLove(), "não descansou");
            ThrownHippogryphEgg thrown = new ThrownHippogryphEgg(helper.getLevel(), owner, IceItems.hippogryphEgg(Hippogryph.GRAY));
            thrown.snapTo(helper.absoluteVec(new Vec3(3.5, 3.0, 6.0)));
            helper.getLevel().addFreshEntity(thrown);
        }).thenWaitUntil(() -> {
            Hippogryph chick = near(helper, Hippogryph.class).stream().filter(Hippogryph::isBaby).findFirst().orElse(null);
            helper.assertTrue(chick != null && chick.getVariant() == Hippogryph.GRAY && chick.isOwnedBy(owner), "o filhote não nasceu");
        }).thenSucceed();
    }

    /** Bica ou arranha quem ataca, no sexto tick do gesto. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void hippogryphFightsBack(GameTestHelper helper) {
        room(helper);
        Hippogryph bird = born(helper, "hippogryph", 2.5, 3.5);
        Mob bear = dummy(helper, 5.0, 3.5);
        bird.setTarget(bear);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bear.getHealth() <= 25.0F, "não feriu: " + bird.anim())).thenExecute(() -> {
            helper.assertTrue(bear.getHealth() == 25.0F, "feriu com " + (30.0F - bear.getHealth()));
            helper.assertTrue(bird.anim() == MowzAnim.HIPPOGRYPH_BITE || bird.anim() == MowzAnim.HIPPOGRYPH_SCRATCH, "sem gesto: " + bird.anim());
        }).thenSucceed();
    }

    /** Sozinho, decola, paira, voa e volta ao chão. */
    @GameTest(environment = SKY, maxTicks = 1500, skyAccess = true)
    public void hippogryphFliesAndLands(GameTestHelper helper) {
        Hippogryph bird = born(helper, "hippogryph", 4.0, 4.0);
        tranquil(bird);
        double floor = bird.getY();
        double[] top = {floor};
        helper.onEachTick(() -> top[0] = Math.max(top[0], bird.getY()));
        call(bird, "takeOff");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bird.isFlying() && top[0] > floor + 3.0, "não voou: " + (top[0] - floor)))
                .thenWaitUntil(() -> helper.assertTrue(!bird.isFlying() && !bird.isHovering() && bird.onGround(), "não pousou: " + (bird.getY() - floor)))
                .thenExecute(() -> {
                    helper.assertTrue(top[0] < floor + 45.0, "sumiu no céu: " + (top[0] - floor));
                    helper.assertFalse(bird.isNoGravity(), "ficou boiando");
                    bird.discard();
                }).thenSucceed();
    }

    /** Com o dono em cima: segurar o pulo decola e a tecla de golpe fere quem ele mira. */
    @GameTest(environment = GUEST, maxTicks = 200)
    public void hippogryphHeedsItsRider(GameTestHelper helper) {
        room(helper);
        Hippogryph bird = born(helper, "hippogryph", 4.0, 2.5);
        Mob bear = dummy(helper, 4.0, 5.5);
        ServerPlayer owner = guest(helper, 6, 2);
        bird.tame(owner);
        bird.pack().setItem(0, new ItemStack(Items.SADDLE));
        use(bird, owner, ItemStack.EMPTY);
        helper.assertTrue(bird.getControllingPassenger() == owner, "não montou");
        owner.setYRot(0.0F);
        owner.setXRot(10.0F);
        press(owner, true);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(bird.isHovering(), "não decolou")).thenExecute(() -> {
            press(owner, false);
            bird.setKeys(IceMount.KEY_STRIKE);
        }).thenWaitUntil(() -> helper.assertTrue(bear.getHealth() < 30.0F, "não golpeou: " + bird.anim())).thenExecute(() -> {
            bird.setKeys(IceMount.KEY_DOWN);
            // quem conta onde ele está é o cliente de quem monta; aqui não há um
            bird.setOnGround(true);
            helper.assertFalse(bird.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(owner), 5.0F), "o dono o feriu de cima");
        }).thenWaitUntil(() -> helper.assertFalse(bird.isHovering() || bird.isFlying(), "não pousou")).thenExecute(() -> leave(owner)).thenSucceed();
    }

    // ---------------------------------------------------------------- o anfíptero

    /** Quem aguenta as bicadas por 400 ticks fica com ele. */
    @GameTest(environment = GUEST, maxTicks = 700)
    public void amphithereYieldsToWhoHoldsOn(GameTestHelper helper) {
        room(helper);
        Amphithere snake = puppet(helper, "amphithere", 4.0, 4.0);
        ServerPlayer player = guest(helper, 6, 6);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 2));
        float[] lost = {0.0F};
        use(snake, player, ItemStack.EMPTY);
        helper.assertTrue(player.getVehicle() == snake, "não montou");
        helper.assertTrue(snake.getControllingPassenger() == null, "o selvagem obedece");
        helper.onEachTick(() -> {
            if (player.isRemoved()) return;
            player.doTick();
            lost[0] = Math.max(lost[0], player.getMaxHealth() - player.getHealth());
        });
        helper.startSequence().thenExecuteAfter(300, () -> helper.assertFalse(snake.isTame(), "amansou cedo")).thenWaitUntil(() -> helper.assertTrue(snake.isOwnedBy(player), "não amansou")).thenExecute(() -> {
            helper.assertTrue(lost[0] > 0.0F, "não deu bicada nenhuma");
            helper.assertTrue(snake.getControllingPassenger() == player, "não obedece");
            leave(player);
        }).thenSucceed();
    }

    /** A flechada derruba o selvagem em voo e o prende no chão por dez minutos. */
    @GameTest(environment = SKY, maxTicks = 300, skyAccess = true)
    public void amphithereIsShotDown(GameTestHelper helper) {
        Amphithere snake = born(helper, "amphithere", 4.0, 4.0);
        call(snake, "takeOff");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(snake.isFlying() && !snake.onGround() && snake.tickCount > 15, "não voou")).thenExecute(() -> {
            Arrow arrow = new Arrow(helper.getLevel(), 0.0, 0.0, 0.0, new ItemStack(Items.ARROW), null);
            snake.hurtServer(helper.getLevel(), helper.getLevel().damageSources().arrow(arrow, null), 1.0F);
            helper.assertTrue(snake.isFallen(), "não caiu");
        }).thenWaitUntil(() -> helper.assertTrue(snake.onGround() && !snake.isFlying() && !snake.isFallen(), "não chegou ao chão")).thenExecute(() -> {
            snake.discard();
        }).thenSucceed();
    }

    /** Na ordem de seguir, voa em voltas por cima do dono: não para, não encosta no chão e não se afasta. */
    @GameTest(environment = GUEST, maxTicks = 700, skyAccess = true)
    public void amphithereCirclesOverItsOwner(GameTestHelper helper) {
        ServerPlayer owner = guest(helper, 4, 4);
        Amphithere snake = born(helper, "amphithere", 4.0, 4.0);
        // bem acima do teto das outras arenas, onde ele pousaria
        owner.setNoGravity(true);
        owner.setPos(owner.position().add(0.0, 20.0, 0.0));
        snake.setPos(owner.position());
        snake.tame(owner);
        call(snake, "command", IceMount.ESCORT);
        double floor = snake.getY();
        call(snake, "takeOff");
        double[] seen = {0.0, 0.0, 0.0, 100.0};
        Vec3[] last = {snake.position()};
        helper.onEachTick(() -> {
            seen[0] = Math.max(seen[0], snake.getY() - floor);
            seen[1] = Math.max(seen[1], snake.position().subtract(owner.position()).horizontalDistance());
            seen[2] += snake.position().distanceTo(last[0]);
            if (snake.tickCount > 100) seen[3] = Math.min(seen[3], snake.getY() - floor);
            last[0] = snake.position();
        });
        helper.runAfterDelay(400, () -> {
            snake.discard();
            leave(owner);
            helper.assertTrue(seen[0] > 5.0 && seen[0] < 14.0, "a altura chegou a " + seen[0]);
            helper.assertTrue(seen[3] > 3.0, "baixou a " + seen[3]);
            helper.assertTrue(seen[1] > 3.0 && seen[1] < 12.0, "o raio chegou a " + seen[1]);
            helper.assertTrue(seen[2] > 60.0, "andou só " + seen[2]);
            helper.succeed();
        });
    }

    /** O biscoito faz o par cruzar, o cacau cura, a mão vazia agachada troca a ordem e o cajado marca o lar. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void amphithereObeysAndBreeds(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 2, 2);
        Amphithere one = born(helper, "amphithere", 3.0, 3.5), two = born(helper, "amphithere", 4.5, 3.5);
        one.setVariant(3);
        two.setVariant(3);
        one.tame(owner);
        owner.setShiftKeyDown(true);
        for (int command : new int[] {1, 2, 0}) {
            use(one, owner, ItemStack.EMPTY);
            helper.assertTrue(one.petMode() == command, "a ordem ficou em " + one.petMode());
        }
        use(one, owner, new ItemStack(IceItems.DRAGON_STAFF));
        helper.assertTrue(one.home() != null, "não marcou o lar");
        owner.setShiftKeyDown(false);
        one.setHealth(30.0F);
        use(one, owner, new ItemStack(Items.COCOA_BEANS));
        helper.assertTrue(one.getHealth() == 35.0F, "o cacau deu " + one.getHealth());
        use(one, owner, new ItemStack(Items.COOKIE));
        use(two, owner, new ItemStack(Items.COOKIE));
        helper.assertTrue(one.isInLove() && two.isInLove(), "não quiseram cruzar");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(near(helper, Amphithere.class).stream().anyMatch(baby -> baby.isBaby() && baby.getVariant() == 3), "não nasceu filhote")).thenSucceed();
    }

    /** O domado defende o dono; o bater de asas fere aos poucos e joga ele mesmo para trás. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void amphithereStrikes(GameTestHelper helper) {
        room(helper);
        Amphithere snake = puppet(helper, "amphithere", 2.5, 4.0);
        Mob golem = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(5.0, 1, 4.0));
        golem.setNoAi(true);
        face(snake, golem);
        snake.setTarget(golem);
        double x = snake.getX();
        snake.animate(MowzAnim.AMPHITHERE_WING_BLAST);
        helper.startSequence().thenExecuteAfter(28, () -> {
            helper.assertTrue(golem.getHealth() == 94.0F, "as asas deixaram " + golem.getHealth());
            helper.assertTrue(snake.getX() < x - 0.2, "não recuou");
            golem.damageCooldownTime = 0;
            golem.setHealth(100.0F);
            snake.snapTo(helper.absoluteVec(new Vec3(2.8, 1, 4.0)));
            snake.animate(MowzAnim.AMPHITHERE_BITE);
        }).thenExecuteAfter(12, () -> helper.assertTrue(golem.getHealth() == 93.0F, "a mordida deixou " + golem.getHealth())).thenSucceed();
    }

    // ---------------------------------------------------------------- o hipocampo

    /** Alga o amansa e o cura; o graveto o faz sentar; a armadura é a de cavalo. */
    @GameTest(environment = CALM)
    public void hippocampusIsTamedWithKelp(GameTestHelper helper) {
        Hippocampus horse = still(helper, "hippocampus", 3.5, 3.5);
        Player owner = player(helper, 2, 2);
        horse.setHealth(10.0F);
        use(horse, owner, new ItemStack(Items.KELP));
        helper.assertTrue(horse.getHealth() == 15.0F, "a alga deu " + horse.getHealth());
        for (int i = 0; i < 100 && !horse.isTame(); i++) use(horse, owner, new ItemStack(Items.KELP));
        helper.assertTrue(horse.isOwnedBy(owner), "não amansou");
        use(horse, owner, new ItemStack(Items.STICK));
        helper.assertTrue(horse.isInSittingPose(), "não se sentou");
        horse.pack().setItem(0, new ItemStack(Items.SADDLE));
        horse.pack().setItem(2, new ItemStack(Items.IRON_HORSE_ARMOR));
        helper.assertTrue(horse.getArmorValue() == 10, "a armadura deu " + horse.getArmorValue());
        use(horse, owner, ItemStack.EMPTY);
        helper.assertTrue(owner.getVehicle() == horse && !horse.isInSittingPose(), "não montou");
        helper.succeed();
    }

    /** No seco, o selvagem volta para a água; o casal cruza com cristais de prismarinho; quem monta respira. */
    @GameTest(environment = GUEST, maxTicks = 900)
    public void hippocampusBelongsInWater(GameTestHelper helper) {
        room(helper);
        for (int x = 4; x < 7; x++) for (int z = 1; z < 7; z++) for (int y = 1; y < 3; y++) helper.setBlock(new BlockPos(x, y, z), y == 1 ? Blocks.WATER : Blocks.AIR);
        for (int z = 1; z < 7; z++) helper.setBlock(new BlockPos(3, 1, z), Blocks.BEDROCK);
        for (int x = 1; x < 3; x++) for (int z = 1; z < 7; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.BEDROCK);
        Hippocampus one = helper.spawn(Kind.byId("hippocampus").type(), new Vec3(2.0, 2, 4.0)) instanceof Hippocampus wild ? wild : null;
        ServerPlayer owner = guest(helper, 2, 2);
        owner.snapTo(helper.absoluteVec(new Vec3(2.0, 2, 2.0)));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(one.isInWater(), "não voltou à água")).thenExecute(() -> {
            Hippocampus two = helper.spawn(Kind.byId("hippocampus").type(), new Vec3(5.5, 1, 2.0)) instanceof Hippocampus other ? other : null;
            use(one, owner, new ItemStack(Items.PRISMARINE_CRYSTALS));
            use(two, owner, new ItemStack(Items.PRISMARINE_CRYSTALS));
        }).thenWaitUntil(() -> helper.assertTrue(near(helper, Hippocampus.class).stream().anyMatch(Hippocampus::isBaby), "não nasceu filhote")).thenExecute(() -> {
            one.tame(owner);
            one.pack().setItem(0, new ItemStack(Items.SADDLE));
            use(one, owner, ItemStack.EMPTY);
            helper.assertTrue(one.getControllingPassenger() == owner, "não montou");
        }).thenWaitUntil(() -> helper.assertTrue(owner.hasEffect(MobEffects.WATER_BREATHING), "não respira")).thenExecute(() -> leave(owner)).thenSucceed();
    }
}
