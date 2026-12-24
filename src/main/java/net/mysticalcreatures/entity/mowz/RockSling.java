package net.mysticalcreatures.entity.mowz;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** As três pedras que o cajado geomante tira do chão: rodam no ar por um instante e partem para onde se olhava. */
public class RockSling extends Boulder {
    private @Nullable Vec3 way;

    public RockSling(EntityType<? extends RockSling> type, Level level) {
        super(type, level);
    }

    /** Três pedras em leque, do bloco para onde se olha, ou de terra. */
    public static void cast(ServerLevel level, Player player) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(5.0)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        BlockState state = level.getBlockState(hit.getBlockPos());
        for (int i = -1; i <= 1; i++) {
            Vec3 at = new Vec3(0.0, 1.0, 2.5).yRot((float) Math.toRadians(45.0 * i - player.getYRot())).add(player.position());
            RockSling rock = new RockSling(MowzEntities.ROCK_SLING, level);
            rock.shaped(player, state, Tier.SMALL, at);
            rock.way = player.getViewVector(1.0F).multiply(1.0, 0.9, 1.0);
            if (rock.fits(level)) level.addFreshEntity(rock);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isRemoved() || !(this.level() instanceof ServerLevel)) return;
        if (this.way != null && this.tickCount > 15 + this.random.nextInt(10)) {
            Vec3 way = this.way.normalize();
            this.launch(way.multiply(2.0 + this.random.nextFloat() / 5.0, 2.0, 2.0 + this.random.nextFloat() / 5.0));
        }
        if (this.tickCount > 45) this.discard();
    }

    @Override
    protected float damage() {
        return 3.0F;
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        return size(Tier.SMALL).makeBoundingBox(at);
    }

    @Override
    protected void lift() {}

    @Override
    protected void findRiders() {}

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return false;
    }
}
