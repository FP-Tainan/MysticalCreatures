package net.mysticalcreatures.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.DwarfItems;
import org.jspecify.annotations.Nullable;

/**
 * As telas dos anões (Dwarfs Tyranny, fatia 14): a loja do ferreiro, do estalajadeiro e do joalheiro, que vende quatro
 * coisas por dia e cobra em reputação, e o quadro de missões do rei. No original eram telas próprias; aqui a loja é a tela
 * de troca dos aldeões, com a reputação do jogador em fichas na casa do pagamento, e as missões são um quadro de 27 casas
 * em que cada item é um botão, com a recompensa na descrição.
 */
public final class DwarfMenus {
    /** Uma oferta da loja: o item, a quantidade e o preço em reputação. */
    public record Offer(Item item, int count, int price) {}

    private static final int[] QUEST_SLOTS = {11, 13, 15};
    private static final int REPUTATION_SLOT = 4;

    private DwarfMenus() {}

    // ---------------------------------------------------------------- ofertas

    /** Tudo o que o ofício vende. */
    static List<Offer> stock(Kind.Dwarf job) {
        List<Offer> all = new ArrayList<>();
        switch (job) {
            case BLACKSMITH -> {
                offer(all, 1, 16, Items.COAL);
                offer(all, 1, 4, Items.IRON_INGOT);
                offer(all, 1, 8, Items.COPPER_INGOT);
                offer(all, 2, 4, Items.GOLD_INGOT);
                offer(all, 2, 1, Items.IRON_PICKAXE);
                offer(all, 3, 1, DwarfItems.MINE_RUNE, DwarfItems.COLLECT_RUNE, DwarfItems.COMBAT_RUNE);
                offer(all, 4, 1, Items.DIAMOND);
            }
            case INNKEEPER -> {
                offer(all, 1, 4, Items.MOSS_BLOCK, Items.COCOA_BEANS, Items.COPPER_INGOT, Items.EGG, Items.INK_SAC);
                offer(all, 1, 4, BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("white_wool")));
                offer(all, 1, 8, Items.STONE);
                offer(all, 2, 4, Items.SPIDER_EYE, Items.GLOW_BERRIES, Items.LAPIS_LAZULI);
                offer(all, 2, 1, Items.SLIME_BALL, Items.OBSIDIAN, Items.PUFFERFISH, Items.TROPICAL_FISH);
                offer(all, 3, 1, Items.MAGMA_CREAM, Items.ARMADILLO_SCUTE, Items.SUSPICIOUS_STEW);
                offer(all, 4, 1, Items.CHORUS_FRUIT, Items.BREEZE_ROD, Items.PHANTOM_MEMBRANE, Items.SHULKER_SHELL);
                offer(all, 5, 1, Items.ECHO_SHARD, Items.GHAST_TEAR, Items.HEAVY_CORE);
            }
            case JEWELER -> {
                offer(all, 3, 1, DwarfItems.UNCOMMON_GEMS.toArray(Item[]::new));
                offer(all, 4, 1, DwarfItems.RARE_GEMS.toArray(Item[]::new));
                offer(all, 5, 1, DwarfItems.EPIC_GEMS.toArray(Item[]::new));
            }
            default -> { }
        }
        return all;
    }

    private static void offer(List<Offer> all, int price, int count, Item... items) {
        for (Item item : items) all.add(new Offer(item, count, price));
    }

    /**
     * As quatro ofertas do dia deste vendedor, da mais barata para a mais cara. A ordem importa: sem escolha feita, a tela
     * dos aldeões oferece a primeira troca que o pagamento cobre, e assim ela nunca pula para outra da lista.
     */
    public static List<Offer> offers(Dwarf seller) {
        List<Offer> all = stock(seller.job());
        UUID id = seller.getUUID();
        long day = seller.level().getOverworldClockTime() / 24000L;
        java.util.Collections.shuffle(all, new Random(id.getMostSignificantBits() ^ id.getLeastSignificantBits() ^ day * -7046029254386353131L));
        List<Offer> today = new ArrayList<>(all.subList(0, Math.min(4, all.size())));
        today.sort(java.util.Comparator.comparingInt(Offer::price));
        return today;
    }

    /** A reputação do jogador como item: uma ficha por ponto inteiro ou, sem nenhum, um aviso vermelho que não paga nada. */
    static ItemStack token(Player player) {
        double reputation = DwarfReputation.of(player);
        int points = (int) Math.floor(reputation);
        ItemStack stack = points > 0 ? new ItemStack(DwarfItems.REPUTATION, points) : new ItemStack(Items.BARRIER);
        if (points <= 0) stack.set(DataComponents.ITEM_MODEL, MysticalCreatures.id("dwarf_disrepute"));
        stack.set(DataComponents.CUSTOM_NAME, line("reputation", points > 0 ? ChatFormatting.GREEN : ChatFormatting.RED, DwarfReputation.number(reputation)));
        stack.set(DataComponents.LORE, DwarfItems.lore("dwarf_reputation.quests", "dwarf_reputation.gems"));
        return stack;
    }

    // ---------------------------------------------------------------- telas

    static void openShop(Dwarf seller, ServerPlayer player) {
        Counter counter = new Counter(seller, player);
        open(seller, player, seller.getDisplayName(), (id, inventory) -> new Shop(id, inventory, counter))
                .ifPresent(id -> player.sendMerchantOffers(id, counter.getOffers(), 0, 0, false, false));
    }

    static void openQuests(Dwarf king, ServerPlayer player) {
        open(king, player, Component.translatable("gui.mysticalcreatures.dwarfs.quests"), (id, inventory) -> new Quests(id, inventory, king));
    }

    private static java.util.OptionalInt open(Dwarf dwarf, ServerPlayer player, Component title, java.util.function.BiFunction<Integer, Inventory, AbstractContainerMenu> factory) {
        java.util.OptionalInt opened = player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> factory.apply(id, inventory), title));
        if (opened.isPresent()) dwarf.customer = player;
        return opened;
    }

    /** O jogador ainda está com a tela deste anão aberta. */
    static boolean isOpen(Player player, Dwarf dwarf) {
        return player.containerMenu instanceof Board board && board.dwarf == dwarf || player.containerMenu instanceof Shop shop && shop.counter.seller == dwarf;
    }

    /** O anão continua atendendo: vivo, sem briga nem alarme, com o jogador por perto e acima da reputação mais baixa que aceita. */
    private static boolean attends(Dwarf dwarf, Player player, double lowest) {
        return dwarf.isAlive() && dwarf.getTarget() == null && !DwarfColony.isAlarmed(dwarf) && dwarf.distanceToSqr(player) <= 64.0 && DwarfReputation.of(player) > lowest;
    }

    private static Component line(String key, ChatFormatting color, Object... args) {
        return plain(Component.translatable("gui.mysticalcreatures.dwarfs." + key, args), color);
    }

    private static Component plain(MutableComponent text, ChatFormatting color) {
        return text.withStyle(style -> style.withColor(color).withItalic(false));
    }

    /** O quadro de botões: nada entra nem sai dele, e cada clique vale como apertar a casa. */
    public abstract static class Board extends ChestMenu {
        static final int SIZE = 27;
        protected final Dwarf dwarf;
        protected final Player viewer;

        Board(int id, Inventory inventory, Dwarf dwarf) {
            super(MenuType.GENERIC_9x3, id, inventory, new SimpleContainer(SIZE), 3);
            this.dwarf = dwarf;
            this.viewer = inventory.player;
        }

        protected abstract void press(int slot, boolean right);

        protected abstract void fill();

        /** Abaixo disto o anão fecha a tela. */
        protected abstract double lowest();

        protected void show(int slot, ItemStack stack, @Nullable Component name, List<Component> lines) {
            if (name != null) stack.set(DataComponents.CUSTOM_NAME, name);
            stack.set(DataComponents.LORE, new ItemLore(lines));
            this.getContainer().setItem(slot, stack);
        }

        protected void redraw() {
            this.getContainer().clearContent();
            this.getContainer().setItem(REPUTATION_SLOT, token(this.viewer));
            this.fill();
            this.broadcastChanges();
        }

        @Override
        public void clicked(int slot, int button, ContainerInput input, Player player) {
            boolean board = slot >= 0 && slot < SIZE;
            if (board && input == ContainerInput.PICKUP) {
                this.press(slot, button == 1);
                this.redraw();
            }
            if (board || input == ContainerInput.QUICK_MOVE || input == ContainerInput.PICKUP_ALL) {
                // o cliente já mexeu nos itens dele: manda tudo de novo
                this.sendAllDataToRemote();
                return;
            }
            super.clicked(slot, button, input, player);
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
            return false;
        }

        @Override
        public boolean stillValid(Player player) {
            return attends(this.dwarf, player, this.lowest());
        }

        @Override
        public void removed(Player player) {
            super.removed(player);
            if (this.dwarf.customer == player) this.dwarf.customer = null;
        }
    }

    /** O balcão: as ofertas do dia de um vendedor para um freguês, cobradas em reputação. */
    private static final class Counter implements Merchant {
        private final Dwarf seller;
        private final Player customer;
        private MerchantOffers offers = new MerchantOffers();

        Counter(Dwarf seller, Player customer) {
            this.seller = seller;
            this.customer = customer;
            for (Offer offer : DwarfMenus.offers(seller)) {
                this.offers.add(new MerchantOffer(new ItemCost(DwarfItems.REPUTATION, offer.price()), new ItemStack(offer.item(), offer.count()), Integer.MAX_VALUE, 0, 0.0F));
            }
        }

        @Override
        public void setTradingPlayer(@Nullable Player player) {
            if (player == null && this.seller.customer == this.customer) this.seller.customer = null;
        }

        @Override
        public Player getTradingPlayer() {
            return this.customer;
        }

        @Override
        public MerchantOffers getOffers() {
            return this.offers;
        }

        @Override
        public void overrideOffers(MerchantOffers offers) {
            this.offers = offers;
        }

        /** O jogo já tirou as fichas da casa do pagamento; aqui sai a reputação de verdade. */
        @Override
        public void notifyTrade(MerchantOffer offer) {
            offer.increaseUses();
            DwarfReputation.add(this.customer, -offer.getCostA().getCount());
            this.seller.playSound(this.getNotifyTradeSound(), 0.9F, 1.0F);
        }

        @Override
        public void notifyTradeUpdated(ItemStack stack) {
        }

        @Override
        public int getVillagerXp() {
            return 0;
        }

        @Override
        public void overrideXp(int xp) {
        }

        @Override
        public boolean showProgressBar() {
            return false;
        }

        @Override
        public SoundEvent getNotifyTradeSound() {
            return SoundEvents.AMETHYST_BLOCK_CHIME;
        }

        @Override
        public boolean isClientSide() {
            return false;
        }

        @Override
        public boolean stillValid(Player player) {
            return player == this.customer && attends(this.seller, player, -2.0);
        }
    }

    /**
     * A loja, na tela de troca dos aldeões. A casa do pagamento já vem com a reputação do jogador em fichas, que são só um
     * desenho dela: não saem dali, não entram outras e não voltam para a mochila.
     */
    public static final class Shop extends MerchantMenu {
        private final Counter counter;
        /** A reputação que as fichas mostram agora. */
        private double shown;

        Shop(int id, Inventory inventory, Counter counter) {
            super(id, inventory, counter);
            this.counter = counter;
            for (int i = 0; i < RESULT_SLOT; i++) {
                Slot open = this.slots.get(i);
                Slot fixed = new Slot(open.container, i, open.x, open.y, Slot.Section.INPUT) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }
                };
                fixed.index = i;
                this.slots.set(i, fixed);
            }
            this.pay();
        }

        private void pay() {
            this.shown = DwarfReputation.of(this.counter.customer);
            this.slots.getFirst().container.setItem(0, token(this.counter.customer));
        }

        @Override
        public void broadcastChanges() {
            if (DwarfReputation.of(this.counter.customer) != this.shown) this.pay();
            super.broadcastChanges();
        }

        /** O jogador escolheu uma troca na lista: o jogo levaria o pagamento da mochila, mas as fichas já estão na casa. */
        @Override
        public void tryMoveItems(int trade) {
            // o cliente já mexeu nos itens dele: manda tudo de novo
            this.sendAllDataToRemote();
        }

        /** Como o do jogo, sem o som dele (que só serve a um vendedor que seja criatura) e sem perder o que não coube. */
        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            if (index < RESULT_SLOT) return ItemStack.EMPTY;
            if (index > RESULT_SLOT) return super.quickMoveStack(player, index);
            Slot result = this.slots.get(index);
            ItemStack stack = result.getItem(), bought = stack.copy();
            if (stack.isEmpty() || !this.moveItemStackTo(stack, RESULT_SLOT + 1, this.slots.size(), true)) return ItemStack.EMPTY;
            ItemStack left = stack.copy();
            result.onQuickCraft(left, bought);
            result.setByPlayer(ItemStack.EMPTY);
            result.onTake(player, stack);
            if (!left.isEmpty()) player.getInventory().placeItemBackInInventory(left, Prediction.SERVER_ONLY);
            return bought;
        }

        @Override
        public void removed(Player player) {
            this.slots.getFirst().container.setItem(0, ItemStack.EMPTY);
            super.removed(player);
        }
    }

    /** As missões: a que está em andamento, primeiro, e as ofertas do dia. */
    public static final class Quests extends Board {
        private List<DwarfQuests.Offer> offers = List.of();

        Quests(int id, Inventory inventory, Dwarf king) {
            super(id, inventory, king);
            this.redraw();
        }

        @Override
        protected double lowest() {
            return DwarfReputation.MIN;
        }

        private ServerPlayer player() {
            return (ServerPlayer) this.viewer;
        }

        @Override
        protected void fill() {
            DwarfQuests.Active active = DwarfQuests.active(this.player());
            this.offers = DwarfQuests.offers(this.player(), this.dwarf.getUUID(), this.dwarf.level().getOverworldClockTime() / 24000L);
            int shift = active == null ? 0 : 1;
            if (active != null) {
                int progress = DwarfQuests.progress(this.player(), active);
                List<Component> lines = describe(active.quest(), active.amount());
                lines.add(line("quest.progress", ChatFormatting.AQUA, progress, active.amount()));
                if (progress >= active.amount()) lines.add(line("quest.claim", ChatFormatting.GREEN));
                lines.add(line("quest.abandon", ChatFormatting.DARK_GRAY));
                ItemStack icon = icon(active.quest());
                icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                this.show(QUEST_SLOTS[0], icon, title(active.quest()), lines);
            }
            for (int i = 0; i + shift < QUEST_SLOTS.length && i < this.offers.size(); i++) {
                DwarfQuests.Offer offer = this.offers.get(i);
                List<Component> lines = describe(offer.quest(), offer.amount());
                lines.add(active == null ? line("quest.accept", ChatFormatting.GREEN) : line("quest.busy", ChatFormatting.RED));
                this.show(QUEST_SLOTS[i + shift], icon(offer.quest()), title(offer.quest()), lines);
            }
        }

        private static Component title(DwarfQuests.Quest quest) {
            return plain(quest.title().copy(), ChatFormatting.YELLOW);
        }

        private static ItemStack icon(DwarfQuests.Quest quest) {
            return switch (quest.type()) {
                case KILL -> new ItemStack(Items.IRON_SWORD);
                case DISCOVER_BIOME -> new ItemStack(Items.COMPASS);
                case BREAK -> {
                    Item block = BuiltInRegistries.BLOCK.getValue(quest.target()).asItem();
                    yield new ItemStack(block == Items.AIR ? Items.IRON_PICKAXE : block);
                }
                case COLLECT -> new ItemStack(quest.targetItem());
            };
        }

        private static List<Component> describe(DwarfQuests.Quest quest, int amount) {
            List<Component> lines = new ArrayList<>();
            lines.add(plain(quest.description(amount).copy(), ChatFormatting.GRAY));
            lines.add(line("quest.difficulty", ChatFormatting.GRAY, Component.translatable("gui.mysticalcreatures.dwarfs.quest.difficulty." + quest.difficulty())));
            MutableComponent reward = Component.translatable("gui.mysticalcreatures.dwarfs.quest.reward", quest.reputation());
            Item item = quest.rewardItem();
            if (item != null) {
                String count = quest.rewardMin() == quest.rewardMax() ? String.valueOf(quest.rewardMin()) : quest.rewardMin() + "-" + quest.rewardMax();
                reward.append(" ").append(Component.translatable("gui.mysticalcreatures.dwarfs.quest.reward_item", new ItemStack(item).getHoverName(), count));
            }
            lines.add(plain(reward, ChatFormatting.GOLD));
            return lines;
        }

        @Override
        protected void press(int slot, boolean right) {
            DwarfQuests.Active active = DwarfQuests.active(this.player());
            if (active != null) {
                if (slot != QUEST_SLOTS[0]) return;
                if (right) DwarfQuests.abandon(this.player());
                else DwarfQuests.claim(this.player()).ifPresent(reward -> this.dwarf.toss(reward, this.viewer));
                return;
            }
            for (int i = 0; i < this.offers.size(); i++) if (QUEST_SLOTS[i] == slot) DwarfQuests.accept(this.player(), this.offers.get(i));
        }
    }
}
