package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import org.jspecify.annotations.Nullable;

/** A princesa: de dia sai para voar; longe de qualquer colônia, duas que se encontrem no ar descem juntas, e uma vira rainha. */
public class MyrmexRoyal extends Myrmex {
    private static final int FLYING = SPECIAL;
    /** Quanto sol ela toma antes de voar, quanto voa antes de procurar par e quanto o encontro no chão demora, em ticks. */
    private static final int WARMTH = 300, RESTLESS = 400, WEDDING = 100;
    /** A esta distância de uma colônia não se funda outra. */
    static final double FAR = 45.0;
    protected @Nullable Vec3 course;
    private int sunned, flown, wed;
    private @Nullable MyrmexRoyal mate;

    public MyrmexRoyal(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected int rank() {
        return 2;
    }

    @Override
    protected MobEffectInstance venom() {
        return new MobEffectInstance(MobEffects.POISON, 70, 1);
    }

    @Override
    protected float stingShare() {
        return 2.0F;
    }

    public final boolean isFlying() {
        return this.marked(FLYING);
    }

    protected final void setFlying(boolean flying) {
        this.mark(FLYING, flying);
        this.setNoGravity(flying);
        if (!flying) this.course = null;
        else this.getNavigation().stop();
    }

    @Override
    protected void registerDuties() {
        this.goalSelector.addGoal(2, new Aloft());
        this.goalSelector.addGoal(4, this.homecoming(1.0, () -> !this.isDaytime()));
        this.goalSelector.addGoal(5, this.outing(1.0, () -> this.isDaytime() && this.canWed()));
        this.goalSelector.addGoal(7, this.stroll(0.8, () -> true));
    }

    /** No ar, as pernas não mandam em nada. */
    private final class Aloft extends Goal {
        Aloft() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return MyrmexRoyal.this.isFlying() || MyrmexRoyal.this.wed > 0;
        }
    }

    /** Uma colônia que não cria mais não solta as princesas dela. */
    protected boolean canWed() {
        Hive hive = this.hive();
        return this.isGrown() && (hive == null || hive.breeds());
    }

    // ---------------------------------------------------------------- o voo

    @Override
    protected void tickBody() {
        super.tickBody();
        this.leans.toward(Lean.FLY, this.isFlying() && !this.onGround(), 1.0F, 20.0F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (!this.isGrown()) return;
        this.airs(level);
        if (!this.isFlying()) return;
        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive()) {
            this.course = target.getBoundingBox().getCenter();
            if (this.isInReach(target)) this.doHurtTarget(level, target);
        }
        this.fly();
    }

    /** Quando sobe, quando desce e quem ela procura lá em cima. */
    protected void airs(ServerLevel level) {
        boolean sky = level.canSeeSky(this.blockPosition()), day = level.isBrightOutside() && !level.isRainingAt(this.blockPosition().above());
        this.sunned = sky && day ? this.sunned + 1 : 0;
        if (this.wed > 0) {
            this.meet(level);
            return;
        }
        if (!this.isFlying()) {
            this.flown = Math.max(0, this.flown - 1);
            if (this.sunned > WARMTH && this.onGround() && this.getTradingPlayer() == null && this.canWed() && this.random.nextInt(40) == 0) this.setFlying(true);
            return;
        }
        this.flown++;
        if (!day) {
            // anoiteceu: pousa onde estiver e volta andando
            this.course = new Vec3(this.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ()) - 0.5, this.getZ());
            if (this.onGround()) this.setFlying(false);
            return;
        }
        if (this.getTarget() == null && this.flown > RESTLESS && this.tickCount % 20 == 0 && this.isFarFromHives(level)) this.court(level);
        if (this.course == null) this.course = this.wander(level);
    }

    private boolean isFarFromHives(ServerLevel level) {
        return Hives.of(level).nearest(this.blockPosition(), FAR) == null;
    }

    /** Um ponto no ar, de cinco a vinte blocos do chão; quem tem casa não se afasta dela mais do que uma colônia ocupa. */
    private @Nullable Vec3 wander(ServerLevel level) {
        Nest nest = this.nest();
        Vec3 from = nest != null && this.position().distanceToSqr(Vec3.atCenterOf(nest.center())) > 96.0 * 96.0 ? Vec3.atCenterOf(nest.center()) : this.position();
        double angle = this.random.nextDouble() * Math.PI * 2.0, way = 10.0 + this.random.nextDouble() * 20.0, x = from.x + Math.cos(angle) * way, z = from.z + Math.sin(angle) * way;
        if (!level.isLoaded(BlockPos.containing(x, this.getY(), z))) return null;
        Vec3 to = new Vec3(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) + 5.0 + this.random.nextInt(15), z);
        return Gaze.isWalledOff(this, to) ? null : to;
    }

    protected final void fly() {
        if (this.course == null) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.85));
            return;
        }
        Vec3 way = this.course.subtract(this.position());
        if (way.lengthSqr() < 2.25) {
            this.course = null;
            return;
        }
        Vec3 pull = way.normalize().scale(this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
        this.setDeltaMovement(this.getDeltaMovement().scale(0.8).add(pull.scale(0.35)));
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(Nudge.degrees(this.getYRot(), yaw, 12.0F));
        this.yBodyRot = this.getYRot();
        // bateu em alguma coisa: escolhe outro rumo
        if (this.horizontalCollision && this.getTarget() == null && this.random.nextInt(20) == 0) this.course = null;
    }

    // ---------------------------------------------------------------- o casamento

    private boolean isWilling(MyrmexRoyal other) {
        return other != this && other.getClass() == MyrmexRoyal.class && other.isAlive() && other.isJungle() == this.isJungle() && other.isFlying() && other.wed == 0 && other.flown > RESTLESS && other.getTarget() == null;
    }

    private void court(ServerLevel level) {
        MyrmexRoyal other = level.getEntitiesOfClass(MyrmexRoyal.class, this.getBoundingBox().inflate(48.0), this::isWilling).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (other == null) return;
        this.course = other.position();
        if (this.distanceToSqr(other) > 16.0) return;
        this.mate = other;
        other.mate = this;
        this.wed = other.wed = 1;
    }

    /** As duas descem; no chão, uma encostada na outra, o tempo passa e uma delas muda. */
    private void meet(ServerLevel level) {
        MyrmexRoyal other = this.mate;
        if (other == null || !other.isAlive() || other.isRemoved() || other.mate != this || this.getTarget() != null || this.distanceToSqr(other) > 900.0) {
            this.wed = 0;
            this.mate = null;
            return;
        }
        Vec3 between = this.position().add(other.position()).scale(0.5);
        if (this.isFlying()) {
            this.course = new Vec3(between.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(between.x), Mth.floor(between.z)) - 0.5, between.z);
            if (this.onGround()) this.setFlying(false);
            return;
        }
        this.getLookControl().setLookAt(other, 30.0F, 30.0F);
        if (this.distanceToSqr(other) > 9.0) {
            if (this.tickCount % 10 == 0) this.getNavigation().moveTo(other, 1.0);
            return;
        }
        if (this.wed % 20 == 0) this.puff(ParticleTypes.HEART, 3);
        if (++this.wed < WEDDING || this.getUUID().compareTo(other.getUUID()) > 0) return;
        other.wed = other.flown = 0;
        other.mate = null;
        this.crown(level);
    }

    /** Vira rainha, sem colônia: a primeira coisa que ela faz é cavar a dela. */
    final @Nullable MyrmexQueen crown(ServerLevel level) {
        if (!(Kind.byId("myrmex_queen").type().create(level, EntitySpawnReason.CONVERSION) instanceof MyrmexQueen queen)) return null;
        queen.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        queen.setVariant(this.getVariant());
        if (this.hasCustomName()) queen.setCustomName(this.getCustomName());
        level.addFreshEntity(queen);
        this.discard();
        return queen;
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
        output.putBoolean("Flying", this.isFlying());
        output.putInt("Flown", this.flown);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setFlying(input.getBooleanOr("Flying", false));
        this.flown = input.getIntOr("Flown", 0);
    }
}
