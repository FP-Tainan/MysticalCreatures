package net.mysticalcreatures.entity.sea;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A megastar, estrela-do-mar de quatro blocos de ponta a ponta: anda pelo fundo e fecha os braços em quem pisa nela. */
public final class Megastar extends SeaCreature {
    private int rest;

    public Megastar(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.crawls();
    }

    @Override
    protected boolean livesOnTheFloor() {
        return true;
    }

    @Override
    protected String pose() {
        return this.creeping();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Crawl(1.0, 80));
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.MEGASTAR_ATTACK;
    }

    @Override
    protected int biteTick() {
        return 8;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) {
            this.rest--;
            return;
        }
        LivingEntity near = null;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.2), other -> other instanceof Player ? huntable(other) : other instanceof SeaSludge && other.isAlive())) near = other;
        this.setTarget(near);
        if (near == null) return;
        this.rest = 30;
        this.navigation.stop();
        this.doHurtTarget(level, near);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.TURTLE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.TURTLE_DEATH;
    }
}
