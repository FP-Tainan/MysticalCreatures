package net.mysticalcreatures.entity.ice;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** O carniçal: corre, rasga com as duas garras e escancara a boca quando fareja alguém. */
public class DreadGhoul extends Dread {
    public DreadGhoul(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        this.roam(5, 1.0);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(3));
        this.resize(0.9F + this.random.nextFloat() * 0.3F);
        return data;
    }

    /** A boca abre aos poucos enquanto ele persegue alguém: 0 fechada, 1 entreaberta, 2 escancarada. */
    @Override
    protected void tickBody() {
        this.leans.toward(Lean.STARE, this.isAggressive(), 1.0F, 20.0F);
    }

    public final int mouth() {
        float open = this.lean(Lean.STARE);
        return open >= 14.0F ? 2 : open >= 7.0F ? 1 : 0;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.idle()) this.animate(MowzAnim.DREAD_SLASH);
        return true;
    }

    /** Uma garra e depois a outra. */
    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        LivingEntity target = this.getTarget();
        if (anim != MowzAnim.DREAD_SLASH || tick != 9 && tick != 19 || target == null) return;
        if (this.distanceToSqr(target) > 9.0 || this.isDeadOrDying()) return;
        if (tick == 19) target.damageCooldownTime = 0;
        this.bite(level, target, 1.0F);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("dread_ghoul_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ZOMBIE_VILLAGER_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.ZOMBIE_VILLAGER_DEATH;
    }
}
