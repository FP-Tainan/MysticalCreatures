package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.IceTags;
import org.jspecify.annotations.Nullable;

/** A cocatriz: o olhar dela apodrece quem o encara, e várias juntas matam. De perto, bica e pula em cima. Quem aguenta o olhar por cinquenta segundos a amansa. */
public class Cockatrice extends IceMount {
    /** Fica perto do lar que o dono marcou. */
    public static final int GUARD = 3;
    /** Quantos ticks de olhar a amansam. */
    public static final int TAMING = 1000;
    private static final int STARING = OWN << 10;
    /** Quanto o raio leva para ficar claro, em ticks. */
    private static final int HEAT = 80;
    private static final double WIDTH = 0.6;
    private static final TagKey<EntityType<?>> SCARY = tag("scares_cockatrices"), PREY = tag("cockatrice_targets");
    /** Em quem o olhar está preso; 0 = ninguém. */
    private static final EntityDataAccessor<Integer> SEEN = SynchedEntityData.defineId(Cockatrice.class, EntityDataSerializers.INT);
    private int taming, heat;
    private boolean pecks;

    public Cockatrice(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    private static TagKey<EntityType<?>> tag(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
    }

    @Override
    protected int packSize() {
        return 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SEEN, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new StareDown());
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.5, false) {
            @Override
            public boolean canUse() {
                return Cockatrice.this.pecks && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return Cockatrice.this.pecks && super.canContinueToUse();
            }

            // sem pausa entre um golpe e outro: quem os separa é a animação
            @Override
            protected void checkAndPerformAttack(LivingEntity target) {
                if (this.mob.isWithinMeleeAttackRange(target) && this.mob.level() instanceof ServerLevel level) this.mob.doHurtTarget(level, target);
            }
        });
        this.goalSelector.addGoal(3, new PetGoals.Follow(this, 1.0, 7.0F, 2.0F));
        this.goalSelector.addGoal(3, new PetGoals.Sit(this));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, LivingEntity.class, 14.0F, 1.0, 1.0, (LivingEntity other) -> other instanceof Player player ? !player.isCreative() && !player.isSpectator() : other.is(SCARY) && !other.is(Alarm.CHICKENS)));
        this.goalSelector.addGoal(4, new Wander());
        this.goalSelector.addGoal(5, new Challenged());
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, LivingEntity.class, 6.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(4, new Fetch(this, stack -> stack.is(IceTags.HEAL_COCKATRICE) && this.getHealth() < this.getMaxHealth(), 1.0, food -> {
            this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
            this.heal(8.0F);
            this.animate(MowzAnim.COCKATRICE_EAT);
        }));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(3, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(4, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 0, true, false, (other, level) -> this.hunts(other)) {
            @Override
            public boolean canUse() {
                return Cockatrice.this.random.nextInt(20) == 0 && Cockatrice.this.level().getDifficulty() != Difficulty.PEACEFUL && Cockatrice.this.canMove() && super.canUse();
            }
        });
    }

    /** A selvagem vai atrás de jogador; a mansa, dos monstros que não custam caro mexer. */
    private boolean hunts(LivingEntity other) {
        if (other instanceof Cockatrice || other.is(Alarm.CHICKENS) || this.isOwnedBy(other)) return false;
        if (other instanceof Player player) return !this.isTame() && !player.isCreative() && !player.isSpectator();
        if (other.is(PREY)) return true;
        return this.isTame() && other instanceof Enemy && !(other instanceof Creeper) && !(other instanceof ZombifiedPiglin) && !(other instanceof Enderman)
                && !(other instanceof Creature beast && (beast.isTame() || beast.kind().temper != Kind.Temper.HOSTILE));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setHen(this.random.nextBoolean());
        return data;
    }

    public final boolean isHen() {
        return this.marked(FEMALE);
    }

    public final void setHen(boolean hen) {
        this.mark(FEMALE, hen);
    }

    public final boolean isStaring() {
        return this.marked(STARING);
    }

    public final int taming() {
        return this.taming;
    }

    // ---------------------------------------------------------------- o olhar

    /** De perto, contra quem não vê ou não vira pedra, o olhar não serve. */
    private boolean mustPeck(LivingEntity target) {
        return this.distanceTo(target) < 4.0F || target.is(PREY) || this.hasEffect(MobEffects.BLINDNESS) || target.hasEffect(MobEffects.BLINDNESS) || !(target instanceof Player) && !Stone.canTurn(target);
    }

    private boolean isLockedWith(LivingEntity target) {
        return !this.hasEffect(MobEffects.BLINDNESS) && !Gaze.isBlind(target) && Gaze.meets(this, target, WIDTH) && Gaze.meets(target, this, WIDTH);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        // só o lar marcado, com a ordem de guardá-lo, a prende
        Vec3 home = this.home();
        if (this.petMode() == GUARD && home != null) this.setHomeTo(BlockPos.containing(home), 30);
        else this.clearHome();
        LivingEntity target = this.getTarget();
        if (target != null && (target instanceof Player && level.getDifficulty() == Difficulty.PEACEFUL || this.isInSittingPose() || this.isAlliedTo(target))) {
            this.setTarget(null);
            target = null;
        }
        this.pecks = target != null && this.mustPeck(target);
        if (target == null) {
            this.entityData.set(SEEN, 0);
            this.mark(STARING, false);
            if (this.idle() && this.random.nextInt(300) == 0) this.animate(MowzAnim.COCKATRICE_WATTLESHAKE);
            return;
        }
        if (this.isStaring() || this.distanceTo(target) > 5.0F) this.entityData.set(SEEN, target.getId());
        this.getLookControl().setLookAt(target.getX(), target.getEyeY(), target.getZ(), this.getMaxHeadYRot(), this.getMaxHeadXRot());
        if (this.pecks) {
            this.mark(STARING, false);
            return;
        }
        Gaze.hold(this, target);
        if (!this.isLockedWith(target)) return;
        if (this.isStaring()) this.stare(level, target);
        else this.mark(STARING, true);
    }

    /** Cada outra que o encara junto deixa o olhar mais forte. */
    private void stare(ServerLevel level, LivingEntity target) {
        int strength = level.getDifficulty() == Difficulty.HARD ? 1 : 0;
        for (Cockatrice other : level.getEntitiesOfClass(Cockatrice.class, this.getBoundingBox().inflate(32.0))) {
            if (other != this && other.getTarget() == target && Gaze.meets(other, target, WIDTH) && Gaze.meets(target, other, WIDTH)) strength++;
        }
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 10, 2 + Math.min(1, strength)));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, Math.min(4, strength)));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        if (strength >= 2 && target.tickCount % 40 == 0) target.hurtServer(level, this.damageSources().wither(), strength - 1);
        target.setLastHurtByMob(this);
        if (this.isTame() || !(target instanceof Player player)) return;
        if (++this.taming % 100 == 0) this.cloud(level, ParticleTypes.DAMAGE_INDICATOR, 7);
        if (this.taming < TAMING) return;
        this.tame(player);
        this.hearts(level, 7);
        this.entityData.set(SEEN, 0);
    }

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.SIT, this.isInSittingPose(), 0.5F, 20.0F);
        this.leans.toward(Lean.STARE, this.isStaring(), 0.5F, 20.0F);
        if (!this.level().isClientSide()) return;
        LivingEntity seen = this.seen();
        if (seen == null || !this.isStaring() || !this.isLockedWith(seen)) return;
        if (this.heat < HEAT) this.heat++;
        Vec3 from = this.getEyePosition(), way = new Vec3(seen.getX(), seen.getY(0.5), seen.getZ()).subtract(from);
        double far = way.length(), heat = this.heat / (double) HEAT;
        for (double at = this.random.nextDouble(); at < far; at += 1.8 - heat + this.random.nextDouble() * (1.7 - heat)) {
            Vec3 pos = from.add(way.scale(at / far));
            this.level().addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000), pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
        }
    }

    private @Nullable LivingEntity seen() {
        return this.level().getEntity(this.entityData.get(SEEN)) instanceof LivingEntity seen ? seen : null;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (SEEN.equals(accessor)) this.heat = 0;
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        LivingEntity seen = this.seen();
        if (seen == null || !this.isLockedWith(seen)) return;
        look.beam = seen.getPosition(partialTick).add(0.0, seen.getBbHeight() * 0.5, 0.0).subtract(this.getEyePosition(partialTick));
        look.beamFrom = this.getEyeHeight();
        look.heat = Math.min(1.0F, (this.heat + partialTick) / HEAT);
    }

    // ---------------------------------------------------------------- golpes

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.isStaring() || this.anim() == MowzAnim.COCKATRICE_JUMPAT || this.anim() == MowzAnim.COCKATRICE_BITE) return false;
        this.animate(this.random.nextBoolean() ? MowzAnim.COCKATRICE_JUMPAT : MowzAnim.COCKATRICE_BITE);
        return false;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (target == null) return;
        double far = this.distanceToSqr(target);
        if (anim == MowzAnim.COCKATRICE_BITE && tick == 7 && far < 8.0) this.bite(level, target, 1.0F);
        if (anim != MowzAnim.COCKATRICE_JUMPAT || tick <= 10 || far >= 4.0) return;
        this.bite(level, target, 1.0F);
        Vec3 way = target.position().subtract(this.position()), own = this.getDeltaMovement();
        double flat = way.horizontalDistance();
        if (flat < 0.01) return;
        target.setDeltaMovement(target.getDeltaMovement().add(way.x / flat * 0.8 + own.x * 0.2, 0.0, way.z / flat * 0.8 + own.z * 0.2));
        target.needsSync = true;
    }

    @Override
    public boolean canMove() {
        return !this.isInSittingPose() && !this.isOrderedToSit() && (this.anim() != MowzAnim.COCKATRICE_JUMPAT || this.animTick() >= 7);
    }

    @Override
    public void travel(Vec3 input) {
        super.travel(this.canMove() || this.isVehicle() ? input : input.multiply(0.0, 1.0, 0.0));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return super.hurtServer(level, source, source.getEntity() != null && source.getEntity().is(SCARY) ? damage * 5.0F : damage);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other.is(Alarm.CHICKENS) || super.considersEntityAsAlly(other);
    }

    @Override
    boolean scares(net.minecraft.world.entity.PathfinderMob other) {
        return Fright.isVillager(other);
    }

    @Override
    public boolean turnsToStone() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // ---------------------------------------------------------------- ordens

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean heals = stack.is(IceTags.HEAL_COCKATRICE);
        if (stack.is(Items.NAME_TAG) || stack.is(Items.LEAD) || !this.isOwnedBy(player) || !heals && !stack.isEmpty()) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel)) return InteractionResult.SUCCESS;
        if (heals) {
            if (this.getHealth() < this.getMaxHealth()) this.munch(player, stack, 8.0F);
        } else if (player.isShiftKeyDown()) {
            this.markHome(player);
        } else {
            this.command((this.petMode() + 1) % 4);
            this.tell(player, "cockatrice.command." + this.petMode());
            this.playSound(SoundEvents.ZOMBIE_INFECT, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Hen", this.isHen());
        output.putInt("TamingLevel", this.taming);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setHen(input.getBooleanOr("Hen", false));
        this.taming = input.getIntOr("TamingLevel", 0);
    }

    // ---------------------------------------------------------------- voz

    @Override
    protected MowzAnim hurtAnim() {
        return MowzAnim.COCKATRICE_SPEAK;
    }

    @Override
    public void playAmbientSound() {
        if (this.idle()) this.animate(MowzAnim.COCKATRICE_SPEAK);
        super.playAmbientSound();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("cockatrice_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("cockatrice_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("cockatrice_die");
    }

    // ---------------------------------------------------------------- objetivos

    /** Dá a volta para ficar na vista da presa, e ali para e a encara. */
    private final class StareDown extends Goal {
        private @Nullable Vec3 spot;

        StareDown() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return Cockatrice.this.getTarget() != null && !Cockatrice.this.pecks && Cockatrice.this.canMove();
        }

        @Override
        public void stop() {
            Cockatrice.this.getNavigation().stop();
            this.spot = null;
        }

        @Override
        public void tick() {
            Cockatrice self = Cockatrice.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            if (Gaze.meets(target, self, WIDTH)) {
                self.getNavigation().stop();
                return;
            }
            Vec3 at = Gaze.inFrontOf(target, 10 + self.random.nextInt(10), 0.0F);
            BlockPos top = self.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(at));
            at = Vec3.atBottomCenterOf(top);
            // no original a conta da parede saía ao contrário, e ela só ia para trás dos muros
            if (self.distanceToSqr(at) <= 30.0 || Gaze.isWalledOff(self, at.add(0.0, 0.5, 0.0))) at = target.position();
            if (this.spot == null || at.distanceToSqr(this.spot) > 4.0 && self.getNavigation().isDone()) this.spot = at;
            if (self.distanceToSqr(this.spot) > 16.0) self.getNavigation().moveTo(this.spot.x, this.spot.y, this.spot.z, 1.0);
        }
    }

    /** O jogador que a encara é levado a sério. */
    private final class Challenged extends Goal {
        private @Nullable Player rival;

        @Override
        public boolean canUse() {
            Cockatrice self = Cockatrice.this;
            if (self.isTame()) return false;
            this.rival = self.level().getNearestPlayer(self.getX(), self.getY(), self.getZ(), 25.0, other -> other instanceof Player player && !player.isCreative() && !player.isSpectator() && Gaze.meets(player, self, WIDTH));
            return this.rival != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.rival != null && this.rival.isAlive() && !this.rival.isCreative() && !Cockatrice.this.isTame() && Gaze.meets(this.rival, Cockatrice.this, 0.4);
        }

        @Override
        public void tick() {
            if (this.rival == null) return;
            Cockatrice.this.lookAt(this.rival, 10.0F, 10.0F);
            Cockatrice.this.setTarget(this.rival);
        }

        @Override
        public void stop() {
            this.rival = null;
            Cockatrice.this.setTarget(null);
        }
    }

    private final class Wander extends Goal {
        private @Nullable Vec3 to;

        Wander() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Cockatrice self = Cockatrice.this;
            if (!self.canMove() || self.petMode() != WANDER && self.petMode() != GUARD || self.random.nextInt(reducedTickDelay(20)) != 0) return false;
            this.to = DefaultRandomPos.getPos(self, 10, 7);
            return this.to != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !Cockatrice.this.getNavigation().isDone() && Cockatrice.this.canMove();
        }

        @Override
        public void start() {
            if (this.to != null) Cockatrice.this.getNavigation().moveTo(this.to.x, this.to.y, this.to.z, 1.0);
        }
    }
}
