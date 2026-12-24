package net.mysticalcreatures.entity.saint;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/** O caminho dos corpos muito largos: conta com no máximo três blocos de largura, senão nenhum lugar serve e a conta não acaba. */
final class SaintWay extends GroundPathNavigation {
    SaintWay(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new Narrow();
        return new PathFinder(this.nodeEvaluator, Math.min(maxVisitedNodes, 1024));
    }

    private static final class Narrow extends WalkNodeEvaluator {
        @Override
        public void prepare(PathNavigationRegion level, Mob entity) {
            super.prepare(level, entity);
            this.entityWidth = this.entityDepth = Math.clamp(this.entityWidth, 1, 3);
            this.entityHeight = Math.clamp(this.entityHeight, 1, 4);
        }
    }
}
