package net.mysticalcreatures.entity;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.GoblinCampBlocks;
import org.jspecify.annotations.Nullable;

/**
 * Os goblins da taverna e da caravana (Goblins Tyranny, fatia 12): o droblin, o bardo, o taverneiro, o mercador e os
 * gobs bêbados. As lojas do taverneiro e do mercador estão em {@link GoblinTrader}; aqui ficam as metas, o tick, o
 * dano, os sons e a morte. Os números são os do original.
 */
final class Tavern {
    /**
     * A música do bardo: no original era uma faixa de outro autor, que não veio; no lugar, uma melodia de violão de
     * bloco musical (tons de 0 a 24, -1 é pausa), uma nota a cada 4 ticks e 2 s de pausa antes de repetir.
     */
    private static final int[] MELODY = {12, 15, 19, 15, 17, 15, 12, -1, 10, 12, 14, 12, 10, 7, 10, -1,
            12, 15, 19, 22, 19, 17, 15, -1, 14, 12, 10, 12, 7, -1, 12, -1};
    private static final int NOTE_TICKS = 4;
    private static final int MELODY_REST = 40;

    private Tavern() {}

    static boolean handles(Kind.Goblin goblin) {
        return switch (goblin) {
            case DROBLIN, BARD, BARTENDER, MERCHANT, DRUNK -> true;
            default -> false;
        };
    }

    // ---------------------------------------------------------------- metas

    static void registerGoals(Creature mob, Kind.Goblin goblin, GoalSelector goals, GoalSelector targets) {
        switch (goblin) {
            case DROBLIN -> {
                goals.addGoal(0, new Medic(mob));
                goals.addGoal(1, new PetGoals.Follow(mob, 1.0, 8.0F, 5.0F));
                goals.addGoal(2, new WaterAvoidingRandomFlyingGoal(mob, 0.8));
                goals.addGoal(3, new RandomLookAroundGoal(mob));
                goals.addGoal(4, new FloatGoal(mob));
            }
            case BARD -> {
                goals.addGoal(1, new GoblinFaction.Look(mob, Player.class, 10.0F));
                goals.addGoal(2, new LookAtPlayerGoal(mob, LivingEntity.class, 4.0F));
                goals.addGoal(3, new FloatGoal(mob));
            }
            case BARTENDER -> {
                goals.addGoal(1, new GoblinFaction.Look(mob, Player.class, 12.0F));
                goals.addGoal(2, new FloatGoal(mob));
            }
            case MERCHANT -> {
                goals.addGoal(1, new GoblinFaction.Look(mob, Player.class, 10.0F));
                goals.addGoal(2, new FloatGoal(mob));
            }
            case DRUNK -> {
                // dormindo, só acorda apanhando; acordado só luta com quem o feriu (ou com o alvo do acampamento)
                goals.addGoal(0, Goblins.when(new GoblinCombat(mob, GoblinCombat.Role.LIGHT), () -> !mob.isShiftKeyDown()));
                targets.addGoal(2, new HurtByTargetGoal(mob));
                goals.addGoal(3, new FloatGoal(mob));
            }
            default -> { }
        }
    }

    // ---------------------------------------------------------------- tick

    static void tick(Creature mob, ServerLevel level, Goblins.State state) {
        // as animações de um golpe só voltam ao normal no fim
        if (state.actionUntil > 0 && mob.tickCount >= state.actionUntil) {
            state.actionUntil = 0;
            Creature.Action action = mob.action();
            if (action == Creature.Action.SHOCKWAVE || action == Creature.Action.HELLO || action == Creature.Action.FLINCH
                    || action == Creature.Action.DRINK || action == Creature.Action.SHOOT) {
                mob.setAction(Creature.Action.NONE);
            }
        }
        switch (mob.kind().goblin) {
            case BARD -> tickBard(mob, level, state);
            case BARTENDER -> tickBartender(mob, level, state);
            case DRUNK -> tickDrunk(mob, level, state);
            default -> { }
        }
    }

    private static void play(Creature mob, Creature.Action action, int ticks) {
        mob.setAction(action);
        mob.goblinState().actionUntil = mob.tickCount + ticks;
    }

    /**
     * O bardo. A onda: com um inimigo a até 3 blocos e à vista (e fora da recarga de 3 s), grita, para a música, 6
     * ticks depois começa a animação e, 16 ticks depois do grito, solta um anel de nuvens e notas que empurra os
     * inimigos a até 4 blocos (e 2 de altura) para longe, sem dano; a música volta 26 ticks depois do grito. A aura:
     * a cada 10 ticks, se há inimigo à vista a até 8 blocos, os goblins a até 8 que ele vê (menos bardo e taverneiro)
     * ganham Resistência II e Força II por 1 s.
     */
    private static void tickBard(Creature mob, ServerLevel level, Goblins.State state) {
        int now = mob.tickCount;
        if (state.waveAt == now) shockwave(mob, level);
        if (state.shockAt == now) play(mob, Creature.Action.SHOCKWAVE, 20);
        if (state.cooldown > 0) {
            state.cooldown--;
        } else if (!level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(3.0),
                target -> GoblinFaction.isEnemy(mob, target) && mob.hasLineOfSight(target) && mob.distanceToSqr(target) <= 9.0).isEmpty()) {
            state.cooldown = 60;
            state.musicPausedUntil = now + 26;
            state.shockAt = now + 6;
            state.waveAt = now + 16;
            SoundEvent shout = MysticalCreatures.sound(mob.kind(), "hurt");
            if (shout != null) level.playSound(null, mob.blockPosition(), shout, SoundSource.HOSTILE, 1.0F, 1.0F);
        }
        AABB aura = AABB.ofSize(mob.position(), 16.0, 16.0, 16.0);
        if (now % 10 == 0 && !level.getEntitiesOfClass(LivingEntity.class, aura, target -> GoblinFaction.isEnemy(mob, target) && mob.hasLineOfSight(target)).isEmpty()) {
            for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, aura, ally -> ally.is(GoblinFaction.GOBLINS) && mob.hasLineOfSight(ally)
                    && !(ally instanceof Creature creature && (creature.kind().goblin == Kind.Goblin.BARD || creature.kind().goblin == Kind.Goblin.BARTENDER)))) {
                ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20, 1, false, true));
                ally.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20, 1, false, true));
            }
        }
        if (now >= state.musicPausedUntil) melody(mob, level, state);
    }

    private static void shockwave(Creature mob, ServerLevel level) {
        if (!mob.isAlive()) return;
        for (int i = 0; i < 32; i++) {
            double angle = i * Math.PI * 2.0 / 32.0;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            level.sendParticles(ParticleTypes.CLOUD, mob.getX() + dx * 0.6, mob.getY() + 0.25, mob.getZ() + dz * 0.6, 0, dx * 0.25, 0.015, dz * 0.25, 1.0);
        }
        level.sendParticles(ParticleTypes.NOTE, mob.getX(), mob.getY() + 1.0, mob.getZ(), 12, 1.2, 0.3, 1.2, 0.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(4.0, 2.0, 4.0),
                target -> target != mob && GoblinFaction.isEnemy(mob, target) && mob.hasLineOfSight(target))) {
            Vec3 offset = target.position().subtract(mob.position());
            if (offset.horizontalDistanceSqr() > 16.0 || Math.abs(offset.y) > 2.0) continue;
            double resistance = Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (resistance == 0.0) continue;
            Vec3 direction = new Vec3(offset.x, 0.0, offset.z);
            if (direction.lengthSqr() < 1.0E-6) direction = Vec3.directionFromRotation(0.0F, mob.getYRot());
            Vec3 push = direction.normalize().scale(1.1 * resistance);
            target.setDeltaMovement(push.x, Math.max(target.getDeltaMovement().y, 0.3 * resistance), push.z);
            target.needsSync = true;
        }
    }

    /** Toca a próxima nota se algum jogador estiver a até 24 blocos para ouvir. */
    private static void melody(Creature mob, ServerLevel level, Goblins.State state) {
        if (mob.tickCount % NOTE_TICKS != 0 || level.getNearestPlayer(mob, 24.0) == null) return;
        int step = state.note++;
        int length = MELODY.length + MELODY_REST / NOTE_TICKS;
        if (state.note >= length) state.note = 0;
        if (step >= MELODY.length || MELODY[step] < 0) return;
        int tone = MELODY[step];
        float pitch = (float) Math.pow(2.0, (tone - 12) / 12.0);
        level.playSound(null, mob.getX(), mob.getY() + 1.0, mob.getZ(), SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.RECORDS, 0.8F, pitch);
        level.sendParticles(ParticleTypes.NOTE, mob.getX(), mob.getY() + 1.6, mob.getZ(), 0, tone / 24.0, 0.0, 0.0, 1.0);
    }

    /** O taverneiro acena quando um jogador chega a até 9 blocos (uma vez por chegada). */
    private static void tickBartender(Creature mob, ServerLevel level, Goblins.State state) {
        if (!level.getEntitiesOfClass(Player.class, AABB.ofSize(mob.position(), 18.0, 18.0, 18.0), player -> !player.isSpectator()).isEmpty()) {
            if (state.hello < 3) state.hello++;
            if (state.hello == 1) play(mob, Creature.Action.HELLO, 40);
        } else {
            state.hello = 0;
        }
    }

    /**
     * Os gobs bêbados: correm com alvo; dormindo não fazem nada; sem alvo voltam para onde nasceram e, de vez em quando
     * (1 em 2000 por tick), bebem: param 2 s e ganham Resistência II por 10 s e Regeneração por 5 s.
     */
    private static void tickDrunk(Creature mob, ServerLevel level, Goblins.State state) {
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        double wanted = mob.getTarget() != null ? 0.3 : 0.2;
        if (speed != null && speed.getBaseValue() != wanted) speed.setBaseValue(wanted);
        state.sitting = mob.isShiftKeyDown();
        if (state.sitting) {
            mob.getNavigation().stop();
            return;
        }
        if (mob.getTarget() != null || state.acting) return;
        if (state.hasHome && mob.distanceToSqr(state.homeX, state.homeY, state.homeZ) > 2.25 && (mob.getNavigation().isDone() || mob.tickCount % 20 == 0)) {
            mob.getNavigation().moveTo(state.homeX, state.homeY, state.homeZ, 1.0);
        }
        if (mob.action() != Creature.Action.DRINK && mob.getRandom().nextDouble() < 5.0E-4) {
            play(mob, Creature.Action.DRINK, 40);
            level.playSound(null, mob.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.NEUTRAL, 0.4F, 0.5F);
            mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 99, true, false));
            mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 1, false, true));
            mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, false, true));
        }
    }

    // ---------------------------------------------------------------- dano, sons, nascimento e morte

    /** O mercador e os bêbados não levam poção nem nuvem; o bêbado ferido acorda e chama os outros. */
    static boolean beforeHurt(Creature mob, ServerLevel level, net.minecraft.world.damagesource.DamageSource source) {
        Kind.Goblin goblin = mob.kind().goblin;
        Entity direct = source.getDirectEntity();
        if ((goblin == Kind.Goblin.MERCHANT || goblin == Kind.Goblin.DRUNK) && (direct instanceof AbstractThrownPotion || direct instanceof AreaEffectCloud)) {
            return false;
        }
        if (goblin == Kind.Goblin.DRUNK && source.getEntity() instanceof LivingEntity attacker) drunkAlarm(mob, level, attacker);
        return true;
    }

    /** Depois de o dano passar: o taverneiro se encolhe. */
    static void afterHurt(Creature mob) {
        if (mob.kind().goblin == Kind.Goblin.BARTENDER) play(mob, Creature.Action.FLINCH, 10);
    }

    /** Quem fere um bêbado vira alvo dos bêbados a até 16 blocos (menos no pacífico e no criativo); o ferido acorda. */
    private static void drunkAlarm(Creature mob, ServerLevel level, LivingEntity attacker) {
        if (GoblinFaction.validTarget(attacker) && level.getDifficulty() != Difficulty.PEACEFUL) {
            for (Creature drunk : level.getEntitiesOfClass(Creature.class, mob.getBoundingBox().inflate(16.0),
                    other -> other.kind().goblin == Kind.Goblin.DRUNK && other.isAlive())) {
                drunk.setTarget(attacker);
            }
        }
        if (mob.isShiftKeyDown()) {
            mob.setShiftKeyDown(false);
            mob.goblinState().sitting = false;
        }
    }

    static @Nullable SoundEvent ambient(Creature mob) {
        return switch (mob.kind().goblin) {
            case MERCHANT -> mob.getRandom().nextInt(3) != 0 ? null : MysticalCreatures.sound(mob.kind(), "ambient");
            case DROBLIN, BARD -> null;
            default -> MysticalCreatures.sound(mob.kind(), "ambient");
        };
    }

    /** 1 em 5 dos bêbados já nasce dormindo. */
    static void finalizeSpawn(Creature mob) {
        if (mob.kind().goblin == Kind.Goblin.DRUNK && mob.getRandom().nextFloat() < 0.2F) {
            mob.setShiftKeyDown(true);
            mob.goblinState().sitting = true;
        }
    }

    /**
     * O fim da morte do mercador (25 ticks): vira o cogumelo-trampolim onde estava, com o som de sumir; se o lugar
     * estiver ocupado, solta o cogumelo como item.
     */
    static void vanish(Creature mob, ServerLevel level) {
        if (mob.kind().goblin != Kind.Goblin.MERCHANT) {
            level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY(), mob.getZ(), 10, 0.5, 0.5, 0.5, 0.01);
            return;
        }
        BlockPos pos = mob.blockPosition();
        if (level.isEmptyBlock(pos)) {
            level.setBlockAndUpdate(pos, GoblinCampBlocks.MUSHROOM_PAD.defaultBlockState());
            SoundEvent sound = MysticalCreatures.sound(mob.kind(), "vanish");
            if (sound != null) level.playSound(null, pos, sound, SoundSource.HOSTILE, 1.0F, 1.0F);
        } else {
            ItemEntity item = new ItemEntity(level, mob.getX(), mob.getY(), mob.getZ(), new ItemStack(GoblinCampBlocks.MUSHROOM_PAD));
            item.setPickUpDelay(10);
            level.addFreshEntity(item);
        }
    }

    // ---------------------------------------------------------------- o droblin médico

    /**
     * O droblin domado cuida do dono: com o dono vivo a até 32 blocos, abaixo de 75% da vida e sem Regeneração de pelo
     * menos 1 s, fica a 3 a 8 blocos dele (recua se chegar mais perto) e, com o dono à vista a até 12 blocos, atira a
     * bola de cura no 13º tick da animação de 20; depois espera 5 s desde o começo do tiro.
     */
    static final class Medic extends Goal {
        private final Creature mob;
        private int elapsed = -1;
        private long nextShot;
        private @Nullable LivingEntity patient;

        Medic(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private @Nullable LivingEntity woundedOwner() {
            if (!this.mob.isTame()) return null;
            LivingEntity owner = this.mob.getOwner();
            if (owner == null || !owner.isAlive() || owner.level() != this.mob.level() || this.mob.distanceToSqr(owner) > 1024.0) return null;
            MobEffectInstance regeneration = owner.getEffect(MobEffects.REGENERATION);
            return owner.getHealth() < owner.getMaxHealth() * 0.75F && (regeneration == null || regeneration.getDuration() < 20) ? owner : null;
        }

        @Override
        public boolean canUse() {
            this.patient = this.woundedOwner();
            return this.patient != null;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.elapsed >= 0) return this.patient != null && this.patient.isAlive();
            this.patient = this.woundedOwner();
            return this.patient != null;
        }

        @Override
        public void stop() {
            this.elapsed = -1;
            this.patient = null;
            this.mob.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity owner = this.patient;
            if (owner == null) return;
            this.mob.getLookControl().setLookAt(owner, 30.0F, 30.0F);
            double distance = this.mob.distanceTo(owner);
            if (distance < 3.0) {
                Vec3 away = this.mob.position().subtract(owner.position()).normalize().scale(4.0).add(this.mob.position());
                this.mob.getNavigation().moveTo(away.x, away.y + 1.0, away.z, 1.15);
            } else if (distance > 8.0) {
                this.mob.getNavigation().moveTo(owner, 1.0);
            } else {
                this.mob.getNavigation().stop();
            }
            long now = this.mob.level().getGameTime();
            if (this.elapsed >= 0) {
                this.elapsed++;
                if (this.elapsed == 13) this.shoot(owner);
                if (this.elapsed >= 20) this.elapsed = -1;
            } else if (now >= this.nextShot && distance <= 12.0 && this.mob.hasLineOfSight(owner)) {
                this.elapsed = 0;
                this.nextShot = now + 100L;
                play(this.mob, Creature.Action.SHOOT, 20);
            }
        }

        /** A bola sai a 2,6 blocos por tick, mirando onde o dono vai estar. */
        private void shoot(LivingEntity owner) {
            if (!(this.mob.level() instanceof ServerLevel level)) return;
            BeastBall ball = new BeastBall(level, this.mob, BeastBall.Type.HEALING);
            Vec3 from = ball.position();
            Vec3 aim = owner.getEyePosition().subtract(0.0, 0.3, 0.0);
            double time = aim.distanceTo(from) / 2.6;
            aim = aim.add(owner.getDeltaMovement().multiply(time, 0.0, time));
            Vec3 direction = aim.subtract(from);
            ball.shoot(direction.x, direction.y, direction.z, 2.6F, 0.0F);
            level.addFreshEntity(ball);
            level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.SHULKER_SHOOT, SoundSource.NEUTRAL, 0.8F, 1.0F);
        }
    }
}
