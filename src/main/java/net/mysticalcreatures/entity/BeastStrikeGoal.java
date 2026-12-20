package net.mysticalcreatures.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.mysticalcreatures.Kind;

/**
 * A perseguição das feras do Luminous Beasts: o MeleeAttackGoal do original (golpe a cada 20 ticks, ao alcance medido
 * entre os pés), que entrega o golpe à {@link Beast}. Com a trava de 30 ticks, a fera golpeia de fato a cada 40.
 */
final class BeastStrikeGoal extends MeleeAttackGoal {
    private final Creature creature;

    BeastStrikeGoal(Creature creature, Kind kind) {
        // o ent dourado larga o alvo que some de vista; os outros seguem
        super(creature, kind.chaseSpeed, kind.beast != Kind.Beast.GILDED);
        this.creature = creature;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (this.canPerformAttack(target) && this.creature.level() instanceof ServerLevel level) {
            this.resetAttackCooldown();
            this.creature.beastAttack(level, target);
        }
    }
}
