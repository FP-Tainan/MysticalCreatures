package net.mysticalcreatures.test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.CoinPileBlock;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.block.TrophyBlock;
import net.mysticalcreatures.entity.BeastBall;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.GoblinFaction;
import net.mysticalcreatures.entity.MountCreature;
import net.mysticalcreatures.item.ExtraItems;
import net.mysticalcreatures.item.GoblinItems;
import net.mysticalcreatures.item.LuminousItems;

/**
 * A fatia 10, os itens: os troféus na parede; os itens-assinatura do Luminous Beasts (as faixas de múmia, o carvão
 * derretido, o shellmet e o chocalho que chama a Sombra); o martelo que monta o grobô, a bomba, as moedas que viram
 * pilha, as orelhas que disfarçam e a forja do ferreiro; o broto; o cajado que liga e chama a montaria; e a pena que a
 * firebird solta.
 */
public class ItemsGameTest {
    private static final String MOUNTS = "mysticalcreatures:mounts";
    private static final String GOBLINS = "mysticalcreatures:goblins";

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    private static Player player(GameTestHelper helper, double x, double z) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(x, 2, z)));
        return player;
    }

    /** O clique do item num bloco (relativo ao teste), na face dada, com o item na mão principal. */
    private static void useOn(GameTestHelper helper, Player player, ItemStack stack, BlockPos relative, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos pos = helper.absolutePos(relative);
        Vec3 hit = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false)));
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)), Vec3.atCenterOf(helper.absolutePos(new BlockPos(6, 5, 6)))).inflate(1.5);
    }

    private static void clear(GameTestHelper helper) {
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(3.0), entity -> !(entity instanceof Player))) {
            entity.discard();
        }
    }

    private static void finish(GameTestHelper helper) {
        clear(helper);
        helper.succeed();
    }

    // ---------------------------------------------------------------- troféus

    /** Os 27 troféus só ficam numa parede: põem-se virados para quem pôs e caem quando a parede some. */
    @GameTest
    public void trophiesHangOnWalls(GameTestHelper helper) {
        helper.assertTrue(ModBlocks.TROPHIES.size() == 27, "há " + ModBlocks.TROPHIES.size() + " troféus, não 27");
        BlockPos wall = new BlockPos(3, 2, 3), front = wall.south();
        for (Map.Entry<String, Block> trophy : ModBlocks.TROPHIES.entrySet()) {
            helper.setBlock(wall, Blocks.STONE);
            helper.setBlock(front, Blocks.AIR);
            Player player = player(helper, 3.5, 5.5);
            player.setYRot(180.0F);
            useOn(helper, player, new ItemStack(trophy.getValue()), wall, Direction.SOUTH);
            BlockState placed = helper.getBlockState(front);
            helper.assertTrue(placed.is(trophy.getValue()) && placed.getValue(TrophyBlock.FACING) == Direction.SOUTH,
                    "o troféu de " + trophy.getKey() + " não ficou na parede: " + placed);
            helper.setBlock(wall, Blocks.AIR);
            helper.assertFalse(helper.getBlockState(front).is(trophy.getValue()), "o troféu de " + trophy.getKey() + " ficou sem parede");
        }
        // no chão, sem parede, não se põe
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        ItemStack stack = new ItemStack(ModBlocks.TROPHIES.get("yeti"));
        useOn(helper, player(helper, 1.5, 3.5), stack, new BlockPos(1, 1, 1), Direction.UP);
        helper.assertFalse(helper.getBlockState(new BlockPos(1, 2, 1)).getBlock() instanceof TrophyBlock, "o troféu ficou no chão");
        finish(helper);
    }

    /** O ent dourado solta o troféu sempre. */
    @GameTest
    public void gildedEntAlwaysDropsItsTrophy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Creature ent = (Creature) helper.spawnWithNoFreeWill(Kind.byId("gilded_ent").type(), new Vec3(3.5, 2, 3.5));
        LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/gilded_ent")));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, ent).withParameter(LootContextParams.ORIGIN, ent.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
        for (int i = 0; i < 10; i++) {
            List<ItemStack> drops = table.getRandomItems(params);
            helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(ModBlocks.TROPHIES.get("gilded_ent").asItem())), "o ent dourado não soltou o troféu: " + drops);
        }
        finish(helper);
    }

    // ---------------------------------------------------------------- itens-assinatura

    /** As faixas de múmia na cabeça tiram Veneno e Fraqueza; o carvão na mão secundária dá Força a quem pega fogo. */
    @GameTest
    public void mummyWrapsAndMoltenCoal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper, 3.5, 3.5);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
        new ItemStack(LuminousItems.MUMMY_WRAPS).inventoryTick(level, player, EquipmentSlot.MAINHAND);
        helper.assertTrue(player.hasEffect(MobEffects.POISON), "as faixas tiraram o veneno fora da cabeça");
        new ItemStack(LuminousItems.MUMMY_WRAPS).inventoryTick(level, player, EquipmentSlot.HEAD);
        helper.assertFalse(player.hasEffect(MobEffects.POISON) || player.hasEffect(MobEffects.WEAKNESS), "as faixas na cabeça não tiraram veneno e fraqueza");
        ItemStack coal = new ItemStack(LuminousItems.MOLTEN_COAL);
        coal.inventoryTick(level, player, EquipmentSlot.OFFHAND);
        helper.assertFalse(player.hasEffect(MobEffects.STRENGTH), "o carvão deu Força sem fogo");
        player.igniteForSeconds(5.0F);
        coal.inventoryTick(level, player, EquipmentSlot.OFFHAND);
        helper.assertTrue(player.hasEffect(MobEffects.STRENGTH), "o carvão não deu Força com fogo");
        finish(helper);
    }

    /** O shellmet dá Velocidade II só em cima de areia. */
    @GameTest
    public void shellmetRunsOnSand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        helper.setBlock(new BlockPos(5, 1, 5), Blocks.SAND);
        Player player = player(helper, 1.5, 1.5);
        ItemStack shellmet = new ItemStack(LuminousItems.SHELLMET);
        shellmet.inventoryTick(level, player, EquipmentSlot.HEAD);
        helper.assertFalse(player.hasEffect(MobEffects.SPEED), "o shellmet deu Velocidade na pedra");
        player.setPos(helper.absoluteVec(new Vec3(5.5, 2, 5.5)));
        shellmet.inventoryTick(level, player, EquipmentSlot.HEAD);
        MobEffectInstance speed = player.getEffect(MobEffects.SPEED);
        helper.assertTrue(speed != null && speed.getAmplifier() == 1, "o shellmet não deu Velocidade II na areia: " + speed);
        finish(helper);
    }

    /** O chocalho na mão salva da morte uma vez: some, deixa 8 de vida e chama uma Sombra que vive 300 s. */
    @GameTest
    public void boneRattleCheatsDeathAndCallsAShadow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        Zombie zombie = (Zombie) helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(3.5, 2, 3.5));
        zombie.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(LuminousItems.BONE_RATTLE));
        zombie.hurtServer(level, level.damageSources().generic(), 1000.0F);
        helper.assertTrue(zombie.isAlive() && zombie.getHealth() == 8.0F, "o chocalho não salvou: vida " + zombie.getHealth());
        helper.assertTrue(zombie.getMainHandItem().isEmpty(), "o chocalho não foi gasto");
        List<Creature> shadows = level.getEntitiesOfClass(Creature.class, area(helper), c -> c.kind().id.equals("tamed_shadow"));
        helper.assertTrue(shadows.size() == 1, "o chocalho chamou " + shadows.size() + " Sombras, não 1");
        zombie.damageCooldownTime = 0;
        zombie.hurtServer(level, level.damageSources().generic(), 1000.0F);
        helper.assertTrue(zombie.isDeadOrDying(), "sem chocalho, o zumbi não morreu");
        finish(helper);
    }

    // ---------------------------------------------------------------- goblins

    /** O martelo no chão monta um grobô em cima, do jogador; e fica em recarga. */
    @GameTest
    public void hammerBuildsATameGrobot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        Player player = player(helper, 1.5, 1.5);
        ItemStack hammer = new ItemStack(GoblinItems.GOBLIN_HAMMER);
        useOn(helper, player, hammer, new BlockPos(3, 1, 3), Direction.UP);
        List<Creature> robots = level.getEntitiesOfClass(Creature.class, area(helper), c -> c.kind().goblin == Kind.Goblin.GROBOT);
        helper.assertTrue(robots.size() == 1, "o martelo montou " + robots.size() + " grobôs, não 1");
        helper.assertTrue(robots.get(0).isOwnedBy(player), "o grobô não é do jogador");
        helper.assertTrue(hammer.getDamageValue() == 5, "o martelo não gastou 5: " + hammer.getDamageValue());
        helper.assertTrue(player.getCooldowns().isOnCooldown(hammer), "o martelo não ficou em recarga");
        finish(helper);
    }

    /** A bomba sai voando como a bola do engenheiro, desenhada como o próprio item, e gasta uma. */
    @GameTest
    public void bombIsThrown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        Player player = player(helper, 3.5, 3.5);
        ItemStack bombs = new ItemStack(GoblinItems.FIRE_BOMB, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, bombs);
        bombs.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(bombs.getCount() == 2, "a bomba não foi gasta");
        List<BeastBall> balls = level.getEntitiesOfClass(BeastBall.class, area(helper).inflate(4.0));
        helper.assertTrue(balls.size() == 1 && balls.get(0).getItem().is(GoblinItems.FIRE_BOMB), "a bomba de fogo não saiu: " + balls);
        finish(helper);
    }

    /** A moeda no chão vira uma pilha de 1; clicada na pilha, ela cresce até 6. */
    @GameTest
    public void coinsStackIntoPiles(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper, 1.5, 1.5);
        ItemStack coins = new ItemStack(GoblinItems.GOBLIN_COIN, 10);
        BlockPos pile = new BlockPos(3, 2, 3);
        useOn(helper, player, coins, new BlockPos(3, 1, 3), Direction.UP);
        helper.assertTrue(helper.getBlockState(pile).is(GoblinItems.COIN_PILES[0]), "a moeda não virou pilha");
        for (int i = 1; i < 7; i++) useOn(helper, player, coins, pile, Direction.UP);
        BlockState state = helper.getBlockState(pile);
        helper.assertTrue(state.getBlock() instanceof CoinPileBlock block && block.coins == 6, "a pilha não chegou a 6: " + state);
        helper.assertTrue(coins.getCount() == 4, "foram gastas " + (10 - coins.getCount()) + " moedas, não 6");
        // sem chão firme, não se põe
        helper.setBlock(new BlockPos(1, 4, 1), Blocks.STONE);
        useOn(helper, player, coins, new BlockPos(1, 4, 1), Direction.DOWN);
        helper.assertTrue(coins.getCount() == 4 && helper.getBlockState(new BlockPos(1, 3, 1)).isAir(), "a moeda ficou pendurada no teto");
        finish(helper);
    }

    /** As orelhas na cabeça disfarçam; com o disfarce, o ferreiro forja um lingote com ouro e as duas sucatas. */
    @GameTest(environment = GOBLINS)
    public void earsDisguiseAndTheBlacksmithForges(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        Creature smith = (Creature) helper.spawnWithNoFreeWill(Kind.byId("goblin_blacksmith").type(), new Vec3(3.5, 2, 3.5));
        Player player = player(helper, 1.5, 1.5);
        player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 2));
        player.getInventory().add(new ItemStack(Items.NETHERITE_SCRAP, 2));
        player.getInventory().add(new ItemStack(GoblinItems.ENGINEER_SCRAP, 1));
        smith.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(player.getInventory().countItem(GoblinItems.GOBLIN_INGOT) == 0, "o ferreiro forjou para quem não está disfarçado");
        ItemStack ears = new ItemStack(GoblinItems.FAKE_GOBLIN_EARS);
        player.setItemSlot(EquipmentSlot.HEAD, ears);
        helper.assertTrue(GoblinFaction.isDisguised(player), "as orelhas na cabeça não disfarçam");
        ears.inventoryTick(level, player, EquipmentSlot.HEAD);
        helper.assertTrue(player.hasEffect(GoblinItems.DISGUISE), "as orelhas não deram o efeito de disfarce");
        smith.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(player.getInventory().countItem(GoblinItems.GOBLIN_INGOT) == 1, "o ferreiro não forjou o lingote");
        helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 1 && player.getInventory().countItem(Items.NETHERITE_SCRAP) == 1
                && player.getInventory().countItem(GoblinItems.ENGINEER_SCRAP) == 0, "a forja não tirou 1 de cada");
        smith.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(player.getInventory().countItem(GoblinItems.GOBLIN_INGOT) == 1, "o ferreiro forjou sem a sucata de engenheiro");
        finish(helper);
    }

    // ---------------------------------------------------------------- broto, cajado e penas

    /** O broto é comida com Regeneração, vai para a composteira e tem as duas receitas (cipó e corante verde). */
    @GameTest
    public void creepingSproutFoodCompostAndRecipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack sprout = new ItemStack(ExtraItems.CREEPING_SPROUT);
        helper.assertTrue(sprout.has(DataComponents.FOOD) && sprout.get(DataComponents.FOOD).nutrition() == 2, "o broto não é comida de 2");
        helper.assertTrue(sprout.has(DataComponents.COMPOSTABLE), "o broto não vai para a composteira");
        for (String recipe : List.of("vine_from_creeping_sprout", "green_dye_from_creeping_sprout", "summoning_staff")) {
            helper.assertTrue(level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, MysticalCreatures.id(recipe))).isPresent(), "falta a receita " + recipe);
        }
        finish(helper);
    }

    /** O cajado se liga à montaria domada (com o nome dela), a chama para perto e, nela, dá as ordens do graveto. */
    @GameTest(environment = MOUNTS)
    public void staffLinksCallsAndCommands(GameTestHelper helper) {
        floor(helper);
        MountCreature griffon = (MountCreature) helper.spawnWithNoFreeWill(Kind.byId("griffon").type(), new Vec3(5.5, 2, 5.5));
        // longe da borda e olhando para a frente: o grifo vem para 1 bloco ao lado, na direção do olhar, e o jogador falso
        // nasce virado ao acaso; do canto, metade das direções punha a caixa do grifo na parede da prova
        Player player = player(helper, 2.5, 2.5);
        player.setYRot(0.0F);
        ItemStack staff = new ItemStack(ExtraItems.SUMMONING_STAFF);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        player.interactOn(griffon, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertFalse(staff.has(ExtraItems.LINKED_MOUNT), "o cajado se ligou a uma montaria brava");
        griffon.tame(player);
        griffon.setOrderedToSit(false);
        griffon.setInSittingPose(false);
        player.interactOn(griffon, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(ExtraItems.linkedTo(staff, griffon) && staff.has(DataComponents.CUSTOM_NAME), "o cajado não se ligou ao grifo");
        helper.assertFalse(griffon.isFollowing(), "ligar o cajado já deu ordem");
        staff.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        double distance = griffon.position().distanceTo(player.position());
        helper.assertTrue(distance < 3.0, "o cajado não chamou o grifo: ele está a " + distance);
        player.interactOn(griffon, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(griffon.isFollowing(), "o cajado ligado não mandou seguir");
        finish(helper);
    }

    /** As 4 penas brilham (luz 15), não têm colisão e cada variante da firebird solta a sua quando o relógio chega a zero. */
    @GameTest(environment = MOUNTS, maxTicks = 20)
    public void firebirdDropsItsFeather(GameTestHelper helper) throws ReflectiveOperationException {
        floor(helper);
        helper.setBlock(new BlockPos(1, 2, 1), ExtraItems.FEATHERS[0]);
        BlockState feather = helper.getBlockState(new BlockPos(1, 2, 1));
        helper.assertTrue(feather.getLightEmission() == 15, "a pena não brilha 15");
        helper.assertTrue(feather.getCollisionShape(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1))).isEmpty(), "a pena tem colisão");
        MountCreature firebird = (MountCreature) helper.spawnWithNoFreeWill(Kind.byId("firebird").type(), new Vec3(4.5, 2, 4.5));
        firebird.setVariant(2);
        Field timer = MountCreature.class.getDeclaredField("featherTimer");
        timer.setAccessible(true);
        timer.setInt(firebird, 2);
        helper.succeedWhen(() -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper), item -> item.getItem().is(ExtraItems.FEATHERS[2].asItem()));
            helper.assertTrue(drops.size() == 1, "a firebird da variante 3 não soltou a pena dela");
            clear(helper);
        });
    }
}
