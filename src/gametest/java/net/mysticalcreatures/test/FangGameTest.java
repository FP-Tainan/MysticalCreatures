package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.RandomizableContainer;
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
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.fangs.AcidCloud;
import net.mysticalcreatures.entity.fangs.AcidSplit;
import net.mysticalcreatures.entity.fangs.CarnivorousPlant;
import net.mysticalcreatures.entity.fangs.ClawHook;
import net.mysticalcreatures.entity.fangs.DartGoblin;
import net.mysticalcreatures.entity.fangs.DirtGolem;
import net.mysticalcreatures.entity.fangs.EvilBat;
import net.mysticalcreatures.entity.fangs.FangCreature;
import net.mysticalcreatures.entity.fangs.FangEffects;
import net.mysticalcreatures.entity.fangs.FangGoblin;
import net.mysticalcreatures.entity.fangs.FangImp;
import net.mysticalcreatures.entity.fangs.FireGhost;
import net.mysticalcreatures.entity.fangs.FrozenBox;
import net.mysticalcreatures.entity.fangs.GiantFeather;
import net.mysticalcreatures.entity.fangs.Hobgoblin;
import net.mysticalcreatures.entity.fangs.Mimic;
import net.mysticalcreatures.entity.fangs.Owlbear;
import net.mysticalcreatures.entity.fangs.PoisonousDart;
import net.mysticalcreatures.entity.fangs.PurpleWorm;
import net.mysticalcreatures.entity.fangs.ThrownEvilEye;
import net.mysticalcreatures.entity.fangs.ThrownPitchfork;
import net.mysticalcreatures.entity.fangs.WormArm;
import net.mysticalcreatures.entity.fangs.WormPart;
import net.mysticalcreatures.item.FangItems;
import net.mysticalcreatures.world.WildBeasts;

/** As 15 criaturas do Fangs n' Claws (fatia 16): números, golpes, truques, efeitos e itens. */
public class FangGameTest {
    private static final String CALM = "mysticalcreatures:fangs", NIGHT = "mysticalcreatures:fangs_night", WORM = "mysticalcreatures:fangs_worm", SPIT = "mysticalcreatures:fangs_spit", REGION = "mysticalcreatures:fangs_region", ITEMS = "mysticalcreatures:fangs_items",
            MIMIC = "mysticalcreatures:fangs_mimic";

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

    // ---------------------------------------------------------------- números

    @GameTest(environment = CALM)
    public void numbersMatchTheOriginal(GameTestHelper helper) {
        // vida, dano, velocidade, armadura, largura, altura
        Object[][] table = {{"hobgoblin", 60.0, 5.0, 0.15, 5.0, 1.95, 2.95}, {"cave_cyclops", 60.0, 5.0, 0.15, 5.0, 1.95, 2.95}, {"hell_hobgoblin", 70.0, 6.0, 0.15, 5.0, 1.95, 2.95},
                {"dirt_golem", 80.0, 12.0, 0.18, 0.0, 1.95, 2.6}, {"ice_golem", 80.0, 12.0, 0.18, 0.0, 1.95, 2.6}, {"fang_goblin", 10.0, 3.0, 0.28, 0.0, 0.6, 1.4}, {"dart_goblin", 8.0, 2.0, 0.28, 0.0, 0.6, 1.4},
                {"fang_imp", 8.0, 4.0, 0.3, 0.0, 0.5, 1.2}, {"owlbear", 100.0, 10.0, 0.2, 10.0, 1.95, 1.95}, {"shrike", 100.0, 10.0, 0.2, 10.0, 1.95, 1.95}, {"evil_bat", 6.0, 3.0, 0.0, 0.0, 0.5, 0.9},
                {"fire_ghost", 18.0, 3.0, 0.0, 0.0, 0.8, 1.6}, {"mimic", 30.0, 4.0, 0.25, 0.0, 0.9, 0.9}, {"carnivorous_plant", 20.0, 5.0, 0.0, 0.0, 0.9, 1.6}, {"purple_worm", 300.0, 16.0, 0.0, 20.0, 3.0, 5.0}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            if (!(mob instanceof FangCreature)) wrong.add(row[0] + ": classe");
            double[] got = {mob.getMaxHealth(), mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), mob.getAttributeBaseValue(Attributes.ARMOR), mob.getBbWidth(), mob.getBbHeight()};
            for (int i = 0; i < got.length; i++) if (Math.abs(got[i] - (double) row[i + 1]) > 1.0E-3) wrong.add(row[0] + "[" + i + "] = " + got[i]);
            mob.discard();
        }
        for (String id : List.of("hell_hobgoblin", "fang_imp", "fire_ghost", "purple_worm")) if (!Kind.byId(id).type().fireImmune()) wrong.add(id + " queima");
        // o filhote e o broto têm os números deles, e voltam ao crescer
        for (String id : List.of("owlbear", "shrike")) {
            Owlbear cub = still(helper, id, 3.5, 3.5);
            cub.setVariant(Owlbear.CUB);
            if (cub.getMaxHealth() != 12.0F || cub.getHealth() != 12.0F || cub.getArmorValue() != 0 || Math.abs(cub.getBbHeight() - 0.9) > 1.0E-3 || !cub.isBaby()) wrong.add(id + " filhote: " + cub.getMaxHealth() + ", altura " + cub.getBbHeight());
            cub.growUp();
            if (cub.getMaxHealth() != 100.0F || cub.getHealth() != 100.0F || Math.abs(cub.getBbHeight() - 1.95) > 1.0E-3 || cub.isBaby()) wrong.add(id + " crescido: " + cub.getMaxHealth() + ", altura " + cub.getBbHeight());
            cub.discard();
        }
        CarnivorousPlant sprout = still(helper, "carnivorous_plant", 3.5, 3.5);
        sprout.setVariant(CarnivorousPlant.SPROUT);
        if (sprout.getMaxHealth() != 8.0F || Math.abs(sprout.getBbHeight() - 0.4) > 1.0E-3) wrong.add("broto: " + sprout.getMaxHealth());
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void lootMatchesTheOriginal(GameTestHelper helper) {
        Player killer = player(helper, 2, 2);
        Object[][] table = {{"hobgoblin", "hobgoblin", Set.of(FangItems.VILE_FAT, FangItems.HEAVY_CLAW)}, {"dirt_golem", "ice_golem", Set.of(FangItems.TOTEM_OF_FROST)}, {"fang_imp", "fang_imp", Set.of(Items.GOLD_NUGGET, FangItems.FIRE_PITCHFORK)},
                {"owlbear", "owlbear", Set.of(FangItems.HEAVY_CLAW, FangItems.GIANT_FEATHER, FangItems.OWLBEAR_MEAT)}, {"evil_bat", "evil_bat", Set.of(FangItems.EVIL_EYE)},
                {"fire_ghost", "fire_ghost", Set.of(FangItems.SPECTRAL_ESSENCE, Items.COAL)}, {"carnivorous_plant", "fangs/carnivorous_plant", Set.of(FangItems.CARNIVOROUS_PLANT_SPROUT)},
                {"carnivorous_plant", "fangs/carnivorous_plant_sprout", Set.of()}, {"mimic", "mimic", Set.of()}, 
                // no original o verme não solta nada; este saque é deste mod
                {"purple_worm", "purple_worm", Set.of(FangItems.HEAVY_CLAW, Items.LINGERING_POTION, Items.GOLD_INGOT, Items.AMETHYST_SHARD, Items.EMERALD, Items.DIAMOND, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = still(helper, (String) row[0], 3.5, 3.5);
            Set<Item> got = loot(helper, mob, (String) row[1], killer);
            if (!got.equals(row[2])) wrong.add(row[1] + ": " + got);
            mob.discard();
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** Golens e ursos-coruja: um por região. */
    @GameTest(environment = REGION)
    public void bigOnesKeepTheirDistance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos here = helper.absolutePos(new BlockPos(3, 1, 3));
        for (String id : List.of("ice_golem", "shrike")) {
            Kind kind = Kind.byId(id);
            helper.assertTrue(FangCreature.mayBeBorn(kind, kind.type(), level, here), id + " não pode nascer com a região vazia");
            Creature first = still(helper, id, 3.5, 3.5);
            helper.assertTrue(!FangCreature.mayBeBorn(kind, kind.type(), level, here.east(20)), id + " nasceria ao lado de outro");
            first.discard();
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- hobgoblins e golens

    @GameTest(environment = NIGHT, maxTicks = 60)
    public void hobgoblinSlamsTheGround(GameTestHelper helper) {
        room(helper);
        Hobgoblin ogre = puppet(helper, "hobgoblin", 2.0, 3.5);
        Mob bear = dummy(helper, 5.0, 3.5), far = dummy(helper, 2.0, 6.0);
        helper.setBlock(new BlockPos(6, 1, 4), Blocks.COBBLESTONE);
        ogre.slam(bear.position());
        helper.runAfterDelay(Hobgoblin.SLAM + 5, () -> {
            helper.assertTrue(bear.getHealth() == 22.0F, "a pancada deixou o urso com " + bear.getHealth());
            helper.assertTrue(far.getHealth() == 30.0F, "a pancada feriu quem estava longe: " + far.getHealth());
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, 1, 4));
            helper.assertTrue(ogre.getHealth() == ogre.getMaxHealth() && !ogre.acting(), "o ogro se feriu ou não parou");
            helper.succeed();
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 100)
    public void hellHobgoblinBreathesFire(GameTestHelper helper) {
        room(helper);
        Hobgoblin ogre = puppet(helper, "hell_hobgoblin", 3.0, 3.5);
        Mob front = dummy(helper, 6.0, 3.5), back = dummy(helper, 1.8, 1.8);
        face(ogre, front);
        helper.onEachTick(() -> face(ogre, front));
        ogre.breathe();
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(front.getHealth() < 30.0F && front.isOnFire(), "o sopro não queimou quem estava à frente: " + front.getHealth());
            helper.assertTrue(back.getHealth() == 30.0F && !back.isOnFire(), "o sopro queimou quem estava atrás: " + back.getHealth());
            helper.succeed();
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 400)
    public void dirtGolemFallsBeforeItBleeds(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        DirtGolem golem = puppet(helper, "dirt_golem", 3.5, 3.5);
        Player digger = player(helper, 1.5, 1.5);
        helper.assertTrue(golem.golemState() == DirtGolem.SLEEPING, "nasceu acordado");
        golem.hurtServer(level, level.damageSources().playerAttack(digger), 5.0F);
        helper.assertTrue(golem.golemState() == DirtGolem.WAKING && golem.bodyHealth() == DirtGolem.BODY, "o golpe não o acordou");
        int[] step = new int[1];
        helper.onEachTick(() -> {
            switch (step[0]) {
                case 0 -> {
                    if (golem.golemState() != DirtGolem.STANDING) return;
                    golem.hurtServer(level, level.damageSources().playerAttack(digger), 10.0F);
                    helper.assertTrue(golem.bodyHealth() == 30.0F && golem.getHealth() == 80.0F, "de pé, ficou com " + golem.bodyHealth() + " e " + golem.getHealth());
                    // a pá vale o dobro
                    digger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
                    golem.hurtServer(level, level.damageSources().playerAttack(digger), 15.0F);
                    helper.assertTrue(golem.bodyHealth() == 0.0F && golem.getHealth() == 80.0F, "a pá deixou " + golem.bodyHealth());
                    step[0]++;
                }
                case 1 -> {
                    if (golem.golemState() != DirtGolem.DOWN) return;
                    digger.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    golem.hurtServer(level, level.damageSources().playerAttack(digger), 10.0F);
                    helper.assertTrue(golem.getHealth() == 70.0F, "caído, ficou com " + golem.getHealth());
                    step[0]++;
                }
                case 2 -> {
                    if (golem.golemState() != DirtGolem.STANDING) return;
                    helper.assertTrue(golem.bodyHealth() == DirtGolem.BODY, "levantou com " + golem.bodyHealth());
                    golem.kill(level);
                    boolean mud = false;
                    for (int x = 1; x < 7; x++) for (int z = 1; z < 7; z++) mud |= helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.PACKED_MUD);
                    helper.assertTrue(mud, "não virou um monte de lama");
                    step[0]++;
                }
                default -> helper.succeed();
            }
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 4000)
    public void dirtGolemThrowsItsHandAndGrowsAnother(GameTestHelper helper) {
        room(helper, Blocks.DIRT);
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, -1, z), Blocks.BEDROCK);
        // acordado de fábrica: só quem passa pelo nascimento dorme
        DirtGolem golem = (DirtGolem) Kind.byId("dirt_golem").type().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        golem.snapTo(helper.absoluteVec(new Vec3(1.99, 1, 1.99)));
        golem.removeFreeWill();
        helper.getLevel().addFreshEntity(golem);
        Mob bear = dummy(helper, 5.8, 5.8);
        boolean[] lost = new boolean[2];
        golem.hurl(bear);
        helper.onEachTick(() -> {
            face(golem, bear);
            lost[0] |= golem.handScale() == 0.0F;
            // só no golpe: a lama que espirra pode sufocar o urso depois
            lost[1] |= bear.hasEffect(MobEffects.SLOWNESS) && bear.getHealth() == 20.0F;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lost[0], "não perdeu a mão");
            helper.assertTrue(lost[1], "a mão deixou o urso com " + bear.getHealth());
            helper.assertTrue(golem.handScale() == 1.0F, "a mão está em " + golem.handScale());
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 80)
    public void iceGolemFreezesAndCarriesFish(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        DirtGolem golem = still(helper, "ice_golem", 3.5, 3.5);
        List<ItemStack> fish = golem.fish();
        helper.assertTrue(!fish.isEmpty() && fish.size() <= 4 && fish.stream().allMatch(stack -> stack.is(Items.COD) || stack.is(Items.SALMON) || stack.is(Items.PUFFERFISH)), "peixes: " + fish);
        helper.assertTrue(reloaded(helper, golem).fish().size() == fish.size(), "os peixes não voltaram do disco");
        Mob pig = helper.spawn(EntityTypes.PIG, new Vec3(1.5, 1, 1.5));
        FangEffects.chill(pig);
        helper.assertTrue(pig.getTicksFrozen() > 0 && !pig.hasEffect(FangEffects.FROZEN), "o primeiro toque já prendeu");
        FangEffects.chill(pig);
        helper.assertTrue(pig.hasEffect(FangEffects.FROZEN) && pig.isNoAi(), "o segundo toque não prendeu");
        helper.runAfterDelay(5, () -> {
            List<FrozenBox> boxes = near(helper, FrozenBox.class);
            helper.assertTrue(boxes.size() == 1 && boxes.getFirst().target() == pig, "blocos de gelo: " + boxes.size());
            // um golpe quebra o gelo e devolve a vontade
            pig.hurtServer(level, level.damageSources().generic(), 1.0F);
            helper.assertTrue(!pig.hasEffect(FangEffects.FROZEN) && !pig.isNoAi(), "o golpe não o soltou");
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(near(helper, FrozenBox.class).isEmpty(), "o bloco de gelo ficou");
            golem.kill(level);
            List<Item> drops = onGround(helper);
            helper.assertTrue(drops.contains(FangItems.TOTEM_OF_FROST) && fish.stream().allMatch(stack -> drops.contains(stack.getItem())), "o golem de gelo deixou " + drops);
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- goblins e imp

    @GameTest(environment = NIGHT, maxTicks = 60)
    public void goblinStealsFromTheBackpack(GameTestHelper helper) {
        room(helper);
        FangGoblin goblin = puppet(helper, "fang_goblin", 3.5, 3.5);
        Player victim = player(helper, 4.5, 3.5);
        victim.getInventory().setItem(2, new ItemStack(Items.NETHERITE_INGOT));
        victim.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 7));
        goblin.swing(victim, true);
        helper.runAfterDelay(FangGoblin.STEAL + 4, () -> {
            helper.assertTrue(goblin.loot().is(Items.DIAMOND) && goblin.loot().getCount() == 7 && victim.getInventory().getItem(20).isEmpty(), "roubou " + goblin.loot());
            helper.assertTrue(victim.getInventory().getItem(2).is(Items.NETHERITE_INGOT), "roubou da barra de mão");
            helper.assertTrue(goblin.isCurrentlyGlowing() && goblin.requiresCustomPersistence(), "o ladrão não brilha ou pode sumir");
            goblin.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(victim), 1.0F);
            helper.assertTrue(goblin.loot().isEmpty() && onGround(helper).contains(Items.DIAMOND), "não largou o que roubou");
            helper.succeed();
        });
    }

    /** O tiro abre um pouco e pode errar: ele atira de novo até acertar. */
    @GameTest(environment = NIGHT, maxTicks = 300)
    public void dartGoblinPoisons(GameTestHelper helper) {
        room(helper);
        DartGoblin goblin = puppet(helper, "dart_goblin", 1.5, 3.5);
        Mob bear = dummy(helper, 5.5, 3.5);
        helper.onEachTick(() -> {
            face(goblin, bear);
            if (helper.getTick() % 25 != 1 || bear.hasEffect(FangEffects.VENOM)) return;
            near(helper, PoisonousDart.class).forEach(Entity::discard);
            goblin.shoot(bear);
        });
        helper.succeedWhen(() -> {
            MobEffectInstance venom = bear.getEffect(FangEffects.VENOM);
            helper.assertTrue(venom != null && venom.getDuration() <= PoisonousDart.GOBLIN_VENOM, "o dardo não envenenou: " + venom);
            helper.assertTrue(bear.getHealth() == 28.0F, "o dardo deixou " + bear.getHealth());
            helper.assertTrue(near(helper, PoisonousDart.class).isEmpty(), "o dardo ficou cravado");
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 80)
    public void impBrandsUntilItExplodes(GameTestHelper helper) {
        room(helper);
        FangImp imp = puppet(helper, "fang_imp", 2.0, 3.5);
        Mob bear = dummy(helper, 4.8, 3.5), other = dummy(helper, 4.8, 1.8);
        imp.dash(bear);
        helper.runAfterDelay(FangImp.DASH + 3, () -> {
            MobEffectInstance brand = bear.getEffect(FangEffects.FLAMEBRAND);
            helper.assertTrue(brand != null && brand.getAmplifier() == 0, "a investida deixou a marca " + brand);
            helper.assertTrue(bear.getHealth() == 22.0F && other.getHealth() == 30.0F, "a investida deixou " + bear.getHealth() + " e " + other.getHealth());
            imp.snapTo(helper.absoluteVec(new Vec3(3.8, 1, 3.5)));
            FangEffects.brand(bear, imp, false);
            helper.assertTrue(bear.getEffect(FangEffects.FLAMEBRAND).getAmplifier() == 1, "a segunda marca");
            FangEffects.brand(bear, imp, false);
        });
        helper.runAfterDelay(FangImp.DASH + 6, () -> {
            helper.assertTrue(!bear.hasEffect(FangEffects.FLAMEBRAND), "a terceira marca não se gastou");
            helper.assertTrue(bear.getHealth() == 14.0F && other.getHealth() == 22.0F && other.isOnFire(), "a explosão deixou " + bear.getHealth() + " e " + other.getHealth());
            helper.assertTrue(imp.getHealth() == imp.getMaxHealth(), "a explosão feriu quem marcou");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- ursos-coruja

    @GameTest(environment = CALM)
    public void owlbearCubIsTamedWithSalmon(GameTestHelper helper) {
        Player owner = player(helper, 2, 2);
        for (String id : List.of("owlbear", "shrike")) {
            Owlbear adult = still(helper, id, 3.5, 3.5);
            use(adult, owner, new ItemStack(Items.SALMON, 64));
            helper.assertTrue(!adult.isTame() && owner.getMainHandItem().getCount() == 64, id + " adulto aceitou salmão");
            Owlbear cub = adult.spawnCub(helper.getLevel());
            cub.setNoAi(true);
            helper.assertTrue(cub.isCub() && cub.parent() == adult && cub.kind() == adult.kind(), "filhote de outro bicho");
            for (int i = 0; i < 200 && !cub.isTame(); i++) use(cub, owner, new ItemStack(Items.SALMON));
            helper.assertTrue(cub.isOwnedBy(owner) && cub.isOrderedToSit() && cub.parent() == null, id + " filhote não foi domado");
            cub.growUp();
            helper.assertTrue(!cub.isCub() && cub.isOwnedBy(owner) && cub.getMaxHealth() == 100.0F, id + " cresceu sem dono");
            use(cub, owner, new ItemStack(Items.DYE.pick(DyeColor.BLUE)));
            helper.assertTrue(cub.collar() == DyeColor.BLUE && owner.getMainHandItem().isEmpty(), "a coleira ficou " + cub.collar());
            cub.setHealth(50.0F);
            use(cub, owner, new ItemStack(Items.SALMON));
            helper.assertTrue(cub.getHealth() == 60.0F, "o salmão curou até " + cub.getHealth());
            Owlbear copy = reloaded(helper, cub);
            helper.assertTrue(copy.collar() == DyeColor.BLUE && copy.getHealth() == 60.0F && copy.isTame() && !copy.isCub(), "voltou do disco com " + copy.collar() + ", vida " + copy.getHealth());
            adult.discard();
            cub.discard();
            copy.discard();
        }
        helper.succeed();
    }

    @GameTest(environment = CALM, maxTicks = 40)
    public void owlbearPoundStuns(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Owlbear owlbear = still(helper, "owlbear", 3.5, 3.5);
        Player owner = player(helper, 2.0, 2.0);
        owlbear.tame(owner);
        Owlbear cub = owlbear.spawnCub(level);
        cub.setNoAi(true);
        Mob bear = dummy(helper, 5.5, 3.5);
        owlbear.pound(level);
        helper.assertTrue(bear.getHealth() == 20.0F && bear.hasEffect(FangEffects.STUNNED), "o mergulho deixou o urso com " + bear.getHealth());
        helper.assertTrue(owner.getHealth() == owner.getMaxHealth() && cub.getHealth() == cub.getMaxHealth(), "o mergulho feriu a família");
        // o atordoado volta a si com um golpe
        bear.damageCooldownTime = 0;
        bear.hurtServer(level, level.damageSources().generic(), 1.0F);
        helper.assertTrue(!bear.hasEffect(FangEffects.STUNNED), "o golpe não o acordou");
        helper.succeed();
    }

    @GameTest(environment = CALM, maxTicks = 60)
    public void shrikeBlizzardAndFeathers(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Owlbear shrike = still(helper, "shrike", 2.0, 3.5);
        Mob pig = helper.spawn(EntityTypes.CAMEL, new Vec3(5.5, 1, 3.5));
        pig.setNoAi(true);
        Mob behind = dummy(helper, 1.2, 6.0);
        face(shrike, pig);
        shrike.setPos(shrike.getX() + 0.2, shrike.getY(), shrike.getZ());
        behind.setPos(shrike.getX() - 0.5, behind.getY(), behind.getZ());
        for (int i = 0; i < 20; i++) shrike.blow(level);
        helper.assertTrue(pig.hasEffect(MobEffects.SLOWNESS) && pig.hasEffect(FangEffects.FROZEN) && pig.getHealth() < pig.getMaxHealth(), "a nevasca não pegou: " + pig.getActiveEffects());
        helper.assertTrue(behind.getHealth() == 30.0F, "a nevasca feriu quem estava atrás");
        shrike.volley(level, pig);
        int feathers = near(helper, GiantFeather.class).size();
        helper.assertTrue(feathers >= 5 && feathers <= 8, "soltou " + feathers + " penas");
        float before = pig.getHealth();
        pig.damageCooldownTime = 0;
        helper.succeedWhen(() -> helper.assertTrue(pig.getHealth() < before, "nenhuma pena acertou"));
    }

    // ---------------------------------------------------------------- voadores

    @GameTest(environment = NIGHT, maxTicks = 200)
    public void evilBatHangsAndAttacks(GameTestHelper helper) {
        room(helper);
        EvilBat bat = born(helper, "evil_bat", 3.5, 3.5);
        helper.assertTrue(bat.perch(helper.getLevel()) && bat.isResting(), "não se pendurou");
        double top = helper.absolutePos(new BlockPos(0, 7, 0)).getY();
        helper.assertTrue(Math.abs(bat.getY() + bat.getBbHeight() - top) < 1.0E-3, "pendurado a " + (top - bat.getY()));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(bat.isResting(), "acordou sozinho");
            ServerPlayer guest = guest(helper, 5.5, 5.5);
            helper.succeedWhen(() -> {
                helper.assertTrue(!bat.isResting(), "não acordou com alguém perto");
                helper.assertTrue(guest.getHealth() < guest.getMaxHealth(), "não mordeu");
                leave(guest);
            });
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 100)
    public void evilEyeKillsBatsAndBlinds(GameTestHelper helper) {
        room(helper);
        EvilBat bat = still(helper, "evil_bat", 4.5, 3.5);
        Mob bear = dummy(helper, 5.0, 5.0);
        Player thrower = player(helper, 1.5, 3.5);
        ThrownEvilEye eye = new ThrownEvilEye(helper.getLevel(), thrower, new ItemStack(FangItems.EVIL_EYE));
        eye.setPos(helper.absoluteVec(new Vec3(3.0, 2, 3.5)));
        helper.getLevel().addFreshEntity(eye);
        helper.succeedWhen(() -> {
            helper.assertTrue(!bat.isAlive(), "o morcego sobreviveu");
            helper.assertTrue(bear.hasEffect(MobEffects.BLINDNESS) && bear.getHealth() == 30.0F, "o urso não ficou cego");
            helper.assertTrue(eye.isRemoved(), "o olho ficou no ar");
        });
    }

    @GameTest(environment = NIGHT, maxTicks = 200)
    public void fireGhostCrossesWalls(GameTestHelper helper) {
        room(helper);
        for (int y = 1; y < 7; y++) for (int z = 1; z < 7; z++) helper.setBlock(new BlockPos(3, y, z), Blocks.STONE);
        FireGhost ghost = puppet(helper, "fire_ghost", 1.5, 3.5);
        Mob bear = dummy(helper, 5.5, 3.5);
        helper.onEachTick(() -> ghost.setTarget(bear));
        helper.succeedWhen(() -> helper.assertTrue(bear.getHealth() < 30.0F && bear.isOnFire(), "o fantasma não chegou: " + helper.relativeVec(ghost.position())));
    }

    // ---------------------------------------------------------------- mímico

    @GameTest(environment = MIMIC, maxTicks = 200)
    public void mimicSwallowsTheChestAndThePlayer(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        BlockPos spot = new BlockPos(3, 1, 3);
        helper.setBlock(spot, Blocks.CHEST);
        helper.getBlockEntity(spot, ChestBlockEntity.class).setItem(4, new ItemStack(Items.DIAMOND, 3));
        Mimic mimic = Mimic.swallow(level, helper.absolutePos(spot));
        helper.assertBlockPresent(Blocks.AIR, spot);
        helper.assertTrue(mimic != null && !mimic.isRevealed() && onGround(helper).isEmpty(), "o baú não virou mímico inteiro");
        ServerPlayer guest = guest(helper, 5.5, 3.5);
        // o jogador recém-chegado não leva dano por 3 segundos, até o cliente dele carregar
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(!mimic.isRevealed(), "revelou-se sozinho");
            use(mimic, guest, ItemStack.EMPTY);
            helper.assertTrue(mimic.isRevealed(), "aberto, não se revelou");
        });
        helper.runAfterDelay(65 + Mimic.CATCH + 5, () -> helper.assertTrue(guest.distanceTo(mimic) < 0.8F, "não puxou o jogador: " + guest.distanceTo(mimic)));
        helper.runAfterDelay(65 + Mimic.CATCH + Mimic.CHEW + 2, () -> {
            helper.assertTrue(guest.getHealth() <= 17.0F && guest.getHealth() > 0.0F, "as três mordidas deixaram " + guest.getHealth());
            leave(guest);
            mimic.kill(level);
            helper.assertTrue(onGround(helper).contains(Items.DIAMOND), "o tesouro não caiu");
            helper.succeed();
        });
    }

    /** O saque sorteado do baú só é decidido na morte, e atravessa o disco. */
    @GameTest(environment = MIMIC)
    public void mimicKeepsAnUnopenedTreasure(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = new BlockPos(3, 1, 3);
        helper.setBlock(spot, Blocks.CHEST);
        RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), helper.absolutePos(spot), BuiltInLootTables.SIMPLE_DUNGEON);
        Mimic mimic = Mimic.swallow(level, helper.absolutePos(spot));
        helper.assertTrue(onGround(helper).isEmpty(), "o tesouro vazou");
        Mimic copy = reloaded(helper, mimic);
        mimic.discard();
        copy.kill(level);
        helper.assertTrue(!onGround(helper).isEmpty(), "o tesouro se perdeu no disco");
        helper.succeed();
    }

    @GameTest(environment = MIMIC)
    public void oneChestInTwentyIsAMimic(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                for (int y = 1; y < 8; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.CHEST);
                    Mimic.maybeSwallow(helper.getLevel(), helper.absolutePos(new BlockPos(x, y, z)));
                }
            }
        }
        List<Mimic> mimics = near(helper, Mimic.class);
        int count = mimics.size();
        mimics.forEach(Entity::discard);
        helper.assertTrue(count >= 6 && count <= 42, "de 448 baús, " + count + " mímicos");
        helper.succeed();
    }

    // ---------------------------------------------------------------- planta

    @GameTest(environment = CALM, maxTicks = 300)
    public void plantHidesUntilSomeoneComes(GameTestHelper helper) {
        room(helper);
        CarnivorousPlant plant = born(helper, "carnivorous_plant", 3.5, 3.5);
        helper.assertTrue(plant.state() == CarnivorousPlant.HIDDEN, "nasceu à vista");
        Mob[] bear = new Mob[1];
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(plant.state() == CarnivorousPlant.HIDDEN, "apareceu à toa");
            bear[0] = dummy(helper, 5.5, 3.5);
        });
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(plant.state() == CarnivorousPlant.READY && bear[0].getHealth() <= 25.0F, "não mordeu: " + plant.state() + ", " + bear[0].getHealth());
            bear[0].discard();
        });
        helper.runAfterDelay(170, () -> {
            helper.assertTrue(plant.state() == CarnivorousPlant.HIDDEN, "não se escondeu: " + plant.state());
            helper.succeed();
        });
    }

    @GameTest(environment = CALM, maxTicks = 900)
    public void sproutGrowsByEating(GameTestHelper helper) {
        room(helper, Blocks.GRASS_BLOCK);
        Player gardener = player(helper, 1.5, 1.5);
        gardener.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FangItems.CARNIVOROUS_PLANT_SPROUT, 2));
        BlockPos ground = helper.absolutePos(new BlockPos(3, 0, 3));
        gardener.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(gardener, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(ground).add(0.0, 0.5, 0.0), net.minecraft.core.Direction.UP, ground, false)));
        List<CarnivorousPlant> plants = near(helper, CarnivorousPlant.class);
        helper.assertTrue(plants.size() == 1 && plants.getFirst().isSprout() && gardener.getMainHandItem().getCount() == 1, "o broto não foi plantado");
        CarnivorousPlant sprout = plants.getFirst();
        int[] meals = new int[1];
        helper.onEachTick(() -> {
            if (!sprout.isSprout() || sprout.state() != CarnivorousPlant.OPEN) return;
            Mob chicken = helper.spawn(EntityTypes.CHICKEN, new Vec3(3.5, 1, 3.5));
            chicken.setNoAi(true);
            chicken.setHealth(1.0F);
            meals[0]++;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!sprout.isSprout(), "ainda é broto depois de " + meals[0] + " refeições");
            helper.assertTrue(meals[0] >= 2 && meals[0] <= 3 && sprout.getMaxHealth() == 20.0F, "cresceu com " + meals[0] + " refeições e " + sprout.getMaxHealth() + " de vida");
        });
    }

    // ---------------------------------------------------------------- verme roxo

    @GameTest(environment = WORM, maxTicks = 500, skyAccess = true)
    public void purpleWormComesOutAndGoesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.BEDROCK);
        PurpleWorm worm = puppet(helper, "purple_worm", 3.5, 3.5);
        helper.assertTrue(worm.isHidden() && !worm.hurtServer(level, level.damageSources().generic(), 50.0F), "escondido, levou dano");
        ServerPlayer guest = guest(helper, 3.5, 6.8);
        guest.getAbilities().invulnerable = true;
        int[] step = new int[1];
        helper.onEachTick(() -> {
            switch (step[0]) {
                case 0 -> {
                    if (worm.state() != PurpleWorm.OUT) return;
                    List<WormPart> parts = worm.parts();
                    helper.assertTrue(parts.size() == 7, "pedaços: " + parts.size());
                    double feet = worm.getY(), head = parts.getLast().getY() - feet, base = parts.getFirst().getY() - feet;
                    helper.assertTrue(head > 6.0 && head < 14.0 && base < 3.0, "a cabeça está a " + head + " e a base a " + base);
                    // o golpe num pedaço é no verme; o projétil fere a metade
                    float before = worm.getHealth();
                    parts.get(3).hurtServer(level, level.damageSources().magic(), 10.0F);
                    helper.assertTrue(worm.getHealth() == before - 10.0F, "o golpe no pedaço deixou " + worm.getHealth());
                    worm.use(Creature.Action.SUMMON, guest);
                    step[0]++;
                }
                case 1 -> {
                    if (near(helper, WormArm.class).isEmpty()) return;
                    leave(guest);
                    step[0]++;
                }
                case 2 -> {
                    if (!worm.isHidden()) return;
                    helper.assertTrue(worm.parts().isEmpty() && near(helper, WormPart.class).isEmpty(), "sobraram pedaços");
                    helper.assertTrue(near(helper, WormArm.class).isEmpty(), "o braço não voltou para o chão");
                    worm.discard();
                    helper.succeed();
                    step[0]++;
                }
                default -> { }
            }
        });
    }

    /** Morto por um jogador, larga ali as garras, o ácido engarrafado e o que tinha engolido. */
    @GameTest(environment = ITEMS, maxTicks = 500, skyAccess = true)
    public void purpleWormLeavesItsHoard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.BEDROCK);
        PurpleWorm worm = puppet(helper, "purple_worm", 3.5, 3.5);
        Player killer = player(helper, 6.5, 6.5);
        AABB around = worm.getBoundingBox().inflate(6.0);
        worm.emerge();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(worm.state() == PurpleWorm.OUT, "não saiu")).thenExecute(() -> {
            worm.hurtServer(level, level.damageSources().playerAttack(killer), 100000.0F);
            helper.assertTrue(worm.isDeadOrDying(), "sobrou com " + worm.getHealth());
        }).thenWaitUntil(() -> helper.assertTrue(worm.isRemoved(), "não sumiu")).thenExecute(() -> {
            List<ItemStack> got = level.getEntitiesOfClass(ItemEntity.class, around).stream().map(ItemEntity::getItem).toList();
            int claws = got.stream().filter(stack -> stack.is(FangItems.HEAVY_CLAW)).mapToInt(ItemStack::getCount).sum(), acid = got.stream().filter(AcidCloud::isAcid).mapToInt(ItemStack::getCount).sum();
            int hoard = got.stream().filter(stack -> stack.is(Items.GOLD_INGOT) || stack.is(Items.AMETHYST_SHARD) || stack.is(Items.EMERALD) || stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(claws >= 2 && claws <= 4 && acid >= 1 && acid <= 2 && hoard >= 3 && hoard <= 30, "largou " + got);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(Entity::discard);
        }).thenSucceed();
    }

    @GameTest(environment = SPIT, maxTicks = 200, skyAccess = true)
    public void purpleWormSpitsAcid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.BEDROCK);
        PurpleWorm worm = puppet(helper, "purple_worm", 1.5, 1.5);
        Mob bear = dummy(helper, 6.5, 6.5);
        worm.emerge();
        boolean[] spat = new boolean[2];
        Player bottler = player(helper, 5.5, 6.5);
        helper.onEachTick(() -> {
            if (worm.state() == PurpleWorm.OUT && !spat[0]) {
                spat[0] = true;
                worm.use(Creature.Action.SPLIT, bear);
            }
            spat[1] |= !near(helper, AcidSplit.class).isEmpty();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(spat[1], "não cuspiu");
            helper.assertTrue(bear.getHealth() == 22.0F && bear.hasEffect(FangEffects.ACID), "a cuspida deixou o urso com " + bear.getHealth());
            List<AcidCloud> puddles = near(helper, AcidCloud.class);
            helper.assertTrue(puddles.size() == 1 && puddles.getFirst().isPuddle(), "poças: " + puddles.size());
            // a garrafa vazia recolhe a poça
            bottler.snapTo(puddles.getFirst().position());
            bottler.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.invoker().interact(bottler, level, InteractionHand.MAIN_HAND);
            helper.assertTrue(AcidCloud.isAcid(bottler.getMainHandItem()) && puddles.getFirst().isRemoved(), "a garrafa ficou com " + bottler.getMainHandItem());
            worm.discard();
        });
    }

    // ---------------------------------------------------------------- itens

    @GameTest(environment = ITEMS)
    public void acidEatsArmorTwiceAsFast(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] wear = new int[2];
        for (int i = 0; i < 2; i++) {
            Player player = player(helper, 2 + i, 2);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            if (i == 1) player.addEffect(new MobEffectInstance(FangEffects.ACID, 100));
            player.hurtServer(level, level.damageSources().mobAttack(dummy(helper, 5, 5)), 12.0F);
            wear[i] = player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
        }
        helper.assertTrue(wear[0] > 0 && wear[1] == wear[0] * 2, "gasto sem ácido " + wear[0] + ", com ácido " + wear[1]);
        helper.succeed();
    }

    @GameTest(environment = ITEMS, maxTicks = 60)
    public void acidPotionsLeavePuddlesAndFog(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        Vec3 left = helper.absoluteVec(new Vec3(1.5, 3, 1.5)), right = helper.absoluteVec(new Vec3(6, 3, 6));
        level.addFreshEntity(new ThrownSplashPotion(level, left.x, left.y, left.z, PotionContents.createItemStack(Items.SPLASH_POTION, FangEffects.ACID_POTION)));
        level.addFreshEntity(new ThrownLingeringPotion(level, right.x, right.y, right.z, PotionContents.createItemStack(Items.LINGERING_POTION, FangEffects.ACID_POTION)));
        helper.succeedWhen(() -> {
            List<AcidCloud> clouds = near(helper, AcidCloud.class);
            helper.assertTrue(clouds.size() == 2 && clouds.stream().filter(AcidCloud::isPuddle).count() == 1, "ficaram " + clouds.size());
            helper.assertTrue(near(helper, net.minecraft.world.entity.AreaEffectCloud.class).isEmpty(), "a nuvem de sempre apareceu também");
            clouds.forEach(Entity::discard);
        });
    }

    @GameTest(environment = ITEMS, maxTicks = 80)
    public void pitchforkBrandsInHandAndThrown(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Player player = player(helper, 1.5, 3.5);
        Mob bear = dummy(helper, 5.5, 3.5), near = dummy(helper, 2.5, 5.5);
        ItemStack fork = new ItemStack(FangItems.FIRE_PITCHFORK);
        fork.getItem().hurtEnemy(fork, near, player);
        helper.assertTrue(near.hasEffect(FangEffects.FLAMEBRAND), "o golpe na mão não marcou");
        ThrownPitchfork thrown = new ThrownPitchfork(level, player, new ItemStack(FangItems.HELLFIRE_PITCHFORK));
        thrown.shoot(4.0, -0.8, 0.0, 2.5F, 0.0F);
        level.addFreshEntity(thrown);
        helper.succeedWhen(() -> {
            helper.assertTrue(bear.hasEffect(FangEffects.HELLFIRE_FLAMEBRAND), "o forcado arremessado não marcou");
            helper.assertTrue(bear.getHealth() == 23.0F, "o forcado arremessado deixou " + bear.getHealth());
        });
    }

    /** O gancho crava, fere e, no puxão, atira quem está preso para onde o dono mira. */
    @GameTest(environment = ITEMS, maxTicks = 100)
    public void catchingClawFlingsWhereTheOwnerAims(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Player player = player(helper, 1.5, 3.5);
        Mob bear = dummy(helper, 5.5, 3.5);
        ItemStack claw = new ItemStack(FangItems.CATCHING_CLAW);
        player.setItemInHand(InteractionHand.MAIN_HAND, claw);
        player.snapTo(player.position(), -90.0F, 12.0F);
        claw.use(level, player, InteractionHand.MAIN_HAND);
        int[] step = new int[1];
        helper.onEachTick(() -> {
            ClawHook hook = ClawHook.of(player);
            switch (step[0]) {
                case 0 -> {
                    helper.assertTrue(hook != null && !hook.isNetherite(), "o gancho sumiu antes de cravar");
                    if (!hook.hasCaught()) return;
                    helper.assertTrue(hook.caught() == bear && bear.getHealth() == 27.0F && claw.getDamageValue() == 0, "cravou em " + hook.caught() + " e deixou " + bear.getHealth());
                    // mira para o sul e um pouco para cima
                    player.snapTo(player.position(), 0.0F, -30.0F);
                    claw.use(level, player, InteractionHand.MAIN_HAND);
                    Vec3 push = bear.getDeltaMovement();
                    helper.assertTrue(push.length() > 1.0 && push.z > 0.5 && push.y > 0.2 && push.x < 0.0, "o puxão foi " + push);
                    helper.assertTrue(bear.getHealth() == 24.0F && claw.getDamageValue() == ClawHook.CATCH_COST && ClawHook.of(player) == null, "o puxão deixou " + bear.getHealth() + ", gasto " + claw.getDamageValue());
                    // quem nada empurra só leva o golpe
                    bear.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
                    bear.setDeltaMovement(Vec3.ZERO);
                    bear.damageCooldownTime = 0;
                    player.snapTo(player.position(), -90.0F, 12.0F);
                    claw.use(level, player, InteractionHand.MAIN_HAND);
                    step[0]++;
                }
                case 1 -> {
                    helper.assertTrue(hook != null, "o segundo gancho sumiu");
                    if (!hook.hasCaught()) return;
                    claw.use(level, player, InteractionHand.MAIN_HAND);
                    helper.assertTrue(bear.getDeltaMovement().horizontalDistance() < 1.0E-3 && bear.getHealth() == 18.0F, "moveu quem nada empurra: " + bear.getDeltaMovement() + ", vida " + bear.getHealth());
                    // no chão vazio, crava e volta quase de graça
                    player.snapTo(player.position(), 0.0F, 30.0F);
                    claw.use(level, player, InteractionHand.MAIN_HAND);
                    step[0]++;
                }
                case 2 -> {
                    helper.assertTrue(hook != null, "o gancho no chão sumiu");
                    if (!hook.isStuck()) return;
                    int before = claw.getDamageValue();
                    claw.use(level, player, InteractionHand.MAIN_HAND);
                    helper.assertTrue(claw.getDamageValue() == before + ClawHook.EMPTY_COST && ClawHook.of(player) == null, "o puxão vazio gastou " + (claw.getDamageValue() - before));
                    // a de netherita, e guardada na mochila o gancho some
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FangItems.NETHERITE_CATCHING_CLAW));
                    player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
                    helper.assertTrue(ClawHook.of(player) != null && ClawHook.of(player).isNetherite(), "a de netherita não lançou o gancho dela");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    step[0]++;
                }
                case 3 -> {
                    if (hook != null) return;
                    step[0]++;
                    helper.succeed();
                }
                default -> { }
            }
        });
    }

    /** O verme roxo vem com o mundo nos desertos e nas planícies, longe do centro e das vilas. */
    @GameTest(skyAccess = true)
    public void purpleWormLivesInDesertsAndPlains(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var feature = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).getValueOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, MysticalCreatures.id("wild_purple_worm")));
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        List<String> wrong = new ArrayList<>();
        for (var biome : List.of(Biomes.DESERT, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS)) if (!biomes.getValueOrThrow(biome).getGenerationSettings().hasFeature(feature)) wrong.add("falta em " + biome);
        for (var biome : List.of(Biomes.FOREST, Biomes.SAVANNA, Biomes.SNOWY_PLAINS, Biomes.BADLANDS, Biomes.BEACH)) if (biomes.getValueOrThrow(biome).getGenerationSettings().hasFeature(feature)) wrong.add("está em " + biome);
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));

        WildBeasts wild = (WildBeasts) feature.feature().value();
        var generator = level.getChunkSource().getGenerator();
        // as arenas ficam muito longe do centro do mundo
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.SANDSTONE);
        BlockPos here = helper.absolutePos(new BlockPos(3, 1, 3));
        var village = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValueOrThrow(BuiltinStructures.VILLAGE_DESERT);
        var beside = level.getChunk((here.getX() >> 4) + 1, here.getZ() >> 4);
        var before = beside.getAllReferences();
        beside.setAllReferences(java.util.Map.of(village, new it.unimi.dsi.fastutil.longs.LongOpenHashSet(new long[] {1L})));
        boolean crowded = wild.place(level, generator, level.getRandom(), here);
        beside.setAllReferences(before);
        helper.assertTrue(!crowded, "nasceu ao lado de uma vila");
        helper.assertTrue(!wild.place(level, generator, level.getRandom(), new BlockPos(100, 100, 100)), "nasceu perto do centro do mundo");
        helper.assertTrue(wild.place(level, generator, level.getRandom(), here), "não nasceu num chão firme longe de tudo");
        List<PurpleWorm> worms = level.getEntitiesOfClass(PurpleWorm.class, new AABB(here).inflate(3.0));
        helper.assertTrue(worms.size() == 1 && worms.getFirst().isHidden() && worms.getFirst().isPersistenceRequired() && worms.getFirst().getY() == here.getY(), "vermes: " + worms);
        worms.getFirst().discard();
        helper.succeed();
    }

    @GameTest(environment = ITEMS, maxTicks = 60)
    public void blowgunSpendsDarts(GameTestHelper helper) {
        room(helper);
        Player player = player(helper, 1.5, 3.5);
        Mob bear = dummy(helper, 5.5, 3.5);
        player.snapTo(player.position(), -90.0F, 12.0F);
        ItemStack gun = new ItemStack(FangItems.BLOWGUN);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        helper.assertTrue(!gun.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(), "soprou sem dardo");
        player.getInventory().setItem(15, new ItemStack(FangItems.POISONOUS_DART, 5));
        helper.assertTrue(gun.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && player.isUsingItem(), "não encheu o peito");
        gun.releaseUsing(helper.getLevel(), player, 72000 - FangItems.Blowgun.CHARGE);
        helper.assertTrue(player.getInventory().getItem(15).getCount() == 4 && gun.getDamageValue() == 1, "gastou " + player.getInventory().getItem(15) + ", dano " + gun.getDamageValue());
        helper.succeedWhen(() -> {
            MobEffectInstance venom = bear.getEffect(FangEffects.VENOM);
            helper.assertTrue(venom != null && venom.getDuration() > PoisonousDart.GOBLIN_VENOM, "o dardo não envenenou: " + venom);
        });
    }

    @GameTest(environment = ITEMS, maxTicks = 60)
    public void frostTotemSavesAndFreezes(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Player player = player(helper, 2.5, 2.5);
        Mob pig = helper.spawn(EntityTypes.PIG, new Vec3(5.5, 1, 5.5));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(FangItems.TOTEM_OF_FROST));
        player.hurtServer(level, level.damageSources().generic(), 10.0F);
        helper.assertTrue(player.getHealth() == 10.0F && !player.getOffhandItem().isEmpty(), "gastou o totem cedo demais: " + player.getHealth());
        player.damageCooldownTime = 0;
        player.hurtServer(level, level.damageSources().generic(), 6.0F);
        helper.assertTrue(player.getHealth() == 20.0F && player.getOffhandItem().isEmpty(), "o totem não salvou: " + player.getHealth());
        helper.assertTrue(pig.hasEffect(FangEffects.FROZEN) && !player.hasEffect(FangEffects.FROZEN), "o totem não congelou em volta");
        // o jogador preso se solta no quarto pulo
        int jumps = 0;
        while (jumps < 10) {
            jumps++;
            if (FangEffects.struggles(player, true)) break;
            FangEffects.struggles(player, false);
        }
        helper.assertTrue(jumps == 4, "soltou-se em " + jumps + " pulos");
        helper.succeed();
    }

    @GameTest(environment = ITEMS)
    public void owlAndShrikeArmor(GameTestHelper helper) {
        LivingEntity stand = helper.spawn(EntityTypes.ZOMBIE, new Vec3(3.5, 1, 3.5));
        ((Mob) stand).setNoAi(true);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int[] owl = {2, 6, 5, 2}, shrike = {3, 8, 6, 3};
        for (int i = 0; i < 4; i++) {
            final int piece = i;
            helper.assertTrue(new ItemStack(FangItems.OWL_ARMOR[i]).get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().stream().anyMatch(entry -> entry.attribute().equals(Attributes.ARMOR) && entry.modifier().amount() == owl[piece]), "defesa da peça " + i + " da coruja");
            helper.assertTrue(new ItemStack(FangItems.SHRIKE_ARMOR[i]).get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().stream().anyMatch(entry -> entry.attribute().equals(Attributes.ARMOR) && entry.modifier().amount() == shrike[piece]), "defesa da peça " + i + " da neve");
            stand.setItemSlot(slots[i], new ItemStack(FangItems.OWL_ARMOR[i]));
        }
        helper.assertTrue(FangItems.owlPieces(stand) == 4, "peças vestidas: " + FangItems.owlPieces(stand));
        helper.assertTrue(new ItemStack(FangItems.SHRIKE_ARMOR[1]).has(DataComponents.GLIDER) && !new ItemStack(FangItems.OWL_ARMOR[1]).has(DataComponents.GLIDER), "só o peitoral da neve plana");
        helper.assertTrue(new ItemStack(FangItems.OWL_ARMOR[0]).isValidRepairItem(new ItemStack(FangItems.GIANT_FEATHER)), "a pena não conserta a armadura");
        helper.succeed();
    }
}
