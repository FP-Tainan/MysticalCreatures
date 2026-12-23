package net.mysticalcreatures.entity.fangs;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** Quem flutua sem caminho nem peso, deslizando de ponto em ponto: o morcego maligno e o fantasma de fogo. */
abstract class Drifter extends FangCreature {
    private static final int ROAM_TICKS = 80;
    /** Para onde vai agora. */
    protected @Nullable Vec3 way;
    protected int wayTicks;

    Drifter(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    /** Desliza para o ponto: a velocidade vai se aproximando da pedida. */
    protected final void steer(@Nullable Vec3 to, double speed, double lerp) {
        if (to == null) return;
        Vec3 way = to.subtract(this.position());
        if (way.length() > 0.2) this.setDeltaMovement(this.getDeltaMovement().lerp(way.normalize().scale(speed), lerp));
    }

    /** O corpo inteiro aponta para lá, também na altura. */
    protected final void face(Vec3 to) {
        double dx = to.x - this.getX(), dy = to.y - this.getY(0.5), dz = to.z - this.getZ(), flat = Math.sqrt(dx * dx + dz * dz);
        if (flat * flat + dy * dy < 0.01) return;
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        this.setYRot(yaw);
        this.yBodyRot = this.yHeadRot = yaw;
        this.setXRot((float) (-Mth.atan2(dy, flat) * Mth.RAD_TO_DEG));
    }

    /** Já é hora de outro ponto? */
    protected final boolean lost(double near) {
        return --this.wayTicks <= 0 || this.way == null || this.position().distanceTo(this.way) < near;
    }

    /** Outro ponto em volta, na altura dada; dentro de parede não vale. */
    protected final void roam(double range, double height, double rise) {
        double x = this.getX() + (this.random.nextDouble() * 2.0 - 1.0) * range, z = this.getZ() + (this.random.nextDouble() * 2.0 - 1.0) * range;
        double y = Math.clamp(height + (this.random.nextDouble() * 2.0 - 1.0) * rise, this.level().getMinY() + 2.0, this.level().getMaxY() - 2.0);
        this.way = solid(this.level(), BlockPos.containing(x, y, z)) ? null : new Vec3(x, y, z);
        this.wayTicks = ROAM_TICKS;
    }

    @Override
    public boolean isFlying() {
        return !this.isNoAi();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Há bloco que segura um corpo aqui. */
    protected static boolean solid(Level level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}
