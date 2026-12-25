package net.mysticalcreatures.entity.sea;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O reaverfish, caçador de olhos grandes; onde há um alfa, ele é a matilha. */
public final class Reaverfish extends SeaCreature {
    public Reaverfish(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Hunt(1.3, 20));
        this.goalSelector.addGoal(2, new School());
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 0.7, 20));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, AlphaReaverfish.class).setAlertOthers());
        this.targetSelector.addGoal(2, this.huntsPlayers(10));
        this.targetSelector.addGoal(3, this.preys(REEF_PREY, 60));
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.REAVERFISH_ATTACK;
    }

    @Override
    protected int biteTick() {
        return 4;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.GUARDIAN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GUARDIAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GUARDIAN_DEATH;
    }
}
