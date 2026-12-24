package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O soldado: de dia acompanha uma operária, de noite ronda os túneis. */
public class MyrmexSoldier extends Myrmex {
    private @Nullable MyrmexWorker ward;

    public MyrmexSoldier(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected int rank() {
        return 1;
    }

    /** A operária que ele escolta. */
    public final @Nullable MyrmexWorker ward() {
        return this.ward != null && this.ward.isAlive() && !this.ward.isRemoved() ? this.ward : null;
    }

    @Override
    protected void registerDuties() {
        this.goalSelector.addGoal(3, new Escort());
        this.goalSelector.addGoal(4, this.homecoming(1.0, () -> !this.isDaytime() || this.ward() == null));
        this.goalSelector.addGoal(6, this.stroll(0.8, () -> true));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return MyrmexSoldier.this.hive() == null && super.canUse();
            }
        });
    }

    /** Fica a poucos passos de uma operária que ninguém mais escolta. */
    private final class Escort extends Goal {
        Escort() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private boolean isFree(MyrmexWorker worker) {
            return worker.isGrown() && worker.isAlive() && MyrmexSoldier.this.isHiveMate(worker)
                    && MyrmexSoldier.this.level().getEntitiesOfClass(MyrmexSoldier.class, worker.getBoundingBox().inflate(24.0), other -> other != MyrmexSoldier.this && other.ward() == worker).isEmpty();
        }

        @Override
        public boolean canUse() {
            MyrmexSoldier self = MyrmexSoldier.this;
            if (self.getTarget() != null || self.getTradingPlayer() != null) return false;
            if (self.ward() == null) {
                self.ward = null;
                if (self.random.nextInt(reducedTickDelay(30)) != 0) return false;
                self.ward = self.level().getEntitiesOfClass(MyrmexWorker.class, self.getBoundingBox().inflate(24.0, 8.0, 24.0), this::isFree).stream()
                        .min(java.util.Comparator.comparingDouble(self::distanceToSqr)).orElse(null);
            }
            return self.ward() != null && self.distanceToSqr(self.ward()) > 25.0;
        }

        @Override
        public boolean canContinueToUse() {
            MyrmexSoldier self = MyrmexSoldier.this;
            return self.getTarget() == null && self.getTradingPlayer() == null && self.ward() != null && self.distanceToSqr(self.ward()) > 9.0;
        }

        @Override
        public void stop() {
            MyrmexSoldier.this.getNavigation().stop();
            // longe demais, ele a perde de vista
            if (MyrmexSoldier.this.ward() != null && MyrmexSoldier.this.distanceToSqr(MyrmexSoldier.this.ward()) > 900.0) MyrmexSoldier.this.ward = null;
        }

        @Override
        public void tick() {
            MyrmexSoldier self = MyrmexSoldier.this;
            if (self.ward() == null) return;
            self.getLookControl().setLookAt(self.ward(), 30.0F, 30.0F);
            if (self.tickCount % 10 <= 1) self.getNavigation().moveTo(self.ward(), 1.1);
        }
    }
}
