package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.DwarfEggBlock;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Dwarf;
import net.mysticalcreatures.entity.DwarfColony;
import net.mysticalcreatures.entity.DwarfHammer;
import net.mysticalcreatures.entity.DwarfMenus;
import net.mysticalcreatures.entity.DwarfPatrols;
import net.mysticalcreatures.entity.DwarfQuests;
import net.mysticalcreatures.entity.DwarfReputation;
import net.mysticalcreatures.entity.GolemMole;
import net.mysticalcreatures.entity.SkeletonDwarf;
import net.mysticalcreatures.item.DwarfItems;

/**
 * Os anões do Dwarfs Tyranny (fatia 14): números, reputação, pedido de gema, loja, missões, alarme, descanso, conversa, o
 * que fica do anão morto, os seis esqueletos, a patrulha e o golem toupeira.
 */
public class DwarfsGameTest {
    private static final String CALM = "mysticalcreatures:dwarfs", ALARM = "mysticalcreatures:dwarfs_alarm", FIGHT = "mysticalcreatures:dwarfs_fight",
            PATROL = "mysticalcreatures:dwarfs_patrol", GOLEM = "mysticalcreatures:dwarfs_golem";
    /** De noite, para os esqueletos não queimarem no meio da prova. */
    private static final String SKELETONS = "mysticalcreatures:dwarfs_skeletons", SKELETON_KING = "mysticalcreatures:dwarfs_skeleton_king", BARREL = "mysticalcreatures:dwarfs_barrel";

    /** Uma caixa de pedra fechada dos lados, para ninguém visitar a prova vizinha. */
    private static void room(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                boolean wall = x == 0 || z == 0 || x == 7 || z == 7;
                for (int y = 1; y <= 4; y++) helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : Blocks.AIR);
                helper.setBlock(new BlockPos(x, 5, z), Blocks.GLASS);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Creature> T born(GameTestHelper helper, String id, double x, double z) {
        return (T) helper.spawn(Kind.byId(id).type(), new Vec3(x, 1, z), EntitySpawnReason.SPAWN_ITEM_USE);
    }

    private static Player player(GameTestHelper helper, double x, double z, double reputation) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(x, 1, z)), 0.0F, 0.0F);
        DwarfReputation.set(player, reputation);
        return player;
    }

    /** Um jogador de verdade no mundo, que os anões enxergam; sai com {@link #leave}. */
    private static ServerPlayer guest(GameTestHelper helper, double x, double z, double reputation) {
        // o do jogo está sempre no criativo, que ninguém ataca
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
        DwarfReputation.set(player, reputation);
        Guests.welcome(helper, player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }

    private static void use(LivingEntity target, Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(target, InteractionHand.MAIN_HAND, target.position());
    }

    private static List<ItemEntity> items(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1.0));
    }

    // ---------------------------------------------------------------- números

    @GameTest(environment = CALM)
    public void numbersMatchTheOriginal(GameTestHelper helper) {
        // vida, armadura, dano, empurrão, resistência, alcance, altura
        Object[][] table = {
                {"dwarf_king", 80.0, 10.0, 12.0, 0.8, 0.45, 20.0, 1.5}, {"dwarf_guard", 40.0, 6.0, 7.0, 0.5, 0.3, 16.0, 1.5},
                {"dwarf_blacksmith", 20.0, 0.0, 5.0, 0.0, 0.0, 16.0, 1.5}, {"dwarf_villager", 20.0, 0.0, 5.0, 0.0, 0.0, 16.0, 1.5},
                {"dwarf_innkeeper", 20.0, 0.0, 5.0, 0.0, 0.0, 16.0, 1.5}, {"dwarf_jeweler", 20.0, 0.0, 5.0, 0.0, 0.0, 16.0, 1.5},
                {"skeleton_dwarf_king", 64.0, 8.0, 9.6, 0.8, 0.45, 20.0, 1.53}, {"skeleton_dwarf_guard", 32.0, 4.8, 5.6, 0.5, 0.3, 16.0, 1.53},
                {"skeleton_dwarf_blacksmith", 16.0, 0.0, 4.0, 0.0, 0.0, 16.0, 1.62}, {"skeleton_dwarf_villager", 16.0, 0.0, 4.0, 0.25, 0.0, 16.0, 1.35},
                {"skeleton_dwarf_innkeeper", 16.0, 0.0, 4.0, 0.0, 0.0, 16.0, 1.62}, {"skeleton_dwarf_jeweler", 16.0, 0.0, 4.0, 0.25, 0.0, 16.0, 1.35},
                {"golem_mole", 20.0, 0.0, 3.0, 0.0, 0.0, 16.0, 1.0}};
        List<String> wrong = new ArrayList<>();
        for (Object[] row : table) {
            Creature mob = born(helper, (String) row[0], 3.5, 3.5);
            var attributes = List.of(Attributes.MAX_HEALTH, Attributes.ARMOR, Attributes.ATTACK_DAMAGE, Attributes.ATTACK_KNOCKBACK, Attributes.KNOCKBACK_RESISTANCE, Attributes.FOLLOW_RANGE);
            for (int i = 0; i < attributes.size(); i++) {
                double value = mob.getAttributeBaseValue(attributes.get(i));
                if (Math.abs(value - (double) row[i + 1]) > 1.0E-4) wrong.add(row[0] + " " + attributes.get(i).getRegisteredName() + " = " + value);
            }
            if (Math.abs(mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) - 0.2) > 1.0E-4) wrong.add(row[0] + ": velocidade");
            if (Math.abs(mob.getBbHeight() - (double) row[7]) > 1.0E-3) wrong.add(row[0] + ": altura " + mob.getBbHeight());
            if (((String) row[0]).endsWith("guard") != mob.getMainHandItem().is(Items.IRON_SWORD)) wrong.add(row[0] + ": espada");
            mob.discard();
        }
        if (DwarfItems.gems().size() != 23) wrong.add("eram 23 gemas");
        if (DwarfQuests.ALL.size() != 85) wrong.add("eram 85 missões, há " + DwarfQuests.ALL.size());
        for (DwarfQuests.Quest quest : DwarfQuests.ALL.values()) {
            if (quest.type() == DwarfQuests.Type.COLLECT && quest.targetItem() == Items.AIR) wrong.add(quest.id() + ": item que não existe");
            if (quest.type() == DwarfQuests.Type.BREAK && !quest.target().getPath().equals("any") && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(quest.target())) wrong.add(quest.id() + ": bloco que não existe");
            if (quest.type() == DwarfQuests.Type.KILL && !quest.target().getPath().equals("any") && !net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(quest.target())) wrong.add(quest.id() + ": criatura que não existe");
            if (quest.reward() != null && quest.rewardItem() == Items.AIR) wrong.add(quest.id() + ": recompensa que não existe");
        }
        if (!wrong.isEmpty()) helper.fail(String.join("; ", wrong));
        helper.succeed();
    }

    // ---------------------------------------------------------------- reputação, gema, loja e missões

    @GameTest(environment = CALM)
    public void reputationStaysInBoundsAndMakesOutcasts(GameTestHelper helper) {
        Player player = player(helper, 3.5, 3.5, 0.0);
        DwarfReputation.add(player, 9.0);
        helper.assertTrue(DwarfReputation.of(player) == 5.0, "passou de 5");
        helper.assertFalse(DwarfReputation.isHostile(player), "querido e odiado");
        DwarfReputation.add(player, -20.0);
        helper.assertTrue(DwarfReputation.of(player) == -5.0 && DwarfReputation.isHostile(player), "a -5 ninguém o ataca");
        player.discard();
        helper.succeed();
    }

    /** A gema pedida vale reputação na hora e, comida, volta como recompensa. */
    @GameTest(environment = CALM, maxTicks = 120)
    public void villagerTradesTheGemItWants(GameTestHelper helper) {
        room(helper);
        Dwarf dwarf = born(helper, "dwarf_villager", 3.5, 3.5);
        Player player = player(helper, 3.5, 5.0, 0.0);
        dwarf.setRequest(new ItemStack(DwarfItems.EPIC_GEMS.getFirst()));
        ItemStack gems = new ItemStack(DwarfItems.EPIC_GEMS.getFirst(), 2);
        use(dwarf, player, gems);
        helper.assertTrue(gems.getCount() == 1, "a gema não foi entregue");
        helper.assertTrue(DwarfReputation.of(player) == 3.0, "a gema épica vale 3, deu " + DwarfReputation.of(player));
        helper.assertTrue(dwarf.request().isEmpty() && dwarf.gift().is(DwarfItems.EPIC_GEMS.getFirst()) && dwarf.action() == Creature.Action.EAT, "não come a gema");
        helper.runAfterDelay(Dwarf.EXCHANGE_TICKS + 4, () -> {
            helper.assertFalse(items(helper).isEmpty(), "não jogou a recompensa");
            helper.assertTrue(dwarf.gift().isEmpty(), "ficou com o presente na mão");
            player.discard();
            helper.succeed();
        });
    }

    /** O que o servidor faz quando o jogador escolhe uma troca na lista. */
    private static void choose(DwarfMenus.Shop shop, int trade) {
        shop.setSelectionHint(trade);
        shop.tryMoveItems(trade);
    }

    @GameTest(environment = CALM)
    public void shopSellsForReputation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper);
        Dwarf smith = born(helper, "dwarf_blacksmith", 3.5, 3.5);
        List<DwarfMenus.Offer> offers = DwarfMenus.offers(smith);
        helper.assertTrue(offers.size() == 4 && offers.equals(DwarfMenus.offers(smith)), "a loja não tem quatro ofertas fixas no dia");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.snapTo(helper.absoluteVec(new Vec3(3.5, 1, 5.0)), 0.0F, 0.0F);
            player.getInventory().clearContent();
            DwarfReputation.set(player, 5.0);
            use(smith, player, ItemStack.EMPTY);
            helper.assertTrue(player.containerMenu instanceof DwarfMenus.Shop, "a loja não abriu");
            DwarfMenus.Shop shop = (DwarfMenus.Shop) player.containerMenu;
            Slot payment = shop.getSlot(0), result = shop.getSlot(2);
            helper.assertTrue(shop.getOffers().size() == 4, "a tela não mostra as quatro ofertas");
            helper.assertTrue(payment.getItem().is(DwarfItems.REPUTATION) && payment.getItem().getCount() == 5, "o pagamento não mostra a reputação: " + payment.getItem());
            // cada escolha da lista põe à venda o item dela, e só o que a reputação cobre
            for (int i = 0; i < 4; i++) {
                choose(shop, i);
                helper.assertTrue(result.getItem().is(offers.get(i).item()) && result.getItem().getCount() == offers.get(i).count(), "a escolha " + i + " põe à venda " + result.getItem());
            }
            DwarfMenus.Offer dear = offers.getLast(), cheap = offers.getFirst();
            shop.clicked(2, 0, ContainerInput.PICKUP, player);
            shop.broadcastChanges();
            helper.assertTrue(DwarfReputation.of(player) == 5.0 - dear.price(), "não cobrou " + dear.price());
            helper.assertTrue(shop.getCarried().is(dear.item()) && shop.getCarried().getCount() == dear.count(), "não entregou " + dear.item());
            helper.assertTrue(5 - dear.price() == 0 ? payment.getItem().is(Items.BARRIER) : payment.getItem().getCount() == 5 - dear.price(), "as fichas não baixaram: " + payment.getItem());
            // as fichas não saem da casa, e nada entra no lugar delas
            DwarfReputation.set(player, 3.5);
            shop.setCarried(ItemStack.EMPTY);
            shop.broadcastChanges();
            for (ContainerInput input : List.of(ContainerInput.PICKUP, ContainerInput.QUICK_MOVE, ContainerInput.THROW, ContainerInput.SWAP)) shop.clicked(0, 0, input, player);
            helper.assertTrue(shop.getCarried().isEmpty() && player.getInventory().isEmpty(), "a ficha saiu do pagamento");
            shop.setCarried(new ItemStack(Items.DIRT));
            shop.clicked(0, 0, ContainerInput.PICKUP, player);
            shop.clicked(1, 0, ContainerInput.PICKUP, player);
            helper.assertTrue(shop.getCarried().is(Items.DIRT) && payment.getItem().is(DwarfItems.REPUTATION) && payment.getItem().getCount() == 3, "outro item entrou no pagamento");
            shop.setCarried(ItemStack.EMPTY);
            // o que não chega para o preço não vende, e a tela não pula para outra oferta
            for (int i = 0; i < 4; i++) {
                DwarfReputation.set(player, offers.get(i).price() - 0.5);
                shop.broadcastChanges();
                choose(shop, i);
                helper.assertTrue(result.getItem().isEmpty(), "vendeu fiado: " + result.getItem());
                shop.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            }
            DwarfReputation.set(player, 0.0);
            shop.broadcastChanges();
            helper.assertTrue(payment.getItem().is(Items.BARRIER) && player.getInventory().isEmpty(), "sem reputação, o pagamento mostra " + payment.getItem());
            // com a mochila cheia a compra com shift não sai; com lugar, compra enquanto houver reputação
            DwarfReputation.set(player, 5.0);
            shop.broadcastChanges();
            choose(shop, 0);
            for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            shop.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(DwarfReputation.of(player) == 5.0, "cobrou por uma compra que não coube");
            player.getInventory().clearContent();
            shop.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            int times = 5 / cheap.price();
            helper.assertTrue(DwarfReputation.of(player) == 5.0 - times * cheap.price(), "o shift deixou " + DwarfReputation.of(player) + " de reputação");
            helper.assertTrue(player.getInventory().countItem(cheap.item()) == times * cheap.count(), "o shift entregou " + player.getInventory().countItem(cheap.item()));
            DwarfReputation.set(player, 2.0);
            shop.broadcastChanges();
            player.closeContainer();
            helper.assertTrue(player.getInventory().countItem(DwarfItems.REPUTATION) == 0 && player.getInventory().countItem(Items.BARRIER) == 0, "as fichas foram para a mochila");
            use(smith, player, ItemStack.EMPTY);
            helper.assertTrue(player.containerMenu instanceof DwarfMenus.Shop, "a loja não abriu de novo");
            player.closeContainer();
            // malvisto não é atendido
            DwarfReputation.set(player, -2.0);
            use(smith, player, ItemStack.EMPTY);
            helper.assertFalse(player.containerMenu instanceof DwarfMenus.Shop, "atendeu quem tem -2");
            helper.assertTrue(smith.action() == Creature.Action.NO, "não fez que não com a cabeça");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void kingGivesQuests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper);
        Dwarf king = born(helper, "dwarf_king", 3.5, 3.5);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.snapTo(helper.absoluteVec(new Vec3(3.5, 1, 5.0)), 0.0F, 0.0F);
            DwarfReputation.set(player, 0.0);
            List<DwarfQuests.Offer> offers = DwarfQuests.offers(player, king.getUUID(), 0L);
            helper.assertTrue(offers.size() == 3 && offers.stream().map(offer -> offer.quest().id()).distinct().count() == 3, "não são três missões diferentes");
            use(king, player, ItemStack.EMPTY);
            helper.assertTrue(player.containerMenu instanceof DwarfMenus.Quests, "o quadro não abriu");
            player.containerMenu.clicked(11, 0, ContainerInput.PICKUP, player);
            helper.assertTrue(DwarfQuests.active(player) != null, "a missão não foi aceita");
            player.containerMenu.clicked(11, 1, ContainerInput.PICKUP, player);
            helper.assertTrue(DwarfQuests.active(player) == null, "a missão não foi abandonada");
            // uma de juntar e uma de matar, até o fim
            DwarfQuests.Quest collect = DwarfQuests.ALL.values().stream().filter(quest -> quest.type() == DwarfQuests.Type.COLLECT).findFirst().orElseThrow();
            DwarfQuests.accept(player, new DwarfQuests.Offer(collect, 3));
            helper.assertTrue(DwarfQuests.claim(player).isEmpty(), "entregou de mãos vazias");
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(collect.targetItem(), 5));
            player.containerMenu.clicked(11, 0, ContainerInput.PICKUP, player);
            helper.assertTrue(DwarfQuests.active(player) == null && player.getInventory().countItem(collect.targetItem()) == 2, "não levou os três itens");
            helper.assertTrue(DwarfReputation.of(player) == Math.min(5.0, collect.reputation()), "a recompensa não deu reputação");
            DwarfQuests.Quest kill = DwarfQuests.ALL.values().stream().filter(quest -> quest.type() == DwarfQuests.Type.KILL
                    && quest.target().getPath().equals("zombie")).findFirst().orElseThrow();
            DwarfQuests.accept(player, new DwarfQuests.Offer(kill, 1));
            Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(5.5, 1, 5.5));
            zombie.hurtServer(level, level.damageSources().playerAttack(player), 100.0F);
            helper.assertTrue(DwarfQuests.progress(player, DwarfQuests.active(player)) == 1, "a morte do zumbi não contou");
            helper.assertTrue(DwarfQuests.claim(player).isPresent(), "a missão cumprida não foi paga");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- descanso e conversa

    @GameTest(environment = CALM, maxTicks = 400)
    public void hurtDwarfSitsToHeal(GameTestHelper helper) {
        room(helper);
        Dwarf dwarf = born(helper, "dwarf_innkeeper", 3.5, 3.5);
        dwarf.setHealth(18.0F);
        boolean[] sat = {false};
        helper.onEachTick(() -> sat[0] |= dwarf.isInSittingPose());
        helper.succeedWhen(() -> {
            helper.assertTrue(sat[0], "não sentou");
            helper.assertTrue(dwarf.getHealth() >= 20.0F, "não se curou");
            helper.assertFalse(dwarf.isInSittingPose(), "não levantou");
        });
    }

    @GameTest(environment = CALM, maxTicks = 900)
    public void dwarvesStopToTalk(GameTestHelper helper) {
        room(helper);
        Dwarf one = born(helper, "dwarf_villager", 2.5, 3.5), other = born(helper, "dwarf_jeweler", 4.5, 3.5);
        helper.succeedWhen(() -> helper.assertTrue(one.action() == Creature.Action.TALK_A && other.action() == Creature.Action.TALK_B
                || one.action() == Creature.Action.TALK_B && other.action() == Creature.Action.TALK_A, "não conversaram"));
    }

    // ---------------------------------------------------------------- morte, ovo e esqueleto

    @GameTest(environment = FIGHT)
    public void slainDwarfLeavesAnEggOrASkeleton(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper);
        // o primeiro golpe já custa um ponto: só quem ainda fica em zero ou mais ganha o ovo
        Player neutral = player(helper, 5.5, 5.5, 1.0), hated = player(helper, 5.5, 2.5, -5.0);
        Dwarf first = born(helper, "dwarf_jeweler", 2.5, 5.5);
        first.hurtServer(level, level.damageSources().playerAttack(neutral), 100.0F);
        List<FallingBlockEntity> eggs = level.getEntitiesOfClass(FallingBlockEntity.class, helper.getBounds().inflate(1.0), block -> block.getBlockState().getBlock() instanceof DwarfEggBlock);
        helper.assertTrue(eggs.size() == 1, "o anão morto não deixou o ovo");
        helper.assertTrue(DwarfReputation.of(neutral) == -1.0, "matar um anão custa dois pontos, ficou em " + DwarfReputation.of(neutral));
        Dwarf second = born(helper, "dwarf_blacksmith", 2.5, 2.5);
        second.hurtServer(level, level.damageSources().playerAttack(hated), 100.0F);
        List<SkeletonDwarf> skeletons = level.getEntitiesOfClass(SkeletonDwarf.class, helper.getBounds().inflate(1.0));
        helper.assertTrue(skeletons.size() == 1 && skeletons.getFirst().kind().id.equals("skeleton_dwarf_blacksmith"), "o morto pelo odiado não voltou como esqueleto");
        skeletons.getFirst().discard();
        neutral.discard();
        hated.discard();
        helper.succeed();
    }

    @GameTest(environment = CALM)
    public void eggHatchesItsDwarf(GameTestHelper helper) {
        room(helper);
        for (var entry : ModBlocks.DWARF_EGGS.entrySet()) {
            BlockPos pos = new BlockPos(3, 1, 3);
            helper.setBlock(pos, entry.getValue());
            Creature born = ((DwarfEggBlock) entry.getValue()).hatch(helper.getLevel(), helper.absolutePos(pos));
            helper.assertTrue(born instanceof Dwarf dwarf && dwarf.kind().id.equals(entry.getKey()), entry.getKey() + ": nasceu " + born);
            helper.assertBlockPresent(Blocks.AIR, pos);
            born.discard();
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- guarda, rei e alarme

    @GameTest(environment = FIGHT, maxTicks = 500)
    public void guardFightsMonstersAndOutcastsOnly(GameTestHelper helper) {
        room(helper);
        Dwarf guard = born(helper, "dwarf_guard", 2.5, 2.5);
        ServerPlayer player = guest(helper, 5.5, 5.5, 0.0);
        // o guarda procura alvo de vez em quando, ao acaso: espera até ele achar
        helper.startSequence().thenIdle(30).thenExecute(() -> {
            helper.assertTrue(guard.getTarget() == null, "atacou o neutro");
            DwarfReputation.set(player, -5.0);
        }).thenWaitUntil(() -> helper.assertTrue(guard.getTarget() == player, "não atacou o odiado")).thenExecute(() -> DwarfReputation.set(player, 0.0)).thenIdle(5).thenExecute(() -> {
            helper.assertTrue(guard.getTarget() == null, "não perdoou");
            leave(player);
            Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new Vec3(5.5, 1, 5.5));
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            helper.succeedWhen(() -> helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "não bateu no zumbi"));
        });
    }

    /** O estouro do rei no 14º tick fere quem está a 3,5 blocos. */
    @GameTest(environment = SKELETONS, maxTicks = 200)
    public void kingSmashesTheGround(GameTestHelper helper) {
        room(helper);
        Dwarf king = born(helper, "dwarf_king", 2.5, 2.5);
        Zombie zombie = bait(helper, 4.0, 4.0);
        boolean[] smashed = {false};
        helper.onEachTick(() -> smashed[0] |= king.action() == Creature.Action.SMASH);
        helper.succeedWhen(() -> helper.assertTrue(smashed[0] && zombie.getHealth() < 500.0F && king.action() != Creature.Action.SMASH, "não estourou o chão"));
    }

    /** O civil que vê um odiado corre ao tambor e o bate três vezes; aí os guardas caçam o jogador. */
    @GameTest(environment = ALARM, maxTicks = 500)
    public void messengerRaisesTheAlarm(GameTestHelper helper) {
        room(helper);
        BlockPos drum = new BlockPos(1, 1, 1);
        helper.setBlock(drum, ModBlocks.COLONY_DRUM);
        born(helper, "dwarf_villager", 3.5, 4.5);
        ServerPlayer player = guest(helper, 6.5, 6.5, -5.0);
        helper.succeedWhen(() -> {
            helper.assertTrue(DwarfColony.isRaised(helper.getLevel(), helper.absolutePos(drum)), "o alarme não soou");
            leave(player);
        });
    }

    @GameTest(environment = PATROL, maxTicks = 200)
    public void drumGathersTheColony(GameTestHelper helper) {
        room(helper);
        BlockPos drum = new BlockPos(1, 1, 1);
        helper.setBlock(drum, ModBlocks.COLONY_DRUM);
        Dwarf dwarf = born(helper, "dwarf_guard", 5.5, 5.5);
        helper.assertTrue(helper.absolutePos(drum).equals(DwarfColony.nearestDrum(helper.getLevel(), dwarf.blockPosition())), "o tambor não é um ponto de interesse");
        DwarfColony.gather(helper.getLevel(), helper.absolutePos(drum));
        helper.succeedWhen(() -> helper.assertTrue(dwarf.distanceToSqr(helper.absoluteVec(new Vec3(1.5, 1, 1.5))) <= 9.0, "não atendeu ao tambor"));
    }

    // ---------------------------------------------------------------- patrulha

    @GameTest(environment = FIGHT, maxTicks = 300)
    public void patrolFollowsAndDefendsItsKing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper);
        Dwarf king = DwarfPatrols.spawnAt(level, helper.absolutePos(new BlockPos(2, 1, 2)), helper.absolutePos(new BlockPos(5, 1, 5)));
        helper.assertTrue(king != null, "a patrulha não veio");
        List<Dwarf> guards = level.getEntitiesOfClass(Dwarf.class, helper.getBounds().inflate(6.0), dwarf -> dwarf.job() == Kind.Dwarf.GUARD && dwarf.tickCount == 0);
        helper.assertTrue(guards.size() == 4, "eram quatro guardas, vieram " + guards.size());
        for (int i = 0; i < 4; i++) guards.get(i).snapTo(helper.absoluteVec(new Vec3(1.5 + i % 2, 1, 1.5 + i / 2)), 0.0F, 0.0F);
        // a marcha às vezes se atrasa: espera ele chegar em vez de olhar num instante só
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(king.distanceToSqr(helper.absoluteVec(new Vec3(5.5, 1, 5.5))) < 9.0, "o rei não andou até o ponto de encontro")).thenExecute(() -> {
            Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(1.5, 1, 5.5));
            king.hurtServer(level, level.damageSources().mobAttack(zombie), 1.0F);
            helper.assertTrue(guards.stream().anyMatch(guard -> guard.getTarget() == zombie), "os guardas não defenderam o rei");
            guards.forEach(Dwarf::discard);
            king.discard();
        }).thenSucceed();
    }

    // ---------------------------------------------------------------- esqueletos

    private static Zombie bait(GameTestHelper helper, double x, double z) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(x, 1, z));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
        zombie.setHealth(500.0F);
        zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        // sem isto o sol o queimaria, e pareceria apanhar
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        return zombie;
    }

    @GameTest(environment = SKELETONS, maxTicks = 200)
    public void skeletonsRiseThenFight(GameTestHelper helper) {
        room(helper);
        SkeletonDwarf villager = born(helper, "skeleton_dwarf_villager", 2.5, 2.5);
        ServerPlayer player = guest(helper, 4.5, 4.5, 0.0);
        helper.assertTrue(villager.isRising(), "não saiu do chão");
        helper.runAfterDelay(15, () -> helper.assertTrue(player.getHealth() == player.getMaxHealth() && villager.distanceToSqr(helper.absoluteVec(new Vec3(2.5, 1, 2.5))) < 0.25, "andou antes de sair do chão"));
        helper.succeedWhen(() -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "não bateu no jogador");
            leave(player);
        });
    }

    @GameTest(environment = SKELETONS, maxTicks = 300)
    public void skeletonSmithThrowsHammers(GameTestHelper helper) {
        room(helper);
        SkeletonDwarf smith = born(helper, "skeleton_dwarf_blacksmith", 1.5, 1.5);
        Zombie target = bait(helper, 5.5, 5.5);
        smith.setTarget(target);
        boolean[] flew = {false};
        helper.onEachTick(() -> {
            if (smith.getTarget() == null) smith.setTarget(target);
            flew[0] |= !helper.getLevel().getEntitiesOfClass(DwarfHammer.class, helper.getBounds().inflate(2.0)).isEmpty();
        });
        helper.succeedWhen(() -> helper.assertTrue(flew[0] && target.getHealth() < 500.0F, flew[0] ? "o martelo não acertou" : "não arremessou"));
    }

    @GameTest(environment = BARREL, maxTicks = 300)
    public void skeletonInnkeeperBlowsUp(GameTestHelper helper) {
        room(helper);
        SkeletonDwarf keeper = born(helper, "skeleton_dwarf_innkeeper", 1.5, 1.5);
        Zombie target = bait(helper, 5.5, 5.5);
        helper.onEachTick(() -> {
            if (keeper.isAlive() && keeper.getTarget() == null) keeper.setTarget(target);
        });
        helper.succeedWhen(() -> helper.assertTrue(keeper.isRemoved() && target.getHealth() < 500.0F, "não explodiu"));
    }

    @GameTest(environment = SKELETONS, maxTicks = 240)
    public void skeletonJewelerOnlyFlees(GameTestHelper helper) {
        room(helper);
        SkeletonDwarf jeweler = born(helper, "skeleton_dwarf_jeweler", 3.5, 3.5);
        ServerPlayer player = guest(helper, 2.0, 2.0, 0.0);
        jeweler.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0F);
        helper.onEachTick(() -> helper.assertTrue(jeweler.getTarget() == null, "quis lutar"));
        // o ponto de fuga é sorteado, e na sala fechada pode demorar a sair um que sirva
        helper.succeedWhen(() -> {
            helper.assertTrue(jeweler.distanceToSqr(player) > 8.0, "não fugiu");
            leave(player);
        });
    }

    /** Na metade da vida, o rei chama dois guardas com metade da vida e se fortalece, uma vez só. */
    @GameTest(environment = SKELETON_KING, maxTicks = 200)
    public void skeletonKingCallsGuards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper);
        SkeletonDwarf king = born(helper, "skeleton_dwarf_king", 3.5, 3.5);
        helper.runAfterDelay(25, () -> {
            king.setHealth(30.0F);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(king.isEmpowered(), "não se fortaleceu");
                List<SkeletonDwarf> guards = level.getEntitiesOfClass(SkeletonDwarf.class, helper.getBounds().inflate(2.0), dwarf -> dwarf.job() == Kind.Dwarf.GUARD);
                helper.assertTrue(guards.size() == 2 && guards.stream().allMatch(guard -> guard.getHealth() == 16.0F && guard.master() == king), "não chamou dois guardas dele: " + guards.size());
                helper.runAfterDelay(60, () -> {
                    helper.assertTrue(level.getEntitiesOfClass(SkeletonDwarf.class, helper.getBounds().inflate(2.0), dwarf -> dwarf.job() == Kind.Dwarf.GUARD).size() == 2, "chamou de novo");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(environment = SKELETONS, maxTicks = 200)
    public void brokenCrownCallsTwoGuards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        room(helper);
        Player player = player(helper, 3.5, 3.5, 0.0);
        List<SkeletonDwarf> guards = SkeletonDwarf.summonGuards(level, player);
        helper.assertTrue(guards.size() == 2 && guards.stream().allMatch(guard -> guard.isOwnedBy(player) && guard.getMainHandItem().is(Items.IRON_SWORD)), "não vieram dois guardas do jogador");
        Zombie target = bait(helper, 5.5, 5.5);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(guards.stream().allMatch(guard -> guard.getTarget() == null), "atacaram o dono");
            // quem fere o dono vira alvo deles
            player.tickCount = 25;
            player.setLastHurtByMob(target);
            helper.succeedWhen(() -> {
                helper.assertTrue(target.getHealth() < 500.0F, "não defenderam o dono");
                player.discard();
            });
        });
    }

    @GameTest(environment = CALM)
    public void skeletonPatrolIsNocturnal(GameTestHelper helper) {
        // de dia o rei que nasce sozinho vai embora no primeiro tick
        room(helper);
        SkeletonDwarf king = (SkeletonDwarf) helper.spawn(Kind.byId("skeleton_dwarf_king").type(), new Vec3(3.5, 1, 3.5), EntitySpawnReason.NATURAL);
        boolean night = SkeletonDwarf.isPatrolTime(helper.getLevel());
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(night || king.isRemoved(), "a ronda ficou de dia");
            king.discard();
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- golem

    private static GolemMole golem(GameTestHelper helper, Player owner, double x, double z, Item rune) {
        GolemMole golem = born(helper, "golem_mole", x, z);
        golem.setOwner(owner);
        golem.setOff(false);
        if (rune != null) golem.pack().setItem(GolemMole.RUNE_SLOT, new ItemStack(rune));
        return golem;
    }

    @GameTest(environment = GOLEM)
    public void golemIsBuiltAsleepAndWakesForItsOwner(GameTestHelper helper) {
        room(helper);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.DIAMOND_BLOCK);
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.CARVED_PUMPKIN);
        List<GolemMole> golems = helper.getLevel().getEntitiesOfClass(GolemMole.class, helper.getBounds());
        helper.assertTrue(golems.size() == 1, "o golem não foi montado");
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, 1, 3));
        GolemMole golem = golems.getFirst();
        helper.assertTrue(golem.isOff() && !golem.isTame(), "nasceu acordado");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.snapTo(helper.absoluteVec(new Vec3(3.5, 1, 5.0)), 0.0F, 0.0F);
            use(golem, player, ItemStack.EMPTY);
            helper.assertTrue(golem.isOwnedBy(player) && !golem.isOff(), "não acordou");
            helper.assertTrue(player.containerMenu instanceof net.mysticalcreatures.entity.GolemMenu, "não abriu a tela");
            player.closeContainer();
            player.setShiftKeyDown(true);
            use(golem, player, ItemStack.EMPTY);
            helper.assertTrue(golem.isOff(), "não desligou");
            golem.setCustomName(net.minecraft.network.chat.Component.literal("Paraste"));
            helper.assertTrue(golem.getVariant() == 1, "não ficou dourado");
            golem.setCustomName(null);
            helper.assertTrue(golem.getVariant() == 0, "continuou dourado");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(environment = GOLEM, maxTicks = 300)
    public void golemMinesTheOreItSees(GameTestHelper helper) {
        room(helper);
        BlockPos ore = new BlockPos(6, 1, 6);
        helper.setBlock(ore, Blocks.IRON_ORE);
        Player owner = player(helper, 2.5, 2.5, 0.0);
        GolemMole golem = golem(helper, owner, 3.5, 3.5, DwarfItems.MINE_RUNE);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, ore);
            helper.assertTrue(items(helper).stream().anyMatch(item -> item.getItem().is(Items.RAW_IRON)), "o ferro não caiu");
            helper.assertTrue(golem.pack().getItem(GolemMole.RUNE_SLOT).getDamageValue() == 1, "a runa não gastou");
            owner.discard();
        });
    }

    @GameTest(environment = GOLEM, maxTicks = 200)
    public void golemCollectsDrops(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 2.5, 2.5, 0.0);
        GolemMole golem = golem(helper, owner, 3.5, 3.5, DwarfItems.COLLECT_RUNE);
        helper.spawnItem(Items.EMERALD, new Vec3(5.5, 1, 5.5));
        helper.succeedWhen(() -> {
            helper.assertTrue(golem.pack().countItem(Items.EMERALD) == 1, "não juntou a esmeralda");
            helper.assertTrue(golem.pack().getItem(GolemMole.RUNE_SLOT).getDamageValue() == 1, "a runa não gastou");
            owner.discard();
        });
    }

    @GameTest(environment = GOLEM, maxTicks = 800)
    public void golemFightsForItsOwner(GameTestHelper helper) {
        room(helper);
        Player owner = player(helper, 2.5, 2.5, 0.0);
        GolemMole golem = golem(helper, owner, 3.5, 3.5, DwarfItems.COMBAT_RUNE);
        Zombie target = bait(helper, 5.5, 5.5);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(golem.getTarget() == null, "atacou sem motivo");
            // o jogador de mentira não conta ticks, e é pela hora do golpe que o golem sabe que ele é novo
            owner.tickCount = 30;
            owner.setLastHurtMob(target);
            helper.runAfterDelay(2, () -> helper.assertTrue(golem.getTarget() == target, "não mirou quem o dono feriu"));
            helper.succeedWhen(() -> {
                helper.assertTrue(target.getHealth() < 500.0F, "não lutou pelo dono: alvo " + golem.getTarget() + " em " + golem.position() + " indo " + golem.getNavigation().getPath() + " zumbi " + target.position());
                owner.discard();
            });
        });
    }
}
