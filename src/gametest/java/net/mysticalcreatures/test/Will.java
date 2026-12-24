package net.mysticalcreatures.test;

import net.minecraft.world.entity.Mob;
import net.mysticalcreatures.mixin.MobAccessor;

/** A vontade própria de quem está em prova. */
final class Will {
    private Will() {}

    /**
     * Tira as metas e também as buscas de alvo. O {@code removeFreeWill} do jogo deixa as buscas, e de vez em quando a criatura
     * trocava o alvo que a prova lhe deu por alguém da arena ao lado.
     */
    static void remove(Mob mob) {
        mob.removeFreeWill();
        ((MobAccessor) mob).mysticalcreatures$targetSelector().removeAllGoals(goal -> true);
    }
}
