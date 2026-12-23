package net.mysticalcreatures.entity.fangs;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.mysticalcreatures.item.FangItems;
import org.jspecify.annotations.Nullable;

/** O dardo envenenado: sempre 2 de dano, e veneno que faz o bicho esquecer o alvo. */
public class PoisonousDart extends AbstractArrow {
    public static final float DAMAGE = 2.0F;
    /** Quanto dura o veneno: 5 s o do goblin, 10 s o de quem usa a zarabatana. */
    public static final int GOBLIN_VENOM = 100, VENOM = 200;

    public PoisonousDart(EntityType<? extends PoisonousDart> type, Level level) {
        super(type, level);
        this.pickup = Pickup.ALLOWED;
    }

    public PoisonousDart(LivingEntity shooter, ItemStack dart, @Nullable ItemStack weapon) {
        super(FangEntities.POISONOUS_DART, shooter, shooter.level(), dart, weapon);
        this.pickup = Pickup.ALLOWED;
    }

    public PoisonousDart(Level level, double x, double y, double z, ItemStack dart) {
        super(FangEntities.POISONOUS_DART, x, y, z, level, dart, null);
        this.pickup = Pickup.ALLOWED;
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(FangItems.POISONOUS_DART);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return FangCreature.fangSound("dart_hit");
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity owner = this.getOwner();
        if (result.getEntity() instanceof LivingEntity target && target != owner) {
            target.hurtOrSimulate(this.damageSources().arrow(this, owner != null ? owner : this), DAMAGE);
            if (!this.level().isClientSide() && target.isAlive()) target.addEffect(new MobEffectInstance(FangEffects.VENOM, owner instanceof DartGoblin ? GOBLIN_VENOM : VENOM), owner);
        }
        this.playSound(this.getHitGroundSoundEvent(), 1.0F, 1.2F / (this.random.nextFloat() * 0.2F + 0.9F));
        this.discard();
    }
}
