package net.mysticalcreatures.entity.fangs;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.FangItems;

/** O olho maligno arremessado: estoura numa névoa preta que cega em volta e mata as pragas voadoras. */
public class ThrownEvilEye extends ThrowableItemProjectile {
    public static final TagKey<EntityType<?>> FLYING_PEST = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("flying_pest"));
    private static final int LIFE = 60;
    private static final double RADIUS = 4.0;

    public ThrownEvilEye(EntityType<? extends ThrownEvilEye> type, Level level) {
        super(type, level);
    }

    public ThrownEvilEye(Level level, LivingEntity owner, ItemStack stack) {
        super(FangEntities.EVIL_EYE, owner, level, stack);
    }

    public ThrownEvilEye(Level level, double x, double y, double z, ItemStack stack) {
        super(FangEntities.EVIL_EYE, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return FangItems.EVIL_EYE;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        if (this.tickCount >= LIFE || !level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(2.0), entity -> entity != this.getOwner() && entity.is(FLYING_PEST)).isEmpty()) this.burst(level);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) this.burst(level);
    }

    private void burst(ServerLevel level) {
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(RADIUS), entity -> entity.distanceTo(this) <= RADIUS && entity != this.getOwner())) {
            if (entity.is(FLYING_PEST)) entity.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), Float.MAX_VALUE);
            else entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100), this.getOwner());
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENDER_EYE_DEATH, SoundSource.NEUTRAL, 1.2F, 0.8F + this.random.nextFloat() * 0.4F);
        level.sendParticles(FangParticles.BLACK_FOG, this.getX(), this.getY() + 0.5, this.getZ(), 12, 0.3, 0.3, 0.3, 0.25);
        level.sendParticles(FangParticles.BLACK_FOG, this.getX(), this.getY() + 0.5, this.getZ(), 10, 1.8, 0.6, 1.8, 0.05);
        this.discard();
    }
}
