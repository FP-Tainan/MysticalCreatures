package net.mysticalcreatures.entity;

import java.util.EnumSet;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Legendary;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * A mordida de raiz do cão (o {@code RootMeleeAttackGoal} do Legendary Creatures): alcança o alvo, morde e não larga mais.
 * A mordida prende o alvo com o efeito Raiz e dá 3 de dano que ignora armadura; depois a mordida longa repete o dano a
 * cada segundo, renovando a Raiz, enquanto o cão fica firme (sem ser empurrado). Larga se o alvo escapar, se o escudo
 * aparar a mordida ou se o cão perder 30% da vida desde que mordeu. Recarga de 6 s.
 *
 * <p>Como no original, a meta roda a cada 2 ticks, e por isso os tempos abaixo contam de 2 em 2.
 */
public class HoundRoot extends Goal {
    private static final int BITE_DURATION = 6;
    private static final int BITE_HIT_AT = 3;
    private static final int HOLD_DURATION = 39;
    private static final int HOLD_EVERY = 10;
    private static final float DAMAGE = 3.0F;
    private static final double STOP_AT_LOST_HEALTH = 0.3;
    private static final double SPEED = 1.0;
    private static final int COOLDOWN = 120;
    private static final AttributeModifier STEADY = new AttributeModifier(MysticalCreatures.id("root_hold"), 1000.0, AttributeModifier.Operation.ADD_VALUE);

    private final Creature hound;
    private long lastUse = -COOLDOWN;
    private int recalc;
    private int biteLeft;
    private int holdLeft;
    private int holdTick;
    private float healthAtStart;
    private boolean shouldStop;
    private boolean bitten;
    private @Nullable LivingEntity held;

    public HoundRoot(Creature hound) {
        this.hound = hound;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.hound.level().getGameTime() - this.lastUse < COOLDOWN) return false;
        LivingEntity target = this.hound.getTarget();
        if (target == null || !target.isAlive()) return false;
        if (this.hound.getNavigation().createPath(target, 0) != null) return true;
        return this.hound.distanceToSqr(target) <= this.hound.strikeReachSqr(target) && this.hound.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = this.hound.getTarget();
        if (target == null || !target.isAlive()) return false;
        if ((this.healthAtStart - this.hound.getHealth()) / this.hound.getMaxHealth() > STOP_AT_LOST_HEALTH) return false;
        return !this.shouldStop;
    }

    @Override
    public void start() {
        this.recalc = 0;
        this.hound.setAggressive(true);
        this.biteLeft = 0;
        this.holdLeft = 0;
        this.holdTick = 0;
        this.healthAtStart = this.hound.getHealth();
        this.shouldStop = false;
        this.bitten = false;
        this.held = null;
    }

    @Override
    public void stop() {
        this.hound.getNavigation().stop();
        this.lastUse = this.hound.level().getGameTime();
        Creature.Action action = this.hound.action();
        if (action == Creature.Action.ATTACK || action == Creature.Action.ROOT) this.hound.setAction(Creature.Action.NONE);
        if (this.held != null) this.release(this.held);
        this.held = null;
        this.hound.setAggressive(false);
    }

    private boolean attacking() {
        Creature.Action action = this.hound.action();
        return action == Creature.Action.ATTACK && this.biteLeft > 0 || action == Creature.Action.ROOT;
    }

    @Override
    public void tick() {
        if (this.biteLeft > 0) this.biteLeft--;
        if (this.holdLeft > 0) this.holdLeft--;
        LivingEntity target = this.hound.getTarget();
        if (target == null) return;
        this.hound.getLookControl().setLookAt(target.position());
        if (this.holdLeft <= 0) this.chase(target);
        double distance = this.hound.distanceToSqr(target);
        double reach = this.hound.strikeReachSqr(target);
        if (distance <= reach && !this.attacking() && !this.bitten) {
            this.hound.lookAt(EntityAnchorArgument.Anchor.EYES, target.position());
            this.biteLeft = BITE_DURATION;
            this.hound.setAction(Creature.Action.ATTACK);
        }
        if (this.bitten && this.holdLeft == 0) {
            this.hound.lookAt(EntityAnchorArgument.Anchor.EYES, target.position());
            this.holdLeft = HOLD_DURATION;
            this.hound.setAction(Creature.Action.ROOT);
            this.hound.playOwnSound("root", 1.0F);
        }
        if (this.hound.action() == Creature.Action.ATTACK && this.biteLeft == BITE_DURATION - BITE_HIT_AT && !this.bitten) this.bite(target);
        if (this.hound.action() == Creature.Action.ROOT && --this.holdTick <= 0) {
            this.holdTick = HOLD_EVERY;
            this.hold(target);
        }
        if (this.bitten && distance >= reach * 1.5) this.shouldStop = true;
    }

    /** A perseguição do original: recalcula o caminho a cada 2 a 5 passadas, menos quando o alvo está longe. */
    private void chase(LivingEntity target) {
        if (--this.recalc > 0) return;
        this.recalc = 2 + this.hound.getRandom().nextInt(4);
        double distance = this.hound.distanceToSqr(target);
        if (distance > 1024.0) this.recalc += 10;
        else if (distance > 256.0) this.recalc += 5;
        if (!this.hound.getNavigation().moveTo(target, SPEED)) this.recalc += 15;
    }

    /** A primeira mordida: prende e fere, ou, se o escudo aparar, fere como golpe comum e larga. */
    private void bite(LivingEntity target) {
        if (!(this.hound.level() instanceof ServerLevel level)) return;
        this.hound.playOwnSound("attack_hit", 1.0F);
        if (!blockedBy(target)) {
            this.root(target);
            target.hurtServer(level, rootDamage(level), DAMAGE);
            this.held = target;
            this.holdTick = HOLD_EVERY;
            this.bitten = true;
        } else {
            target.hurtServer(level, this.hound.damageSources().mobAttack(this.hound), DAMAGE);
            this.shouldStop = true;
        }
    }

    /** Cada segundo da mordida longa. */
    private void hold(LivingEntity target) {
        if (!(this.hound.level() instanceof ServerLevel level)) return;
        this.root(target);
        if (blockedBy(target)) target.hurtServer(level, this.hound.damageSources().mobAttack(this.hound), DAMAGE);
        else target.hurtServer(level, rootDamage(level), DAMAGE);
    }

    private void root(LivingEntity target) {
        target.addEffect(new MobEffectInstance(Legendary.ROOT, 40, 0, false, false, true));
        AttributeInstance knockback = this.hound.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null && !knockback.hasModifier(STEADY.id())) knockback.addTransientModifier(STEADY);
    }

    private void release(LivingEntity target) {
        if (target.hasEffect(Legendary.ROOT)) target.removeEffect(Legendary.ROOT);
        AttributeInstance knockback = this.hound.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null && knockback.hasModifier(STEADY.id())) knockback.removeModifier(STEADY.id());
    }

    /** O dano da raiz não tem causador, como no original: não empurra quem está preso. */
    private static DamageSource rootDamage(ServerLevel level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Legendary.ROOT_ATTACK));
    }

    /** O alvo ergueu o escudo de frente para o cão. */
    private boolean blockedBy(LivingEntity target) {
        if (!target.isBlocking()) return false;
        Vec3 toTarget = this.hound.position().vectorTo(target.position()).normalize();
        Vec3 flat = new Vec3(toTarget.x, 0.0, toTarget.z);
        return flat.dot(target.getViewVector(1.0F)) < 0.0;
    }
}
