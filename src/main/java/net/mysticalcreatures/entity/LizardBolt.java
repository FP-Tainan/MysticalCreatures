package net.mysticalcreatures.entity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A bala da escopeta do engenheiro lagarto: uma flecha de dano 3 que não acerta lagartos, empurra um pouco, não fica
 * cravada em quem acerta, some ao bater no chão e não dá para pegar.
 */
public class LizardBolt extends AbstractArrow {
    public LizardBolt(EntityType<? extends LizardBolt> type, Level level) {
        super(type, level);
    }

    public LizardBolt(EntityType<? extends LizardBolt> type, LivingEntity shooter, Level level) {
        super(type, shooter, level, new ItemStack(Items.ARROW), null);
        this.pickup = Pickup.DISALLOWED;
        this.setBaseDamage(3.0);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return !Lizards.isLizard(entity) && super.canHitEntity(entity);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && this.isInGround()) this.discard();
    }

    @Override
    protected void doKnockback(LivingEntity mob, DamageSource damageSource) {
        double resistance = Math.max(0.0, 1.0 - mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(0.6 * resistance);
        if (push.lengthSqr() > 0.0) mob.push(push.x, 0.1, push.z);
    }

    @Override
    protected void doPostHurtEffects(LivingEntity mob) {
        // a bala não fica cravada, como uma flecha
        mob.setArrowCount(Math.max(0, mob.getArrowCount() - 1));
    }
}
