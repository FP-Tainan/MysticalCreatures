package net.mysticalcreatures.entity.brood;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;

/** A aranha da bétula, miúda e saltadora, passa o dia no ninho de casca branca e sai de noite. */
public final class BirchSpider extends WebSpider {
    public BirchSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected float leap() {
        return 0.5F;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return super.causeFallDamage(distance, multiplier * 0.5F, source);
    }
}
