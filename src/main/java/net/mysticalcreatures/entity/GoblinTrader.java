package net.mysticalcreatures.entity;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.GoblinItems;
import net.mysticalcreatures.item.TavernItems;
import org.jspecify.annotations.Nullable;

/**
 * O taverneiro e o mercador goblins (Goblins Tyranny, fatia 12). No original cada um tinha uma tela própria com
 * botões de compra; aqui vendem pela tela de troca do jogo, sem estoque nem experiência. O taverneiro vende a caneca
 * por 3 cogumelos marrons e as bebidas ardente e mortal por 5. O mercador sorteia, na primeira conversa, um de dois
 * catálogos (bolsa de bombas por 5 cogumelos vermelhos, sucata do engenheiro por 2 e dois couros por 2 cada: cabra e
 * vaca, ou urso e lobo). Com ensopado de cogumelos na mão, uma vez por jogador, o mercador o pega e dá o chapéu de
 * cogumelo; a marca de quem já ganhou é uma conquista escondida.
 */
public class GoblinTrader extends Creature implements Merchant {
    /** A marca do presente do mercador: sem tela, só guarda quem já ganhou o chapéu. */
    public static final net.minecraft.resources.Identifier GIFT = MysticalCreatures.id("goblin_merchant_gift");

    private @Nullable Player tradingPlayer;
    private @Nullable MerchantOffers offers;
    /** O catálogo do mercador: 0 ainda não sorteado, 1 ou 2. */
    private int catalog;

    public GoblinTrader(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    private boolean merchant() {
        return this.kind().goblin == Kind.Goblin.MERCHANT;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive() || this.tradingPlayer != null) return super.mobInteract(player, hand);
        ItemStack held = player.getItemInHand(hand);
        if (this.merchant() && held.is(Items.MUSHROOM_STEW) && player instanceof ServerPlayer server && !hasGift(server)) {
            held.shrink(1);
            giveGift(server);
            player.getInventory().placeItemBackInInventory(new ItemStack(TavernItems.MUSHROOM_HAT), net.minecraft.util.Prediction.SERVER_ONLY);
            return InteractionResult.SUCCESS;
        }
        if (this.level() instanceof ServerLevel) {
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), 1);
        }
        return InteractionResult.SUCCESS;
    }

    private static @Nullable AdvancementHolder gift(ServerPlayer player) {
        return player.level().getServer().getAdvancements().get(GIFT);
    }

    public static boolean hasGift(ServerPlayer player) {
        AdvancementHolder gift = gift(player);
        return gift != null && player.getAdvancements().getOrStartProgress(gift).isDone();
    }

    private static void giveGift(ServerPlayer player) {
        AdvancementHolder gift = gift(player);
        if (gift != null) {
            for (String criterion : player.getAdvancements().getOrStartProgress(gift).getRemainingCriteria()) {
                player.getAdvancements().award(gift, criterion);
            }
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        Player player = this.tradingPlayer;
        if (player == null || this.level().isClientSide()) return;
        if (!this.stillValid(player)) {
            this.setTradingPlayer(null);
            return;
        }
        this.getLookControl().setLookAt(player, 30.0F, 30.0F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) this.setTradingPlayer(null);
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        this.setTradingPlayer(null);
        super.die(source);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        Player before = this.tradingPlayer;
        this.tradingPlayer = player;
        if (player == null && before != null && before.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu && before instanceof ServerPlayer server) {
            server.closeContainer();
        }
    }

    @Override
    public @Nullable Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.offers = new MerchantOffers();
            if (!this.level().isClientSide()) {
                if (this.merchant()) {
                    if (this.catalog == 0) this.catalog = 1 + this.random.nextInt(2);
                    this.offers.add(offer(Items.RED_MUSHROOM, 5, GoblinItems.BOMB_BAG));
                    this.offers.add(offer(Items.RED_MUSHROOM, 2, GoblinItems.ENGINEER_SCRAP));
                    this.offers.add(offer(Items.RED_MUSHROOM, 2, this.catalog == 1 ? GoblinItems.GOAT_HIDE : GoblinItems.BEAR_HIDE));
                    this.offers.add(offer(Items.RED_MUSHROOM, 2, this.catalog == 1 ? GoblinItems.COW_HIDE : GoblinItems.WOLF_HIDE));
                } else {
                    this.offers.add(offer(Items.BROWN_MUSHROOM, 3, TavernItems.MUG));
                    this.offers.add(offer(Items.BROWN_MUSHROOM, 5, TavernItems.BLAZING_LIQUOR));
                    this.offers.add(offer(Items.BROWN_MUSHROOM, 5, TavernItems.DEADLY_LIQUOR));
                }
            }
        }
        return this.offers;
    }

    private static MerchantOffer offer(ItemLike price, int count, ItemLike goods) {
        return new MerchantOffer(new ItemCost(price, count), new ItemStack(goods), Integer.MAX_VALUE, 0, 0.0F);
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        SoundEvent sound = MysticalCreatures.sound("goblins.buy_liquor");
        if (sound != null) this.playSound(sound, 1.0F, 1.0F);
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
        SoundEvent sound = MysticalCreatures.sound("goblins.buy_liquor");
        return sound != null ? sound : SoundEvents.ITEM_PICKUP;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide();
    }

    @Override
    public boolean stillValid(Player player) {
        return this.tradingPlayer == player && this.isAlive() && player.isAlive() && this.distanceToSqr(player) <= 64.0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.catalog != 0) output.putInt("MerchantCatalog", this.catalog);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.catalog = input.getIntOr("MerchantCatalog", 0);
    }
}
