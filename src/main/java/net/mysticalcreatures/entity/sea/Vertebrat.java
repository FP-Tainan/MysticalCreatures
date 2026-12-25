package net.mysticalcreatures.entity.sea;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O vertebrat: um é pouco, mas nunca vem um só. */
public final class Vertebrat extends BucketFish {
    public Vertebrat(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Hunt(1.4, 20));
        this.goalSelector.addGoal(2, new School());
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 0.8, 15));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, this.huntsPlayers(20));
        this.targetSelector.addGoal(3, this.preys(REEF_PREY, 80));
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.VERTEBRAT_ATTACK;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return 8;
    }
}
