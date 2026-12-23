package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O olho do vazio: sente o jogador através da parede e o encara com um raio; ao fim dele vêm o dano (se o vê) e três maldições. */
public class VoidEye extends PrimCreature {
    public static final int STARE = 75;
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(VoidEye.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SEES = SynchedEntityData.defineId(VoidEye.class, EntityDataSerializers.BOOLEAN);
    private int stare;

    public VoidEye(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.base(Attributes.FLYING_SPEED, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VICTIM, 0);
        builder.define(SEES, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Gaze(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomFlyingGoal(this, 0.5));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(0, new Sense(this));
    }

    /** Quem ele encara, nos dois lados; {@code null} sem ninguém. */
    public @Nullable LivingEntity victim() {
        int id = this.entityData.get(VICTIM);
        return id != 0 && this.level().getEntity(id) instanceof LivingEntity living ? living : null;
    }

    public boolean sees() {
        return this.entityData.get(SEES);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (VICTIM.equals(accessor)) this.stare = 0;
    }

    @Override
    public void aiStep() {
        LivingEntity victim = this.victim();
        if (this.level().isClientSide()) {
            if (victim != null && this.stare < STARE) this.stare++;
            this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.5, this.getZ(), 0.0, 0.0, 0.0);
        } else {
            this.entityData.set(SEES, victim != null && this.hasLineOfSight(victim));
        }
        if (victim != null) this.setYRot(this.yHeadRot);
        super.aiStep();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        // o que fura a armadura o faz fugir
        if (hurt && this.isAlive() && source.is(DamageTypeTags.BYPASSES_ARMOR) && this.random.nextInt(5) != 0) this.blink(level);
        return hurt;
    }

    private void blink(ServerLevel level) {
        Vec3 from = this.position();
        for (int i = 0; i < 16; i++) {
            double x = from.x + (this.random.nextDouble() - 0.5) * 16.0, y = from.y + this.random.nextInt(32) - 16, z = from.z + (this.random.nextDouble() - 0.5) * 16.0;
            if (!this.randomTeleport(x, y, z, true, state -> false)) continue;
            level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, this.getSoundSource(), 1.0F, 1.0F);
            this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
            return;
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return primSound("void_eye_idle");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDERMITE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDER_EYE_DEATH;
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        LivingEntity victim = this.victim();
        look.danger = victim != null;
        if (victim == null) return;
        look.sees = this.sees();
        look.charge = Math.min(1.0F, (this.stare + partialTick) / STARE);
        look.beam = victim.getPosition(partialTick).add(0.0, victim.getBbHeight() * 0.5, 0.0).subtract(this.getEyePosition(partialTick));
    }

    /** O jogador mais perto a 18 blocos, com ou sem parede no meio. */
    private static final class Sense extends TargetGoal {
        private @Nullable Player found;

        Sense(VoidEye eye) {
            super(eye, false);
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (this.mob.getRandom().nextInt(5) != 0) return false;
            this.found = null;
            for (Player player : this.mob.level().players()) {
                if (!huntable(player) || !this.mob.canAttack(player) || player.distanceToSqr(this.mob) > 324.0) continue;
                if (this.found == null || player.distanceToSqr(this.mob) < this.found.distanceToSqr(this.mob)) this.found = player;
            }
            return this.found != null;
        }

        @Override
        public void start() {
            this.mob.setTarget(this.found);
            super.start();
        }
    }

    private static final class Gaze extends Goal {
        private final VoidEye eye;
        private int time;

        Gaze(VoidEye eye) {
            this.eye = eye;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        /** Cada vítima só tem um olho em cima de si. */
        @Override
        public boolean canUse() {
            LivingEntity target = this.eye.getTarget();
            if (!huntable(target)) return false;
            for (VoidEye other : this.eye.level().getEntitiesOfClass(VoidEye.class, this.eye.getBoundingBox().inflate(20.0))) {
                if (other != this.eye && other.entityData.get(VICTIM) == target.getId()) return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return huntable(this.eye.getTarget());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.time = -10;
            this.eye.getNavigation().stop();
        }

        @Override
        public void stop() {
            this.eye.entityData.set(VICTIM, 0);
            this.eye.setTarget(null);
        }

        @Override
        public void tick() {
            LivingEntity target = this.eye.getTarget();
            if (target == null || !(this.eye.level() instanceof ServerLevel level)) return;
            this.eye.getNavigation().stop();
            this.eye.setDeltaMovement(this.eye.getDeltaMovement().scale(0.8));
            this.eye.getLookControl().setLookAt(target, 90.0F, 90.0F);
            if (++this.time == 0) {
                this.eye.playSound(SoundEvents.GUARDIAN_ATTACK, 1.0F, 1.0F);
                this.eye.entityData.set(VICTIM, target.getId());
            } else if (this.time >= STARE) {
                if (this.eye.hasLineOfSight(target)) target.hurtServer(level, this.eye.damageSources().indirectMagic(this.eye, this.eye), (float) this.eye.getAttributeValue(Attributes.ATTACK_DAMAGE));
                target.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 240), this.eye);
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 240), this.eye);
                target.addEffect(new MobEffectInstance(MobEffects.HUNGER, 240), this.eye);
                this.eye.setTarget(null);
            }
        }
    }
}
