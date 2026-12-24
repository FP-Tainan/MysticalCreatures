package net.mysticalcreatures.entity.mowz;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O Rochedo: pedras em volta de um miolo de energia, que guardam o mosteiro do Escultor. Ronda o alvo de longe, para no ar e desaba:
 * o baque fere quem está junto e abre uma {@link Fissure} na direção dele. Sem caminho pelo chão, voa até haver.
 */
public class Bluff extends MowzieCreature {
    static final int GREEN = Puff.rgb(0.83, 1.0, 0.39);
    private static final int STARTUP = 11, RANGE = 12, NEAR = 6;
    private final MoveControl<?> walk;
    private final PathNavigation walkWay;
    private final FlyingMoveControl<Bluff> flight = new FlyingMoveControl<>(this, 10, true);
    private final FlyingPathNavigation flightWay;
    /** Onde estava o alvo quando ela começou o golpe, para mirar adiante dele. */
    private Vec3 aim = Vec3.ZERO;

    public Bluff(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.walk = this.moveControl;
        this.walkWay = this.navigation;
        this.flightWay = new FlyingPathNavigation(this, level);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected boolean canUpdatePath() {
                // no ar ela também procura caminho pelo chão, para saber quando pode pousar
                return super.canUpdatePath() || Bluff.this.isNoGravity();
            }
        };
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(3, new FlyOver(this));
        this.goalSelector.addGoal(4, new Stalk(this));
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0, 0.0F));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            protected boolean canAttack(@Nullable LivingEntity target, TargetingConditions conditions) {
                return !(target instanceof Bluff) && super.canAttack(target, conditions);
            }
        }.setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Sculptor.class, true, false));
    }

    private void fly(boolean flying) {
        if (this.isNoGravity() == flying) return;
        this.navigation.stop();
        this.moveControl = flying ? this.flight : this.walk;
        this.navigation = flying ? this.flightWay : this.walkWay;
        this.setNoGravity(flying);
        if (!flying) this.setYya(0.0F);
    }

    /** Há caminho pelo chão até perto dele. */
    private boolean walksTo(LivingEntity target) {
        Path path = this.walkWay.createPath(target, 0);
        return path != null && path.getEndNode() != null && path.getEndNode().asVec3().add(0.5, 0.5, 0.5).distanceToSqr(Vec3.atCenterOf(path.getTarget())) <= 4.0;
    }

    // ---------------------------------------------------------------- o baque

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.BLUFF_DIE;
    }

    @Override
    protected MowzAnim hurtAnim() {
        return MowzAnim.BLUFF_HURT;
    }

    private void leap() {
        this.fly(false);
        LivingEntity target = this.getTarget();
        this.aim = target == null ? this.position() : target.getBoundingBox().getCenter();
        this.sound("bluff.attack", 1.0F, 1.2F);
        this.animate(MowzAnim.BLUFF_ATTACK_START);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim == MowzAnim.BLUFF_DIE && tick < 14) this.keepFacing();
        if (anim != MowzAnim.BLUFF_ATTACK_START) return;
        LivingEntity target = this.getTarget();
        if (target != null && !this.isNoAi()) {
            this.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.setYRot(this.getYHeadRot());
        }
        if (tick <= STARTUP) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        this.setDeltaMovement(0.0, Math.max(this.getDeltaMovement().y - 2.0, -7.0), 0.0);
        this.needsSync = true;
        if (this.onGround() || this.isNoAi()) this.slam(level);
    }

    private void slam(ServerLevel level) {
        this.animate(MowzAnim.BLUFF_ATTACK_END);
        this.sound("geomancy.hitmedium", 1.0F, 1.2F);
        level.addFreshEntity(Fissure.of(this, this.lead(this.getTarget())));
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (Entity other : level.getEntities(this, this.getBoundingBox().inflate(0.4), other -> !(other instanceof Bluff))) other.hurtServer(level, this.damageSources().mobAttack(this), damage);
    }

    /** O rumo até onde o alvo vai estar quando a fenda chegar. */
    private Vec3 lead(@Nullable LivingEntity target) {
        if (target == null) return this.getForward();
        Vec3 now = target.getBoundingBox().getCenter();
        double time = this.position().distanceTo(now) / Fissure.SPEED;
        return now.add(now.subtract(this.aim).multiply(1.0, 0.0, 1.0).scale(time * 0.1 / 4.0)).subtract(this.position());
    }

    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        if (anim == MowzAnim.BLUFF_ATTACK_END && tick == 1) {
            BlockState ground = this.level().getBlockState(this.getOnPos());
            if (!ground.isAir()) for (int i = 0; i < 30; i++) {
                this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getBlockY() + 0.1, this.getZ(), this.random.nextFloat() * 3.0F - 1.5F, 2.2, this.random.nextFloat() * 3.0F - 1.5F);
            }
        }
        if (anim == MowzAnim.BLUFF_DIE && tick < 14) for (int i = 0; i < 4; i++) {
            if (this.random.nextFloat() < 0.1F) this.level().addParticle(Puff.of(Puff.Sprite.PIXEL, Puff.rgb(0.63671875, 0.96484375, 0.2890625), 0.13 + this.random.nextFloat() * 0.1, 0.13, 17 + this.random.nextInt(10)).moving(0.9, 0.0, 0.0),
                    this.getRandomX(0.4), this.getY() + 1.0, this.getRandomZ(0.4), 0.0, 0.08, 0.0);
        }
    }

    /** Os anéis que a sustentam e as pedrinhas que sobem girando em volta. */
    @Override
    protected void tickShow() {
        if (!this.isAlive()) return;
        Vec3 way = this.position().subtract(this.xo, this.yo, this.zo);
        if (this.tickCount % 4 == 0) {
            this.level().addParticle(Puff.of(Puff.Sprite.RING, GREEN, 0.1, 0.7, 20).onGround().moving(1.0, 0.0, 0.0), this.getX(), this.getY() + 0.05, this.getZ(), way.x, 0.075, way.z);
        }
        BlockState ground = this.level().getBlockState(this.getOnPos());
        if (this.tickCount % 2 == 0 && Geomancy.useable(ground)) {
            this.level().addParticle(Rubble.orbit(ground, this.random.nextGaussian() * 0.2 + 0.3, 25 + this.random.nextInt(6), this.random.nextFloat(), 0.8, this.random.nextFloat() * 0.75, 0.1 + this.random.nextFloat(), 1.1),
                    this.getX(), this.getY() + 0.05, this.getZ(), way.x, 0.0, way.z);
        }
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    public void aiStep() {
        if (!this.onGround() && this.getDeltaMovement().y < 0.0) this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.6, 1.0));
        super.aiStep();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return mowzSound("bluff.idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return mowzSound("bluff.hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        this.sound("bluff.death", 1.0F, 1.1F);
        return null;
    }

    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        look.pose = "idle";
    }

    // ---------------------------------------------------------------- as metas

    /** Sem caminho pelo chão, vai voando; confere de meio em meio segundo se já dá para pousar. */
    private static final class FlyOver extends Goal {
        private final Bluff self;
        private int check;

        FlyOver(Bluff self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean stranded() {
            LivingEntity target = this.self.getTarget();
            return target != null && !this.self.walksTo(target);
        }

        @Override
        public boolean canUse() {
            if (this.self.getTarget() == null || !this.self.onGround() || --this.check > 0) return false;
            this.check = this.adjustedTickDelay(10);
            return this.stranded();
        }

        @Override
        public boolean canContinueToUse() {
            if (this.self.getTarget() == null) return false;
            if (--this.check > 0) return true;
            this.check = this.adjustedTickDelay(10);
            return this.stranded();
        }

        @Override
        public void start() {
            this.self.fly(true);
        }

        @Override
        public void tick() {
            LivingEntity target = this.self.getTarget();
            if (target == null) return;
            this.self.getNavigation().moveTo(target, 1.2);
            this.self.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }

        @Override
        public void stop() {
            this.check = 0;
            this.self.fly(false);
        }
    }

    /** Ronda o alvo entre seis e doze blocos e desaba de tempos em tempos. */
    private static final class Stalk extends Goal {
        private final Bluff self;
        private boolean strafing, clockwise, backwards;
        private int wait = -1, seen, strafe = -1;

        Stalk(Bluff self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.self.getTarget();
            return target != null && target.isAlive() && this.self.canAttack(target);
        }

        @Override
        public void start() {
            this.self.setAggressive(true);
        }

        @Override
        public void stop() {
            this.self.setAggressive(false);
            this.self.getMoveControl().strafe(0.0F, 0.0F);
            this.seen = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = this.self.getTarget();
            if (target == null) return;
            double far = this.self.distanceTo(target);
            boolean sees = this.self.getSensing().hasLineOfSight(target);
            if (sees != this.seen > 0) this.seen = 0;
            this.seen += sees ? 1 : -1;
            if (far <= RANGE && this.seen >= 20) {
                this.self.getNavigation().stop();
                this.strafe++;
            } else {
                this.self.getNavigation().moveTo(target, 1.0);
                this.strafe = -1;
            }
            if (this.strafe >= 20) {
                if (this.self.random.nextFloat() < 0.3F) this.strafing = !this.strafing;
                if (this.self.random.nextFloat() < 0.3F) this.clockwise = !this.clockwise;
                if (this.self.random.nextFloat() < 0.3F) this.backwards = !this.backwards;
                this.strafe = 0;
            }
            if (this.strafe > -1) {
                if (far > RANGE) this.backwards = false;
                else if (far < NEAR) this.backwards = true;
                this.self.getMoveControl().strafe(!this.strafing ? 0.0F : this.backwards ? -0.3F : 0.3F, !this.strafing ? 0.0F : this.clockwise ? 0.3F : -0.3F);
                this.self.lookAt(target, 30.0F, 30.0F);
            }
            this.self.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--this.wait <= 0 && this.seen >= -60 && far < RANGE && this.self.idle()) {
                this.self.leap();
                this.wait = 50 + this.self.random.nextInt(40);
            }
        }
    }
}
