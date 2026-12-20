package net.mysticalcreatures.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Luminous;

/**
 * Os tiros das feras do Luminous Beasts: a bola de neve do yeti (congela e deixa lento), a de terra do yeti do deserto
 * (lentidão) e a bola assombrada das Sombras (Escuridão). No original são flechas a velocidade 2, que ferem o dano base
 * vezes a velocidade; aqui o dano já vem multiplicado.
 */
public class BeastBall extends ThrowableBallProjectile {
    public enum Type {
        SNOW(Items.SNOWBALL, 6, 1),
        DIRT(Items.DIRT, 10, 1),
        HAUNT(Items.WITHER_SKELETON_SKULL, 6, 0),
        BOGGED_HAUNT(Items.WITHER_SKELETON_SKULL, 6, 0);

        final Item item;
        final int damage;
        final int knockback;

        Type(Item item, int damage, int knockback) {
            this.item = item;
            this.damage = damage;
            this.knockback = knockback;
        }
    }

    private Type type = Type.SNOW;

    public BeastBall(EntityType<? extends BeastBall> entityType, Level level) {
        super(entityType, level);
    }

    /** Sai dos olhos de quem atira, um pouco abaixo, como as flechas do original. */
    public BeastBall(Level level, LivingEntity owner, Type type) {
        super(Luminous.BEAST_BALL, owner, level, new ItemStack(type.item));
        this.type = type;
    }

    public Type type() {
        return this.type;
    }

    @Override
    protected Item getDefaultItem() {
        return Items.SNOWBALL;
    }

    /** A queda das flechas, que o tiro da Sombra compensa mirando acima do alvo. */
    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    @Override
    protected int getDamage(EntityHitResult hitResult) {
        return this.type.damage;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            switch (this.type) {
                case SNOW -> {
                    level.sendParticles(this.getParticle(), this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
                    level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
                }
                case DIRT -> level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, this.getX(), this.getY(), this.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
                case HAUNT -> level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 25, 0.3, 0.3, 0.3, 0.0);
                case BOGGED_HAUNT -> {
                    level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 25, 0.3, 0.3, 0.3, 0.0);
                    level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, this.getX(), this.getY(), this.getZ(), 12, 0.3, 0.3, 0.3, 0.0);
                }
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        super.onHitEntity(hitResult);
        if (!(this.level() instanceof ServerLevel) || !(hitResult.getEntity() instanceof LivingEntity target)) return;
        switch (this.type) {
            case SNOW -> {
                target.setTicksFrozen(target.getTicksFrozen() + 40);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1), this.getEffectSource());
            }
            case DIRT -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), this.getEffectSource());
            case HAUNT -> target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0), this.getEffectSource());
            case BOGGED_HAUNT -> target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 160, 0), this.getEffectSource());
        }
        // o empurrão de flecha com força 1: 0,6 na direção do voo, menos a resistência do alvo
        if (this.type.knockback > 0) {
            double resist = Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(this.type.knockback * 0.6 * resist);
            if (push.lengthSqr() > 0.0) target.push(push.x, 0.1, push.z);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("BallType", this.type.name());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        try {
            this.type = Type.valueOf(input.getStringOr("BallType", Type.SNOW.name()));
        } catch (IllegalArgumentException e) {
            this.type = Type.SNOW;
        }
    }
}
