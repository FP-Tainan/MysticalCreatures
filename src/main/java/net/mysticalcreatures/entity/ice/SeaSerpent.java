package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.JumpGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.SwimNodeEvaluator;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.BeastItems;
import org.jspecify.annotations.Nullable;

/** A serpente marinha: de longe sopra bolhas, de perto morde, e salta fora d'água em cima de quem está no raso ou num barco. */
public class SeaSerpent extends IceCreature implements BodyPart.Body {
    /** As cores, na ordem das variantes. */
    public static final List<String> COLORS = List.of("blue", "bronze", "deepblue", "green", "purple", "red", "teal");
    private static final int LEAPING = OWN, BLOWING = OWN << 1, ANCIENT = OWN << 2;
    private static final int ROAR_REST = 300, TRAIL = 5;
    private final BodyPart[] parts = new BodyPart[9];
    /** Para onde ela apontava nos últimos ticks: é por ali que a cauda vem. */
    private final float[] yaws = new float[TRAIL], yawsO = new float[TRAIL], pitches = new float[TRAIL], pitchesO = new float[TRAIL];
    /** Decidiu morder; senão, sopra de longe. */
    private boolean close;
    private int rest, sinceRoar, airTicks;

    public SeaSerpent(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Glide();
        this.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int maxVisitedNodes) {
                this.nodeEvaluator = new SwimNodeEvaluator(true);
                return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
            }
        };
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BackToWater());
        this.goalSelector.addGoal(1, new Pounce());
        this.goalSelector.addGoal(2, new Chase());
        this.goalSelector.addGoal(3, new Breach());
        this.goalSelector.addGoal(4, new RandomSwimmingGoal(this, 1.0, 10));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 150, false, false, (other, level) -> !(other instanceof SeaSerpent) && other.isInWater()));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, null));
    }

    // ---------------------------------------------------------------- tamanho

    public final boolean isAncient() {
        return this.marked(ANCIENT);
    }

    public final boolean isLeaping() {
        return this.marked(LEAPING);
    }

    public final boolean isBlowing() {
        return this.marked(BLOWING);
    }

    /** Dá-lhe este tamanho, com a vida cheia; a ancestral é meia vez mais forte do que o tamanho pede. */
    public final void grow(float size, boolean ancient) {
        this.mark(ANCIENT, ancient);
        double might = size * (ancient ? 1.5 : 1.0);
        this.getAttribute(Attributes.SCALE).setBaseValue(size);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Math.min(0.25, 0.15 * might));
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.max(4.0, this.kind().damage * might));
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(10.0, this.kind().health * might));
        this.setHealth(this.getMaxHealth());
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(COLORS.size()));
        boolean ancient = this.random.nextInt(16) == 0;
        this.grow(ancient ? 6.0F + this.random.nextFloat() * 3.0F : 1.5F + this.random.nextFloat() * 4.0F, ancient);
        return data;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Ancient", this.isAncient());
        output.putInt("LeapRest", this.rest);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(ANCIENT, input.getBooleanOr("Ancient", false));
        this.rest = input.getIntOr("LeapRest", 0);
    }

    // ---------------------------------------------------------------- a água

    private boolean isWater(BlockPos pos) {
        return this.level().getFluidState(pos).is(FluidTags.WATER);
    }

    /** O ar está ao alcance de um salto. */
    private boolean isNearSurface() {
        BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
        for (int up = 0; up <= Mth.ceil(this.getScale()) + 1; up++, pos.move(Direction.UP)) {
            if (!this.isWater(pos)) return this.level().getBlockState(pos).isAir();
        }
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void checkFallDamage(boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {}

    @Override
    public void travel(Vec3 input) {
        if (!this.isEffectiveAi() || !this.isInWater()) {
            super.travel(input);
            return;
        }
        this.moveRelative(this.getSpeed(), input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.9).add(0.0, this.getTarget() == null ? -0.005 : 0.0, 0.0));
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    public int partCount() {
        return this.parts.length;
    }

    /** Quatro pedaços à frente, até a cabeça; cinco atrás, por onde ela passou. */
    @Override
    public Vec3 partAt(int index) {
        double size = this.getScale();
        if (index < 4) return this.ahead(0.4 * (index + 1) * size, 0.0, 0.0);
        Vec3 at = this.position();
        for (int i = 0; i <= index - 4; i++) at = at.subtract(Vec3.directionFromRotation(this.pitches[i], this.yaws[i]).scale(0.5 * size));
        return at;
    }

    @Override
    public EntityDimensions partSize(int index) {
        return (index < 4 ? EntityDimensions.scalable(0.45F, 0.4F) : EntityDimensions.scalable(0.5F, 0.5F)).scale(this.getScale());
    }

    @Override
    public float partShare(int index) {
        return 1.0F;
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        BodyPart.detach(this.parts);
    }

    @Override
    protected void tickBody() {
        System.arraycopy(this.yaws, 0, this.yawsO, 0, TRAIL);
        System.arraycopy(this.pitches, 0, this.pitchesO, 0, TRAIL);
        for (int i = TRAIL - 1; i > 0; i--) {
            this.yaws[i] = this.tickCount < 2 ? this.yBodyRot : this.yawsO[i - 1];
            this.pitches[i] = this.pitchesO[i - 1];
        }
        this.yaws[0] = this.yBodyRot;
        this.pitches[0] = this.getXRot();
        boolean rising = !this.isInWater() && !this.onGround() && this.getY() >= this.yo;
        this.leans.toward(Lean.BREATH, this.isBlowing(), 0.5F, 20.0F);
        this.leans.toward(Lean.JUMP, rising, 0.5F, 10.0F);
        this.leans.toward(Lean.DIVE, this.isLeaping(), 0.1F, 1.0F);
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.isDeadOrDying()) BodyPart.detach(this.parts);
        else if (this.tickCount % 20 == 1) BodyPart.attach(level, this, this.parts);
    }

    @Override
    protected void tickShow() {
        if (!this.isInWater()) return;
        for (int i = 0; i < (int) this.getScale(); i++) {
            double x = this.getRandomX(1.0), y = this.getRandomY() + 0.5, z = this.getRandomZ(1.0);
            if (this.isWater(BlockPos.containing(x, y, z))) this.level().addParticle(ParticleTypes.BUBBLE, x, y, z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.blink = this.tickCount % 50 > 43;
        look.ancient = this.isAncient();
        look.flying = this.isLeaping();
        look.rise = (float) (this.getY() - this.yo);
        for (int i = 0; i < TRAIL; i++) {
            look.trailYaw[i] = Mth.rotLerp(partialTick, this.yawsO[i], this.yaws[i]);
            look.trailPitch[i] = Mth.lerp(partialTick, this.pitchesO[i], this.pitches[i]);
        }
    }

    // ---------------------------------------------------------------- golpes

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    /** Encosta nele com o corpo ou com qualquer pedaço. */
    private boolean touches(Entity other) {
        AABB box = other.getBoundingBox();
        if (this.getBoundingBox().inflate(1.0).intersects(box)) return true;
        for (BodyPart part : this.parts) {
            if (part != null && part.getBoundingBox().inflate(1.0).intersects(box)) return true;
        }
        return false;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.anim() == MowzAnim.SERPENT_BITE || this.anim() == MowzAnim.SERPENT_ROAR) return false;
        this.animate(MowzAnim.SERPENT_BITE);
        return true;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim == MowzAnim.SERPENT_ROAR && tick == 1) this.cry("sea_serpent_roar", this.getSoundVolume() + 1.0F, 1.0F);
        if (anim != MowzAnim.SERPENT_BITE) return;
        if (tick == 5) this.cry("sea_serpent_bite", 1.0F, 1.0F);
        if (tick != 6 || target == null || !this.touches(target) && this.distanceToSqr(target) >= 50.0) return;
        this.bite(level, target, 1.0F);
        this.close = this.random.nextBoolean();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.rest > 0) this.rest--;
        this.sinceRoar++;
        LivingEntity target = this.getTarget();
        if (this.sinceRoar > ROAR_REST && this.isInWater() && !this.isLeaping() && this.isNearSurface() && this.anim() != MowzAnim.SERPENT_BITE) {
            this.sinceRoar = 0;
            this.animate(MowzAnim.SERPENT_ROAR);
        }
        this.setXRot(Math.clamp((float) this.getDeltaMovement().y * -20.0F, -90.0F, 90.0F));
        this.tickLeap(level);
        this.tickBreath(level, target);
        if (this.getVehicle() instanceof AbstractBoat) this.wreck(level, this);
        if (this.tickCount % 5 == 0) this.clear(level, this.getBoundingBox().inflate(2.0, 1.0, 2.0).expandTowards(0.0, 1.0, 0.0), state -> state.getFluidState().isEmpty() && (state.getBlock() instanceof VegetationBlock || state.getBlock() instanceof LeavesBlock));
    }

    /** O salto acaba quando ela volta para a água, com um tapa que espalha tudo, ou quando encalha. */
    private void tickLeap(ServerLevel level) {
        if (!this.isLeaping()) return;
        if (!this.isInWater()) this.airTicks++;
        if (this.isInWater() && this.airTicks > 0) this.splash(level);
        else if (!this.onGround() && this.airTicks < 100 && (this.airTicks > 0 || this.getDeltaMovement().y > 0.1)) return;
        this.mark(LEAPING, false);
        this.airTicks = 0;
    }

    private void leap(double x, double up, double z) {
        this.setDeltaMovement(this.getDeltaMovement().add(x, up, z));
        this.navigation.stop();
        this.mark(LEAPING, true);
        this.airTicks = 0;
        this.rest = this.random.nextInt(100) + 100;
    }

    private void tickBreath(ServerLevel level, @Nullable LivingEntity target) {
        double size = this.getScale();
        boolean blow = false;
        if (target != null) {
            double far = this.distanceToSqr(target);
            if (this.close) this.close = far <= 200.0 * size;
            else if (!this.isInWater() || !target.isInWater() || far < 30.0 * size || !this.hasLineOfSight(target)) this.close = true;
            blow = !this.close && this.anim() != MowzAnim.SERPENT_ROAR && this.anim() != MowzAnim.SERPENT_BITE;
        }
        this.mark(BLOWING, blow);
        if (!blow) return;
        this.lookAt(target, 10.0F, 10.0F);
        if (this.tickCount % 40 == 0) this.cry("sea_serpent_breath", 4.0F, 1.0F);
        if (this.tickCount % 10 != 0) return;
        Vec3 mouth = this.ahead(1.7 * size, 0.0, 0.2 * size);
        BeastShot.shoot(level, IceEntities.SERPENT_BUBBLES, this, mouth, target.getBoundingBox().getCenter().subtract(mouth));
    }

    private void splash(ServerLevel level) {
        double size = this.getScale();
        this.cry("sea_serpent_splash", 5.0F, 0.75F);
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.8, this.getZ(), (int) (size * 15.0), size, 0.2, size, 0.07);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(2.0 * size, size, 2.0 * size), other -> other.isAlive() && !(other instanceof SeaSerpent) && !other.isSpectator())) {
            this.wreck(level, other);
            if (!this.bite(level, other, 1.0F)) continue;
            Vec3 way = new Vec3(this.getX() - other.getX(), 0.0, this.getZ() - other.getZ()).normalize().scale(0.3 * size);
            other.setDeltaMovement(other.getDeltaMovement().multiply(0.5, 1.0, 0.5).add(way.x, 0.3 * size, way.z));
            other.needsSync = true;
        }
    }

    /** Faz em pedaços o barco em que ele está. */
    private void wreck(ServerLevel level, Entity sailor) {
        if (!(sailor.getVehicle() instanceof AbstractBoat boat)) return;
        String wood = BuiltInRegistries.ENTITY_TYPE.getKey(boat.getType()).getPath().replaceFirst("(_chest)?_(boat|raft)$", "");
        boat.ejectPassengers();
        if (level.getGameRules().get(GameRules.ENTITY_DROPS)) {
            BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(wood + "_planks")).ifPresent(planks -> boat.spawnAtLocation(level, new ItemStack(planks, 3)));
            boat.spawnAtLocation(level, new ItemStack(Items.STICK, 2));
        }
        boat.kill(level);
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) {
        this.close = this.random.nextBoolean();
        return super.killedEntity(level, victim, source);
    }

    @Override
    boolean scares(PathfinderMob other) {
        return true;
    }

    // ---------------------------------------------------------------- saque e voz

    /** Quanto maior ela é, mais escamas e presas deixa; a ancestral, o dobro. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        float share = this.getScale() * (this.isAncient() ? 2.0F : 1.0F);
        this.spawnAtLocation(level, new ItemStack(BeastItems.SERPENT_SCALES.get(Math.floorMod(this.getVariant(), COLORS.size())), 1 + this.random.nextInt(1 + Mth.ceil(share * 3.0F))));
        this.spawnAtLocation(level, new ItemStack(BeastItems.SERPENT_FANG, 1 + this.random.nextInt(1 + Mth.ceil(share * 2.0F))));
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return super.getBaseExperienceReward(level) * (this.isAncient() ? 2 : 1);
    }

    private void speak() {
        if (this.idle()) this.animate(MowzAnim.SERPENT_SPEAK);
    }

    @Override
    public void playAmbientSound() {
        this.speak();
        super.playAmbientSound();
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        this.speak();
        super.playHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("sea_serpent_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("sea_serpent_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("sea_serpent_die");
    }

    // ---------------------------------------------------------------- objetivos

    /** Encalhada, arrasta-se até a água mais perto. */
    private final class BackToWater extends Goal {
        private @Nullable BlockPos water;

        BackToWater() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            SeaSerpent self = SeaSerpent.this;
            if (self.isInWater() || !self.onGround()) return false;
            if (self.random.nextInt(reducedTickDelay(10)) != 0) return false;
            this.water = null;
            double near = Double.MAX_VALUE;
            for (BlockPos pos : BlockPos.betweenClosed(self.blockPosition().offset(-16, -5, -16), self.blockPosition().offset(16, 3, 16))) {
                double far = pos.distSqr(self.blockPosition());
                if (far >= near || !self.isWater(pos)) continue;
                near = far;
                this.water = pos.immutable();
            }
            return this.water != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.water != null && !SeaSerpent.this.isInWater();
        }

        @Override
        public void tick() {
            if (this.water != null) SeaSerpent.this.moveControl.setWantedPosition(this.water.getX() + 0.5, this.water.getY(), this.water.getZ() + 0.5, 1.0);
        }
    }

    /** Salta em cima de quem está fora d'água ou à tona. */
    private final class Pounce extends Goal {
        Pounce() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            SeaSerpent self = SeaSerpent.this;
            LivingEntity target = self.getTarget();
            if (target == null || self.rest > 0 || !self.isInWater() || self.distanceToSqr(target) >= 300.0 || !self.isNearSurface()) return false;
            return !target.isInWater() || !self.isWater(BlockPos.containing(target.getX(), target.getY() + Math.ceil(target.getBbHeight()), target.getZ()));
        }

        @Override
        public boolean canContinueToUse() {
            return SeaSerpent.this.isLeaping() && SeaSerpent.this.getTarget() != null;
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            SeaSerpent self = SeaSerpent.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            self.lookAt(target, 360.0F, 30.0F);
            self.yBodyRot = self.getYRot();
            double x = target.getX() - self.getX(), z = target.getZ() - self.getZ();
            self.leap(x * 0.09 * Math.min(1.0, Math.abs(x)), 1.0 + self.random.nextFloat() * 0.8, z * 0.09 * Math.min(1.0, Math.abs(z)));
        }

        @Override
        public void tick() {
            LivingEntity target = SeaSerpent.this.getTarget();
            if (target != null && SeaSerpent.this.level() instanceof ServerLevel level && SeaSerpent.this.distanceTo(target) < 5.0F) SeaSerpent.this.doHurtTarget(level, target);
        }
    }

    /** Vai atrás da presa; quando prefere soprar, só até uma boa distância. */
    private final class Chase extends Goal {
        private int wait;

        Chase() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = SeaSerpent.this.getTarget();
            return target != null && target.isAlive() && SeaSerpent.this.isInWater();
        }

        @Override
        public void start() {
            this.wait = 0;
        }

        @Override
        public void stop() {
            SeaSerpent.this.navigation.stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            SeaSerpent self = SeaSerpent.this;
            LivingEntity target = self.getTarget();
            if (target == null || !(self.level() instanceof ServerLevel level)) return;
            self.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (self.touches(target)) self.doHurtTarget(level, target);
            if (!self.close && self.distanceToSqr(target) < 100.0 * self.getScale()) {
                self.navigation.stop();
                return;
            }
            if (--this.wait <= 0) {
                this.wait = 10;
                self.navigation.moveTo(target, 1.0);
            }
            // a água pode ser estreita demais para um caminho; aí ela vai direto
            if (self.navigation.isDone()) self.moveControl.setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
        }
    }

    /** À toa, salta fora d'água e mergulha adiante. */
    private final class Breach extends JumpGoal {
        private static final int[] STEPS = {0, 2, 4, 5, 6, 7};

        @Override
        public boolean canUse() {
            SeaSerpent self = SeaSerpent.this;
            if (self.rest > 0 || self.getTarget() != null || !self.isInWater() || self.random.nextInt(reducedTickDelay(4)) != 0) return false;
            Direction way = self.getMotionDirection();
            for (int step : STEPS) {
                BlockPos pos = self.blockPosition().relative(way, step);
                if (!self.isWater(pos) || !self.level().getBlockState(pos.above()).isAir() || !self.level().getBlockState(pos.above(2)).isAir()) return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return SeaSerpent.this.isLeaping();
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public void start() {
            Direction way = SeaSerpent.this.getMotionDirection();
            SeaSerpent.this.leap(way.getStepX() * 0.6, 1.0 + SeaSerpent.this.random.nextFloat() * 0.8, way.getStepZ() * 0.6);
        }
    }

    /** Vira devagar e desliza para onde quer ir. */
    private final class Glide extends MoveControl<SeaSerpent> {
        Glide() {
            super(SeaSerpent.this);
        }

        @Override
        public void tick() {
            SeaSerpent self = SeaSerpent.this;
            if (self.isInWater()) self.setDeltaMovement(self.getDeltaMovement().add(0.0, 0.005, 0.0));
            if (this.operation != MoveControl.Operation.MOVE_TO) {
                self.setSpeed(0.0F);
                self.setZza(0.0F);
                self.setYya(0.0F);
                return;
            }
            this.operation = MoveControl.Operation.WAIT;
            double x = this.wantedX - self.getX(), y = this.wantedY - self.getY(), z = this.wantedZ - self.getZ();
            if (x * x + y * y + z * z < 2.5E-7) return;
            self.setYRot(this.rotlerp(self.getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90.0F, 10.0F));
            self.yBodyRot = self.yHeadRot = self.getYRot();
            float pace = (float) (this.speedModifier * 3.0);
            if (!self.isInWater()) {
                self.setSpeed(pace * 0.1F);
                return;
            }
            self.setSpeed(pace * 0.02F);
            self.setDeltaMovement(self.getDeltaMovement().add(0.0, self.getSpeed() * Math.clamp(y, -4.0, 4.0) * 0.6, 0.0));
            self.setZza(pace);
        }
    }
}
