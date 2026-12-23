package net.mysticalcreatures.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** O martelo que o ferreiro anão esqueleto arremessa: voa como flecha, dano 3 vezes a velocidade, empurra e não dá para pegar. */
public class DwarfHammer extends AbstractArrow {
    public DwarfHammer(EntityType<? extends DwarfHammer> type, Level level) {
        super(type, level);
    }

    private DwarfHammer(LivingEntity thrower, Level level) {
        super(Dwarfs.HAMMER, thrower, level, new ItemStack(Items.IRON_INGOT), null);
        this.pickup = Pickup.DISALLOWED;
        this.setBaseDamage(3.0);
        this.setSilent(true);
    }

    /** Arremessa no alvo, com a mira frouxa do original. */
    static void shoot(ServerLevel level, LivingEntity thrower, LivingEntity target) {
        DwarfHammer hammer = new DwarfHammer(thrower, level);
        double dx = target.getX() - thrower.getX(), dz = target.getZ() - thrower.getZ();
        double dy = target.getEyeY() - 1.1 - hammer.getY() + Math.sqrt(dx * dx + dz * dz) * 0.2;
        hammer.shoot(dx, dy, dz, 1.2F, 12.0F);
        level.addFreshEntity(hammer);
        level.playSound(null, thrower.getX(), thrower.getY(), thrower.getZ(), SoundEvents.ARROW_SHOOT, thrower.getSoundSource(), 1.0F,
                1.0F / (thrower.getRandom().nextFloat() * 0.5F + 1.0F));
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.IRON_INGOT);
    }

    @Override
    protected void doKnockback(LivingEntity mob, DamageSource damageSource) {
        double resistance = Math.max(0.0, 1.0 - mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(0.6 * resistance);
        if (push.lengthSqr() > 0.0) mob.push(push.x, 0.1, push.z);
    }

    @Override
    protected void doPostHurtEffects(LivingEntity mob) {
        mob.setArrowCount(Math.max(0, mob.getArrowCount() - 1));
    }
}
