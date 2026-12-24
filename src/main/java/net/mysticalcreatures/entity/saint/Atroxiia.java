package net.mysticalcreatures.entity.saint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.fangs.FangEffects;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Atroxiia, serpente das neves: anda erguido, congela a água em que pisa, crava a cauda como lança e faz o chão tremer duas vezes. */
public final class Atroxiia extends SaintDragon {
    private static final int DAZE = 60;

    public Atroxiia(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void arm() {
        for (MowzAnim swipe : new MowzAnim[] {MowzAnim.ATROXIIA_SWIPE_LEFT, MowzAnim.ATROXIIA_SWIPE_RIGHT}) this.learn(Move.strike(swipe, Move.Where.GROUND, 5.0, 25, 10).blow(13, 12.0, 6.0, 150.0, 0.6));
        for (MowzAnim slam : new MowzAnim[] {MowzAnim.ATROXIIA_SLAM_LEFT, MowzAnim.ATROXIIA_SLAM_RIGHT}) this.learn(Move.strike(slam, Move.Where.GROUND, 4.5, 60, 7).blow(10, 16.0, 5.5, 130.0, 0.8));
        this.learn(Move.strike(MowzAnim.ATROXIIA_DEVASTATING_SWEEP, Move.Where.GROUND, 7.0, 160, 5).blow(10, 13.0, 9.0, 360.0, 1.4));
        this.learn(Move.strike(MowzAnim.ATROXIIA_UNDERWATER_BITE, Move.Where.WATER, 5.0, 25, 10).blow(10, 10.0, 5.0, 140.0, 0.4));
        this.learn(Move.breath(MowzAnim.ATROXIIA_PRECISE_STRIKE, Move.Where.GROUND, 0.0, 5.0, 260, 4).blow(11, 10.0, 6.0, 110.0, 0.0).blow(45, 10.0, 6.0, 110.0, 0.0).blow(64, 10.0, 6.0, 110.0, 1.2));
        this.learn(Move.breath(MowzAnim.ATROXIIA_GUNGNIR_STAB, Move.Where.GROUND, 5.0, 14.0, 200, 6));
        this.learn(Move.breath(MowzAnim.ATROXIIA_SLITHER, Move.Where.GROUND, 10.0, 30.0, 300, 6).blows(22, 64, 5.0, 1.5, 360.0, 1.0));
        this.learn(Move.power(MowzAnim.ATROXIIA_HELHEIM_QUAKE1, Move.Where.GROUND, 0.0, 12.0, 600, 3));
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        switch (anim) {
            case ATROXIIA_GUNGNIR_STAB -> {
                if (tick == 8) this.surge(1.3);
                if (tick != 17) return;
                Vec3 from = this.position().add(0.0, 1.5, 0.0), way = this.ahead(14.0, 0.0, 1.5);
                for (LivingEntity other : this.pierce(level, from, way, 1.5, 28.0F, 1.0)) other.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), this);
                for (int i = 2; i < 14; i++) level.sendParticles(ParticleTypes.SNOWFLAKE, Mth.lerp(i / 14.0, from.x, way.x), from.y, Mth.lerp(i / 14.0, from.z, way.z), 8, 0.3, 0.3, 0.3, 0.05);
            }
            case ATROXIIA_SLITHER -> {
                if (tick >= 22 && tick <= 64) this.surge(0.75);
                if (tick > 22 && this.rider() == null && tick % 8 == 0) this.face(this.getTarget(), 25.0F);
            }
            case ATROXIIA_HELHEIM_QUAKE1 -> {
                if (tick == 18) this.quake(level, 20.0F);
            }
            case ATROXIIA_HELHEIM_QUAKE2 -> {
                if (tick == 14) this.quake(level, 12.0F);
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        super.onAnimEnd(level, anim);
        if (anim == MowzAnim.ATROXIIA_HELHEIM_QUAKE1) this.animate(MowzAnim.ATROXIIA_HELHEIM_QUAKE2);
    }

    /** O tremor atordoa quem está de pé no chão. */
    private void quake(ServerLevel level, float damage) {
        for (LivingEntity other : this.hit(level, damage, 13.0, 360.0F, 0.6)) {
            if (other.onGround() || other.isInWater()) other.addEffect(new MobEffectInstance(FangEffects.STUNNED, DAZE), this);
        }
        this.shake(level, 28.0F, 0.35F, 12, 12);
        BlockParticleOption snow = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
        for (int i = 0; i < 48; i++) {
            double angle = Math.PI * 2.0 * i / 48.0, far = 3.0 + i % 4 * 3.0;
            level.sendParticles(snow, this.getX() + Math.cos(angle) * far, this.getY() + 0.2, this.getZ() + Math.sin(angle) * far, 4, 0.3, 0.2, 0.3, 0.1);
        }
    }

    /** O arranque para a frente. */
    private void surge(double speed) {
        double yaw = Math.toRadians(this.yBodyRot);
        this.setDeltaMovement(-Math.sin(yaw) * speed, this.getDeltaMovement().y, Math.cos(yaw) * speed);
        this.needsSync = true;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (!this.isBaby() && this.onGround() && level.getGameRules().get(GameRules.MOB_GRIEFING)) this.freeze(level);
    }

    /** A água rasa em volta dos pés vira gelo fino, que derrete depois. */
    private void freeze(ServerLevel level) {
        BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
        int wide = Mth.ceil(this.getBbWidth() / 2.0F) + 1;
        BlockPos under = this.blockPosition().below();
        for (BlockPos pos : BlockPos.betweenClosed(under.offset(-wide, 0, -wide), under.offset(wide, 0, wide))) {
            if (level.getBlockState(pos) != Blocks.WATER.defaultBlockState() || !level.getBlockState(pos.above()).isAir() || !ice.canSurvive(level, pos)) continue;
            level.setBlockAndUpdate(pos, ice);
            level.scheduleTick(pos, Blocks.FROSTED_ICE, Mth.nextInt(this.random, 60, 120));
        }
    }
}
