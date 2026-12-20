package net.mysticalcreatures.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jspecify.annotations.Nullable;

/**
 * As criaturas do mod são todas {@code Monster} por dentro, e os golens caçam todo monstro. Aqui eles só caçam as que
 * eram monstros no original e não foram domadas.
 */
public final class Golems {
    private Golems() {}

    /** Os golens deixam esta em paz. */
    public static boolean spares(LivingEntity target) {
        return target instanceof Creature creature && (!creature.kind().enemy || creature.isTame());
    }

    public static TargetingConditions.Selector spare(TargetingConditions.@Nullable Selector selector) {
        return (target, level) -> !spares(target) && (selector == null || selector.test(target, level));
    }
}
