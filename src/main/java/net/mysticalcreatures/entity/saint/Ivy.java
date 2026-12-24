package net.mysticalcreatures.entity.saint;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.SaintItems;

/**
 * A Ivy, mercadora de dragões: vive na casa dela no bosque, negocia ovos e despojos, luta com os punhos ou com a espada que ganhar e
 * esquiva dos monstros. Quem fecha bastante negócio com ela pode chamá-la para andar junto; companheira, ela cai em vez de morrer, e o
 * dono a levanta.
 */
public final class Ivy extends IceCreature implements Merchant {
    private static final int FIGHTING = OWN, TRADING = OWN << 1, DOWN = OWN << 2;
    /** Quantos negócios ela quer antes de aceitar o convite. */
    public static final int TRUST = 8;
    /** O tempo caída até morrer, os golpes que a acabam e quanto o dono precisa insistir para levantá-la. */
    private static final int BLEED = 1800, BLOWS = 3, REVIVE = 60;
    private static final int RESTOCK = 2400, UPSET = 2400, GREETING = 6000;
    private static final double ROAM = 16.0;
    private static final Codec<Map<UUID, Integer>> DEALS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT);
    private final Roles roles = new Roles();
    private final Map<UUID, Integer> deals = new HashMap<>();
    private @Nullable Player customer;
    private @Nullable MerchantOffers offers;
    private @Nullable UUID upsetWith;
    private @Nullable BlockPos jukebox;
    private int restock, dodge, rest, calm, upset, greeting, bleed, blows, revive, grace;

    public Ivy(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.navigation.setCanOpenDoors(true);
        this.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new HoldStill(this));
        this.goalSelector.addGoal(1, new PetGoals.Sit(this));
        this.goalSelector.addGoal(1, new Attend());
        this.goalSelector.addGoal(2, new Fight());
        this.goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(4, new PetGoals.Follow(this, 1.15, 5.0F, 3.0F));
        this.goalSelector.addGoal(5, new Homeward());
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, (target, level) -> foe(target)));
    }

    /** Os inimigos de sempre dela: saqueadores, vexes e zumbis. */
    private static boolean foe(LivingEntity target) {
        return target instanceof Raider || target instanceof Vex || target instanceof Zombie && !(target instanceof ZombifiedPiglin);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (this.isFallen() || target instanceof Player && !this.isTame()) return false;
        return super.canAttack(target);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean turnsToStone() {
        return false;
    }

    // ---------------------------------------------------------------- fala

    /** Uma das falas dela sobre o assunto, só para este jogador. */
    private void speak(@Nullable Player player, String about, int lines) {
        if (!(player instanceof ServerPlayer listener)) return;
        Component line = Component.translatable("message.mysticalcreatures.ivy." + about + "." + this.random.nextInt(lines), player.getDisplayName());
        listener.sendSystemMessage(Component.translatable("message.mysticalcreatures.ivy.says", this.getDisplayName(), line));
        this.playVoice("voice_blip", 0.8F);
    }

    private void playVoice(String event, float volume) {
        SoundEvent sound = MysticalCreatures.sound("saint.ivy_" + event);
        if (sound != null) this.playSound(sound, volume, 1.0F);
    }

    /** Cumprimenta quem chega e se encanta com quem traz um ovo de dragão na mão. */
    private void tickManners(ServerLevel level) {
        if (this.greeting > 0) this.greeting--;
        if (this.tickCount % 20 != 0 || this.greeting > 0 || !this.idle() || this.customer != null || this.getTarget() != null || this.isInSittingPose()) return;
        Player near = level.getNearestPlayer(this, 5.0);
        if (near == null || near.isSpectator() || near.getUUID().equals(this.upsetWith) || !this.hasLineOfSight(near)) return;
        this.greeting = GREETING;
        this.face(near, 180.0F);
        boolean egg = near.getMainHandItem().is(SaintItems.EGGS) || near.getOffhandItem().is(SaintItems.EGGS);
        this.animate(egg ? MowzAnim.IVY_EGG : MowzAnim.IVY_GREET);
        this.speak(near, egg ? "egg" : this.deals.containsKey(near.getUUID()) ? "again" : "hello", 3);
    }

    // ---------------------------------------------------------------- na mão

    public int dealsWith(Player player) {
        return this.deals.getOrDefault(player.getUUID(), 0);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive()) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.NAME_TAG) && stack.has(DataComponents.CUSTOM_NAME)) {
            // ela já tem nome, e gosta dele
            if (this.level() instanceof ServerLevel && this.idle()) {
                this.animate(MowzAnim.IVY_EMBARRASSED);
                this.speak(player, "name", 1);
            }
            return InteractionResult.SUCCESS;
        }
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        boolean owner = this.isOwnedBy(player);
        if (this.isFallen()) {
            if (owner) this.lift(level, player);
            return InteractionResult.SUCCESS;
        }
        if (this.marked(FIGHTING) || this.customer != null || !this.idle() && this.anim() != MowzAnim.IVY_GREET && this.anim() != MowzAnim.IVY_EGG) return InteractionResult.CONSUME;
        if (stack.is(Items.MILK_BUCKET) && !this.getActiveEffects().isEmpty()) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
            this.animate(MowzAnim.IVY_DRINK);
        } else if (stack.has(DataComponents.FOOD) && this.getHealth() < this.getMaxHealth()) {
            this.heal(stack.get(DataComponents.FOOD).nutrition() * 1.5F);
            stack.consume(1, player);
            this.animate(MowzAnim.IVY_EAT);
        } else if (owner && stack.is(ItemTags.SWORDS) && !player.isShiftKeyDown()) {
            ItemStack before = this.getMainHandItem().copy();
            this.setItemSlot(EquipmentSlot.MAINHAND, stack.copyWithCount(1));
            stack.consume(1, player);
            if (!before.isEmpty()) player.getInventory().placeItemBackInInventory(before, net.minecraft.util.Prediction.SERVER_ONLY);
            this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
            this.speak(player, "sword", 1);
        } else if (player.isShiftKeyDown()) {
            this.invite(player, owner);
        } else if (player.getUUID().equals(this.upsetWith)) {
            this.speak(player, "upset", 2);
        } else {
            if (this.getOffers().isEmpty()) return InteractionResult.PASS;
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), 1);
        }
        return InteractionResult.SUCCESS;
    }

    /** Agachado: o dono troca a ordem dela; outro a convida, e ela só vai com quem já fez bastante negócio. */
    private void invite(Player player, boolean owner) {
        if (owner) {
            int order = (this.petMode() + 1) % 3;
            this.setPetMode(order);
            this.setOrderedToSit(order == IceMount.SIT);
            player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.saint.command." + order));
        } else if (this.isTame()) {
            this.speak(player, "taken", 1);
        } else if (this.dealsWith(player) < TRUST) {
            this.speak(player, "not_yet", 2);
        } else {
            this.tame(player);
            this.setPetMode(IceMount.ESCORT);
            this.setHome(null);
            this.animate(MowzAnim.IVY_GREET);
            this.speak(player, "joins", 1);
        }
    }

    @Override
    public boolean followsOwner() {
        return this.petMode() == IceMount.ESCORT && !this.isFallen();
    }

    @Override
    public @Nullable Vec3 home() {
        return this.markedHome();
    }

    // ---------------------------------------------------------------- o balcão

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.offers = new MerchantOffers();
            if (!this.level().isClientSide()) IvyTrades.fill(this.offers, this.random);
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
        if (this.customer != null) this.deals.merge(this.customer.getUUID(), 1, Integer::sum);
        if (this.level() instanceof ServerLevel level) level.addFreshEntity(new ExperienceOrb(level, this.getX(), this.getY() + 0.5, this.getZ(), 2 + this.random.nextInt(3)));
        this.playVoice("hmm", 1.0F);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        Player before = this.customer;
        this.customer = player;
        this.mark(TRADING, player != null);
        if (player != null) this.animate(MowzAnim.IVY_TRADE_START);
        else if (before != null && this.isAlive() && !this.isFallen()) this.animate(MowzAnim.IVY_TRADE_STOP);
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
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide();
    }

    @Override
    public boolean stillValid(Player player) {
        return this.customer == player && this.isAlive() && !this.isFallen() && this.getTarget() == null && player.isWithinEntityInteractionRange(this, 4.0);
    }

    private void tickShop() {
        if (this.customer != null && !this.stillValid(this.customer)) this.setTradingPlayer(null);
        if (this.offers == null || this.customer != null || ++this.restock < RESTOCK) return;
        this.restock = 0;
        for (MerchantOffer offer : this.offers) offer.resetUses();
    }

    // ---------------------------------------------------------------- a luta

    private boolean armed() {
        return this.getMainHandItem().is(ItemTags.SWORDS);
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return switch (anim) {
            case NONE, IVY_JAB, IVY_DASH, IVY_SPIN, IVY_DODGE, IVY_DODGE_LEFT, IVY_DODGE_RIGHT, IVY_PARRY -> false;
            default -> true;
        };
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (tick == 1) this.playVoice(anim.clip(), 1.0F);
        switch (anim) {
            case IVY_JAB -> this.punch(level, tick, 1.0F, 4);
            case IVY_HOOK -> this.punch(level, tick, 1.25F, 5);
            case IVY_COMBO -> this.punch(level, tick, 0.9F, 5, 11, 19);
            case IVY_UPPERCUT -> this.punch(level, tick, 1.25F, 8, 16);
            case IVY_DASH -> {
                if (tick == 3) this.dart(0.9);
                this.punch(level, tick, 1.5F, 8);
            }
            case IVY_STAB -> this.punch(level, tick, 0.8F, 4);
            case IVY_SWING -> this.punch(level, tick, 1.0F, 6);
            case IVY_SLASH -> this.punch(level, tick, 0.9F, 6, 16);
            case IVY_SPIN -> {
                if (tick == 4) this.dart(0.85);
                // o giro pega todos os inimigos em volta
                if (tick == 13) for (LivingEntity other : this.around(3.0, 2.0)) if (other == this.getTarget() || foe(other)) this.land(level, other, 1.1F, 0.6F);
            }
            case IVY_PARRY -> this.punch(level, tick, 1.0F, 9);
            case IVY_DRINK -> {
                if (tick == 42) this.removeAllEffects();
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        if (anim == MowzAnim.IVY_ARISE) this.speak(this.getOwner() instanceof Player owner ? owner : null, "back", 2);
    }

    private void punch(ServerLevel level, int tick, float share, int... at) {
        LivingEntity target = this.getTarget();
        if (!huntable(target)) return;
        this.face(target, 30.0F);
        for (int i = 0; i < at.length; i++) if (tick == at[i] && this.reach() < 2.8F) this.land(level, target, share, i == at.length - 1 ? 0.5F : 0.0F);
    }

    /** Cada golpe da sequência conta: o alvo não fica imune entre um e outro. */
    private void land(ServerLevel level, LivingEntity target, float share, float push) {
        target.damageCooldownTime = 0;
        this.strike(level, target, share, push, 0.0F);
        if (this.armed()) this.getMainHandItem().hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
    }

    private void dart(double speed) {
        double yaw = Math.toRadians(this.getYRot());
        this.setDeltaMovement(-Math.sin(yaw) * speed, 0.1, Math.cos(yaw) * speed);
        this.needsSync = true;
    }

    /** Dos monstros ela esquiva, um golpe a cada segundo; de espada na mão, apara e devolve. De jogador, não. */
    private boolean slips(ServerLevel level, DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity foe) || foe instanceof Player || this.dodge > 0 || this.isNoAi() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (!this.idle() && this.holds(this.anim())) return false;
        this.dodge = 20;
        if (this.getTarget() == null && this.canAttack(foe)) this.setTarget(foe);
        this.face(foe, 180.0F);
        if (this.armed() && this.distanceToSqr(foe) < 9.0) {
            this.animate(MowzAnim.IVY_PARRY);
            this.playSound(SoundEvents.SHIELD_BLOCK.value(), 0.8F, 1.3F);
            return true;
        }
        int side = this.random.nextInt(3) - 1;
        this.animate(side == 0 ? MowzAnim.IVY_DODGE : side < 0 ? MowzAnim.IVY_DODGE_LEFT : MowzAnim.IVY_DODGE_RIGHT);
        Vec3 step = side == 0 ? this.ahead(-0.7, 0.0, 0.0) : this.ahead(-0.2, side * 0.6, 0.0);
        this.setDeltaMovement(step.subtract(this.position()).add(0.0, 0.12, 0.0));
        this.needsSync = true;
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isFallen() && this.isAlive() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return this.finish(level, source);
        if (this.slips(level, source)) return false;
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt || !this.isAlive() || this.isFallen()) return hurt;
        this.calm = 0;
        if (source.getEntity() instanceof Player player && !player.isCreative()) {
            if (this.isOwnedBy(player)) {
                this.speak(player, "ouch", 2);
            } else {
                // quem bate nela fica sem negócio por dois minutos
                this.upsetWith = player.getUUID();
                this.upset = UPSET;
                this.speak(player, "upset", 2);
                if (this.customer == player) this.setTradingPlayer(null);
                if (this.isTame()) this.setTarget(player);
            }
        } else if (source.getEntity() instanceof LivingEntity foe && this.canAttack(foe) && this.getTarget() == null) {
            this.setTarget(foe);
        }
        return true;
    }

    // ---------------------------------------------------------------- caída

    public boolean isFallen() {
        return this.marked(DOWN);
    }

    /** A companheira não morre do primeiro golpe fatal: cai, e fica à espera do dono. */
    @Override
    public void die(DamageSource source) {
        if (this.isTame() && !this.isFallen() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !this.level().isClientSide()) {
            this.setHealth(1.0F);
            this.mark(DOWN, true);
            this.mark(FIGHTING, false);
            this.bleed = BLEED;
            this.blows = this.revive = this.grace = 0;
            this.setTradingPlayer(null);
            this.setTarget(null);
            this.navigation.stop();
            this.animate(MowzAnim.IVY_DOWN);
            if (this.getOwner() instanceof Player owner) this.speak(owner, "down", 2);
            return;
        }
        this.setTradingPlayer(null);
        super.die(source);
    }

    @Override
    protected @Nullable MowzAnim deathAnim() {
        return this.isFallen() ? MowzAnim.IVY_EXPIRE : MowzAnim.IVY_DIE;
    }

    private boolean finish(ServerLevel level, DamageSource source) {
        if (this.damageCooldownTime > 0 || !(source.getEntity() instanceof LivingEntity) || this.isOwnedBy((LivingEntity) source.getEntity())) return false;
        this.damageCooldownTime = 20;
        this.playSound(SoundEvents.PLAYER_HURT, 0.8F, 1.1F);
        if (++this.blows < BLOWS) return true;
        this.setHealth(0.0F);
        this.die(source);
        return true;
    }

    /** O dono insiste com a mão, clique a clique, até ela conseguir se levantar. */
    private void lift(ServerLevel level, Player player) {
        this.grace = 8;
        this.revive = Math.min(REVIVE, this.revive + 5);
        player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.ivy.reviving", this.revive * 100 / REVIVE));
        if (this.revive < REVIVE) return;
        this.mark(DOWN, false);
        this.setHealth(Math.max(6.0F, this.getMaxHealth() * 0.35F));
        this.animate(MowzAnim.IVY_ARISE);
        level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY(1.0), this.getZ(), 5, 0.4, 0.3, 0.4, 0.02);
    }

    private void tickFallen(ServerLevel level) {
        this.navigation.stop();
        this.setTarget(null);
        if (this.anim() != MowzAnim.IVY_DOWN) this.animate(MowzAnim.IVY_DOWN);
        if (this.grace > 0) this.grace--;
        else if (this.revive > 0) this.revive--;
        if (this.tickCount % 10 == 0) for (Mob mob : level.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(32.0), mob -> mob.getTarget() == this)) mob.setTarget(null);
        if (--this.bleed > 0) return;
        this.setHealth(0.0F);
        this.die(this.damageSources().generic());
    }

    // ---------------------------------------------------------------- o dia dela

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.isFallen()) {
            this.tickFallen(level);
            return;
        }
        if (this.dodge > 0) this.dodge--;
        if (this.rest > 0) this.rest--;
        if (this.upset > 0 && --this.upset == 0) this.upsetWith = null;
        if (this.getTarget() != null && (!huntable(this.getTarget()) || this.isInWater())) this.setTarget(null);
        this.calm = this.getTarget() == null ? this.calm + 1 : 0;
        if (this.calm > 200 && this.calm % 100 == 0) this.heal(1.0F);
        if (this.marked(FIGHTING) && this.calm > 40) this.mark(FIGHTING, false);
        this.setSprinting(this.getTarget() != null || this.followsOwner() && this.getOwner() != null && this.distanceToSqr(this.getOwner()) > 64.0);
        this.tickShop();
        this.tickManners(level);
    }

    @Override
    public void setRecordPlayingNearby(BlockPos jukebox, boolean playing) {
        this.jukebox = playing ? jukebox : null;
    }

    @Override
    protected void tickBody() {
        if (!this.level().isClientSide()) return;
        // a vitrola tem de continuar ali, e perto
        if (this.jukebox != null && (!this.jukebox.closerToCenterThan(this.position(), 5.0) || !this.level().getBlockState(this.jukebox).is(Blocks.JUKEBOX))) this.jukebox = null;
        double gone = Math.sqrt(Math.pow(this.getX() - this.xo, 2.0) + Math.pow(this.getZ() - this.zo, 2.0));
        boolean moves = gone > 0.02, fights = this.marked(FIGHTING), sword = this.armed();
        this.roles.play(this.isInWater() && !this.onGround() ? "swim" : fights ? sword ? moves ? "sword_walk" : "sword_idle" : moves ? "fight_walk" : "fight_idle" : this.isInSittingPose() || this.isPassenger() ? "sit"
                : this.marked(TRADING) ? "trading" : gone > 0.2 ? "run" : moves ? "walk" : this.jukebox != null ? "dance" : "idle", 4);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        this.roles.look(look.saint, partialTick);
        look.saint.armed = this.marked(FIGHTING) && this.armed();
        look.saint.closed = this.isFallen();
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("Deals", DEALS, this.deals);
        output.storeNullable("Offers", MerchantOffers.CODEC, this.offers);
        output.putInt("Restock", this.restock);
        output.putBoolean("Down", this.isFallen());
        output.putInt("Bleed", this.bleed);
        output.storeNullable("UpsetWith", UUIDUtil.CODEC, this.upsetWith);
        output.putInt("Upset", this.upset);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.deals.clear();
        input.read("Deals", DEALS).ifPresent(this.deals::putAll);
        this.offers = input.read("Offers", MerchantOffers.CODEC).orElse(null);
        this.restock = input.getIntOr("Restock", 0);
        this.mark(DOWN, input.getBooleanOr("Down", false));
        this.bleed = input.getIntOr("Bleed", BLEED);
        this.upsetWith = input.read("UpsetWith", UUIDUtil.CODEC).orElse(null);
        this.upset = input.getIntOr("Upset", 0);
    }

    // ---------------------------------------------------------------- objetivos

    /** Atendendo, fica parada de frente para o freguês. */
    private final class Attend extends Goal {
        Attend() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return Ivy.this.customer != null;
        }

        @Override
        public void tick() {
            Ivy.this.navigation.stop();
            if (Ivy.this.customer != null) Ivy.this.getLookControl().setLookAt(Ivy.this.customer, 30.0F, 30.0F);
        }
    }

    /** Sem dono, não se afasta da casa mais que dezesseis blocos. */
    private final class Homeward extends Goal {
        Homeward() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Vec3 home = Ivy.this.home();
            return home != null && !Ivy.this.isTame() && Ivy.this.distanceToSqr(home) > ROAM * ROAM;
        }

        @Override
        public boolean canContinueToUse() {
            Vec3 home = Ivy.this.home();
            return home != null && !Ivy.this.navigation.isDone() && Ivy.this.distanceToSqr(home) > 16.0;
        }

        @Override
        public void start() {
            Vec3 home = Ivy.this.home();
            if (home != null) Ivy.this.navigation.moveTo(home.x, home.y, home.z, 0.8);
        }
    }

    /** Chega perto e encadeia os golpes; de longe, avança com o direto ou com o giro da espada. */
    private final class Fight extends Goal {
        private static final List<MowzAnim> FISTS = List.of(MowzAnim.IVY_JAB, MowzAnim.IVY_JAB, MowzAnim.IVY_HOOK, MowzAnim.IVY_COMBO, MowzAnim.IVY_UPPERCUT);
        private static final List<MowzAnim> BLADE = List.of(MowzAnim.IVY_STAB, MowzAnim.IVY_SWING, MowzAnim.IVY_SWING, MowzAnim.IVY_SLASH);

        Fight() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return huntable(Ivy.this.getTarget()) && !Ivy.this.isFallen() && !Ivy.this.isInSittingPose();
        }

        @Override
        public void start() {
            if (!Ivy.this.marked(FIGHTING) && Ivy.this.armed() && Ivy.this.idle()) Ivy.this.animate(MowzAnim.IVY_UNSHEATHE);
            Ivy.this.mark(FIGHTING, true);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = Ivy.this.getTarget();
            if (target == null) return;
            Ivy.this.getLookControl().setLookAt(target, 45.0F, 35.0F);
            float gap = Ivy.this.reach();
            if (gap > 1.6F) {
                if (Ivy.this.tickCount % 4 == 0) Ivy.this.navigation.moveTo(target, 1.2);
            } else {
                Ivy.this.navigation.stop();
            }
            if (!Ivy.this.idle() || Ivy.this.rest > 0 || !Ivy.this.hasLineOfSight(target)) return;
            boolean armed = Ivy.this.armed();
            MowzAnim blow = null;
            if (gap < 2.0F) {
                List<MowzAnim> blows = armed ? BLADE : FISTS;
                blow = blows.get(Ivy.this.random.nextInt(blows.size()));
            } else if (gap < 4.7F && Ivy.this.onGround() && Ivy.this.random.nextInt(12) == 0) {
                blow = armed ? MowzAnim.IVY_SPIN : MowzAnim.IVY_DASH;
            }
            if (blow == null) return;
            Ivy.this.face(target, 180.0F);
            Ivy.this.animate(blow);
            Ivy.this.rest = blow.ticks + (blow == MowzAnim.IVY_JAB || blow == MowzAnim.IVY_STAB ? 5 : 16);
        }

        @Override
        public void stop() {
            Ivy.this.navigation.stop();
        }
    }
}
