package net.mysticalcreatures.entity.saint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Nulljaw, do Fim: paira a vida toda, anda em bando, some de um lugar e aparece no outro, e leva o dono pendurado, invisível se ele quiser. */
public final class Nulljaw extends SaintDragon {
    private static final int SKIP = 40, CLOAK = 6000, CLOAK_REST = 100;
    private static final double STEP = 16.0;
    private int skip, cloak;

    public Nulljaw(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void arm() {
        this.learn(Move.strike(MowzAnim.NULLJAW_BITE, Move.Where.ANY, 2.5, 20, 10).blow(8, 8.0, 3.0, 120.0, 0.4));
    }

    @Override
    protected boolean hovers() {
        return true;
    }

    @Override
    protected boolean sleepsAtNight() {
        return false;
    }

    /** O dono vai pendurado embaixo. */
    @Override
    protected double sag() {
        return -0.9;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.skip > 0) this.skip--;
        if (this.cloak > 0) this.cloak--;
        Player rider = this.rider();
        LivingEntity target = this.getTarget();
        if (rider != null) {
            if (this.pressed(KEY_POWER) && this.skip == 0) this.skip(level, this.position().add(rider.getViewVector(1.0F).scale(STEP)));
            if (this.pressed(KEY_BREATH) && this.cloak == 0) this.cloak(rider);
        } else if (target != null && this.skip == 0 && this.distanceTo(target) > 9.0F && this.canMove()) {
            Vec3 way = this.position().subtract(target.position()).normalize();
            this.skip(level, target.position().add(way.scale(3.0)).add(0.0, 0.5, 0.0));
        }
        // com alguém pendurado, não raspa no chão
        if (rider != null && !level.noCollision(this, this.getBoundingBox().expandTowards(0.0, -1.9, 0.0))) this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.06, 0.0));
    }

    /** Aparece no ponto, ou no lugar livre mais longe antes dele. */
    private void skip(ServerLevel level, Vec3 to) {
        this.skip = SKIP;
        Vec3 from = this.position(), middle = new Vec3(0.0, this.getBbHeight() / 2.0, 0.0);
        Vec3 end = level.clip(new ClipContext(from.add(middle), to.add(middle), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation().subtract(middle);
        Vec3 way = end.subtract(from);
        for (double share = 1.0; share > 0.1; share -= 0.1) {
            Vec3 spot = from.add(way.scale(share));
            AABB box = this.getBoundingBox().move(spot.subtract(from));
            if (!level.noCollision(this, this.isVehicle() ? box.expandTowards(0.0, -1.9, 0.0) : box) || !level.getWorldBorder().isWithinBounds(BlockPos.containing(spot))) continue;
            for (Vec3 at : new Vec3[] {from, spot}) {
                level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 0.6, at.z, 40, 0.5, 0.5, 0.5, 0.4);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, this.getSoundSource(), 1.0F, 1.2F);
            }
            this.teleportTo(spot.x, spot.y, spot.z);
            return;
        }
    }

    /** Some com o dono, até ele descer ou apertar de novo. */
    private void cloak(Player rider) {
        this.cloak = CLOAK_REST;
        boolean on = !this.hasEffect(MobEffects.INVISIBILITY);
        for (LivingEntity one : new LivingEntity[] {this, rider}) {
            if (on) one.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, CLOAK, 0, false, false), this);
            else one.removeEffect(MobEffects.INVISIBILITY);
        }
        this.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F, 1.0F);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (this.level().isClientSide() || !this.hasEffect(MobEffects.INVISIBILITY)) return;
        this.removeEffect(MobEffects.INVISIBILITY);
        if (passenger instanceof LivingEntity rider) rider.removeEffect(MobEffects.INVISIBILITY);
    }
}
