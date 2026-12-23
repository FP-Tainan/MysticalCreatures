package net.mysticalcreatures.entity.fangs;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import org.jspecify.annotations.Nullable;

/**
 * A owlbear e a shrike, e o filhote de cada uma (a variante 1, que no original é outra criatura). No chão correm atrás do
 * alvo; se ele foge ou não há caminho, levantam voo. A owlbear mergulha em cima e atordoa; a shrike sopra uma nevasca e
 * atira penas em leque. O filhote domado cresce e continua do dono.
 */
public class Owlbear extends FangCreature {
    public static final int CUB = 1;
    public static final int SWIPE_HIT = 15, CLAW_HIT = 18, SWING = 25, HOWL = 30, HOWL_COOLDOWN = 600, GROW_TICKS = 24000;
    static final double REACH = 4.0, HIT_REACH = 5.5, CHASE = 1.3;
    static final int NO_PATH = 50, DIVE_COOLDOWN = 100, DIVE_MAX = 40;
    public static final int BLIZZARD_TICKS = 60;
    private static final int NAPPING = 1, FLYING = 2, FLAPPING = 4, STORM = 8;
    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Owlbear.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> COLLAR = SynchedEntityData.defineId(Owlbear.class, EntityDataSerializers.INT);
    private int howlCooldown, flapTicks, growth, cubs;
    /** Sem caminho até o alvo: levanta voo. */
    private boolean mustFly;
    private boolean diving;
    private @Nullable LivingEntity victim;
    private @Nullable UUID parent;

    public Owlbear(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte) 0);
        builder.define(COLLAR, DyeColor.RED.getId());
    }

    public boolean isShrike() {
        return kind().fang == Kind.Fang.SHRIKE;
    }

    private boolean flag(int bit) {
        return (this.entityData.get(STATE) & bit) != 0;
    }

    private void setFlag(int bit, boolean on) {
        byte old = this.entityData.get(STATE);
        this.entityData.set(STATE, (byte) (on ? old | bit : old & ~bit));
    }

    /** Dormindo por conta própria (o que o dono manda sentar é outra coisa). */
    public boolean isNapping() {
        return this.flag(NAPPING);
    }

    public void setNapping(boolean napping) {
        this.setFlag(NAPPING, napping);
    }

    @Override
    public boolean isFlying() {
        return this.flag(FLYING);
    }

    void setFlying(boolean flying) {
        this.setFlag(FLYING, flying);
        this.setNoGravity(flying);
        if (!flying) this.setFlag(FLAPPING, false);
    }

    public boolean isFlapping() {
        return this.flag(FLAPPING);
    }

    /** Soprando a nevasca. */
    public boolean isStorming() {
        return this.flag(STORM);
    }

    public DyeColor collar() {
        return DyeColor.byId(this.entityData.get(COLLAR));
    }

    // ---------------------------------------------------------------- filhote

    public boolean isCub() {
        return this.getVariant() == CUB;
    }

    @Override
    public boolean isBaby() {
        return this.isCub();
    }

    /** O ovo usado num adulto faz um filhote dele. */
    @Override
    public void setBaby(boolean baby) {
        this.setVariant(baby ? CUB : 0);
    }

    @Override
    protected void onOffspringSpawnedFromEgg(Player spawner, Mob offspring) {
        if (offspring instanceof Owlbear cub) cub.setParent(this);
    }

    /** A variante é a idade: troca o tamanho, os atributos e as metas. */
    @Override
    public void setVariant(int variant) {
        boolean changed = variant != this.getVariant();
        super.setVariant(variant);
        if (!changed) return;
        this.refreshDimensions();
        if (!(this.level() instanceof ServerLevel)) return;
        Kind kind = kind();
        boolean cub = this.isCub();
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(cub ? 12.0 : kind.health);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(cub ? 0.25 : kind.speed);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(cub ? 1.0 : kind.damage);
        this.getAttribute(Attributes.ARMOR).setBaseValue(cub ? 0.0 : kind.armor);
        this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(cub ? 0.0 : kind.knockbackResistance);
        this.setHealth(this.getMaxHealth());
        this.goalSelector.removeAllGoals(goal -> true);
        this.targetSelector.removeAllGoals(goal -> true);
        this.registerGoals();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (VARIANT.equals(accessor)) this.refreshDimensions();
    }

    @Override
    public float getAgeScale() {
        return 1.0F;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return this.isCub() ? EntityDimensions.scalable(0.9F, 0.9F) : super.getDefaultDimensions(pose);
    }

    public void setParent(@Nullable Owlbear parent) {
        this.parent = parent == null ? null : parent.getUUID();
    }

    public @Nullable Owlbear parent() {
        return this.parent != null && this.level() instanceof ServerLevel level && level.getEntity(this.parent) instanceof Owlbear owlbear && owlbear.isAlive() ? owlbear : null;
    }

    /** Vira adulta, do mesmo dono e com o mesmo nome. */
    public void growUp() {
        this.growth = 0;
        this.parent = null;
        this.setNapping(false);
        this.setVariant(0);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData group = super.finalizeSpawn(level, difficulty, reason, data);
        if (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION) {
            float roll = this.random.nextFloat();
            this.cubs = roll < 0.05F ? 2 : roll < 0.35F ? 1 : 0;
        }
        return group;
    }

    /** Põe um filhote desta adulta no chão ao lado. */
    public @Nullable Owlbear spawnCub(ServerLevel level) {
        if (!(this.getType().create(level, EntitySpawnReason.BREEDING) instanceof Owlbear cub)) return null;
        cub.setVariant(CUB);
        cub.setParent(this);
        cub.snapTo(this.getX() + this.random.nextGaussian() * 0.6, this.getY(), this.getZ() + this.random.nextGaussian() * 0.6, this.random.nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(cub);
        return cub;
    }

    // ---------------------------------------------------------------- metas

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        if (this.isCub()) {
            this.goalSelector.addGoal(1, new PanicGoal(this, 2.0));
            this.goalSelector.addGoal(2, new PetGoals.Sit(this));
            this.goalSelector.addGoal(3, new Nestle(this));
            this.goalSelector.addGoal(4, new PetGoals.Follow(this, 1.2, 8.0F, 3.0F));
            this.goalSelector.addGoal(5, new Trail(this));
            this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0));
            this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
            this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
            return;
        }
        this.goalSelector.addGoal(1, new PetGoals.Sit(this));
        if (this.isShrike()) {
            this.goalSelector.addGoal(1, new Storm(this));
            this.goalSelector.addGoal(2, new Feathers(this));
        } else {
            this.goalSelector.addGoal(1, new Swoop(this));
        }
        this.goalSelector.addGoal(3, new Maul(this));
        this.goalSelector.addGoal(4, new Nap(this));
        this.goalSelector.addGoal(4, new PetGoals.Follow(this, 1.2, 5.0F, 2.0F));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new Hunt(this));
    }

    /** Caça jogadores; dormindo, só acorda com quem chega a 6 blocos sem se agachar. */
    private static final class Hunt extends NearestAttackableTargetGoal<Player> {
        private final Owlbear owlbear;

        Hunt(Owlbear owlbear) {
            super(owlbear, Player.class, false);
            this.owlbear = owlbear;
        }

        @Override
        public boolean canUse() {
            if (this.owlbear.isTame()) return false;
            if (!this.owlbear.isNapping()) return super.canUse();
            Player near = this.owlbear.nearestPrey(6.0);
            this.target = near != null && !near.isCrouching() ? near : null;
            return this.target != null;
        }
    }

    /** Corre até o alvo, uiva e bate. Sem caminho por um tempo, chama o voo. */
    private static final class Maul extends CombatGoal {
        private final Owlbear owlbear;
        private int cooldown, stuck, noPath;

        Maul(Owlbear owlbear) {
            super(owlbear);
            this.owlbear = owlbear;
        }

        @Override
        public boolean canUse() {
            return !this.owlbear.isFlying() && super.canUse();
        }

        @Override
        public void stop() {
            this.owlbear.setRunning(false);
            this.owlbear.getNavigation().stop();
            this.stuck = this.noPath = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = this.owlbear.getTarget();
            if (this.cooldown > 0) this.cooldown--;
            if (target == null) return;
            this.owlbear.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.owlbear.acting()) {
                this.owlbear.setRunning(false);
                if (this.owlbear.acting(Action.ROAR)) this.owlbear.getNavigation().stop();
                return;
            }
            if (this.owlbear.howlCooldown <= 0) {
                this.owlbear.howl();
                return;
            }
            if (this.owlbear.getNavigation().isStuck()) {
                this.stuck++;
                if (this.owlbear.onGround()) this.owlbear.getJumpControl().jump();
                if (this.stuck % 20 == 0) this.owlbear.getNavigation().moveTo(target, CHASE);
            } else {
                this.stuck = 0;
            }
            if (this.owlbear.distanceTo(target) <= REACH && this.owlbear.hasLineOfSight(target)) {
                this.owlbear.setRunning(false);
                this.owlbear.getNavigation().stop();
                this.noPath = 0;
                if (this.cooldown <= 0) {
                    this.cooldown = 15;
                    this.owlbear.swing(target);
                }
                return;
            }
            this.owlbear.setRunning(true);
            this.owlbear.getNavigation().moveTo(target, CHASE);
            if (this.owlbear.getNavigation().isInProgress() && !this.owlbear.getNavigation().isStuck()) {
                this.noPath = 0;
            } else if (++this.noPath >= NO_PATH) {
                this.owlbear.mustFly = true;
                this.noPath = 0;
            }
        }
    }

    /** Quanto o voo acelera por tick na direção pedida, e o corpo vira para onde vai. */
    void flyTo(double x, double y, double z, double speed) {
        Vec3 way = new Vec3(x - this.getX(), y - this.getY(), z - this.getZ());
        double distance = way.length();
        if (distance < 0.5) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.5));
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().add(way.scale(speed * 0.05 / distance)));
        this.turnTo(this.getDeltaMovement());
    }

    private void turnTo(Vec3 way) {
        if (way.horizontalDistanceSqr() <= 1.0E-6) return;
        this.setYRot(-((float) Mth.atan2(way.x, way.z)) * Mth.RAD_TO_DEG);
        this.yBodyRot = this.getYRot();
    }

    private static double flat(Entity a, Entity b) {
        return Math.sqrt(Mth.square(a.getX() - b.getX()) + Mth.square(a.getZ() - b.getZ()));
    }

    /** O voo da owlbear: plana 6 blocos acima do alvo e mergulha nele. */
    private static final class Swoop extends CombatGoal {
        private static final int HOVER = 0, CHARGE = 1, DIVE = 2, LAND = 3;
        private final Owlbear owlbear;
        private int phase, ticks, cooldown, hesitation;
        private Vec3 way = Vec3.ZERO;
        private double lastFall;

        Swoop(Owlbear owlbear) {
            super(owlbear);
            this.owlbear = owlbear;
        }

        @Override
        public boolean canUse() {
            if (!super.canUse() || this.owlbear.isOrderedToSit()) return false;
            return this.owlbear.mustFly || flat(this.owlbear, this.owlbear.getTarget()) > 15.0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.phase != HOVER || this.owlbear.isFlying();
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public void start() {
            this.owlbear.stopAct();
            this.owlbear.setFlying(true);
            this.owlbear.setFlag(FLAPPING, true);
            this.owlbear.setRunning(false);
            this.owlbear.mustFly = false;
            this.owlbear.getNavigation().stop();
            this.phase = HOVER;
            this.hesitation = this.cooldown = 0;
            this.lastFall = 0.0;
        }

        @Override
        public void stop() {
            this.owlbear.setFlying(false);
            this.owlbear.diving = false;
            this.phase = HOVER;
        }

        @Override
        public void tick() {
            LivingEntity target = this.owlbear.getTarget();
            this.owlbear.getNavigation().stop();
            if (this.cooldown > 0) this.cooldown--;
            switch (this.phase) {
                case HOVER -> {
                    if (target == null || !target.isAlive()) {
                        // perdeu o alvo: desce planando
                        this.owlbear.setFlag(FLAPPING, false);
                        if (this.owlbear.onGround()) this.owlbear.setFlying(false);
                    } else if (this.cooldown <= 0 && this.owlbear.getY() - target.getY() > 5.0 && flat(this.owlbear, target) <= 8.0) {
                        this.way = target.position();
                        this.phase = CHARGE;
                        this.ticks = 0;
                        this.owlbear.diving = true;
                        this.owlbear.setFlag(FLAPPING, false);
                        this.owlbear.act(Action.DIVE, HOLD);
                        this.owlbear.sound("howl", 1.2F, 0.85F + this.owlbear.random.nextFloat() * 0.2F);
                    } else {
                        this.hover(target);
                    }
                }
                case CHARGE -> {
                    this.owlbear.getLookControl().setLookAt(this.way.x, this.way.y, this.way.z, 30.0F, 30.0F);
                    this.owlbear.setDeltaMovement(this.owlbear.getDeltaMovement().scale(0.25));
                    if (++this.ticks < 5) return;
                    this.way = this.way.subtract(this.owlbear.position()).normalize();
                    this.ticks = 0;
                    this.lastFall = 0.0;
                    this.phase = DIVE;
                }
                case DIVE -> {
                    boolean stopped = this.lastFall < -0.2 && this.owlbear.getDeltaMovement().y > this.lastFall * 0.3;
                    if (this.owlbear.onGround() || stopped || ++this.ticks >= DIVE_MAX) {
                        this.phase = LAND;
                        this.ticks = 0;
                        this.owlbear.setFlying(false);
                        this.owlbear.setDeltaMovement(Vec3.ZERO);
                        this.owlbear.act(Action.DIVE_END, 12);
                        this.owlbear.pound((ServerLevel) this.owlbear.level());
                        return;
                    }
                    this.owlbear.setDeltaMovement(this.way);
                    this.lastFall = this.way.y;
                    this.owlbear.turnTo(this.way);
                }
                default -> {
                    this.owlbear.setDeltaMovement(Vec3.ZERO);
                    if (++this.ticks < 5) return;
                    this.cooldown = DIVE_COOLDOWN;
                    this.phase = HOVER;
                }
            }
        }

        private void hover(LivingEntity target) {
            this.owlbear.getLookControl().setLookAt(target, 30.0F, 30.0F);
            double height = target.getY() + 6.0;
            boolean flap = height - this.owlbear.getY() > 1.5 || this.owlbear.getY() < target.getY() + 2.5;
            if (flap == this.owlbear.isFlapping()) {
                this.hesitation = 0;
            } else if (++this.hesitation >= 8) {
                this.owlbear.setFlag(FLAPPING, flap);
                this.hesitation = 0;
            }
            this.owlbear.flyTo(target.getX(), this.owlbear.isFlapping() ? height : this.owlbear.getY(), target.getZ(), 0.8);
        }
    }

    /** O impacto do mergulho: fere e atordoa quem está em volta. */
    public void pound(ServerLevel level) {
        this.playSound(SoundEvents.MACE_SMASH_GROUND, 1.5F, 0.9F + this.random.nextFloat() * 0.2F);
        AABB area = new AABB(this.getX() - 3.5, this.getY() - 0.5, this.getZ() - 3.5, this.getX() + 3.5, this.getY() + 2.0, this.getZ() + 3.5);
        for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, area, other -> other != this && !this.spares(other))) {
            hit.hurtServer(level, this.damageSources().mobAttack(this), 10.0F);
            hit.addEffect(new MobEffectInstance(FangEffects.STUNNED, 60), this);
        }
        for (int i = 0; i < 28; i++) {
            double angle = this.random.nextDouble() * 2.0 * Math.PI, speed = 0.15 + this.random.nextDouble() * 0.35;
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX() + (this.random.nextDouble() - 0.5) * 3.5, this.getY() + 0.1, this.getZ() + (this.random.nextDouble() - 0.5) * 3.5,
                    0, Math.cos(angle) * speed, 0.04 + this.random.nextDouble() * 0.18, Math.sin(angle) * speed, 1.0);
        }
    }

    /** Quem os golpes em área poupam: o dono, os bichos dele e a própria família. */
    private boolean spares(LivingEntity other) {
        LivingEntity owner = this.getOwner();
        if (other instanceof Owlbear same && same.kind() == this.kind() && (same.isCub() || this.isTame() && same.getOwner() == owner)) return true;
        return owner != null && (other == owner || !this.wantsToAttack(other, owner));
    }

    /** A nevasca da shrike: chega perto voando e sopra por 3 segundos. */
    private static final class Storm extends CombatGoal {
        private final Owlbear shrike;
        private int approach, blowing;
        private long next;
        private @Nullable LivingEntity target;

        Storm(Owlbear shrike) {
            super(shrike);
            this.shrike = shrike;
        }

        @Override
        public boolean canUse() {
            if (this.shrike.level().getGameTime() < this.next || this.shrike.isNapping() || this.shrike.isOrderedToSit() || !super.canUse()) return false;
            this.target = this.shrike.getTarget();
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.target == null || !this.target.isAlive()) return false;
            return this.shrike.isStorming() ? this.blowing < BLIZZARD_TICKS : this.approach < 120;
        }

        @Override
        public void start() {
            this.approach = this.blowing = 0;
            this.shrike.stopAct();
            this.shrike.setFlying(true);
            this.shrike.setFlag(FLAPPING, true);
            this.shrike.setRunning(false);
            this.shrike.getNavigation().stop();
        }

        @Override
        public void stop() {
            this.shrike.setFlag(STORM, false);
            this.shrike.setFlying(false);
            this.next = this.shrike.level().getGameTime() + 200L;
            this.target = null;
        }

        @Override
        public void tick() {
            LivingEntity target = this.target;
            if (target == null) return;
            this.shrike.getNavigation().stop();
            this.shrike.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (!this.shrike.isStorming()) {
                this.approach++;
                this.shrike.flyTo(target.getX(), target.getY() + 2.5, target.getZ(), 0.9);
                if (flat(this.shrike, target) <= 4.0) {
                    this.shrike.setFlag(STORM, true);
                    this.shrike.playSound(SoundEvents.PLAYER_HURT_FREEZE, 1.4F, 0.7F);
                }
            } else {
                this.blowing++;
                this.shrike.flyTo(this.shrike.getX(), target.getY() + 2.5, this.shrike.getZ(), 0.2);
            }
            this.shrike.turnTo(new Vec3(target.getX() - this.shrike.getX(), 0.0, target.getZ() - this.shrike.getZ()));
            this.shrike.yHeadRot = this.shrike.getYRot();
            if (this.shrike.isStorming()) this.shrike.blow((ServerLevel) this.shrike.level());
        }
    }

    /** Um tick da nevasca: 20 blocos à frente, 4 para cada lado. */
    public void blow(ServerLevel level) {
        Vec3 wind = Vec3.directionFromRotation(0.0F, this.getYRot()), side = new Vec3(-wind.z, 0.0, wind.x);
        for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(20.0), other -> other != this && !this.spares(other))) {
            Vec3 way = hit.position().subtract(this.position());
            double forward = way.x * wind.x + way.z * wind.z, across = way.x * side.x + way.z * side.z;
            if (forward < 0.0 || forward > 20.0 || Math.abs(across) > 4.0 || way.y < -5.0 || way.y > 3.0) continue;
            hit.push(wind.x * 0.12, 0.05, wind.z * 0.12);
            hit.syncVelocity = true;
            hit.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, true, true), this);
            FangEffects.frost(hit, 16);
            hit.hurtServer(level, this.damageSources().mobAttack(this), 3.0F);
        }
        for (int i = 0; i < 33; i++) {
            double forward = this.random.nextDouble() * 20.0, across = (this.random.nextDouble() * 2.0 - 1.0) * 4.0, speed = 0.3 + this.random.nextDouble() * 0.3;
            level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX() + wind.x * forward + side.x * across, this.getY() + this.random.nextDouble() * 8.0 - 5.0, this.getZ() + wind.z * forward + side.z * across,
                    0, wind.x * speed + (this.random.nextDouble() - 0.5) * 0.1, (this.random.nextDouble() - 0.5) * 0.05, wind.z * speed + (this.random.nextDouble() - 0.5) * 0.1, 1.0);
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WEATHER_RAIN, SoundSource.HOSTILE, 0.4F, 0.6F);
    }

    /** O leque de penas da shrike, com o alvo entre 3 e 22 blocos. */
    private static final class Feathers extends CombatGoal {
        private final Owlbear shrike;
        private long next;
        private int windup;

        Feathers(Owlbear shrike) {
            super(shrike);
            this.shrike = shrike;
        }

        @Override
        public boolean canUse() {
            if (this.shrike.isFlying() || this.shrike.isNapping() || this.shrike.acting() || this.shrike.level().getGameTime() < this.next || !super.canUse()) return false;
            LivingEntity target = this.shrike.getTarget();
            double distance = this.shrike.distanceTo(target);
            return distance >= 3.0 && distance <= 22.0 && this.shrike.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return this.windup > 0 && super.canUse() && !this.shrike.isFlying();
        }

        @Override
        public void start() {
            this.windup = 8;
            this.shrike.getNavigation().stop();
            this.shrike.setRunning(false);
            this.shrike.act(Action.ATTACK, 20);
        }

        @Override
        public void tick() {
            LivingEntity target = this.shrike.getTarget();
            this.shrike.getNavigation().stop();
            if (target == null) return;
            this.shrike.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--this.windup > 0) return;
            this.shrike.volley((ServerLevel) this.shrike.level(), target);
            this.next = this.shrike.level().getGameTime() + 50L;
        }
    }

    /** De 5 a 8 penas abertas em 50 graus. */
    public void volley(ServerLevel level, LivingEntity target) {
        double y = this.getY() + this.getBbHeight() * 0.7;
        Vec3 way = new Vec3(target.getX() - this.getX(), target.getY(0.5) - y, target.getZ() - this.getZ());
        double yaw = Math.atan2(way.z, way.x), pitch = Math.atan2(way.y, way.horizontalDistance());
        int count = 5 + this.random.nextInt(4);
        for (int i = 0; i < count; i++) {
            double angle = yaw + (i / (count - 1.0) - 0.5) * Math.toRadians(50.0);
            GiantFeather feather = new GiantFeather(level, this);
            feather.setPos(this.getX(), y, this.getZ());
            feather.shoot(Math.cos(pitch) * Math.cos(angle), Math.sin(pitch), Math.cos(pitch) * Math.sin(angle), 2.6F, 0.5F);
            level.addFreshEntity(feather);
        }
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 0.8F + this.random.nextFloat() * 0.2F);
    }

    /** Parada há um tempo, dorme de 1 a 3 minutos. */
    private static final class Nap extends Goal {
        private final Owlbear owlbear;
        private int idle, left;

        Nap(Owlbear owlbear) {
            this.owlbear = owlbear;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (this.owlbear.getTarget() != null || this.owlbear.acting() || this.owlbear.isFlying()) return false;
            if (!this.owlbear.getNavigation().isDone()) {
                this.idle = 0;
                return false;
            }
            // as metas são olhadas um tick sim, um não
            this.idle += 2;
            return this.idle >= 200 && this.owlbear.random.nextInt(75) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.owlbear.getTarget() != null || this.left <= 0) return false;
            Player near = this.owlbear.nearestPrey(3.0);
            return near == null || near.isCrouching();
        }

        @Override
        public void start() {
            this.left = 1200 + this.owlbear.random.nextInt(2401);
            this.owlbear.setNapping(true);
            this.owlbear.setRunning(false);
            this.owlbear.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.left--;
            this.owlbear.getNavigation().stop();
        }

        @Override
        public void stop() {
            this.owlbear.setNapping(false);
            this.idle = 0;
        }
    }

    /** O filhote dorme quando a mãe dorme. */
    private static final class Nestle extends Goal {
        private final Owlbear cub;

        Nestle(Owlbear cub) {
            this.cub = cub;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            Owlbear parent = this.cub.isTame() ? null : this.cub.parent();
            return parent != null && parent.isNapping();
        }

        @Override
        public void start() {
            this.cub.setNapping(true);
            this.cub.getNavigation().stop();
        }

        @Override
        public void stop() {
            this.cub.setNapping(false);
        }
    }

    /** O filhote selvagem não sai de perto da mãe. */
    private static final class Trail extends Goal {
        private final Owlbear cub;
        private @Nullable Owlbear parent;
        private int recalc;

        Trail(Owlbear cub) {
            this.cub = cub;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            this.parent = this.cub.isTame() || this.cub.isNapping() ? null : this.cub.parent();
            return this.parent != null && !this.parent.isNapping() && this.cub.distanceToSqr(this.parent) >= 36.0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.parent != null && this.parent.isAlive() && !this.parent.isNapping() && !this.cub.isTame() && this.cub.distanceToSqr(this.parent) > 9.0;
        }

        @Override
        public void start() {
            this.recalc = 0;
        }

        @Override
        public void stop() {
            this.parent = null;
            this.cub.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (this.parent == null) return;
            this.cub.getLookControl().setLookAt(this.parent, 10.0F, this.cub.getMaxHeadXRot());
            if (--this.recalc > 0) return;
            this.recalc = this.adjustedTickDelay(10);
            this.cub.getNavigation().moveTo(this.parent, 1.15);
        }
    }

    // ---------------------------------------------------------------- golpes

    public void howl() {
        this.howlCooldown = HOWL_COOLDOWN;
        this.act(Action.ROAR, HOWL);
        this.sound("howl", 2.0F, 0.85F + this.random.nextFloat() * 0.2F);
    }

    /** Bate: a patada que joga longe (uma em três, só a owlbear) ou as garras. */
    public void swing(LivingEntity target) {
        this.victim = target;
        this.act(!this.isShrike() && this.random.nextInt(3) == 0 ? Action.ATTACK : Action.ATTACK2, SWING);
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        boolean slap = action == Action.ATTACK;
        if (this.victim == null || !slap && action != Action.ATTACK2 || tick != (slap ? SWIPE_HIT : CLAW_HIT)) return;
        LivingEntity target = this.victim;
        this.victim = null;
        if (!target.isAlive() || this.distanceTo(target) > HIT_REACH || !this.hasLineOfSight(target)) return;
        if (!slap) {
            this.strike(level, target);
            return;
        }
        this.sound("slash", 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        DamageSource source = this.damageSources().mobAttack(this);
        target.hurtServer(level, source, 8.0F);
        target.knockback(3.5, this.getX() - target.getX(), this.getZ() - target.getZ(), source, 8.0F);
        target.syncVelocity = true;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.howlCooldown > 0) this.howlCooldown--;
        if (this.cubs > 0) {
            for (int i = 0; i < this.cubs; i++) this.spawnCub(level);
            this.cubs = 0;
        }
        if (this.isCub() && ++this.growth >= GROW_TICKS) this.growUp();
        if (this.isNapping()) this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
        if (!this.isFlying()) {
            // desligado no meio do voo (salvo, atordoado): volta a cair
            if (this.isNoGravity()) this.setNoGravity(false);
            this.flapTicks = 0;
            return;
        }
        if (this.isFlapping()) {
            if (++this.flapTicks >= 12) {
                this.flapTicks = 0;
                this.sound("flap", 0.9F, 0.9F + this.random.nextFloat() * 0.2F);
            }
        } else if (!this.diving || this.acting(Action.DIVE_END)) {
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(motion.x, Math.max(motion.y - 0.072, -0.15), motion.z);
        }
    }

    @Override
    protected float turnRate() {
        return this.isCub() ? 0.0F : this.isRunning() ? 0.45F : 0.15F;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return !this.isFlying() && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
        if (this.isFlying()) this.resetFallDistance();
        else super.checkFallDamage(onGround, state, pos);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() || !this.onGround() || !this.isRunning() || this.isCub()) return;
        if (Mth.square(this.getX() - this.xo) + Mth.square(this.getZ() - this.zo) <= 0.0025) return;
        // a terra que a corrida levanta
        BlockState ground = this.level().getBlockState(BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ()));
        if (ground.getRenderShape() == RenderShape.INVISIBLE) return;
        Vec3 motion = this.getDeltaMovement();
        this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getRandomX(0.5), this.getY() + 0.1, this.getRandomZ(0.5), -motion.x * 4.0, 1.5, -motion.z * 4.0);
    }

    // ---------------------------------------------------------------- dono

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean salmon = stack.is(Items.SALMON);
        if (this.isTame()) {
            if (!this.isOwnedBy(player)) return super.mobInteract(player, hand);
            if (this.level().isClientSide()) return InteractionResult.SUCCESS;
            DyeColor dye = stack.get(DataComponents.DYE);
            if (salmon && this.getHealth() < this.getMaxHealth()) {
                stack.consume(1, player);
                this.heal(this.isCub() ? 4.0F : 10.0F);
                this.puff(true);
            } else if (!this.isCub() && dye != null && dye != this.collar()) {
                stack.consume(1, player);
                this.entityData.set(COLLAR, dye.getId());
                this.playSound(SoundEvents.DYE_USE, 1.0F, 1.0F);
            } else {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.jumping = false;
                this.getNavigation().stop();
                this.setTarget(null);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!this.isCub() || !salmon) return super.mobInteract(player, hand);
        if (this.level().isClientSide()) return InteractionResult.SUCCESS;
        stack.consume(1, player);
        boolean won = this.random.nextInt(3) == 0;
        if (won) {
            this.tame(player);
            this.setParent(null);
            this.setNapping(false);
            this.setOrderedToSit(true);
        }
        this.puff(won);
        return InteractionResult.SUCCESS_SERVER;
    }

    private void puff(boolean hearts) {
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(hearts ? ParticleTypes.HEART : ParticleTypes.SMOKE, this.getX(), this.getY(1.0) + 0.2, this.getZ(), 6, this.getBbWidth() * 0.5, 0.3, this.getBbWidth() * 0.5, 0.02);
        }
    }

    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return !this.isCub() && super.isPreventingPlayerRest(level, player);
    }

    // ---------------------------------------------------------------- som, disco e desenho

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return fangSound(this.isCub() ? "cub_hurt" : "owlbear_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return fangSound(this.isCub() ? "cub_death" : "owlbear_death");
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (this.isCub()) super.playStepSound(pos, state);
        else this.playSound(SoundEvents.WARDEN_STEP, 1.0F, 1.1F + this.random.nextFloat() * 0.2F);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Collar", this.entityData.get(COLLAR));
        output.putInt("Growth", this.growth);
        output.putInt("Cubs", this.cubs);
        output.storeNullable("Parent", UUIDUtil.CODEC, this.parent);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // trocar de idade enche a vida; a salva é a que vale
        this.setHealth(input.getFloatOr("Health", this.getMaxHealth()));
        this.entityData.set(COLLAR, input.getIntOr("Collar", DyeColor.RED.getId()));
        this.growth = input.getIntOr("Growth", 0);
        this.cubs = input.getIntOr("Cubs", 0);
        this.parent = input.read("Parent", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        look.size = 2.0F;
        boolean asleep = this.isNapping() || this.isInSittingPose();
        if (asleep) {
            look.pose = "sleep";
            look.texture = kind().variants.get(this.getVariant()) + "_sleep";
            look.glow = look.headLook = false;
        } else if (this.isFlying()) {
            look.pose = this.isStorming() ? "blizzard" : this.isFlapping() ? "flap" : "fly";
        } else if (this.isRunning()) {
            look.headPitch = -20.0F;
        }
        if (this.isCub()) look.headLook = false;
        else if (this.isTame()) look.overlays.add(new FangLook.Overlay("fangs/owlbear_collar", this.collar()));
    }
}
