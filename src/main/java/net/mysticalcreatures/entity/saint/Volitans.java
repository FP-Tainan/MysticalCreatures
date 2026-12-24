package net.mysticalcreatures.entity.saint;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Volitans, peixe-leão com asas: nada, voa e cava; jorra água dentro do mar e veneno fora dele, e sai do chão numa roda de espinhos. */
public final class Volitans extends SaintDragon {
    private static final int BREATH = 120, DIG = 140;
    private static final double REACH = 18.0;
    private int dug;

    public Volitans(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void arm() {
        this.learn(Move.strike(MowzAnim.VOLITANS_BITE, Move.Where.ANY, 4.0, 25, 9).blow(10, 12.0, 5.0, 100.0, 0.4));
        for (MowzAnim swipe : new MowzAnim[] {MowzAnim.VOLITANS_SWIPE_LEFT, MowzAnim.VOLITANS_SWIPE_RIGHT}) this.learn(Move.strike(swipe, Move.Where.ANY, 4.5, 18, 8).blow(6, 11.0, 5.5, 140.0, 0.4));
        this.learn(Move.strike(MowzAnim.VOLITANS_HORN_GORE, Move.Where.ANY, 5.0, 60, 6).blow(9, 15.0, 6.5, 90.0, 1.3));
        this.learn(Move.breath(MowzAnim.VOLITANS_BREATH_START, Move.Where.ANY, 5.0, REACH - 3.0, 240, 7));
        this.learn(Move.aside(MowzAnim.VOLITANS_POISON_BALL_READY, Move.Where.ANY, 8.0, 26.0, 160, 7));
        this.learn(Move.power(MowzAnim.VOLITANS_ROAR, Move.Where.GROUND, 0.0, 12.0, 500, 2));
        this.learn(Move.power(MowzAnim.VOLITANS_ROAR_AIR_WATER, Move.Where.AIR, 0.0, 10.0, 300, 2));
        this.learn(Move.aside(MowzAnim.VOLITANS_ENTER_BURROW, Move.Where.GROUND, 9.0, 40.0, 400, 6));
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        switch (anim) {
            case VOLITANS_ROAR, VOLITANS_ROAR_AIR_WATER -> {
                if (tick != (anim == MowzAnim.VOLITANS_ROAR ? 24 : 12)) return;
                for (LivingEntity other : this.hit(level, anim == MowzAnim.VOLITANS_ROAR ? 10.0F : 7.0F, 14.0, 360.0F, 1.2)) other.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 1), this);
                level.sendParticles(ParticleTypes.ITEM_SLIME, this.getX(), this.getY() + 1.0, this.getZ(), 160, 6.0, 1.5, 6.0, 0.2);
                this.shake(level, 28.0F, 0.25F, 16, 12);
            }
            case VOLITANS_BREATHING -> this.breathe(level, tick);
            case VOLITANS_POISON_BALL_SHOOT -> {
                if (tick == 2) SaintShot.spit(level, SaintEntities.VENOM, this, this.mouth(), this.aim().scale(1.4));
            }
            case VOLITANS_ENTER_BURROW -> this.throwDirt(level, 10);
            case VOLITANS_BURROW_EXIT -> {
                if (tick < 8) this.throwDirt(level, 20);
                if (tick != 8) return;
                this.hit(level, 22.0F, 6.0, 360.0F, 1.6);
                this.ring(level, SaintEntities.VENOM_SPINE, 5.0, 12, 1, 8.0F);
                this.ring(level, SaintEntities.VENOM_SPINE, 8.0, 16, 6, 8.0F);
                this.shake(level, 28.0F, 0.35F, 12, 12);
            }
            default -> { }
        }
    }

    private void breathe(ServerLevel level, int tick) {
        Vec3 from = this.mouth(), end = this.stream(level, REACH), way = end.subtract(from);
        boolean water = this.isInWater();
        for (int i = 0; i < 12; i++) {
            double at = this.random.nextDouble();
            level.sendParticles(water ? ParticleTypes.BUBBLE : ParticleTypes.ITEM_SLIME, from.x + way.x * at, from.y + way.y * at, from.z + way.z * at, 2, 0.1 + at * 0.7, 0.1 + at * 0.7, 0.1 + at * 0.7, 0.02);
        }
        if (tick % 10 == 1) for (LivingEntity other : this.pierce(level, from, end, 1.4, 5.0F, water ? 1.0 : 0.2)) if (!water) other.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), this);
        if (tick % 17 == 1) this.say("breathing", 2.0F);
        if (this.isSpent(tick, BREATH, REACH + 3.0)) this.animate(MowzAnim.VOLITANS_BREATH_END);
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        super.onAnimEnd(level, anim);
        switch (anim) {
            case VOLITANS_BREATH_START -> this.animate(MowzAnim.VOLITANS_BREATHING);
            case VOLITANS_POISON_BALL_READY -> this.animate(MowzAnim.VOLITANS_POISON_BALL_SHOOT);
            case VOLITANS_ENTER_BURROW -> {
                this.mark(HIDDEN, true);
                this.dug = DIG;
            }
            default -> { }
        }
    }

    private void throwDirt(ServerLevel level, int count) {
        BlockState ground = level.getBlockState(this.blockPosition().below());
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.2, this.getZ(), count, 1.6, 0.3, 1.6, 0.1);
    }

    /** Debaixo da terra corre para a presa, e sai embaixo dela. */
    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (!this.isBurrowed()) return;
        this.throwDirt(level, 6);
        LivingEntity target = this.getTarget();
        if (this.tickCount % 30 == 0) this.say("burrow_move", 1.5F);
        boolean under = target != null && this.distanceToSqr(target) < 9.0;
        if (--this.dug > 0 && target != null && !under && !this.isInWater() && !this.isVehicle()) {
            if (this.tickCount % 5 == 0) this.getNavigation().moveTo(target, 1.9);
            return;
        }
        this.mark(HIDDEN, false);
        this.getNavigation().stop();
        this.animate(MowzAnim.VOLITANS_BURROW_EXIT);
    }

    /** Embaixo da terra só o que não é golpe de ninguém o alcança. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return super.isInvulnerableTo(level, source) || this.isBurrowed() && source.getEntity() != null;
    }

    @Override
    protected SaintPose pose(double gone, double rise) {
        return this.isBurrowed() ? gone > 0.03 ? SaintPose.BURROWING : SaintPose.BURROWED : super.pose(gone, rise);
    }

    @Override
    protected void show(SaintLook look, float partialTick) {
        look.mound = this.isBurrowed();
    }
}
