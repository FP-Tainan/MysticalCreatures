package net.mysticalcreatures.entity.ice;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * A ave estinfália: anda em bando atrás de um líder, de longe atira as penas de bronze e de perto bica. Quem mata uma
 * delas o bando inteiro passa a temer.
 */
public class StymphalianBird extends IceCreature {
    private static final int FLYING = OWN;
    /** Voa no máximo isto de uma vez, em ticks. */
    private static final int LONGEST = 500;
    private @Nullable Flock flock;
    private @Nullable BlockPos course;
    private @Nullable UUID victor;
    /** Há quantos ticks voa, quanto falta da arrancada e há quantos não toca o chão. */
    private int flown, launch, aloft;

    public StymphalianBird(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new Dread());
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.5, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, LivingEntity.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 0, true, false,
                (other, level) -> !this.fears(other) && (other instanceof Player || other instanceof AbstractVillager || other instanceof AbstractGolem)) {
            @Override
            protected AABB getTargetSearchArea(double range) {
                return this.mob.getBoundingBox().inflate(range);
            }
        });
    }

    public final boolean isFlying() {
        return this.marked(FLYING);
    }

    /** Quem venceu uma do bando: dele elas fogem, e nele não encostam. */
    public final boolean fears(LivingEntity other) {
        return this.victor != null && this.victor.equals(other.getUUID());
    }

    public final @Nullable Flock flock() {
        return this.flock;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && this.fears(target)) return;
        super.setTarget(target);
        if (target != null && this.flock != null && this.flock.leader == this) this.flock.strikeAt(target);
    }

    @Override
    public void die(DamageSource source) {
        if (!this.level().isClientSide() && source.getEntity() instanceof Player killer && this.flock != null) {
            for (StymphalianBird bird : this.flock.members) bird.victor = killer.getUUID();
        }
        super.die(source);
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target != null && (this.fears(target) || target instanceof Player player && player.isCreative())) this.setTarget(target = null);
        if (this.flock == null) this.flock = Flock.near(this);
        this.flock.update(this);
        StymphalianBird leader = this.flock.leader;
        if (leader != this) this.follow(leader);
        if (target != null && target.isAlive()) this.fight(target);

        if (this.launch > 0) this.launch--;
        if (!this.isFlying() && (this.isOverAir() && !this.onGround() || leader == this && this.onGround() && !this.isVehicle() && this.random.nextInt(100) == 0)) this.takeOff();
        this.flown = this.isFlying() ? this.flown + 1 : 0;
        boolean shoots = this.anim() == MowzAnim.STYMPHALIAN_SHOOT_ARROWS;
        if (this.isFlying() && this.launch == 0 && !shoots && (this.onGround() || this.wantsToLand())) this.land();
        if (!this.isFlying()) return;
        if (this.course == null || target != null) this.course = target != null ? BlockPos.containing(target.getX(), target.getEyeY(), target.getZ()) : this.wantsToLand() ? null : this.ahead();
        this.fly();
    }

    private void takeOff() {
        this.mark(FLYING, true);
        this.launch = 40;
        this.course = null;
    }

    private void land() {
        this.mark(FLYING, false);
        this.course = null;
    }

    private boolean wantsToLand() {
        if (this.flock != null && this.flock.leader != this) return !this.flock.leader.isFlying() || this.flock.leader.wantsToLand();
        return this.flown > LONGEST;
    }

    /** Sobe quando o líder sobe, e o alcança quando fica para trás. */
    private void follow(StymphalianBird leader) {
        boolean far = this.distanceToSqr(leader) > 360.0;
        if (!this.isFlying() && this.onGround() && (far || leader.isFlying() && this.random.nextInt(15) == 0)) this.takeOff();
        if (far && this.isFlying() && this.getTarget() == null) {
            this.navigation.stop();
            this.course = leader.course != null ? leader.course : leader.blockPosition().above(2);
        }
    }

    /** Um ponto no ar à frente dela, ou do lado do líder; de muito alto, desce. */
    private @Nullable BlockPos ahead() {
        StymphalianBird leader = this.flock == null ? this : this.flock.leader;
        double yaw = leader != this && this.distanceToSqr(leader) > 2.0 ? Mth.atan2(leader.getZ() - this.getZ(), leader.getX() - this.getX()) - Mth.HALF_PI : Math.toRadians(leader.yBodyRot);
        yaw += (this.random.nextDouble() - this.random.nextDouble());
        double far = 9.45 + this.random.nextInt(24), x = this.getX() - Math.sin(yaw) * far, z = this.getZ() + Math.cos(yaw) * far;
        int ground = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        double y = this.getY() - ground > 16.0 ? ground + this.random.nextInt(16) : this.getY() + this.random.nextInt(16) + 1.0;
        BlockPos to = BlockPos.containing(x, y, z);
        return this.distanceToSqr(Vec3.atCenterOf(to)) > 6.0 && this.level().isEmptyBlock(to) && !Gaze.isWalledOff(this, Vec3.atCenterOf(to)) ? to : null;
    }

    private void fly() {
        if (this.course == null) return;
        double x = this.course.getX() + 0.5 - this.getX(), y = this.course.getY() + 1.0 - this.getY(), z = this.course.getZ() + 0.5 - this.getZ();
        if (x * x + z * z <= 3.0 || !this.level().isEmptyBlock(this.course)) {
            this.course = null;
            return;
        }
        boolean shoots = this.anim() == MowzAnim.STYMPHALIAN_SHOOT_ARROWS, late = this.flock != null && this.flock.leader != this && this.distanceToSqr(this.flock.leader) > 10.0;
        double lift = late ? 0.4 : 0.2, push = shoots ? lift * 0.05 : lift;
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.add((Math.signum(x) * 0.5 - motion.x) * push, (Math.signum(y) * 0.5 - motion.y) * lift, (Math.signum(z) * 0.5 - motion.z) * push));
        this.setZza(0.5F);
        if (!shoots) this.setYRot((float) (Mth.atan2(this.getDeltaMovement().z, this.getDeltaMovement().x) * Mth.RAD_TO_DEG) - 90.0F);
    }

    private void fight(LivingEntity target) {
        double distance = this.distanceToSqr(target);
        if (this.anim() != MowzAnim.STYMPHALIAN_PECK && this.anim() != MowzAnim.STYMPHALIAN_SHOOT_ARROWS && distance > 3.0 && distance < 225.0) this.animate(MowzAnim.STYMPHALIAN_SHOOT_ARROWS);
        if (this.anim() != MowzAnim.STYMPHALIAN_SHOOT_ARROWS) return;
        this.lookAt(target, 360.0F, 360.0F);
        this.yBodyRot = this.getYRot();
        if (!this.isFlying()) this.takeOff();
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        if (anim == MowzAnim.STYMPHALIAN_PECK && tick == 7) {
            if (this.distanceToSqr(target) < 1.5) this.bite(level, target, 1.0F);
            if (this.onGround()) this.land();
        } else if (anim == MowzAnim.STYMPHALIAN_SHOOT_ARROWS && (tick == 7 || tick == 14) && this.isFlying() && this.sees(target)) {
            this.cry("stymphalian_bird_attack", 1.0F, 1.0F);
            for (int i = 0; i < 4; i++) {
                double side = Math.toRadians(this.getYRot() + 180.0F * (i % 2));
                StymphalianFeather feather = new StymphalianFeather(level, this);
                feather.setPos(this.getX() + 0.9 * Math.cos(side), this.getY() + 1.0, this.getZ() + 0.9 * Math.sin(side));
                double x = target.getX() - feather.getX(), y = target.getY() - feather.getY(), z = target.getZ() - feather.getZ();
                feather.shoot(x, y + Math.sqrt(x * x + z * z) * 0.1, z, 1.6F, 14 - level.getDifficulty().getId() * 4);
                this.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (this.random.nextFloat() * 0.4F + 0.8F));
                level.addFreshEntity(feather);
            }
        }
    }

    private boolean sees(LivingEntity target) {
        return this.level().clip(new ClipContext(this.position(), target.position(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.idle()) this.animate(MowzAnim.STYMPHALIAN_PECK);
        return true;
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    boolean scares(PathfinderMob other) {
        return Fright.isVillager(other);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.aloft = this.onGround() ? 0 : this.aloft + 1;
        this.leans.toward(Lean.FLY, this.isFlying() && !this.onGround() || this.aloft > 10 || this.anim() == MowzAnim.STYMPHALIAN_SHOOT_ARROWS, 1.0F, 20.0F);
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean causeFallDamage(double distance, float share, DamageSource source) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Victor", UUIDUtil.CODEC, this.victor);
        output.putBoolean("Flying", this.isFlying());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.victor = input.read("Victor", UUIDUtil.CODEC).orElse(null);
        this.mark(FLYING, input.getBooleanOr("Flying", false));
    }

    // ---------------------------------------------------------------- sons

    private void speak() {
        if (this.idle()) this.animate(MowzAnim.STYMPHALIAN_SPEAK);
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
        return iceSound("stymphalian_bird_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("stymphalian_bird_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("stymphalian_bird_die");
    }

    // ---------------------------------------------------------------- o bando

    /** As que se acharam a até quarenta blocos umas das outras; morto o líder, outra toma o lugar. */
    public static final class Flock {
        private final List<StymphalianBird> members = new ArrayList<>();
        private StymphalianBird leader;

        private Flock(StymphalianBird first) {
            this.leader = first;
        }

        private static Flock near(StymphalianBird bird) {
            Flock flock = bird.level().getEntitiesOfClass(StymphalianBird.class, bird.getBoundingBox().inflate(40.0, 10.0, 40.0), other -> other != bird && other.flock != null && other.isAlive())
                    .stream().map(other -> other.flock).findFirst().orElseGet(() -> new Flock(bird));
            flock.members.add(bird);
            return flock;
        }

        private void update(StymphalianBird bird) {
            this.members.removeIf(member -> member.isRemoved() || !member.isAlive());
            if (this.leader.isRemoved() || !this.leader.isAlive()) this.leader = this.members.isEmpty() ? bird : this.members.get(bird.random.nextInt(this.members.size()));
        }

        private void strikeAt(LivingEntity target) {
            for (StymphalianBird bird : this.members) {
                if (bird != this.leader && bird.getTarget() == null) bird.setTarget(target);
            }
        }

        public StymphalianBird leader() {
            return this.leader;
        }

        public int size() {
            return this.members.size();
        }
    }

    /** Vê por perto quem elas temem e levanta voo para longe dele. */
    private final class Dread extends Goal {
        @Override
        public boolean canUse() {
            StymphalianBird self = StymphalianBird.this;
            if (self.victor == null || self.isFlying() || !(self.level().getPlayerByUUID(self.victor) instanceof Player player) || !self.getBoundingBox().inflate(10.0, 3.0, 10.0).intersects(player.getBoundingBox()) || !self.hasLineOfSight(player)) return false;
            Vec3 away = DefaultRandomPos.getPosAway(self, 32, 7, player.position());
            if (away == null) return false;
            self.takeOff();
            self.course = BlockPos.containing(away).above(3);
            return false;
        }
    }
}
