package net.mysticalcreatures.entity.mowz;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.fangs.FangEffects;

/** O sopro de gelo do Frostmaw, e o do cristal na mão de um jogador: um cone de dez blocos que fere, congela quem fica nele e a água por onde passa. */
public class IceBreath extends MagicEffect {
    private static final double RANGE = 10.0;
    private static final float HALF_ARC = 22.5F;
    private static final int WARM_UP = 10, LIFE = 65;
    /** O frio de cada baforada: em cinco delas a presa vira gelo, já contando o que o corpo esquenta entre uma e outra. */
    static final int CHILL = 45, STUCK = 50;

    public IceBreath(EntityType<? extends IceBreath> type, Level level) {
        super(type, level);
    }

    public static IceBreath of(LivingEntity caster) {
        IceBreath breath = new IceBreath(MowzEntities.ICE_BREATH, caster.level());
        breath.setCaster(caster);
        breath.follow(caster);
        return breath;
    }

    /** Sai da boca do Frostmaw, ou da frente de quem segura o cristal. */
    private void follow(LivingEntity caster) {
        Vec3 at = caster instanceof Frostmaw frostmaw ? frostmaw.mouth() : new Vec3(caster.getX(), caster.getEyeY() - 0.5, caster.getZ());
        this.setPos(at);
        this.setYRot(caster.getYHeadRot());
        this.setXRot(caster.getXRot() + (caster instanceof Frostmaw ? 10.0F : 0.0F));
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity caster = this.caster();
        if (this.level() instanceof ServerLevel level) {
            boolean player = caster instanceof Player;
            if (caster == null || !caster.isAlive() || FangEffects.helpless(caster) || player && !caster.isUsingItem() || !player && this.tickCount > LIFE
                    || caster instanceof Frostmaw frostmaw && frostmaw.anim() != MowzAnim.FROST_ICE_BREATH) {
                this.discard();
                return;
            }
            this.follow(caster);
            if (this.tickCount == 1) this.sound("frostmaw.icebreathstart", 1.0F, 0.6F);
            if (this.tickCount % 12 == 1) this.sound("frostmaw.icebreath", 1.2F, 1.0F);
            if (this.tickCount > WARM_UP) {
                this.bite(level, caster);
                this.freezeWater(level);
            }
        } else {
            if (caster != null) this.follow(caster);
            this.show();
        }
    }

    private boolean inCone(Vec3 to) {
        Vec3 way = to.subtract(this.position());
        if (way.lengthSqr() > RANGE * RANGE) return false;
        double flat = way.horizontalDistance();
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(way.z, way.x)) - 90.0F - this.getYRot()), pitch = Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(way.y, flat)) + this.getXRot());
        return Math.abs(yaw) <= HALF_ARC && Math.abs(pitch) <= HALF_ARC;
    }

    private void bite(ServerLevel level, LivingEntity caster) {
        for (Entity other : this.near(Entity.class, RANGE, other -> !(other instanceof ItemEntity) && !(other instanceof MagicEffect) && other != caster && !(other instanceof EnderDragon)
                && !other.is(EntityTypeTags.IMMUNE_TO_FREEZING))) {
            boolean close = caster instanceof Frostmaw && this.distanceTo(other) <= 2.0F;
            if (!close && !this.inCone(new Vec3(other.getX(), other.getY(0.5), other.getZ())) || !this.reaches(other)) continue;
            if (!other.hurtServer(level, this.damageSources().freeze(), 1.0F) || !(other instanceof LivingEntity living)) continue;
            living.setDeltaMovement(living.getDeltaMovement().multiply(0.25, 1.0, 0.25));
            FangEffects.frost(living, CHILL, STUCK);
        }
    }

    /** A flor da água no cone vira gelo por sete segundos. */
    private void freezeWater(ServerLevel level) {
        List<BlockPos> water = new ArrayList<>();
        BlockPos here = this.blockPosition();
        int reach = (int) RANGE;
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-reach, -reach, -reach), here.offset(reach, reach, reach))) {
            if (level.getBlockState(pos).is(Blocks.WATER) && level.getBlockState(pos.above()).isAir() && this.inCone(Vec3.atLowerCornerOf(pos))) water.add(pos.immutable());
        }
        BlockSwap.swap(level, water, Blocks.ICE.defaultBlockState(), 140);
    }

    private void show() {
        float yaw = (float) Math.toRadians(-this.getYRot()), pitch = (float) Math.toRadians(-this.getXRot());
        double x = Math.sin(yaw) * Math.cos(pitch), y = Math.sin(pitch), z = Math.cos(yaw) * Math.cos(pitch);
        if (this.tickCount % 8 == 0) this.level().addAlwaysVisibleParticle(Puff.ring(0xFFFFFF, 40.0, 27).facing(yaw, -pitch), true, this.getX(), this.getY(), this.getZ(), 0.5 * x, 0.5 * y, 0.5 * z);
        for (int i = 0; i < 6; i++) {
            // os flocos abrem em volta do jato
            double open = 0.12 * this.random.nextDouble(), turn = this.random.nextDouble() * Math.PI * 2.0;
            this.level().addParticle(Puff.snow(37).moving(1.0, 0.0, 0.0), this.getX(), this.getY(), this.getZ(), 0.56 * x + Math.cos(turn) * open * z, 0.56 * y + Math.sin(turn) * open, 0.56 * z - Math.cos(turn) * open * x);
        }
        for (int i = 0; i < 5; i++) {
            double spread = 0.175;
            float white = 0.75F + this.random.nextFloat() * 0.15F;
            this.level().addAlwaysVisibleParticle(Puff.cloud(Puff.rgb(white, white, 1.0), 10.0 + this.random.nextFloat() * 20.0, 40, true).moving(1.0, 0.0, 0.0), true, this.getX(), this.getY(), this.getZ(),
                    0.28 * x + 0.5 * spread * (this.random.nextFloat() * 2.0 - 1.0) * Math.sqrt(1.0 - x * x), 0.28 * y + 0.5 * spread * (this.random.nextFloat() * 2.0 - 1.0) * Math.sqrt(1.0 - y * y),
                    0.28 * z + 0.5 * spread * (this.random.nextFloat() * 2.0 - 1.0) * Math.sqrt(1.0 - z * z));
        }
    }
}
