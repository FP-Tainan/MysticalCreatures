package net.mysticalcreatures.entity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import org.jspecify.annotations.Nullable;

/**
 * O combate dos goblins (o {@code GoblinCombatGoal} do original): um goal só, com o papel de cada um. Cada ação tem o
 * tick do golpe e a duração da animação; depois espera 8 a 16 ticks. Só ataca depois de ver o alvo por 4 ticks e mira
 * onde ele vai estar. Quem luta de perto flanqueia em arco; quem atira recua se o alvo chega perto, se aproxima se ele
 * se afasta e muda de lado se o caminho do tiro está tapado (4 falhas e desiste dele). Desiste do alvo por 5 segundos
 * se passar 5 segundos sem vê-lo, se ele passar de 64 blocos, se ficar preso 6 segundos ou se estiver a mais de 80
 * blocos de casa. Desligado no pacífico, menos a cura do xamã.
 */
final class GoblinCombat extends Goal {
    enum Role { LIGHT, BRAWLER, GUARD, ARCHER, BOMBER, SUMMONER, SHAMAN, ROBOT }

    /** A ação, a animação que ela toca, o tick do efeito e a duração. */
    private enum Move {
        NONE(Creature.Action.NONE, 0, 0),
        BONK(Creature.Action.ATTACK, 5, 15),
        MELEE(Creature.Action.ATTACK, 13, 25),
        ARROW(Creature.Action.ATTACK, 38, 40),
        BOMB(Creature.Action.ATTACK, 25, 35),
        SUMMON(Creature.Action.TURRET, 25, 35),
        FIRE(Creature.Action.FIRE, 32, 40),
        POISON(Creature.Action.POISON, 30, 40),
        HEAL(Creature.Action.HEAL, 30, 40),
        BLOCK(Creature.Action.BLOCK, 0, 40),
        FUSE(Creature.Action.NONE, 10, 10);

        final Creature.Action action;
        final int impact;
        final int duration;

        Move(Creature.Action action, int impact, int duration) {
            this.action = action;
            this.impact = impact;
            this.duration = duration;
        }
    }

    private final Creature mob;
    private final Role role;
    private Move move = Move.NONE;
    private @Nullable LivingEntity actionTarget;
    private @Nullable LivingEntity patient;
    private Vec3 aim = Vec3.ZERO;
    private Vec3 lastProgress = Vec3.ZERO;
    private int elapsed;
    private int seen;
    private int unseen;
    private int stalled;
    private int failedShots;
    private boolean initialized;
    private boolean clockwise;
    private long nextAttack;
    private long nextBlock;
    private long nextHeal;
    private long nextFire;
    private long nextPoison;
    private long nextSummon;
    private long nextPath;
    private long nextPatientCheck;
    private long repositionUntil;

    GoblinCombat(Creature mob, Role role) {
        this.mob = mob;
        this.role = role;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    static Role roleOf(Kind.Goblin goblin) {
        return switch (goblin) {
            case GOBS, DRUNK -> Role.LIGHT;
            case BLACKSMITH -> Role.BRAWLER;
            case KNIGHT, CHAMPION, LEADER -> Role.GUARD;
            case HUNTER, HUNTSMAN -> Role.ARCHER;
            case ENGINEER -> Role.BOMBER;
            case ENGINEERESS -> Role.SUMMONER;
            case SHAMAN -> Role.SHAMAN;
            default -> Role.ROBOT;
        };
    }

    private Goblins.State state() {
        return this.mob.goblinState();
    }

    @Override
    public boolean canUse() {
        if (this.mob.level().isClientSide() || !this.mob.isAlive()) return false;
        if (!this.initialized) {
            this.initialized = true;
            this.resetState();
            MobEffectInstance slow = this.mob.getEffect(MobEffects.SLOWNESS);
            if (slow != null && slow.getAmplifier() == 99) this.mob.removeEffect(MobEffects.SLOWNESS);
        }
        if (this.role == Role.ROBOT && this.mob.isShiftKeyDown()) return false;
        if (this.role == Role.SHAMAN && this.findPatient() != null && this.time() >= this.nextHeal) return true;
        if (this.mob.level().getDifficulty() == Difficulty.PEACEFUL) return false;
        if (this.role == Role.ROBOT && !this.validEnemy(this.mob.getTarget()) && this.mob.tickCount % 10 < 2) {
            this.mob.setTarget(this.mob.level().getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(24.0), this::robotEnemy).stream()
                    .filter(this.mob::hasLineOfSight)
                    .min(Comparator.comparingDouble(this.mob::distanceToSqr))
                    .orElse(null));
        }
        return this.validEnemy(this.mob.getTarget());
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.mob.isAlive() || this.role == Role.ROBOT && this.mob.isShiftKeyDown()) return false;
        if (this.move.impact > 0 && this.elapsed >= this.move.impact && this.elapsed < this.move.duration) return true;
        if (this.move == Move.HEAL && this.validPatient(this.actionTarget)) return true;
        if (this.role == Role.SHAMAN && this.time() >= this.nextHeal && this.findPatient() != null) return true;
        return this.mob.level().getDifficulty() != Difficulty.PEACEFUL && this.validEnemy(this.mob.getTarget());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.resetState();
        this.mob.setAggressive(true);
        if (this.role != Role.ROBOT) this.mob.setShiftKeyDown(false);
        this.state().onBattle = true;
        this.clockwise = this.mob.getRandom().nextBoolean();
        this.nextAttack = Math.max(this.nextAttack, this.time() + 4L + this.mob.getRandom().nextInt(9));
        this.nextPath = 0L;
        this.seen = this.unseen = this.stalled = 0;
        this.failedShots = 0;
        this.lastProgress = this.mob.position();
        LivingEntity target = this.mob.getTarget();
        if (this.role != Role.ROBOT && target != null && this.validEnemy(target)) GoblinFaction.alertAllies(this.mob, target);
    }

    @Override
    public void stop() {
        this.endAction(true);
        this.resetState();
        this.mob.setAggressive(false);
        this.mob.setSprinting(false);
        this.mob.getNavigation().stop();
        this.mob.getMoveControl().strafe(0.0F, 0.0F);
    }

    @Override
    public void tick() {
        if (this.move != Move.NONE) {
            this.tickAction();
            return;
        }
        LivingEntity target = this.mob.getTarget();
        if (this.role == Role.SHAMAN && this.time() >= this.nextHeal) {
            LivingEntity ally = this.findPatient();
            if (ally != null && this.mob.distanceToSqr(ally) <= 64.0 && this.mob.hasLineOfSight(ally)) {
                this.begin(Move.HEAL, ally);
                this.nextHeal = this.time() + 120L;
                if (ally instanceof Creature creature) {
                    creature.goblinState().healer = this.mob.getUUID();
                    creature.goblinState().healReservedUntil = this.time() + 45L;
                }
                return;
            }
            if (ally != null && (!this.validEnemy(target) || ally.getHealth() < ally.getMaxHealth() * 0.4 && target != null && this.mob.distanceToSqr(target) > 25.0)) {
                if (this.time() >= this.nextPath) {
                    this.nextPath = this.time() + 10L;
                    this.mob.getNavigation().moveTo(ally, 1.0);
                }
                return;
            }
        }
        if (target == null || !target.isAlive()) return;
        boolean visible = this.mob.hasLineOfSight(target);
        this.seen = visible ? Math.min(40, this.seen + 1) : 0;
        this.unseen = visible ? 0 : this.unseen + 1;
        if (this.unseen > 100 || this.mob.distanceToSqr(target) > 4096.0 || this.tooFarFromHome()) {
            this.abandon(target);
            return;
        }
        this.face(target.getEyePosition(), 25.0F);
        if (this.role == Role.GUARD && this.shouldBlock(target, visible)) {
            this.begin(Move.BLOCK, target);
            this.nextBlock = this.time() + 90L + this.mob.getRandom().nextInt(31);
            return;
        }
        if (this.time() >= this.nextAttack && this.seen >= 4 && this.validEnemy(target)) {
            double distance = this.mob.distanceToSqr(target);
            switch (this.role) {
                case LIGHT, BRAWLER, GUARD -> {
                    if (this.inMeleeRange(target)) {
                        this.begin(this.role == Role.LIGHT ? Move.BONK : Move.MELEE, target);
                        return;
                    }
                }
                case ARCHER -> {
                    if (distance <= 784.0 && this.time() >= this.repositionUntil && (distance >= 16.0 || this.mob.getNavigation().isStuck() || this.stalled >= 30)) {
                        this.begin(Move.ARROW, target);
                        return;
                    }
                }
                case BOMBER -> {
                    if (distance >= 25.0 && distance <= 576.0 && this.time() >= this.repositionUntil) {
                        this.begin(Move.BOMB, target);
                        return;
                    }
                }
                case SUMMONER -> {
                    if (this.time() >= this.nextSummon && distance <= 576.0 && this.summonedRobots() < 2) {
                        this.begin(Move.SUMMON, target);
                        this.nextSummon = this.time() + 160L;
                        return;
                    }
                }
                case SHAMAN -> {
                    if (distance <= 144.0) {
                        boolean fireproof = target.fireImmune() || target.hasEffect(MobEffects.FIRE_RESISTANCE);
                        boolean poisonable = target.canBeAffected(new MobEffectInstance(MobEffects.POISON, 80));
                        if (this.time() < this.nextPoison || !poisonable || target.hasEffect(MobEffects.POISON)
                                || !fireproof && !target.isOnFire() && !this.mob.getRandom().nextBoolean()) {
                            if (this.time() >= this.nextFire && !fireproof) this.begin(Move.FIRE, target);
                            else if (this.time() >= this.nextPoison && poisonable) this.begin(Move.POISON, target);
                        } else {
                            this.begin(Move.POISON, target);
                        }
                        if (this.move != Move.NONE) {
                            if (this.move == Move.FIRE) this.nextFire = this.time() + 100L;
                            else this.nextPoison = this.time() + 140L;
                            return;
                        }
                    }
                }
                case ROBOT -> {
                    if (distance <= 2.25) {
                        this.begin(Move.FUSE, target);
                        this.mob.playSound(SoundEvents.CREEPER_PRIMED, 0.5F, 1.8F);
                        return;
                    }
                }
            }
        }
        this.move(target, visible);
    }

    private void begin(Move next, LivingEntity target) {
        this.move = next;
        this.actionTarget = target;
        this.elapsed = 0;
        this.stalled = 0;
        this.aim = GoblinFaction.predictPosition(target, next == Move.ARROW ? this.mob.distanceTo(target) / 2.2 : 3.0);
        this.mob.getNavigation().stop();
        this.mob.getMoveControl().strafe(0.0F, 0.0F);
        this.mob.setSprinting(false);
        this.face(target.getEyePosition(), 45.0F);
        this.state().acting = true;
        if (next.action != Creature.Action.NONE) this.mob.setAction(next.action);
        switch (next) {
            case FIRE -> this.sound("shaman_fire_charge", 1.0F);
            case POISON -> this.sound("shaman_poison", 1.0F);
            case HEAL -> this.sound("shaman_heal", 1.0F);
            case SUMMON -> this.sound("crafting", 0.7F);
            case BLOCK -> this.state().interrupt = false;
            default -> { }
        }
    }

    private void tickAction() {
        LivingEntity target = this.actionTarget;
        boolean support = this.move == Move.HEAL;
        boolean recovering = this.move.impact > 0 && this.elapsed >= this.move.impact;
        boolean valid = support ? this.validPatient(target) : this.validEnemy(target) && target == this.mob.getTarget();
        if (target == null || !recovering && !valid || this.state().interrupt) {
            this.state().interrupt = false;
            this.endAction(true);
            this.nextAttack = this.time() + 12L;
            return;
        }
        this.elapsed++;
        this.state().elapsed = this.elapsed;
        this.mob.getNavigation().stop();
        if (this.move == Move.BLOCK || this.elapsed < this.move.impact - 4) this.face(target.getEyePosition(), this.move == Move.BLOCK ? 12.0F : 25.0F);
        boolean spell = this.move == Move.FIRE || this.move == Move.POISON;
        if (spell && this.elapsed <= this.move.impact - 14) this.aim = GoblinFaction.predictPosition(target, 4.0);
        if (spell) this.telegraph(target);
        if (this.mob.level() instanceof ServerLevel level) {
            if (this.move == Move.HEAL && this.validPatient(target) && this.elapsed % 8 == 0) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY() + 1.0, target.getZ(), 3, 0.3, 0.4, 0.3, 0.0);
            }
            if (this.move == Move.FUSE) level.sendParticles(ParticleTypes.SMOKE, this.mob.getX(), this.mob.getY() + 0.6, this.mob.getZ(), 2, 0.15, 0.2, 0.15, 0.02);
        }
        if (this.elapsed == this.move.impact) {
            switch (this.move) {
                case BONK, MELEE -> this.melee(target);
                case ARROW, BOMB -> this.shoot(target);
                case SUMMON -> this.summon(target);
                case FIRE, POISON -> this.cast(target);
                case HEAL -> this.heal(target);
                case FUSE -> Goblins.grobotBoom(this.mob);
                default -> { }
            }
        }
        if (this.elapsed >= this.move.duration) this.endAction(false);
    }

    private void endAction(boolean interrupted) {
        if (this.move.action != Creature.Action.NONE && this.mob.action() == this.move.action) this.mob.setAction(Creature.Action.NONE);
        if (this.move == Move.HEAL && this.actionTarget instanceof Creature creature && this.mob.getUUID().equals(creature.goblinState().healer)) {
            creature.goblinState().healer = null;
            creature.goblinState().healReservedUntil = 0L;
        }
        if (this.move != Move.NONE) this.nextAttack = this.time() + (this.move == Move.BLOCK ? 0 : 8 + this.mob.getRandom().nextInt(9));
        this.move = Move.NONE;
        this.actionTarget = null;
        this.state().acting = false;
        this.state().elapsed = 0;
        this.nextPath = 0L;
    }

    private void melee(LivingEntity target) {
        this.mob.swingForAttack(InteractionHand.MAIN_HAND);
        if (this.role != Role.LIGHT) this.sound("warrior_attack", 1.0F);
        if (this.mob.hasLineOfSight(target) && this.inMeleeRange(target) && this.facing(target.position(), 0.3) && this.mob.level() instanceof ServerLevel level) {
            this.mob.doHurtTarget(level, target);
        } else {
            this.mob.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.45F, 1.1F);
        }
    }

    private void shoot(LivingEntity target) {
        if (!(this.mob.level() instanceof ServerLevel level) || !this.mob.hasLineOfSight(target) || !this.facing(target.position(), 0.35)) return;
        float speed = this.move == Move.BOMB ? 1.3F : 2.2F;
        Vec3 destination = GoblinFaction.predictPosition(target, Math.min(10.0F, this.mob.distanceTo(target) / speed));
        Projectile projectile;
        if (this.move == Move.ARROW) {
            // o arco com Impacto I, a flecha de dano 2 que não se recolhe
            ItemStack bow = new ItemStack(Items.BOW);
            bow.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PUNCH), 1);
            Arrow arrow = new GoblinArrow(level, this.mob.getX(), this.mob.getEyeY() - 0.1, this.mob.getZ(), new ItemStack(Items.ARROW), bow);
            arrow.setBaseDamage(2.0);
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            projectile = arrow;
        } else {
            BeastBall.Type type;
            if (!target.hasEffect(MobEffects.POISON) && target.canBeAffected(new MobEffectInstance(MobEffects.POISON, 80)) && this.mob.getRandom().nextInt(3) == 0) {
                type = BeastBall.Type.GAS_BOMB;
            } else if (!target.isOnFire() && !target.fireImmune() && !target.hasEffect(MobEffects.FIRE_RESISTANCE) && this.mob.getRandom().nextBoolean()) {
                type = BeastBall.Type.FIRE_BOMB;
            } else {
                type = BeastBall.Type.BOMB;
            }
            BeastBall bomb = new BeastBall(level, this.mob, type);
            bomb.setSilent(true);
            bomb.setPos(this.mob.getX(), this.mob.getEyeY() - 0.15, this.mob.getZ());
            projectile = bomb;
        }
        projectile.setOwner(this.mob);
        GoblinFaction.shootAt(projectile, destination, speed);
        boolean clear = this.clearTrajectory(projectile, destination, target);
        if (!clear && this.move == Move.BOMB) {
            // por cima do obstáculo, mais alto e mais devagar
            destination = GoblinFaction.predictPosition(target, this.mob.distanceTo(target) / 2.0);
            GoblinFaction.shootAt(projectile, destination, 2.0F);
            clear = this.clearTrajectory(projectile, destination, target);
        }
        if (!clear) {
            if (++this.failedShots >= 4) this.abandon(target);
            this.repositionUntil = this.time() + 24L;
            this.clockwise = !this.clockwise;
            this.nextPath = 0L;
            return;
        }
        this.failedShots = 0;
        level.addFreshEntity(projectile);
        this.mob.playSound(this.move == Move.ARROW ? SoundEvents.ARROW_SHOOT : SoundEvents.SNOWBALL_THROW, 0.8F, 0.9F + this.mob.getRandom().nextFloat() * 0.2F);
    }

    /** Simula o voo por até 70 ticks: chega ao alvo sem bater em bloco nem passar por um aliado? */
    private boolean clearTrajectory(Projectile projectile, Vec3 destination, LivingEntity aimed) {
        List<LivingEntity> allies = this.mob.level().getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(36.0, 20.0, 36.0),
                ally -> ally != this.mob && ally != aimed && !GoblinFaction.canHarm(this.mob, ally));
        AABB target = aimed.getBoundingBox().move(destination.subtract(aimed.getBoundingBox().getCenter())).inflate(0.4);
        Vec3 position = projectile.position();
        Vec3 velocity = projectile.getDeltaMovement();
        if (target.contains(position)) return true;
        for (int tick = 0; tick < 70; tick++) {
            Vec3 next = position.add(velocity);
            BlockHitResult block = this.mob.level().clip(new ClipContext(position, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob));
            Vec3 end = block.getType() == HitResult.Type.MISS ? next : block.getLocation();
            for (LivingEntity ally : allies) {
                AABB bounds = ally.getBoundingBox().inflate(0.3);
                if (bounds.contains(position) || bounds.clip(position, end).isPresent()) return false;
            }
            if (target.clip(position, end).isPresent()) return true;
            if (block.getType() != HitResult.Type.MISS) return false;
            position = next;
            velocity = velocity.scale(0.99).add(0.0, -0.05, 0.0);
        }
        return false;
    }

    /** O grobô nasce a 2 blocos, de frente para o alvo ou nos lados, em chão firme; sem lugar, tenta de novo em 2 s. */
    private void summon(LivingEntity target) {
        if (!(this.mob.level() instanceof ServerLevel level) || this.summonedRobots() >= 2) return;
        Vec3 forward = target.position().subtract(this.mob.position()).multiply(1.0, 0.0, 1.0).normalize();
        for (double angle : new double[]{0.0, 0.8, -0.8, 1.6, -1.6}) {
            Vec3 offset = forward.yRot((float) angle).scale(2.0);
            BlockPos pos = BlockPos.containing(this.mob.position().add(offset));
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                Creature robot = Kind.byId("grobot").type().spawn(level, pos, EntitySpawnReason.MOB_SUMMONED);
                if (robot != null) {
                    robot.goblinState().engineer = this.mob.getUUID();
                    robot.setTarget(target);
                    robot.setYRot(this.mob.getYRot());
                    robot.setYBodyRot(this.mob.getYRot());
                    level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.01);
                }
                return;
            }
        }
        this.nextSummon = this.time() + 40L;
    }

    private int summonedRobots() {
        return this.mob.level().getEntitiesOfClass(Creature.class, this.mob.getBoundingBox().inflate(32.0),
                robot -> robot.isAlive() && robot.kind().goblin == Kind.Goblin.GROBOT && !robot.isTame() && this.mob.getUUID().equals(robot.goblinState().engineer)).size();
    }

    /** O anel de chamas ou de bruxaria onde o feitiço vai cair, a cada 4 ticks depois do 12. */
    private void telegraph(LivingEntity target) {
        if (!(this.mob.level() instanceof ServerLevel level) || this.elapsed < 12 || this.elapsed >= this.move.impact || this.elapsed % 4 != 0) return;
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6.0;
            level.sendParticles(this.move == Move.FIRE ? ParticleTypes.FLAME : ParticleTypes.WITCH, this.aim.x + Math.cos(angle) * 2.2,
                    this.aim.y - target.getBbHeight() * 0.5 + 0.15, this.aim.z + Math.sin(angle) * 2.2, 1, 0.0, 0.05, 0.0, 0.0);
        }
    }

    /**
     * O feitiço sai dos olhos até o ponto marcado; se nada tapa, fere quem não é goblin num raio de 2,2: o fogo dá 4 de
     * magia e 3 segundos em chamas (menos em quem é imune a fogo), o veneno dá Veneno por 4 s e Lentidão por 2 s.
     */
    private void cast(LivingEntity aimed) {
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        boolean fire = this.move == Move.FIRE;
        Vec3 eye = this.mob.getEyePosition();
        BlockHitResult obstruction = level.clip(new ClipContext(eye, this.aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob));
        Vec3 end = obstruction.getType() == HitResult.Type.MISS ? this.aim : obstruction.getLocation();
        for (int i = 0; i <= 24; i++) {
            Vec3 point = eye.lerp(end, i / 24.0);
            level.sendParticles(fire ? ParticleTypes.FLAME : ParticleTypes.WITCH, point.x, point.y, point.z, 2, 0.08, 0.08, 0.08, 0.01);
        }
        if (obstruction.getType() != HitResult.Type.MISS) return;
        this.sound(fire ? "shaman_fire_spell" : "shaman_poison", 1.0F);
        level.sendParticles(fire ? ParticleTypes.FLAME : ParticleTypes.WITCH, this.aim.x, this.aim.y, this.aim.z, 28, 1.2, 0.6, 1.2, 0.04);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(this.aim, 4.4, 4.0, 4.4), enemy -> GoblinFaction.isEnemy(this.mob, enemy))) {
            if (target.getBoundingBox().getCenter().subtract(this.aim).horizontalDistanceSqr() > 2.2 * 2.2 || !this.mob.hasLineOfSight(target)) continue;
            if (fire) {
                if (!target.fireImmune() && !target.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                    target.hurtServer(level, this.mob.damageSources().indirectMagic(this.mob, this.mob), 4.0F);
                    target.igniteForSeconds(3.0F);
                }
            } else {
                target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), this.mob);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), this.mob);
            }
        }
    }

    /** Cura 8 no ferido (a até 10 blocos e à vista) e 4 nos dois goblins mais feridos a até 3 blocos dele. */
    private void heal(LivingEntity target) {
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        if (this.mob.distanceToSqr(target) > 100.0 || !this.mob.hasLineOfSight(target)) {
            this.nextHeal = this.time() + 40L;
            return;
        }
        target.heal(8.0F);
        healParticles(level, target);
        level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3.0),
                        ally -> ally != target && GoblinFaction.isGoblin(ally) && ally.isAlive() && ally.getHealth() < ally.getMaxHealth() && this.mob.hasLineOfSight(ally))
                .stream()
                .sorted(Comparator.comparingDouble(ally -> ally.getHealth() / ally.getMaxHealth()))
                .limit(2L)
                .forEach(ally -> {
                    ally.heal(4.0F);
                    healParticles(level, ally);
                });
    }

    private static void healParticles(ServerLevel level, LivingEntity target) {
        level.sendParticles(ParticleTypes.HEART, target.getX(), target.getEyeY(), target.getZ(), 5, 0.35, 0.3, 0.35, 0.0);
    }

    /** O goblin mais ferido (faltando 4 ou mais) a até 12 blocos e à vista, sem outro xamã cuidando; ele mesmo abaixo de 35%. */
    private @Nullable LivingEntity findPatient() {
        if (this.time() < this.nextHeal) return null;
        if (this.mob.getHealth() < this.mob.getMaxHealth() * 0.35) return this.mob;
        if (this.time() < this.nextPatientCheck && this.validPatient(this.patient)) return this.patient;
        this.nextPatientCheck = this.time() + 10L;
        this.patient = this.mob.level().getEntitiesOfClass(LivingEntity.class, this.mob.getBoundingBox().inflate(12.0), ally -> {
                    boolean reserved = ally instanceof Creature creature && creature.goblinState().healReservedUntil > this.time() && creature.goblinState().healer != null
                            && !this.mob.getUUID().equals(creature.goblinState().healer);
                    return GoblinFaction.isGoblin(ally) && ally.isAlive() && ally.getMaxHealth() - ally.getHealth() >= 4.0F && !reserved
                            && (ally == this.mob || this.mob.hasLineOfSight(ally));
                })
                .stream()
                .min(Comparator.comparingDouble(ally -> ally.getHealth() / ally.getMaxHealth()))
                .orElse(null);
        return this.patient;
    }

    private boolean validPatient(@Nullable LivingEntity ally) {
        return ally != null && ally.isAlive() && ally.level() == this.mob.level() && GoblinFaction.isGoblin(ally);
    }

    private boolean validEnemy(@Nullable LivingEntity target) {
        return target != null && target.level() == this.mob.level() && (this.role == Role.ROBOT ? this.robotEnemy(target) : GoblinFaction.canTarget(this.mob, target));
    }

    /**
     * O grobô sem dono vai em quem os goblins miram; o domado vai em goblins, monstros e em quem feriu o dono ou foi
     * ferido por ele, nunca em jogador nem em bicho domado.
     */
    private boolean robotEnemy(LivingEntity target) {
        if (!target.isAlive() || target.isSpectator() || target == this.mob) return false;
        Goblins.State state = this.state();
        if (state.ignoreUntil > this.time() && state.ignored != null && target.getUUID().equals(state.ignored)) return false;
        if (!this.mob.isTame()) return GoblinFaction.isEnemy(this.mob, target);
        LivingEntity owner = this.mob.getOwner();
        if (target instanceof Player || target instanceof TamableAnimal pet && pet.isTame() || target instanceof Creature creature && creature.isTame()
                || owner != null && owner.isAlliedTo(target)) {
            return false;
        }
        return GoblinFaction.isGoblin(target) || target instanceof Enemy || owner != null && (target == owner.getLastHurtByMob() || target == owner.getLastHurtMob());
    }

    /**
     * Ergue o escudo quando o alvo puxa um arco a até 12 blocos, quando vem um projétil dele, ou com 45% de chance
     * quando ele está a até 4 blocos e acabou de golpear (ou o goblin tem menos de 40% de vida).
     */
    private boolean shouldBlock(LivingEntity target, boolean visible) {
        if (!visible || this.time() < this.nextBlock || this.time() < this.state().shieldDisabledUntil) return false;
        double distance = this.mob.distanceToSqr(target);
        if (distance <= 144.0 && target.isUsingItem() && target.getUseItem().getItem() instanceof ProjectileWeaponItem) return true;
        if (this.mob.tickCount % 4 == 0 && !this.mob.level().getEntitiesOfClass(Projectile.class, this.mob.getBoundingBox().inflate(12.0), projectile -> {
            if (!(projectile.getOwner() instanceof LivingEntity attacker) || !GoblinFaction.canTarget(this.mob, attacker)) return false;
            Vec3 velocity = projectile.getDeltaMovement();
            Vec3 offset = this.mob.getBoundingBox().getCenter().subtract(projectile.position());
            double ticks = offset.dot(velocity) / Math.max(0.001, velocity.lengthSqr());
            return ticks >= 2.0 && ticks <= 12.0 && offset.subtract(velocity.scale(ticks)).lengthSqr() < 2.25 && this.facing(projectile.position(), 0.2);
        }).isEmpty()) {
            return true;
        }
        return distance <= 16.0 && this.mob.tickCount % 12 == 0 && (target.getSwingAnimation(1.0F) > 0.0F || this.mob.getHealth() < this.mob.getMaxHealth() * 0.4)
                && this.mob.getRandom().nextFloat() < 0.45F;
    }

    private void move(LivingEntity target, boolean visible) {
        if (this.role == Role.ROBOT && visible && !this.inMeleeRange(target)) this.mob.closeIn(target, 1.0);
        if (this.time() < this.nextPath) return;
        this.nextPath = this.time() + 10L + this.mob.getRandom().nextInt(7);
        if (this.mob.distanceToSqr(this.lastProgress) < 0.04) this.stalled += 15;
        else this.stalled = 0;
        this.lastProgress = this.mob.position();
        boolean melee = this.role == Role.LIGHT || this.role == Role.BRAWLER || this.role == Role.GUARD || this.role == Role.ROBOT;
        if (melee && visible && this.inMeleeRange(target)) {
            this.stalled = 0;
            this.mob.getNavigation().stop();
            return;
        }
        double minimum = this.role == Role.ARCHER ? 6.0 : this.role == Role.BOMBER || this.role == Role.SUMMONER ? 7.0 : 4.0;
        double maximum = this.role == Role.SHAMAN ? 9.0 : 17.0;
        double distance = this.mob.distanceToSqr(target);
        if (!melee && distance < minimum * minimum && visible) {
            Vec3 retreat = DefaultRandomPos.getPosAway(this.mob, 8, 3, target.position());
            if (retreat != null && this.mob.getNavigation().moveTo(retreat.x, retreat.y, retreat.z, 1.15)) return;
        }
        if (this.stalled > 120 && !this.inMeleeRange(target)) {
            this.abandon(target);
            return;
        }
        boolean chase = (!visible || (!target.isBlocking() || !melee) && (melee || distance > maximum * maximum)) && this.stalled < 30 && this.time() >= this.repositionUntil;
        if (chase || !this.flank(target)) {
            this.mob.getNavigation().moveTo(target, this.role == Role.BRAWLER ? 1.15 : this.role == Role.LIGHT ? 1.1 : 1.0);
        }
    }

    /** Dá a volta no alvo: a 2,2 blocos quem luta de perto, a 6 a 12 quem atira; troca de lado se não dá. */
    private boolean flank(LivingEntity target) {
        Vec3 away = this.mob.position().subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize();
        double radius = this.role != Role.GUARD && this.role != Role.BRAWLER && this.role != Role.LIGHT ? Math.max(6.0F, Math.min(12.0F, this.mob.distanceTo(target))) : 2.2;
        for (int side : new int[]{this.clockwise ? 1 : -1, this.clockwise ? -1 : 1}) {
            Vec3 point = target.position().add(away.yRot(side * 0.65F).scale(radius));
            Vec3 destination = DefaultRandomPos.getPosTowards(this.mob, 6, 3, point, Math.PI / 4);
            if (destination != null && this.mob.level().getFluidState(BlockPos.containing(destination)).isEmpty()
                    && this.mob.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.0)) {
                return true;
            }
        }
        this.clockwise = !this.clockwise;
        return false;
    }

    /** O alcance mede da posição até a borda do alvo: 1,2 nos gobs e no grobô, 1,8 no ferreiro, 3 no líder, 2,2 nos outros. */
    private boolean inMeleeRange(LivingEntity target) {
        double reach = this.role == Role.ROBOT || this.role == Role.LIGHT ? 1.2
                : this.mob.kind().goblin == Kind.Goblin.LEADER ? 3.0 : this.role == Role.BRAWLER ? 1.8 : 2.2;
        AABB bounds = target.getBoundingBox();
        double dx = this.mob.getX() - Math.clamp(this.mob.getX(), bounds.minX, bounds.maxX);
        double dz = this.mob.getZ() - Math.clamp(this.mob.getZ(), bounds.minZ, bounds.maxZ);
        return dx * dx + dz * dz <= reach * reach && this.mob.getBoundingBox().maxY + 0.5 >= bounds.minY && this.mob.getBoundingBox().minY - 0.5 <= bounds.maxY;
    }

    private void face(Vec3 point, float speed) {
        this.mob.getLookControl().setLookAt(point.x, point.y, point.z, speed, speed);
        Vec3 direction = point.subtract(this.mob.getEyePosition());
        float yaw = (float) (Mth.atan2(direction.z, direction.x) * 180.0F / (float) Math.PI) - 90.0F;
        this.mob.setYRot(Nudge.degrees(this.mob.getYRot(), yaw, speed));
        this.mob.yBodyRot = this.mob.getYRot();
    }

    private boolean facing(Vec3 point, double minimumDot) {
        Vec3 offset = point.subtract(this.mob.position()).multiply(1.0, 0.0, 1.0).normalize();
        return this.mob.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().dot(offset) >= minimumDot;
    }

    private boolean tooFarFromHome() {
        Goblins.State state = this.state();
        if (!state.hasHome || this.role == Role.ROBOT) return false;
        double x = this.mob.getX() - state.homeX;
        double z = this.mob.getZ() - state.homeZ;
        return x * x + z * z > 6400.0;
    }

    private void abandon(LivingEntity target) {
        this.state().ignored = target.getUUID();
        this.state().ignoreUntil = this.time() + 100L;
        this.mob.setTarget(null);
        this.mob.getNavigation().stop();
    }

    private void resetState() {
        this.state().acting = false;
        this.state().onBattle = false;
        this.state().interrupt = false;
    }

    private void sound(String name, float pitch) {
        net.minecraft.sounds.SoundEvent event = net.mysticalcreatures.MysticalCreatures.sound("goblins." + name);
        if (event != null) this.mob.level().playSound(null, this.mob.blockPosition(), event, SoundSource.HOSTILE, 0.9F, pitch);
    }

    private long time() {
        return this.mob.level().getGameTime();
    }

    /** A flecha dos goblins atravessa goblins e disfarçados, como no original. */
    static final class GoblinArrow extends Arrow {
        GoblinArrow(net.minecraft.world.level.Level level, double x, double y, double z, ItemStack pickup, ItemStack weapon) {
            super(level, x, y, z, pickup, weapon);
        }

        @Override
        protected boolean canHitEntity(net.minecraft.world.entity.Entity target) {
            return super.canHitEntity(target) && GoblinFaction.canHarm(this, target);
        }
    }
}
