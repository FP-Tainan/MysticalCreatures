package net.mysticalcreatures.entity.saint;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Cindervane, de asas largas e dois lugares: cospe magma em salva e acende o próprio corpo, que queima quem encosta. */
public final class Cindervane extends SaintDragon {
    private static final int BLAZE = 300;
    private int blaze;

    public Cindervane(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void arm() {
        this.learn(Move.strike(MowzAnim.CINDERVANE_BITE, Move.Where.GROUND, 4.0, 20, 10).blow(8, 12.0, 5.0, 100.0, 0.4));
        this.learn(Move.strike(MowzAnim.CINDERVANE_DOUBLE_BITE, Move.Where.GROUND, 4.0, 60, 6).blow(4, 9.0, 5.0, 100.0, 0.0).blow(13, 9.0, 5.0, 100.0, 0.6));
        this.learn(Move.strike(MowzAnim.CINDERVANE_SLASH_LEFT, Move.Where.GROUND, 5.0, 80, 6).blow(16, 5.0, 6.0, 160.0, 0.0).blow(27, 7.0, 6.0, 160.0, 1.0));
        this.learn(Move.strike(MowzAnim.CINDERVANE_BITE_AIR, Move.Where.AIR, 5.0, 20, 10).blow(7, 12.0, 6.0, 120.0, 0.4));
        this.learn(Move.strike(MowzAnim.CINDERVANE_DOUBLE_BITE_AIR, Move.Where.AIR, 5.0, 60, 6).blow(4, 9.0, 6.0, 120.0, 0.0).blow(13, 9.0, 6.0, 120.0, 0.6));
        this.learn(Move.breath(MowzAnim.CINDERVANE_MAGMA_VOLLEY, Move.Where.ANY, 6.0, 30.0, 300, 8));
        this.learn(Move.power(MowzAnim.CINDERVANE_FLEX, Move.Where.GROUND, 0.0, 6.0, 700, 2));
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        if (anim == MowzAnim.CINDERVANE_FLEX && tick == 20) this.kindle(true);
        if (anim != MowzAnim.CINDERVANE_MAGMA_VOLLEY || tick != 8 && tick != 12 && tick != 16) return;
        Vec3 from = this.mouth(), way = this.aim();
        LivingEntity target = this.getTarget();
        // sem cavaleiro, mira acima para a queda do magma acertar
        double lift = target == null ? 0.05 : Math.min(0.35, this.distanceTo(target) * 0.014);
        for (int i = -1; i <= 1; i++) {
            Vec3 side = new Vec3(-way.z, 0.0, way.x).scale(i * 0.16);
            SaintShot.spit(level, SaintEntities.MAGMA, this, from, way.add(side).normalize().scale(1.25).add(0.0, lift, 0.0));
        }
    }

    private void kindle(boolean on) {
        if (on == this.blaze > 0) return;
        this.blaze = on ? BLAZE : 0;
        this.mark(GLOWING, on);
        this.say(on ? "fire_body_start" : "fire_body_explosion", 1.5F);
    }

    /** Em brasa, queima quem chega perto; a água o apaga. */
    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.blaze <= 0) return;
        if (this.isInWater() || this.blaze == 1) {
            this.kindle(false);
            return;
        }
        this.blaze--;
        level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(0.5), this.getZ(), 6, 1.6, 0.6, 1.6, 0.02);
        if (this.blaze % 10 == 0) for (LivingEntity other : this.hit(level, 3.0F, 3.5, 360.0F, 0.0)) other.igniteForSeconds(3.0F);
    }
}
