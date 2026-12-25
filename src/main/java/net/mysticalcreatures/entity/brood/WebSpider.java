package net.mysticalcreatures.entity.brood;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.small.SmallCreature;
import org.jspecify.annotations.Nullable;

/**
 * As aranhas do Spider Overhaul e a do Realistic Spider. O que elas têm da do jogo: escalam parede, caçam no escuro, saltam na presa, não se
 * prendem na teia nem se envenenam. Cada espécie soma o que a picada dela passa e o truque dela.
 */
public abstract class WebSpider extends SmallCreature {
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(WebSpider.class, EntityDataSerializers.BOOLEAN);

    protected WebSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CLIMBING, false);
    }

    /** O que cada uma exige do lugar além da regra de luz, só para nascer sozinha. */
    public static boolean mayBeBorn(Kind kind, ServerLevelAccessor level, BlockPos pos) {
        return switch (kind.ice) {
            case CAVERN_SPIDER -> !level.canSeeSky(pos);
            case SCULK_SPIDER -> SculkSpider.mayBeBorn(level, pos);
            default -> true;
        };
    }

    // ---------------------------------------------------------------- objetivos

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(3, new LeapAtTargetGoal(this, this.leap()));
        this.goalSelector.addGoal(4, new Bite(this, 1.0));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        if (!this.hunts()) return;
        this.targetSelector.addGoal(2, new DarkHunt<>(this, Player.class));
        this.targetSelector.addGoal(3, new DarkHunt<>(this, IronGolem.class));
    }

    /** A altura do salto na presa. */
    protected float leap() {
        return 0.4F;
    }

    /** Ataca quem passa no escuro, e não só quem a fere. */
    protected boolean hunts() {
        return true;
    }

    /** O que a picada faz além do dano. */
    protected void bite(ServerLevel level, LivingEntity victim) {}

    /** O gesto da picada. */
    protected MowzAnim jab() {
        return MowzAnim.SPIDER_ATTACK;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.animate(this.jab());
        boolean hit = this.landHit(level, target);
        if (hit && target instanceof LivingEntity victim) this.bite(level, victim);
        return hit;
    }

    // ---------------------------------------------------------------- corpo de aranha

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) this.entityData.set(CLIMBING, this.horizontalCollision);
    }

    @Override
    public boolean onClimbable() {
        return this.entityData.get(CLIMBING);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
        if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, speedMultiplier);
    }

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        return !effect.is(MobEffects.POISON) && !effect.is(BroodEffects.WEBBED) && super.addEffect(effect, source);
    }

    /** As montarias não se machucam ao cair; as aranhas, sim. */
    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        int harm = this.calculateFallDamage(distance, multiplier);
        if (harm <= 0) return false;
        this.playSound(harm > 4 ? this.getFallSounds().big() : this.getFallSounds().small(), 1.0F, 1.0F);
        this.hurt(source, harm);
        return true;
    }

    // ---------------------------------------------------------------- voz

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SPIDER_STEP, 0.15F, 1.0F);
    }

    // ---------------------------------------------------------------- a caça

    /** Na claridade, a cada tick, uma chance em cem de desistir da presa. */
    protected static class Bite extends MeleeAttackGoal {
        Bite(WebSpider spider, double speed) {
            super(spider, speed, true);
        }

        @Override
        public boolean canContinueToUse() {
            if (this.mob.getLightLevelDependentMagicValue() >= 0.5F && this.mob.getRandom().nextInt(100) == 0) {
                this.mob.setTarget(null);
                return false;
            }
            return super.canContinueToUse();
        }
    }

    protected static final class DarkHunt<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
        DarkHunt(WebSpider spider, Class<T> prey) {
            super(spider, prey, true);
        }

        @Override
        public boolean canUse() {
            return this.mob.getLightLevelDependentMagicValue() < 0.5F && super.canUse();
        }
    }
}
