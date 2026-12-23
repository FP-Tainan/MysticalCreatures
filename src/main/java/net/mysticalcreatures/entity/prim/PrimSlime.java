package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** As duas gosmas do Primitive Mobs: pulam, incham e se dividem como a gosma do jogo. */
public abstract class PrimSlime extends PrimCreature {
    private static final EntityDataAccessor<Integer> SIZE = SynchedEntityData.defineId(PrimSlime.class, EntityDataSerializers.INT);
    private float targetSquish, squish, oSquish;
    private boolean wasOnGround;

    protected PrimSlime(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Hop(this);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SIZE, 1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Floating(this));
        this.goalSelector.addGoal(3, new Wander(this));
        this.goalSelector.addGoal(5, new KeepHopping(this));
    }

    public int size() {
        return this.entityData.get(SIZE);
    }

    /** Muda o tamanho, e com ele a vida e a pressa. */
    public void setSize(int size, boolean heal) {
        int actual = Math.clamp(size, 1, 127);
        this.entityData.set(SIZE, actual);
        this.reapplyPosition();
        this.refreshDimensions();
        this.base(Attributes.MAX_HEALTH, this.healthFor(actual));
        this.base(Attributes.MOVEMENT_SPEED, 0.2F + 0.1F * actual);
        this.base(Attributes.ATTACK_DAMAGE, actual);
        if (heal) this.setHealth(this.getMaxHealth());
        this.xpReward = actual;
    }

    protected double healthFor(int size) {
        return size * size;
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return this.getType().getDimensions().scale(this.size());
    }

    @Override
    public void refreshDimensions() {
        double x = this.getX(), y = this.getY(), z = this.getZ();
        super.refreshDimensions();
        this.setPos(x, y, z);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        if (SIZE.equals(accessor)) this.refreshDimensions();
        super.onSyncedDataUpdated(accessor);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setSize(1 << this.bornSize(difficulty), true);
        return data;
    }

    /** 0, 1 ou 2: gosma de 1, 2 ou 4. */
    protected int bornSize(DifficultyInstance difficulty) {
        int step = this.random.nextInt(3);
        return step < 2 && this.random.nextFloat() < 0.5F * difficulty.getSpecialMultiplier() ? step + 1 : step;
    }

    // ---------------------------------------------------------------- o pulo

    protected abstract ParticleOptions droplet();

    @Override
    public void tick() {
        this.oSquish = this.squish;
        this.squish += (this.targetSquish - this.squish) * 0.5F;
        super.tick();
        if (this.onGround() && !this.wasOnGround) {
            if (this.level().isClientSide()) {
                float radius = this.getBbWidth();
                for (int i = 0; i < this.size() * 8; i++) {
                    float turn = this.random.nextFloat() * Mth.TWO_PI, reach = (this.random.nextFloat() * 0.5F + 0.5F) * radius;
                    this.level().addParticle(this.droplet(), this.getX() + Mth.sin(turn) * reach, this.getY(), this.getZ() + Mth.cos(turn) * reach, 0.0, 0.0, 0.0);
                }
            }
            this.playSound(this.size() == 1 ? SoundEvents.SLIME_SQUISH_SMALL : SoundEvents.SLIME_SQUISH, this.getSoundVolume(), ((this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F) / 0.8F);
            this.targetSquish = -0.5F;
        } else if (!this.onGround() && this.wasOnGround) {
            this.targetSquish = 1.0F;
        }
        this.wasOnGround = this.onGround();
        this.targetSquish *= 0.6F;
    }

    protected int hopDelay() {
        return this.random.nextInt(20) + 10;
    }

    /** O pulo de quem persegue; o comum é o de sempre. */
    protected void hop(boolean chasing) {
        this.getJumpControl().jump();
        this.playSound(this.size() == 1 ? SoundEvents.SLIME_JUMP_SMALL : SoundEvents.SLIME_JUMP, this.getSoundVolume(), ((this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F) * (this.size() == 1 ? 1.4F : 0.8F));
    }

    /** Pula menos vezes que as outras quando persegue; a do jogo pula três vezes mais. */
    protected boolean hurries() {
        return true;
    }

    protected boolean resting() {
        return false;
    }

    @Override
    public void jumpFromGround() {
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.x, this.getJumpPower(), motion.z);
        this.needsSync = true;
    }

    // ---------------------------------------------------------------- a divisão

    /** Um pedaço da gosma morta, já do tamanho certo; quem precisa passa adiante o que tem. */
    protected void onSplit(PrimSlime piece) {}

    @Override
    public void remove(Entity.RemovalReason reason) {
        int size = this.size();
        if (!this.level().isClientSide() && !this.isRemoved() && size > 1 && this.isDeadOrDying()) {
            float spread = this.getBbWidth() / 2.0F;
            for (int i = 0, count = 2 + this.random.nextInt(3); i < count; i++) {
                if (!(this.getType().create(this.level(), EntitySpawnReason.TRIGGERED) instanceof PrimSlime piece)) continue;
                if (this.hasCustomName()) piece.setCustomName(this.getCustomName());
                if (this.isPersistenceRequired()) piece.setPersistenceRequired();
                piece.setNoAi(this.isNoAi());
                this.onSplit(piece);
                piece.setSize(size / 2, true);
                piece.snapTo(this.getX() + (i % 2 - 0.5F) * spread, this.getY() + 0.5, this.getZ() + (i / 2 - 0.5F) * spread, this.random.nextFloat() * 360.0F, 0.0F);
                this.level().addFreshEntity(piece);
            }
        }
        super.remove(reason);
    }

    // ---------------------------------------------------------------- o resto

    @Override
    protected float getSoundVolume() {
        return 0.4F * this.size();
    }

    @Override
    public int getMaxHeadXRot() {
        return 0;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.size() == 1 ? SoundEvents.SLIME_HURT_SMALL : SoundEvents.SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return this.size() == 1 ? SoundEvents.SLIME_DEATH_SMALL : SoundEvents.SLIME_DEATH;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Size", this.size() - 1);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setSize(input.getIntOr("Size", 0) + 1, false);
        this.setHealth(input.getFloatOr("Health", this.getMaxHealth()));
    }

    /** O achatado do pulo: a largura cresce o que a altura perde. */
    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        float size = this.size(), flat = Mth.lerp(partialTick, this.oSquish, this.squish) / (size * 0.5F + 1.0F), wide = 1.0F / (flat + 1.0F);
        look.width = wide * size;
        look.tall = size / wide;
        look.translucent = true;
    }

    // ---------------------------------------------------------------- as metas da gosma

    protected static final class Hop extends MoveControl<PrimSlime> {
        private float turn;
        private int delay;
        private boolean chasing;

        Hop(PrimSlime slime) {
            super(slime);
            this.turn = 180.0F * slime.getYRot() / Mth.PI;
        }

        void direct(float turn, boolean chasing) {
            this.turn = turn;
            this.chasing = chasing;
        }

        void push(double speed) {
            this.speedModifier = speed;
            this.operation = Operation.MOVE_TO;
        }

        @Override
        public void tick() {
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), this.turn, 90.0F));
            this.mob.yHeadRot = this.mob.yBodyRot = this.mob.getYRot();
            if (this.operation != Operation.MOVE_TO || this.mob.resting()) {
                this.mob.setZza(0.0F);
                return;
            }
            this.operation = Operation.WAIT;
            float speed = (float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
            if (!this.mob.onGround()) {
                this.mob.setSpeed(speed);
            } else if (this.delay-- <= 0) {
                this.mob.setSpeed(speed);
                this.delay = this.mob.hopDelay();
                if (this.chasing && this.mob.hurries()) this.delay /= 3;
                this.mob.hop(this.chasing);
            } else {
                this.mob.xxa = this.mob.zza = 0.0F;
                this.mob.setSpeed(0.0F);
            }
        }
    }

    protected final Hop hopControl() {
        return (Hop) this.moveControl;
    }

    private static final class Floating extends Goal {
        private final PrimSlime slime;

        Floating(PrimSlime slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.JUMP, Goal.Flag.MOVE));
            slime.getNavigation().setCanFloat(true);
        }

        @Override
        public boolean canUse() {
            return this.slime.isInWater() || this.slime.isInLava();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.slime.random.nextFloat() < 0.8F) this.slime.getJumpControl().jump();
            this.slime.hopControl().push(1.2);
        }
    }

    private static final class Wander extends Goal {
        private final PrimSlime slime;
        private float turn;
        private int next;

        Wander(PrimSlime slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.slime.getTarget() == null && !this.slime.resting() && (this.slime.onGround() || this.slime.isInWater() || this.slime.isInLava() || this.slime.hasEffect(MobEffects.LEVITATION));
        }

        @Override
        public void tick() {
            if (--this.next <= 0) {
                this.next = this.adjustedTickDelay(40 + this.slime.random.nextInt(60));
                this.turn = this.slime.random.nextInt(360);
            }
            this.slime.hopControl().direct(this.turn, false);
        }
    }

    private static final class KeepHopping extends Goal {
        private final PrimSlime slime;

        KeepHopping(PrimSlime slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.JUMP, Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !this.slime.isPassenger();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.slime.hopControl().push(1.0);
        }
    }

    /** Vira para o alvo e pula na direção dele. */
    protected static final class Chase extends Goal {
        private final PrimSlime slime;
        private final java.util.function.BooleanSupplier when;

        Chase(PrimSlime slime, java.util.function.BooleanSupplier when) {
            this.slime = slime;
            this.when = when;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.when.getAsBoolean();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Entity goal = this.slime.chased();
            if (goal == null) return;
            this.slime.lookAt(goal, 10.0F, 10.0F);
            this.slime.hopControl().direct(this.slime.getYRot(), true);
        }
    }

    /** Atrás de quem ela pula: o alvo ou o dono. */
    protected @Nullable Entity chased() {
        return this.getTarget();
    }
}
