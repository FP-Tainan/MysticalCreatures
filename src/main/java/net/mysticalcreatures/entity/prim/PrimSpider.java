package net.mysticalcreatures.entity.prim;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O que a mãe e os filhotes têm de aranha: escalam, não se prendem na teia nem se envenenam, e na claridade ficam mansos. */
public abstract class PrimSpider extends PrimCreature {
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(PrimSpider.class, EntityDataSerializers.BOOLEAN);

    protected PrimSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CLIMBING, false);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) this.entityData.set(CLIMBING, this.horizontalCollision);
    }

    public boolean isClimbing() {
        return this.entityData.get(CLIMBING);
    }

    @Override
    public boolean onClimbable() {
        return this.isClimbing();
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
        if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, speedMultiplier);
    }

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        return !effect.is(MobEffects.POISON) && super.addEffect(effect, source);
    }

    /** No difícil, às vezes nasce veloz, forte, com regeneração ou invisível. */
    protected final void gift(ServerLevelAccessor level, DifficultyInstance difficulty) {
        if (level.getDifficulty() != Difficulty.HARD || this.random.nextFloat() >= 0.1F * difficulty.getSpecialMultiplier()) return;
        int pick = this.random.nextInt(5);
        this.addEffect(new MobEffectInstance(pick <= 1 ? MobEffects.SPEED : pick == 2 ? MobEffects.STRENGTH : pick == 3 ? MobEffects.REGENERATION : MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SPIDER_STEP, 0.15F, 1.0F);
    }

    /** Na claridade, a cada tick, uma chance em cem de desistir da presa. */
    protected static final class Bite extends MeleeAttackGoal {
        Bite(PrimSpider spider) {
            super(spider, 1.0, true);
        }

        private boolean calmed() {
            return this.mob.getLightLevelDependentMagicValue() >= 0.5F && this.mob.getRandom().nextInt(100) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.calmed()) {
                this.mob.setTarget(null);
                return false;
            }
            return super.canContinueToUse();
        }
    }

    protected static final class DarkHunt<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
        DarkHunt(PrimSpider spider, Class<T> prey) {
            super(spider, prey, true);
        }

        @Override
        public boolean canUse() {
            return this.mob.getLightLevelDependentMagicValue() < 0.5F && super.canUse();
        }
    }
}
