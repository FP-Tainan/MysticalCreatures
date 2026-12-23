package net.mysticalcreatures.entity.fangs;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.item.FangItems;
import net.mysticalcreatures.mixin.ThrownTridentAccessor;

/** O forcado de fogo no ar: um tridente que marca com fogo quem acerta. O dano menor está no {@code ThrownTridentMixin}. */
public class ThrownPitchfork extends ThrownTrident {
    public ThrownPitchfork(EntityType<? extends ThrownTrident> type, Level level) {
        super(type, level);
        this.pickup = Pickup.ALLOWED;
    }

    public ThrownPitchfork(Level level, LivingEntity owner, ItemStack stack) {
        this(level, owner.getX(), owner.getEyeY() - 0.1, owner.getZ(), stack);
        this.setOwner(owner);
    }

    public ThrownPitchfork(Level level, double x, double y, double z, ItemStack stack) {
        this(stack.is(FangItems.HELLFIRE_PITCHFORK) ? FangEntities.HELLFIRE_PITCHFORK : FangEntities.FIRE_PITCHFORK, level);
        this.setPos(x, y, z);
        this.setPickupItemStack(stack.copyWithCount(1));
        this.entityData.set(ThrownTridentAccessor.mysticalcreatures$loyalty(), ((ThrownTridentAccessor) this).mysticalcreatures$loyaltyOf(stack));
        this.entityData.set(ThrownTridentAccessor.mysticalcreatures$foil(), stack.hasFoil());
    }

    public boolean isHellfire() {
        return this.getType() == FangEntities.HELLFIRE_PITCHFORK;
    }

    /** No lugar dos 8 do tridente. */
    public float baseDamage() {
        return this.isHellfire() ? 7.0F : 5.0F;
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        if (!this.level().isClientSide()) FangEffects.brand(target, this.getOwner() instanceof LivingEntity owner ? owner : null, this.isHellfire());
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(this.getType() == FangEntities.HELLFIRE_PITCHFORK ? FangItems.HELLFIRE_PITCHFORK : FangItems.FIRE_PITCHFORK);
    }
}
