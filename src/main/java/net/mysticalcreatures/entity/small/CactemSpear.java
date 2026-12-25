package net.mysticalcreatures.entity.small;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.SmallItems;
import net.mysticalcreatures.mixin.ThrownTridentAccessor;

/** A lança do cactem no ar: um tridente mais fraco. O dano menor está no {@code ThrownTridentMixin}. */
public class CactemSpear extends ThrownTrident {
    /** No lugar dos 8 do tridente. */
    public static final float DAMAGE = 5.0F;

    public CactemSpear(EntityType<? extends ThrownTrident> type, Level level) {
        super(type, level);
        this.pickup = Pickup.ALLOWED;
    }

    public CactemSpear(Level level, LivingEntity owner, ItemStack stack) {
        this(level, owner.getX(), owner.getEyeY() - 0.1, owner.getZ(), stack);
        this.setOwner(owner);
    }

    public CactemSpear(Level level, double x, double y, double z, ItemStack stack) {
        this(SmallEntities.CACTEM_SPEAR, level);
        this.setPos(x, y, z);
        this.setPickupItemStack(stack.copyWithCount(1));
        this.entityData.set(ThrownTridentAccessor.mysticalcreatures$loyalty(), ((ThrownTridentAccessor) this).mysticalcreatures$loyaltyOf(stack));
        this.entityData.set(ThrownTridentAccessor.mysticalcreatures$foil(), stack.hasFoil());
    }

    /** O cactem atira a dele, que ninguém apanha do chão. */
    static void hurl(ServerLevel level, LivingEntity thrower, LivingEntity target) {
        CactemSpear spear = new CactemSpear(level, thrower, new ItemStack(SmallItems.CACTEM_SPEAR));
        spear.pickup = Pickup.DISALLOWED;
        double x = target.getX() - thrower.getX(), z = target.getZ() - thrower.getZ(), y = target.getY(0.3333) - spear.getY();
        spear.shoot(x, y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6F, 14.0F - level.getDifficulty().getId() * 4.0F);
        level.addFreshEntity(spear);
        level.playSound(null, thrower.getX(), thrower.getY(), thrower.getZ(), MysticalCreatures.sound("small.cactem_spear_throw"), thrower.getSoundSource(), 1.0F, 1.0F);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(SmallItems.CACTEM_SPEAR);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.ARROW_HIT;
    }
}
