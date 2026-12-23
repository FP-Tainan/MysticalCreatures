package net.mysticalcreatures.entity.prim;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** O cuspe do cuspidor de chamas: uma bola de fogo que se apaga em segundo e meio. */
public class FlameSpit extends SmallFireball {
    public static final int LIFE = 30;

    public FlameSpit(EntityType<? extends FlameSpit> type, Level level) {
        super(type, level);
    }

    FlameSpit(Level level, FlameSpewer owner, Vec3 way) {
        this(PrimEntities.FLAME_SPIT, level);
        this.setOwner(owner);
        this.setDeltaMovement(way.scale(0.1));
        this.accelerationPower = 0.1;
        this.setRot(owner.getYRot(), owner.getXRot());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            for (int i = 0; i < 2; i++) {
                this.level().addParticle(ParticleTypes.FLAME, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0.0, 0.0, 0.0);
            }
        } else if (this.tickCount > LIFE) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        // os cuspes da mesma rajada não se atrapalham
        if (this.level() instanceof ServerLevel && !(hit.getEntity() instanceof FlameSpewer)) super.onHitEntity(hit);
    }
}
