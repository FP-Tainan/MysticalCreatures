package net.mysticalcreatures.entity.prim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O mímico do baú: sai de um baú marcado, persegue aos pulos e mastiga; um em cada dez vem com pavio aceso. */
public class ChestMimic extends PrimCreature {
    public static final int FUSE = 40;
    private static final EntityDataAccessor<Boolean> FUSED = SynchedEntityData.defineId(ChestMimic.class, EntityDataSerializers.BOOLEAN);
    private int fuse;
    /** O abrir e fechar da tampa enquanto anda. */
    private float jaw, oJaw;

    public ChestMimic(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FUSED, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public boolean isFused() {
        return this.entityData.get(FUSED);
    }

    /** Este não morde: para, solta fumaça e explode. */
    public void lightFuse() {
        this.entityData.set(FUSED, true);
    }

    @Override
    public void tick() {
        super.tick();
        this.oJaw = this.jaw;
        this.jaw += this.isNoAi() ? 0.0F : 0.36F;
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || this.isNoAi()) return;
        if (this.isFused()) {
            this.getNavigation().stop();
            if (this.fuse == 0) this.playSound(SoundEvents.CREEPER_PRIMED, 1.0F, 0.5F);
            this.puff(ParticleTypes.SMOKE, 2);
            if (++this.fuse >= FUSE) {
                this.dead = true;
                level.explode(this, this.getX(), this.getY(), this.getZ(), 2.0F, Level.ExplosionInteraction.MOB);
                this.discard();
            }
            return;
        }
        // anda aos pulos
        if (this.onGround() && this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4 && !this.getNavigation().isDone()) {
            this.setDeltaMovement(this.getDeltaMovement().x, this.horizontalCollision ? 0.5 : 0.4, this.getDeltaMovement().z);
            this.needsSync = true;
        }
    }

    @Override
    protected boolean isImmobile() {
        return this.isFused() || super.isImmobile();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return super.causeFallDamage(Math.max(0.0, distance - 1.0), multiplier, source);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CHEST_OPEN;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.CHEST_CLOSE;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isFused() && super.canAttack(target);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Explosive", this.isFused());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(FUSED, input.getBooleanOr("Explosive", false));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.clock = Mth.lerp(partialTick, this.oJaw, this.jaw);
        look.pitch = this.onGround() || this.isNoAi() ? 0.0F : Math.clamp((float) this.getDeltaMovement().y * 70.0F, -45.0F, 45.0F);
        look.danger = this.isFused();
    }

    /** O bloco onde ele estava escondido. */
}
