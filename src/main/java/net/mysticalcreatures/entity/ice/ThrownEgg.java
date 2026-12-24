package net.mysticalcreatures.entity.ice;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.mysticalcreatures.item.BeastItems;

/** Um ovo no ar; onde bate, choca o que o item dele disser. */
public class ThrownEgg extends ThrowableItemProjectile {
    public ThrownEgg(EntityType<? extends ThrownEgg> type, Level level) {
        super(type, level);
    }

    public ThrownEgg(Level level, LivingEntity owner, ItemStack stack) {
        super(IceEntities.THROWN_EGG, owner, level, stack);
    }

    public ThrownEgg(Level level, double x, double y, double z, ItemStack stack) {
        super(IceEntities.THROWN_EGG, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return BeastItems.ROTTEN_EGG;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        ItemStack stack = this.getItem();
        if (stack.getItem() instanceof BeastItems.Egg egg) egg.hatch(level, this);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack)), this.getX(), this.getY(), this.getZ(), 8, 0.1, 0.1, 0.1, 0.08);
        this.discard();
    }
}
