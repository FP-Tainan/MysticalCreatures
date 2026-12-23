package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O cuspidor de chamas: boia na lava e dispara rajadas de nove cuspes; fora dela agoniza, na água mais ainda. */
public class FlameSpewer extends PrimCreature {
    /** Ticks para carregar, o alcance em blocos e a marca de quem está frio: abaixo dela a pele acende e nada o fere. */
    public static final int CHARGE = 100, RANGE = 24, COLD = 10;
    private static final EntityDataAccessor<Integer> HEAT = SynchedEntityData.defineId(FlameSpewer.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIGNAL = SynchedEntityData.defineId(FlameSpewer.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DANGER = SynchedEntityData.defineId(FlameSpewer.class, EntityDataSerializers.BOOLEAN);

    public FlameSpewer(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.LAVA, 0.0F);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.setPathfindingMalus(PathType.FIRE, 0.0F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HEAT, COLD);
        builder.define(SIGNAL, 0.0F);
        builder.define(DANGER, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Spew(this));
        this.goalSelector.addGoal(2, new BackToLava(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public int heat() {
        return this.entityData.get(HEAT);
    }

    void setHeat(int heat) {
        this.entityData.set(HEAT, heat);
    }

    public float signal() {
        return this.entityData.get(SIGNAL);
    }

    void setSignal(float signal) {
        this.entityData.set(SIGNAL, Math.clamp(signal, 0.0F, 0.4F));
    }

    /** Aceso ou cuspindo, nada o fere. */
    public boolean isSpewing() {
        return this.heat() < COLD || this.signal() > 0.0F;
    }

    @Override
    public void aiStep() {
        if (this.isEffectiveAi()) {
            if (this.isInLava() || this.isInWater()) {
                boolean deep = !this.level().getFluidState(BlockPos.containing(this.getX(), this.getY() + 0.5, this.getZ())).isEmpty();
                this.setDeltaMovement(this.getDeltaMovement().x, deep ? 0.1 : 0.0, this.getDeltaMovement().z);
            }
            if (this.level() instanceof ServerLevel level) this.suffer(level);
        }
        super.aiStep();
    }

    private void suffer(ServerLevel level) {
        if (this.isInWater()) {
            if (this.tickCount % 15 == 0) super.hurtServer(level, this.damageSources().drown(), 4.0F);
        } else if (!this.isInLava() && this.tickCount % 25 == 0) {
            super.hurtServer(level, this.damageSources().drown(), 1.0F);
            if (this.onGround()) {
                Vec3 ahead = this.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().scale(0.25);
                this.setDeltaMovement(ahead.x, 0.4, ahead.z);
                this.needsSync = true;
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isSpewing() && source.getEntity() != null) return false;
        return super.hurtServer(level, source, damage);
    }

    void spit(ServerLevel level, LivingEntity target) {
        double y = this.getY() + this.getBbHeight() / 2.0F;
        double spread = 0.02 * Math.sqrt(this.distanceTo(target) * 0.1);
        Vec3 way = new Vec3(target.getX() - this.getX() + this.random.nextGaussian() * spread, target.getY(0.5) + 0.25 - y - this.random.nextGaussian() * spread, target.getZ() - this.getZ() + this.random.nextGaussian() * spread);
        FlameSpit spit = new FlameSpit(level, this, way.normalize());
        spit.setPos(this.getX(), y - 0.5, this.getZ());
        level.addFreshEntity(spit);
        this.playSound(SoundEvents.BLAZE_SHOOT, 1.0F, this.getVoicePitch());
    }

    /** O que ele deixa salta da lava para a margem, na direção de quem o matou. */
    @Override
    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, net.minecraft.world.item.ItemStack stack, Vec3 offset) {
        ItemEntity item = super.spawnAtLocation(level, stack, offset.add(0.0, 1.5, 0.0));
        LivingEntity killer = this.getKillCredit();
        if (item != null && killer != null) {
            Vec3 way = killer.position().subtract(this.position());
            item.setDeltaMovement(way.x / 18.0, Math.max(0.0, way.y / 18.0) + 0.5, way.z / 18.0);
            item.setPermanentlyInvulnerable(true);
        }
        return item;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return primSound("flame_spewer_idle");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SQUID_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SQUID_DEATH;
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.reach = this.signal();
        look.danger = this.entityData.get(DANGER);
        look.charge = Math.clamp((COLD - this.heat()) / 10.0F, 0.0F, 1.0F);
        look.glow("prim/flame_spewer_lava", 0xFFFFFF | (int) (look.charge * 255.0F) << 24);
    }

    /** Carrega cem ticks, esquentando na segunda metade, e solta uma rajada de nove; fora da lava só morde quem encostar. */
    private static final class Spew extends Goal {
        private final FlameSpewer mob;
        private int heat, time;
        private boolean bursting;

        Spew(FlameSpewer mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            // seco e longe da presa, voltar para a lava vem primeiro
            return huntable(this.mob.getTarget()) && (this.mob.isInLava() || this.mob.distanceToSqr(this.mob.getTarget()) < 5.0);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.heat = COLD;
            this.time = CHARGE;
            this.bursting = false;
            this.mob.getNavigation().stop();
        }

        @Override
        public void stop() {
            this.mob.setSignal(0.0F);
            this.mob.setHeat(COLD);
            this.mob.entityData.set(DANGER, false);
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null || !(this.mob.level() instanceof ServerLevel level)) return;
            this.time--;
            boolean lava = this.mob.isInLava(), sees = this.mob.getSensing().hasLineOfSight(target);
            double distance = this.mob.distanceToSqr(target);
            float signal = this.mob.signal();
            if (!this.bursting && lava && sees) {
                this.heat = Math.max(0, this.time) * 2 / 10;
                if (this.time <= 3) signal += 0.05F;
            }
            this.mob.entityData.set(DANGER, distance < 5.0 && !lava);
            if (distance < 5.0 && !lava) {
                if (this.time <= 0) {
                    this.time = 20;
                    this.mob.doHurtTarget(level, target);
                }
            } else if (lava && distance < RANGE * RANGE) {
                if (this.time <= 0) {
                    this.heat++;
                    signal -= 0.05F;
                    this.bursting = this.heat <= COLD;
                    this.time = this.heat == 1 ? 30 : this.bursting ? 3 : CHARGE;
                    if (this.heat > 1) this.mob.spit(level, target);
                    if (!this.bursting) this.heat = COLD;
                }
            } else if (lava && sees) {
                // de longe, vem boiando
                Vec3 drift = target.position().subtract(this.mob.position()).scale(0.01);
                this.mob.setDeltaMovement(drift.x, this.mob.getDeltaMovement().y, drift.z);
            }
            this.mob.getLookControl().setLookAt(target, 10.0F, 10.0F);
            this.mob.setSignal(signal);
            this.mob.setHeat(this.heat);
        }
    }

    /** Fora da lava, procura um poço aberto onde caiba. */
    private static final class BackToLava extends MoveToBlockGoal {
        BackToLava(FlameSpewer mob) {
            super(mob, 0.7, 25, 4);
        }

        @Override
        public boolean canUse() {
            return !this.mob.isInLava() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !this.mob.isInLava() && super.canContinueToUse();
        }

        @Override
        protected int nextStartTick(net.minecraft.world.entity.PathfinderMob mob) {
            return 20;
        }

        @Override
        protected boolean isValidTarget(LevelReader level, BlockPos pos) {
            if (!level.getFluidState(pos).is(FluidTags.LAVA) || !level.isEmptyBlock(pos.above())) return false;
            for (Direction side : Direction.Plane.HORIZONTAL) if (!level.getFluidState(pos.relative(side)).is(FluidTags.LAVA)) return false;
            return true;
        }
    }
}
