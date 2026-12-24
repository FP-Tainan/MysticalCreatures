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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.moc.BigGolem;
import net.mysticalcreatures.entity.moc.MocCreature;
import net.mysticalcreatures.entity.moc.MocEgg;
import net.mysticalcreatures.entity.moc.MocMount;
import net.mysticalcreatures.entity.moc.Ogre;
import net.mysticalcreatures.entity.moc.Scorpion;
import net.mysticalcreatures.entity.moc.ThrownRock;
import net.mysticalcreatures.entity.moc.Werewolf;
import net.mysticalcreatures.entity.moc.Wyvern;
import net.mysticalcreatures.item.MocItems;

/** As 14 criaturas do Mo'Creatures (fatia 15): números, golpes, domas, ovos e itens. */
public class MocGameTest {
    private static final String CALM = "mysticalcreatures:moc", NIGHT = "mysticalcreatures:moc_night", GOLEM = "mysticalcreatures:moc_golem", ITEMS = "mysticalcreatures:moc_items";

    /** Uma caixa de pedra fechada, para ninguém visitar a prova vizinha nem pegar sol. */
    private static void room(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                boolean wall = x == 0 || z == 0 || x == 7 || z == 7;
                for (int y = 0; y <= 7; y++) helper.setBlock(new BlockPos(x, y, z), wall || y == 0 || y == 7 ? Blocks.OBSIDIAN : Blocks.AIR);
            }
        }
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

    private static List<ItemStack> loot(GameTestHelper helper, LivingEntity mob, String table, Player killer) {
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, mob).withParameter(LootContextParams.ORIGIN, mob.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().playerAttack(killer)).withParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer).create(LootContextParamSets.ENTITY);
        List<ItemStack> all = new ArrayList<>();
        var loot = helper.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/" + table)));
        // a quantidade zero vem como pilha vazia, que o jogo não larga
        for (int i = 0; i < 400; i++) loot.getRandomItems(params).stream().filter(stack -> !stack.isEmpty()).forEach(all::add);
        return all;
    }

    // ---------------------------------------------------------------- números

    @GameTest(environment = CALM)
    public void numbersMatchTheOriginal(GameTestHelper helper) {
        // vida, dano, velocidade, largura, altura
        Object[][] table = {{"green_ogre", 35.0, 3.0, 0.25, 1.9, 3.0}, {"cave_ogre", 50.0, 3.0, 0.25, 1.9, 3.0}, {"fire_ogre", 35.0, 3.0, 0.25, 1.9, 3.0}, {"wraith", 10.0, 3.0, 0.25, 1.5, 1.5},
                {"flame_wraith", 15.0, 3.0, 0.25, 1.5, 1.5}, {"hell_rat", 20.0, 3.0, 0.3, 0.7, 0.7}, {"mini_golem", 15.0, 2.0, 0.25, 1.0, 1.0}, {"silver_skeleton", 25.0, 2.0, 0.2, 0.9, 1.4},
                {"big_golem", 50.0, 2.0, 0.15, 1.5, 4.0}, {"ent", 40.0, 3.0, 0.2, 1.4, 7.0}, {"manticore", 40.0, 6.0, 0.4, 1.4, 1.6}, {"scorpion", 18.0, 3.0, 0.3, 1.4, 0.9}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            if (!(mob instanceof MocCreature)) wrong.add(row[0] + ": classe");
            double[] got = {mob.getMaxHealth(), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getBbWidth(), mob.getBbHeight()};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            mob.discard();
        }
        for (String id : List.of("flame_wraith", "hell_rat", "fire_ogre", "manticore")) if (!Kind.byId(id).type().fireImmune()) wrong.add(id + " queima");
        // cada serpe com a vida e o dano dela, e o tamanho pela idade
        Wyvern wyvern = still(helper, "wyvern", 3.5, 3.5);
        double[][] types = {{0, 40, 5}, {Wyvern.MOTHER, 80, 12}, {Wyvern.UNDEAD, 60, 8}, {Wyvern.LIGHT, 60, 8}, {Wyvern.DARK, 60, 8}, {11, 40, 5}};
        for (double[] type : types) {
            wyvern.setVariant((int) type[0]);
            wyvern.applyType();
            if (wyvern.getMaxHealth() != type[1] || wyvern.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) != type[2]) wrong.add("serpe " + (int) type[0]);
        }
        wyvern.setGrowth(50, false);
        if (Math.abs(wyvern.getBbWidth() - 0.95) > 1.0E-3) wrong.add("serpe de idade 50 com largura " + wyvern.getBbWidth());
        wyvern.discard();
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    // ---------------------------------------------------------------- monstros

    @GameTest(environment = CALM, maxTicks = 60)
    public void ogreSmashHurtsAndBreaksWeakBlocks(GameTestHelper helper) {
        room(helper);
        Ogre ogre = born(helper, "green_ogre", 3.5, 3.5);
        ogre.removeFreeWill();
        Mob pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(5, 1, 3));
        Creature other = still(helper, "cave_ogre", 1.8, 5.5);
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.DIRT);
        ogre.startSmash();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "a pancada não feriu o porco");
            helper.assertTrue(other.getHealth() == other.getMaxHealth(), "a pancada feriu outro ogro");
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 1, 1));
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(3, 0, 3));
            helper.succeed();
        });
    }

    @GameTest(environment = NIGHT)
    public void onlySilverReallyHurtsTheWolf(GameTestHelper helper) {
        Werewolf wolf = still(helper, "werewolf", 3.5, 3.5);
        Player player = player(helper, 2, 2);
        ServerLevel level = helper.getLevel();
        wolf.setHuman(false);
        float[] expected = {1.0F, 10.0F, 4.0F};
        ItemStack[] weapons = {new ItemStack(Items.DIAMOND_SWORD), new ItemStack(MocItems.SILVER_SWORD), ItemStack.EMPTY};
        for (int i = 0; i < weapons.length; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, weapons[i]);
            wolf.setHealth(40.0F);
            wolf.damageCooldownTime = 0;
            wolf.hurtServer(level, level.damageSources().playerAttack(player), i == 2 ? 4.0F : 7.0F);
            helper.assertTrue(Math.abs(40.0F - wolf.getHealth() - expected[i]) < 0.01F, "golpe " + i + " tirou " + (40.0F - wolf.getHealth()));
        }
        // de dia ele é gente: 15 de vida, não ataca e o golpe comum vale
        wolf.finishChange(level);
        helper.assertTrue(wolf.isHuman() && wolf.getMaxHealth() == 15.0F && !wolf.canAttack(player), "a forma humana");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        wolf.damageCooldownTime = 0;
        wolf.hurtServer(level, level.damageSources().playerAttack(player), 7.0F);
        helper.assertTrue(wolf.getHealth() == 8.0F, "a pessoa ficou com " + wolf.getHealth());
        wolf.finishChange(level);
        helper.assertTrue(!wolf.isHuman() && wolf.getMaxHealth() == 40.0F, "a volta a lobo");
        helper.succeed();
    }

    @GameTest(environment = NIGHT, maxTicks = 300)
    public void werewolfChangesByNight(GameTestHelper helper) {
        room(helper);
        Werewolf wolf = born(helper, "werewolf", 3.5, 3.5);
        wolf.setHuman(true);
        wolf.startChange();
        helper.succeedWhen(() -> {
            helper.assertTrue(!wolf.isChanging() && !wolf.isHuman(), "ainda não virou lobo");
            helper.assertTrue(wolf.isAlive(), "a virada matou");
        });
    }

    /** O bloco que ele ergue é sorteado em volta dos pés: no meio da sala, quase todo sorteio cai em chão de pedra. */
    @GameTest(environment = NIGHT, maxTicks = 1200)
    public void miniGolemThrowsRocks(GameTestHelper helper) {
        room(helper);
        for (int x = 1; x < 7; x++) for (int z = 1; z < 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.COBBLESTONE);
        for (int x = 1; x < 7; x++) for (int z = 1; z < 7; z++) helper.setBlock(new BlockPos(x, -1, z), Blocks.OBSIDIAN);
        Creature golem = born(helper, "mini_golem", 3.5, 3.5);
        golem.removeFreeWill();
        Mob pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 1, 6));
        pig.setSilent(true);
        helper.onEachTick(() -> golem.setTarget(pig));
        boolean[] held = new boolean[1];
        helper.succeedWhen(() -> {
            held[0] |= near(helper, ThrownRock.class).stream().anyMatch(rock -> rock.behavior() == ThrownRock.HELD);
            helper.assertTrue(held[0], "não ergueu nenhum bloco");
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "a pedra não acertou o porco");
        });
    }

    @GameTest(environment = GOLEM, maxTicks = 1200)
    public void bigGolemAssemblesAndShrugsOffHits(GameTestHelper helper) {
        room(helper);
        BigGolem golem = born(helper, "big_golem", 3.5, 3.5);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(golem.state() == BigGolem.ASLEEP && golem.isMissingCubes(), "nasceu montado");
        ServerPlayer guest = guest(helper, 1.5, 1.5);
        guest.getAbilities().invulnerable = true;
        boolean[] done = new boolean[1];
        // os blocos vêm ao acaso da redondeza: com a maior parte do corpo montada sozinha, o que faltar entra de uma vez
        helper.runAfterDelay(900, () -> {
            if (done[0]) return;
            int[] cubes = golem.cubes();
            int came = 0;
            for (int cube : cubes) if (cube != BigGolem.EMPTY) came++;
            if (came < 12) return;
            for (int slot = 0; slot < cubes.length; slot++) if (cubes[slot] == BigGolem.EMPTY) golem.setCube(slot, 0);
        });
        helper.onEachTick(() -> {
            if (done[0] || golem.isMissingCubes() || golem.state() <= BigGolem.ASSEMBLING) return;
            done[0] = true;
            for (int cube : golem.cubes()) helper.assertTrue(cube >= 0 && cube < 28, "bloco " + cube);
            // inteiro e de peito fechado, o golpe não tira vida
            golem.setHealth(50.0F);
            golem.damageCooldownTime = 0;
            golem.hurtServer(level, level.damageSources().playerAttack(guest), 9.0F);
            helper.assertTrue(golem.getHealth() == 50.0F, "o golpe entrou: " + golem.getHealth());
            // sem o peito, o golpe entra, até 5
            for (int slot = 0; slot < 4; slot++) golem.setCube(slot, BigGolem.EMPTY);
            golem.damageCooldownTime = 0;
            golem.hurtServer(level, level.damageSources().playerAttack(guest), 9.0F);
            helper.assertTrue(golem.getHealth() == 45.0F, "o golpe no peito aberto deixou " + golem.getHealth());
            // agonizando, ele se desfaz em 7 segundos
            golem.setState(BigGolem.DYING);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(done[0], "não se montou: " + java.util.Arrays.toString(golem.cubes()) + " estado " + golem.state());
            helper.assertTrue(golem.isRemoved(), "não explodiu");
            leave(guest);
        });
    }

    @GameTest(environment = CALM)
    public void entOnlyFearsAxesAndFire(GameTestHelper helper) {
        Creature ent = still(helper, "ent", 3.5, 3.5);
        Player player = player(helper, 2, 2);
        ServerLevel level = helper.getLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        ent.hurtServer(level, level.damageSources().playerAttack(player), 7.0F);
        helper.assertTrue(ent.getHealth() == 40.0F, "a espada feriu o ent");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        ent.hurtServer(level, level.damageSources().playerAttack(player), 9.0F);
        helper.assertTrue(ent.getHealth() == 31.0F, "o machado deixou " + ent.getHealth());
        ent.damageCooldownTime = 0;
        ent.hurtServer(level, level.damageSources().inFire(), 1.0F);
        helper.assertTrue(ent.getHealth() == 30.0F, "o fogo deixou " + ent.getHealth());
        Set<Item> drops = new HashSet<>();
        ent.setVariant(1);
        for (ItemStack stack : loot(helper, ent, "moc/ent_birch", player)) {
            drops.add(stack.getItem());
            helper.assertTrue(stack.getCount() >= 4 && stack.getCount() <= 15, "caiu " + stack);
        }
        helper.assertTrue(drops.equals(Set.of(Items.BIRCH_LOG, Items.STICK, Items.BIRCH_SAPLING)), "o ent de bétula deixou " + drops);
        helper.succeed();
    }

    @GameTest(environment = NIGHT)
    public void hellRatsCallThePack(GameTestHelper helper) {
        Creature first = born(helper, "hell_rat", 2.5, 2.5), second = born(helper, "hell_rat", 5.5, 5.5);
        Mob zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 5));
        first.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 1.0F);
        helper.assertTrue(first.getTarget() == zombie && second.getTarget() == zombie, "a matilha não veio");
        helper.succeed();
    }

    @GameTest(environment = NIGHT, maxTicks = 400)
    public void wraithsHover(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        MocCreature wraith = born(helper, "wraith", 3.5, 3.5);
        helper.assertTrue(wraith.getMaxHealth() == 10.0F, "vida");
        helper.succeedWhen(() -> helper.assertTrue(wraith.distanceToFloor() >= 2 && !wraith.onGround(), "a aparição não subiu: " + wraith.distanceToFloor()));
    }

    // ---------------------------------------------------------------- montarias

    @GameTest(environment = CALM)
    public void wyvernObeysItsOwner(GameTestHelper helper) {
        Wyvern wyvern = still(helper, "wyvern", 3.5, 3.5);
        Player owner = player(helper, 2, 2), stranger = player(helper, 5, 5);
        wyvern.setVariant(0);
        wyvern.setGrowth(120, true);
        wyvern.tame(owner);
        use(wyvern, stranger, new ItemStack(Items.SADDLE));
        helper.assertTrue(!wyvern.isSaddled(), "o estranho pôs a sela");
        use(wyvern, owner, new ItemStack(MocItems.WHIP));
        helper.assertTrue(wyvern.isOrderedToSit(), "o chicote não a fez sentar");
        use(wyvern, owner, new ItemStack(MocItems.WHIP));
        helper.assertTrue(!wyvern.isOrderedToSit(), "o chicote não a fez levantar");
        use(wyvern, owner, new ItemStack(Items.SADDLE));
        use(wyvern, owner, new ItemStack(Items.CHEST));
        use(wyvern, owner, new ItemStack(Items.DIAMOND_HORSE_ARMOR));
        helper.assertTrue(wyvern.isSaddled() && wyvern.hasChest() && wyvern.getArmorValue() == 11, "sela, baú e armadura: " + wyvern.getArmorValue());
        wyvern.chest().setItem(3, new ItemStack(Items.EMERALD, 5));
        // salva e volta igual
        try (var problems = new net.minecraft.util.ProblemReporter.ScopedCollector(com.mojang.logging.LogUtils.getLogger())) {
            var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(problems, helper.getLevel().registryAccess());
            wyvern.saveWithoutId(output);
            Wyvern copy = still(helper, "wyvern", 5.5, 5.5);
            copy.load(net.minecraft.world.level.storage.TagValueInput.create(problems, helper.getLevel().registryAccess(), output.buildResult()));
            helper.assertTrue(copy.isSaddled() && copy.hasChest() && copy.armorKind() == 3 && copy.getVariant() == 0, "a serpe voltou do disco sem o que vestia");
            helper.assertTrue(copy.getAge() == 120 && copy.isAdult(), "a serpe voltou do disco com a idade " + copy.getAge());
            helper.assertTrue(wyvern.getOwnerReference().equals(copy.getOwnerReference()), "a serpe voltou do disco sem dono");
            helper.assertTrue(copy.chest().getItem(3).getCount() == 5, "a serpe voltou do disco com o baú " + copy.chest().getItems());
            copy.discard();
        }
        // montar tira do chão quem estava sentada, e o dono comanda
        use(wyvern, owner, ItemStack.EMPTY);
        helper.assertTrue(owner.getVehicle() == wyvern && wyvern.getControllingPassenger() == owner, "o dono não montou");
        owner.stopRiding();
        ServerLevel level = helper.getLevel();
        wyvern.hurtServer(level, level.damageSources().playerAttack(stranger), 5.0F);
        helper.assertTrue(wyvern.getHealth() == wyvern.getMaxHealth(), "o estranho feriu a serpe mansa");
        wyvern.kill(level);
        List<Item> drops = near(helper, ItemEntity.class).stream().map(item -> item.getItem().getItem()).toList();
        helper.assertTrue(drops.containsAll(List.of(Items.SADDLE, Items.CHEST, Items.DIAMOND_HORSE_ARMOR, Items.EMERALD)), "ficou no chão " + drops);
        helper.succeed();
    }

    @GameTest(environment = CALM, maxTicks = 160)
    public void essenceChangesTheMotherWyvern(GameTestHelper helper) {
        Wyvern mother = born(helper, "wyvern", 3.5, 3.5);
        mother.removeFreeWill();
        Player owner = player(helper, 2, 2);
        mother.setVariant(Wyvern.MOTHER);
        mother.setGrowth(180, true);
        mother.tame(owner);
        helper.assertTrue(mother.getMaxHealth() == 80.0F, "a mãe tem " + mother.getMaxHealth());
        use(mother, owner, new ItemStack(MocItems.ESSENCE_DARKNESS));
        helper.assertTrue(owner.getMainHandItem().is(Items.GLASS_BOTTLE), "o frasco não voltou");
        helper.succeedWhen(() -> helper.assertTrue(mother.getVariant() == Wyvern.DARK && mother.getMaxHealth() == 60.0F, "não virou das trevas"));
    }

    @GameTest(environment = CALM)
    public void commonWyvernLaysWithLight(GameTestHelper helper) {
        Wyvern wyvern = still(helper, "wyvern", 3.5, 3.5);
        Player owner = player(helper, 2, 2);
        wyvern.setVariant(2);
        wyvern.setGrowth(120, true);
        wyvern.tame(owner);
        use(wyvern, owner, new ItemStack(MocItems.ESSENCE_LIGHT));
        List<MocEgg> eggs = near(helper, MocEgg.class);
        helper.assertTrue(eggs.size() == 1 && eggs.getFirst().species() == MocEgg.WYVERN && eggs.getFirst().variant() == 2, "ovos: " + eggs);
        helper.succeed();
    }

    @GameTest(environment = ITEMS)
    public void eggsHatchTame(GameTestHelper helper) {
        ServerPlayer guest = guest(helper, 2, 2);
        List<String> wrong = new ArrayList<>();
        for (int species = 0; species < MocEgg.CREATURES.length; species++) {
            MocEgg egg = MocEgg.lay(helper.getLevel(), helper.absoluteVec(new Vec3(4, 1, 4)), species, 1);
            helper.assertTrue(egg.asItem().is(MocItems.EGGS.get(species)) && egg.asItem().get(MocItems.EGG_VARIANT) == 1, "o item do ovo " + species);
            for (int i = 0; i < MocEgg.HATCH; i++) egg.hatchStep(helper.getLevel());
            List<MocMount> babies = near(helper, MocMount.class);
            if (!egg.isRemoved() || babies.size() != 1) wrong.add(MocEgg.CREATURES[species] + ": " + babies.size() + " filhotes");
            for (MocMount baby : babies) {
                if (!baby.kind().id.equals(MocEgg.CREATURES[species]) || baby.getVariant() != 1 || baby.getAge() != MocMount.HATCH_AGE || baby.isAdult() || !baby.isOwnedBy(guest)) wrong.add(MocEgg.CREATURES[species] + ": filhote errado");
                if (baby.getHealth() != baby.getMaxHealth()) wrong.add(MocEgg.CREATURES[species] + ": vida " + baby.getHealth());
                baby.discard();
            }
        }
        leave(guest);
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void scorpionMotherAndBabies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // nem toda mãe solta filhotes (de zero a quatro): seis mães bastam
        for (int i = 0; i < 6; i++) {
            Scorpion mother = still(helper, "scorpion", 3.5, 3.5);
            mother.setVariant(Scorpion.CAVE);
            mother.setBabies(true);
            mother.kill(level);
        }
        List<Scorpion> babies = near(helper, Scorpion.class).stream().filter(scorpion -> !scorpion.isAdult()).toList();
        helper.assertTrue(!babies.isEmpty() && babies.size() <= 24 && babies.stream().allMatch(baby -> baby.getVariant() == Scorpion.CAVE && baby.getAge() == 20 && !baby.isTame()), "filhotes: " + babies.size());
        Scorpion baby = babies.getFirst();
        Player player = player(helper, 2, 2);
        use(baby, player, ItemStack.EMPTY);
        helper.assertTrue(baby.carrier() == null || baby.isOwnedBy(player), "levado sem dono");
        helper.assertTrue(baby.isOwnedBy(player), "pegar o filhote não o domou");
        helper.assertTrue(baby.variantLootTable().identifier().getPath().equals("entities/scorpion_baby"), "saque do filhote: " + baby.variantLootTable());
        helper.succeed();
    }

    // ---------------------------------------------------------------- itens

    @GameTest(environment = CALM)
    public void dropsFollowTheKind(GameTestHelper helper) {
        Creature mob = still(helper, "manticore", 3.5, 3.5);
        Player player = player(helper, 2, 2);
        Object[][] table = {{"green_ogre", Set.of(Items.OBSIDIAN)}, {"cave_ogre", Set.of(Items.DIAMOND)}, {"fire_ogre", Set.of(MocItems.HEART_OF_FIRE, Items.FIRE_CHARGE)}, {"wraith", Set.of(Items.GUNPOWDER, MocItems.HEART_OF_DARKNESS)},
                {"flame_wraith", Set.of(Items.REDSTONE)}, {"hell_rat", Set.of(Items.REDSTONE, Items.FIRE_CHARGE)}, {"mini_golem", Set.of()}, {"big_golem", Set.of()}, {"silver_skeleton", Set.of(Items.BONE, MocItems.SILVER_SWORD, MocItems.HEART_OF_UNDEAD)},
                {"moc/manticore_frost", Set.of(MocItems.EGGS.get(MocEgg.MANTICORE), MocItems.STINGS.get(3), MocItems.CHITINS.get(3), MocItems.BIG_CAT_CLAW)}, {"manticore_tame", Set.of(MocItems.BIG_CAT_CLAW)},
                {"moc/scorpion_nether", Set.of(MocItems.STINGS.get(2), MocItems.CHITINS.get(2))}, {"moc/scorpion_undead", Set.of(Items.ROTTEN_FLESH)}, {"scorpion_baby", Set.of(Items.STRING)}, {"moc/wyvern_sea", Set.of(MocItems.EGGS.get(MocEgg.WYVERN))}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Set<Item> got = new HashSet<>();
            for (ItemStack stack : loot(helper, mob, (String) row[0], player)) {
                got.add(stack.getItem());
                Integer variant = stack.get(MocItems.EGG_VARIANT);
                if (variant != null && variant != (((String) row[0]).endsWith("sea") ? 11 : 2)) wrong.add(row[0] + ": ovo " + variant);
            }
            if (!got.equals(row[1])) wrong.add(row[0] + " deixou " + got);
        }
        int human = loot(helper, mob, "werewolf_human", player).size(), wolf = loot(helper, mob, "werewolf", player).size();
        if (human != 800 || wolf != 800) wrong.add("lobisomem: " + human + " e " + wolf);
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void scorpionGearWorks(GameTestHelper helper) {
        Player player = player(helper, 2, 2);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        var effects = List.of(MobEffects.REGENERATION, MobEffects.NIGHT_VISION, MobEffects.FIRE_RESISTANCE, MobEffects.WATER_BREATHING);
        for (int set = 0; set < 4; set++) {
            for (int i = 0; i < 4; i++) player.setItemSlot(slots[i], new ItemStack(MocItems.ARMORS.get(set).get(i)));
            player.tickCount = 50;
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            chest.getItem().inventoryTick(chest, helper.getLevel(), player, EquipmentSlot.CHEST);
            helper.assertTrue(!player.hasEffect(effects.get(set)), "o conjunto " + set + " faz efeito sem as botas");
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(MocItems.ARMORS.get(set).get(3)));
            chest.getItem().inventoryTick(chest, helper.getLevel(), player, EquipmentSlot.CHEST);
            helper.assertTrue(player.hasEffect(effects.get(set)), "o conjunto " + set + " não faz efeito");
            double armor = 0.0;
            for (int i = 0; i < 4; i++) armor += new ItemStack(MocItems.ARMORS.get(set).get(i)).get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).compute(Attributes.ARMOR, 0.0, slots[i]);
            helper.assertTrue(armor == 15.0, "armadura do conjunto " + set + ": " + armor);
        }
        Mob pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(4, 1, 4));
        var hits = List.of(MobEffects.POISON, MobEffects.NAUSEA, MobEffects.SLOWNESS);
        int[] swords = {0, 1, 3};
        for (int i = 0; i < swords.length; i++) {
            ItemStack sword = new ItemStack(MocItems.SWORDS.get(swords[i])), sting = new ItemStack(MocItems.STINGS.get(swords[i]));
            sword.hurtEnemy(pig, player);
            helper.assertTrue(pig.hasEffect(hits.get(i)), "a espada " + swords[i]);
            pig.removeAllEffects();
            sting.hurtEnemy(pig, player);
            helper.assertTrue(pig.hasEffect(hits.get(i)), "o ferrão " + swords[i]);
        }
        new ItemStack(MocItems.SWORDS.get(2)).hurtEnemy(pig, player);
        helper.assertTrue(pig.isOnFire(), "a espada do Nether não pôs fogo");
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void whipCrackSeatsEveryPet(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        Player owner = player(helper, 2, 2);
        List<MocMount> pets = new ArrayList<>();
        for (String id : List.of("wyvern", "manticore", "scorpion")) {
            MocMount pet = still(helper, id, 2.5 + pets.size() * 1.5, 5);
            pet.tame(owner);
            pets.add(pet);
        }
        MocMount wild = still(helper, "manticore", 6, 2);
        ItemStack whip = new ItemStack(MocItems.WHIP);
        owner.setItemInHand(InteractionHand.MAIN_HAND, whip);
        BlockPos floor = helper.absolutePos(new BlockPos(3, 0, 2));
        whip.useOn(new net.minecraft.world.item.context.UseOnContext(owner, InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(floor), net.minecraft.core.Direction.UP, floor, false)));
        helper.assertTrue(pets.stream().allMatch(MocMount::isOrderedToSit) && !wild.isOrderedToSit(), "nem todas sentaram");
        helper.assertTrue(whip.getDamageValue() == 1, "o chicote não gastou");
        helper.succeed();
    }
}
