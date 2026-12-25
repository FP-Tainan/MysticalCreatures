package net.mysticalcreatures.entity.sea;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;

/** A água-viva: não vê, não caça, só pulsa à deriva; quem encosta nela leva a queimadura e o choque. */
public final class Cnidaria extends SeaCreature {
    private static final int PULSE = 80;
    private float course;

    public Cnidaria(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {}

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.isInWater()) this.drift();
        if (this.tickCount % 10 != 0) return;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.15), other -> other.isAlive() && !other.is(ELECTRIC) && !(other instanceof SeaCreature)
                && !(other instanceof Player player && (player.isCreative() || player.isSpectator())))) if (this.bite(level, other, 1.0F)) SeaEffects.shock(other, 60, 0, this);
    }

    /** Um empurrão por pulsada, para cima quando está perto do fundo e para baixo quando encosta na tona. */
    private void drift() {
        int beat = Math.floorMod(this.tickCount + this.getId() * 7, PULSE);
        if (beat == 0) this.course += (this.random.nextFloat() - 0.5F) * 90.0F;
        boolean low = this.floor(this.position(), 4) > this.getY() - 3.0, high = this.surface(this.position()) - this.getBbHeight() < this.getY() + 1.0;
        double up = beat < 16 ? high ? -0.002 : low ? 0.012 : 0.007 : high ? -0.004 : -0.0022;
        Vec3 way = Vec3.directionFromRotation(0.0F, this.course).scale(beat < 16 ? 0.004 : 0.0);
        this.addDeltaMovement(new Vec3(way.x, up, way.z));
        this.yBodyRot = this.yHeadRot = Mth.rotLerp(0.02F, this.yBodyRot, this.course);
        this.setYRot(this.yBodyRot);
    }

    @Override
    protected String pose() {
        return this.isInWater() ? "swim" : "idle";
    }

    @Override
    protected boolean tilts() {
        return false;
    }

    @Override
    protected boolean flops() {
        return false;
    }
}
