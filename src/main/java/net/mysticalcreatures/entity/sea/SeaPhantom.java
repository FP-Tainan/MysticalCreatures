package net.mysticalcreatures.entity.sea;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;

/** O fantasma do mar: sobe à noite com os tentáculos de dez blocos para baixo, e de dia se desfaz se ninguém estiver olhando de perto. */
public final class SeaPhantom extends SeaCreature {
    private static final double WATCHED = 10.0;

    public SeaPhantom(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Hunt(1.2, 20));
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 0.7, 20));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, this.huntsPlayers(10));
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 40 != 0 || !level.isBrightOutside() || this.isPersistenceRequired() || this.hasCustomName() || level.getNearestPlayer(this, WATCHED) != null) return;
        level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY(0.5), this.getZ(), 30, 0.6, 0.8, 0.6, 0.05);
        this.discard();
    }

    @Override
    protected boolean landBite(ServerLevel level, LivingEntity target) {
        if (!super.landBite(level, target)) return false;
        SeaEffects.shock(target, 100, 1, this);
        return true;
    }

    /** Deitado na corrente, sem embicar: os tentáculos pendem retos. */
    @Override
    protected boolean tilts() {
        return false;
    }
}
