package net.mysticalcreatures.entity.ice;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.item.IceItems;

/** O ovo de hipogrifo no ar: quebra onde bate e solta o filhote. */
public class ThrownHippogryphEgg extends ThrowableItemProjectile {
    public ThrownHippogryphEgg(EntityType<? extends ThrownHippogryphEgg> type, Level level) {
        super(type, level);
    }

    public ThrownHippogryphEgg(Level level, LivingEntity owner, ItemStack stack) {
        super(IceEntities.HIPPOGRYPH_EGG, owner, level, stack);
    }

    public ThrownHippogryphEgg(Level level, double x, double y, double z, ItemStack stack) {
        super(IceEntities.HIPPOGRYPH_EGG, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return IceItems.HIPPOGRYPH_EGG;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        ItemStack stack = this.getItem();
        if (Kind.byId("hippogryph").type().create(level, EntitySpawnReason.TRIGGERED) instanceof Hippogryph chick) {
            chick.setVariant(stack.getOrDefault(IceItems.EGG_VARIANT, 0));
            chick.setAge(-IceMount.CHILDHOOD);
            chick.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            if (this.getOwner() instanceof Player player) chick.tame(player);
            chick.setPersistenceRequired();
            level.addFreshEntity(chick);
        }
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack)), this.getX(), this.getY(), this.getZ(), 8, 0.1, 0.1, 0.1, 0.08);
        this.discard();
    }
}
