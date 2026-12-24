package net.mysticalcreatures.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.GoblinCampBlocks;
import net.mysticalcreatures.entity.BeastBall;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.GoblinTrader;
import net.mysticalcreatures.item.GoblinItems;
import net.mysticalcreatures.item.TavernItems;

/**
 * Os goblins da taverna e da caravana na fatia 12: o droblin que cura o dono, o bardo que empurra e anima os goblins, o
 * taverneiro e o mercador que vendem pela tela de troca (o mercador dá o chapéu de cogumelo uma vez e vira cogumelo na
 * morte), os gobs bêbados que dormem e acordam juntos, as canecas que se empilham, as bebidas, os barris que estouram, a
 * taverna de volta no acampamento e a caravana.
 */
public class TavernGameTest {
    /** As provas sem bardo, bêbado nem barril. */
    private static final String TAVERN = "mysticalcreatures:tavern";
    /** O bardo empurra e anima tudo a até 8 blocos: roda sozinho. */
    private static final String BARD = "mysticalcreatures:tavern_bard";
    /** O bêbado ferido chama os bêbados a até 16 blocos: roda sozinho. */
    private static final String DRUNK = "mysticalcreatures:tavern_drunk";
    /** O barril ardente põe fogo a até 7 blocos e solta 30 bolas de fogo: roda sozinho. */
    private static final String BARRELS = "mysticalcreatures:tavern_barrels";
    private static final TagKey<net.minecraft.world.entity.EntityType<?>> GOBLINS = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("goblins"));

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
    }

    private static Creature spawn(GameTestHelper helper, String id, double x, double z) {
        return helper.spawn(Kind.byId(id).type(), new Vec3(x, 2, z));
    }

    private static Creature still(GameTestHelper helper, String id, double x, double z) {
        return helper.spawnWithNoFreeWill(Kind.byId(id).type(), new Vec3(x, 2, z));
    }

    /** Um jogador de sobrevivência de verdade na lista do servidor (o do jogo é sempre criativo). */
    private static ServerPlayer survivor(GameTestHelper helper, double x, double z) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-survivor"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        player.snapTo(helper.absoluteVec(new Vec3(x, 2, z)), 0.0F, 0.0F);
        Guests.welcome(helper, player);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** O clique do item num bloco (relativo ao teste), na face dada, com o item na mão principal. */
    private static void useOn(GameTestHelper helper, Player player, ItemStack stack, BlockPos relative, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos pos = helper.absolutePos(relative);
        Vec3 hit = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false)));
    }

    /** Some com o que a prova criou (o servidor de provas não limpa a área entre lotes). */
    private static void clean(GameTestHelper helper) {
        for (Entity entity : helper.getLevel().getEntitiesOfClass(Entity.class, helper.getBounds().inflate(8.0), entity -> !(entity instanceof Player))) {
            entity.discard();
        }
    }

    private static Creature reload(ServerLevel level, Creature creature) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        creature.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        Creature copy = creature.kind().type().create(level, EntitySpawnReason.LOAD);
        copy.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        return copy;
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(MysticalCreatures.id(id));
    }

    // ---------------------------------------------------------------- o droblin

    /** O droblin do item nasce domado por quem o pôs, gasta o item e, com o dono ferido, atira a bola que dá Regeneração. */
    @GameTest(environment = TAVERN, maxTicks = 120)
    public void droblinHealsItsOwner(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = survivor(helper, 1.5, 1.5);
        ItemStack item = new ItemStack(TavernItems.DROBLIN_ITEM);
        useOn(helper, player, item, new BlockPos(5, 1, 5), Direction.UP);
        List<Creature> drones = helper.getLevel().getEntitiesOfClass(Creature.class, helper.getBounds().inflate(2.0), c -> c.kind().id.equals("droblin"));
        helper.assertTrue(drones.size() == 1, "o item pôs " + drones.size() + " droblins");
        Creature drone = drones.getFirst();
        helper.assertTrue(drone.isTame() && drone.getOwner() == player, "o droblin não é de quem o pôs");
        helper.assertTrue(item.isEmpty(), "o item do droblin não foi gasto");
        helper.assertFalse(drone.is(GOBLINS), "o droblin entrou na etiqueta dos goblins");
        player.setHealth(6.0F);
        helper.succeedWhen(() -> {
            helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "o dono ferido não ganhou Regeneração");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(BeastBall.class, helper.getBounds().inflate(8.0), ball -> ball.type() == BeastBall.Type.HEALING).isEmpty(),
                    "a bola de cura ficou voando depois de curar");
            clean(helper);
            remove(helper, player);
        });
    }

    // ---------------------------------------------------------------- o bardo

    /**
     * O jogador a 2 blocos do bardo leva a onda (empurrão para longe, sem dano) e, à vista dele, os goblins por perto
     * ganham Força II e Resistência II; o bardo não ganha nada.
     */
    @GameTest(environment = BARD, maxTicks = 80)
    public void bardPushesAndCheersGoblins(GameTestHelper helper) {
        floor(helper);
        Creature bard = spawn(helper, "goblin_bard", 3.5, 3.5);
        Creature goblin = still(helper, "goblin", 3.5, 6.0);
        ServerPlayer player = survivor(helper, 5.5, 3.5);
        double[] pushed = {0.0};
        helper.onEachTick(() -> {
            Vec3 away = player.position().subtract(bard.position()).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 delta = player.getDeltaMovement();
            pushed[0] = Math.max(pushed[0], delta.x * away.x + delta.z * away.z);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(pushed[0] > 0.8, "a onda não empurrou o jogador para longe (" + pushed[0] + ")");
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "a onda feriu o jogador");
            helper.assertTrue(goblin.hasEffect(MobEffects.STRENGTH) && goblin.hasEffect(MobEffects.RESISTANCE), "o goblin perto do bardo não foi animado");
            helper.assertFalse(bard.hasEffect(MobEffects.STRENGTH), "o bardo animou a si mesmo");
            clean(helper);
            remove(helper, player);
        });
    }

    // ---------------------------------------------------------------- o taverneiro e o mercador

    /** O taverneiro abre a tela de troca: caneca por 3 cogumelos marrons e as duas bebidas por 5. */
    @GameTest(environment = TAVERN)
    public void bartenderSellsDrinks(GameTestHelper helper) {
        floor(helper);
        Creature bartender = spawn(helper, "goblin_bartender", 3.5, 3.5);
        helper.assertTrue(bartender instanceof GoblinTrader, "o taverneiro não negocia");
        GoblinTrader trader = (GoblinTrader) bartender;
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
            trader.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(player.containerMenu instanceof MerchantMenu, "as trocas do taverneiro não abriram");
            player.closeContainer();
        } finally {
            remove(helper, player);
        }
        List<MerchantOffer> offers = trader.getOffers();
        helper.assertTrue(offers.size() == 3, "o taverneiro tem " + offers.size() + " ofertas");
        Item[] goods = {TavernItems.MUG, TavernItems.BLAZING_LIQUOR, TavernItems.DEADLY_LIQUOR};
        int[] prices = {3, 5, 5};
        for (int i = 0; i < 3; i++) {
            MerchantOffer offer = offers.get(i);
            helper.assertTrue(offer.getResult().is(goods[i]) && offer.getCostA().is(Items.BROWN_MUSHROOM) && offer.getCostA().getCount() == prices[i],
                    "a oferta " + i + " é " + offer.getCostA() + " por " + offer.getResult());
        }
        clean(helper);
        helper.succeed();
    }

    /**
     * O mercador sorteia um catálogo, que a gravação guarda; com ensopado de cogumelos, dá o chapéu uma vez só, e o
     * chapéu na cabeça dá Super Pulo II.
     */
    @GameTest(environment = TAVERN)
    public void merchantGivesTheHatOnce(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        GoblinTrader merchant = (GoblinTrader) spawn(helper, "goblin_merchant", 3.5, 3.5);
        List<MerchantOffer> offers = merchant.getOffers();
        helper.assertTrue(offers.size() == 4 && offers.getFirst().getResult().is(GoblinItems.BOMB_BAG)
                && offers.getFirst().getCostA().is(Items.RED_MUSHROOM) && offers.getFirst().getCostA().getCount() == 5, "o catálogo do mercador não é o do original");
        boolean first = offers.get(2).getResult().is(GoblinItems.GOAT_HIDE.asItem()) && offers.get(3).getResult().is(GoblinItems.COW_HIDE.asItem());
        boolean second = offers.get(2).getResult().is(GoblinItems.BEAR_HIDE.asItem()) && offers.get(3).getResult().is(GoblinItems.WOLF_HIDE.asItem());
        helper.assertTrue(first || second, "os couros do mercador não são de um catálogo");
        Creature copy = reload(level, merchant);
        helper.assertTrue(copy instanceof GoblinTrader loaded && loaded.getOffers().get(2).getResult().is(offers.get(2).getResult().getItem()),
                "o catálogo mudou depois de gravar");

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MUSHROOM_STEW));
        merchant.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(player.getInventory().countItem(TavernItems.MUSHROOM_HAT) == 1 && player.getInventory().countItem(Items.MUSHROOM_STEW) == 0,
                "o mercador não trocou o ensopado pelo chapéu");
        helper.assertTrue(GoblinTrader.hasGift(player), "a marca do presente não ficou");
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MUSHROOM_STEW));
        merchant.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(player.getInventory().countItem(TavernItems.MUSHROOM_HAT) == 0 && player.getMainHandItem().is(Items.MUSHROOM_STEW),
                "o mercador deu o chapéu duas vezes");
        helper.assertTrue(player.containerMenu instanceof MerchantMenu, "na segunda vez as trocas não abriram");
        player.closeContainer();
        player.getInventory().clearContent();
        ItemStack hat = new ItemStack(TavernItems.MUSHROOM_HAT);
        hat.inventoryTick(level, player, EquipmentSlot.MAINHAND);
        boolean inHand = player.hasEffect(MobEffects.JUMP_BOOST);
        hat.inventoryTick(level, player, EquipmentSlot.HEAD);
        MobEffectInstance jump = player.getEffect(MobEffects.JUMP_BOOST);
        remove(helper, player);
        helper.assertFalse(inHand, "o chapéu na mão deu Super Pulo");
        helper.assertTrue(jump != null && jump.getAmplifier() == 1, "o chapéu na cabeça não dá Super Pulo II");
        clean(helper);
        helper.succeed();
    }

    /** Nuvem de poção não fere o mercador; morto, ele vira o cogumelo-trampolim onde estava. */
    @GameTest(environment = TAVERN, maxTicks = 80)
    public void merchantBecomesAMushroomPad(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature merchant = spawn(helper, "goblin_merchant", 3.5, 3.5);
        AreaEffectCloud cloud = new AreaEffectCloud(level, merchant.getX(), merchant.getY(), merchant.getZ());
        helper.assertFalse(merchant.hurtServer(level, level.damageSources().indirectMagic(cloud, null), 2.0F), "a nuvem feriu o mercador");
        BlockPos where = merchant.blockPosition();
        merchant.kill(level);
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getBlockState(where).is(GoblinCampBlocks.MUSHROOM_PAD), "o mercador morto não virou cogumelo");
            clean(helper);
        });
    }

    // ---------------------------------------------------------------- os gobs bêbados

    /** Quem fere o bêbado que dorme o acorda e vira alvo dos outros bêbados; o sono e a etiqueta de goblin ficam. */
    @GameTest(environment = DRUNK)
    public void drunksWakeUpTogether(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Creature sleeper = spawn(helper, "drunk_goblin_runt", 1.5, 1.5);
        Creature friend = spawn(helper, "drunk_goblin_runt", 5.5, 5.5);
        sleeper.setShiftKeyDown(true);
        sleeper.goblinState().sitting = true;
        Creature copy = reload(level, sleeper);
        helper.assertTrue(copy.isShiftKeyDown(), "o bêbado acordou ao gravar");
        helper.assertTrue(sleeper.is(GOBLINS) && Kind.byId("drunk_goblin_runt").goblin.fights, "o bêbado não entra no alerta do acampamento");

        ServerPlayer player = survivor(helper, 3.5, 1.5);
        sleeper.hurtServer(level, level.damageSources().playerAttack(player), 1.0F);
        boolean awake = !sleeper.isShiftKeyDown();
        boolean bothAngry = sleeper.getTarget() == player && friend.getTarget() == player;
        remove(helper, player);
        helper.assertTrue(awake, "o bêbado ferido não acordou");
        helper.assertTrue(bothAngry, "os bêbados não miraram quem bateu (" + sleeper.getTarget() + ", " + friend.getTarget() + ")");
        clean(helper);
        helper.succeed();
    }

    // ---------------------------------------------------------------- canecas, bebidas e barris

    /**
     * A caneca no chão põe uma pilha virada para o jogador e, na pilha, junta mais uma até 4; a quinta vai em cima.
     * Cada pilha solta as canecas que tem; a bebida dá Disfarce, Náusea, Força II e Resistência II; a ardente põe fogo
     * e a mortal envenena.
     */
    @GameTest(environment = TAVERN)
    public void mugsStackAndDrinksWork(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(3.5, 2, 0.5)));
        ItemStack mugs = new ItemStack(TavernItems.MUG, 5);
        BlockPos stack = new BlockPos(3, 2, 3);
        useOn(helper, player, mugs, new BlockPos(3, 1, 3), Direction.UP);
        BlockState first = helper.getBlockState(stack);
        helper.assertTrue(first.is(block("mugs")), "a caneca não foi para o chão: " + first);
        Direction facing = first.getValue(HorizontalDirectionalBlock.FACING);
        for (String next : List.of("mugs_2", "mugs_3", "mugs_4")) {
            useOn(helper, player, mugs, stack, Direction.UP);
            BlockState state = helper.getBlockState(stack);
            helper.assertTrue(state.is(block(next)) && state.getValue(HorizontalDirectionalBlock.FACING) == facing, "a pilha não virou " + next + ": " + state);
        }
        useOn(helper, player, mugs, stack, Direction.UP);
        helper.assertTrue(helper.getBlockState(stack).is(block("mugs_4")) && helper.getBlockState(stack.above()).is(block("mugs")), "a quinta caneca não foi para cima");
        helper.assertTrue(mugs.isEmpty(), "sobraram " + mugs.getCount() + " canecas");

        BlockPos at = helper.absolutePos(stack);
        for (int count = 1; count <= 4; count++) {
            String id = count == 1 ? "mugs" : "mugs_" + count;
            int dropped = Block.getDrops(block(id).defaultBlockState(), level, at, null, null, ItemStack.EMPTY).stream().filter(s -> s.is(TavernItems.MUG)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(dropped == count, id + " solta " + dropped + " canecas");
        }
        helper.assertTrue(Block.getDrops(block("plates_4").defaultBlockState(), level, at, null, null, ItemStack.EMPTY).stream().anyMatch(s -> s.is(block("plates_4").asItem())),
                "os pratos não soltam a si mesmos");

        new ItemStack(TavernItems.MUG).finishUsingItem(level, player);
        helper.assertTrue(player.hasEffect(GoblinItems.DISGUISE) && player.hasEffect(MobEffects.NAUSEA), "a caneca não disfarçou nem embebedou");
        helper.assertTrue(player.getEffect(MobEffects.STRENGTH).getAmplifier() == 1 && player.getEffect(MobEffects.RESISTANCE).getAmplifier() == 1,
                "a caneca não deu Força II e Resistência II");
        new ItemStack(TavernItems.BLAZING_LIQUOR).finishUsingItem(level, player);
        helper.assertTrue(player.getRemainingFireTicks() > 0, "a bebida ardente não pôs fogo");
        new ItemStack(TavernItems.DEADLY_LIQUOR).finishUsingItem(level, player);
        helper.assertTrue(player.hasEffect(MobEffects.POISON), "a bebida mortal não envenenou");
        helper.succeed();
    }

    /**
     * O barril ardente estoura em fogo, põe fogo em quem está a até 7 blocos e solta 30 bolas de fogo; o mortal cega e
     * envenena (nível II) quem está a até 6. Uma flecha no barril também o estoura.
     */
    @GameTest(environment = BARRELS, maxTicks = 40)
    public void barrelsBurst(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Villager near = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new Vec3(4.5, 2, 4.5));
        BlockPos deadly = new BlockPos(5, 2, 1);
        helper.setBlock(deadly, GoblinCampBlocks.DEADLY_BARREL);
        GoblinCampBlocks.LiquorBarrelBlock.burst(level, helper.absolutePos(deadly), false);
        helper.assertTrue(helper.getBlockState(deadly).isAir(), "o barril mortal não sumiu");
        MobEffectInstance blind = near.getEffect(MobEffects.BLINDNESS);
        MobEffectInstance poison = near.getEffect(MobEffects.POISON);
        helper.assertTrue(blind != null && blind.getAmplifier() == 1 && poison != null && poison.getAmplifier() == 1, "o barril mortal não cegou e envenenou");

        BlockPos blazing = new BlockPos(1, 2, 1);
        helper.setBlock(blazing, GoblinCampBlocks.BLAZING_BARREL);
        net.minecraft.world.entity.projectile.arrow.Arrow arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, 0, 0, 0, new ItemStack(Items.ARROW), null);
        BlockPos at = helper.absolutePos(blazing);
        helper.getBlockState(blazing).onProjectileHit(level, helper.getBlockState(blazing),
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false), arrow);
        helper.assertTrue(helper.getBlockState(blazing).getBlock() instanceof BaseFireBlock, "o barril ardente não virou fogo");
        helper.assertTrue(near.isOnFire(), "o barril ardente não pôs fogo no aldeão");
        int balls = level.getEntitiesOfClass(BeastBall.class, helper.getBounds().inflate(8.0), ball -> ball.type() == BeastBall.Type.BARREL_FIRE).size();
        helper.assertTrue(balls == 30, "o barril ardente soltou " + balls + " bolas de fogo");
        arrow.discard();
        for (int x = 0; x <= 6; x++) for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
        clean(helper);
        helper.succeed();
    }

    // ---------------------------------------------------------------- a taverna e a caravana

    /**
     * A taverna volta para o pool das cabanas grandes (peso 2), com o bardo, o taverneiro e os bêbados; a caravana
     * carrega com o espaçamento do original, o mercador e o baú com a tabela dela, e o mapa aponta para o acampamento.
     */
    @GameTest(environment = TAVERN)
    public void tavernAndCaravanAreBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplatePool pool = level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getValue(MysticalCreatures.id("goblin_camp/big_hut"));
        helper.assertTrue(pool != null, "o pool das cabanas grandes não carregou");
        long taverns = pool.getShuffledTemplates(level.getRandom()).stream().filter(e -> e.toString().contains("mysticalcreatures:goblin_camp/hut/big_3")).count();
        helper.assertTrue(taverns == 2, "a taverna aparece " + taverns + " vezes no pool, não 2");
        CompoundTag tavern = template(helper, "structure/goblin_camp/hut/big_3.nbt");
        helper.assertTrue(count(tavern, "mysticalcreatures:goblin_bard") == 1 && count(tavern, "mysticalcreatures:goblin_bartender") == 1
                && count(tavern, "mysticalcreatures:drunk_goblin_runt") == 9, "a taverna não tem o bardo, o taverneiro e os 9 bêbados");

        Structure caravan = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(MysticalCreatures.id("goblin_caravan"));
        helper.assertTrue(caravan != null, "a caravana não carregou");
        StructureSet set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(MysticalCreatures.id("goblin_caravan"));
        helper.assertTrue(set != null && set.placement() instanceof RandomSpreadStructurePlacement spread && spread.spacing() == 30 && spread.separation() == 15,
                "o espaçamento da caravana não é o do original");
        CompoundTag template = template(helper, "structure/goblin_caravan.nbt");
        helper.assertTrue(count(template, "mysticalcreatures:goblin_merchant") == 1, "a caravana não tem o mercador");
        boolean chest = template.getListOrEmpty("blocks").compoundStream()
                .anyMatch(b -> b.getCompoundOrEmpty("nbt").getStringOr("LootTable", "").equals("mysticalcreatures:chests/goblin_caravan"));
        helper.assertTrue(chest, "o baú da caravana não usa a tabela dela");
        helper.assertTrue(level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/goblin_caravan")))
                != LootTable.EMPTY, "a tabela do baú da caravana não carregou");
        var maps = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(TagKey.create(Registries.STRUCTURE, MysticalCreatures.id("on_goblin_camp_maps")));
        helper.assertTrue(maps.isPresent() && maps.get().stream().anyMatch(h -> h.is(MysticalCreatures.id("goblin_camp"))), "o mapa da caravana não aponta para o acampamento");
        helper.succeed();
    }

    private static CompoundTag template(GameTestHelper helper, String path) {
        ServerLevel level = helper.getLevel();
        var resource = level.getServer().getResourceManager().getResource(MysticalCreatures.id(path));
        helper.assertTrue(resource.isPresent(), "o molde " + path + " não existe");
        try (var in = resource.get().open()) {
            return net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        } catch (java.io.IOException e) {
            throw helper.assertionException(Component.literal("o molde " + path + " não abriu: " + e));
        }
    }

    private static long count(CompoundTag template, String id) {
        return template.getListOrEmpty("entities").compoundStream().filter(e -> e.getCompoundOrEmpty("nbt").getStringOr("id", "").equals(id)).count();
    }
}
