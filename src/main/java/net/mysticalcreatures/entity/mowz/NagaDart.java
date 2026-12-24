package net.mysticalcreatures.entity.mowz;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.mysticalcreatures.item.WildItems;
import org.jspecify.annotations.Nullable;

/** O dardo com ponta de presa de naga: quase não fere, mas o veneno é forte e curto. */
public class NagaDart extends AbstractArrow {
    public NagaDart(EntityType<? extends NagaDart> type, Level level) {
        super(type, level);
        this.setBaseDamage(1.0);
    }

    public NagaDart(LivingEntity shooter, ItemStack dart, @Nullable ItemStack weapon) {
        super(MowzEntities.NAGA_DART, shooter, shooter.level(), dart, weapon);
        this.setBaseDamage(1.0);
        if (shooter instanceof Player) this.pickup = Pickup.ALLOWED;
    }

    public NagaDart(Level level, double x, double y, double z, ItemStack dart) {
        super(MowzEntities.NAGA_DART, x, y, z, level, dart, null);
        this.setBaseDamage(1.0);
        this.pickup = Pickup.ALLOWED;
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(WildItems.NAGA_DART);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (result.getEntity() == this.getOwner()) return;
        super.onHitEntity(result);
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        boolean player = this.getOwner() instanceof Player;
        target.addEffect(new MobEffectInstance(MobEffects.POISON, player ? 40 : 30, player ? 3 : 1, false, true), this.getEffectSource());
        // dardo não fica espetado
        target.setArrowCount(target.getArrowCount() - 1);
    }
}
