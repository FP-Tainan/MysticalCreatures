package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** A sentinela: enterrada perto da boca do formigueiro, da cor do chão, salta em quem passa, prende com as patas e rói. */
public class MyrmexSentinel extends Myrmex {
    private static final int HIDING = SPECIAL;
    /** Quanto tempo ela fica à vista depois de uma briga, em ticks. */
    private static final int SHOWN = 300;
    private int seen;

    public MyrmexSentinel(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected int rank() {
        return 2;
    }

    @Override
    protected MobEffectInstance venom() {
        return new MobEffectInstance(MobEffects.POISON, 100, 2);
    }

    public final boolean isHiding() {
        return this.marked(HIDING);
    }

    @Override
    protected void registerDuties() {
        this.goalSelector.addGoal(2, new Lurk());
        this.goalSelector.addGoal(3, this.outing(1.0, () -> true));
        this.goalSelector.addGoal(6, new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.hiding = this.isHiding();
    }

    @Override
    protected void tickBody() {
        super.tickBody();
        this.leans.toward(Lean.GROUND, this.isHiding(), 1.0F, 20.0F);
        this.leans.toward(Lean.STARE, this.isVehicle(), 1.0F, 20.0F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.seen > 0) this.seen--;
        if (this.getTarget() != null || this.isVehicle()) this.seen = Math.max(this.seen, 100);
        if (this.isHiding() && (this.seen > 0 || this.getTradingPlayer() != null || !this.onGround())) this.mark(HIDING, false);
        if (this.isVehicle() && this.idle()) this.animate(MowzAnim.MYRMEX_NIBBLE);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isVehicle();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.seen = SHOWN;
        if (damage >= 1.0F && this.isVehicle() && this.random.nextInt(2) == 0) this.ejectPassengers();
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!this.isGrown() || !this.idle() || this.isVehicle()) return true;
        this.seen = SHOWN;
        boolean light = target.getBbWidth() < 2.0F && !(target instanceof LivingEntity living && living.isBaby() && target instanceof net.minecraft.world.entity.player.Player);
        this.animate(light && this.random.nextInt(2) == 0 ? MowzAnim.MYRMEX_GRAB : this.random.nextBoolean() ? MowzAnim.MYRMEX_STAB : MowzAnim.MYRMEX_SLASH);
        return true;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        boolean near = target != null && target.isAlive() && this.isInReach(target);
        switch (anim) {
            case MYRMEX_GRAB -> {
                if (tick != 7) return;
                this.cry("myrmex_sting", 1.0F, 1.0F);
                if (near && this.bite(level, target, 0.5F)) target.startRiding(this, true, true);
            }
            case MYRMEX_NIBBLE -> {
                if (tick != 5 || !(this.getFirstPassenger() instanceof LivingEntity held)) return;
                this.cry("myrmex_bite", 1.0F, 1.0F);
                this.bite(level, held, 1.0F / 6.0F);
            }
            case MYRMEX_SLASH -> {
                if (tick % 5 != 0 || tick == 0 || tick > 20) return;
                this.cry("myrmex_bite", 1.0F, 1.0F);
                if (near) {
                    target.damageCooldownTime = 0;
                    this.bite(level, target, 0.25F);
                }
            }
            case MYRMEX_STAB -> {
                if (tick != 6 && tick != 16) return;
                this.cry("myrmex_sting", 1.0F, 1.0F);
                if (near && this.bite(level, target, 1.0F)) target.addEffect(this.venom(), this);
            }
            default -> { }
        }
    }

    /** Quem ela prendeu fica diante das patas; no bote, vem puxado de longe. */
    @Override
    protected void positionRider(Entity held, MoveFunction move) {
        int pull = this.anim() == MowzAnim.MYRMEX_GRAB ? Math.clamp(this.animTick(), 0, 10) : 10;
        Vec3 at = this.ahead(3.25 - pull * 0.2, 0.0, held.getBbHeight() >= 1.75F ? held.getBbHeight() - 2.0 : pull * 0.035);
        move.accept(held, at.x, at.y, at.z);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    public boolean isPushable() {
        return !this.isHiding() && super.isPushable();
    }

    /** Fora do formigueiro e sem ninguém para enfrentar, ela se enterra e espera. */
    private final class Lurk extends Goal {
        Lurk() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            MyrmexSentinel self = MyrmexSentinel.this;
            return self.isHiding() || self.hive() != null && self.seen == 0 && self.getTarget() == null && self.onGround() && self.getTradingPlayer() == null && !self.isInside() && !self.isOnResin()
                    && self.level().canSeeSky(self.blockPosition()) && self.random.nextInt(reducedTickDelay(60)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return MyrmexSentinel.this.isHiding() && MyrmexSentinel.this.getTarget() == null;
        }

        @Override
        public void start() {
            MyrmexSentinel.this.getNavigation().stop();
            MyrmexSentinel.this.mark(HIDING, true);
        }

        @Override
        public void stop() {
            MyrmexSentinel.this.mark(HIDING, false);
        }
    }

    @Override
    protected float getMaxHeadRotationRelativeToBody() {
        return this.isHiding() ? 0.0F : super.getMaxHeadRotationRelativeToBody();
    }
}
