package net.mysticalcreatures.entity.ice;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.BeastItems;
import org.jspecify.annotations.Nullable;

/**
 * A sereia: no seco, canta, e quem a ouve sem tampões nos ouvidos vai sendo puxado até ela. Quando a presa chega, ou
 * quando alguém a fere, ela e as outras de perto mostram a cara de verdade.
 */
public class Siren extends IceCreature {
    private static final int SINGING = OWN, SWIMMING = OWN << 1;
    /** O feitiço mais longo, e a pausa depois dele ou da presa que chegou, em ticks. */
    private static final int LONGEST = 12000, REST = 2000;
    private static final EntityDataAccessor<Integer> SONG = SynchedEntityData.defineId(Siren.class, EntityDataSerializers.INT);
    /** A sereia que puxa este corpo, pelo número dela; só o próprio jogador fica sabendo. */
    private static AttachmentType<Integer> CHARM;

    private final Map<LivingEntity, Integer> charmed = new LinkedHashMap<>();
    private final Sway tailSway = new Sway();
    private final MoveControl<?> stride, stroke;
    private int rest, fury;

    public Siren(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.stride = this.moveControl;
        this.stroke = new Stroke(this);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
    }

    static void register() {
        CHARM = AttachmentRegistry.<Integer>builder().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()).buildAndRegister(MysticalCreatures.id("siren_charm"));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new Swim());
        this.goalSelector.addGoal(1, new Dive());
        this.goalSelector.addGoal(2, new RandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !Siren.this.isInWater() && !Siren.this.isSinging() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !Siren.this.isInWater() && !Siren.this.isSinging() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F, 1.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (other, level) -> this.isAggressive()));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, 10, true, false, (other, level) -> this.isAggressive()));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SONG, 0);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(3));
        this.setSong(this.random.nextInt(3));
        return data;
    }

    /** A pose em que canta: uma das três. */
    public final int song() {
        return this.entityData.get(SONG);
    }

    public final void setSong(int song) {
        this.entityData.set(SONG, Math.clamp(song, 0, 2));
    }

    /** Com vontade de cantar; na água, só depois de sair dela. */
    public final boolean isSinging() {
        return this.marked(SINGING);
    }

    /** Cantando de verdade: é quando enfeitiça. */
    public final boolean isHeard() {
        return this.isSinging() && !this.isInWater() && this.isAlive();
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return level.getFluidState(pos).is(FluidTags.WATER) ? 10.0F : super.getWalkTargetValue(pos, level);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    // ---------------------------------------------------------------- o canto

    static boolean isDeaf(LivingEntity body) {
        return body.getItemBySlot(EquipmentSlot.HEAD).is(BeastItems.EARPLUGS);
    }

    private static boolean hears(LivingEntity body) {
        return body instanceof Player player ? !player.isCreative() && !player.isSpectator() : body instanceof AbstractVillager;
    }

    /** A sereia que enfeitiçou este corpo e ainda canta, se houver. */
    public static @Nullable Siren charmer(LivingEntity body) {
        Integer id = body.getAttached(CHARM);
        return id != null && body.level().getEntity(id) instanceof Siren siren && siren.isHeard() ? siren : null;
    }

    private void lure(ServerLevel level) {
        if (this.tickCount % 20 == 0) {
            for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(50.0, 12.0, 50.0), body -> hears(body) && body.isAlive() && !isDeaf(body))) {
                if (this.charmed.putIfAbsent(body, 0) == null) body.setAttached(CHARM, this.getId());
            }
        }
        for (Iterator<Map.Entry<LivingEntity, Integer>> all = this.charmed.entrySet().iterator(); all.hasNext(); ) {
            Map.Entry<LivingEntity, Integer> one = all.next();
            LivingEntity body = one.getKey();
            Integer owner = body.getAttached(CHARM);
            // outra sereia o tomou
            if (owner != null && owner != this.getId()) {
                all.remove();
                continue;
            }
            int time = one.getValue() + 1;
            one.setValue(time);
            boolean near = this.distanceTo(body) < 5.0F, tired = isDeaf(body) || time > LONGEST;
            if (near || tired) this.rest = REST;
            if (near && !tired) {
                this.release();
                this.setTarget(body);
                this.rouse(body);
                return;
            }
            if (tired || body.isRemoved() || !body.isAlive() || !hears(body) || this.distanceTo(body) > 64.0F) {
                body.removeAttached(CHARM);
                all.remove();
                continue;
            }
            if (this.random.nextInt(7) == 0) {
                for (int i = 0; i < 5; i++) level.sendParticles(ParticleTypes.HEART, body.getX() + (this.random.nextDouble() - 0.5) * 3.0, body.getY() + (this.random.nextDouble() - 0.5) * 3.0, body.getZ() + (this.random.nextDouble() - 0.5) * 3.0, 1, 0.0, 0.0, 0.0, 0.0);
            }
            if (body.isPassenger()) body.stopRiding();
            // o jogador anda no cliente dele, e é lá que o canto o puxa
            if (body instanceof Player) continue;
            this.draw(body);
            face(body, this.getX(), this.getY() - 1.0, this.getZ());
        }
    }

    /** Um puxão de um tick na direção dela. */
    public final void draw(LivingEntity body) {
        Vec3 motion = body.getDeltaMovement();
        if (body.horizontalCollision && body.onGround()) body.jumpFromGround();
        body.setDeltaMovement(body.getDeltaMovement().add((Math.signum(this.getX() - body.getX()) * 0.5 - motion.x) * 0.1, (Math.signum(this.getY() - body.getY() + 1.0) * 0.5 - motion.y) * 0.1,
                (Math.signum(this.getZ() - body.getZ()) * 0.5 - motion.z) * 0.1));
    }

    private static void face(LivingEntity body, double x, double y, double z) {
        double dx = x - body.getX(), dy = y - body.getY(), dz = z - body.getZ();
        body.setXRot(Nudge.degrees(body.getXRot(), (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG), 30.0F));
        body.setYRot(Nudge.degrees(body.getYRot(), (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F, 30.0F));
    }

    /** Solta todos os que enfeitiçou. */
    private void release() {
        for (LivingEntity body : this.charmed.keySet()) {
            Integer owner = body.getAttached(CHARM);
            if (owner != null && owner == this.getId()) body.removeAttached(CHARM);
        }
        this.charmed.clear();
    }

    /** Ela e as outras de perto param de cantar e vão para cima dele. */
    private void rouse(LivingEntity aggressor) {
        for (Siren other : this.level().getEntitiesOfClass(Siren.class, this.getBoundingBox().inflate(12.0), LivingEntity::isAlive)) {
            if (other != this) other.setTarget(aggressor);
            other.setAggressive(true);
            other.mark(SINGING, false);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() instanceof LivingEntity attacker && attacker != this && !(attacker instanceof Siren)) this.rouse(attacker);
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide()) this.release();
        super.remove(reason);
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target instanceof Player player && player.isCreative()) {
            this.setTarget(target = null);
            this.setAggressive(false);
        }
        if (this.rest > 0) this.rest--;
        if (target != null) this.setAggressive(true);
        if (!this.isAggressive()) {
            this.fury = 0;
        } else if (++this.fury > 300 && target == null) {
            this.setAggressive(false);
            this.fury = 0;
        }
        this.mark(SINGING, this.rest == 0 && target == null && !this.isAggressive());
        boolean wet = this.isInWater();
        this.mark(SWIMMING, wet);
        // para sair da água, salta
        boolean climbs = this.climbs() || target != null && !target.isInWater();
        if (wet && climbs) {
            this.jumpFromGround();
            this.doWaterSplashEffect();
        }
        this.moveControl = wet && !climbs ? this.stroke : this.stride;
        if (this.isHeard()) {
            this.lure(level);
            if (this.tickCount % 200 == 0) this.cry("siren_song", 2.0F, 1.0F);
        } else if (!this.charmed.isEmpty()) {
            this.release();
        }
    }

    /** À tona e de saída para um lugar seco, na altura dela ou mais alto. */
    private boolean climbs() {
        Path path = this.navigation.getPath();
        if (path == null || path.getEndNode() == null) return false;
        BlockPos end = path.getEndNode().asBlockPos(), here = this.blockPosition();
        return this.level().isEmptyBlock(here.above()) && this.level().isEmptyBlock(end) && this.level().isEmptyBlock(end.above()) && end.getY() >= here.getY();
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        MowzAnim blow = this.random.nextBoolean() ? MowzAnim.SIREN_PULL : MowzAnim.SIREN_BITE;
        if (!this.idle()) return true;
        this.animate(blow);
        this.cry("naga_attack", 1.0F, 1.0F);
        return true;
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (tick != 5 || target == null) return;
        boolean pulls = anim == MowzAnim.SIREN_PULL;
        if (!pulls && anim != MowzAnim.SIREN_BITE || this.distanceToSqr(target) >= (pulls ? 16.0 : 7.0)) return;
        this.bite(level, target, 1.0F);
        if (!pulls) return;
        Vec3 motion = target.getDeltaMovement();
        target.setDeltaMovement(motion.add((Math.signum(this.getX() - target.getX()) * 0.5 - motion.x) * 0.5, (Math.signum(this.getY() - target.getY() + 1.0) * 0.5 - motion.y) * 0.5, (Math.signum(this.getZ() - target.getZ()) * 0.5 - motion.z) * 0.5));
        target.needsSync = true;
        if (!(target instanceof Player)) face(target, this.getX(), this.getY() - 1.0, this.getZ());
    }

    @Override
    boolean scares(PathfinderMob other) {
        return this.isAggressive() && Fright.isVillager(other);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        if (this.isHeard()) this.yBodyRot = this.getYRot();
        boolean swims = this.marked(SWIMMING);
        this.leans.toward(Lean.SING, this.isHeard() && this.onGround(), 1.0F, 20.0F);
        this.leans.toward(Lean.SWIM, swims, swims ? 1.0F : 0.5F, 20.0F);
        if (!this.level().isClientSide()) return;
        this.tailSway.turn(this.yBodyRotO, this.yBodyRot, 40.0F, 10, 2.5F, 1.0F, false);
        if (!this.isHeard() || this.random.nextInt(3) != 0) return;
        double angle = Math.toRadians(this.yBodyRot) - 3.0;
        this.level().addParticle(IceParticles.SIREN_MUSIC, this.getX() + 0.9 * Math.sin(angle) + this.random.nextDouble() - 0.5, this.getY() + 0.7 + this.random.nextDouble(), this.getZ() - 0.9 * Math.cos(angle) + this.random.nextDouble() - 0.5, 0.0, 0.0, 0.0);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.pose = this.song();
        look.hovering = this.marked(SWIMMING);
        look.flying = this.isSinging();
        look.tail = this.tailSway.radians(partialTick);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("SingingPose", this.song());
        output.putBoolean("Aggressive", this.isAggressive());
        output.putInt("SongRest", this.rest);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setSong(input.getIntOr("SingingPose", 0));
        this.setAggressive(input.getBooleanOr("Aggressive", false));
        this.rest = input.getIntOr("SongRest", 0);
    }

    // ---------------------------------------------------------------- sons

    private @Nullable SoundEvent voice(String event) {
        return iceSound((this.isAggressive() ? "naga_" : "mermaid_") + event);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.voice("idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return this.voice("hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return this.voice("die");
    }

    // ---------------------------------------------------------------- objetivos

    private boolean reaches(Vec3 at) {
        return this.level().clip(new ClipContext(this.position(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Na água: atrás da presa; com vontade de cantar, para a margem; se não, de um ponto a outro. */
    private final class Swim extends Goal {
        @Override
        public boolean canUse() {
            Siren self = Siren.this;
            if (!self.isInWater() || self.random.nextFloat() >= 0.5F || !self.navigation.isDone()) return false;
            Vec3 to = this.next();
            if (to != null) self.navigation.moveTo(to.x, to.y, to.z, 1.0);
            return false;
        }

        private @Nullable Vec3 next() {
            Siren self = Siren.this;
            LivingEntity target = self.getTarget();
            if (target != null && target.isAlive()) return target.position();
            List<Vec3> water = new ArrayList<>(), shore = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(self.blockPosition().offset(-5, -5, -5), self.blockPosition().offset(4, 4, 4))) {
                Level level = self.level();
                if (self.isSinging()) {
                    if (level.getBlockState(pos).isFaceSturdy(level, pos, net.minecraft.core.Direction.UP) && level.isEmptyBlock(pos.above()) && level.isEmptyBlock(pos.above(2)) && self.reaches(Vec3.atCenterOf(pos.above()))) shore.add(Vec3.atBottomCenterOf(pos.above()));
                } else if (level.getFluidState(pos).is(FluidTags.WATER) && self.reaches(Vec3.atCenterOf(pos))) {
                    water.add(Vec3.atBottomCenterOf(pos));
                }
            }
            if (!shore.isEmpty()) return shore.get(self.random.nextInt(shore.size()));
            if (!self.isSinging()) return water.isEmpty() ? null : water.get(self.random.nextInt(water.size()));
            // nenhuma margem à vista: procura mais longe
            for (int i = 0; i < 10; i++) {
                BlockPos pos = self.blockPosition().offset(self.random.nextInt(20) - 10, self.random.nextInt(6) - 3, self.random.nextInt(20) - 10);
                if (self.level().getBlockState(pos).isSolidRender() && self.level().isEmptyBlock(pos.above())) return Vec3.atBottomCenterOf(pos.above());
            }
            for (int i = 0; i < 10; i++) {
                BlockPos pos = self.blockPosition().offset(self.random.nextInt(20) - 10, self.random.nextInt(6) - 1, self.random.nextInt(20) - 10);
                if (self.level().getFluidState(pos).is(FluidTags.WATER)) return Vec3.atBottomCenterOf(pos);
            }
            return null;
        }
    }

    /** No seco e sem cantar, volta para a água. */
    private final class Dive extends Goal {
        private @Nullable BlockPos water;

        Dive() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Siren self = Siren.this;
            LivingEntity target = self.getTarget();
            if (self.isInWater() || self.isSinging() || target != null && !target.isInWater()) return false;
            for (int i = 0; i < 10; i++) {
                BlockPos pos = self.blockPosition().offset(self.random.nextInt(20) - 10, self.random.nextInt(6) - 3, self.random.nextInt(20) - 10);
                if (!self.level().getFluidState(pos).is(FluidTags.WATER)) continue;
                this.water = pos;
                return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !Siren.this.navigation.isDone();
        }

        @Override
        public void start() {
            if (this.water != null) Siren.this.navigation.moveTo(this.water.getX() + 0.5, this.water.getY(), this.water.getZ() + 0.5, 1.0);
        }
    }

    /** As braçadas dela. */
    private static final class Stroke extends MoveControl<Siren> {
        Stroke(Siren siren) {
            super(siren);
        }

        @Override
        public void tick() {
            Siren self = this.mob;
            if (this.operation != MoveControl.Operation.MOVE_TO || self.navigation.isDone()) {
                self.setSpeed(0.0F);
                return;
            }
            double x = this.wantedX - self.getX(), y = this.wantedY - self.getY(), z = this.wantedZ - self.getZ(), flat = x * x + z * z, far = Math.sqrt(flat + y * y);
            if (far < 1.0E-5) return;
            self.setYRot(this.rotlerp(self.getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90.0F, 30.0F));
            self.setSpeed(1.0F);
            double yaw = Math.toRadians(self.getYRot()), push = flat < 1.6 ? 0.0 : 0.02;
            self.setDeltaMovement(self.getDeltaMovement().add(-Math.sin(yaw) * push, y / far * 0.1, Math.cos(yaw) * push));
        }
    }
}
