package net.mysticalcreatures.entity.mowz;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * A Elokosa. De dia é um bichinho que senta, se coça e foge de quem tem força para bater; nas noites com lua vira a fera, que
 * espreita do alto das árvores, grita e caça em bando. Salta dezenas de blocos num arco calculado e se agarra em parede e teto.
 * A Uivante ({@code elokosa_howler}) puxa o bando e tem a foice na cauda; as outras a seguem, e sem ela caçam sozinhas.
 */
public final class Elokosa extends MowzieCreature {
    private static final EntityDataAccessor<Boolean> NIGHT = SynchedEntityData.defineId(Elokosa.class, EntityDataSerializers.BOOLEAN);
    /** De que lado está a parede ou o teto em que ela se segura; para baixo = solta. */
    private static final EntityDataAccessor<Integer> CLING = SynchedEntityData.defineId(Elokosa.class, EntityDataSerializers.INT);
    private static final EntityDimensions SMALL = EntityDimensions.fixed(0.7F, 0.7F);
    private static final int[] ANGLES = {-20, -10, -5, 0, 5, 20, 35, 50, 65, 70, 75, 80};
    private static final double JUMP_REACH = 0.42 * 3.5, GRAVITY = 0.095;
    private static final int STALK_TIME = 700, STALK_AGAIN = 300, SCREAM_FREE = 37;
    private static final EnumSet<MowzAnim> HURTS = EnumSet.of(MowzAnim.ELOKOSA_HURT_GROUND, MowzAnim.ELOKOSA_HURT_WALL, MowzAnim.ELOKOSA_HURT_CEILING);
    private static final EnumSet<MowzAnim> SCREAMS = EnumSet.of(MowzAnim.ELOKOSA_SCREAM_GROUND, MowzAnim.ELOKOSA_SCREAM_WALL, MowzAnim.ELOKOSA_SCREAM_CEILING);
    private static final EnumSet<MowzAnim> SITS = EnumSet.of(MowzAnim.ELOKOSA_SIT_START, MowzAnim.ELOKOSA_SIT, MowzAnim.ELOKOSA_SIT_SCRATCH, MowzAnim.ELOKOSA_SIT_END);
    /** O que um golpe interrompe. */
    private static final EnumSet<MowzAnim> FRAIL = EnumSet.of(MowzAnim.ELOKOSA_ATTACK_SINGLE, MowzAnim.ELOKOSA_ATTACK_COMBO, MowzAnim.ELOKOSA_ATTACK_COMBO_ROAR);

    private final List<Elokosa> pack = new ArrayList<>();
    private @Nullable Elokosa leader;
    private @Nullable UUID leaderId;
    private boolean keepsForm;
    private int formDelay = -1;
    // a espreita
    private boolean stalking = true;
    private int stalkLeft = STALK_TIME, unseen = 16;
    // o combate
    private float threat, lunge;
    private int dodgeWait, attackWait, sitWait, sitFor;
    private boolean scratched;
    // o salto
    private @Nullable Vec3 leapTo, leapWay;
    private boolean leapOnTarget;
    private int airTime, groundTime;
    // a fuga
    private @Nullable LivingEntity scare;
    private boolean cornered;
    private int splatAt = -1;
    // desenho
    private final float[] gait = new float[5], gaitO = new float[5];
    private float swing, swingO, lift, liftO;

    public Elokosa(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.xpReward = this.howls() ? 8 : 7;
        this.sitWait = this.random.nextInt(780);
        this.getAttribute(Attributes.GRAVITY).setBaseValue(GRAVITY);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
        this.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY).setBaseValue(0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(NIGHT, true);
        builder.define(CLING, Direction.DOWN.get3DDataValue());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (NIGHT.equals(accessor)) this.refreshDimensions();
    }

    /** Puxa o bando e tem a foice. */
    public boolean howls() {
        return this.kind().id.equals("elokosa_howler");
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            public boolean isStableDestination(BlockPos pos) {
                // as folhas também servem de chão
                return this.level.getBlockState(pos.below()).isSolid();
            }
        };
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(3, new Leap(this, Leap.Why.STALK, 13, 200, 20));
        this.goalSelector.addGoal(3, new Leap(this, Leap.Why.FLEE, 13, 15, 13));
        this.goalSelector.addGoal(3, new Leap(this, Leap.Why.FIGHT, 30, 300, 20));
        this.goalSelector.addGoal(3, new KeepAway(this, other -> this.stalking && other == this.getTarget(), 6.0, 1.0, 2.0, 3, 10, 7.0));
        this.goalSelector.addGoal(4, new Hunt(this));
        this.goalSelector.addGoal(5, new Flee(this));
        this.goalSelector.addGoal(6, new KeepAway(this, other -> other instanceof Foliaath, 8.0, 2.0, 2.8, 10, 16, 7.0));
        this.goalSelector.addGoal(6, new Sit(this));
        this.goalSelector.addGoal(7, new Leap(this, Leap.Why.WANDER, 25, 200, 30));
        this.goalSelector.addGoal(7, new MoveTowardsRestrictionGoal(this, 1.0));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(3, new Avenge(this));
        this.targetSelector.addGoal(4, new Prey<>(this, Player.class));
        this.targetSelector.addGoal(4, new Prey<>(this, Umvuthana.class));
        this.targetSelector.addGoal(4, new Prey<>(this, Umvuthi.class));
    }

    // ---------------------------------------------------------------- a forma

    public boolean isNight() {
        return this.entityData.get(NIGHT);
    }

    /** Em que fase está a lua, de 0 (cheia) a 7. */
    public static int moon(Level level, BlockPos pos) {
        return level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, Vec3.atCenterOf(pos)).index();
    }

    static boolean daytime(Level level) {
        if (level.dimensionType().defaultClock().isEmpty()) return false;
        long time = Math.floorMod(level.getDefaultClockTime(), 24000L);
        return time < 12542L || time >= 23458L;
    }

    /** A lua chama: é noite, e não de lua nova. O Eclipse, que cobre todo efeito, cobre também a maldição da lua. */
    private boolean called() {
        return !daytime(this.level()) && moon(this.level(), this.blockPosition()) != 4 && !this.hasEffect(MowzEffects.ECLIPSED);
    }

    /** Troca de forma na hora, com a mesma parte da vida. */
    public void become(boolean night) {
        float part = this.getHealth() / this.getMaxHealth(), tall = this.getBbHeight();
        double y = this.getY();
        this.entityData.set(NIGHT, night);
        this.fit(night);
        this.setHealth(this.getMaxHealth() * part);
        if (!night) this.setTarget(null);
        // no teto, quem fica no lugar são as mãos
        if (this.cling() == Direction.UP) this.setPos(this.getX(), y + tall - this.getBbHeight(), this.getZ());
    }

    private void fit(boolean night) {
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED), health = this.getAttribute(Attributes.MAX_HEALTH);
        speed.removeModifier(MysticalCreatures.id("elokosa_day"));
        health.removeModifier(MysticalCreatures.id("elokosa_day"));
        if (night) return;
        speed.addTransientModifier(new AttributeModifier(MysticalCreatures.id("elokosa_day"), -0.03, AttributeModifier.Operation.ADD_VALUE));
        health.addTransientModifier(new AttributeModifier(MysticalCreatures.id("elokosa_day"), -14.0, AttributeModifier.Operation.ADD_VALUE));
    }

    /** Fica na forma em que está, faça noite ou dia. */
    public void keepForm() {
        this.keepsForm = true;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return !this.isNight() || pose == Pose.LONG_JUMPING ? SMALL : super.getDefaultDimensions(pose);
    }

    /** Livre para começar outra coisa: parada, sentada, com dor ou no fim do grito. */
    private boolean free() {
        MowzAnim now = this.anim();
        return this.idle() || SITS.contains(now) || HURTS.contains(now) || SCREAMS.contains(now) && this.animTick() >= SCREAM_FREE;
    }

    // ---------------------------------------------------------------- a vida

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.dodgeWait > 0) this.dodgeWait--;
        if (this.attackWait > 0) this.attackWait--;
        this.threat = Math.max(0.0F, this.threat - 0.01F);
        this.lead(level);
        this.changeForm();
        boolean night = this.isNight();
        LivingEntity target = this.getTarget();
        if (!night && target != null) {
            this.setTarget(null);
            target = null;
        }
        if (this.sitWait > 0 && !night && this.scare == null && !this.clings()) this.sitWait--;
        if (target != null && this.stalking) {
            this.stalkLeft--;
            this.unseen = Math.clamp(this.unseen + (this.watchedBy(target) ? -1 : 1), 0, 16);
            if (this.unseen == 0 || target instanceof Mob mob && mob.getTarget() == this) this.stalkLeft = 0;
        } else {
            this.unseen = 16;
            if (target == null && night && this.tickCount % 2 == 0) {
                if (this.stalkLeft >= STALK_AGAIN) this.stalking = true;
                if (this.stalkLeft < STALK_TIME) this.stalkLeft++;
            }
        }
        if (this.holds(this.anim())) this.getNavigation().stop();
    }

    private void changeForm() {
        if (this.keepsForm || this.called() == this.isNight()) {
            this.formDelay = -1;
            return;
        }
        if (this.formDelay < 0) this.formDelay = 5 + this.random.nextInt(5);
        else if (this.formDelay > 0) this.formDelay--;
        else if (this.free()) {
            this.formDelay = -1;
            this.animate(this.isNight() ? this.posed(MowzAnim.ELOKOSA_TRANSFORM_NIGHT_TO_DAY, MowzAnim.ELOKOSA_TRANSFORM_NIGHT_TO_DAY_WALL, MowzAnim.ELOKOSA_TRANSFORM_NIGHT_TO_DAY_CEILING)
                    : this.posed(MowzAnim.ELOKOSA_TRANSFORM_DAY_TO_NIGHT, MowzAnim.ELOKOSA_TRANSFORM_DAY_TO_NIGHT_WALL, MowzAnim.ELOKOSA_TRANSFORM_DAY_TO_NIGHT_CEILING));
        }
    }

    /** O alvo está olhando para ela, e a vê. */
    private boolean watchedBy(LivingEntity target) {
        Vec3 way = new Vec3(this.getX() - target.getX(), this.getEyeY() - target.getEyeY(), this.getZ() - target.getZ()).normalize();
        return target.getViewVector(1.0F).dot(way) > 0.9 && target.hasLineOfSight(this);
    }

    public boolean isStalking() {
        return this.stalking;
    }

    /** Para de espreitar daqui a no máximo tantos ticks. */
    private void rouse(int ticks) {
        if (this.stalking && this.getTarget() != null) this.stalkLeft = this.random.nextInt(ticks);
    }

    // ---------------------------------------------------------------- o bando

    private void follow(Elokosa howler) {
        this.leader = howler;
        this.leaderId = howler.getUUID();
        if (!howler.pack.contains(this)) howler.pack.add(this);
    }

    private void lead(ServerLevel level) {
        if (this.howls()) {
            this.pack.removeIf(one -> one.isRemoved() || !one.isAlive());
            return;
        }
        if (this.leader == null && this.leaderId != null && this.tickCount % 20 == 0 && level.getEntity(this.leaderId) instanceof Elokosa howler && howler.isAlive()) this.follow(howler);
        if (this.leader == null) return;
        if (!this.leader.isAlive() || this.leader.isRemoved()) {
            this.leader = null;
            this.leaderId = null;
            this.clearHome();
            return;
        }
        if (this.tickCount % 10 == 0) this.setHomeTo(this.leader.blockPosition(), 16);
        if (this.leader.getTarget() != null && this.isNight()) this.setTarget(this.leader.getTarget());
    }

    /** A Uivante caça por todas; as outras só escolhem quando não a têm. */
    private boolean hunts() {
        return this.isNight() && (this.howls() || this.leader == null && this.leaderId == null);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, group);
        this.become(this.called());
        if (this.howls()) {
            int size = 3 + this.random.nextInt(2);
            for (int i = 0; i < size; i++) {
                if (!(Kind.byId("elokosa").type().create(level.getLevel(), EntitySpawnReason.MOB_SUMMONED) instanceof Elokosa one)) break;
                one.snapTo(this.getX() + 0.1 * Mth.cos(Mth.TWO_PI / size * i), this.getY(), this.getZ() + 0.1 * Mth.sin(Mth.TWO_PI / size * i), this.getYRot(), 0.0F);
                one.follow(this);
                one.finalizeSpawn(level, difficulty, reason, null);
                level.addFreshEntity(one);
            }
        }
        // do ovo ela pula para a parede ou o teto que estiver atrás, longe de quem a soltou
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE && level.getNearestPlayer(this, 5.0) instanceof Player player) this.grab(this.position().subtract(player.position()).normalize());
        return data;
    }

    /** Nasce de dia, em cima das árvores da selva, longe de outro bando, de aldeões, do Umvuthi e de bichos mansos. */
    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (!below.is(BlockTags.LEAVES) && !below.is(BlockTags.LOGS) || !daytime(level.getLevel())) return false;
        if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) return false;
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(20.0, 10.0, 20.0),
                one -> one instanceof Elokosa other && other.howls() || one instanceof Villager || one instanceof Umvuthi || one instanceof Animal).isEmpty();
    }

    /** De noite ninguém some. */
    @Override
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || !daytime(this.level()) || this.leader != null || this.leaderId != null;
    }

    /** O bando some junto com a Uivante. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason == RemovalReason.DISCARDED && this.howls() && !this.level().isClientSide()) List.copyOf(this.pack).forEach(Entity::discard);
        super.remove(reason);
    }

    @Override
    protected String lootName() {
        if (!this.isNight()) return "elokosa";
        return "elokosa_night_" + phase(moon(this.level(), this.blockPosition()));
    }

    /** O nome da lua nas mãos e nas patas dela; a nova não tem noite. */
    private static String phase(int moon) {
        return switch (moon) {
            case 0 -> "full";
            case 1, 7 -> "gibbous";
            case 2, 6 -> "half";
            default -> "crescent";
        };
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Night", this.isNight());
        output.putBoolean("KeepsForm", this.keepsForm);
        output.putInt("Cling", this.cling().get3DDataValue());
        output.putBoolean("Stalking", this.stalking);
        output.putInt("StalkLeft", this.stalkLeft);
        output.storeNullable("Leader", UUIDUtil.CODEC, this.leaderId);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        boolean night = input.getBooleanOr("Night", true);
        this.entityData.set(NIGHT, night);
        this.fit(night);
        this.setHealth(Math.min(input.getFloatOr("Health", this.getMaxHealth()), this.getMaxHealth()));
        this.keepsForm = input.getBooleanOr("KeepsForm", false);
        this.entityData.set(CLING, input.getIntOr("Cling", 0));
        this.stalking = input.getBooleanOr("Stalking", true);
        this.stalkLeft = input.getIntOr("StalkLeft", STALK_TIME);
        this.leaderId = input.read("Leader", UUIDUtil.CODEC).orElse(null);
    }

    // ---------------------------------------------------------------- agarrada

    public Direction cling() {
        return Direction.from3DDataValue(this.entityData.get(CLING));
    }

    public boolean clings() {
        return this.cling() != Direction.DOWN;
    }

    /** A versão da animação para o chão, a parede ou o teto. */
    private MowzAnim posed(MowzAnim ground, MowzAnim wall, MowzAnim ceiling) {
        Direction side = this.cling();
        return side == Direction.DOWN ? ground : side == Direction.UP ? ceiling : wall;
    }

    /** No chão, agarrada ou dentro de algum líquido: tem de onde saltar. */
    private boolean settled() {
        return this.clings() || this.onGround() || this.isInWater() || this.isInLava();
    }

    private void letGo() {
        if (!this.clings()) return;
        this.entityData.set(CLING, Direction.DOWN.get3DDataValue());
    }

    /** No ar, caindo ou perto de onde queria chegar: segura no que estiver ao alcance. */
    private boolean tryGrab(int air) {
        if (this.onGround() || air <= 1 || this.getDeltaMovement().y >= 0.0 && this.leapTo != null && this.distanceToSqr(this.leapTo) >= 2.0) return false;
        if (this.getInBlockState().is(BlockTags.CLIMBABLE)) {
            this.entityData.set(CLING, this.getDirection().get3DDataValue());
            this.setDeltaMovement(Vec3.ZERO);
            return true;
        }
        return this.grab(this.leapTo != null ? this.leapTo.subtract(this.position()).normalize() : this.getDeltaMovement().normalize());
    }

    private boolean grab(Vec3 way) {
        Vec3 from = this.position().add(0.0, this.getBbHeight() / 2.0F, 0.0);
        int tries = 0;
        for (VoxelShape shape : this.level().getBlockCollisions(this, this.getBoundingBox().expandTowards(this.getDeltaMovement().scale(0.5).add(way)).inflate(0.2))) {
            if (tries++ >= 8) return false;
            BlockHitResult hit = this.level().clip(new ClipContext(from, shape.bounds().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() == HitResult.Type.BLOCK && this.grab(hit.getLocation(), hit.getDirection().getOpposite())) return true;
        }
        return false;
    }

    /** Gruda numa face, se o corpo couber ali. */
    private boolean grab(Vec3 at, Direction side) {
        if (side == Direction.DOWN) return false;
        EntityDimensions size = this.getDimensions(Pose.STANDING);
        double gap = size.width() / 2.0 + 0.001;
        Vec3 spot = side == Direction.UP ? at.subtract(0.0, size.height() + 0.001, 0.0) : at.subtract(side.getStepX() * gap, size.height() / 2.0, side.getStepZ() * gap);
        if (!this.level().noCollision(this, size.makeBoundingBox(spot))) return false;
        this.entityData.set(CLING, side.get3DDataValue());
        this.setPose(Pose.STANDING);
        this.refreshDimensions();
        this.setPos(spot);
        this.setDeltaMovement(Vec3.ZERO);
        this.faceOut();
        this.needsSync = true;
        return true;
    }

    /** De costas para a parede. */
    private void faceOut() {
        if (this.cling().getAxis().isVertical()) return;
        this.setYRot(this.cling().getOpposite().toYRot());
        this.yRotO = this.yBodyRotO = this.yBodyRot = this.getYRot();
    }

    private boolean stillHolds() {
        if (this.getInBlockState().is(BlockTags.CLIMBABLE)) return true;
        Vec3 way = this.cling().getUnitVec3().scale(0.5);
        return this.level().getBlockCollisions(this, this.getBoundingBox().inflate(0.2).expandTowards(way)).iterator().hasNext();
    }

    @Override
    public void tick() {
        if (this.clings()) this.setDeltaMovement(Vec3.ZERO);
        super.tick();
        if (this.clings()) this.faceOut();
        if (!this.level().isClientSide()) {
            if (this.clings() && !this.stillHolds()) this.letGo();
            return;
        }
        System.arraycopy(this.gait, 0, this.gaitO, 0, this.gait.length);
        double dx = this.getX() - this.xo, dz = this.getZ() - this.zo, length = Math.sqrt(dx * dx + dz * dz);
        double turn = length < 1.0E-3 ? 0.0 : Mth.atan2(dz, dx) - Math.toRadians(this.yBodyRot + 90.0F);
        float front = (float) Math.cos(turn), side = (float) Math.sin(turn), limit = this.isNight() ? 0.9F : 0.7F;
        boolean runs = this.walkAnimation.speed() > (this.gait[4] > 0.5F ? limit * 0.777F : limit) && !this.marked(FLAG);
        float[] want = {Math.max(0.0F, front), Math.max(0.0F, -front), Math.max(0.0F, -side), Math.max(0.0F, side), runs ? 1.0F : 0.0F};
        for (int i = 0; i < want.length; i++) this.gait[i] += (want[i] - this.gait[i]) * 0.3F;
        // a cauda fica para trás na virada e na queda
        this.swingO = this.swing;
        this.liftO = this.lift;
        this.swing += (Math.clamp(Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO) * 0.05F, -0.5F, 0.5F) - this.swing) * 0.25F;
        this.lift += (Math.clamp((float) (this.getY() - this.yo) * 0.5F, -0.5F, 0.5F) - this.lift) * 0.25F;
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.clings()) super.travel(input);
    }

    @Override
    public boolean isPushable() {
        return !this.clings() && super.isPushable();
    }

    @Override
    public void push(double x, double y, double z) {
        if (!this.clings()) super.push(x, y, z);
    }

    @Override
    public boolean onClimbable() {
        return this.getPose() != Pose.LONG_JUMPING && super.onClimbable();
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- o salto

    /** A velocidade que leva o corpo daqui até lá num arco sem bater em nada, com o primeiro ângulo que servir. */
    private @Nullable Vec3 arc(Vec3 to) {
        int[] angles = ANGLES.clone();
        for (int i = angles.length - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1), kept = angles[i];
            angles[i] = angles[j];
            angles[j] = kept;
        }
        for (int angle : angles) {
            Vec3 way = this.arc(to, Math.toRadians(angle));
            if (way != null) return way;
        }
        return null;
    }

    private @Nullable Vec3 arc(Vec3 to, double angle) {
        Vec3 from = this.position(), short_ = new Vec3(to.x - from.x, 0.0, to.z - from.z).normalize().scale(0.5), way = to.subtract(short_).subtract(from);
        double far = way.horizontalDistance(), sin = Math.sin(angle), cos = Math.cos(angle);
        if (far < 0.01) return null;
        double power = far * far * GRAVITY / (far * Math.sin(2.0 * angle) - 2.0 * way.y * cos * cos);
        if (!(power > 0.0) || Math.sqrt(power) > JUMP_REACH) return null;
        double speed = Math.sqrt(power), flat = speed * cos, dirX = way.x / far, dirZ = way.z / far;
        int steps = Mth.ceil(far / flat) * 2;
        Vec3 last = from;
        for (int i = 1; i < steps; i++) {
            double gone = far / steps * i, up = sin / cos * gone - gone * gone * GRAVITY / (2.0 * power * cos * cos);
            Vec3 next = new Vec3(from.x + gone * dirX, from.y + up, from.z + gone * dirZ);
            if (i > 1 && !this.clear(last, next)) return null;
            last = next;
        }
        return new Vec3(flat * dirX, speed * sin, flat * dirZ).scale(0.95);
    }

    private boolean clear(Vec3 from, Vec3 to) {
        double size = SMALL.width(), length = to.subtract(from).length();
        Vec3 step = to.subtract(from).normalize().scale(size * 0.9), at = from;
        int steps = Mth.ceil(length / size);
        for (int i = 0; i < steps; i++) {
            at = i == steps - 1 ? to : at.add(step);
            if (!this.level().noCollision(this, SMALL.makeBoundingBox(at))) return false;
        }
        return true;
    }

    private void leap(Vec3 to, Vec3 way, boolean onTarget) {
        this.leapTo = to;
        this.leapWay = way;
        this.leapOnTarget = onTarget;
        this.airTime = 0;
        this.animate(this.posed(MowzAnim.ELOKOSA_LEAP_START_GROUND, MowzAnim.ELOKOSA_LEAP_START_WALL, MowzAnim.ELOKOSA_LEAP_START_CEILING));
    }

    /** Pula em cima do alvo, dois blocos antes dele. */
    private boolean leapAt(LivingEntity target) {
        Vec3 way = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize(), to = target.position().subtract(way.scale(2.0)), arc = this.arc(to);
        if (arc == null) return false;
        this.leap(to, arc, true);
        return true;
    }

    private void tickLeap(int tick) {
        if (this.leapTo == null || this.leapWay == null) return;
        LivingEntity target = this.getTarget();
        if (this.leapOnTarget && target != null) this.face(target, 30.0F);
        else {
            Vec3 way = this.leapTo.subtract(this.position());
            if (way.horizontalDistanceSqr() > 0.01) this.setYRot((float) Math.toDegrees(Mth.atan2(way.z, way.x)) - 90.0F);
            this.setXRot((float) -Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance())));
        }
        this.yHeadRot = this.yBodyRot = this.getYRot();
        if (tick == 2) {
            this.letGo();
            this.setDiscardFriction(true);
            this.setPose(Pose.LONG_JUMPING);
            this.refreshDimensions();
            this.setDeltaMovement(this.leapWay.scale(1.05));
            this.setOnGround(false);
            this.needsSync = true;
        }
        if (tick <= 2) return;
        this.airTime++;
        if (!this.leapOnTarget) this.tryGrab(this.airTime);
        if (this.onGround() || this.clings() || this.isInWater() || this.isInLava()) this.land();
    }

    private void land() {
        Vec3 way = this.getDeltaMovement().multiply(1.0, 0.0, 1.0);
        if (this.onGround()) this.setDeltaMovement(way.normalize().scale(Math.min(way.length(), 0.01)));
        this.endLeap();
        LivingEntity target = this.getTarget();
        if (target != null && this.isNight() && !this.stalking && target.distanceToSqr(this) < 14.0) {
            this.sound("elokosa.night.attack", 1.0F, this.getVoicePitch());
            this.animate(MowzAnim.ELOKOSA_LEAP_END_SLASH);
        } else {
            this.animate(this.posed(MowzAnim.ELOKOSA_LEAP_END_GROUND, MowzAnim.ELOKOSA_LEAP_END_WALL, MowzAnim.ELOKOSA_LEAP_END_CEILING));
        }
    }

    private void endLeap() {
        this.leapTo = null;
        this.leapWay = null;
        this.setDiscardFriction(false);
        if (this.getPose() != Pose.LONG_JUMPING) return;
        this.setPose(Pose.STANDING);
        this.refreshDimensions();
    }

    // ---------------------------------------------------------------- os golpes

    @Override
    protected boolean holds(MowzAnim anim) {
        if (SCREAMS.contains(anim)) return this.animTick() < 40;
        return anim != MowzAnim.NONE && !HURTS.contains(anim) && !SITS.contains(anim);
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.ELOKOSA_DEATH_START;
    }

    @Override
    protected MowzAnim hurtAnim() {
        return this.posed(MowzAnim.ELOKOSA_HURT_GROUND, MowzAnim.ELOKOSA_HURT_WALL, MowzAnim.ELOKOSA_HURT_CEILING);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.threat = Math.min(1.0F, this.threat + damage * 0.05F);
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive() && (FRAIL.contains(this.anim()) || SITS.contains(this.anim()))) this.animate(this.hurtAnim());
        return hurt;
    }

    /** O grito que acaba com a espreita, dela e de quem caça o mesmo alvo. */
    private void scream(ServerLevel level) {
        this.animate(this.posed(MowzAnim.ELOKOSA_SCREAM_GROUND, MowzAnim.ELOKOSA_SCREAM_WALL, MowzAnim.ELOKOSA_SCREAM_CEILING));
        this.getNavigation().stop();
        this.sound("elokosa.night.scream.long", 3.0F, 0.95F + this.random.nextFloat() * 0.1F);
        this.shake(level, 20.0F, 0.02F, 46, 20);
        for (Elokosa one : level.getEntitiesOfClass(Elokosa.class, this.getBoundingBox().inflate(45.0))) if (one != this && one.getTarget() == this.getTarget()) one.rouse(6);
    }

    private void shriek(float volume, float low) {
        this.sound(this.random.nextBoolean() ? "elokosa.night.scream.short1" : "elokosa.night.scream.short2", volume, low);
    }

    private void step(double power) {
        double yaw = Math.toRadians(this.getYRot());
        this.setDeltaMovement(this.getDeltaMovement().add(-Math.sin(yaw) * power, 0.0, Math.cos(yaw) * power));
    }

    private void hit(ServerLevel level, float power, float push, float range) {
        LivingEntity target = this.getTarget();
        if (target != null && this.reach() <= range) this.strike(level, target, power, push, 0.0F);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        boolean minded = !this.isNoAi();
        switch (anim) {
            case ELOKOSA_LEAP_START_GROUND, ELOKOSA_LEAP_START_WALL, ELOKOSA_LEAP_START_CEILING -> this.tickLeap(tick);
            case ELOKOSA_LEAP_END_SLASH -> {
                this.face(target, 30.0F);
                if (tick == 4) this.hit(level, 1.3F, 1.5F, 3.5F);
            }
            case ELOKOSA_ATTACK_SINGLE -> {
                this.face(target, 30.0F);
                if (tick == 1) this.lunge = target == null ? 1.0F : (float) Mth.clampedMap(target.position().subtract(this.position()).horizontalDistanceSqr(), 4.0, 12.0, 0.01, 1.0);
                if (tick == 3) this.step(0.65 * this.lunge);
                if (tick == 4) this.shriek(1.0F, 0.9F + this.random.nextFloat() * 0.2F);
                if (tick >= 9 && tick <= 11) this.step(0.15 * this.lunge);
                if (tick == 13) this.growl();
                if (tick == 16) this.hit(level, 1.0F, 1.0F, 3.0F);
            }
            case ELOKOSA_ATTACK_COMBO, ELOKOSA_ATTACK_COMBO_ROAR -> {
                boolean roars = anim == MowzAnim.ELOKOSA_ATTACK_COMBO_ROAR;
                this.face(target, 30.0F);
                if (tick >= 2 && tick <= 6) this.step(0.06);
                if (tick >= 7 && tick <= 11 || tick >= 17 && tick <= 21) this.step(0.12);
                if (tick > 27 && tick < (roars ? 37 : 32)) this.step(roars ? 0.025 : 0.04);
                if (tick == 10 || tick == 22) this.growl();
                if (tick == 12 || tick == 22) this.hit(level, 1.0F, 1.0F, 3.0F);
                if (roars && tick == 35) this.shriek(2.0F, 0.9F + this.random.nextFloat() * 0.2F);
                if (tick == 28 && this.howls() && target != null && target.distanceToSqr(this) < 25.0) this.animate(MowzAnim.ELOKOSA_ATTACK_TAIL_SCYTHE);
            }
            case ELOKOSA_ATTACK_TAIL_SCYTHE -> {
                this.face(target, 30.0F);
                if (tick == 3) this.sound("elokosa.night.attack_big", 1.0F, this.getVoicePitch());
                if (tick >= 6 && tick <= 9) this.step(0.3);
                if (tick == 11) this.hit(level, 1.5F, 1.6F, 3.5F);
            }
            case ELOKOSA_BACKFLIP -> {
                this.face(target, 30.0F);
                if (tick == 1) {
                    this.step(-2.0);
                    this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.75, 0.0));
                    this.needsSync = true;
                    this.groundTime = 0;
                }
                if (!minded || tick < 3) return;
                this.groundTime = this.onGround() ? this.groundTime + 1 : 0;
                this.tryGrab(tick - 1);
                if (this.clings() || this.groundTime >= 2 || this.isInWater()) this.animate(this.posed(MowzAnim.ELOKOSA_BACKFLIP_LAND, MowzAnim.ELOKOSA_LEAP_END_WALL, MowzAnim.ELOKOSA_LEAP_END_CEILING));
            }
            case ELOKOSA_SCREAM_GROUND, ELOKOSA_SCREAM_WALL, ELOKOSA_SCREAM_CEILING -> {
                if (target != null) this.getLookControl().setLookAt(target);
                this.getNavigation().stop();
            }
            case ELOKOSA_TRANSFORM_DAY_TO_NIGHT, ELOKOSA_TRANSFORM_DAY_TO_NIGHT_WALL, ELOKOSA_TRANSFORM_DAY_TO_NIGHT_CEILING -> {
                if (!this.clings()) this.keepFacing();
                if (tick == 3) this.sound("elokosa.day.transform", 1.0F, 1.0F);
                if (tick == 15) this.become(true);
                if (tick == 16) this.shriek(1.5F, 0.7F + this.random.nextFloat() * 0.1F);
                if (tick > 32 && tick < 42 && !this.clings()) this.step(0.025);
            }
            case ELOKOSA_TRANSFORM_NIGHT_TO_DAY, ELOKOSA_TRANSFORM_NIGHT_TO_DAY_WALL, ELOKOSA_TRANSFORM_NIGHT_TO_DAY_CEILING -> {
                if (tick == 1) this.sound("elokosa.night.transform", 1.0F, 1.0F);
                if (tick == 10) this.become(false);
            }
            case ELOKOSA_SIT -> {
                if (!minded) return;
                if (tick >= this.sitFor) this.animate(MowzAnim.ELOKOSA_SIT_END);
                else if (!this.scratched && this.random.nextInt(100) == 0) {
                    this.scratched = true;
                    this.sitFor -= tick;
                    this.animate(MowzAnim.ELOKOSA_SIT_SCRATCH);
                }
            }
            case ELOKOSA_DEATH_START -> {
                if (tick == 1) this.setDeltaMovement(this.backward(0.075, 0.02));
                this.groundTime = this.onGround() ? this.groundTime + 1 : 0;
                if (tick < 9 || this.groundTime < 2 && !this.isNoAi()) return;
                this.splatAt = this.deathTime;
                this.animate(MowzAnim.ELOKOSA_DEATH_SPLAT);
                this.sound("misc.groundhit1", 1.0F, this.isNight() ? 1.2F : 1.6F);
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        if (anim == MowzAnim.ELOKOSA_SIT_START || anim == MowzAnim.ELOKOSA_SIT_SCRATCH) this.animate(MowzAnim.ELOKOSA_SIT);
    }

    private void growl() {
        this.sound(this.random.nextBoolean() ? "elokosa.night.attack1" : "elokosa.night.attack2", 1.0F, this.getVoicePitch());
    }

    // ---------------------------------------------------------------- a morte

    private Vec3 backward(double back, double up) {
        double yaw = Math.toRadians(this.getYRot());
        return new Vec3(Math.sin(yaw) * back, up, -Math.cos(yaw) * back);
    }

    /** Voa para trás, de frente para quem a matou, e só cai de vez quando toca o chão. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.isDeadOrDying() || this.level().isClientSide()) return;
        this.endLeap();
        Vec3 from = source.getSourcePosition();
        if (from != null) this.setYRot((float) Math.toDegrees(Mth.atan2(from.z - this.getZ(), from.x - this.getX())) - 90.0F);
        else if (this.cling().getAxis().isHorizontal()) this.setYRot(this.cling().toYRot());
        this.yHeadRot = this.yBodyRot = this.getYRot();
        this.letGo();
        this.groundTime = 0;
        this.setDeltaMovement(this.backward(3.0, 2.6));
        this.needsSync = true;
        for (Elokosa one : List.copyOf(this.pack)) {
            one.leader = null;
            one.leaderId = null;
            one.clearHome();
        }
        this.pack.clear();
    }

    @Override
    protected int deathTicks() {
        return this.splatAt < 0 ? super.deathTicks() : this.splatAt + 19;
    }

    // ---------------------------------------------------------------- sons e partículas

    private @Nullable SoundEvent voice(String name, int first, int last) {
        return mowzSound((this.isNight() ? "elokosa.night." : "elokosa.day.") + name + (first + this.random.nextInt(last - first + 1)));
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        // quem espreita não faz barulho
        return this.isNight() && (this.stalking || SCREAMS.contains(this.anim())) ? null : this.voice("idle", 1, 5);
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return this.isNight() ? this.voice("hurt", 2, 3) : this.voice("hurt", 1, 2);
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return mowzSound(this.isNight() ? "elokosa.night.death" : "elokosa.day.death");
    }

    @Override
    protected void tickShow() {
        // a baba escorre da boca
        if (!this.isNight() || !this.isAlive() || this.random.nextInt(15) != 0) return;
        double yaw = Math.toRadians(this.yHeadRot), side = this.random.nextDouble() * 0.2 - 0.1;
        this.level().addParticle(Puff.of(Puff.Sprite.PIXEL, 0xFFFFFF, 0.06, 0.06, 40).alpha(0.4).fade(Puff.Fade.NONE).moving(1.0, 0.5 * 0.04, 0.0),
                this.getX() - Math.sin(yaw) * 0.72 + Math.cos(yaw) * side, this.getY() + this.getBbHeight() * 0.62, this.getZ() + Math.cos(yaw) * 0.72 + Math.sin(yaw) * side, 0.0, -0.02, 0.0);
    }

    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        switch (anim) {
            case ELOKOSA_TRANSFORM_DAY_TO_NIGHT, ELOKOSA_TRANSFORM_DAY_TO_NIGHT_WALL, ELOKOSA_TRANSFORM_DAY_TO_NIGHT_CEILING -> {
                if (tick > 6 && tick < 14) this.smoke(18, 6.0F);
            }
            case ELOKOSA_TRANSFORM_NIGHT_TO_DAY, ELOKOSA_TRANSFORM_NIGHT_TO_DAY_WALL, ELOKOSA_TRANSFORM_NIGHT_TO_DAY_CEILING -> {
                if (tick > 1 && tick < 9) this.smoke(26, 3.0F);
            }
            default -> { }
        }
    }

    /** Os flocos escuros que escondem a troca de corpo. */
    private void smoke(int count, float divider) {
        for (int i = 0; i < count; i++) {
            this.level().addParticle(Puff.of(Puff.Sprite.PIXEL, 0x060606, 0.22, 0.0, 25 + this.random.nextInt(10)).fade(Puff.Fade.NONE).moving(0.9, -0.003, 0.0),
                    this.getX() + this.random.nextGaussian() * this.getBbWidth() / 3.0, this.getY() + this.random.nextGaussian() * this.getBbHeight() / 3.0 + this.getBbHeight() / divider,
                    this.getZ() + this.random.nextGaussian() * this.getBbWidth() / 3.0, this.random.nextGaussian() * 0.02, 0.05, this.random.nextGaussian() * 0.02);
        }
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        look.pose = this.cling() == Direction.UP ? "idle_ceiling" : this.clings() ? "idle_wall" : this.walkAnimation.speed(partialTick) > 0.05F ? "walk" : "idle";
        look.active = this.isNight();
        look.side = this.howls();
        look.mask = phase(moon(this.level(), this.blockPosition()));
        for (int i = 0; i < this.gait.length; i++) look.values[i] = Mth.lerp(partialTick, this.gaitO[i], this.gait[i]);
        if (this.cling().getAxis().isHorizontal()) {
            // sem bloco em cima, uma das mãos desce para achar onde segurar
            BlockPos hand = BlockPos.containing(this.getX(), this.getY() + this.getBbHeight(), this.getZ()).relative(this.cling());
            if (!this.level().getBlockState(hand).isSolid()) look.values[5] = 1.0F;
        }
        look.values[6] = Mth.lerp(partialTick, this.liftO, this.lift);
        look.values[7] = Mth.lerp(partialTick, this.swingO, this.swing);
        look.headLook = this.isAlive();
    }

    // ---------------------------------------------------------------- objetivos

    /** O salto de um lugar para outro: sorteia faces ao alcance da vista e copas em volta, e vai para a melhor que o arco alcança. */
    private static final class Leap extends Goal {
        private enum Why { WANDER, STALK, FLEE, FIGHT }

        private record Spot(BlockPos block, Direction face, int score) {}

        private static final int REACH = 26, UP = 26, DOWN = -14, LOOKS = 60, TOPS = 40;
        private final Elokosa self;
        private final Why why;
        private final int least, most, luck;
        private int wait, rest;

        Leap(Elokosa self, Why why, int least, int most, int luck) {
            this.self = self;
            this.why = why;
            this.least = least;
            this.most = most;
            this.luck = luck;
            this.wait = this.draw() / 5;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private int draw() {
            return this.least + this.self.getRandom().nextInt(this.most - this.least + 1);
        }

        private boolean wants() {
            LivingEntity target = this.self.getTarget();
            return switch (this.why) {
                case WANDER -> target == null;
                case STALK -> target != null && this.self.isNight() && this.self.stalking && this.self.stalkLeft > 30;
                case FIGHT -> target != null && this.self.isNight() && !this.self.stalking;
                case FLEE -> this.self.scare != null;
            };
        }

        /** Tem pressa: longe demais, baixo demais ou sem ver o alvo; ou o perigo já está perto. */
        private boolean hurries() {
            LivingEntity target = this.self.getTarget();
            if (this.why == Why.FLEE) return this.self.scare != null && this.self.scare.distanceToSqr(this.self) < 144.0;
            if (this.why != Why.STALK || target == null) return false;
            return target.position().subtract(this.self.position()).horizontalDistanceSqr() > 144.0 || this.self.getY() < target.getY() + 6.0 || !this.self.getSensing().hasLineOfSight(target);
        }

        @Override
        public boolean canUse() {
            Elokosa self = this.self;
            if (!self.settled()) return false;
            this.wait--;
            if (this.rest > 0) {
                this.rest--;
                return false;
            }
            if (!self.free() || !this.wants() || this.wait > 0 && !this.hurries()) return false;
            // cada procura custa caro: a próxima só daqui a meio segundo
            this.rest = 5;
            return this.search();
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            this.wait = this.draw();
            this.self.cornered = false;
        }

        private boolean search() {
            Elokosa self = this.self;
            Level level = self.level();
            BlockPos at = self.blockPosition();
            if (!level.hasChunksAt(at.getX() - REACH, at.getZ() - REACH, at.getX() + REACH, at.getZ() + REACH)) return false;
            RandomSource random = self.getRandom();
            List<Spot> spots = new ArrayList<>();
            for (int i = 0; i < LOOKS; i++) {
                Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.7 + 0.2, random.nextGaussian()).normalize().scale(REACH);
                BlockHitResult hit = level.clip(new ClipContext(self.getEyePosition(), self.getEyePosition().add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self));
                if (hit.getType() == HitResult.Type.BLOCK) this.add(spots, hit.getBlockPos(), hit.getDirection());
            }
            for (int i = 0; i < TOPS; i++) {
                int x = at.getX() + random.nextInt(REACH * 2 + 1) - REACH, z = at.getZ() + random.nextInt(REACH * 2 + 1) - REACH;
                this.add(spots, new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z), Direction.UP);
            }
            spots.sort((a, b) -> b.score - a.score);
            int paths = 0;
            for (Spot spot : spots.subList(0, Math.min(20, spots.size()))) {
                EntityDimensions size = self.getDimensions(Pose.STANDING);
                Vec3 to = spot.face == Direction.DOWN ? Vec3.atBottomCenterOf(spot.block).subtract(0.0, size.height(), 0.0) : Vec3.atBottomCenterOf(spot.block.relative(spot.face));
                AABB room = size.makeBoundingBox(to);
                if (!level.noCollision(self, room) || level.containsAnyLiquid(room)) continue;
                Vec3 aim = spot.face == Direction.DOWN && self.isNight() ? to.add(0.0, 0.5, 0.0) : to, way = self.arc(aim);
                if (way == null) continue;
                // aonde dá para ir andando ela não salta
                if (paths++ >= 4) return false;
                Path path = self.getNavigation().createPath(spot.block, 2);
                if (path != null && path.canReach()) continue;
                self.leap(aim, way, false);
                return true;
            }
            return false;
        }

        private void add(List<Spot> spots, BlockPos block, Direction face) {
            Elokosa self = this.self;
            double far = block.distSqr(self.blockPosition());
            int up = block.getY() - self.getBlockY();
            if (far > REACH * REACH || up < DOWN || up > UP || self.distanceToSqr(Vec3.atBottomCenterOf(block)) < 6.0) return;
            BlockState state = self.level().getBlockState(block);
            if (!state.isSolid() && !state.is(BlockTags.CLIMBABLE)) return;
            LivingEntity from = this.why == Why.FLEE ? self.scare : this.why == Why.WANDER ? null : self.getTarget();
            if (from != null && from.distanceToSqr(Vec3.atCenterOf(block)) < 36.0) return;
            float score = 16.0F + up - self.level().getPathfindingCostFromLightLevels(block) + (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) ? 6.0F : 0.0F);
            Vec3 spot = Vec3.atBottomCenterOf(block);
            if (this.why == Why.FLEE && from != null) score += (float) Mth.clampedMap(from.position().distanceToSqr(spot), 49.0, 625.0, 0.0, 30.0);
            else if (from != null) score += (float) Mth.clampedMap(from.position().add(0.0, 12.0, 0.0).distanceToSqr(spot), 100.0, 625.0, 30.0, 0.0);
            else if (self.leader != null) score += (float) Mth.clampedMap(self.leader.position().distanceToSqr(spot), 100.0, 625.0, 30.0, 0.0);
            spots.add(new Spot(block.immutable(), face, Math.max(1, Mth.ceil(score) + self.getRandom().nextInt(this.luck * 2 + 1) - this.luck)));
        }
    }

    /** Corre de quem assusta, mais depressa quando está perto. */
    private static class KeepAway extends Goal {
        protected final Elokosa self;
        private final Predicate<LivingEntity> scary;
        private final double range, slow, fast, near;
        private final int tries, far;
        protected @Nullable LivingEntity from;
        private @Nullable Path path;

        KeepAway(Elokosa self, Predicate<LivingEntity> scary, double range, double slow, double fast, int tries, int far, double near) {
            this.self = self;
            this.scary = scary;
            this.range = range;
            this.slow = slow;
            this.fast = fast;
            this.tries = tries;
            this.far = far;
            this.near = near;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        protected @Nullable LivingEntity look() {
            LivingEntity nearest = null;
            for (LivingEntity one : this.self.level().getEntitiesOfClass(LivingEntity.class, this.self.getBoundingBox().inflate(this.range, 3.0, this.range), EntitySelector.NO_CREATIVE_OR_SPECTATOR)) {
                if (one == this.self || !one.isAlive() || !this.scary.test(one) || nearest != null && nearest.distanceToSqr(this.self) <= one.distanceToSqr(this.self)) continue;
                if (this.self.getSensing().hasLineOfSight(one)) nearest = one;
            }
            return nearest;
        }

        @Override
        public boolean canUse() {
            this.from = this.look();
            if (this.from == null || !this.self.free()) return false;
            for (int i = 0; i < this.tries; i++) {
                Vec3 spot = DefaultRandomPos.getPosAway(this.self, this.far, 7, this.from.position());
                if (spot == null || this.from.distanceToSqr(spot) < this.from.distanceToSqr(this.self)) continue;
                this.path = this.self.getNavigation().createPath(spot.x, spot.y, spot.z, 0);
                if (this.path != null) return true;
            }
            this.stuck();
            return false;
        }

        protected void stuck() {}

        @Override
        public boolean canContinueToUse() {
            return !this.self.getNavigation().isDone();
        }

        @Override
        public void start() {
            this.self.getNavigation().moveTo(this.path, this.slow);
        }

        @Override
        public void stop() {
            this.from = null;
        }

        @Override
        public void tick() {
            if (this.from != null) this.self.getNavigation().setSpeedModifier(this.self.distanceToSqr(this.from) < this.near * this.near ? this.fast : this.slow);
        }
    }

    /** A forma do dia foge de todo mundo que tem força para bater, menos das outras; encurralada, salta. */
    private static final class Flee extends KeepAway {
        Flee(Elokosa self) {
            super(self, other -> !(other instanceof Elokosa) && other.getAttribute(Attributes.ATTACK_DAMAGE) != null && other.getAttributeValue(Attributes.ATTACK_DAMAGE) > 0.0, 19.0, 2.0, 2.8, 4, 12, 12.0);
        }

        @Override
        public boolean canUse() {
            if (this.self.isNight()) {
                this.self.scare = null;
                return false;
            }
            this.self.cornered = false;
            boolean can = super.canUse();
            this.self.scare = can || this.self.cornered ? this.from : null;
            return can;
        }

        @Override
        protected void stuck() {
            this.self.cornered = true;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.self.isNight() && super.canContinueToUse();
        }

        @Override
        public void stop() {
            super.stop();
            this.self.scare = null;
        }
    }

    /** De dia, de vez em quando, senta um pouco. */
    private static final class Sit extends Goal {
        private final Elokosa self;

        Sit(Elokosa self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.self.sitWait <= 0 && !this.self.isNight() && this.self.onGround() && !this.self.clings() && this.self.idle();
        }

        @Override
        public boolean canContinueToUse() {
            return SITS.contains(this.self.anim());
        }

        @Override
        public void start() {
            this.self.getNavigation().stop();
            this.self.sitFor = 45 + this.self.random.nextInt(195);
            this.self.scratched = false;
            this.self.animate(MowzAnim.ELOKOSA_SIT_START);
        }

        @Override
        public void stop() {
            if (SITS.contains(this.self.anim())) this.self.animate(MowzAnim.NONE);
            this.self.sitWait = 100 + this.self.random.nextInt(781);
        }
    }

    /** Só caça de noite, e enxerga vinte blocos além do comum. */
    private static final class Prey<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
        private final Elokosa self;

        Prey(Elokosa self, Class<T> type) {
            super(self, type, false);
            this.self = self;
        }

        @Override
        protected double getFollowDistance() {
            return super.getFollowDistance() + 20.0;
        }

        @Override
        public boolean canUse() {
            return this.self.hunts() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.self.isNight() && super.canContinueToUse();
        }
    }

    /** Quem apanha para de espreitar e chama as outras. */
    private static final class Avenge extends HurtByTargetGoal {
        private final Elokosa self;

        Avenge(Elokosa self) {
            super(self);
            this.self = self;
            this.setAlertOthers();
        }

        @Override
        public boolean canUse() {
            return this.self.isNight() && super.canUse();
        }

        @Override
        protected boolean canAttack(@Nullable LivingEntity target, TargetingConditions conditions) {
            return !(target instanceof Elokosa) && super.canAttack(target, conditions);
        }

        @Override
        public void start() {
            super.start();
            this.self.stalking = false;
        }

        @Override
        protected double getFollowDistance() {
            return super.getFollowDistance() * 1.7;
        }

        @Override
        protected void alertOthers() {
            LivingEntity foe = this.self.getLastHurtByMob();
            double far = this.getFollowDistance();
            if (foe == null) return;
            for (Elokosa one : this.self.level().getEntitiesOfClass(Elokosa.class, this.self.getBoundingBox().inflate(far, 10.0, far))) {
                if (one != this.self && one.isNight() && one.getTarget() == null) one.setTarget(foe);
            }
        }
    }

    /** Ronda o alvo de lado, entra para um ou dois golpes, recua e volta a rondar; antes disso, só observa. */
    private static final class Hunt extends Goal {
        private final Elokosa self;
        private float radius = 6.5F;
        private boolean chasing, fleeing, attacking, combo, circles = true, clockwise;
        private int fleeTime, left, look;
        private boolean noWay;

        Hunt(Elokosa self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.self.isNight() && this.self.getTarget() != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.self.setAggressive(true);
        }

        @Override
        public void stop() {
            this.self.setAggressive(false);
            this.attacking = false;
            this.halt();
            this.self.getMoveControl().strafe(0.0F, 0.0F);
        }

        private void halt() {
            this.self.setXxa(0.0F);
            this.self.mark(FLAG, false);
        }

        private float draw() {
            return 6.3F + this.self.random.nextFloat() * 3.7F;
        }

        @Override
        public void tick() {
            Elokosa self = this.self;
            LivingEntity target = self.getTarget();
            if (target == null || !(self.level() instanceof ServerLevel level)) return;
            self.getLookControl().setLookAt(target);
            if (self.stalking) {
                if (self.stalkLeft <= 0 && self.idle()) {
                    self.stalking = false;
                    self.scream(level);
                }
                if (target.tickCount - target.getLastHurtByMobTimestamp() < 20 && target.getLastHurtByMob() instanceof Elokosa) self.stalking = false;
                return;
            }
            // de quando em quando confere se dá para chegar andando; se não dá, pula em cima
            if (--this.look <= 0) {
                this.look = 10;
                this.noWay = self.getNavigation().createPath(target, 0) == null;
                if (this.noWay && self.settled() && (self.idle() || SCREAMS.contains(self.anim()) && self.animTick() >= SCREAM_FREE) && self.leapAt(target)) return;
            }
            if (this.noWay) return;
            double far = self.distanceTo(target);
            boolean ready = self.idle();
            if (this.chasing && far <= this.radius) this.chasing = false;
            if (!this.chasing && far >= this.radius + 4.0F) {
                this.chasing = true;
                this.radius = this.draw();
            }
            if (this.fleeing && far >= this.radius || this.fleeTime >= 100) {
                this.fleeing = false;
                this.fleeTime = 0;
            }
            if (!this.fleeing && far <= this.radius - 2.0F && !this.circles && !this.attacking) {
                this.fleeing = true;
                this.radius = this.draw();
            }
            if (!this.attacking && ready && far <= 4.5 && self.dodgeWait <= 0 && !self.clings() && Math.abs(self.angleTo(target)) < 72.5F && (self.threat > 0.5F || self.random.nextFloat() > 0.7F)) {
                self.dodgeWait = 100 + self.random.nextInt(81);
                this.halt();
                self.animate(MowzAnim.ELOKOSA_BACKFLIP);
                return;
            }
            if (this.chasing) {
                this.halt();
                self.getNavigation().moveTo(target, 2.0);
                self.getLookControl().setLookAt(target, 30.0F, 30.0F);
                return;
            }
            if (this.fleeing && !this.attacking) {
                this.halt();
                Vec3 spot = self.position().subtract(target.position().subtract(self.position()).normalize().scale(5.0));
                self.getNavigation().moveTo(spot.x, spot.y, spot.z, 2.0);
                self.getLookControl().setLookAt(target, 30.0F, 30.0F);
                this.fleeTime++;
                return;
            }
            if (!this.attacking && ready) this.circle(level, target, far);
            else this.halt();
            if (self.random.nextInt(50) == 0 && self.attackWait <= 0 && self.getSensing().hasLineOfSight(target)) {
                this.attacking = true;
                this.left = 1 + self.random.nextInt(2);
                this.circles = false;
            }
            if (!(this.attacking || this.circles && far <= 4.0 && self.random.nextInt(30) == 0) || !self.idle()) return;
            this.halt();
            self.getNavigation().moveTo(target, 2.0);
            if (far > (this.combo ? 3.75 : 4.75) || !self.getSensing().hasLineOfSight(target)) return;
            this.combo = self.random.nextBoolean();
            if (this.left <= 0) {
                this.attacking = false;
                self.attackWait = 100 + self.random.nextInt(81);
            }
            self.animate(!this.combo ? MowzAnim.ELOKOSA_ATTACK_SINGLE : self.random.nextFloat() < 0.25F ? MowzAnim.ELOKOSA_ATTACK_COMBO_ROAR : MowzAnim.ELOKOSA_ATTACK_COMBO);
            this.left--;
        }

        private void circle(ServerLevel level, LivingEntity target, double far) {
            Elokosa self = this.self;
            self.getNavigation().stop();
            this.circles = true;
            self.mark(FLAG, true);
            if (self.random.nextInt(200) == 0) this.clockwise = !this.clockwise;
            float front = far > this.radius + 0.5F ? 1.0F : far < this.radius - 0.5F ? -1.0F : 0.0F;
            self.getMoveControl().strafe(front, this.clockwise ? 0.75F : -0.75F);
            self.lookAt(target, 30.0F, 30.0F);
            if (self.random.nextFloat() < 0.002F) self.scream(level);
        }
    }
}
