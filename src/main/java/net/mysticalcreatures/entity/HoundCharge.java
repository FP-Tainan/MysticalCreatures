package net.mysticalcreatures.entity;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A investida do cão das raízes (o {@code ChargeMeleeAttackGoal} do Legendary Creatures): com o alvo à vista e a mais de 8
 * blocos, dispara em linha reta a 1,7× até a casa onde o alvo estava, corrigindo o rumo só enquanto ele fica a até 30° da
 * reta. Ao chegar, morde com a força da corrida: empurra e levanta o alvo e pode desarmar o escudo. Uma por vez, com 6 s
 * de recarga; desiste se ficar 2 s parado no mesmo lugar.
 *
 * <p>Como no original, a meta roda a cada 2 ticks, e por isso os tempos abaixo contam de 2 em 2.
 */
public class HoundCharge extends Goal {
    private static final int DURATION = 9;
    private static final int HIT_AT = 4;
    private static final int COOLDOWN = 120;
    private static final double MIN_DISTANCE = 8.0;
    private static final double SPEED = 1.7;
    private static final double MAX_ANGLE = 30.0;

    private final Creature hound;
    private long lastUse = -COOLDOWN;
    private @Nullable Path path;
    private BlockPos stuckPos = BlockPos.ZERO;
    private int stuckTicks;
    private int animLeft;
    private boolean attacking;
    private boolean hasAttacked;
    private boolean shouldStop;
    private int updatePathTick;
    private boolean pathUpdated;
    private @Nullable Vec3 axis;
    private @Nullable BlockPos targetBlock;

    public HoundCharge(Creature hound) {
        this.hound = hound;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.hound.level().getGameTime() - this.lastUse < COOLDOWN || this.attacking) return false;
        LivingEntity target = this.hound.getTarget();
        if (target == null || !target.isAlive()) return false;
        this.path = this.hound.getNavigation().createPath(target, 0);
        return this.path != null && this.hound.getSensing().hasLineOfSight(target) && this.hound.distanceToSqr(target) > MIN_DISTANCE * MIN_DISTANCE;
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = this.hound.getTarget();
        return target != null && target.isAlive() && !this.shouldStop && !this.hasAttacked;
    }

    @Override
    public void start() {
        this.stuckPos = this.hound.blockPosition();
        this.stuckTicks = 0;
        this.hound.setAggressive(true);
        this.animLeft = 0;
        this.attacking = false;
        this.hasAttacked = false;
        this.updatePathTick = 0;
        this.pathUpdated = false;
        this.axis = null;
        this.targetBlock = null;
        this.shouldStop = false;
    }

    @Override
    public void stop() {
        this.lastUse = this.hound.level().getGameTime();
        if (this.attacking) this.stopAttack();
        this.hound.setAggressive(false);
        this.hound.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = this.hound.getTarget();
        if (target == null) return;
        if (!this.attacking) {
            if (this.hound.blockPosition().equals(this.stuckPos)) {
                if (++this.stuckTicks >= 20) this.shouldStop = true;
            } else {
                this.stuckPos = this.hound.blockPosition();
                this.stuckTicks = 0;
            }
        }
        if (this.axis == null) this.axis = this.hound.position().subtract(target.position());
        if (this.targetBlock == null) this.targetBlock = target.blockPosition();
        double distance = this.hound.distanceToSqr(target);
        if (this.hound.getSensing().hasLineOfSight(target) && this.angleToAxis(target) <= MAX_ANGLE && !target.blockPosition().equals(this.targetBlock)
                && !this.attacking && !this.hasAttacked) {
            this.targetBlock = target.blockPosition();
            this.pathUpdated = false;
        }
        if (!this.hasAttacked && !this.shouldStop && this.hound.level() instanceof ServerLevel level) {
            double spread = this.hound.getBbWidth() / 4.0F;
            level.sendParticles(ParticleTypes.CLOUD, this.hound.getX(), this.hound.getY(), this.hound.getZ(), 5, spread, 0.0, spread, 0.01);
            if (level.getGameTime() % 2L == 0L) {
                this.hound.playOwnSound("step", 0.5F, (this.hound.getRandom().nextFloat() - this.hound.getRandom().nextFloat()) * 0.2F + 1.0F);
            }
        }
        double reach = this.hound.strikeReachSqr(target);
        if (reach / 2.0 < distance) {
            if (--this.updatePathTick <= 0 && !this.pathUpdated) {
                this.pathUpdated = true;
                if (this.move()) this.updatePathTick = 1 + this.hound.getRandom().nextInt(5);
                if (distance > 1024.0) this.updatePathTick += 20;
                else if (distance > 256.0) this.updatePathTick += 10;
            }
        } else {
            this.hound.getNavigation().stop();
        }
        if (distance <= reach && !this.attacking && !this.hasAttacked) this.startAttack();
        if (this.animLeft > 0) this.animLeft--;
        if (this.animLeft == 0 && this.attacking) this.stopAttack();
        if (this.attacking && this.animLeft == DURATION - HIT_AT) this.hit(target);
    }

    private boolean move() {
        Path path = this.hound.getNavigation().createPath(this.targetBlock, 0);
        if (path != null) this.path = path;
        return this.path != null && this.hound.getNavigation().moveTo(this.path, SPEED);
    }

    private void startAttack() {
        this.attacking = true;
        this.animLeft = DURATION;
        this.hound.setAction(Creature.Action.CHARGE);
    }

    private void stopAttack() {
        this.attacking = false;
        if (this.hound.action() == Creature.Action.CHARGE) this.hound.setAction(Creature.Action.NONE);
        this.hasAttacked = true;
    }

    /** Ângulo, em graus, entre a reta da investida e a direção atual do alvo. */
    private double angleToAxis(LivingEntity target) {
        Vec3 now = this.hound.position().subtract(target.position());
        double lengths = now.length() * this.axis.length();
        if (lengths < 1.0E-6) return 0.0;
        return Math.toDegrees(Math.acos(Math.clamp(now.dot(this.axis) / lengths, -1.0, 1.0)));
    }

    /** A mordida no fim da investida: dano cheio e empurrão pela velocidade da corrida. */
    private void hit(LivingEntity target) {
        if (!(this.hound.level() instanceof ServerLevel level)) return;
        this.hound.playOwnSound("attack_hit", 1.0F);
        float damage = (float) this.hound.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float strength = Math.clamp(this.hound.getSpeed() / 0.7F, 0.2F, 5.0F);
        DamageSource source = this.hound.damageSources().mobAttack(this.hound);
        boolean hurt = target.hurtServer(level, source, damage);
        if (target instanceof Player player) this.mayDisableShield(level, player, player.isUsingItem() ? player.getUseItem() : ItemStack.EMPTY);
        if (hurt) {
            target.knockback(strength, this.hound.getX() - target.getX(), this.hound.getZ() - target.getZ(), source, damage);
            double resist = Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            target.setDeltaMovement(target.getDeltaMovement().add(0.0, 0.8 * resist, 0.0));
            this.hound.setLastHurtMob(target);
        }
    }

    /** Um em quatro: o escudo erguido fica 5 s sem servir, como o do jogador golpeado por machado. */
    private void mayDisableShield(ServerLevel level, Player player, ItemStack stack) {
        BlocksAttacks blocks = stack.get(DataComponents.BLOCKS_ATTACKS);
        if (blocks != null && this.hound.getRandom().nextFloat() < 0.25F) blocks.disable(level, player, 5.0F, stack);
    }
}
