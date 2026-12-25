package net.mysticalcreatures.entity.brood;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.item.BroodItems;

/** O espinho de cacto: arremessado à mão, atirado pela aranha do deserto ao morrer ou por um ejetor. */
public final class CactusSpine extends AbstractArrow {
    /** Fere sempre o mesmo, por mais depressa que venha. */
    private static final double HARM = 2.0;

    public CactusSpine(EntityType<? extends CactusSpine> type, Level level) {
        super(type, level);
        this.setBaseDamage(HARM);
    }

    public CactusSpine(Level level, double x, double y, double z) {
        this(BroodEntities.CACTUS_SPINE, level);
        this.setPos(x, y, z);
        this.pickup = Pickup.ALLOWED;
    }

    public CactusSpine(Level level, LivingEntity owner) {
        this(level, owner.getX(), owner.getEyeY() - 0.1, owner.getZ());
        this.setOwner(owner);
    }

    /** O dano da flecha cresce com a velocidade; aqui, desconta. */
    @Override
    protected void onHitEntity(net.minecraft.world.phys.EntityHitResult hit) {
        double pace = this.getDeltaMovement().length();
        this.setBaseDamage(HARM / Math.max(pace, 0.1));
        super.onHitEntity(hit);
    }

    @Override
    protected void doKnockback(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {}

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(BroodItems.CACTUS_SPINE);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.ARROW_HIT;
    }

    @Override
    protected void tickDespawn() {
        // os que a aranha solta não ficam cinco minutos no chão
        if (this.level() instanceof ServerLevel && this.getOwner() instanceof DesertSpider && this.inGroundTime > 600) this.discard();
        else super.tickDespawn();
    }
}
