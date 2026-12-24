package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.JumpGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.SwimNodeEvaluator;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** O verme da morte: nada na areia como no mar, salta dela para morder e, quando é grande, arremessa o chão junto. */
public class DeathWorm extends IceMount implements BodyPart.Body {
    /** As cores, como estão nas tabelas de saque. */
    public static final List<String> COLORS = List.of("yellow", "red", "white");
    /** A idade em que o do ovo para de crescer, e a do que nasce solto no deserto. */
    public static final int GROWN = 5, WILD = 10;
    private static final int JUMPING = OWN << 10, GROWTH = 1000, FUSE = 60;
    private static final float GIANT = 3.0F, BIGGEST = 7.0F;
    private final BodyPart[] parts = new BodyPart[7];
    private final Sway tailSway = new Sway();
    /** O tamanho de nascença e a idade; os dois fazem o corpo de agora. */
    private float size = 1.0F;
    private int years = WILD, growth;
    /** Quanto falta do salto, para o próximo e para a dinamite engolida. */
    private int leap, rest, fuse = -1;
    private @Nullable UUID feeder;

    public DeathWorm(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Burrow();
        // para ele a areia é que é a água, e o ar rente a ela, o salto
        this.setPathfindingMalus(PathType.WATER, 0.0F);
        this.setPathfindingMalus(PathType.BREACH, 2.0F);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
        this.resize();
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new SandNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new Swallow());
        this.goalSelector.addGoal(3, new Hunt());
        this.goalSelector.addGoal(4, new Leap());
        this.goalSelector.addGoal(5, new Roam());
        this.goalSelector.addGoal(6, new Return());
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !DeathWorm.this.isBuried() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !DeathWorm.this.isBuried() && super.canContinueToUse();
            }
        });
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(3, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(4, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 20, false, false, (other, level) -> this.hunts(other)) {
            @Override
            protected AABB getTargetSearchArea(double range) {
                return this.mob.getBoundingBox().inflate(range, 6.0, range);
            }
        });
    }

    /** O selvagem caça gente; monstro, só depois de crescido, e o do dono não caça outra coisa. */
    private boolean hunts(LivingEntity other) {
        if (other.isInWater() || other instanceof DeathWorm || this.isOwnedBy(other)) return false;
        if (other instanceof Player) return !this.isTame();
        return other instanceof Enemy && this.years > 3 && fairGame(other);
    }

    // ---------------------------------------------------------------- tamanho

    /** O corpo de agora: o de nascença vezes a idade, que para em cinco no do ovo. */
    public final float girth() {
        return Math.min(this.size * this.years / 5.0F, BIGGEST);
    }

    public final boolean isGiant() {
        return this.girth() > GIANT;
    }

    public final int years() {
        return this.years;
    }

    /** Dá-lhe este tamanho e esta idade, com a vida cheia. */
    public final void grow(float size, int years) {
        this.size = size;
        this.years = years;
        this.resize();
        this.setHealth(this.getMaxHealth());
    }

    private void resize() {
        float girth = this.girth();
        this.getAttribute(Attributes.SCALE).setBaseValue(girth);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Math.min(0.2, 0.15 * girth));
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.max(1.0, this.kind().damage * girth));
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(6.0, this.kind().health * girth));
    }

    /** Um tamanho de nascença ao acaso; o gigante tem quatro vezes isto. */
    public static float birthSize(net.minecraft.util.RandomSource random) {
        return 0.25F + random.nextFloat() * 0.35F;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(COLORS.size()));
        this.grow(birthSize(this.random) * (this.random.nextInt(20) == 0 ? 4.0F : 1.0F), WILD);
        return data;
    }

    @Override
    protected int packSize() {
        return 0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("Size", this.size);
        output.putInt("Years", this.years);
        output.putInt("Growth", this.growth);
        if (this.fuse >= 0) output.putInt("Fuse", this.fuse);
        output.storeNullable("Feeder", UUIDUtil.CODEC, this.feeder);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.size = input.getFloatOr("Size", 1.0F);
        this.years = Math.max(1, input.getIntOr("Years", WILD));
        this.growth = input.getIntOr("Growth", 0);
        this.fuse = input.getIntOr("Fuse", -1);
        this.feeder = input.read("Feeder", UUIDUtil.CODEC).orElse(null);
        this.resize();
    }

    // ---------------------------------------------------------------- a areia

    /** Este bloco não o segura: ele passa por dentro. Quem o monta não caberia lá, e aí a areia volta a ser chão. */
    public final boolean slips(BlockState state) {
        return state.is(BlockTags.SAND) && !this.isVehicle();
    }

    /** Está dentro da areia. */
    public final boolean isBuried() {
        return !this.isVehicle() && this.level().getBlockState(this.blockPosition()).is(BlockTags.SAND);
    }

    /** O primeiro vazio acima dele. */
    private BlockPos surface() {
        BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
        while (pos.getY() < this.level().getMaxY() && !this.level().getBlockState(pos).isAir()) pos.move(Direction.UP);
        return pos.immutable();
    }

    /** A luz da superfície, que é a que o desenho usa; debaixo da areia ele sairia preto. */
    public final int light(LightLayer layer) {
        return this.level().getBrightness(layer, BlockPos.containing(this.getEyePosition()).getY() < this.level().getMaxY() ? this.surface() : this.blockPosition());
    }

    @Override
    public boolean isInWall() {
        return !this.isBuried() && super.isInWall();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !source.is(DamageTypes.IN_WALL) && !source.is(DamageTypes.FALLING_BLOCK) && super.hurtServer(level, source, damage);
    }

    /** Dentro da areia nada pesa: ele fica na altura em que está. */
    @Override
    protected double getDefaultGravity() {
        return this.isBuried() ? 0.0 : super.getDefaultGravity();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.isNoAi() || !this.isBuried()) return;
        // a areia o segura aos poucos; preso num paredão, ele sobe
        this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.9, 1.0).add(0.0, this.horizontalCollision ? 0.05 : 0.0, 0.0));
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {}

    // ---------------------------------------------------------------- o corpo

    @Override
    public int partCount() {
        return this.parts.length;
    }

    @Override
    public Vec3 partAt(int index) {
        return this.ahead(-0.8 * (index + 1) * this.getScale(), 0.0, 0.0);
    }

    @Override
    public EntityDimensions partSize(int index) {
        return EntityDimensions.scalable(0.7F, 0.7F).scale(this.getScale());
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
        this.leans.toward(Lean.JUMP, this.marked(JUMPING), 1.0F, 5.0F);
        if (!(this.level() instanceof ServerLevel level)) this.tailSway.turn(this.yBodyRotO, this.yBodyRot, 90.0F, 20, 5.0F, 1.0F, false);
        else if (this.isDeadOrDying()) BodyPart.detach(this.parts);
        else if (this.tickCount % 20 == 1) BodyPart.attach(level, this, this.parts);
    }

    /** A areia que ele levanta por onde passa. */
    @Override
    protected void tickShow() {
        if (!this.isBuried()) return;
        BlockPos top = this.surface();
        BlockState ground = this.level().getBlockState(top.below());
        if (ground.isSolidRender()) this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getRandomX(1.0), top.getY() + 0.5, this.getRandomZ(1.0), this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02);
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        if (this.leap > 0) {
            this.setXRot((float) -this.getDeltaMovement().y * Mth.RAD_TO_DEG);
            if (this.isBuried() || this.onGround()) this.leap--;
        }
        this.mark(JUMPING, this.leap > 0);
        if (this.isBuried() && this.tickCount % 10 == 0) this.playSound(SoundEvents.SAND.breakSound().orElseThrow().value(), 1.0F, 0.5F);
        if (this.years < GROWN && ++this.growth > GROWTH) {
            this.growth = 0;
            this.grow(this.size, this.years + 1);
            this.cloud(level, ParticleTypes.HAPPY_VILLAGER, Mth.ceil(10.0F * this.girth()));
        }
        if (this.fuse >= 0 && this.fuse-- == 0) this.burst(level);
        if (this.rider() != null && this.pressed(KEY_STRIKE) && this.idle()) this.snap(level, null);
    }

    // ---------------------------------------------------------------- golpes

    /** O bote da boca; o grande às vezes leva o chão junto. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!this.idle()) return false;
        this.snap(level, target);
        return true;
    }

    private void snap(ServerLevel level, @Nullable Entity target) {
        this.animate(MowzAnim.DEATHWORM_BITE);
        this.cry(this.isGiant() ? "deathworm_giant_attack" : "deathworm_attack", 1.0F, 1.0F);
        float girth = this.girth();
        if (girth <= 1.0F || this.random.nextInt(3) != 0) return;
        if (target != null) this.heave(level, target.position(), girth);
        else this.heave(level, this.ahead(1.5 * girth, 0.0, 0.0), girth * 0.75F);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim != MowzAnim.DEATHWORM_BITE || tick != 5) return;
        Player rider = this.rider();
        LivingEntity target = rider != null ? this.sought(rider, 3.0) : this.getTarget();
        if (target == null || rider == null && this.distanceTo(target) >= Math.min(4.0F, 4.0F * this.girth())) return;
        this.bite(level, target, 1.0F);
        if (rider == null) this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.4, 0.0));
    }

    /** Uma explosão que, em vez de quebrar os blocos, os joga para o alto. */
    private void heave(ServerLevel level, Vec3 at, float power) {
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        Set<BlockPos> loose = new LinkedHashSet<>();
        level.explode(this, null, new ExplosionDamageCalculator() {
            @Override
            public boolean shouldBlockExplode(Explosion explosion, BlockGetter getter, BlockPos pos, BlockState state, float left) {
                if (!state.isAir() && !state.liquid() && !state.hasBlockEntity()) loose.add(pos.immutable());
                return false;
            }
        }, at, power, false, Level.ExplosionInteraction.MOB);
        for (BlockPos pos : loose) {
            FallingBlockEntity block = FallingBlockEntity.fall(level, pos, level.getBlockState(pos));
            Vec3 way = block.getEyePosition().subtract(at);
            block.setDeltaMovement(way.scale(Math.max(0.0, 1.0 - way.length() / (power * 2.0))));
            block.needsSync = true;
        }
    }

    /** A dinamite engolida estoura lá dentro, e quem a deu leva a fama. */
    private void burst(ServerLevel level) {
        Player player = this.feeder == null ? null : level.getPlayerByUUID(this.feeder);
        level.explode(this, this.damageSources().explosion(this, player), null, this.position(), 2.5F * this.girth(), false, Level.ExplosionInteraction.MOB);
        this.hurtServer(level, this.damageSources().explosion(this, player), Float.MAX_VALUE);
    }

    /** Engole a dinamite; daí a três segundos ela estoura. */
    private void swallow(ItemEntity item) {
        if (item.getOwner() instanceof Player player) this.feeder = player.getUUID();
        item.getItem().shrink(1);
        if (item.getItem().isEmpty()) item.discard();
        this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
        this.animate(MowzAnim.DEATHWORM_BITE);
        this.fuse = FUSE;
    }

    /** O do dono se cura com o que mata. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) {
        if (!this.isTame()) return super.killedEntity(level, victim, source);
        this.heal(14.0F);
        return false;
    }

    @Override
    public boolean turnsToStone() {
        return false;
    }

    @Override
    boolean scares(PathfinderMob other) {
        return !this.isTame();
    }

    // ---------------------------------------------------------------- montado

    /** Monta-se com uma vara de pescar em cada mão, e até o selvagem se deixa montar. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.years < GROWN || player.isPassenger() || this.isVehicle() || !player.getMainHandItem().is(Items.FISHING_ROD) || !player.getOffhandItem().is(Items.FISHING_ROD)) return super.mobInteract(player, hand);
        if (this.level().isClientSide()) return InteractionResult.SUCCESS;
        // ninguém cabe dentro da areia: ele sobe antes
        if (this.isBuried()) this.setPos(this.getX(), this.surface().getY(), this.getZ());
        this.setTarget(null);
        this.navigation.stop();
        player.startRiding(this);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (passenger == this.getControllingPassenger()) this.yBodyRot = this.yHeadRot = passenger.getYRot();
        Vec3 at = this.ahead(-0.5 * this.getScale(), 0.0, this.getEyeHeight() - 0.55);
        move.accept(passenger, at.x, at.y, at.z);
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        this.setRot(rider.getYRot(), 0.0F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        if (this.isLocalInstanceAuthoritative() && this.rising() && this.onGround()) this.jumpFromGround();
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        return new Vec3(rider.xxa * 0.25, 0.0, rider.zza < 0.0F ? rider.zza * 0.15 : rider.zza);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        float speed = (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.8F;
        return speed * speed;
    }

    // ---------------------------------------------------------------- saque, voz e desenho

    @Override
    protected String lootName() {
        return "death_worm_" + COLORS.get(Math.floorMod(this.getVariant(), COLORS.size())) + (this.isGiant() ? "_giant" : "");
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return super.getBaseExperienceReward(level) * (this.isGiant() ? 2 : 1);
    }

    private @Nullable SoundEvent voice(String event) {
        return iceSound((this.isGiant() ? "deathworm_giant_" : "deathworm_") + event);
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

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.flying = this.marked(JUMPING);
        look.tail = this.tailSway.radians(partialTick);
    }

    // ---------------------------------------------------------------- objetivos

    private boolean isFree() {
        return !this.isVehicle();
    }

    /** Vai engolir a dinamite largada na areia. */
    private final class Swallow extends Goal {
        private @Nullable ItemEntity bait;

        Swallow() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            DeathWorm self = DeathWorm.this;
            if (!self.isFree() || self.fuse >= 0 || self.random.nextInt(reducedTickDelay(10)) != 0) return false;
            double range = self.getAttributeValue(Attributes.FOLLOW_RANGE), near = Double.MAX_VALUE;
            this.bait = null;
            for (ItemEntity item : self.level().getEntitiesOfClass(ItemEntity.class, self.getBoundingBox().inflate(range, 4.0, range), item -> item.getItem().is(Items.TNT) && self.level().getBlockState(item.blockPosition().below()).is(BlockTags.SAND))) {
                double far = self.distanceToSqr(item);
                if (far >= near) continue;
                near = far;
                this.bait = item;
            }
            return this.bait != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.bait != null && this.bait.isAlive() && DeathWorm.this.isFree();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            this.bait = null;
        }

        @Override
        public void tick() {
            DeathWorm self = DeathWorm.this;
            if (this.bait == null) return;
            if (self.distanceToSqr(this.bait) < 1.0 || self.getBoundingBox().inflate(0.3, 1.0, 0.3).intersects(this.bait.getBoundingBox())) {
                self.swallow(this.bait);
                this.bait = null;
            } else if (self.navigation.isDone()) {
                self.navigation.moveTo(this.bait, 1.0);
            }
        }
    }

    /** Vem à tona, salta em cima da presa e a segue até o salto seguinte. */
    private final class Hunt extends Goal {
        Hunt() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            DeathWorm self = DeathWorm.this;
            return self.getTarget() != null && self.isFree() && self.rest <= 0 && (self.onGround() || self.isBuried());
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = DeathWorm.this.getTarget();
            return target != null && target.isAlive() && DeathWorm.this.isFree();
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
            DeathWorm self = DeathWorm.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            if (self.isBuried() && this.isNear(target)) self.setPos(self.getX(), self.surface().getY() - 0.5, self.getZ());
            if (!this.pounce(target)) self.navigation.moveTo(target, 1.0);
        }

        @Override
        public void stop() {
            DeathWorm.this.setXRot(0.0F);
            DeathWorm.this.navigation.stop();
        }

        private boolean isNear(LivingEntity target) {
            double far = target.position().subtract(DeathWorm.this.position()).horizontalDistance();
            return far > 2.0 && far < 12.0;
        }

        private boolean pounce(LivingEntity target) {
            DeathWorm self = DeathWorm.this;
            if (self.rest > 0 || self.onGround() || !self.isBuried() || !this.isNear(target)) return false;
            self.lookAt(target, 260.0F, 30.0F);
            double x = target.getX() - self.getX(), z = target.getZ() - self.getZ();
            self.setDeltaMovement(self.getDeltaMovement().add(x * 0.06 * Math.min(1.0, Math.abs(x)), (self.isGiant() ? 0.8 : 0.5) + self.random.nextFloat() * 0.5, z * 0.06 * Math.min(1.0, Math.abs(z))));
            self.navigation.stop();
            self.leap = 20;
            self.rest = self.random.nextInt(32) + 64;
            return true;
        }

        @Override
        public void tick() {
            DeathWorm self = DeathWorm.this;
            LivingEntity target = self.getTarget();
            if (target == null || !(self.level() instanceof ServerLevel level)) return;
            if (self.distanceTo(target) < 3.0F && self.hasLineOfSight(target)) self.doHurtTarget(level, target);
            self.tilt();
            if (!this.pounce(target) && self.navigation.isDone()) self.navigation.moveTo(target, 1.0);
        }
    }

    /** À toa, salta fora da areia e mergulha adiante, como um golfinho. */
    private final class Leap extends JumpGoal {
        private static final int[] STEPS = {0, 1, 4, 5, 6, 7};

        @Override
        public boolean canUse() {
            DeathWorm self = DeathWorm.this;
            if (self.random.nextInt(reducedTickDelay(12)) != 0 || self.rest > 0 || !self.isFree() || self.getTarget() != null) return false;
            Direction way = self.getMotionDirection();
            for (int step : STEPS) {
                BlockPos pos = self.blockPosition().relative(way, step);
                if (!self.level().getBlockState(pos).is(BlockTags.SAND) || !self.level().getBlockState(pos.above()).isAir() || !self.level().getBlockState(pos.above(2)).isAir()) return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            DeathWorm self = DeathWorm.this;
            double up = self.getDeltaMovement().y;
            return self.rest > 0 && self.isFree() && !self.onGround() && (up * up >= 0.03 || !self.isBuried());
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public void start() {
            DeathWorm self = DeathWorm.this;
            Direction way = self.getMotionDirection();
            self.setDeltaMovement(self.getDeltaMovement().add(way.getStepX() * 0.6, (self.isGiant() ? 0.7 : 0.4) + self.random.nextFloat() * 0.4, way.getStepZ() * 0.6));
            self.navigation.stop();
            self.leap = 30;
            self.rest = self.random.nextInt(65) + 32;
        }

        @Override
        public void stop() {
            DeathWorm.this.setXRot(0.0F);
        }

        @Override
        public void tick() {
            DeathWorm.this.tilt();
        }
    }

    /** Dentro da areia, vai de um canto a outro; o do dono não se afasta de onde nasceu. */
    private final class Roam extends Goal {
        Roam() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            DeathWorm self = DeathWorm.this;
            if (!self.isFree() || self.getTarget() != null || !self.isBuried() || !self.navigation.isDone() || self.random.nextInt(reducedTickDelay(20)) != 0) return false;
            Vec3 home = self.isTame() ? self.home() : null;
            boolean strayed = home != null && self.position().distanceToSqr(home) > 225.0;
            BlockPos from = strayed ? BlockPos.containing(home) : self.blockPosition();
            for (int i = 0; i < 20; i++) {
                BlockPos pos = from.offset(self.random.nextInt(20) - 10, self.random.nextInt(8) - 4, self.random.nextInt(20) - 10);
                if (self.level().getBlockState(pos).is(BlockTags.SAND)) return self.navigation.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !DeathWorm.this.navigation.isDone() && DeathWorm.this.isFree() && DeathWorm.this.getTarget() == null;
        }

        @Override
        public void stop() {
            DeathWorm.this.navigation.stop();
        }
    }

    /** Fora da areia e sem ter a quem caçar, procura voltar para ela. */
    private final class Return extends Goal {
        Return() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            DeathWorm self = DeathWorm.this;
            if (!self.isFree() || self.isBuried() || self.getTarget() != null && !self.getTarget().isInWater()) return false;
            for (int i = 0; i < 10; i++) {
                BlockPos pos = self.blockPosition().offset(self.random.nextInt(20) - 10, self.random.nextInt(6) - 3, self.random.nextInt(20) - 10);
                if (self.level().getBlockState(pos).is(BlockTags.SAND)) return self.navigation.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !DeathWorm.this.navigation.isDone();
        }
    }

    /** O impulso na direção de onde quer ir, para qualquer lado, como quem nada. */
    private final class Burrow extends MoveControl<DeathWorm> {
        Burrow() {
            super(DeathWorm.this);
        }

        @Override
        public void tick() {
            DeathWorm self = DeathWorm.this;
            if (this.operation != MoveControl.Operation.MOVE_TO || self.navigation.isDone() || !self.isFree()) {
                self.setZza(0.0F);
                return;
            }
            Vec3 way = new Vec3(this.wantedX - self.getX(), this.wantedY - self.getY(), this.wantedZ - self.getZ());
            if (way.lengthSqr() < 2.5E-7) return;
            Vec3 motion = self.getDeltaMovement().add(way.normalize().scale(0.05));
            self.setDeltaMovement(motion);
            if (motion.horizontalDistanceSqr() > 1.0E-6) self.setYRot((float) -Math.toDegrees(Mth.atan2(motion.x, motion.z)));
            self.yBodyRot = self.getYRot();
        }
    }

    /** Os caminhos dele: por dentro da areia e, a um passo do chão, pelo ar. */
    private static final class SandNavigation extends WaterBoundPathNavigation {
        SandNavigation(DeathWorm worm, Level level) {
            super(worm, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            this.nodeEvaluator = new SandNodes();
            return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
        }

        @Override
        protected boolean canUpdatePath() {
            return true;
        }

        @Override
        protected boolean canMoveDirectly(Vec3 from, Vec3 to) {
            return this.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob) {
                @Override
                public VoxelShape getBlockShape(BlockState state, BlockGetter getter, BlockPos pos) {
                    return state.is(BlockTags.SAND) ? Shapes.empty() : super.getBlockShape(state, getter, pos);
                }
            }).getType() == HitResult.Type.MISS;
        }

        @Override
        public boolean isStableDestination(BlockPos pos) {
            return true;
        }

        @Override
        public float getMaxVerticalDistanceToWaypoint() {
            return Math.max(1.0F, this.mob.getBbHeight());
        }
    }

    private static final class SandNodes extends SwimNodeEvaluator {
        SandNodes() {
            super(true);
        }

        private static boolean opens(PathfindingContext context, BlockPos pos) {
            BlockState state = context.getBlockState(pos);
            return state.is(BlockTags.SAND) || state.getCollisionShape(context.level(), pos).isEmpty();
        }

        @Override
        public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int xx = x; xx < x + this.entityWidth; xx++) {
                for (int yy = y; yy < y + this.entityHeight; yy++) {
                    for (int zz = z; zz < z + this.entityDepth; zz++) {
                        if (!opens(context, pos.set(xx, yy, zz))) return PathType.BLOCKED;
                    }
                }
            }
            if (context.getBlockState(pos.set(x, y, z)).is(BlockTags.SAND)) return PathType.WATER;
            // no ar, só até dois blocos acima de onde se apoia
            for (int down = 1; down <= 2; down++) {
                if (!context.getBlockState(pos.set(x, y - down, z)).getCollisionShape(context.level(), pos).isEmpty()) return PathType.BREACH;
            }
            return PathType.BLOCKED;
        }
    }
}
