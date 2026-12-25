package net.mysticalcreatures.entity.rift;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.alex.Liquid;
import org.jspecify.annotations.Nullable;

/** O dos corais vive na água: nada atrás de quem o encarou e, fora dela, seca, procura água por perto e, sem achar, vai morrendo. */
public final class CoralEnderman extends RiftEnderman {
    /** Aguenta tanto tempo no seco; a partir de um pouco antes, se teleporta para a água. */
    private static final int BREATH = 300, THIRSTY = 280, PARCHED = 320;
    private int dry, rest;
    private @Nullable Vec3 course;

    public CoralEnderman(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new Freeze(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false) {
            @Override
            public boolean canUse() {
                return !CoralEnderman.this.isInWater() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !CoralEnderman.this.isInWater() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(7, new RandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !CoralEnderman.this.isInWater() && super.canUse();
            }
        });
        this.lookAbout();
        this.anger();
    }

    @Override
    protected boolean floats() {
        return this.isInWater();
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
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this);
    }

    /** Só some com raiva ou com sede. */
    @Override
    protected boolean mayBlink() {
        return this.isAngry() || this.dry >= THIRSTY;
    }

    /** Há quanto tempo está no seco. */
    public int dryness() {
        return this.dry;
    }

    @Override
    protected String pose() {
        return this.isInWater() ? "swim" : super.pose();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        if (!this.isInWater()) {
            this.wither(level);
            return;
        }
        this.dry = 0;
        LivingEntity target = this.getTarget();
        if (target == null) {
            this.drift();
            return;
        }
        this.course = null;
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (target instanceof Player player && this.distanceToSqr(player) <= this.breed().sight && this.isGlaredBy(player)) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.6));
            return;
        }
        this.glide(target.position().add(0.0, (target.getBbHeight() - this.getBbHeight()) * 0.5, 0.0), 0.3, 0.12, 15.0F);
        if (this.rest > 0 || !this.touches(target, 0.6) || !this.hasLineOfSight(target)) return;
        this.rest = 20;
        this.doHurtTarget(level, target);
    }

    private void drift() {
        if (this.course == null || this.course.distanceToSqr(this.position()) < 2.0 || this.horizontalCollision || this.random.nextInt(120) == 0) this.course = Liquid.course(this, 10.0, 5.0);
        if (this.course != null) this.glide(this.course, 0.1, 0.06, 8.0F);
    }

    private void wither(ServerLevel level) {
        this.dry++;
        if (this.dry >= THIRSTY && this.dry % 20 == 0 && !this.toWater(level)) for (int i = 0; i < 64; i++) if (this.blink()) break;
        if (this.dry < PARCHED) return;
        this.dry = BREATH;
        this.hurtServer(level, this.damageSources().drown(), 2.0F);
    }

    private boolean toWater(ServerLevel level) {
        for (int i = 0; i < 100; i++) {
            BlockPos pos = this.blockPosition().offset(this.random.nextInt(30) - 15, 2 - this.random.nextInt(8), this.random.nextInt(30) - 15);
            if (!level.getFluidState(pos).is(FluidTags.WATER) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
            Vec3 before = this.position();
            this.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            this.blinked(before);
            return true;
        }
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.dry > 0) output.putInt("Dry", this.dry);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.dry = input.getIntOr("Dry", 0);
    }
}
