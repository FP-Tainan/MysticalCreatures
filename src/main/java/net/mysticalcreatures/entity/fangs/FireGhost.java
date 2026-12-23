package net.mysticalcreatures.entity.fangs;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;

/** O fantasma de fogo: vaga rente ao chão e, com alvo, atravessa paredes e põe fogo em quem toca. */
public class FireGhost extends Drifter {
    static final double REACH = 1.8, HOVER = 1.2;

    public FireGhost(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void tickMind(ServerLevel level) {
        LivingEntity target = this.getTarget();
        boolean angry = target != null && target.isAlive();
        this.setRunning(angry);
        // preso numa parede ao perder o alvo, continua atravessando até sair
        this.noPhysics = angry || !level.noCollision(this, this.getBoundingBox().deflate(0.05));
        if (angry) {
            this.way = new Vec3(target.getX(), target.getY(0.5), target.getZ());
            this.face(this.way);
            if (this.distanceTo(target) <= REACH) {
                if (this.strike(level, target)) target.igniteForSeconds(5.0F);
            } else if (this.hurtTime == 0) {
                this.steer(this.way, 0.2, 0.18);
            }
            return;
        }
        double hover = this.groundY() + HOVER + Mth.sin(this.tickCount * 0.08F) * 0.4;
        if (this.lost(1.5)) this.roam(10.0, hover, 1.0);
        if (this.way != null) {
            this.face(this.way);
            this.steer(this.way, 0.14, 0.1);
        }
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, (hover - this.getY()) * 0.06, 0.0));
        if (this.onGround()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.12, 0.0));
            this.way = null;
        }
    }

    private double groundY() {
        BlockPos pos = this.blockPosition();
        for (int dy = 0; dy <= 12; dy++) if (!this.level().getBlockState(pos.below(dy)).isAir()) return pos.getY() - dy + 1.0;
        return this.getY() - HOVER;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD.value();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WARDEN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WARDEN_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.3F;
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        look.headLook = false;
        look.size = 1.5F;
        double pace = Math.sqrt(Mth.square(this.getX() - this.xo) + Mth.square(this.getZ() - this.zo));
        look.pose = this.isRunning() ? "run" : pace > 0.05 ? "walk" : "idle";
        look.glow = this.isRunning();
        if (look.glow) look.texture = "fangs/angry_fire_ghost";
    }
}
