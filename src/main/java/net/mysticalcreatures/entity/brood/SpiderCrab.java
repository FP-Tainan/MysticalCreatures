package net.mysticalcreatures.entity.brood;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * O caranguejo-aranha vive no fundo do mar e sai para a praia atrás de quem passa, de dia ou de noite. De longe ele se arma e pula em cima da
 * presa; a garra tira dela o fôlego de debaixo d'água.
 */
public final class SpiderCrab extends WebSpider {
    private static final double NEAR = 3.0, FAR = 8.0;
    private static final int REST = 80, AIRBORNE = 10;
    private int rest, airborne;
    private boolean leaping;

    public SpiderCrab(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected MowzAnim jab() {
        return MowzAnim.CRAB_ATTACK;
    }

    /** O pulo e a garra não o param. */
    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    protected void bite(ServerLevel level, LivingEntity victim) {
        victim.removeEffect(MobEffects.WATER_BREATHING);
        level.sendParticles(ParticleTypes.BUBBLE_POP, victim.getX(), victim.getY(0.5), victim.getZ(), 20, victim.getBbWidth() * 0.5, victim.getBbHeight() * 0.4, victim.getBbWidth() * 0.5, 0.05);
    }

    public boolean isLeaping() {
        return this.leaping;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        LivingEntity prey = this.getTarget();
        if (this.leaping) {
            this.airborne++;
            if (prey != null) this.lean(prey);
            if (this.airborne < AIRBORNE || !this.onGround() && !this.isInWater()) return;
            this.leaping = false;
            this.rest = REST;
            return;
        }
        if (prey == null || !prey.isAlive()) return;
        double far = this.distanceTo(prey);
        if (this.rest == 0 && this.onGround() && far > NEAR && far < FAR && this.hasLineOfSight(prey)) this.pounce(prey);
        else if (this.isInWater() && prey.isInWater()) this.chase(prey);
    }

    /** Pula para onde a presa vai estar daqui a oito ticks. */
    private void pounce(LivingEntity prey) {
        Vec3 way = prey.position().add(prey.getDeltaMovement().scale(8.0)).subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
        this.setDeltaMovement(way.x * 0.65, 0.75, way.z * 0.65);
        this.needsSync = true;
        this.leaping = true;
        this.airborne = 0;
        this.lookAt(prey, 180.0F, 30.0F);
        this.animate(MowzAnim.CRAB_LEAP);
    }

    /** No ar, corrige um pouco o rumo. */
    private void lean(LivingEntity prey) {
        Vec3 way = prey.getBoundingBox().getCenter().subtract(this.position()).normalize(), pace = this.getDeltaMovement();
        double pull = this.isInWater() ? 0.035 : 0.02;
        this.setDeltaMovement(pace.x * 0.97 + way.x * pull, pace.y, pace.z * 0.97 + way.z * pull);
    }

    /** Debaixo d'água vai direto nela, em vez de contornar pelo fundo. */
    private void chase(LivingEntity prey) {
        Vec3 way = prey.getBoundingBox().getCenter().subtract(this.getBoundingBox().getCenter());
        if (way.lengthSqr() < 0.25) return;
        this.setDeltaMovement(this.getDeltaMovement().add(way.normalize().scale(0.03)));
    }

    /** Pesa pouco menos que a água: anda no fundo. */
    @Override
    public void travel(Vec3 input) {
        super.travel(this.isInWater() ? input.multiply(3.0, 1.0, 3.0) : input);
        if (this.isInWater() && !this.leaping && this.isEffectiveAi()) this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.005, 0.0));
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return !this.leaping && this.rest < REST - 5 && super.causeFallDamage(distance, multiplier, source);
    }
}
