package net.mysticalcreatures.entity.saint;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.BreathParticle;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Ignivorus, o maior de todos: sopra fogo, carrega uma bola de fogo na boca, faz brotar pilares de magma com o rugido e, ferido, se ergue e fica pior. */
public final class Ignivorus extends SaintDragon {
    private static final int BREATH = 160;
    private static final double REACH = 26.0;

    public Ignivorus(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void arm() {
        this.learn(Move.strike(MowzAnim.IGNIVORUS_BITE, Move.Where.ANY, 8.0, 30, 10).blow(11, 32.0, 9.0, 90.0, 0.6));
        this.learn(Move.strike(MowzAnim.IGNIVORUS_BODY_SLAM, Move.Where.GROUND, 3.0, 120, 7).blow(16, 28.0, 5.0, 360.0, 1.4));
        for (MowzAnim swipe : new MowzAnim[] {MowzAnim.IGNIVORUS_WING_SWIPE_LEFT, MowzAnim.IGNIVORUS_WING_SWIPE_RIGHT}) this.learn(Move.strike(swipe, Move.Where.GROUND, 11.0, 90, 6).blow(15, 15.0, 13.0, 200.0, 2.6));
        for (MowzAnim stomp : new MowzAnim[] {MowzAnim.IGNIVORUS_STOMP_LEFT, MowzAnim.IGNIVORUS_STOMP_RIGHT}) this.learn(Move.strike(stomp, Move.Where.GROUND, 10.0, 70, 8).second(true).blow(16, 18.0, 12.0, 360.0, 0.8));
        this.learn(Move.breath(MowzAnim.IGNIVORUS_BREATH_START, Move.Where.GROUND, 6.0, REACH - 4.0, 300, 8));
        this.learn(Move.breath(MowzAnim.IGNIVORUS_CHARGE, Move.Where.AIR, 8.0, 48.0, 200, 8));
        // no chão o cavaleiro sopra; a bola de fogo de pé é só do que luta sozinho
        this.learn(Move.aside(MowzAnim.IGNIVORUS_CHARGE_GROUND, Move.Where.GROUND, 12.0, 48.0, 300, 7));
        this.learn(Move.power(MowzAnim.IGNIVORUS_ROAR, Move.Where.GROUND, 0.0, 18.0, 500, 4));
        this.learn(Move.power(MowzAnim.IGNIVORUS_SKYFALL, Move.Where.AIR, 0.0, 20.0, 6000, 1));
    }

    @Override
    protected boolean allows(MowzAnim anim) {
        if (anim == MowzAnim.IGNIVORUS_SKYFALL) return this.getHealth() > this.getMaxHealth() * 0.15F && (this.rider() != null || this.getHealth() < this.getMaxHealth() * 0.4F);
        return true;
    }

    @Override
    protected float rage() {
        return this.isSecond() ? 1.25F : 1.0F;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        switch (anim) {
            case IGNIVORUS_PHASE2_ENTER -> {
                if (tick == 6) this.mark(SECOND, true);
            }
            case IGNIVORUS_PHASE2_EXIT -> {
                if (tick == 6) this.mark(SECOND, false);
            }
            case IGNIVORUS_BODY_SLAM, IGNIVORUS_STOMP_LEFT, IGNIVORUS_STOMP_RIGHT -> {
                if (tick != 16) return;
                this.shake(level, 32.0F, 0.4F, 12, 12);
                if (anim != MowzAnim.IGNIVORUS_BODY_SLAM) this.ring(level, SaintEntities.MAGMA_PILLAR, 9.0, 7, 4, 12.0F);
            }
            case IGNIVORUS_ROAR -> {
                if (tick == 12) this.shake(level, 40.0F, 0.35F, 40, 16);
                // três rodas de pilares, uma mais longe que a outra
                if (tick == 18 || tick == 28 || tick == 38) this.ring(level, SaintEntities.MAGMA_PILLAR, 7.0 + (tick - 18) * 0.5, 8 + (tick - 18) / 2, 3, 14.0F);
            }
            case IGNIVORUS_BREATHING -> this.breathe(level, tick);
            case IGNIVORUS_CHARGE, IGNIVORUS_CHARGE_GROUND -> {
                Vec3 mouth = this.mouth();
                level.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 4, 0.4, 0.4, 0.4, 0.02);
            }
            case IGNIVORUS_SHOOT, IGNIVORUS_SHOOT_GROUND -> {
                if (tick == 4) SaintShot.spit(level, SaintEntities.FIREBALL, this, this.mouth(), this.aim().scale(1.5));
            }
            case IGNIVORUS_SKYFALL -> {
                if (tick < 125) level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY(0.5), this.getZ(), 3, 4.0, 2.0, 4.0, 0.0);
                if (tick == 125) this.cataclysm(level);
            }
            default -> { }
        }
    }

    /** O fogo abre em cone à medida que se afasta da boca. */
    private void breathe(ServerLevel level, int tick) {
        Vec3 from = this.mouth(), end = this.stream(level, REACH), way = end.subtract(from);
        double far = way.length();
        if (far > 0.5) {
            Vec3 aim = way.scale(1.0 / far);
            level.sendParticles(new BreathParticle(false, 2.2F, end), from.x, from.y, from.z, 6, 0.3, 0.3, 0.3, 0.0);
            for (int i = 0; i < 6; i++) {
                double at = this.random.nextDouble() * far;
                level.sendParticles(ParticleTypes.FLAME, from.x + aim.x * at, from.y + aim.y * at, from.z + aim.z * at, 3, 0.15 * at * 0.6, 0.15 * at * 0.6, 0.15 * at * 0.6, 0.02);
            }
            if (tick % 10 == 1) for (LivingEntity other : this.pierce(level, from, end, 2.4, 9.0F, 0.1)) other.igniteForSeconds(8.0F);
        }
        if (tick % 25 == 1) this.say("breathing", 3.0F);
        if (this.isSpent(tick, BREATH, REACH + 4.0)) this.animate(MowzAnim.IGNIVORUS_BREATH_END);
    }

    /** Despeja do céu tudo o que tem, e paga com a própria vida. */
    private void cataclysm(ServerLevel level) {
        this.setHealth(Math.max(1.0F, this.getHealth() - 50.0F));
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(20.0, 30.0, 20.0))) {
            double far = Math.sqrt(Math.pow(other.getX() - this.getX(), 2.0) + Math.pow(other.getZ() - this.getZ(), 2.0));
            if (far > 24.0 || !this.mayHurt(other) || !this.wound(level, other, this.damageSources().explosion(this, this), 80.0F * (float) (1.0 - 0.6 * far / 24.0), 2.0)) continue;
            other.igniteForSeconds(12.0F);
        }
        double ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ());
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2.0 * i / 12.0, far = i < 12 ? 6.0 : 15.0;
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX() + Math.cos(angle) * far, ground + 0.5, this.getZ() + Math.sin(angle) * far, 1, 0.0, 0.0, 0.0, 0.0);
        }
        level.playSound(null, this.getX(), ground, this.getZ(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, this.getSoundSource(), 8.0F, 0.6F);
        this.shake(level, 64.0F, 0.6F, 30, 20);
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        super.onAnimEnd(level, anim);
        switch (anim) {
            case IGNIVORUS_BREATH_START -> this.animate(MowzAnim.IGNIVORUS_BREATHING);
            case IGNIVORUS_CHARGE -> this.animate(MowzAnim.IGNIVORUS_SHOOT);
            case IGNIVORUS_CHARGE_GROUND -> this.animate(MowzAnim.IGNIVORUS_SHOOT_GROUND);
            default -> { }
        }
    }

    /** Com menos da metade da vida e alguém para enfrentar, se ergue nas patas de trás; em paz ou refeito, volta às quatro. */
    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (!this.idle() || this.isBaby() || this.adrift()) return;
        boolean furious = this.getTarget() != null && this.rider() == null && this.getHealth() < this.getMaxHealth() * 0.5F;
        if (furious && !this.isSecond()) this.animate(MowzAnim.IGNIVORUS_PHASE2_ENTER);
        else if (this.isSecond() && !furious) this.animate(MowzAnim.IGNIVORUS_PHASE2_EXIT);
    }
}
