package net.mysticalcreatures.entity.brood;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;

/** A aranha da selva envenena, e onde ela morre fica uma poça de pólen que cabe num frasco. */
public final class JungleSpider extends WebSpider {
    public JungleSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void bite(ServerLevel level, LivingEntity victim) {
        victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100), this);
    }

    @Override
    public void die(DamageSource source) {
        boolean alive = !this.isRemoved() && !this.dead;
        super.die(source);
        if (alive && this.dead && this.level() instanceof ServerLevel level) Pollen.spill(level, this.position());
    }
}
