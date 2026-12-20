package net.mysticalcreatures.entity;

import java.util.Comparator;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * A facção dos goblins (o {@code GoblinAi} do original): quem é goblin, quem eles podem mirar (só jogadores e quem os
 * feriu, nunca aldeões, golens nem animais), o alerta aos aliados, a mira com previsão de movimento e o arremesso em
 * arco. Disfarçado é quem usa as orelhas falsas na cabeça ou tem o efeito de disfarce.
 */
public final class GoblinFaction {
    /** Os goblins do mod; além deles, o goblin das cavernas, o andarilho e o grobô sem dono. */
    public static final TagKey<EntityType<?>> GOBLINS = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("goblins"));
    /** O que, na cabeça, faz um goblin tomar o jogador por outro goblin. */
    public static final TagKey<Item> DISGUISE = TagKey.create(Registries.ITEM, MysticalCreatures.id("goblin_disguise"));

    private GoblinFaction() {
    }

    public static boolean isGoblin(@Nullable Entity entity) {
        if (entity == null) return false;
        if (entity.is(GOBLINS)) return true;
        if (!(entity instanceof Creature creature)) return false;
        Kind.Goblin goblin = creature.kind().goblin;
        return goblin == Kind.Goblin.CAVE || goblin == Kind.Goblin.WANDERER || goblin == Kind.Goblin.GROBOT && !creature.isTame();
    }

    public static boolean isDisguised(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(DISGUISE) || net.mysticalcreatures.item.GoblinItems.DISGUISE != null && entity.hasEffect(net.mysticalcreatures.item.GoblinItems.DISGUISE);
    }

    /** Goblin não fere goblin nem disfarçado, nem com projétil. */
    public static boolean canHarm(@Nullable Entity attacker, Entity target) {
        if (attacker instanceof Projectile projectile) attacker = projectile.getOwner();
        return !(isGoblin(attacker) && target instanceof LivingEntity living) || !isGoblin(living) && !isDisguised(living);
    }

    public static boolean validTarget(@Nullable LivingEntity target) {
        return target != null && target.isAlive() && !isGoblin(target) && !isDisguised(target)
                && !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    public static boolean canTarget(Mob mob, @Nullable LivingEntity target) {
        if (!validTarget(target) || target.level() != mob.level() || !mob.canAttack(target)) return false;
        Goblins.State state = mob instanceof Creature creature ? creature.goblinState() : null;
        return state == null || state.ignoreUntil <= mob.level().getGameTime() || state.ignored == null || !target.getUUID().equals(state.ignored)
                || target == mob.getLastHurtByMob() && mob.tickCount - mob.getLastHurtByMobTimestamp() < 20;
    }

    /** Inimigo é o jogador, o alvo atual ou quem o feriu nos últimos 5 segundos. */
    public static boolean isEnemy(Mob mob, LivingEntity target) {
        return canTarget(mob, target) && (target instanceof Player || target == mob.getTarget()
                || target == mob.getLastHurtByMob() && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100);
    }

    /** Ao entrar em combate: os combatentes a até 10 blocos que o veem pegam o mesmo alvo e acordam. */
    public static void alertAllies(Mob mob, LivingEntity target) {
        for (Creature ally : mob.level().getEntitiesOfClass(Creature.class, mob.getBoundingBox().inflate(10.0),
                candidate -> candidate != mob && candidate.getTarget() == null && candidate.kind().goblin.fights && canTarget(candidate, target))) {
            if (ally.hasLineOfSight(mob)) {
                ally.setShiftKeyDown(false);
                ally.setTarget(target);
            }
        }
    }

    /** Onde o alvo vai estar daqui a tantos ticks (no máximo 10), andando no máximo 0,6 por tick. */
    public static Vec3 predictPosition(LivingEntity target, double ticks) {
        Vec3 movement = target.position().subtract(new Vec3(target.xo, target.yo, target.zo));
        if (movement.lengthSqr() > 0.36) movement = movement.normalize().scale(0.6);
        return target.getBoundingBox().getCenter().add(movement.multiply(1.0, target.onGround() ? 0.0 : 0.5, 1.0).scale(Math.clamp(ticks, 0.0, 10.0) * 0.8));
    }

    /** Arremesso em arco que cai no ponto, com a queda (0,05) e o atrito (0,99) das flechas. */
    public static void shootAt(Projectile projectile, Vec3 position, float speed) {
        Vec3 offset = position.subtract(projectile.position());
        double time = Math.max(0.1, offset.length() / speed);
        Vec3 velocity = Vec3.ZERO;
        for (int i = 0; i < 12; i++) {
            double travel = (1.0 - Math.pow(0.99, time)) / 0.01;
            velocity = new Vec3(offset.x / travel, (offset.y + 5.0 * (time - travel)) / travel, offset.z / travel);
            time = Math.clamp(time * velocity.length() / speed, 0.1, 120.0);
        }
        projectile.shoot(velocity.x, velocity.y, velocity.z, speed, 0.0F);
    }

    public static boolean isActing(Creature mob) {
        return mob.goblinState().acting;
    }

    /** O alvo que deixou de valer (pacífico, disfarce, criativo) é largado; com alvo, ninguém dorme. */
    public static void updateCombat(Creature mob) {
        if (mob.getLastHurtByMob() != null && !validTarget(mob.getLastHurtByMob())) mob.setLastHurtByMob(null);
        LivingEntity target = mob.getTarget();
        if (target != null && (mob.level().getDifficulty() == Difficulty.PEACEFUL || !canTarget(mob, target))) {
            mob.setTarget(null);
            mob.setAggressive(false);
            mob.getNavigation().stop();
            target = null;
        }
        if (target != null) mob.setShiftKeyDown(false);
    }

    /**
     * De noite (13000 a 23000), sem alvo, volta para onde nasceu e, a até 2 blocos, agacha para dormir; de dia ou com
     * alvo, levanta. Os gobs e o ferreiro medem só na horizontal.
     */
    public static void updateRest(Creature mob, boolean canRest, boolean checkHeight) {
        Goblins.State state = mob.goblinState();
        if (!state.hasHome) state.setHome(mob);
        long time = mob.level().getOverworldClockTime() % 24000L;
        if (time <= 13000L || time >= 23000L || mob.getTarget() != null) {
            mob.setShiftKeyDown(false);
        } else if (canRest && !mob.isShiftKeyDown()) {
            if (Math.abs(mob.getX() - state.homeX) <= 2.0 && (!checkHeight || Math.abs(mob.getY() - state.homeY) <= 2.0) && Math.abs(mob.getZ() - state.homeZ) <= 2.0) {
                mob.getNavigation().stop();
                mob.setShiftKeyDown(true);
            } else if (mob.tickCount % 20 == 0) {
                mob.getNavigation().moveTo(state.homeX, state.homeY, state.homeZ, 1.0);
            }
        }
    }

    /** O alvo do original: o inimigo mais perto, e quem o feriu há pouco conta como se estivesse a 35% da distância. */
    public static final class PlayerTarget extends NearestAttackableTargetGoal<LivingEntity> {
        public PlayerTarget(Mob mob) {
            super(mob, LivingEntity.class, 5, true, false, (candidate, level) -> isEnemy(mob, candidate));
        }

        @Override
        protected void findTarget() {
            LivingEntity attacker = this.mob.getLastHurtByMob();
            this.target = this.mob.level().getEntitiesOfClass(LivingEntity.class, this.getTargetSearchArea(this.getFollowDistance()),
                            candidate -> isEnemy(this.mob, candidate) && this.targetConditions.test(getServerLevel(this.mob), this.mob, candidate))
                    .stream()
                    .min(Comparator.comparingDouble(candidate -> this.mob.distanceToSqr(candidate)
                            * (candidate == attacker && this.mob.tickCount - this.mob.getLastHurtByMobTimestamp() < 100 ? 0.35 : 1.0)))
                    .orElse(null);
        }

        @Override
        public boolean canContinueToUse() {
            return canTarget(this.mob, this.mob.getTarget()) && super.canContinueToUse();
        }
    }

    /** Olha o jogador, menos o disfarçado. */
    public static final class Look extends net.minecraft.world.entity.ai.goal.LookAtPlayerGoal {
        public Look(Mob mob, Class<? extends LivingEntity> type, float distance) {
            super(mob, type, distance);
        }

        @Override
        public boolean canUse() {
            return super.canUse() && !(this.lookAt instanceof LivingEntity living && isDisguised(living));
        }

        @Override
        public boolean canContinueToUse() {
            return this.lookAt instanceof LivingEntity living && !isDisguised(living) && super.canContinueToUse();
        }
    }

    /** Foge de quem é alvo válido (jogador sem disfarce), mas não no meio de uma ação. */
    public static final class Avoid<T extends LivingEntity> extends net.minecraft.world.entity.ai.goal.AvoidEntityGoal<T> {
        public Avoid(Creature mob, Class<T> type, float distance, double walkSpeed, double sprintSpeed) {
            super(mob, type, distance, walkSpeed, sprintSpeed, entity -> validTarget(entity));
        }

        @Override
        public boolean canContinueToUse() {
            return validTarget(this.toAvoid) && !isActing((Creature) this.mob) && this.mob.distanceToSqr(this.toAvoid) < this.maxDist * this.maxDist
                    && super.canContinueToUse();
        }

        @Override
        public void tick() {
            if (validTarget(this.toAvoid) && !isActing((Creature) this.mob)) super.tick();
            else this.mob.getNavigation().stop();
        }

        @Override
        public void stop() {
            super.stop();
            this.mob.getNavigation().stop();
        }
    }

    /** O corpo parado não vira a cabeça além do limite, a não ser em combate. */
    static float headTurn(Mob mob) {
        return Mth.rotateIfNecessary(mob.yHeadRot, mob.yBodyRot, mob.getMaxHeadYRot());
    }
}
