package net.mysticalcreatures.entity.saint;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Stegonaut, couraçado e manso: arranca um bocado do chão e o cospe, bate no solo até brotar ametista e protege o dono que anda perto. */
public final class Stegonaut extends SaintDragon {
    private static final int MOUTHFUL = 40;

    public Stegonaut(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void arm() {
        this.learn(Move.strike(MowzAnim.STEGONAUT_BITE, Move.Where.GROUND, 3.5, 20, 10).blow(12, 5.0, 4.0, 100.0, 0.3));
        this.learn(Move.strike(MowzAnim.STEGONAUT_CHIN_SLAM, Move.Where.GROUND, 4.0, 40, 8).blow(11, 8.0, 5.0, 110.0, 1.0));
        this.learn(Move.breath(MowzAnim.STEGONAUT_GROUND_EATING, Move.Where.GROUND, 6.0, 28.0, 160, 8));
        this.learn(Move.power(MowzAnim.STEGONAUT_GROUND_SLAM, Move.Where.GROUND, 0.0, 8.0, 400, 3).blow(14, 12.0, 8.0, 360.0, 0.8));
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        switch (anim) {
            case STEGONAUT_GROUND_SLAM -> {
                if (tick == 14) this.shake(level, 20.0F, 0.25F, 8, 8);
            }
            case STEGONAUT_GROUND_SLAM2 -> {
                if (tick != 14) return;
                this.hit(level, 16.0F, 12.0, 360.0F, 1.0);
                this.ring(level, SaintEntities.AMETHYST_PILLAR, 4.0, 8, 2, 8.0F);
                this.ring(level, SaintEntities.AMETHYST_PILLAR, 7.5, 14, 8, 8.0F);
                this.shake(level, 28.0F, 0.35F, 12, 12);
            }
            case STEGONAUT_GROUND_EATING_HOLD -> {
                // o cavaleiro segura o bocado enquanto segurar a tecla
                if (this.rider() == null || !this.pressed(KEY_BREATH) || tick > MOUTHFUL) this.animate(MowzAnim.STEGONAUT_GROUND_EATING_SHOOT);
            }
            case STEGONAUT_GROUND_EATING_SHOOT -> {
                if (tick != 7) return;
                LivingEntity target = this.getTarget();
                Vec3 lift = new Vec3(0.0, target == null ? 0.06 : Math.min(0.4, this.distanceTo(target) * 0.012), 0.0);
                SaintShot.spit(level, SaintEntities.ROCK, this, this.mouth(), this.aim().scale(1.6).add(lift));
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        super.onAnimEnd(level, anim);
        if (anim == MowzAnim.STEGONAUT_GROUND_EATING) this.animate(MowzAnim.STEGONAUT_GROUND_EATING_HOLD);
        if (anim == MowzAnim.STEGONAUT_GROUND_SLAM) this.animate(MowzAnim.STEGONAUT_GROUND_SLAM2);
    }

    /** A carapaça vale também para o dono, a até oito blocos. */
    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 60 != 0 || this.isBaby() || !this.isTame()) return;
        LivingEntity owner = this.getOwner();
        if (owner == null || this.distanceToSqr(owner) > 64.0) return;
        owner.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 0, true, true), this);
        if (owner.getAbsorptionAmount() < 1.0F) owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 0, true, true), this);
    }
}
