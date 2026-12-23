package net.mysticalcreatures.entity.fangs;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.item.FangItems;

/** A pena que a shrike atira em leque: uma flecha que ninguém recolhe. */
public class GiantFeather extends AbstractArrow {
    public GiantFeather(EntityType<? extends GiantFeather> type, Level level) {
        super(type, level);
    }

    public GiantFeather(Level level, LivingEntity shooter) {
        super(FangEntities.GIANT_FEATHER, shooter, level, new ItemStack(FangItems.GIANT_FEATHER), null);
        this.pickup = Pickup.DISALLOWED;
        this.setBaseDamage(6.0);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(FangItems.GIANT_FEATHER);
    }
}
