package net.mysticalcreatures.entity.ice;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.item.BeastItems;

/** A pena de bronze que a ave estinfália atira; some em cinco segundos, e uma em cada vinte e cinco deixa a pena. */
public class StymphalianFeather extends AbstractArrow {
    private static final int LIFE = 100, RARITY = 25;

    public StymphalianFeather(EntityType<? extends StymphalianFeather> type, Level level) {
        super(type, level);
    }

    public StymphalianFeather(Level level, LivingEntity shooter) {
        super(IceEntities.STYMPHALIAN_FEATHER, shooter, level, new ItemStack(BeastItems.STYMPHALIAN_FEATHER), null);
        this.pickup = Pickup.DISALLOWED;
        this.setBaseDamage(1.0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isRemoved() || this.tickCount <= LIFE || !(this.level() instanceof ServerLevel level)) return;
        if (this.random.nextInt(RARITY) == 0) this.spawnAtLocation(level, this.getDefaultPickupItem(), 0.1F);
        this.discard();
    }

    /** As do bando não se ferem umas às outras. */
    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && !(this.getOwner() instanceof StymphalianBird && target instanceof StymphalianBird);
    }

    @Override
    protected void doPostHurtEffects(LivingEntity body) {
        body.setArrowCount(Math.max(0, body.getArrowCount() - 1));
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(BeastItems.STYMPHALIAN_FEATHER);
    }
}
