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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.*;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.IceItems;

/** As criaturas do Ice and Fire (fatias 21 a 23): números, montaria, voo, itens e covis. */
public class IceGameTest {
    private static final String CALM = "mysticalcreatures:ice", GUEST = "mysticalcreatures:ice_guest", SKY = "mysticalcreatures:ice_sky", RAIN = "mysticalcreatures:ice_rain", GRIEF = "mysticalcreatures:ice_grief", NIGHT = "mysticalcreatures:ice_night";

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

    private static void kill(GameTestHelper helper, LivingEntity mob, Player killer) {
        mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(killer), 1000.0F);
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
        Object[][] table = {{"hippogryph", Set.of(Items.FEATHER, Items.LEATHER, IceItems.HIPPOGRYPH_TALON, BuiltInRegistries.ITEM.getValue(MysticalCreatures.id("hippogryph_skull")))}, {"amphithere", Set.of(IceItems.AMPHITHERE_FEATHER, BuiltInRegistries.ITEM.getValue(MysticalCreatures.id("amphithere_skull")))}, {"hippocampus", Set.of(IceItems.SHINY_SCALES, IceItems.HIPPOCAMPUS_FIN)}};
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
    @GameTest(environment = CALM, maxTicks = 400)
    public void hippogryphFightsBack(GameTestHelper helper) {
        room(helper);
        Hippogryph bird = born(helper, "hippogryph", 2.5, 3.5);
        Mob bear = dummy(helper, 5.0, 3.5);
        bird.setTarget(bear);
        helper.startSequence().thenWaitUntil(() -> {
            // as metas dele também escolhem presas, e podem trocar a da prova
            if (bird.getTarget() != bear) bird.setTarget(bear);
            helper.assertTrue(bear.getHealth() <= 25.0F, "não feriu: " + bird.anim() + ", de pé há " + bird.tickCount + ", a " + bird.distanceTo(bear));
        }).thenExecute(() -> {
            helper.assertTrue(bear.getHealth() == 25.0F, "feriu com " + (30.0F - bear.getHealth()));
            helper.assertTrue(bird.anim() == MowzAnim.HIPPOGRYPH_BITE || bird.anim() == MowzAnim.HIPPOGRYPH_SCRATCH, "sem gesto: " + bird.anim());
        }).thenSucceed();
    }

    /** Sozinho, decola, paira, voa e volta ao chão. */
    @GameTest(environment = SKY, maxTicks = 1500, skyAccess = true)
    public void hippogryphFliesAndLands(GameTestHelper helper) {
        hold(helper);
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
            lost[0] += player.getMaxHealth() - player.getHealth();
            // as bicadas são por sorteio: um azar grande o mataria antes da hora
            player.setHealth(player.getMaxHealth());
        });
        helper.startSequence().thenExecuteAfter(300, () -> helper.assertFalse(snake.isTame(), "amansou cedo")).thenWaitUntil(() -> helper.assertTrue(snake.isOwnedBy(player), "não amansou no tique " + snake.tickCount)).thenExecute(() -> {
            helper.assertTrue(lost[0] > 0.0F, "não deu bicada nenhuma");
            helper.assertTrue(snake.getControllingPassenger() == player, "não obedece");
            leave(player);
        }).thenSucceed();
    }

    /** A flechada derruba o selvagem em voo e o prende no chão por dez minutos. */
    @GameTest(environment = SKY, maxTicks = 300, skyAccess = true)
    public void amphithereIsShotDown(GameTestHelper helper) {
        hold(helper);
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

    /**
     * Mantém vivos os pedaços do mapa em volta da arena: quem voa para fora deles congelaria. Depois não se
     * soltam, que as arenas vizinhas estão neles e parariam no meio; o jogo solta todos no fim do lote.
     */
    private static void hold(GameTestHelper helper) {
        var center = net.minecraft.world.level.ChunkPos.containing(helper.absolutePos(new BlockPos(3, 1, 3)));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) helper.getLevel().setChunkForced(center.x() + x, center.z() + z, true);
    }

    /** Na ordem de seguir, voa em voltas por cima do dono: não para, não encosta no chão e não se afasta. */
    @GameTest(environment = GUEST, maxTicks = 700, skyAccess = true)
    public void amphithereCirclesOverItsOwner(GameTestHelper helper) {
        ServerPlayer owner = guest(helper, 4, 4);
        hold(helper);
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
        String[] top = {""};
        Vec3[] last = {snake.position()};
        helper.onEachTick(() -> {
            if (snake.getY() - floor > seen[0]) {
                seen[0] = snake.getY() - floor;
                top[0] = ", no tique " + snake.tickCount + ", o dono em " + (owner.getY() - floor) + ", ordem " + snake.petMode() + ", alvo " + snake.getTarget() + ", dono " + snake.getOwner() + ", passo " + snake.getDeltaMovement();
            }
            seen[1] = Math.max(seen[1], snake.position().subtract(owner.position()).horizontalDistance());
            seen[2] += snake.position().distanceTo(last[0]);
            if (snake.tickCount > 100) seen[3] = Math.min(seen[3], snake.getY() - floor);
            last[0] = snake.position();
        });
        helper.runAfterDelay(400, () -> {
            snake.discard();
            leave(owner);
            helper.assertTrue(seen[0] > 5.0 && seen[0] < 14.0, "a altura chegou a " + seen[0] + top[0]);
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
        List<String> way = new ArrayList<>();
        helper.onEachTick(() -> {
            // o alarme de outra prova, com um aldeão ferido por perto, pode lhe trocar o alvo
            if (snake.getTarget() != golem) snake.setTarget(golem);
            if (way.size() < 24) way.add(snake.tickCount + ":" + snake.anim() + (snake.getTarget() == golem ? "" : " sem alvo") + " a " + (int) (snake.distanceTo(golem) * 10.0F) + " " + (int) golem.getHealth());
        });
        // os ticks dela, e não os da prova: o lugar pode demorar a acordar
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(snake.tickCount >= 28, "ainda dorme: " + snake.tickCount)).thenExecute(() -> {
            helper.assertTrue(golem.getHealth() == 94.0F, "as asas deixaram " + golem.getHealth() + ": " + way);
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

    // ---------------------------------------------------------------- os dragões

    private static Dragon dragon(GameTestHelper helper, Element element, int variant, boolean female, int days) {
        Dragon dragon = still(helper, element.id + "_dragon", 3.5, 3.5);
        dragon.born(variant, female, days);
        return dragon;
    }

    /** Com a idade vêm o tamanho, a vida, a força, o passo e a couraça. */
    @GameTest(environment = CALM)
    public void dragonsGrowLikeTheOriginal(GameTestHelper helper) {
        // dias, fase, medida, vida, dano, velocidade, armadura
        double[][] table = {{0, 1, 1.0, 20, 1, 0.15, 2.0}, {25, 2, 3.0, 116, 4, 0.2, 5.8}, {50, 3, 7.0, 212, 8, 0.25, 9.6}, {75, 4, 12.5, 308, 11, 0.3, 13.4}, {100, 5, 20.0, 404, 15, 0.35, 17.2}, {125, 5, 30.0, 500, 18, 0.4, 21.0}};
        List<String> wrong = new ArrayList<>();
        for (Element element : Element.values()) {
            Dragon dragon = dragon(helper, element, 1, true, 0);
            for (double[] row : table) {
                dragon.setDays((int) row[0]);
                double[] got = {dragon.days(), dragon.stage(), dragon.size(), dragon.getMaxHealth(), dragon.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), dragon.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), dragon.getAttributeBaseValue(Attributes.ARMOR)};
                for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - row[i]) > 1.0E-3) wrong.add(element + " " + (int) row[0] + " dias [" + i + "] = " + got[i]);
                float wide = 0.78F * Math.min((float) row[2] * 0.35F, 7.0F);
                if (Math.abs(dragon.getBbWidth() - wide) > 0.01F) wrong.add(element + " largura " + dragon.getBbWidth());
            }
            dragon.discard();
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void dragonsComeBackAsTheyWere(GameTestHelper helper) {
        Player owner = player(helper, 2, 2);
        Dragon dragon = dragon(helper, Element.ICE, 2, true, 63);
        dragon.tame(owner);
        dragon.setHunger(77);
        dragon.setAgeless(true);
        dragon.pack().setItem(0, new ItemStack(Items.BANNER.pick(DyeColor.LIME)));
        dragon.pack().setItem(1, new ItemStack(BuiltInRegistries.ITEM.getValue(MysticalCreatures.id("diamond_dragon_armor_head"))));
        helper.assertTrue(dragon.gear(0) == 3 && dragon.getAttributeBaseValue(Attributes.ARMOR) > 16.0, "a armadura não conta: " + dragon.gear(0) + " " + dragon.getAttributeBaseValue(Attributes.ARMOR));
        Dragon copy = reloaded(helper, dragon);
        List<String> wrong = new ArrayList<>();
        if (copy.getVariant() != 2 || !copy.isFemale() || copy.days() != 63 || copy.hunger() != 77 || !copy.isAgeless()) wrong.add(copy.getVariant() + " " + copy.isFemale() + " " + copy.days() + " " + copy.hunger() + " " + copy.isAgeless());
        if (copy.gear(0) != 3 || copy.banner().isEmpty() || !copy.getOwnerReference().getUUID().equals(owner.getUUID())) wrong.add("roupa " + copy.gear(0) + " " + copy.banner());
        copy.layDead(4);
        Dragon bones = reloaded(helper, copy);
        if (!bones.isCorpse() || bones.decay() != 4 || !bones.isAlive()) wrong.add("corpo " + bones.isCorpse() + " " + bones.decay());
        helper.assertTrue(wrong.isEmpty(), "não voltou: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Carne mata a fome, peixe só a do de gelo; a ração envelhece um dia e a estragada, nunca mais; o cajado dá as ordens. */
    @GameTest(environment = CALM)
    public void dragonsEatAndObey(GameTestHelper helper) {
        Player owner = player(helper, 2, 2), other = player(helper, 5, 5);
        Dragon fire = dragon(helper, Element.FIRE, 0, true, 30);
        fire.tame(owner);
        use(fire, owner, new ItemStack(Items.BEEF));
        helper.assertTrue(fire.hunger() == 80, "a carne deu " + fire.hunger());
        helper.assertTrue(fire.foodIn(new ItemStack(Items.COD)) == 0, "o de fogo quis peixe");
        Dragon ice = dragon(helper, Element.ICE, 0, true, 30);
        ice.tame(owner);
        use(ice, owner, new ItemStack(Items.COD));
        helper.assertTrue(ice.hunger() == 70, "o peixe deu " + ice.hunger());
        ice.discard();
        use(fire, owner, new ItemStack(IceItems.DRAGON_MEAL));
        helper.assertTrue(fire.days() == 31, "a ração deu " + fire.days());
        use(fire, owner, new ItemStack(IceItems.SICKLY_DRAGON_MEAL));
        use(fire, owner, new ItemStack(IceItems.DRAGON_MEAL));
        helper.assertTrue(fire.isAgeless() && fire.days() == 31, "ainda envelhece: " + fire.days());
        use(fire, other, new ItemStack(IceItems.DRAGON_STAFF));
        int before = fire.petMode();
        List<Integer> orders = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            use(fire, owner, new ItemStack(IceItems.DRAGON_STAFF));
            orders.add(fire.petMode());
            helper.assertTrue(fire.isOrderedToSit() == (fire.petMode() == 1), "ordem " + fire.petMode() + " e sentado = " + fire.isOrderedToSit());
        }
        helper.assertTrue(before == 0 && orders.equals(List.of(1, 2, 0)), "as ordens foram " + before + " e " + orders);
        owner.setShiftKeyDown(true);
        use(fire, owner, new ItemStack(IceItems.DRAGON_STAFF));
        helper.assertTrue(fire.home() != null, "não marcou o lar");
        helper.succeed();
    }

    /** O filhote vai no ombro e desce quando o dono se agacha; no jovem é o dono que sobe. */
    @GameTest(environment = GUEST, maxTicks = 100)
    public void dragonsCarryAndAreCarried(GameTestHelper helper) {
        room(helper);
        ServerPlayer owner = guest(helper, 5.5, 5.5);
        Dragon one = dragon(helper, Element.FIRE, 0, true, 3), two = dragon(helper, Element.LIGHTNING, 1, false, 3);
        one.tame(owner);
        two.tame(owner);
        use(one, owner, ItemStack.EMPTY);
        use(two, owner, ItemStack.EMPTY);
        helper.startSequence().thenExecuteAfter(5, () -> {
            helper.assertTrue(one.perch() == 1 && two.perch() == 2, "ombros " + one.perch() + " e " + two.perch());
            for (Dragon dragon : List.of(one, two)) helper.assertTrue(Math.abs(dragon.getY() - owner.getY() - 1.4) < 0.05 && dragon.distanceTo(owner) < 2.0, "não está no ombro: " + dragon.position().subtract(owner.position()));
            owner.setShiftKeyDown(true);
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(one.perch() == 0 && two.perch() == 0, "não desceram");
            owner.setShiftKeyDown(false);
            one.setDays(60);
            use(one, owner, ItemStack.EMPTY);
            helper.assertTrue(one.getControllingPassenger() == owner, "não montou");
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(owner.getY() > one.getY() + 1.0 && owner.distanceTo(one) < one.getBbWidth() * 2.0F, "o assento: " + owner.position().subtract(one.position()));
            leave(owner);
        }).thenSucceed();
    }

    /** Morto, o corpo fica; o vidro leva sangue e a mão tira escama, coração, ossos e, no fim, a caveira. */
    @GameTest(environment = CALM, maxTicks = 100)
    public void deadDragonsAreSkinned(GameTestHelper helper) {
        room(helper);
        Player hunter = player(helper, 2, 2);
        Dragon dragon = dragon(helper, Element.FIRE, 1, true, 80);
        Item armor = BuiltInRegistries.ITEM.getValue(MysticalCreatures.id("iron_dragon_armor_tail"));
        dragon.pack().setItem(4, new ItemStack(armor));
        dragon.kill(helper.getLevel());
        helper.startSequence().thenExecuteAfter(30, () -> {
            helper.assertTrue(dragon.isCorpse() && !dragon.isRemoved() && !dragon.isSkeletal(), "o corpo sumiu");
            helper.assertTrue(onGround(helper).contains(armor), "não soltou a armadura");
            use(dragon, hunter, new ItemStack(Items.GLASS_BOTTLE));
            helper.assertTrue(hunter.getInventory().contains(new ItemStack(IceItems.BLOOD.get(Element.FIRE))) || hunter.getMainHandItem().is(IceItems.BLOOD.get(Element.FIRE)), "não encheu o vidro");
            hunter.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            for (int i = 1; i < 16; i++) use(dragon, hunter, ItemStack.EMPTY);
            List<Item> got = onGround(helper);
            List<String> wrong = new ArrayList<>();
            for (Item item : List.of(IceItems.HEARTS.get(Element.FIRE), IceItems.DRAGON_BONE, BuiltInRegistries.ITEM.getValue(MysticalCreatures.id("fire_dragon_skull")))) if (!got.contains(item)) wrong.add(item.toString());
            if (got.stream().noneMatch(item -> item.toString().contains("dragon_egg_"))) wrong.add("ovo da fêmea");
            if (got.stream().noneMatch(item -> item.toString().contains("dragon_scales_green") || item.toString().contains("dragon_flesh"))) wrong.add("escama ou carne");
            helper.assertTrue(wrong.isEmpty(), "faltou " + wrong + " em " + got);
        }).thenWaitUntil(() -> helper.assertTrue(dragon.isRemoved(), "o corpo não acabou: " + dragon.decay())).thenSucceed();
    }

    /** O ovo de fogo choca no fogo, o de gelo congela na água e choca dentro do gelo; o golpe o faz voltar a ser item. */
    @GameTest(environment = CALM, maxTicks = 200)
    public void dragonEggsHatch(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 2, 2);
        helper.setBlock(new BlockPos(2, 0, 5), Blocks.NETHERRACK);
        helper.setBlock(new BlockPos(2, 1, 5), Blocks.FIRE);
        DragonEgg hot = DragonEgg.lay(helper.getLevel(), helper.absoluteVec(new Vec3(2.5, 1, 5.5)), Element.FIRE.egg(2), owner.getUUID());
        hot.setAge(DragonEgg.HATCHING - 10);
        DragonEgg cold = DragonEgg.lay(helper.getLevel(), helper.absoluteVec(new Vec3(3.5, 1, 1.5)), Element.FIRE.egg(1), null);
        cold.setAge(DragonEgg.HATCHING - 10);
        BlockPos pool = new BlockPos(5, 0, 2);
        helper.setBlock(pool, Blocks.WATER);
        DragonEgg.lay(helper.getLevel(), helper.absoluteVec(new Vec3(5.5, 0.2, 2.5)), Element.ICE.egg(3), owner.getUUID()).freezeAround(helper.getLevel(), helper.absolutePos(pool));
        helper.assertBlockPresent(IceBlocks.EGG_IN_ICE, pool);
        ((IceBlocks.FrozenEgg) helper.getLevel().getBlockEntity(helper.absolutePos(pool))).hold(Element.ICE.egg(3), DragonEgg.HATCHING - 5, owner.getUUID());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(near(helper, Dragon.class).size() == 2, "nasceram " + near(helper, Dragon.class).size())).thenExecute(() -> {
            for (Dragon chick : near(helper, Dragon.class)) {
                int color = chick.element() == Element.FIRE ? 2 : 3;
                helper.assertTrue(chick.element() != Element.LIGHTNING && chick.getVariant() == color && chick.days() == 0 && chick.isTame() && chick.getOwnerReference().getUUID().equals(owner.getUUID()), "nasceu errado: " + chick.element() + " " + chick.getVariant() + " " + chick.days() + " " + chick.isTame());
            }
            helper.assertBlockPresent(Blocks.WATER, pool);
            helper.assertTrue(cold.isAlive() && cold.age() == DragonEgg.HATCHING - 10, "chocou no frio");
            cold.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(owner), 1.0F);
            helper.assertTrue(cold.isRemoved() && onGround(helper).contains(IceItems.DRAGON_EGGS.get(Element.FIRE.egg(1))), "não voltou a ser item");
        }).thenSucceed();
    }

    /** O de raio só choca debaixo de chuva. */
    @GameTest(environment = RAIN, skyAccess = true, maxTicks = 400)
    public void lightningEggsHatchInTheRain(GameTestHelper helper) {
        helper.setBiome(Biomes.PLAINS);
        helper.setBlock(new BlockPos(3, 0, 3), Blocks.STONE);
        DragonEgg egg = DragonEgg.lay(helper.getLevel(), helper.absoluteVec(new Vec3(3.5, 1, 3.5)), Element.LIGHTNING.egg(0), null);
        egg.setAge(DragonEgg.HATCHING - 10);
        helper.succeedWhen(() -> helper.assertTrue(near(helper, Dragon.class).stream().anyMatch(chick -> chick.element() == Element.LIGHTNING && !chick.isTame()), "não chocou: " + egg.age() + " " + helper.getLevel().precipitationAt(egg.blockPosition())));
    }

    /** Dois adultos com a mistura do lírio deles fazem um ninho e põem um ovo. */
    @GameTest(environment = GUEST, skyAccess = true, maxTicks = 700)
    public void dragonsNest(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.GRASS_BLOCK);
        ServerPlayer owner = guest(helper, 1, 1);
        List<Dragon> pair = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Dragon dragon = born(helper, "fire_dragon", 2.5 + i * 3, 3.5);
            dragon.born(i, i == 0, 80);
            tranquil(dragon);
            dragon.tame(owner);
            use(dragon, owner, new ItemStack(IceItems.STEWS.get(Element.FIRE)));
            helper.assertTrue(dragon.isInLove(), "não quis a mistura");
            pair.add(dragon);
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(!near(helper, DragonEgg.class).isEmpty(), "nenhum ovo")).thenExecute(() -> {
            DragonEgg egg = near(helper, DragonEgg.class).getFirst();
            BlockPos nest = BlockPos.containing(egg.position()).below();
            int hay = 0;
            for (BlockPos pos : BlockPos.betweenClosed(nest.offset(-1, 0, -1), nest.offset(1, 0, 1))) if (helper.getLevel().getBlockState(pos).is(IceBlocks.DRAGON_NEST)) hay++;
            helper.assertTrue(hay == 8 && helper.getLevel().getBlockState(nest).is(Blocks.DIRT_PATH) && Element.ofEgg(egg.egg()) == Element.FIRE, "o ninho tem " + hay + " e o meio é " + helper.getLevel().getBlockState(nest));
            pair.forEach(Entity::discard);
            egg.discard();
            leave(owner);
        }).thenSucceed();
    }

    private static void breathes(GameTestHelper helper, Element element) {
        room(helper, Blocks.GRASS_BLOCK);
        Dragon dragon = still(helper, element.id + "_dragon", 1.8, 3.5);
        dragon.born(0, true, 24);
        Mob golem = helper.spawn(EntityTypes.IRON_GOLEM, new Vec3(5.5, 1, 3.5));
        golem.setNoAi(true);
        face(dragon, golem);
        helper.onEachTick(() -> { if (dragon.isAlive()) call(dragon, "blow", helper.getLevel(), golem.position()); });
        helper.succeedWhen(() -> {
            helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "não feriu");
            boolean mark = element == Element.FIRE ? golem.isOnFire() : element == Element.LIGHTNING || golem.hasEffect(net.mysticalcreatures.entity.fangs.FangEffects.FROZEN);
            helper.assertTrue(mark, "não deixou marca");
            IceBlocks.Ground ground = IceBlocks.GROUND.get(element);
            int spoiled = 0;
            for (int x = 1; x < 7; x++) for (int z = 1; z < 7; z++) if (helper.getBlockState(new BlockPos(x, 0, z)).is(ground.grass())) spoiled++;
            helper.assertTrue(spoiled > 0, "o chão ficou como era");
        });
    }

    @GameTest(environment = GRIEF, maxTicks = 300)
    public void fireDragonsBurnTheGround(GameTestHelper helper) {
        breathes(helper, Element.FIRE);
    }

    @GameTest(environment = GRIEF, maxTicks = 300)
    public void iceDragonsFreezeTheGround(GameTestHelper helper) {
        breathes(helper, Element.ICE);
    }

    @GameTest(environment = GRIEF, maxTicks = 300)
    public void lightningDragonsCrackTheGround(GameTestHelper helper) {
        breathes(helper, Element.LIGHTNING);
    }

    /** O jovem abre caminho no que estiver em volta dele, menos no que é duro demais. */
    @GameTest(environment = GRIEF, maxTicks = 100)
    public void grownDragonsBreakWalls(GameTestHelper helper) {
        room(helper);
        for (int y = 1; y < 4; y++) helper.setBlock(new BlockPos(5, y, 3), Blocks.OAK_PLANKS);
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.OBSIDIAN);
        Dragon dragon = puppet(helper, "fire_dragon", 3.7, 3.5);
        dragon.born(0, true, 60);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(5, 2, 3));
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(2, 1, 3));
        });
    }

    /** O selvagem com fome caça o gado e se farta dele. */
    @GameTest(environment = CALM, maxTicks = 900)
    public void wildDragonsHunt(GameTestHelper helper) {
        room(helper);
        Dragon dragon = born(helper, "ice_dragon", 2.0, 3.5);
        dragon.born(1, false, 30);
        dragon.setHunger(0);
        Mob pig = helper.spawn(EntityTypes.PIG, new Vec3(5.5, 1, 3.5));
        pig.setNoAi(true);
        helper.succeedWhen(() -> helper.assertTrue(!pig.isAlive() && dragon.hunger() > 0, "o porco tem " + pig.getHealth() + " e a fome é " + dragon.hunger() + ", alvo " + dragon.getTarget()));
    }

    /** O gado e os aldeões correm do dragão. */
    @GameTest(environment = CALM, maxTicks = 300)
    public void animalsFleeFromDragons(GameTestHelper helper) {
        room(helper);
        dragon(helper, Element.FIRE, 0, true, 10).setPos(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        Mob cow = helper.spawn(EntityTypes.COW, new Vec3(3.0, 1, 2.5));
        helper.succeedWhen(() -> {
            var fleeing = new boolean[1];
            try {
                var field = Mob.class.getDeclaredField("goalSelector");
                field.setAccessible(true);
                fleeing[0] = ((net.minecraft.world.entity.ai.goal.GoalSelector) field.get(cow)).getAvailableGoals().stream().anyMatch(goal -> goal.isRunning() && goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.AvoidEntityGoal<?>);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            helper.assertTrue(fleeing[0], "a vaca não fugiu");
        });
    }

    /** De noite ele dorme, e acorda com um golpe. */
    @GameTest(environment = NIGHT, maxTicks = 600)
    public void dragonsSleepAtNight(GameTestHelper helper) {
        room(helper);
        Dragon dragon = born(helper, "fire_dragon", 3.5, 3.5);
        dragon.born(0, true, 20);
        tranquil(dragon);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(dragon.isAsleep(), "não dormiu")).thenExecute(() -> {
            dragon.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0F);
            helper.assertFalse(dragon.isAsleep(), "não acordou");
        }).thenSucceed();
    }

    /** Montado, ele morde e sopra quando o cavaleiro manda. */
    @GameTest(environment = GUEST, maxTicks = 200)
    public void riddenDragonsBreatheOnCommand(GameTestHelper helper) {
        room(helper);
        Dragon dragon = puppet(helper, "lightning_dragon", 2.5, 3.5);
        dragon.born(0, true, 60);
        ServerPlayer owner = guest(helper, 6, 6);
        dragon.tame(owner);
        use(dragon, owner, ItemStack.EMPTY);
        dragon.setKeys(IceMount.KEY_BREATH | IceMount.KEY_STRIKE);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(dragon.isBreathing() && dragon.anim() == MowzAnim.DRAGON_BITE, "não obedeceu: " + dragon.isBreathing() + " " + dragon.anim())).thenExecute(() -> dragon.setKeys(0))
                .thenWaitUntil(() -> helper.assertFalse(dragon.isBreathing(), "não parou de soprar")).thenExecute(() -> leave(owner)).thenSucceed();
    }

    /** O chifre guarda o dragão e o devolve igual; a flauta chama para o chão o que voa. */
    @GameTest(environment = CALM)
    public void hornAndFluteCallDragons(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 2, 2);
        Dragon dragon = dragon(helper, Element.LIGHTNING, 2, true, 40);
        dragon.tame(owner);
        dragon.setNoGravity(true);
        call(dragon, "setFlying", true);
        ItemStack flute = new ItemStack(IceItems.DRAGON_FLUTE);
        flute.getItem().use(helper.getLevel(), owner, InteractionHand.MAIN_HAND);
        helper.assertFalse(dragon.isFlying() || dragon.isHovering(), "não desceu com a flauta");
        use(dragon, owner, new ItemStack(IceItems.DRAGON_HORN));
        ItemStack horn = owner.getMainHandItem();
        helper.assertTrue(dragon.isRemoved() && horn.has(DataComponents.ENTITY_DATA) && horn.has(DataComponents.CUSTOM_MODEL_DATA), "não entrou no chifre");
        BlockPos floor = helper.absolutePos(new BlockPos(4, 0, 4));
        horn.useOn(new net.minecraft.world.item.context.UseOnContext(owner, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(floor).add(0.0, 0.5, 0.0), Direction.UP, floor, false)));
        List<Dragon> freed = near(helper, Dragon.class);
        helper.assertTrue(freed.size() == 1 && freed.getFirst().getVariant() == 2 && freed.getFirst().days() == 40 && freed.getFirst().isFemale() && freed.getFirst().getOwnerReference().getUUID().equals(owner.getUUID()), "voltou outro: " + freed);
        helper.assertFalse(horn.has(DataComponents.ENTITY_DATA), "o chifre continua cheio");
        helper.succeed();
    }

    /** O crânio vai no chão ou na parede com o tamanho do dono dele, e volta à mão com a mesma idade. */
    @GameTest(environment = CALM)
    public void skullsAreTrophies(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 4, 4);
        ItemStack skull = IceItems.skull(Element.ICE, 110);
        BlockPos floor = helper.absolutePos(new BlockPos(3, 0, 3)), wall = helper.absolutePos(new BlockPos(3, 3, 7));
        skull.copy().useOn(new net.minecraft.world.item.context.UseOnContext(helper.getLevel(), owner, InteractionHand.MAIN_HAND, skull.copy(), new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(floor).add(0.0, 0.5, 0.0), Direction.UP, floor, false)) {});
        skull.copy().useOn(new net.minecraft.world.item.context.UseOnContext(helper.getLevel(), owner, InteractionHand.MAIN_HAND, skull.copy(), new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(wall).add(0.0, 0.0, -0.5), Direction.NORTH, wall, false)) {});
        List<Trophy> placed = near(helper, Trophy.class);
        helper.assertTrue(placed.size() == 2 && placed.stream().filter(Trophy::isOnWall).count() == 1 && placed.stream().allMatch(trophy -> trophy.days() == 110 && trophy.head() == Trophy.Head.ICE_DRAGON), "os crânios: " + placed);
        placed.getFirst().hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(owner), 1.0F);
        List<ItemEntity> back = near(helper, ItemEntity.class);
        helper.assertTrue(placed.getFirst().isRemoved() && back.size() == 1 && back.getFirst().getItem().getOrDefault(IceItems.DRAGON_AGE, 0) == 110, "não voltou à mão: " + back);
        helper.succeed();
    }

    /** O chão estragado pelo sopro volta ao que era, o dos covis não; as moedas se empilham e rendem o dobro das camadas. */
    @GameTest(environment = CALM)
    public void dragonBlocksBehave(GameTestHelper helper) {
        room(helper);
        var level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockState[][] table = {{Blocks.GRASS_BLOCK.defaultBlockState()}, {Blocks.COARSE_DIRT.defaultBlockState()}, {Blocks.ANDESITE.defaultBlockState()}, {Blocks.COBBLESTONE.defaultBlockState()}, {Blocks.GRAVEL.defaultBlockState()}, {Blocks.DIRT_PATH.defaultBlockState()}};
        Item[] kinds = {Items.GRASS_BLOCK, Items.DIRT, Items.STONE, Items.COBBLESTONE, Items.GRAVEL, Items.DIRT_PATH};
        for (Element element : Element.values()) for (int i = 0; i < table.length; i++) {
            BlockState spoiled = DragonBreath.spoiled(element, table[i][0]);
            if (!spoiled.getBlock().toString().contains(element.ground) || !spoiled.getValue(IceBlocks.REVERTS)) wrong.add(element + ": " + table[i][0] + " virou " + spoiled);
            level.setBlock(pos, spoiled, 2);
            for (int n = 0; n < 5000 && level.getBlockState(pos).is(spoiled.getBlock()); n++) level.getBlockState(pos).randomTick(level, pos, level.getRandom());
            if (!level.getBlockState(pos).getBlock().asItem().equals(kinds[i])) wrong.add(spoiled + " voltou como " + level.getBlockState(pos));
        }
        if (!DragonBreath.spoiled(Element.FIRE, Blocks.OAK_LOG.defaultBlockState()).is(IceBlocks.ASH) || !DragonBreath.spoiled(Element.ICE, Blocks.OAK_PLANKS.defaultBlockState()).is(IceBlocks.FROZEN_SPLINTERS)) wrong.add("a madeira");
        Item[] coins = {Items.GOLD_NUGGET, Items.IRON_NUGGET, Items.COPPER_NUGGET};
        for (Element element : Element.values()) for (int layers = 1; layers <= 8; layers++) {
            BlockState pile = IceBlocks.PILES.get(element).defaultBlockState().setValue(IceBlocks.Pile.LAYERS, layers);
            List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(pile, level, pos, null, null, ItemStack.EMPTY);
            if (drops.size() != 1 || !drops.getFirst().is(coins[element.ordinal()]) || drops.getFirst().getCount() != layers * 2) wrong.add(pile + " deu " + drops);
        }
        BlockState spikes = IceBlocks.DRAGON_ICE_SPIKES.defaultBlockState();
        Mob cow = dummy(helper, 5, 5);
        Dragon ice = dragon(helper, Element.ICE, 0, true, 5);
        spikes.getBlock().stepOn(level, pos, spikes, cow);
        spikes.getBlock().stepOn(level, pos, spikes, ice);
        if (cow.getHealth() >= cow.getMaxHealth() || ice.getHealth() < ice.getMaxHealth()) wrong.add("os espinhos: " + cow.getHealth() + " " + ice.getHealth());
        level.setBlock(pos.below(), Blocks.SAND.defaultBlockState(), 2);
        if (!IceBlocks.LILIES.get(Element.FIRE).defaultBlockState().canSurvive(level, pos) || IceBlocks.LILIES.get(Element.ICE).defaultBlockState().canSurvive(level, pos)) wrong.add("os lírios na areia");
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** Todas as receitas dos dragões foram entendidas pelo jogo. */
    @GameTest(environment = CALM)
    public void dragonRecipesExist(GameTestHelper helper) {
        List<String> all = new ArrayList<>(List.of("dragon_flute", "dragon_horn", "dragon_staff", "dragon_meal", "sickly_dragon_meal", "dragon_nest", "dragon_ice", "dragon_ice_spikes", "fire_stew", "frost_stew", "lightning_stew", "ash", "charcoal_from_ash", "gravel_from_crackled_blocks", "blue_ice_from_dragon_ice", "gold_pile", "silver_pile", "copper_pile", "stick_from_smelting_frozen_splinters", "grass_block_from_smelting_frozen_grass"));
        for (String metal : new String[] {"iron", "copper", "golden", "diamond"}) for (String piece : new String[] {"head", "neck", "body", "tail"}) all.add(metal + "_dragon_armor_" + piece);
        all.removeIf(id -> helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MysticalCreatures.id(id))).isPresent());
        helper.assertTrue(all.isEmpty(), "faltam as receitas " + all);
        helper.succeed();
    }
}
