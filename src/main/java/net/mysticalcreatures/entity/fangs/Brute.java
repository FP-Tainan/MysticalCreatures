package net.mysticalcreatures.entity.fangs;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * Os brutos do Fangs n' Claws (hobgoblins e golens): chegam correndo, param a 3 blocos, erguem o braço e só ferem quem ainda
 * estiver ao alcance quando ele desce. De longe, ou empacados, usam o golpe especial de cada um.
 */
abstract class Brute extends FangCreature {
    static final double CLOSE = 3.0, REACH = 5.0;
    static final int INTERVAL = 25;
    private @Nullable LivingEntity victim;

    Brute(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Pode brigar agora (o golem dormindo ou caído não). */
    boolean canFight() {
        return true;
    }

    /** O golpe especial, se for a hora dele; devolve se começou. */
    abstract boolean special(LivingEntity target, double distance, boolean sees, int stuck);

    /** Passa um tick das recargas dos golpes especiais. */
    abstract void cool();

    abstract double chaseSpeed();

    abstract double nearSpeed();

    /** Tick do golpe comum em que o braço desce, duração dele e até onde ainda acerta. */
    abstract int hitTick();

    abstract int swingTicks();

    double hitReach() {
        return REACH;
    }

    /** Qual golpe comum tocar. */
    Action swingAction() {
        return Action.ATTACK;
    }

    /** O golpe pegou. */
    void onLanded(ServerLevel level, LivingEntity target, Action action) {}

    /** Ergue o braço contra o alvo. */
    public void swing(LivingEntity target) {
        this.victim = target;
        this.act(this.swingAction(), this.swingTicks());
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!(target instanceof LivingEntity living)) return false;
        this.swing(living);
        return true;
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        if (this.victim == null || tick != this.hitTick()) return;
        LivingEntity target = this.victim;
        this.victim = null;
        if (target.isAlive() && this.distanceTo(target) <= this.hitReach() && this.hasLineOfSight(target) && this.strike(level, target)) this.onLanded(level, target, action);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // o original põe 10 de volume, que se ouve a 160 blocos; aqui, a 32
        this.playSound(SoundEvents.WARDEN_STEP, 2.0F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    /** A perseguição. */
    static final class Pursue extends CombatGoal {
        private final Brute brute;
        private int cooldown, stuck;

        Pursue(Brute brute) {
            super(brute);
            this.brute = brute;
        }

        @Override
        public boolean canUse() {
            return this.brute.canFight() && super.canUse();
        }

        @Override
        public void stop() {
            this.brute.setRunning(false);
            this.brute.getNavigation().stop();
            this.stuck = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = this.brute.getTarget();
            if (this.cooldown > 0) this.cooldown--;
            this.brute.cool();
            if (target == null) return;
            this.brute.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.brute.acting()) {
                this.brute.setRunning(false);
                this.brute.getNavigation().stop();
                return;
            }
            if (this.brute.getNavigation().isStuck()) {
                this.stuck++;
                if (this.brute.onGround()) this.brute.getJumpControl().jump();
                if (this.stuck % 20 == 0) this.brute.getNavigation().moveTo(target, this.brute.chaseSpeed());
            } else if (this.brute.getNavigation().isInProgress() || this.brute.distanceTo(target) <= REACH) {
                this.stuck = 0;
            } else {
                // sem caminho até o alvo também conta como empacado
                this.stuck++;
            }
            double distance = this.brute.distanceTo(target);
            boolean sees = this.brute.hasLineOfSight(target);
            if (this.brute.special(target, distance, sees, this.stuck)) {
                this.stuck = 0;
                this.brute.setRunning(false);
                this.brute.getNavigation().stop();
                return;
            }
            boolean far = distance > REACH || !sees;
            this.brute.setRunning(far);
            if (far) this.brute.getNavigation().moveTo(target, this.brute.chaseSpeed());
            else if (distance >= CLOSE) this.brute.getNavigation().moveTo(target, this.brute.nearSpeed());
            else this.brute.getNavigation().stop();
            if (!far && this.cooldown <= 0) {
                this.cooldown = INTERVAL;
                this.brute.swing(target);
            }
        }
    }
}
