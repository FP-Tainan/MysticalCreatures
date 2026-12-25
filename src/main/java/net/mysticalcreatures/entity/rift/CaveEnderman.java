package net.mysticalcreatures.entity.rift;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/** O das cavernas: leva pedra e minério, some da claridade das tochas e, no sol, arde e procura um teto. */
public final class CaveEnderman extends RiftEnderman {
    private static final TagKey<Block> SPOILS = TagKey.create(Registries.BLOCK, MysticalCreatures.id("cave_enderman_holdable"));
    /** Mais claro que isto, ele não fica. */
    private static final int GLARE = 6;

    public CaveEnderman(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new RestrictSunGoal(this));
        this.goalSelector.addGoal(1, new FleeSunGoal(this, 1.0));
        this.goalSelector.addGoal(2, new FloatGoal(this));
        this.goalSelector.addGoal(3, new Freeze(this));
        this.goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0, 0.0F));
        this.lookAbout();
        this.anger();
    }

    @Override
    protected TagKey<Block> spoils() {
        return SPOILS;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 20 != 0) return;
        if (level.isBrightOutside() && level.canSeeSky(this.blockPosition())) {
            this.hurtServer(level, this.damageSources().onFire(), 1.0F);
            this.shelter(level);
        } else if (level.getBrightness(LightLayer.BLOCK, this.blockPosition()) > GLARE) {
            for (int i = 0; i < 64; i++) {
                if (!this.blink()) continue;
                this.setTarget(null);
                return;
            }
        }
    }

    /** Debaixo de um teto por perto, se houver um. */
    private void shelter(ServerLevel level) {
        if (!this.isAlive()) return;
        for (BlockPos pos : BlockPos.withinBoxByManhattanDistance(this.blockPosition().below(2), 5, 3, 5)) {
            if (pos.getY() > this.getBlockY() || level.canSeeSky(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) continue;
            Vec3 to = Vec3.atBottomCenterOf(pos), before = this.position();
            if (!level.noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(to))) continue;
            this.teleportTo(to.x, to.y, to.z);
            this.blinked(before);
            break;
        }
        this.getNavigation().stop();
    }
}
