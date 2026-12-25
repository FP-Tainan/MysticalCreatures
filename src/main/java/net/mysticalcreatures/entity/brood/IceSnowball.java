package net.mysticalcreatures.entity.brood;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.mysticalcreatures.item.BroodItems;

/** A bola de neve com um estilhaço de gelo dentro: machuca, e o chão vira gelo debaixo de quem a leva. */
public final class IceSnowball extends ThrowableBallProjectile {
    public IceSnowball(EntityType<? extends IceSnowball> type, Level level) {
        super(type, level);
    }

    public IceSnowball(Level level, LivingEntity owner, ItemStack stack) {
        super(BroodEntities.ICE_SNOWBALL, owner, level, stack);
    }

    public IceSnowball(Level level, double x, double y, double z, ItemStack stack) {
        super(BroodEntities.ICE_SNOWBALL, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return BroodItems.ICE_SNOWBALL;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    protected int getDamage(EntityHitResult hit) {
        return 3;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!this.level().isClientSide() && hit.getEntity() instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(BroodEffects.ICY, 300), this.getOwner());
    }

    @Override
    protected SoundEvent getHitSound() {
        return SoundEvents.GLASS.breakSound().orElseThrow().value();
    }
}
