package net.mysticalcreatures.entity.small;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * A abelha companheira: a abelha comum que cheirou os feromônios da rainha. Segue e defende o dono, usa uma flor na cabeça e veste as
 * quatro peças de uma armadura, cada uma com o seu efeito.
 */
public final class TamedBee extends SmallCreature {
    public static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final int PRICK = 5, REST = 20;
    private int rest;

    public TamedBee(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        for (EquipmentSlot slot : ARMOR) this.setDropChance(slot, 2.0F);
        this.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
    }

    /** A abelha que cheira os feromônios na mão deste jogador passa a ser dele. */
    public static boolean charm(ServerLevel level, Bee bee, Player player) {
        TamedBee friend = (TamedBee) bee.convertTo(Kind.byId("tamed_bee").type(), ConversionParams.single(bee, false, false), made -> {});
        if (friend == null) return false;
        friend.tame(player);
        friend.command(ESCORT);
        friend.hearts(level, 7);
        level.playSound(null, friend, SoundEvents.BEE_POLLINATE, friend.getSoundSource(), 1.0F, 1.2F);
        return true;
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
    }

    @Override
    protected boolean floats() {
        return !this.isStaying();
    }

    @Override
    protected double drag() {
        return 0.85;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    // ---------------------------------------------------------------- na mão

    /** A flor que ela leva na cabeça. */
    public ItemStack flower() {
        return this.getMainHandItem();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isOwnedBy(player)) return super.mobInteract(player, hand);
        if (stack.is(Items.HONEY_BOTTLE) && this.getHealth() < this.getMaxHealth()) {
            if (!this.level().isClientSide()) {
                this.munch(player, stack, 6.0F);
                if (!player.hasInfiniteMaterials()) player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE), Prediction.SERVER_ONLY);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(BlockItemTags.SMALL_FLOWERS.item())) return this.dress(player, stack, EquipmentSlot.MAINHAND);
        Equippable piece = stack.get(DataComponents.EQUIPPABLE);
        if (piece != null && ARMOR.contains(piece.slot())) return this.dress(player, stack, piece.slot());
        if (stack.is(Items.SHEARS)) return this.undress(player, hand, stack);
        if (!player.isSecondaryUseActive() || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (!this.level().isClientSide()) {
            this.command(this.isStaying() ? ESCORT : SIT);
            this.tell(player, "pet.command." + this.petMode(), this.getDisplayName());
        }
        return InteractionResult.SUCCESS;
    }

    /** Põe a peça no lugar dela e devolve a que estava. */
    private InteractionResult dress(Player player, ItemStack stack, EquipmentSlot slot) {
        if (this.level().isClientSide()) return InteractionResult.SUCCESS;
        ItemStack before = this.getItemBySlot(slot).copy();
        this.setItemSlot(slot, stack.copyWithCount(1));
        this.setDropChance(slot, 2.0F);
        stack.consume(1, player);
        if (!before.isEmpty()) player.getInventory().placeItemBackInInventory(before, Prediction.SERVER_ONLY);
        this.playSound(slot == EquipmentSlot.MAINHAND ? SoundEvents.BEE_POLLINATE : SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.8F, 1.4F);
        return InteractionResult.SUCCESS;
    }

    /** A tesoura tira tudo o que ela veste. */
    private InteractionResult undress(Player player, InteractionHand hand, ItemStack shears) {
        boolean any = false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot != EquipmentSlot.MAINHAND && !ARMOR.contains(slot) || this.getItemBySlot(slot).isEmpty()) continue;
            any = true;
            if (!(this.level() instanceof ServerLevel level)) break;
            this.spawnAtLocation(level, this.getItemBySlot(slot).copy());
            this.setItemSlot(slot, ItemStack.EMPTY);
        }
        if (!any) return InteractionResult.PASS;
        if (!this.level().isClientSide()) {
            shears.hurtAndBreak(1, player, hand.asEquipmentSlot());
            this.playSound(SoundEvents.SHEEP_SHEAR, 1.0F, 1.2F);
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    /** O elmo a guarda do fogo, o peitoral dos golpes, as calças lhe dão mais vida e as botas, mais força. */
    private void bless() {
        if (!this.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) this.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false));
        if (!this.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 1, true, false));
        if (!this.getItemBySlot(EquipmentSlot.LEGS).isEmpty()) this.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 60, 8, true, false));
        if (!this.getItemBySlot(EquipmentSlot.FEET).isEmpty()) this.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 60, 1, true, false));
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 20 == 0) this.bless();
        if (this.tickCount % 100 == 0) this.heal(1.0F);
        if (this.rest > 0) this.rest--;
        LivingEntity target = this.getTarget(), owner = this.getOwner();
        if (target != null && (!huntable(target) || this.isStaying() || owner != null && !this.wantsToAttack(target, owner))) this.setTarget(target = null);
        if (this.isStaying()) return;
        if (target != null) {
            this.glide(target.position().add(0.0, target.getBbHeight() * 0.5, 0.0), 0.36, 0.16, 20.0F);
            if (this.rest > 0 || !this.touches(target, 0.8)) return;
            this.rest = REST;
            this.animate(MowzAnim.TAMEDBEE_STING);
            return;
        }
        if (!this.isEscorting() || owner == null) {
            this.roam(0.1, 0.08, 12.0F, 1.0, 3.0);
            return;
        }
        if (this.shouldTryTeleportToOwner()) this.tryToTeleportToOwner();
        // ao lado do dono, à altura dos olhos
        Vec3 side = owner.position().add(Vec3.directionFromRotation(0.0F, owner.getYRot() + 110.0F).scale(1.6)).add(0.0, owner.getBbHeight() * 0.8 + Math.sin(this.tickCount * 0.08) * 0.15, 0.0);
        double far = this.position().distanceTo(side);
        if (far > 1.0) this.glide(side, Math.min(0.45, 0.08 + far * 0.04), 0.12, 15.0F);
        else this.steer(owner.getLookAngle().x, owner.getLookAngle().z, 6.0F);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim != MowzAnim.TAMEDBEE_STING || tick != PRICK || target == null || !this.touches(target, 1.4)) return;
        this.playSound(SoundEvents.BEE_STING, 1.0F, 1.2F);
        if (this.strike(level, target, 1.0F, 0.2F, 0.0F)) target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1), this);
    }

    @Override
    protected void tickBody() {
        super.tickBody();
        if (this.level().isClientSide() && !this.flower().isEmpty() && this.random.nextInt(20) == 0) this.level().addParticle(ParticleTypes.FALLING_NECTAR, this.getRandomX(0.3), this.getY(0.6), this.getRandomZ(0.3), 0.0, 0.0, 0.0);
    }

    @Override
    protected String pose() {
        return this.isStaying() ? "sit" : "fly";
    }

    /** Uma marca por peça vestida, na ordem delas. */
    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.weapon = 0;
        for (int i = 0; i < ARMOR.size(); i++) if (!this.getItemBySlot(ARMOR.get(i)).isEmpty()) look.weapon |= 1 << i;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BEE_LOOP;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BEE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BEE_DEATH;
    }
}
