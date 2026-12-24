package net.mysticalcreatures.entity.saint;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** O que os dragões cospem: o magma do Cindervane, a bola de fogo do Ignivorus, o veneno do Volitans e a pedra do Stegonaut. */
public final class SaintShot extends AbstractHurtingProjectile {
    private static final int LIFE = 160;

    public SaintShot(EntityType<? extends SaintShot> type, Level level) {
        super(type, level);
        this.accelerationPower = 0.0;
    }

    static void spit(ServerLevel level, EntityType<SaintShot> type, SaintDragon dragon, Vec3 from, Vec3 speed) {
        SaintShot shot = new SaintShot(type, level);
        shot.setOwner(dragon);
        shot.setPos(from);
        shot.setDeltaMovement(speed);
        level.addFreshEntity(shot);
    }

    private boolean is(EntityType<SaintShot> type) {
        return this.getType() == type;
    }

    /** Quanto cai por tick; a bola de fogo e o veneno vão retos. */
    private double fall() {
        return this.is(SaintEntities.MAGMA) || this.is(SaintEntities.ROCK) ? 0.05 : 0.0;
    }

    @Override
    public void tick() {
        if (this.level().isClientSide()) {
            double wide = this.getBbWidth();
            ParticleOptions grain = this.is(SaintEntities.VENOM) ? ParticleTypes.ITEM_SLIME : this.is(SaintEntities.ROCK) ? new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState())
                    : ParticleTypes.FLAME;
            for (int i = 0; i < 3; i++) this.level().addParticle(grain, this.getRandomX(0.5), this.getRandomY(), this.getZ() + (this.random.nextDouble() - 0.5) * wide, 0.0, 0.0, 0.0);
        } else if (this.tickCount > LIFE) {
            this.discard();
            return;
        }
        super.tick();
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, -this.fall(), 0.0));
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof SaintShot) && !(entity instanceof SaintSpike) && (!(this.getOwner() instanceof SaintDragon dragon) || dragon.mayHurt(entity));
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        if (this.is(SaintEntities.FIREBALL)) this.burst(level, 50.0F, 6.5, 1.2);
        else if (this.is(SaintEntities.MAGMA)) this.burst(level, 14.0F, 3.0, 0.5);
        else if (this.is(SaintEntities.VENOM)) this.burst(level, 12.0F, 4.0, 0.4);
        else this.burst(level, 10.0F, 3.2, 0.8);
        this.discard();
    }

    /** Estoura e fere todos em volta, menos quanto mais longe; não quebra bloco nenhum. */
    private void burst(ServerLevel level, float power, double radius, double push) {
        SaintDragon dragon = this.getOwner() instanceof SaintDragon owner ? owner : null;
        DamageSource source = this.damageSources().mobProjectile(this, dragon);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(radius))) {
            double far = Math.max(0.0, other.distanceTo(this) - other.getBbWidth() / 2.0);
            if (far > radius || dragon != null && !dragon.mayHurt(other)) continue;
            float damage = power * (float) (1.0 - 0.5 * far / radius);
            boolean hurt = dragon == null ? other.hurtServer(level, source, damage) : dragon.wound(level, other, source, damage, 0.0);
            if (!hurt) continue;
            other.knockback(push, this.getX() - other.getX(), this.getZ() - other.getZ(), source, damage);
            if (this.is(SaintEntities.VENOM)) other.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1), dragon);
            else if (!this.is(SaintEntities.ROCK)) other.igniteForSeconds(this.is(SaintEntities.FIREBALL) ? 8.0F : 4.0F);
        }
        Vec3 at = this.position();
        if (this.is(SaintEntities.VENOM)) {
            level.sendParticles(ParticleTypes.ITEM_SLIME, at.x, at.y + 0.5, at.z, 90, radius * 0.35, 0.6, radius * 0.35, 0.2);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_SQUISH, this.getSoundSource(), 2.0F, 0.6F);
        } else if (this.is(SaintEntities.ROCK)) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), at.x, at.y + 0.3, at.z, 80, 0.8, 0.5, 0.8, 0.2);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, this.getSoundSource(), 2.0F, 0.6F);
        } else {
            level.sendParticles(this.is(SaintEntities.FIREBALL) ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.5, at.z, (int) (radius * 20.0), radius * 0.3, 0.5, radius * 0.3, 0.1);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, this.getSoundSource(), this.is(SaintEntities.FIREBALL) ? 4.0F : 1.5F, 0.8F);
        }
    }

    @Override
    protected float getInertia() {
        return 1.0F;
    }

    @Override
    protected boolean shouldBurn() {
        return this.is(SaintEntities.FIREBALL) || this.is(SaintEntities.MAGMA);
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return ParticleTypes.SMOKE;
    }
}
