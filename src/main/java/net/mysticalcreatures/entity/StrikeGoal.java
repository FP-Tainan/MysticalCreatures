package net.mysticalcreatures.entity;

import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.mysticalcreatures.Kind;
import org.jspecify.annotations.Nullable;

/**
 * O golpe com tempo do Legendary Creatures: persegue o alvo e, ao alcançá-lo, começa a animação de golpe; o dano sai num
 * tick fixo dela, mesmo que o alvo tenha recuado, e depois vem a recarga. O devorador toca o próprio som ao começar o
 * golpe e todos tocam o som da mordida no tick do dano.
 */
public class StrikeGoal extends MeleeAttackGoal {
    private final Creature creature;
    private final Kind.Strike strike;
    /** Quando diz sim, este golpe larga para outro ataque começar (o cão, quando a investida ou a raiz estão prontas). */
    private final @Nullable BooleanSupplier yieldTo;
    private int animLeft;
    private int cooldown;

    public StrikeGoal(Creature creature, Kind.Strike strike, @Nullable BooleanSupplier yieldTo) {
        super(creature, strike.speed(), true);
        this.creature = creature;
        this.strike = strike;
        this.yieldTo = yieldTo;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.yieldTo != null && this.yieldTo.getAsBoolean()) return false;
        return super.canContinueToUse();
    }

    @Override
    public void start() {
        super.start();
        this.animLeft = 0;
        this.cooldown = 0;
    }

    @Override
    public void stop() {
        super.stop();
        if (this.animLeft > 0 && this.creature.action() == Creature.Action.ATTACK) this.creature.setAction(Creature.Action.NONE);
        this.animLeft = 0;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (this.animLeft > 0) {
            this.animLeft--;
            if (this.animLeft == this.strike.duration() - this.strike.hitTick() && this.creature.level() instanceof ServerLevel level) {
                this.creature.playOwnSound("attack_hit", 1.0F);
                this.creature.doHurtTarget(level, target);
            }
            if (this.animLeft == 0) {
                this.creature.setAction(Creature.Action.NONE);
                this.cooldown = this.strike.cooldown();
            }
            return;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
            return;
        }
        if (this.creature.distanceToSqr(target) <= this.creature.strikeReachSqr(target)) {
            this.creature.lookAt(EntityAnchorArgument.Anchor.EYES, target.position());
            this.animLeft = this.strike.duration();
            this.creature.setAction(Creature.Action.ATTACK);
            this.creature.playOwnSound("attack", 1.0F);
        }
    }

    /** Está no meio da animação de golpe. */
    public boolean isStriking() {
        return this.animLeft > 0;
    }
}
