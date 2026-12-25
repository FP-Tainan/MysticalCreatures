package net.mysticalcreatures.entity.sea;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O zapfin: manso até apanhar; aí a mordida dele dá choque. */
public final class Zapfin extends BucketFish {
    public Zapfin(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Hunt(1.4, 25));
        this.goalSelector.addGoal(2, new School());
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 0.8, 20));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.ZAPFIN_ATTACK;
    }

    @Override
    protected int biteTick() {
        return 6;
    }

    @Override
    protected boolean landBite(ServerLevel level, LivingEntity target) {
        if (!super.landBite(level, target)) return false;
        SeaEffects.shock(target, 60, 0, this);
        return true;
    }
}
