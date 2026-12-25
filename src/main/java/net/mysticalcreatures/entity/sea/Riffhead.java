package net.mysticalcreatures.entity.sea;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;

/** O riffhead: um recife que nada. Não faz mal a ninguém, e o canto dele se ouve de longe. */
public final class Riffhead extends SeaCreature {
    /** O corpo pende sete blocos abaixo da caixa dele. */
    private static final double HANGS = 8.0;

    public Riffhead(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Glide());
    }

    @Override
    protected float turn() {
        return 2.0F;
    }

    @Override
    protected boolean tilts() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected float getSoundVolume() {
        return 2.5F;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }

    @Override
    protected String pose() {
        return this.isInWater() ? "swim" : "idle";
    }

    /** Vai devagar de um ponto a outro, com lugar para o corpo pendurado. */
    private final class Glide extends Goal {
        private @Nullable Vec3 to;
        private int left;

        Glide() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Riffhead self = Riffhead.this;
            if (!self.isInWater()) return false;
            for (int i = 0; i < 6; i++) {
                Vec3 at = self.position().add(Vec3.directionFromRotation(0.0F, self.getYRot() + (self.random.nextFloat() - 0.5F) * (90.0F + i * 50.0F)).scale(12.0 + self.random.nextInt(14)));
                if (!self.level().isLoaded(BlockPos.containing(at)) || !self.isWater(BlockPos.containing(at))) continue;
                double top = self.surface(at) - self.getBbHeight() - 3.0, low = self.floor(at, 32) + HANGS;
                if (top < low) continue;
                this.to = new Vec3(at.x, Math.max(low, Math.min(top, at.y + self.random.nextInt(9) - 4)), at.z);
                this.left = 600;
                return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return this.to != null && this.left > 0 && Riffhead.this.isInWater() && !Riffhead.this.horizontalCollision && Riffhead.this.distanceToSqr(this.to) > 6.0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.left--;
            if (this.to != null) Riffhead.this.moveControl.setWantedPosition(this.to.x, this.to.y, this.to.z, 1.0);
        }
    }
}
