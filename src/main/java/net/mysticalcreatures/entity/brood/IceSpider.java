package net.mysticalcreatures.entity.brood;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;

/** A aranha do gelo pisa firme onde os outros escorregam, e a picada dela faz qualquer chão virar gelo debaixo da presa. */
public final class IceSpider extends WebSpider {
    private static final double GROUND = 0.4;

    public IceSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void bite(ServerLevel level, LivingEntity victim) {
        victim.addEffect(new MobEffectInstance(BroodEffects.ICY, 60), this);
    }

    /** Anda no gelo como na pedra: o atrito que falta ao chão, ela põe. */
    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        float slip = level.getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction();
        this.getAttribute(Attributes.FRICTION_MODIFIER).setBaseValue(slip > 0.6F && slip < 1.0F ? GROUND / (1.0 - slip) : 1.0);
    }
}
