package net.mysticalcreatures.entity.brood;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;

/** A aranha da savana é a corredora: dispara atrás da presa enquanto não a alcança. */
public final class SavannaSpider extends WebSpider {
    public SavannaSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target == null || this.tickCount % 5 != 0) return;
        double far = this.distanceToSqr(target);
        if (far > 4.0 && far < 256.0) this.addEffect(new MobEffectInstance(MobEffects.SPEED, 20, 0, false, false));
    }
}
