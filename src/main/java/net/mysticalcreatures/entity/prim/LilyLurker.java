package net.mysticalcreatures.entity.prim;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O peixe-vitória do pântano: finge ser uma folha de lírio na superfície, firme o bastante para pisar, e acorda com quem chega. */
public class LilyLurker extends PrimCreature {
    private static final EntityDimensions HIDDEN_SIZE = EntityDimensions.scalable(0.5F, 0.98F).withEyeHeight(0.25F);
    private static final EntityDataAccessor<Boolean> DISGUISED = SynchedEntityData.defineId(LilyLurker.class, EntityDataSerializers.BOOLEAN);
    /** Tempo sem presa na água, até se esconder; e tempo fora dela. */
    private int calm, dry;

    public LilyLurker(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DISGUISED, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return !LilyLurker.this.isDisguised() && super.canUse();
            }
        });
        this.goalSelector.addGoal(3, new RandomSwimmingGoal(this, 1.0, 40) {
            @Override
            public boolean canUse() {
                return !LilyLurker.this.isDisguised() && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 6.0F) {
            @Override
            public boolean canUse() {
                return !LilyLurker.this.isDisguised() && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new Awake<>(this, Player.class));
        this.targetSelector.addGoal(3, new Awake<>(this, Squid.class));
    }

    /** Escondido, só acorda com quem encosta. */
    private static final class Awake<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
        Awake(LilyLurker mob, Class<T> prey) {
            super(mob, prey, false);
        }

        @Override
        public boolean canUse() {
            return !((LilyLurker) this.mob).isDisguised() && super.canUse();
        }
    }

    public boolean isDisguised() {
        return this.entityData.get(DISGUISED);
    }

    public void setDisguised(boolean disguised) {
        this.entityData.set(DISGUISED, disguised);
        this.setNoGravity(disguised);
        this.calm = 0;
        if (disguised) this.getNavigation().stop();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DISGUISED.equals(accessor)) this.refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return this.isDisguised() ? HIDDEN_SIZE : super.getDefaultDimensions(pose);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        this.setDisguised(true);
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    /** Quanta água há acima do pé dele, até dois blocos. */
    private double waterAbove() {
        BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
        double surface = this.getY();
        for (int i = 0; i < 4 && !this.level().getFluidState(pos).isEmpty(); i++) {
            surface = pos.getY() + this.level().getFluidState(pos).getHeight(this.level(), pos);
            pos.move(0, 1, 0);
        }
        return surface - this.getY();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || !this.isAlive()) return;
        if (this.isDisguised()) this.hide(level);
        else if (this.isInWater()) {
            this.dry = 0;
            if (this.getTarget() != null) this.calm = 0;
            else if (++this.calm > 250) this.setDisguised(true);
        } else if (++this.dry > 100) {
            this.dry = 80;
            this.hurtServer(level, this.damageSources().drown(), 3.0F);
            if (this.onGround()) {
                this.setDeltaMovement((this.random.nextFloat() - 0.5) * 0.4, 0.4, (this.random.nextFloat() - 0.5) * 0.4);
                this.needsSync = true;
            }
        }
    }

    private void hide(ServerLevel level) {
        if (!this.isInWater() || this.getTarget() != null && this.getTarget().isAlive()) {
            this.setDisguised(false);
            return;
        }
        // sobe até a folha ficar na flor d'água
        this.setDeltaMovement(0.0, this.waterAbove() > 1.0 ? 0.05 : 0.0, 0.0);
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(1.0), other -> other != this && !(other instanceof LilyLurker) && huntable(other))) {
            this.setDisguised(false);
            this.setTarget(near);
            return;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) && this.isInWater()) return false;
        if (this.isDisguised()) this.setDisguised(false);
        return super.hurtServer(level, source, damage);
    }

    /** Dá para pisar na folha. */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return this.isDisguised() && this.isAlive();
    }

    @Override
    public boolean isPushable() {
        return !this.isDisguised() && super.isPushable();
    }

    @Override
    protected boolean isImmobile() {
        return this.isDisguised() || super.isImmobile();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GENERIC_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GENERIC_DEATH;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Disguised", this.isDisguised());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setDisguised(input.getBooleanOr("Disguised", false));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.disguised = this.isDisguised();
        look.block = Blocks.LILY_PAD.defaultBlockState();
    }
}
