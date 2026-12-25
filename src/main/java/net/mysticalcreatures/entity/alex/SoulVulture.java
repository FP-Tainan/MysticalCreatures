package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import org.jspecify.annotations.Nullable;

/** O abutre das almas: espera pousado num osso, gira por cima da presa e mergulha nela; cada bicada lhe dá vida e uma alma. */
public final class SoulVulture extends AlexCreature {
    /** Com mais do que isto de almas, o coração dele arde. */
    public static final int HEART = 2, MOST_SOULS = 5;
    private static final double CIRCLE = 6.0, HEIGHT = 7.0;
    private @Nullable BlockPos perch;
    private int search, dive = 60, tackle, stay;
    private double angle;

    public SoulVulture(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Em cima de um poleiro, ou da areia das almas. */
    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.SOUL_FIRE_BASE_BLOCKS) || below.is(blocks("vulture_perches"));
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, LivingEntity.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (other, level) -> huntable(other) && other.is(beasts("soul_vulture_prey"))));
    }

    public boolean isAloft() {
        return this.marked(ACTIVE);
    }

    public boolean hasHeart() {
        return this.store() > HEART;
    }

    public @Nullable BlockPos perch() {
        return this.perch;
    }

    @Override
    protected boolean floats() {
        return this.isAloft();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && (!huntable(target) || this.distanceToSqr(target) > 900.0)) this.setTarget(target = null);
        if (this.hasHeart() && this.tickCount % 6 == 0) level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY(0.6), this.getZ(), 1, 0.25, 0.2, 0.25, 0.01);
        if (target == null) {
            this.mark(SIDE, false);
            this.tackle = 0;
            this.roost(level);
        } else {
            this.lift();
            this.hunt(level, target);
        }
    }

    private void lift() {
        if (this.isAloft()) return;
        this.mark(ACTIVE, true);
        this.navigation.stop();
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.35, 0.0));
    }

    private void settle() {
        this.mark(ACTIVE, false);
        this.stay = 300 + this.random.nextInt(600);
        this.setDeltaMovement(Vec3.ZERO);
    }

    // ---------------------------------------------------------------- o poleiro

    private boolean isPerch(BlockPos pos) {
        return this.level().getBlockState(pos).is(blocks("vulture_perches")) && this.level().isEmptyBlock(pos.above()) && this.level().isEmptyBlock(pos.above(2));
    }

    private void roost(ServerLevel level) {
        if (this.perch != null && !this.isPerch(this.perch)) this.perch = null;
        if (this.perch == null && --this.search <= 0) {
            this.search = 60;
            this.perch = Liquid.closest(this, 14, 8, this::isPerch);
        }
        if (!this.isAloft()) {
            if (--this.stay <= 0) this.lift();
            return;
        }
        if (this.perch == null) {
            // sem poleiro, volteia e pousa onde der
            if (++this.stay > 200) {
                Vec3 way = this.getDeltaMovement();
                this.setDeltaMovement(way.x * 0.9, -0.15, way.z * 0.9);
                if (this.onGround()) this.settle();
                return;
            }
            this.round(this.position().add(Math.cos(this.angle) * -CIRCLE, 0.4, Math.sin(this.angle) * -CIRCLE), CIRCLE, 0.25);
            return;
        }
        Vec3 top = Vec3.atBottomCenterOf(this.perch.above());
        if (this.stay++ < 100) {
            this.round(top.add(0.0, 5.0, 0.0), CIRCLE, 0.3);
            return;
        }
        this.glide(top, 0.3, 0.15, 15.0F);
        if (this.distanceToSqr(top) < 0.6 || this.onGround() && this.position().subtract(top).horizontalDistanceSqr() < 0.6) this.settle();
    }

    private void round(Vec3 center, double wide, double speed) {
        this.angle += speed / wide;
        this.glide(new Vec3(center.x + Math.cos(this.angle) * wide, center.y, center.z + Math.sin(this.angle) * wide), speed, 0.15, 14.0F);
    }

    // ---------------------------------------------------------------- a caça

    private void hunt(ServerLevel level, LivingEntity target) {
        if (this.tackle > 0) {
            this.tackle--;
            this.mark(SIDE, true);
            this.glide(target.getEyePosition().subtract(0.0, 0.6, 0.0), 0.8, 0.22, 30.0F);
            if (this.touches(target, 0.3)) this.reap(level, target);
            else if (this.tackle == 0) this.rise();
            return;
        }
        this.round(target.position().add(0.0, HEIGHT, 0.0), CIRCLE, 0.4);
        if (--this.dive <= 0 && this.isOpen(target.getEyePosition())) this.tackle = 60;
    }

    /** A bicada que pega leva uma alma, e ela o cura. */
    private void reap(ServerLevel level, LivingEntity target) {
        if (this.bite(level, target, 1.0F)) {
            this.setStore(Math.min(MOST_SOULS, this.store() + 1));
            this.heal(3.0F);
            Vec3 at = target.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 6, 0.3, 0.4, 0.3, 0.03);
        }
        this.rise();
    }

    private void rise() {
        this.tackle = 0;
        this.mark(SIDE, false);
        this.dive = 100 + this.random.nextInt(200);
        this.setDeltaMovement(this.getDeltaMovement().scale(0.3).add(0.0, 0.4, 0.0));
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.FLY, this.isAloft(), 1.0F, 5.0F);
        this.leans.toward(Lean.TACKLE, this.marked(SIDE), 1.0F, 5.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.flying = this.isAloft();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Perch", BlockPos.CODEC, this.perch);
        output.putBoolean("Aloft", this.isAloft());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.perch = input.read("Perch", BlockPos.CODEC).orElse(null);
        this.mark(ACTIVE, input.getBooleanOr("Aloft", false));
    }

    @Override
    protected @Nullable String lootName() {
        return this.hasHeart() ? "soul_vulture_heart" : null;
    }
}
