package net.mysticalcreatures.entity;

import net.minecraft.util.Mth;

/**
 * Anda um passo na direção de um valor. É a conta do jogo, que no 26.4 derruba o servidor quando vai do zero
 * negativo ao positivo (o zero negativo sai de qualquer giro para trás que termina no norte): somar zero o tira.
 */
public final class Nudge {
    private Nudge() {}

    public static float to(float now, float wanted, float step) {
        return Mth.approach(now + 0.0F, wanted + 0.0F, step);
    }

    /** O mesmo com ângulos, pelo lado mais curto. */
    public static float degrees(float now, float wanted, float step) {
        return Mth.approachDegrees(now + 0.0F, wanted + 0.0F, step);
    }
}
