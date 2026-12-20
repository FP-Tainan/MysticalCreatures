package net.mysticalcreatures.entity;

import java.util.EnumSet;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.RareBeastItems;

/**
 * As feras raras do Luminous Beasts que entraram na fatia 12, presas à {@link Beast}: a fênix (voa, atira bolas de fogo
 * de longe e renasce filhote), a serpente do mar (nada, seca fora d'água e ruge quando está fraca) e os reis cogumelo
 * (cospem esporos quando feridos).
 */
final class RareBeasts {
    /** O rugido da serpente fica pronto 240 ticks depois do último, acerta aos 30 e acaba aos 50; o cuspe do rei, aos 10, 20 e 30. */
    private static final int ROAR_READY = 240, ROAR_HIT = 30, ROAR_TICKS = 50;
    private static final int SPIT_SHOT = 10, SPIT_SKIN = 20, SPIT_END = 30;

    private final Creature mob;
    private final Kind kind;
    private int actionLeft;
    /** Ticks fora d'água da serpente; a 20, ela leva 15 de dano e conta de novo. */
    private int dry;
    /** Ticks desde o último rugido; o próximo fica pronto em 240. */
    private int roarWait;
    /** Ticks do rugido em curso (0 = parado). */
    private int roarTicks;
    /** Ticks do cuspe em curso do rei cogumelo (0 = parado). */
    private int spitTicks;

    RareBeasts(Creature mob) {
        this.mob = mob;
        this.kind = mob.kind();
    }

    static boolean handles(Kind kind) {
        return kind.beast == Kind.Beast.PHOENIX || kind.beast == Kind.Beast.VIPER || kind.beast == Kind.Beast.MUSHLIN;
    }

    // ---------------------------------------------------------------- metas

    /** As metas da fênix e da serpente (os reis cogumelo usam as das outras feras). */
    static void registerGoals(Creature mob, Kind kind, GoalSelector goals, GoalSelector targets) {
        targets.addGoal(1, new HurtByTargetGoal(mob));
        targets.addGoal(2, new NearestAttackableTargetGoal<>(mob, Player.class, false, false));
        if (kind.beast == Kind.Beast.PHOENIX) {
            float range = kind.id.equals("wind_phoenix") ? 40.0F : 35.0F;
            int interval = kind.id.startsWith("baby") ? 80 : 90;
            goals.addGoal(1, new PhoenixShot(mob, 1.25, interval, range));
            goals.addGoal(2, new PhoenixFly(mob));
            goals.addGoal(3, new RandomLookAroundGoal(mob));
        } else {
            goals.addGoal(3, new BeastStrikeGoal(mob, kind));
            goals.addGoal(4, new RandomSwimmingGoal(mob, 1.0, 40));
        }
    }

    /**
     * O tiro da fênix: paira 4 blocos acima do alvo; perto demais (12) se afasta 8, longe ou sem visão se aproxima, e a
     * cada 2 s contorna o alvo num círculo de 12. Atira depois de 5 ticks vendo o alvo.
     */
    static final class PhoenixShot extends Goal {
        private final Creature mob;
        private final double speed;
        private final int interval;
        private final float rangeSqr;
        private int attackTime = -1;
        private int seeTime;

        PhoenixShot(Creature mob, double speed, int interval, float range) {
            this.mob = mob;
            this.speed = speed;
            this.interval = interval;
            this.rangeSqr = range * range;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.mob.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public void start() {
            this.attackTime = 0;
        }

        @Override
        public void stop() {
            this.seeTime = 0;
            this.attackTime = -1;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null) return;
            double distSqr = this.mob.distanceToSqr(target.getX(), target.getY(), target.getZ());
            boolean sees = this.mob.getSensing().hasLineOfSight(target);
            this.seeTime = sees ? this.seeTime + 1 : 0;
            this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            double hoverY = target.getY() + 4.0;
            if (distSqr < 144.0) {
                Vec3 away = this.mob.position().subtract(target.position()).normalize().scale(8.0);
                this.mob.getMoveControl().setWantedPosition(this.mob.getX() + away.x, hoverY, this.mob.getZ() + away.z, this.speed);
            } else if (distSqr > this.rangeSqr || !sees) {
                this.mob.getMoveControl().setWantedPosition(target.getX(), hoverY, target.getZ(), this.speed);
            } else if (this.mob.tickCount % 40 == 0) {
                double angle = this.mob.getRandom().nextDouble() * Math.PI * 2.0;
                this.mob.getMoveControl().setWantedPosition(target.getX() + Math.cos(angle) * 12.0, hoverY, target.getZ() + Math.sin(angle) * 12.0, this.speed * 0.8);
            }
            if (--this.attackTime <= 0 && this.seeTime >= 5 && this.mob.level() instanceof ServerLevel level) {
                RareBeasts rare = this.mob.beast() == null ? null : this.mob.beast().rare();
                if (rare != null) rare.shoot(level, target);
                this.attackTime = this.interval;
            }
        }
    }

    /** O voo da fênix sem alvo: de vez em quando, um ponto a até 16 blocos, de 5 a 13 acima do chão (6, se estiver alta). */
    static final class PhoenixFly extends Goal {
        private final Creature mob;
        private double x, y, z;

        PhoenixFly(Creature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.mob.getTarget() != null || !this.mob.getNavigation().isDone() || this.mob.getRandom().nextInt(20) != 0) return false;
            RandomSource random = this.mob.getRandom();
            this.x = this.mob.getX() + (random.nextDouble() * 2.0 - 1.0) * 16.0;
            this.z = this.mob.getZ() + (random.nextDouble() * 2.0 - 1.0) * 16.0;
            int ground = this.mob.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(this.x), Mth.floor(this.z));
            this.y = ground + 5.0 + random.nextDouble() * 8.0;
            if (this.mob.getY() > ground + 18.0) this.y = ground + 6.0;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.mob.getNavigation().isDone() && this.mob.getTarget() == null;
        }

        @Override
        public void start() {
            this.mob.getNavigation().moveTo(this.x, this.y, this.z, 1.0);
        }
    }

    // ---------------------------------------------------------------- tiro

    /** A bola da fênix, mirada como as flechas do original (acima do alvo, com erro), e a animação de 1 s. */
    void shoot(ServerLevel level, LivingEntity target) {
        if (this.kind.ball == null) return;
        BeastBall ball = new BeastBall(level, this.mob, this.kind.ball);
        double dx = target.getX() - this.mob.getX();
        double dy = target.getY() + target.getEyeHeight() - 1.1;
        double dz = target.getZ() - this.mob.getZ();
        ball.shoot(dx, dy - ball.getY() + Math.hypot(dx, dz) * 0.2, dz, 2.0F, 12.0F);
        level.addFreshEntity(ball);
        level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F,
                1.0F / (this.mob.getRandom().nextFloat() * 0.5F + 1.0F));
        this.startAction(Creature.Action.ATTACK, 20);
    }

    private void startAction(Creature.Action action, int ticks) {
        this.mob.setAction(action);
        this.actionLeft = ticks;
    }

    /**
     * Onde a bola das feras raras cai (no bloco, ou no ser vivo {@code hit}): as explosões da fênix, o vento que joga
     * longe e a infecção do cuspe. As explosões que o original fazia sempre quebrarem obedecem aqui ao mobGriefing.
     */
    static void ballLanded(ServerLevel level, BeastBall ball, Vec3 at, @Nullable LivingEntity hit, boolean blocking) {
        LivingEntity owner = ball.getOwner() instanceof LivingEntity living ? living : null;
        switch (ball.type()) {
            case PHOENIX_FIRE -> {
                if (hit == null) level.explode(ball, at.x, at.y, at.z, 2.5F, Level.ExplosionInteraction.NONE);
                else {
                    if (!blocking) hit.igniteForSeconds(5.0F);
                    level.explode(ball, at.x, at.y, at.z, 2.0F, Level.ExplosionInteraction.MOB);
                }
            }
            case BABY_FIRE -> {
                if (hit != null && !blocking) hit.igniteForSeconds(3.0F);
                level.explode(ball, at.x, at.y, at.z, 1.0F, Level.ExplosionInteraction.MOB);
            }
            case WIND, BABY_WIND -> {
                float power = ball.type() == BeastBall.Type.WIND ? 2.0F : 1.0F;
                boolean water = level.getFluidState(net.minecraft.core.BlockPos.containing(at)).is(FluidTags.WATER);
                level.explode(ball, at.x, at.y, at.z, hit == null && water ? 0.0F : power, Level.ExplosionInteraction.MOB);
                if (hit != null) {
                    // quem leva o vento sobe 0,3 além do empurrão da bola
                    hit.setDeltaMovement(hit.getDeltaMovement().x, 0.3, hit.getDeltaMovement().z);
                    hit.needsSync = true;
                } else {
                    // no original, o empurrão saía da inclinação de cada um (um erro); aqui joga para longe de onde caiu
                    for (Entity near : level.getEntities(ball, new AABB(at, at).inflate(5.0))) fling(near, at, 1.05);
                }
            }
            case CRIMSON_SPIT, WARPED_SPIT -> {
                boolean warped = ball.type() == BeastBall.Type.WARPED_SPIT;
                int color = warped ? 0x12A68C : 0x941717;
                Vec3 cloud = hit == null ? at.add(0.0, 1.0, 0.0) : at;
                level.sendParticles(new DustParticleOptions(color, 1.0F), cloud.x, cloud.y, cloud.z, 400, 1.5, 0.0, 1.5, 5.0);
                level.sendParticles(new DustParticleOptions(color, 1.0F), cloud.x, cloud.y, cloud.z, 200, 1.0, 1.0, 1.0, 2.0);
                level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, warped ? 0x12A68C : 0xFF0000), cloud.x, cloud.y, cloud.z, 200, 1.5, 0.0, 1.5, 5.0);
                SoundEvents.FUNGUS.placeSound().ifPresent(sound -> level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, 1.0F, 1.0F));
                int ticks = warped ? (hit == null ? 140 : 300) : 120;
                for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.5))) {
                    RareBeastItems.infect(near, warped ? RareBeastItems.WARPED_INFECTION : RareBeastItems.INFECTION, ticks, owner);
                }
                if (warped && hit != null && !RareBeastItems.immuneToInfection(hit)) hit.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, false, false), owner);
            }
            default -> { }
        }
    }

    /** Joga para longe do ponto, na horizontal, e 0,3 para cima. */
    private static void fling(Entity entity, Vec3 from, double strength) {
        Vec3 away = entity.position().subtract(from).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(strength);
        entity.setDeltaMovement(away.x, 0.3, away.z);
        entity.needsSync = true;
    }

    // ---------------------------------------------------------------- a cada tick

    void tick(ServerLevel level) {
        if (this.actionLeft > 0 && --this.actionLeft == 0) this.mob.setAction(Creature.Action.NONE);
        switch (this.kind.beast) {
            case VIPER -> this.tickViper(level);
            case MUSHLIN -> this.tickSpit(level);
            default -> { }
        }
    }

    /** A serpente seca fora d'água e, com metade da vida e um jogador a até 6 blocos, ruge. */
    private void tickViper(ServerLevel level) {
        if (!this.mob.isInWater() && ++this.dry >= 20) {
            this.dry = 0;
            this.mob.hurtServer(level, level.damageSources().dryOut(), 15.0F);
            if (!this.mob.isAlive()) return;
        }
        if (this.roarTicks > 0) {
            this.roarTicks++;
            level.sendParticles(ParticleTypes.BUBBLE, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 10, 1.0, 1.0, 1.0, 0.0);
            if (this.roarTicks == ROAR_HIT) this.roar(level);
            if (this.roarTicks >= ROAR_TICKS) this.roarTicks = 0;
            return;
        }
        if (this.roarWait < ROAR_READY) {
            this.roarWait++;
            return;
        }
        if (this.mob.getHealth() <= this.mob.getMaxHealth() / 2.0F
                && !level.getEntitiesOfClass(Player.class, AABB.ofSize(this.mob.position(), 12.0, 12.0, 12.0), p -> !p.isSpectator()).isEmpty()) {
            this.roarWait = 0;
            this.roarTicks = 1;
            this.startAction(Creature.Action.THRASH, ROAR_TICKS);
        }
    }

    /**
     * O rugido, 30 ticks depois de começar a se debater: todo jogador a até 7,5 blocos leva 3 de dano (a de coral, 5),
     * Cegueira por 5 s e é jogado longe (a de coral empurra para onde ela olha); ela ganha Graça do Golfinho II por 7 s.
     */
    private void roar(ServerLevel level) {
        level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.NEUTRAL, 1.0F, 0.5F);
        level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.NEUTRAL, 1.0F, 0.5F);
        boolean coral = this.kind.id.equals("coral_sea_viper");
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, MysticalCreatures.id("viper_damage"))), this.mob);
        Vec3 center = this.mob.position();
        for (Player player : level.getEntitiesOfClass(Player.class, new AABB(center, center).inflate(7.5), p -> !p.isSpectator())) {
            player.hurtServer(level, source, coral ? 5.0F : 3.0F);
            if (coral) {
                Vec3 look = this.mob.getLookAngle().multiply(1.0, 0.0, 1.0);
                look = look.lengthSqr() < 1.0E-4 ? Vec3.ZERO : look.normalize().scale(1.05);
                player.setDeltaMovement(look.x, 0.3, look.z);
                player.needsSync = true;
            } else {
                fling(player, center, 1.05);
            }
            level.sendParticles(ParticleTypes.BUBBLE, center.x, center.y, center.z, 45, 2.0, 1.0, 2.0, 0.0);
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0), this.mob);
        }
        this.mob.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 140, 1));
    }

    /** O cuspe do rei cogumelo: parado e lento, cospe aos 10 ticks, volta à cor aos 20 e se solta aos 30. */
    private void tickSpit(ServerLevel level) {
        if (this.spitTicks <= 0) return;
        this.spitTicks++;
        LivingEntity target = this.mob.getTarget();
        if (this.spitTicks == SPIT_SHOT) {
            this.mob.setSkin(1);
            if (target != null) this.mob.getLookControl().setLookAt(target, 360.0F, 360.0F);
            BeastBall ball = new BeastBall(level, this.mob, this.kind.id.startsWith("warped") ? BeastBall.Type.WARPED_SPIT : BeastBall.Type.CRIMSON_SPIT);
            Vec3 aim = target != null ? target.getEyePosition().subtract(ball.position()) : this.mob.getLookAngle();
            ball.shoot(aim.x, aim.y, aim.z, 1.0F, 0.0F);
            level.addFreshEntity(ball);
            level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.LLAMA_SPIT, SoundSource.HOSTILE, 1.0F, 1.0F);
            level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.HOSTILE, 1.0F, 2.0F);
        } else if (this.spitTicks == SPIT_SKIN) {
            this.mob.setSkin(-1);
        } else if (this.spitTicks >= SPIT_END) {
            this.spitTicks = 0;
        }
    }

    /** Cuspindo, o rei não anda nem bate. */
    boolean spitting() {
        return this.spitTicks > 0;
    }

    // ---------------------------------------------------------------- golpes e ferimentos

    /** Ferida, a serpente dá Fadiga a quem bate (20%); o rei cogumelo, numa em sete, para e cospe. */
    void afterHurt(ServerLevel level, DamageSource source) {
        if (!this.mob.isAlive()) return;
        if (this.kind.beast == Kind.Beast.VIPER && source.getEntity() instanceof LivingEntity attacker && this.mob.getRandom().nextFloat() < 0.2F) {
            attacker.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 100, 0), this.mob);
        }
        if (this.kind.beast == Kind.Beast.MUSHLIN && this.spitTicks == 0 && this.mob.getRandom().nextInt(7) == 0) {
            this.spitTicks = 1;
            this.mob.getNavigation().stop();
            this.mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1, false, false));
        }
    }

    /** A mordida da serpente cega: 40% por 3 s em quem tem mais da metade da vida (a de coral, 50%), senão 70% por 5 s. */
    void onMeleeHit(LivingEntity target) {
        if (this.kind.beast != Kind.Beast.VIPER) return;
        boolean healthy = target.getHealth() > target.getMaxHealth() / 2.0F;
        float chance = healthy ? (this.kind.id.equals("coral_sea_viper") ? 0.5F : 0.4F) : 0.7F;
        if (this.mob.getRandom().nextFloat() < chance) target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, healthy ? 60 : 100, 0), this.mob);
    }

    // ---------------------------------------------------------------- morte

    /** No último tick da morte, a fênix renasce: clarão, chamas (a do vento, fumaça), o grito e o filhote no lugar. */
    void deathTick(ServerLevel level, int deathTime) {
        if (this.kind.rebirth == null || deathTime != this.kind.deathTicks) return;
        boolean wind = this.kind.id.startsWith("wind");
        level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFF), this.mob.getX(), this.mob.getY(), this.mob.getZ(), 10, 1.0, 1.0, 1.0, 0.0);
        level.sendParticles(wind ? ParticleTypes.POOF : ParticleTypes.FLAME, this.mob.getX(), this.mob.getY(), this.mob.getZ(), 45, 2.0, 2.0, 2.0, 0.1);
        Creature baby = Kind.byId(this.kind.rebirth).type().spawn(level, this.mob.blockPosition(), EntitySpawnReason.MOB_SUMMONED);
        if (baby != null) baby.setDeltaMovement(Vec3.ZERO);
        net.minecraft.sounds.SoundEvent scream = MysticalCreatures.sound("phoenix.scream");
        if (scream != null) level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), scream, SoundSource.NEUTRAL, 1.0F, 0.5F);
    }
}
