package net.mysticalcreatures.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.AirAndWaterRandomPos;
import net.minecraft.world.entity.ai.util.AirRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O que o fogo-fátuo faz no ar (Legendary Creatures): foge do jogador e passeia sem subir nem descer demais. */
final class WispGoals {
    private WispGoals() {}

    /**
     * Foge do jogador mais próximo (fora do criativo) que esteja a até 40 blocos de lado e 15 de altura: voa para um ponto
     * longe dele, e acelera quando ele chega a menos de 7 blocos.
     */
    static final class Flee extends Goal {
        private static final double NEAR_SQR = 7.0 * 7.0;
        private final Creature wisp;
        private @Nullable Player toAvoid;
        private @Nullable Path path;

        Flee(Creature wisp) {
            this.wisp = wisp;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            this.toAvoid = null;
            double best = Double.MAX_VALUE;
            for (Player player : this.wisp.level().getEntitiesOfClass(Player.class, this.wisp.getBoundingBox().inflate(40.0, 15.0, 40.0),
                    player -> player.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player))) {
                double distance = this.wisp.distanceToSqr(player);
                if (distance < best) {
                    best = distance;
                    this.toAvoid = player;
                }
            }
            if (this.toAvoid == null) return false;
            Vec3 away = this.wisp.position().subtract(this.toAvoid.position());
            Vec3 target = AirAndWaterRandomPos.getPos(this.wisp, 20, 3, 0, away.x, away.z, Math.PI / 2.0);
            if (target == null || this.toAvoid.distanceToSqr(target) < this.toAvoid.distanceToSqr(this.wisp)) return false;
            this.path = this.wisp.getNavigation().createPath(target.x, target.y, target.z, 0);
            return this.path != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.wisp.getNavigation().isDone();
        }

        @Override
        public void start() {
            this.wisp.getNavigation().moveTo(this.path, 1.0);
        }

        @Override
        public void stop() {
            this.toAvoid = null;
        }

        @Override
        public void tick() {
            if (this.toAvoid != null) this.wisp.getNavigation().setSpeedModifier(this.wisp.distanceToSqr(this.toAvoid) < NEAR_SQR ? 1.7 : 1.0);
        }
    }

    /** Passeio pelo ar para a frente: desce quando está a mais de 15 blocos do chão e sobe quando está a 3 ou menos. */
    static final class Wander extends RandomStrollGoal {
        Wander(Creature wisp) {
            super(wisp, 1.0, 10);
        }

        @Override
        protected @Nullable Vec3 getPosition() {
            int ground = this.mob.level().getHeight(Heightmap.Types.WORLD_SURFACE, this.mob.getBlockX(), this.mob.getBlockZ());
            double above = this.mob.getY() - ground;
            int lift = above > 15.0 ? -4 : above <= 3.0 ? 4 : 0;
            Vec3 ahead = this.mob.position().add(this.mob.getViewVector(0.0F));
            return AirRandomPos.getPosTowards(this.mob, 10, 6, lift, ahead, Math.PI / 2.0);
        }
    }
}
