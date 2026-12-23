package net.mysticalcreatures.entity.moc;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;

/**
 * Quem voa. O original não usa o voo do jogo: a criatura perde 10% da velocidade por tick, sobe e desce sozinha para ficar
 * entre a altura mínima e a máxima do chão, e passeia para pontos nessa faixa. Quem também anda troca de par (caminho e
 * controle) ao decolar e ao pousar.
 */
public abstract class MocFlyer extends MocCreature {
    private final PathNavigation walkNavigation;
    private final MoveControl<?> walkControl;
    private final FlyingPathNavigation flyNavigation;
    private final Flight flyControl;
    private boolean inFlight;

    protected MocFlyer(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.walkNavigation = this.navigation;
        this.walkControl = this.moveControl;
        this.flyNavigation = new FlyingPathNavigation(this, level);
        this.flyNavigation.setCanFloat(true);
        this.flyControl = new Flight(this);
    }

    /** Está em modo de voo (e não só caindo). */
    public abstract boolean flightMode();

    public int minHeight() {
        return 1;
    }

    public int maxHeight() {
        return 5;
    }

    /** Parado de propósito: sentado ou carregando alguém no comando. */
    public boolean isHeld() {
        return this.isOrderedToSit();
    }

    /** Troca o caminho e o controle pelo do modo em que está. */
    private void syncFlight() {
        boolean flight = this.flightMode();
        if (flight == this.inFlight) return;
        this.inFlight = flight;
        this.navigation.stop();
        this.navigation = flight ? this.flyNavigation : this.walkNavigation;
        this.moveControl = flight ? this.flyControl : this.walkControl;
    }

    @Override
    public void aiStep() {
        if (!this.level().isClientSide()) this.syncFlight();
        super.aiStep();
        // quem voa mas está no chão cai devagar
        Vec3 motion = this.getDeltaMovement();
        if (!this.flightMode() && !this.onGround() && motion.y < 0.0 && !this.isInWater() && this.glides()) this.setDeltaMovement(motion.multiply(1.0, 0.6, 1.0));
        if (!this.level().isClientSide() && !this.isNoAi() && this.isOnAir() && this.random.nextInt(this.flapInterval()) == 0) this.flap();
    }

    protected boolean glides() {
        return true;
    }

    protected int flapInterval() {
        return 5;
    }

    /** Bate as asas, se não estiver no meio de uma batida. */
    public void flap() {
        if (this.ticks(Gesture.WING) == 0) this.gesture(Gesture.WING);
    }

    @Override
    public boolean isFlying() {
        return this.isOnAir() && !this.isNoAi();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.flightMode() || this.isInWater() || this.isInLava() || this.getControllingPassenger() != null) {
            super.travel(input);
            return;
        }
        this.moveRelative(0.1F, input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
        if (this.getTarget() == null) this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.005, 0.0));
        this.resetFallDistance();
    }

    /** O controle de voo do original: vira na hora, acelera aos poucos e procura a faixa de altura. */
    static final class Flight extends MoveControl<MocFlyer> {
        Flight(MocFlyer mob) {
            super(mob);
        }

        @Override
        public void tick() {
            if (this.operation == Operation.MOVE_TO && !this.mob.getNavigation().isDone()) {
                double x = this.wantedX - this.mob.getX(), y = this.wantedY - this.mob.getY(), z = this.wantedZ - this.mob.getZ();
                double distance = Math.max(Math.sqrt(x * x + y * y + z * z), 1.0E-4);
                if (x * x + z * z > 1.0E-4) {
                    this.mob.setYRot(this.rotlerp(this.mob.getYRot(), (float) (Mth.atan2(z, x) * 180.0 / Math.PI) - 90.0F, 90.0F));
                    this.mob.yBodyRot = this.mob.getYRot();
                }
                float speed = (float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
                float now = Mth.lerp(0.125F, this.mob.getSpeed(), speed);
                this.mob.setSpeed(now);
                this.mob.setDeltaMovement(this.mob.getDeltaMovement().add(0.0, now * (y / distance) * 0.3, 0.0));
            } else {
                this.mob.setSpeed(0.0F);
                this.mob.setZza(0.0F);
            }
            this.operation = Operation.WAIT;
            this.keepHeight();
        }

        private void keepHeight() {
            int floor = this.mob.distanceToFloor();
            double lift = 0.0;
            if (floor <= this.mob.minHeight() && (this.mob.horizontalCollision || this.mob.getRandom().nextInt(100) == 0)) lift = 0.02;
            if (floor > this.mob.maxHeight() || this.mob.getRandom().nextInt(150) == 0) lift = -0.02;
            if (lift != 0.0) this.mob.setDeltaMovement(this.mob.getDeltaMovement().add(0.0, lift, 0.0));
        }
    }

    /** Voa para um ponto qualquer a até 10 blocos (12 na vertical) dentro da faixa de altura. */
    static final class Roam extends Goal {
        private final MocFlyer mob;
        private final double speed;
        private final int interval;

        Roam(MocFlyer mob, double speed, int interval) {
            this.mob = mob;
            this.speed = speed;
            this.interval = interval;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.mob.flightMode() && !this.mob.isHeld() && !this.mob.isVehicle() && this.mob.getTarget() == null && this.mob.getNavigation().isDone()
                    && this.mob.getRandom().nextInt(reducedTickDelay(this.interval)) == 0;
        }

        @Override
        public void start() {
            for (int i = 0; i < 10; i++) {
                BlockPos pos = this.mob.blockPosition().offset(this.mob.getRandom().nextInt(21) - 10, this.mob.getRandom().nextInt(25) - 12, this.mob.getRandom().nextInt(21) - 10);
                if (!this.mob.level().isEmptyBlock(pos)) continue;
                int floor = 0;
                while (floor <= this.mob.maxHeight() && this.mob.level().isEmptyBlock(pos.below(floor + 1))) floor++;
                if (floor < this.mob.minHeight() || floor > this.mob.maxHeight()) continue;
                if (this.mob.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.speed)) return;
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.mob.flightMode() && !this.mob.isHeld() && !this.mob.getNavigation().isDone();
        }
    }
}
