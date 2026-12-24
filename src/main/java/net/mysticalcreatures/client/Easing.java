package net.mysticalcreatures.client;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.util.Mth;

/**
 * As curvas de suavização do GeckoLib, que os quadros do Mowzie's Mobs usam. Nos modelos convertidos cada quadro traz a curva em número:
 * 0 é reta, 1 é a do Blockbench (catmull-rom), e daqui para cima {@code 2 + família * 3 + jeito} (entrando, saindo, ou as duas coisas).
 */
final class Easing {
    private static final int STEP = 100;

    private Easing() {}

    static AnimationChannel.Interpolation of(int code, float arg) {
        if (code == 0) return AnimationChannel.Interpolations.LINEAR;
        if (code == 1) return AnimationChannel.Interpolations.CATMULLROM;
        return (vec, delta, frames, from, to, scale) -> frames[from].postTarget().lerp(frames[to].preTarget(), curve(code, arg, delta), vec).mul(scale);
    }

    private static float curve(int code, float arg, float t) {
        if (code == STEP) return t >= 1.0F ? 1.0F : 0.0F;
        int family = (code - 2) / 3;
        return switch ((code - 2) % 3) {
            case 0 -> in(family, arg, t);
            case 1 -> 1.0F - in(family, arg, 1.0F - t);
            default -> t < 0.5F ? in(family, arg, t * 2.0F) / 2.0F : 1.0F - in(family, arg, (1.0F - t) * 2.0F) / 2.0F;
        };
    }

    private static float in(int family, float arg, float t) {
        return switch (family) {
            case 0 -> 1.0F - Mth.cos(t * Mth.HALF_PI);
            case 1 -> t * t;
            case 2 -> t * t * t;
            case 3 -> t * t * t * t;
            case 4 -> t * t * t * t * t;
            case 5 -> (float) Math.pow(2.0, 10.0 * (t - 1.0F));
            case 6 -> 1.0F - (float) Math.sqrt(1.0F - t * t);
            case 7 -> t * t * ((1.70158F * arg + 1.0F) * t - 1.70158F * arg);
            case 8 -> 1.0F - (float) Math.pow(Mth.cos(t * Mth.HALF_PI), 3.0) * Mth.cos(t * arg * Mth.PI);
            default -> t;
        };
    }
}
