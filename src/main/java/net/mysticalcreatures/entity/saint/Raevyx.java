package net.mysticalcreatures.entity.saint;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Raevyx, senhor da tempestade: a mordida dele salta de um para o outro, o raio sai contínuo da boca, e ele chama o temporal que o fortalece. */
public final class Raevyx extends SaintDragon {
    private static final int JUMPS = 5, BEAM = 100, CHARGE = 1200, STORM = 6000;
    private static final double REACH = 40.0;
    private int charge;

    public Raevyx(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void arm() {
        this.learn(Move.strike(MowzAnim.RAEVYX_LIGHTNING_BITE, Move.Where.ANY, 4.0, 25, 10));
        this.learn(Move.strike(MowzAnim.RAEVYX_HORN_GORE, Move.Where.ANY, 5.0, 45, 7).blow(6, 15.0, 6.0, 90.0, 1.3));
        this.learn(Move.strike(MowzAnim.RAEVYX_GROUND_REND, Move.Where.GROUND, 8.0, 400, 4).blows(16, 60, 5.0, 8.0, 80.0, 0.2));
        this.learn(Move.breath(MowzAnim.RAEVYX_LIGHTNING_BEAM_START, Move.Where.ANY, 9.0, REACH - 6.0, 260, 9));
        this.learn(Move.power(MowzAnim.RAEVYX_SUMMON_STORM, Move.Where.GROUND, 0.0, 24.0, 4800, 1));
        this.learn(Move.power(MowzAnim.RAEVYX_SUMMON_STORM_AIR, Move.Where.AIR, 0.0, 24.0, 4800, 1));
        this.learn(Move.power(MowzAnim.RAEVYX_ROAR, Move.Where.GROUND, 0.0, 16.0, 500, 3));
    }

    /** O temporal só vem com ele ferido, ou a mando do cavaleiro; carregado, não o chama de novo. */
    @Override
    protected boolean allows(MowzAnim anim) {
        if (anim == MowzAnim.RAEVYX_ROAR) return this.rider() == null || this.charge > 0;
        return anim != MowzAnim.RAEVYX_SUMMON_STORM && anim != MowzAnim.RAEVYX_SUMMON_STORM_AIR || this.charge == 0 && (this.rider() != null || this.getHealth() < this.getMaxHealth() * 0.5F);
    }

    @Override
    protected float rage() {
        return this.charge > 0 ? 1.5F : 1.0F;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        switch (anim) {
            case RAEVYX_LIGHTNING_BITE -> {
                if (tick != 7) return;
                List<LivingEntity> bitten = this.hit(level, 15.0F, 5.5, 110.0F, 0.4);
                if (!bitten.isEmpty()) this.leap(level, bitten);
            }
            case RAEVYX_LIGHTNING_BEAMING -> {
                Vec3 from = this.mouth(), end = this.stream(level, REACH);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 6, 0.3, 0.3, 0.3, 0.3);
                if (tick % 5 == 1) this.pierce(level, from, end, 0.9, 7.0F, 0.0);
                if (tick % 20 == 0) this.say("lightning_beaming", 2.0F);
                if (this.isSpent(tick, BEAM, REACH)) this.animate(MowzAnim.RAEVYX_LIGHTNING_BEAM_STOP);
            }
            case RAEVYX_ROAR -> {
                if (tick != 14) return;
                this.shake(level, 24.0F, 0.2F, 14, 10);
                int left = 4;
                for (LivingEntity other : this.around(16.0, 10.0)) if (left > 0 && this.mayHurt(other) && (other == this.getTarget() || this.isTame() || other instanceof net.minecraft.world.entity.player.Player)) {
                    left--;
                    this.strikeDown(level, other);
                }
            }
            case RAEVYX_SUMMON_STORM, RAEVYX_SUMMON_STORM_AIR -> {
                if (tick != 70) return;
                level.getServer().setWeatherParameters(0, STORM, true, true);
                this.charge = CHARGE;
                this.mark(GLOWING, true);
                this.bolt(level, this.position());
                this.shake(level, 32.0F, 0.3F, 16, 12);
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        super.onAnimEnd(level, anim);
        if (anim == MowzAnim.RAEVYX_LIGHTNING_BEAM_START) this.animate(MowzAnim.RAEVYX_LIGHTNING_BEAMING);
    }

    /** A faísca salta do mordido para o mais próximo que ainda não a levou, cinco vezes. */
    private void leap(ServerLevel level, List<LivingEntity> bitten) {
        Set<LivingEntity> done = new HashSet<>(bitten);
        LivingEntity at = bitten.getFirst();
        for (int i = 0; i < JUMPS; i++) {
            LivingEntity from = at, next = null;
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(8.0), other -> !done.contains(other) && other.isAlive() && this.mayHurt(other))) {
                if (next == null || other.distanceToSqr(from) < next.distanceToSqr(from)) next = other;
            }
            if (next == null) return;
            this.wound(level, next, this.damageSources().indirectMagic(this, this), 8.0F, 0.0);
            Vec3 a = from.getBoundingBox().getCenter(), b = next.getBoundingBox().getCenter();
            for (int step = 0; step <= 10; step++) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, Mth.lerp(step / 10.0, a.x, b.x), Mth.lerp(step / 10.0, a.y, b.y), Mth.lerp(step / 10.0, a.z, b.z), 2, 0.1, 0.1, 0.1, 0.05);
            level.playSound(null, b.x, b.y, b.z, SoundEvents.TRIDENT_THUNDER.value(), this.getSoundSource(), 0.4F, 1.8F);
            done.add(next);
            at = next;
        }
    }

    private void strikeDown(ServerLevel level, LivingEntity other) {
        this.bolt(level, other.position());
        this.wound(level, other, this.damageSources().indirectMagic(this, this), 6.0F, 0.0);
    }

    /** Só o clarão e o trovão: não ateia fogo nem transforma ninguém. */
    private void bolt(ServerLevel level, Vec3 at) {
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt == null) return;
        bolt.snapTo(at.x, at.y, at.z);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.charge > 0 && --this.charge == 0) this.mark(GLOWING, false);
        if (this.isGlowing() && this.tickCount % 4 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(0.6), this.getZ(), 5, 1.6, 0.9, 1.6, 0.1);
    }

    @Override
    protected void show(SaintLook look, float partialTick) {
        if (this.anim() != MowzAnim.RAEVYX_LIGHTNING_BEAMING) return;
        look.beamFrom = this.mouth().subtract(this.position());
        look.beamTo = this.streamEnd();
    }
}
