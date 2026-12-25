package net.mysticalcreatures.entity.small;

import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** O balcão de uma criatura que comercia: o que ela oferece, quem está comprando e a hora de repor o estoque. */
final class Stall implements Merchant {
    /** Meio dia, como o aldeão. */
    private static final int RESTOCK = 12000;
    private final SmallCreature keeper;
    private final BiConsumer<MerchantOffers, RandomSource> goods;
    private @Nullable MerchantOffers offers;
    private @Nullable Player customer;
    private int restock;

    Stall(SmallCreature keeper, BiConsumer<MerchantOffers, RandomSource> goods) {
        this.keeper = keeper;
        this.goods = goods;
    }

    /** Abre a tela para este jogador, se há o que vender e ninguém está comprando. */
    boolean open(Player player) {
        if (this.customer != null || this.getOffers().isEmpty()) return false;
        this.setTradingPlayer(player);
        this.openTradingScreen(player, this.keeper.getDisplayName(), 1);
        return true;
    }

    /** Outra profissão, outras ofertas. */
    void clear() {
        this.setTradingPlayer(null);
        this.offers = null;
    }

    void tick() {
        if (this.customer != null && !this.stillValid(this.customer)) this.setTradingPlayer(null);
        if (this.offers == null || this.customer != null || ++this.restock < RESTOCK) return;
        this.restock = 0;
        for (MerchantOffer offer : this.offers) offer.resetUses();
    }

    void save(ValueOutput output) {
        if (this.offers != null && !this.offers.isEmpty()) output.store("Offers", MerchantOffers.CODEC, this.offers);
        output.putInt("Restock", this.restock);
    }

    void load(ValueInput input) {
        this.offers = input.read("Offers", MerchantOffers.CODEC).orElse(null);
        this.restock = input.getIntOr("Restock", 0);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.offers = new MerchantOffers();
            if (!this.isClientSide()) this.goods.accept(this.offers, this.keeper.getRandom());
        }
        return this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        this.keeper.ambientSoundTime = -this.keeper.getAmbientSoundInterval();
        if (this.keeper.level() instanceof ServerLevel level) level.addFreshEntity(new ExperienceOrb(level, this.keeper.getX(), this.keeper.getY() + 0.5, this.keeper.getZ(), 3 + this.keeper.getRandom().nextInt(4)));
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        Player before = this.customer;
        this.customer = player;
        if (player == null && before instanceof ServerPlayer server && server.containerMenu instanceof MerchantMenu) server.closeContainer();
    }

    @Override
    public @Nullable Player getTradingPlayer() {
        return this.customer;
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        SoundEvent sound = SmallCreature.smallSound(this.keeper.tongue() + "_idle");
        return sound == null ? SoundEvents.VILLAGER_YES : sound;
    }

    @Override
    public boolean isClientSide() {
        return this.keeper.level().isClientSide();
    }

    @Override
    public boolean stillValid(Player player) {
        return this.customer == player && this.keeper.isAlive() && player.isWithinEntityInteractionRange(this.keeper, 4.0);
    }
}
