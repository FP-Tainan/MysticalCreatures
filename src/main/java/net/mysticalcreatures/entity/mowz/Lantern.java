package net.mysticalcreatures.entity.mowz;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;

/** O Lanterno: uma água-viva de luz que boia entre as árvores da floresta escura, subindo a cada sopro e descendo devagar. */
public class Lantern extends MowzieCreature {
    /** A cor da luz dele. */
    private static final int GREEN = Puff.rgb(0.63671875, 0.96484375, 0.2890625);
    /** Quantos blocos de ar há embaixo. */
    private int height = 1;

    public Lantern(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Drift(this);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(5, new Wander(this));
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.LANTERN_DIE;
    }

    @Override
    protected MowzAnim hurtAnim() {
        return MowzAnim.LANTERN_HURT;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.idle() && (this.height < 5 || this.height < 16 && this.random.nextInt(13) == 0)) this.animate(MowzAnim.LANTERN_PUFF);
        if (this.height >= 2) this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.0055, 0.0));
        if (this.tickCount % 5 == 0) this.height = this.airBelow();
    }

    private int airBelow() {
        BlockPos.MutableBlockPos at = this.blockPosition().mutable();
        int air = 0;
        while (air < 16 && this.level().getBlockState(at).isAir()) {
            at.move(0, -1, 0);
            air++;
        }
        return air;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim == MowzAnim.LANTERN_DIE && tick == 2) this.sound("lantern.pop", 1.0F, 0.8F + this.random.nextFloat() * 0.4F);
        if (anim != MowzAnim.LANTERN_PUFF || tick != 7) return;
        this.sound("lantern.puff", 0.6F, 1.0F + this.random.nextFloat() * 0.2F);
        if (this.isNoAi()) return;
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.2 + 0.2 / Math.max(1, this.height), 0.0));
        if (this.moveControl instanceof Drift drift && drift.hasWanted()) {
            Vec3 way = drift.way();
            double far = way.length();
            way = way.normalize();
            if (drift.canReach(way, Mth.ceil(far))) this.setDeltaMovement(this.getDeltaMovement().add(way.scale(0.2)));
        }
    }

    private double wild(double size) {
        return size * (this.random.nextFloat() - 0.5);
    }

    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        Vec3 way = this.getDeltaMovement().scale(-0.2);
        if (anim == MowzAnim.LANTERN_PUFF && tick == 7) {
            for (int i = 0; i < 5; i++) {
                this.level().addParticle(Puff.cloud(GREEN, 10.0 + this.random.nextFloat() * 12.0, 30, false).alpha(0.6), this.getX(), this.getY() + 0.3, this.getZ(), way.x + this.wild(0.1), way.y + this.wild(0.1), way.z + this.wild(0.1));
            }
            for (int i = 0; i < 8; i++) {
                this.level().addParticle(Puff.of(Puff.Sprite.PIXEL, GREEN, 0.1, 0.1, 17 + this.random.nextInt(10)).moving(0.9, 0.0, 0.0).fade(Puff.Fade.NONE), this.getX(), this.getY() + 0.3, this.getZ(),
                        way.x + this.wild(0.2), way.y + this.wild(0.1), way.z + this.wild(0.2));
            }
        }
        if (anim == MowzAnim.LANTERN_DIE && tick == 1) {
            for (int i = 0; i < 8; i++) {
                this.level().addParticle(ParticleTypes.ITEM_SLIME, this.getX(), this.getY(), this.getZ(), this.wild(0.2), this.wild(0.2), this.wild(0.2));
                this.level().addParticle(Puff.cloud(GREEN, 10.0 + this.random.nextFloat() * 20.0, 30, true).alpha(0.6), this.getX(), this.getY() + 0.3, this.getZ(), this.wild(0.25), this.wild(0.25), this.wild(0.25));
                this.level().addParticle(Puff.orb(GREEN, 1.5, 25), this.getX(), this.getY() + 0.3, this.getZ(), this.wild(0.2), this.wild(0.2), this.wild(0.2));
            }
        }
    }

    /** O clarão em volta dele, que acende e apaga devagar. */
    @Override
    protected void tickShow() {
        if (this.tickCount % 70 == 0 && this.isAlive()) {
            this.level().addParticle(Puff.of(Puff.Sprite.GLOW, Puff.rgb(0.8, 0.95, 0.35), 2.0, 2.0, 70).alpha(0.8).fade(Puff.Fade.PULSE), this.getX(), this.getY(0.8), this.getZ(), 0.0, 0.0, 0.0);
        }
    }

    /** Não pesa: só o sopro e a descida lenta o movem. */
    @Override
    public void travel(Vec3 input) {
        if (this.isInWater() || this.isInLava()) {
            this.moveRelative(0.02F, input);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(this.isInWater() ? 0.8 : 0.5));
        } else {
            float slip = this.onGround() ? this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction() * 0.91F : 0.91F;
            this.moveRelative(this.onGround() ? 0.1F * 0.16277137F / (slip * slip * slip) : 0.02F, input);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(slip));
        }
        this.calculateEntityAnimation(true);
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    /** Guarda para onde ir; quem empurra é o sopro. Desiste se há algo no caminho. */
    private static final class Drift extends MoveControl<Lantern> {
        private int wait;

        Drift(Lantern self) {
            super(self);
        }

        Vec3 way() {
            return new Vec3(this.wantedX - this.mob.getX(), this.wantedY - this.mob.getY(), this.wantedZ - this.mob.getZ());
        }

        @Override
        public void tick() {
            if (this.operation != Operation.MOVE_TO || this.wait-- > 0) return;
            this.wait += this.mob.getRandom().nextInt(5) + 2;
            Vec3 way = this.way();
            if (!this.canReach(way.normalize(), Mth.ceil(way.length()))) this.operation = Operation.WAIT;
        }

        boolean canReach(Vec3 step, int steps) {
            AABB box = this.mob.getBoundingBox();
            for (int i = 1; i < steps; i++) {
                box = box.move(step);
                if (!this.mob.level().noCollision(this.mob, box)) return false;
            }
            return true;
        }
    }

    /** Escolhe um ponto qualquer a até 16 blocos. */
    private static final class Wander extends Goal {
        private final Lantern self;

        Wander(Lantern self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!(this.self.moveControl instanceof Drift drift) || !drift.hasWanted()) return true;
            double far = drift.way().lengthSqr();
            return far < 1.0 || far > 3600.0;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            this.self.moveControl.setWantedPosition(this.self.getX() + this.self.wild(32.0), this.self.getY() + this.self.wild(32.0), this.self.getZ() + this.self.wild(32.0), 1.0);
        }
    }
}
