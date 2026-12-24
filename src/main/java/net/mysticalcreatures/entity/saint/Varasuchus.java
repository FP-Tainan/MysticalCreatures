package net.mysticalcreatures.entity.saint;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Varasuchus, crocodilo dos pântanos e praias: luta de quatro, ou se ergue nas patas de trás e ataca com as garras, e apara com a cauda. */
public final class Varasuchus extends SaintDragon {
    /** Quanto fica erguido sem ninguém para enfrentar. */
    private static final int CALM = 160;
    private int calm;

    public Varasuchus(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void arm() {
        this.learn(Move.strike(MowzAnim.VARASUCHUS_BITE, Move.Where.ANY, 4.0, 20, 10).second(false).blow(7, 15.0, 5.0, 100.0, 0.4));
        this.learn(Move.strike(MowzAnim.VARASUCHUS_HORN_GORE, Move.Where.ANY, 5.0, 60, 7).second(false).blow(8, 16.0, 6.5, 90.0, 1.2));
        for (MowzAnim tail : new MowzAnim[] {MowzAnim.VARASUCHUS_TAIL_ATTACK_LEFT, MowzAnim.VARASUCHUS_TAIL_ATTACK_RIGHT}) this.learn(Move.strike(tail, Move.Where.ANY, 6.0, 70, 5).second(false).blow(14, 8.0, 8.0, 200.0, 1.4));
        this.learn(Move.strike(MowzAnim.VARASUCHUS_BITE2, Move.Where.GROUND, 5.0, 40, 7).second(true).blow(8, 22.0, 6.0, 100.0, 0.5));
        for (MowzAnim claw : new MowzAnim[] {MowzAnim.VARASUCHUS_CLAW_LEFT, MowzAnim.VARASUCHUS_CLAW_RIGHT}) this.learn(Move.strike(claw, Move.Where.GROUND, 5.5, 14, 10).second(true).blow(5, 12.0, 6.5, 140.0, 0.3));
        Move barrage = Move.breath(MowzAnim.VARASUCHUS_SLASH_BARRAGE, Move.Where.GROUND, 0.0, 6.0, 400, 5).second(true);
        for (int tick = 12; tick <= 72; tick += 10) barrage.blow(tick, 9.0, 7.0, 150.0, 0.0);
        this.learn(barrage.blow(84, 15.0, 8.0, 150.0, 1.8));
        this.learn(Move.breath(MowzAnim.VARASUCHUS_TAILGUARD, Move.Where.GROUND, 0.0, 7.0, 300, 3).second(false));
        this.learn(Move.power(MowzAnim.VARASUCHUS_PHASE2, Move.Where.GROUND, 0.0, 12.0, 200, 6).second(false));
        this.learn(Move.power(MowzAnim.VARASUCHUS_PHASE1, Move.Where.ANY, -1.0, -1.0, 60, 1).second(true));
    }

    /** Sozinho, só se ergue para valer: ferido, já com menos de seis décimos da vida. */
    @Override
    protected boolean allows(MowzAnim anim) {
        return anim != MowzAnim.VARASUCHUS_PHASE2 || this.rider() != null || this.getHealth() < this.getMaxHealth() * 0.6F;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        if (anim == MowzAnim.VARASUCHUS_PHASE2 && tick == 8) this.mark(SECOND, true);
        if (anim == MowzAnim.VARASUCHUS_PHASE1 && tick == 8) this.mark(SECOND, false);
        if (anim == MowzAnim.VARASUCHUS_TAILGUARD_PARRY && tick == 6) this.hit(level, 14.0F, 7.0, 220.0F, 1.8);
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        super.onAnimEnd(level, anim);
        if (anim == MowzAnim.VARASUCHUS_TAILGUARD) this.animate(MowzAnim.VARASUCHUS_TAILGUARD_CANCEL);
    }

    /** Com a cauda em guarda, o golpe de perto fere um quarto do que feriria e volta para quem o deu. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity by = source.getDirectEntity();
        boolean parries = this.anim() == MowzAnim.VARASUCHUS_TAILGUARD && by instanceof LivingEntity && by == source.getEntity();
        boolean hurt = super.hurtServer(level, source, parries ? damage * 0.25F : damage);
        if (hurt && parries && this.isAlive()) this.animate(MowzAnim.VARASUCHUS_TAILGUARD_PARRY);
        return hurt;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        this.calm = this.getTarget() == null && this.rider() == null ? this.calm + 1 : 0;
        boolean drops = this.isSecond() && (this.calm > CALM || this.isInWater() && this.rider() == null);
        if (drops && this.idle()) this.animate(MowzAnim.VARASUCHUS_PHASE1);
    }
}
