package net.mysticalcreatures.entity.saint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.mysticalcreatures.entity.Nudge;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.SaintEggs;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * Os dragões do Saint's Dragons. Todos dividem o mesmo corpo de regras: a pose que se desfaz em outra, o repertório de golpes,
 * o voo e o nado livres, o sono, o casal que põe ovo e a doma pela comida; o arisco só a aceita depois de derrubado.
 */
public abstract class SaintDragon extends IceMount implements HasCustomInventoryScreen {
    protected static final int STUNNED = OWN << 10, RUNNING = OWN << 11, ASLEEP = OWN << 12, SECOND = OWN << 13, GLOWING = OWN << 14, HIDDEN = OWN << 15;
    /** Quanto ele fica no chão depois de derrubado, e quanto leva para poder cair de novo, em ticks. */
    public static final int STUN = 400, STUN_REST = 600;
    /** O quanto voa sem ninguém em cima antes de querer pousar. */
    private static final int FLIGHT = 900;
    private static final double CEILING = 32.0;
    private static final Map<String, MowzAnim> ANIMS = new HashMap<>();
    /** Onde acaba o que sai da boca, a partir dos pés. */
    private static final EntityDataAccessor<Vector3fc> AIM = SynchedEntityData.defineId(SaintDragon.class, EntityDataSerializers.VECTOR3);
    protected final Breed breed = Breed.of(this.kind().ice);
    private final List<Move> moves = new ArrayList<>();
    private final Map<MowzAnim, Integer> ready = new HashMap<>();
    private final float[] poses = new float[SaintPose.COUNT], posesO = new float[SaintPose.COUNT];
    private float pitch, pitchO, roll, rollO;
    protected int stun, stunRest, aloft, pause;
    private int leapRest;
    private boolean low;

    static {
        for (MowzAnim anim : MowzAnim.values()) ANIMS.put(anim.name(), anim);
    }

    protected SaintDragon(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.5);
        this.poses[SaintPose.IDLE.ordinal()] = this.posesO[SaintPose.IDLE.ordinal()] = 1.0F;
        this.arm();
        if (this.breed.swims()) this.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    // ---------------------------------------------------------------- o que muda de uma raça para outra

    /** Monta o repertório dela com {@link #learn}. */
    protected abstract void arm();

    protected final void learn(Move move) {
        this.moves.add(move);
    }

    /** Nunca pousa: paira a vida toda. */
    protected boolean hovers() {
        return false;
    }

    /** Quantas vezes a força de sempre os golpes têm agora. */
    protected float rage() {
        return 1.0F;
    }

    public final Breed breed() {
        return this.breed;
    }

    /** A animação da raça com este nome; {@code null} = ela não tem. */
    protected final @Nullable MowzAnim clip(String name) {
        return ANIMS.get((this.breed.id + "_" + name).toUpperCase(Locale.ROOT));
    }

    private void act(String name) {
        MowzAnim anim = this.clip(name);
        if (anim != null) this.animate(anim);
    }

    @Override
    protected int packSize() {
        return Breed.of(this.kind().ice).gear ? 18 : 0;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new SaintWay(this, level);
    }

    @Override
    protected void registerGoals() {
        Breed breed = Breed.of(this.kind().ice);
        this.goalSelector.addGoal(0, new HoldStill(this));
        this.goalSelector.addGoal(0, new PetGoals.Sit(this));
        if (!breed.swims()) this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Fight());
        this.goalSelector.addGoal(2, new PetGoals.Follow(this, 1.4, 14.0F, 6.0F));
        this.goalSelector.addGoal(3, new Mate(this, 1.0));
        this.goalSelector.addGoal(4, new Drift());
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !SaintDragon.this.adrift() && SaintDragon.this.canMove() && super.canUse();
            }

            /** Quem tem um lar volta para perto dele. */
            @Override
            protected @Nullable Vec3 getPosition() {
                Vec3 home = SaintDragon.this.home();
                if (home == null || home.distanceToSqr(SaintDragon.this.position()) < 576.0) return super.getPosition();
                Vec3 way = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosTowards(SaintDragon.this, 14, 7, home, Math.PI / 2.0);
                return way == null ? super.getPosition() : way;
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        if (breed.fierce) {
            this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 20, true, false, (prey, level) -> !this.isTame() && !this.isBaby() && this.canMove()));
        }
    }

    // ---------------------------------------------------------------- estado

    public final boolean isStunned() {
        return this.marked(STUNNED);
    }

    public final boolean isAsleep() {
        return this.marked(ASLEEP);
    }

    public final boolean isRunning() {
        return this.marked(RUNNING);
    }

    /** A segunda fase dos que têm duas. */
    public final boolean isSecond() {
        return this.marked(SECOND);
    }

    public final boolean isGlowing() {
        return this.marked(GLOWING);
    }

    /** Debaixo da terra. */
    public final boolean isBurrowed() {
        return this.marked(HIDDEN);
    }

    public final boolean isFemale() {
        return this.marked(FEMALE);
    }

    public final void setFemale(boolean female) {
        this.mark(FEMALE, female);
    }

    /** Solto no ar ou na água, vai para onde aponta em vez de andar. */
    public final boolean adrift() {
        return this.isFlying() || this.breed.swims() && this.isInWater() && !this.isBurrowed();
    }

    @Override
    public boolean canMove() {
        return super.canMove() && !this.isStunned() && !this.isAsleep();
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        if (anim == MowzAnim.NONE || this.adrift()) return false;
        String clip = anim.clip();
        return !clip.startsWith("grumble") && !clip.equals("hurt");
    }

    @Override
    protected @Nullable MowzAnim deathAnim() {
        return this.clip("die");
    }

    @Override
    protected @Nullable MowzAnim hurtAnim() {
        return this.isStunned() ? null : this.clip("hurt");
    }

    @Override
    public float getAgeScale() {
        return this.isBaby() ? this.breed == null ? 0.5F : this.breed.babySize : 1.0F;
    }

    @Override
    public void setAge(int age) {
        super.setAge(age);
        if (!(this.level() instanceof ServerLevel)) return;
        double most = this.isBaby() ? this.breed.babyHealth : this.kind().health;
        if (this.getAttribute(Attributes.MAX_HEALTH).getBaseValue() == most) return;
        float share = this.getHealth() / this.getMaxHealth();
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(most);
        this.setHealth(Math.max(1.0F, share * this.getMaxHealth()));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setFemale(this.random.nextBoolean());
        return data;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIM, new Vector3f());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Female", this.isFemale());
        if (this.isAsleep()) output.putBoolean("Asleep", true);
        if (this.stun > 0) output.putInt("Stun", this.stun);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setFemale(input.getBooleanOr("Female", false));
        this.mark(ASLEEP, input.getBooleanOr("Asleep", false));
        this.stun = input.getIntOr("Stun", 0);
        this.mark(STUNNED, this.stun > 0);
        this.low = this.isAsleep() || this.isInSittingPose();
    }

    // ---------------------------------------------------------------- pose

    /** Quanto andou no último tick, na horizontal. */
    private double gone() {
        if (this.rider() != null && !this.level().isClientSide()) return Math.sqrt(this.pace());
        double dx = this.getX() - this.xo, dz = this.getZ() - this.zo;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private double rise() {
        Player rider = this.rider();
        return rider != null && !this.level().isClientSide() ? rider.getKnownMovement().y : this.getY() - this.yo;
    }

    /** A pose de fundo que o corpo pede agora. */
    protected SaintPose pose(double gone, double rise) {
        if (this.isStunned()) return SaintPose.STUNNED;
        if (this.hovers()) return SaintPose.FLOAT;
        if (this.isFlying()) {
            if (gone < 0.09 && rise > -0.2) return SaintPose.HOVER;
            if (rise < -0.18) return SaintPose.DIVE;
            if (this.isRunning() && this.isVehicle()) return SaintPose.DASH;
            return rise > 0.04 || (this.tickCount + this.getId() * 37) % 420 < 150 ? SaintPose.FLAP : SaintPose.GLIDE;
        }
        if (this.isAsleep()) return SaintPose.SLEEP;
        if (this.isInWater() && !this.onGround()) return gone > 0.03 ? SaintPose.SWIM : SaintPose.SWIM_IDLE;
        if (this.isInSittingPose()) return SaintPose.SIT;
        if (gone < 0.012) return this.isSecond() ? SaintPose.IDLE_SECOND : SaintPose.IDLE;
        if (this.isRunning()) return this.isSecond() ? SaintPose.RUN_SECOND : SaintPose.RUN;
        return this.isSecond() ? SaintPose.WALK_SECOND : SaintPose.WALK;
    }

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.SIT, this.isInSittingPose(), 1.0F, 20.0F);
        double gone = this.gone(), rise = this.rise();
        System.arraycopy(this.poses, 0, this.posesO, 0, this.poses.length);
        int now = this.pose(gone, rise).ordinal();
        for (int i = 0; i < this.poses.length; i++) this.poses[i] = Math.clamp(this.poses[i] + (i == now ? 0.17F : -0.17F), 0.0F, 1.0F);
        this.pitchO = this.pitch;
        this.rollO = this.roll;
        float wantedPitch = 0.0F, wantedRoll = 0.0F;
        if (this.adrift() && gone > 0.09) {
            wantedPitch = Math.clamp((float) (-Mth.atan2(rise, gone) * Mth.RAD_TO_DEG), -45.0F, 50.0F);
            wantedRoll = Math.clamp(Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO) * 5.0F, -35.0F, 35.0F);
        }
        this.pitch = Nudge.to(this.pitch, wantedPitch, 2.5F);
        this.roll = Nudge.to(this.roll, wantedRoll, 2.0F);
    }

    /** A boca, no mundo. */
    public final Vec3 mouth() {
        return this.point(this.breed.mouth(this.poses));
    }

    /** O ponto do corpo dado em blocos acima e à frente, contando o embicar do voo e o tamanho do filhote. */
    private Vec3 point(Vec3 place) {
        double tilt = Math.toRadians(this.pitch), size = this.isBaby() ? this.breed.babySize : 1.0;
        double front = (place.z * Math.cos(tilt) + place.y * Math.sin(tilt)) * size, up = (place.y * Math.cos(tilt) - place.z * Math.sin(tilt)) * size;
        double yaw = Math.toRadians(this.yBodyRot);
        return new Vec3(this.getX() - Math.sin(yaw) * front, this.getY() + up, this.getZ() + Math.cos(yaw) * front);
    }

    /** Para onde a boca aponta: o olhar do cavaleiro, ou o dela. */
    public final Vec3 aim() {
        Player rider = this.rider();
        if (rider != null) return rider.getEyePosition().add(rider.getViewVector(1.0F).scale(48.0)).subtract(this.mouth()).normalize();
        LivingEntity target = this.getTarget();
        if (target != null) return target.getBoundingBox().getCenter().subtract(this.mouth()).normalize();
        return this.calculateViewVector(this.getXRot(), this.yHeadRot);
    }

    // ---------------------------------------------------------------- o tick do servidor

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.pause > 0) this.pause--;
        if (this.stunRest > 0) this.stunRest--;
        if (this.stun > 0 && --this.stun == 0) this.recover();
        Player rider = this.rider();
        LivingEntity target = this.getTarget();
        if (target != null && (!this.canMove() && !this.isAsleep() || this.isOwnedBy(target))) this.setTarget(target = null);
        this.tickSleep(level, rider, target);
        this.tickWings(level, rider);
        if (rider != null) this.obey(level, rider);
        else if (target == null) this.mark(RUNNING, false);
        if (this.tickCount % 100 == 0 && this.getHealth() < this.getMaxHealth() && target == null) this.heal(1.0F);
        boolean low = this.isAsleep() || this.isInSittingPose();
        if (low != this.low) {
            this.low = low;
            if (this.idle() && !this.isBaby()) this.act(low ? "down" : "up");
        }
    }

    private void tickSleep(ServerLevel level, @Nullable Player rider, @Nullable LivingEntity target) {
        boolean night = level.isDarkOutside() && !level.isRaining();
        if (this.isAsleep()) {
            if (!night || rider != null || target != null || this.isInLove() || this.isTame() && !this.isOrderedToSit() || !this.onGround() && !this.isInWater()) this.wake();
            return;
        }
        boolean calm = night && rider == null && target == null && this.onGround() && !this.isInWater() && !this.isFlying() && !this.isStunned() && this.idle() && !this.isInLove() && this.atPeace();
        if (calm && (this.isTame() ? this.isInSittingPose() : this.sleepsAtNight()) && this.random.nextInt(this.isTame() ? 60 : 200) == 0) {
            this.navigation.stop();
            this.mark(ASLEEP, true);
        }
    }

    private boolean atPeace() {
        return this.getLastHurtByMob() == null || this.tickCount - this.getLastHurtByMobTimestamp() > 300;
    }

    /** O selvagem dorme de noite. */
    protected boolean sleepsAtNight() {
        return true;
    }

    public final void wake() {
        this.mark(ASLEEP, false);
    }

    private void tickWings(ServerLevel level, @Nullable Player rider) {
        if (this.leapRest > 0) this.leapRest--;
        if (!this.breed.flies()) return;
        this.aloft = this.isFlying() ? this.aloft + 1 : 0;
        if (this.hovers()) {
            this.setFlying(true);
            return;
        }
        if (this.isFlying() && this.aloft % 24 == 4) {
            SaintPose now = this.pose(this.gone(), this.rise());
            if (now == SaintPose.HOVER || now == SaintPose.FLAP || now == SaintPose.DASH) this.say("flap", 1.5F);
        }
        if (rider != null) {
            if (!this.isFlying() && this.rising() && !this.isBaby()) this.takeOff();
            else if (this.isFlying() && this.onGround() && !this.rising() && this.aloft > 15) this.land();
            return;
        }
        if (this.isFlying()) {
            if (this.isStunned() || this.isOrderedToSit() && this.aloft > 200 || this.onGround() && this.aloft > 20) this.land();
            return;
        }
        if (this.isBaby() || !this.onGround() || !this.canMove() || !this.idle() || this.isVehicle()) return;
        LivingEntity owner = this.followsOwner() ? this.getOwner() : null;
        boolean called = owner != null && (this.distanceToSqr(owner) > 900.0 || owner.getY() - this.getY() > 8.0);
        if (called || this.wantsToFly() && this.getTarget() == null && !this.followsOwner() && this.random.nextInt(900) == 0 && this.isUnderSky(level)) this.takeOff();
    }

    /** Levanta voo por vontade própria. */
    protected boolean wantsToFly() {
        return !level().isDarkOutside();
    }

    private boolean isUnderSky(ServerLevel level) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ()) <= this.getY() + this.getBbHeight();
    }

    protected final void takeOff() {
        this.setFlying(true);
        this.aloft = 0;
        this.navigation.stop();
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.55, 0.0));
        this.needsSync = true;
        if (this.idle()) this.act("takeoff");
    }

    protected final void land() {
        this.setFlying(false);
        this.aloft = 0;
        if (this.onGround() && this.idle()) this.act("landed");
    }

    // ---------------------------------------------------------------- golpes

    private Move.Where here() {
        return this.isFlying() ? Move.Where.AIR : this.isInWater() ? Move.Where.WATER : Move.Where.GROUND;
    }

    private boolean isReady(Move move) {
        return (move.where == Move.Where.ANY || move.where == this.here()) && (move.second == null || move.second == this.isSecond()) && this.tickCount >= this.ready.getOrDefault(move.anim, 0)
                && this.allows(move.anim);
    }

    /** O que mais o golpe exige além do lugar e do descanso. */
    protected boolean allows(MowzAnim anim) {
        return true;
    }

    private @Nullable Move draw(List<Move> fit) {
        int sum = 0;
        for (Move move : fit) sum += move.weight;
        if (sum == 0) return null;
        int roll = this.random.nextInt(sum);
        for (Move move : fit) {
            roll -= move.weight;
            if (roll < 0) return move;
        }
        return null;
    }

    /** Começa o golpe e o põe para descansar. */
    protected final void start(Move move) {
        this.animate(move.anim);
        this.ready.put(move.anim, this.tickCount + move.rest);
        this.pause = 8 + this.random.nextInt(12);
    }

    /** O que o dragão sozinho escolhe a esta distância do alvo. */
    private @Nullable Move choose(double gap) {
        List<Move> fit = new ArrayList<>();
        for (Move move : this.moves) if (gap >= move.min && gap <= move.max && this.isReady(move)) fit.add(move);
        return this.draw(fit);
    }

    /** Todos os golpes que ele conhece, para os testes. */
    public final List<MowzAnim> repertoire() {
        return this.moves.stream().map(move -> move.anim).toList();
    }

    /** Com o cavaleiro em cima: a pressa dele e as teclas. */
    private void obey(ServerLevel level, Player rider) {
        this.mark(RUNNING, rider.isSprinting());
        if (!this.idle() && this.holds(this.anim()) || !this.idle() && this.move(this.anim()) != null || this.pause > 12) return;
        for (int key : new int[] {KEY_POWER, KEY_BREATH, KEY_STRIKE}) {
            if (!this.pressed(key)) continue;
            List<Move> fit = new ArrayList<>();
            for (Move move : this.moves) if (move.key == key && this.isReady(move)) fit.add(move);
            Move move = this.draw(fit);
            if (move == null) continue;
            this.start(move);
            return;
        }
    }

    protected final @Nullable Move move(MowzAnim anim) {
        for (Move move : this.moves) if (move.anim == anim) return move;
        return null;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (tick == 1) this.sing(anim);
        Move move = this.move(anim);
        if (move == null) return;
        if (this.rider() == null && !this.adrift() && tick <= (move.blows.isEmpty() ? 12 : move.blows.getFirst().from())) this.face(this.getTarget(), 12.0F);
        for (Move.Blow blow : move.blows) {
            if (tick >= blow.from() && tick <= blow.to()) this.hit(level, blow.damage(), blow.range(), blow.arc(), blow.push());
        }
    }

    /** O som com o nome da animação, se houver; o lado esquerdo e o direito dividem um só. */
    private void sing(MowzAnim anim) {
        String clip = anim.clip();
        if (clip.equals("hurt") || clip.equals("die")) return;
        for (String end : new String[] {"", "_left", "_right", "_air", "_ground"}) {
            if (!clip.endsWith(end)) continue;
            SoundEvent sound = this.voice(clip.substring(0, clip.length() - end.length()));
            if (sound == null) continue;
            this.playSound(sound, clip.startsWith("grumble") ? 1.0F : 2.0F, this.isBaby() ? 1.6F : 1.0F);
            return;
        }
    }

    protected final @Nullable SoundEvent voice(String event) {
        return MysticalCreatures.sound("saint." + this.breed.id + "_" + event);
    }

    protected final void say(String event, float volume) {
        SoundEvent sound = this.voice(event);
        if (sound != null) this.playSound(sound, volume, this.isBaby() ? 1.6F : 1.0F);
    }

    /** Quem ele pode ferir: nem quem leva, nem o dono, nem os outros bichos do dono. */
    public final boolean mayHurt(Entity other) {
        if (other == this || this.hasPassenger(other) || this.isOwnedBy(other instanceof LivingEntity living ? living : null) || this.isAlliedTo(other)) return false;
        LivingEntity owner = this.getOwner();
        if (owner != null && other instanceof LivingEntity victim && !this.wantsToAttack(victim, owner)) return false;
        // entre os selvagens da mesma raça, só o alvo
        return other == this.getTarget() || this.isTame() || other.getType() != this.getType();
    }

    /** Todos ao alcance da borda do corpo e dentro do arco levam o golpe; devolve quem levou. */
    protected final List<LivingEntity> hit(ServerLevel level, float damage, double range, float arc, double push) {
        List<LivingEntity> hurt = new ArrayList<>();
        double half = this.getBbWidth() / 2.0;
        for (LivingEntity other : this.around(range + half, Math.max(4.0, this.getBbHeight() + 1.0))) {
            if (!this.mayHurt(other) || Math.abs(this.angleTo(other)) > arc / 2.0F && this.distanceTo(other) > half) continue;
            if (this.wound(level, other, damage, push)) hurt.add(other);
        }
        return hurt;
    }

    protected final boolean wound(ServerLevel level, LivingEntity other, float damage, double push) {
        return this.wound(level, other, this.damageSources().mobAttack(this), damage, push);
    }

    protected final boolean wound(ServerLevel level, LivingEntity other, DamageSource source, float damage, double push) {
        if (!other.hurtServer(level, source, damage * this.rage())) return false;
        this.setLastHurtMob(other);
        if (push > 0.0) other.knockback(push, this.getX() - other.getX(), this.getZ() - other.getZ(), source, damage);
        return true;
    }

    /** Estica o que sai da boca até a parede ou o alcance, e conta ao cliente onde acaba. */
    protected final Vec3 stream(ServerLevel level, double reach) {
        Vec3 from = this.mouth(), to = from.add(this.aim().scale(reach));
        Vec3 end = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        this.entityData.set(AIM, end.subtract(this.position()).toVector3f());
        LivingEntity target = this.getTarget();
        if (target != null && this.rider() == null) {
            this.getLookControl().setLookAt(target, 20.0F, 60.0F);
            if (!this.adrift()) this.face(target, 5.0F);
        }
        return end;
    }

    protected final Vec3 streamEnd() {
        return new Vec3(this.entityData.get(AIM));
    }

    /** Todos os que estão a menos de tantos blocos da linha levam o golpe. */
    protected final List<LivingEntity> pierce(ServerLevel level, Vec3 from, Vec3 to, double wide, float damage, double push) {
        List<LivingEntity> hurt = new ArrayList<>();
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(wide + 1.0))) {
            AABB box = other.getBoundingBox().inflate(wide);
            if (!this.mayHurt(other) || !box.contains(from) && box.clip(from, to).isEmpty()) continue;
            if (this.wound(level, other, damage, push)) hurt.add(other);
        }
        return hurt;
    }

    /** Uma roda de espinhos em volta do corpo. */
    protected final void ring(ServerLevel level, EntityType<SaintSpike> type, double radius, int count, int wait, float damage) {
        double turn = this.random.nextDouble() * Math.PI;
        for (int i = 0; i < count; i++) {
            double angle = turn + Math.PI * 2.0 * i / count;
            SaintSpike.sprout(level, type, this, this.getX() + Math.cos(angle) * radius, this.getY(), this.getZ() + Math.sin(angle) * radius, wait, damage);
        }
    }

    /** Se quem monta soltou a tecla, ou se a presa saiu do alcance: hora de fechar a boca. */
    protected final boolean isSpent(int tick, int most, double reach) {
        if (tick >= most) return true;
        if (tick < 6) return false;
        if (this.rider() != null) return !this.pressed(KEY_BREATH);
        return !huntable(this.getTarget()) || this.reach() > reach;
    }

    // ---------------------------------------------------------------- derrubado

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive()) {
            this.wake();
            if (this.breed.stunHealth > 0 && !this.isTame() && !this.isBaby() && !this.isStunned() && this.stunRest == 0 && this.getHealth() <= this.breed.stunHealth) this.collapse();
        }
        return hurt;
    }

    /** Cai sem forças: é a hora de lhe dar de comer. */
    public final void collapse() {
        this.stun = STUN;
        this.setFlying(false);
        this.mark(HIDDEN, false);
        this.mark(STUNNED, true);
        this.setTarget(null);
        this.navigation.stop();
        this.animate(MowzAnim.NONE);
        this.say("hurt", 2.0F);
    }

    private void recover() {
        this.stun = 0;
        this.stunRest = STUN_REST;
        this.mark(STUNNED, false);
        this.act("up");
    }

    // ---------------------------------------------------------------- comida, doma e ordens

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean mine = this.isOwnedBy(player), sneaks = player.isShiftKeyDown(), food = stack.is(this.breed.food), bare = stack.isEmpty();
        boolean saddles = mine && this.breed.gear && !this.isBaby() && (stack.is(Items.SADDLE) && !this.isSaddled() || stack.is(Items.CHEST) && !this.isChested());
        boolean eats = food && (this.isTame() ? mine && (sneaks ? !this.isBaby() && this.age() == 0 && !this.isInLove() : this.isBaby() || this.getHealth() < this.getMaxHealth()) : true);
        boolean mounts = bare && !sneaks && !player.isPassenger() && this.carries(player, mine);
        if (!saddles && !eats && !mounts && !(mine && bare && sneaks)) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (saddles) {
            this.pack.setItem(stack.is(Items.SADDLE) ? 0 : 1, stack.split(1));
        } else if (eats && !this.isTame()) {
            this.court(level, player, stack);
        } else if (eats) {
            this.munch(player, stack, this.breed == Breed.CINDERVANE ? 5.0F : 10.0F);
            if (this.idle()) this.act("eat");
            if (sneaks) this.fallInLove(level);
            else if (this.isBaby()) this.setAge(Math.min(0, this.age() + Breed.GROWTH));
        } else if (mounts) {
            this.wake();
            player.startRiding(this);
        } else {
            this.command((this.petMode() + 1) % 3);
            this.tell(player, "saint.command." + this.petMode());
        }
        return InteractionResult.SUCCESS;
    }

    /** O dono senta na frente; no que tem dois lugares, um convidado vai atrás dele. */
    private boolean carries(Player player, boolean mine) {
        if (this.isBaby() || !this.isTame() || this.isStunned() || this.breed.gear && !this.isSaddled()) return false;
        return mine ? !this.isVehicle() : this.breed.seats > 1 && this.rider() != null && this.getPassengers().size() < this.breed.seats;
    }

    /** O selvagem come da mão: às vezes se rende; o arisco, só derrubado. */
    private void court(ServerLevel level, Player player, ItemStack stack) {
        if (this.breed.stunHealth > 0 && !this.isStunned() && !this.isBaby()) {
            this.tell(player, "saint.too_strong");
            return;
        }
        boolean won = this.random.nextFloat() < this.breed.chanceWith(stack);
        this.munch(player, stack, 10.0F);
        if (!won) {
            this.cloud(level, ParticleTypes.SMOKE, 7);
            if (this.idle() && !this.isStunned()) this.act("eat");
            return;
        }
        this.win(player);
    }

    /** Passa a ter dono, sentado ao lado dele. */
    public final void win(Player player) {
        this.tame(player);
        // o ninho deixa de ser o lar; o dono marca outro se quiser
        this.setHome(null);
        this.stun = 0;
        this.mark(STUNNED, false);
        this.wake();
        this.command(SIT);
        this.setHealth(Math.max(this.getHealth(), this.getMaxHealth() * 0.5F));
        if (this.level() instanceof ServerLevel level) this.hearts(level, 7);
    }

    @Override
    public void openCustomInventoryScreen(Player player) {
        if (!this.level().isClientSide() && this.isOwnedBy(player)) this.openPack(player);
    }

    @Override
    protected boolean pairsWith(IceMount other) {
        return other instanceof SaintDragon dragon && dragon.isFemale() != this.isFemale();
    }

    @Override
    protected double mateRange() {
        return 16.0;
    }

    /** Um ovo no chão, ao pé da mãe; o Nulljaw, que não põe, já traz o filhote. */
    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        SaintDragon mother = this.isFemale() || !(partner instanceof SaintDragon other) ? this : other;
        int variant = (this.random.nextBoolean() ? this : partner).getVariant();
        EntityReference<LivingEntity> owner = this.getOwnerReference();
        if (this.breed.laysEggs()) SaintEggs.lay(level, mother.blockPosition(), this.breed, owner == null ? null : owner.getUUID(), variant);
        else hatch(level, mother.position(), this.breed, owner == null ? null : owner.getUUID(), variant);
    }

    /** O filhote, já de dono, no lugar do ovo. */
    public static @Nullable SaintDragon hatch(ServerLevel level, Vec3 at, Breed breed, @Nullable UUID owner, int variant) {
        EntityType<Creature> type = Kind.byId(breed.id).type();
        if (!(type.create(level, EntitySpawnReason.BREEDING) instanceof SaintDragon baby)) return null;
        baby.setVariant(variant);
        baby.setFemale(level.getRandom().nextBoolean());
        baby.setAge(-CHILDHOOD);
        baby.setHealth(baby.getMaxHealth());
        baby.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        baby.setPersistenceRequired();
        if (owner != null) baby.setOwnerReference(EntityReference.of(owner));
        level.addFreshEntity(baby);
        return baby;
    }

    @Override
    public void heedFlute(Player player) {
        if (this.isOwnedBy(player) && this.isFlying()) this.aloft = FLIGHT;
    }

    // ---------------------------------------------------------------- andar, voar e nadar

    /** Vira aos poucos para o ponto e ganha velocidade na direção dele; quanto mais de lado, mais devagar. */
    protected final void steer(Vec3 to, double speed, float turn) {
        Vec3 way = to.subtract(this.position());
        double flat = way.horizontalDistance(), far = way.length();
        if (far < 1.0E-3) return;
        float yaw = this.getYRot();
        if (flat > 0.5) {
            float wanted = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
            yaw = Nudge.degrees(yaw, wanted, turn);
            speed *= Math.max(0.25, Math.cos(Math.toRadians(Mth.degreesDifference(yaw, wanted))));
        }
        this.setYRot(yaw);
        this.yBodyRot = this.yHeadRot = yaw;
        double ahead = speed * flat / far, angle = Math.toRadians(yaw), up = Math.clamp(way.y / far * speed * 1.2, -speed, speed);
        if (this.horizontalCollision) up = Math.max(up, 0.3);
        this.setDeltaMovement(this.getDeltaMovement().lerp(new Vec3(-Math.sin(angle) * ahead, up, Math.cos(angle) * ahead), 0.12));
    }

    protected final double pull() {
        return this.isFlying() ? this.breed.wing : this.breed.fin;
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.adrift()) {
            super.travel(input);
            return;
        }
        Player rider = this.rider();
        if (rider != null) this.setDeltaMovement(this.getDeltaMovement().lerp(this.course(rider, input), 0.14));
        this.move(MoverType.SELF, this.getDeltaMovement());
        if (rider == null) this.setDeltaMovement(this.getDeltaMovement().scale(0.94));
        else if (this.horizontalCollision && this.isInWater() && !this.isFlying()) this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.3, 0.0));
    }

    /** Para a frente vai para onde o cavaleiro olha; o pulo sobe e a tecla de descer desce, mesmo parado. */
    private Vec3 course(Player rider, Vec3 input) {
        double speed = this.pull() * (rider.isSprinting() ? 1.5 : 1.0), yaw = Math.toRadians(this.getYRot());
        double front = Math.clamp(input.z, -0.4, 1.0), side = Math.clamp(input.x, -0.4, 0.4);
        double up = front > 0.0 ? -Math.sin(Math.toRadians(rider.getXRot())) * front * speed : 0.0;
        if (this.rising()) up += 0.45;
        if (this.pressed(KEY_DOWN)) up -= 0.45;
        return new Vec3((-Math.sin(yaw) * front + Math.cos(yaw) * side) * speed, Math.clamp(up, -FASTEST, FASTEST), (Math.cos(yaw) * front + Math.sin(yaw) * side) * speed);
    }

    @Override
    public boolean canSprint() {
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < this.breed.seats;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vec3 seat = this.breed.seat(this.poses);
        Vec3 at = this.point(seat.add(0.0, this.sag(), -0.8 * Math.max(0, this.getPassengers().indexOf(passenger))));
        move.accept(passenger, at.x, at.y, at.z);
    }

    /** Quanto os pés do cavaleiro ficam abaixo da sela. */
    protected double sag() {
        return -0.6;
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        // o corpo grande não gira tão depressa quanto a cabeça de quem monta
        float turn = Math.clamp(20.0F / this.getBbWidth(), 3.5F, 14.0F);
        this.setRot(Nudge.degrees(this.getYRot(), rider.getYRot(), turn), rider.getXRot() * 0.5F);
        this.yBodyRot = this.yHeadRot = this.getYRot();
        if (!this.isLocalInstanceAuthoritative() || this.breed.jump <= 0.0 || !this.onGround() || !this.rising() || this.leapRest > 0) return;
        double yaw = Math.toRadians(this.getYRot()), push = input.z > 0.0 ? 0.5 : 0.0;
        this.setDeltaMovement(this.getDeltaMovement().x - Math.sin(yaw) * push, this.breed.jump, this.getDeltaMovement().z + Math.cos(yaw) * push);
        this.leapRest = 15;
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        return new Vec3(rider.xxa * 0.5, 0.0, rider.zza <= 0.0F ? rider.zza * 0.3 : rider.zza);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return rider.isSprinting() ? this.breed.run : this.breed.walk;
    }

    /** O chão debaixo do ponto. */
    private double ground(double x, double z) {
        return this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    // ---------------------------------------------------------------- sons e desenho

    @Override
    public void playAmbientSound() {
        if (this.level().isClientSide() || !this.idle() || this.isStunned() || this.isAsleep() || this.isBurrowed()) return;
        this.act("grumble" + (1 + this.random.nextInt(3)));
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return this.voice("hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return this.voice("die");
    }

    /** Quanto maior, mais espaçado o passo. */
    @Override
    protected float nextStep() {
        return this.moveDist + Math.max(1.0F, this.getBbWidth() * 0.6F);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        SoundEvent step = this.isBaby() ? null : this.voice("step");
        if (step == null) super.playStepSound(pos, state);
        else this.playSound(step, 0.6F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        SaintLook saint = look.saint;
        saint.breed = this.breed;
        for (int i = 0; i < this.poses.length; i++) saint.poses[i] = Mth.lerp(partialTick, this.posesO[i], this.poses[i]);
        saint.female = this.isFemale();
        saint.glowing = this.isGlowing();
        saint.closed = this.isAsleep();
        look.pitch = Mth.lerp(partialTick, this.pitchO, this.pitch);
        look.roll = Mth.lerp(partialTick, this.rollO, this.roll);
        this.show(saint, partialTick);
    }

    /** O que só esta raça mostra: o raio, o monte de terra. */
    protected void show(SaintLook look, float partialTick) {}

    // ---------------------------------------------------------------- objetivos

    /** Solto no ar ou na água, sem ninguém para perseguir: dá voltas no céu ou passeia no fundo. */
    private final class Drift extends Goal {
        private @Nullable Vec3 next, middle;
        private int left;
        private double angle;

        Drift() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            SaintDragon self = SaintDragon.this;
            return self.adrift() && self.getControllingPassenger() == null && (self.isFlying() && !self.hovers() ? !self.isStunned() : self.canMove());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.next = null;
            Vec3 here = SaintDragon.this.position();
            this.middle = new Vec3(here.x, SaintDragon.this.ground(here.x, here.z), here.z);
            this.angle = Math.toRadians(SaintDragon.this.getYRot());
        }

        @Override
        public void tick() {
            SaintDragon self = SaintDragon.this;
            if (this.next == null || --this.left <= 0 || self.position().distanceToSqr(this.next) < 16.0 + self.getBbWidth() * self.getBbWidth()) {
                this.next = self.isFlying() ? this.aloft() : this.afloat();
                this.left = 100;
            }
            self.steer(this.next, self.pull() * 0.7, self.isFlying() ? 4.0F : 6.0F);
        }

        /** O próximo ponto da volta em torno do dono, do lar ou de onde levantou voo; cansado, vai para o chão. */
        private Vec3 aloft() {
            SaintDragon self = SaintDragon.this;
            LivingEntity owner = self.followsOwner() ? self.getOwner() : null;
            boolean tired = !self.hovers() && self.aloft > FLIGHT || self.isOrderedToSit() || self.isInLove() || owner != null && owner.onGround() && self.distanceToSqr(owner) < 600.0 && self.aloft > 200;
            Vec3 middle = owner != null ? owner.position() : self.home() != null ? self.home() : this.middle;
            if (tired) {
                Vec3 spot = owner != null ? owner.position().add(self.random.nextInt(13) - 6, 0.0, self.random.nextInt(13) - 6) : self.home() != null ? self.home().add(self.random.nextInt(17) - 8, 0.0, self.random.nextInt(17) - 8) : self.position().add(self.getForward().scale(14.0));
                if (self.level().getFluidState(BlockPos.containing(spot.x, self.ground(spot.x, spot.z) - 1.0, spot.z)).isEmpty() || self.breed.swims()) return new Vec3(spot.x, self.ground(spot.x, spot.z) - 1.0, spot.z);
            }
            double radius = owner != null ? 14.0 : 26.0 + self.getBbWidth() * 2.0;
            this.angle += 0.7;
            double x = middle.x - Math.sin(this.angle) * radius, z = middle.z + Math.cos(this.angle) * radius;
            // de um lugar alto não mira o vale lá embaixo, senão bate no chão de onde saiu
            double floor = Math.max(self.ground(x, z), middle.y);
            return new Vec3(x, floor + 14.0 + self.random.nextInt(10), z);
        }

        private Vec3 afloat() {
            SaintDragon self = SaintDragon.this;
            for (int i = 0; i < 10; i++) {
                Vec3 spot = self.position().add(self.random.nextInt(33) - 16, self.random.nextInt(9) - 5, self.random.nextInt(33) - 16);
                if (self.level().getFluidState(BlockPos.containing(spot)).is(net.minecraft.tags.FluidTags.WATER)) return spot;
            }
            return self.position().add(self.getForward().scale(6.0));
        }
    }

    /** Vai até o alvo pelo chão, pela água ou pelo ar, e golpeia com o que serve àquela distância. */
    private final class Fight extends Goal {
        private int repath;

        Fight() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return huntable(SaintDragon.this.getTarget()) && SaintDragon.this.canMove() && !SaintDragon.this.isBaby();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void stop() {
            SaintDragon.this.getNavigation().stop();
            SaintDragon.this.mark(RUNNING, false);
        }

        @Override
        public void tick() {
            SaintDragon self = SaintDragon.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            double gap = self.reach() - self.getBbWidth() / 2.0;
            self.getLookControl().setLookAt(target, 20.0F, 40.0F);
            self.mark(RUNNING, gap > 5.0);
            if (self.adrift()) this.drive(self, target, gap);
            else this.march(self, target, gap);
            if (self.pause > 0 || !self.idle() && !self.anim().clip().startsWith("grumble") && !self.anim().clip().equals("hurt")) return;
            Move move = self.choose(gap);
            if (move != null && (gap < 6.0 || self.getSensing().hasLineOfSight(target))) self.start(move);
        }

        private void drive(SaintDragon self, LivingEntity target, double gap) {
            Vec3 at = target.position().add(0.0, self.isFlying() ? 0.6 : 0.0, 0.0);
            self.steer(at, gap > 2.0 ? self.pull() : 0.08, 9.0F);
            // com a presa no chão e perto, desce para brigar em pé
            if (self.isFlying() && !self.hovers() && target.onGround() && self.aloft > 160 && gap < 12.0 && self.getY() - target.getY() < 6.0) self.land();
        }

        private void march(SaintDragon self, LivingEntity target, double gap) {
            if (--this.repath <= 0) {
                this.repath = 8;
                if (gap > 1.0) self.getNavigation().moveTo(target, gap > 5.0 ? 1.7 : 1.2);
                else self.getNavigation().stop();
            }
            boolean apart = target.getY() - self.getY() > 5.0 || self.getNavigation().isStuck() || gap > 24.0;
            if (self.breed.flies() && apart && self.onGround() && self.random.nextInt(30) == 0) self.takeOff();
        }
    }
}
