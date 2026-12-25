package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** A serpente de ossos: vive na lava, salta dela atrás da presa que anda na margem e torna a mergulhar. */
public final class BoneSerpent extends Segmented {
    public static final int LEAST = 7, MOST = 14;
    private static final double SWIM = 0.24, CHASE = 0.5, LEAP = 9.0, GRAVITY = 0.08;
    private @Nullable Vec3 course;
    private int bite, leap = 60, search;
    private @Nullable BlockPos lava;

    public BoneSerpent(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (other, level) -> huntable(other) && other.is(beasts("bone_serpent_prey"))));
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    public int links() {
        return this.store();
    }

    @Override
    protected double gap(int index) {
        return index == 0 ? 0.95 : 0.9;
    }

    @Override
    protected float linkSize(int index) {
        return 1.0F;
    }

    @Override
    protected boolean isTail(int index) {
        return index == this.links() - 1;
    }

    @Override
    protected float linkWidth() {
        return 1.0F;
    }

    @Override
    protected float linkHeight() {
        return 0.95F;
    }

    @Override
    protected void tickBody() {
        if (!this.level().isClientSide() && this.links() == 0) this.setStore(LEAST + this.random.nextInt(MOST - LEAST + 1));
        super.tickBody();
    }

    // ---------------------------------------------------------------- a lava

    private boolean swims() {
        return this.isInLava() || this.isInWater();
    }

    @Override
    protected boolean floats() {
        return this.swims();
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.bite > 0) this.bite--;
        if (this.leap > 0) this.leap--;
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (target != null && this.bite == 0 && this.touches(target, 0.5)) {
            this.bite = 20;
            this.bite(level, target, 1.0F);
        }
        if (!this.swims()) {
            if (this.onGround()) this.crawl(target);
        } else if (target != null) {
            this.hunt(level, target);
        } else {
            this.roam(level);
        }
        this.point(this.getDeltaMovement(), 10.0F, 9.0F);
    }

    private void roam(ServerLevel level) {
        if (this.course == null || this.course.distanceToSqr(this.position()) < 4.0 || this.horizontalCollision) this.course = Liquid.course(this, 16.0, 5.0);
        if (this.course != null) this.glide(this.course, SWIM, 0.1, 0.0F);
        // de vez em quando rompe a tona só por romper
        if (this.leap == 0 && this.nearSurface() && this.random.nextInt(80) == 0) {
            Vec3 way = Vec3.directionFromRotation(0.0F, this.getYRot());
            this.spring(level, new Vec3(way.x * 0.35, 0.75, way.z * 0.35));
        }
    }

    private boolean nearSurface() {
        double surface = Liquid.surface(this.level(), this.position());
        return surface - this.getY() < 3.0 && this.level().isEmptyBlock(BlockPos.containing(this.getX(), surface + 1.0, this.getZ()));
    }

    private void hunt(ServerLevel level, LivingEntity target) {
        Vec3 at = target.getBoundingBox().getCenter();
        if (Liquid.at(level, target.blockPosition()) && target.getY() < Liquid.surface(level, this.position())) {
            this.glide(at.subtract(0.0, 0.5, 0.0), CHASE, 0.15, 0.0F);
            return;
        }
        double surface = Liquid.surface(level, this.position()), x = at.x - this.getX(), z = at.z - this.getZ(), far = Math.sqrt(x * x + z * z);
        if (this.leap == 0 && far < LEAP && at.y - surface < 7.0 && this.nearSurface() && this.isOpenAbove(surface, at)) {
            double ticks = Math.clamp(far / 0.55, 9.0, 18.0), rise = Math.max(0.35, (at.y - this.getY()) / ticks + 0.5 * GRAVITY * ticks);
            this.spring(level, new Vec3(x / ticks * 1.1, rise, z / ticks * 1.1));
            return;
        }
        this.glide(new Vec3(at.x, surface - 1.4, at.z), CHASE, 0.15, 0.0F);
    }

    /** Da tona até a presa não há parede. */
    private boolean isOpenAbove(double surface, Vec3 at) {
        return Liquid.open(this, new Vec3(this.getX(), surface + 0.6, this.getZ()), at);
    }

    private void spring(ServerLevel level, Vec3 way) {
        this.leap = 50 + this.random.nextInt(30);
        this.setDeltaMovement(way);
        this.needsSync = true;
        this.playSound(SoundEvents.BUCKET_EMPTY_LAVA, 1.0F, 0.7F);
        level.sendParticles(ParticleTypes.LAVA, this.getX(), Liquid.surface(level, this.position()) + 0.3, this.getZ(), 12, 0.6, 0.1, 0.6, 0.0);
    }

    /** Ainda no salto sai da lava com todo o impulso: ela só a freia quando nada. */
    @Override
    protected double drag() {
        return this.leap > 45 ? 1.0 : 0.9;
    }

    /** No seco, arrasta-se até a lava mais próxima, ou até a presa. */
    private void crawl(@Nullable LivingEntity target) {
        if (--this.search <= 0) {
            this.search = 40;
            this.lava = Liquid.nearest(this, 12);
        }
        Vec3 to = target != null && this.distanceToSqr(target) < 36.0 ? target.position() : this.lava != null ? Vec3.atBottomCenterOf(this.lava) : target != null ? target.position() : null;
        if (to == null) return;
        Vec3 way = to.subtract(this.position()).horizontal();
        // o corpo é mais largo que um bloco: já em cima da lava, segue em frente até sair da beira
        if (way.lengthSqr() < 1.0) way = Vec3.directionFromRotation(0.0F, this.getYRot());
        way = way.normalize().scale(0.1);
        this.setDeltaMovement(this.getDeltaMovement().add(way.x, this.horizontalCollision ? 0.42 : 0.0, way.z));
    }
}
