package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.DreadItems;
import org.jspecify.annotations.Nullable;

/** O lich: guarda distância, ergue até cinco servos e, entre um e outro, manda uma caveira atrás da presa. */
public class DreadLich extends Dread {
    public static final int LOOKS = 5;
    private static final int MOST = 5, REST = 100;
    private static final double FAR = 15.0, NEAR = 7.0;
    private int rest = 40;
    private boolean summons = true;

    public DreadLich(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new Wary());
        this.roam(5, 0.8);
    }

    @Override
    protected boolean commands() {
        return true;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(LOOKS));
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(DreadItems.LICH_STAFF));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        return data;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (this.rest > 0) this.rest--;
        if (target == null || this.rest > 0 || !this.idle() || !this.getSensing().hasLineOfSight(target)) return;
        this.rest = REST;
        if (this.summons && host(level, this.getUUID(), this.position()) < MOST) {
            this.animate(MowzAnim.DREAD_SUMMON);
            this.cry("dread_lich_summon", 1.0F, 1.0F);
        } else {
            // o gesto do golpe: o cliente ergue o cajado
            level.broadcastEntityEvent(this, (byte) 4);
            Vec3 from = this.ahead(0.7, 0.0, this.getEyeHeight());
            DreadSkull.shoot(level, this, from, target.getBoundingBox().getCenter().subtract(from));
        }
        this.summons = !this.summons;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        if (anim != MowzAnim.DREAD_SUMMON || tick != 10) return;
        Vec3 at = spot(level, this, 5.0F);
        int roll = this.random.nextInt(100);
        call(level, roll < 50 ? "dread_thrall" : roll < 65 ? "dread_ghoul" : roll < 85 ? "dread_beast" : "dread_scuttler", at, this.random.nextFloat() * 360.0F, this, EntitySpawnReason.MOB_SUMMONED);
    }

    /** Um lugar de pé, à vista, a até tantos blocos de quem chama; na falta, os pés dele. */
    static Vec3 spot(ServerLevel level, Dread caller, float far) {
        for (int i = 0; i < 12; i++) {
            double angle = caller.getRandom().nextDouble() * Math.PI * 2.0, way = 2.0 + caller.getRandom().nextDouble() * (far - 2.0);
            BlockPos pos = BlockPos.containing(caller.getX() + Math.cos(angle) * way, caller.getY(), caller.getZ() + Math.sin(angle) * way);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos at = pos.above(dy);
                if (!level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP) || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                        || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) continue;
                if (Gaze.isWalledOff(caller, Vec3.atCenterOf(at))) break;
                return Vec3.atBottomCenterOf(at);
            }
        }
        return caller.position();
    }

    /** O fogo azul nas mãos erguidas. */
    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        super.showAnim(anim, tick);
        if (anim != MowzAnim.DREAD_SUMMON) return;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 hand = this.ahead(0.0, side * 0.7, 2.1);
            this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, hand.x + this.random.nextGaussian() * 0.05, hand.y, hand.z + this.random.nextGaussian() * 0.05, 0.0, 0.03, 0.0);
        }
    }

    /** Chega até ver a presa, recua quando ela se aproxima e, no meio-termo, anda de lado. */
    private final class Wary extends Goal {
        private int side = 1;

        Wary() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return DreadLich.this.getTarget() != null && DreadLich.this.getTarget().isAlive() && !DreadLich.this.isRising();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            DreadLich.this.getNavigation().stop();
            DreadLich.this.getMoveControl().strafe(0.0F, 0.0F);
        }

        @Override
        public void tick() {
            DreadLich self = DreadLich.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            self.getLookControl().setLookAt(target, 30.0F, 30.0F);
            double far = self.distanceTo(target);
            if (far > FAR || !self.getSensing().hasLineOfSight(target)) {
                if (self.tickCount % 10 == 0) self.getNavigation().moveTo(target, 1.0);
                return;
            }
            if (far < NEAR) {
                if (!self.getNavigation().isDone()) return;
                Vec3 away = DefaultRandomPos.getPosAway(self, 14, 5, target.position());
                if (away != null) {
                    self.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
                    return;
                }
            }
            if (!self.getNavigation().isDone() && far < NEAR + 3.0) return;
            self.getNavigation().stop();
            if (self.tickCount % 40 == 0 && self.random.nextBoolean() || self.horizontalCollision) this.side = -this.side;
            self.getMoveControl().strafe(0.0F, 0.35F * this.side);
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.STRAY_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.STRAY_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.STRAY_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.6F;
    }
}
