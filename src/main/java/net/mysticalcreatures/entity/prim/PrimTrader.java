package net.mysticalcreatures.entity.prim;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O balcão do mineiro, do mercador e do homem-ovelha, com a regra dos aldeões de antigamente: a primeira compra de cada
 * oferta (e uma em cada cinco das outras) faz ele abrir ofertas novas e repor as esgotadas.
 */
public abstract class PrimTrader extends PrimCreature implements Merchant {
    /** Uma troca sorteada: paga {@code cost} e leva {@code result}. */
    @FunctionalInterface
    public interface Trade {
        MerchantOffer roll(RandomSource random);
    }

    private @Nullable Player tradingPlayer;
    private @Nullable MerchantOffers offers;
    private int level, restock;

    protected PrimTrader(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.getNavigation().setCanOpenDoors(true);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Zombie.class, 8.0F, 0.6, 0.6));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, AbstractIllager.class, 12.0F, 0.8, 0.8));
        this.goalSelector.addGoal(4, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(9, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(11, new RandomLookAroundGoal(this));
    }

    /** As ofertas que abrem em cada nível, a partir do 1; vazia quando não há mais níveis. */
    protected abstract List<Trade> tradesFor(int level);

    protected boolean opensShop() {
        return true;
    }

    // ---------------------------------------------------------------- ofertas

    /** Dá uma moeda e leva de {@code min} a {@code max} da mercadoria. */
    protected static Trade sells(Item coin, ItemStack goods, int min, int max) {
        return random -> new MerchantOffer(new ItemCost(coin, 1), goods.copyWithCount(min + random.nextInt(max - min + 1)), 7, 1, 0.0F);
    }

    protected static Trade sells(Item coin, Item goods, int min, int max) {
        return random -> sells(coin, new ItemStack(goods), min, max).roll(random);
    }

    /** Dá de {@code min} a {@code max} moedas por uma unidade. */
    protected static Trade costs(Item coin, int min, int max, ItemStack goods) {
        return random -> new MerchantOffer(new ItemCost(coin, min + random.nextInt(max - min + 1)), goods.copy(), 7, 1, 0.0F);
    }

    protected static Trade costs(Item coin, int min, int max, Item goods) {
        return random -> costs(coin, min, max, new ItemStack(goods)).roll(random);
    }

    /** Dá de {@code min} a {@code max} da mercadoria e recebe uma moeda. */
    protected static Trade buys(Item coin, Item goods, int min, int max) {
        return random -> new MerchantOffer(new ItemCost(goods, min + random.nextInt(max - min + 1)), new ItemStack(coin), 7, 1, 0.0F);
    }

    /** Tantas trocas diferentes, sorteadas de uma lista. */
    protected final List<Trade> pick(List<Trade> from, int count) {
        List<Trade> left = new ArrayList<>(from), picked = new ArrayList<>();
        while (picked.size() < count && !left.isEmpty()) picked.add(left.remove(this.random.nextInt(left.size())));
        return picked;
    }

    private void openNextLevel() {
        if (this.offers == null) this.offers = new MerchantOffers();
        List<Trade> trades = this.tradesFor(this.level + 1);
        if (trades.isEmpty()) return;
        this.level++;
        for (Trade trade : trades) this.offers.add(trade.roll(this.random));
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.offers = new MerchantOffers();
            if (!this.level().isClientSide()) this.openNextLevel();
        }
        return this.offers;
    }

    public int shopLevel() {
        return this.level;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        if (offer.getUses() == 1 || this.random.nextInt(5) == 0) this.restock = 40;
        if (offer.shouldRewardExp() && this.level() instanceof ServerLevel level) {
            level.addFreshEntity(new ExperienceOrb(level, this.getX(), this.getY() + 0.5, this.getZ(), 3 + this.random.nextInt(4)));
        }
        this.cry(this.getNotifyTradeSound(), 1.0F, this.getVoicePitch());
    }

    // ---------------------------------------------------------------- o freguês

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive() || this.tradingPlayer != null || !this.opensShop() || player.isSecondaryUseActive()) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel) {
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), this.level);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) return;
        Player player = this.tradingPlayer;
        if (player != null) {
            if (!this.stillValid(player)) {
                this.setTradingPlayer(null);
                return;
            }
            this.getNavigation().stop();
            this.getLookControl().setLookAt(player, 30.0F, 30.0F);
        } else if (this.restock > 0 && --this.restock == 0) {
            for (MerchantOffer offer : this.getOffers()) if (offer.isOutOfStock()) offer.resetUses();
            this.openNextLevel();
            this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200));
            this.puff(ParticleTypes.HAPPY_VILLAGER, 5);
        }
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
        if (player == null && before instanceof ServerPlayer server && server.containerMenu instanceof MerchantMenu) server.closeContainer();
    }

    @Override
    public @Nullable Player getTradingPlayer() {
        return this.tradingPlayer;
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
        return SoundEvents.VILLAGER_YES;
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
    protected @Nullable SoundEvent getAmbientSound() {
        return this.tradingPlayer != null ? SoundEvents.VILLAGER_TRADE : SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    // ---------------------------------------------------------------- gravação

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("ShopLevel", this.level);
        if (!this.level().isClientSide() && this.offers != null) output.store("Offers", MerchantOffers.CODEC, this.offers);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.level = input.getIntOr("ShopLevel", 0);
        this.offers = input.read("Offers", MerchantOffers.CODEC).orElse(null);
    }
}
