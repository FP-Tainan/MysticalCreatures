package net.mysticalcreatures.entity.ice;

import net.minecraft.util.Mth;

/**
 * O balanço atrasado da cauda e do corpo na curva: cada virada soma um ângulo, que espera um tempo e então volta devagar ao
 * lugar. Só o cliente usa.
 */
final class Sway {
    private float now, before;
    private int wait;

    /** Soma a virada deste tick, em graus; devolve se foi uma virada brusca. */
    boolean turn(float from, float to, float max, int delay, float back, float divisor, boolean settles) {
        this.before = this.now;
        float turned = from - to;
        if (turned != 0.0F && Math.abs(this.now) < max) this.now += Math.clamp(turned / divisor, -max, max);
        if (Math.abs(this.now) > back) {
            if (this.wait > delay) {
                this.now -= Math.signum(this.now) * back;
                if (Math.abs(this.now) < back) {
                    // a cauda do original para um pouco torta; o corpo volta reto
                    this.now = settles ? 0.0F : back;
                    this.wait = 0;
                }
            } else {
                this.wait++;
            }
        }
        return Math.abs(turned) > 15.0F;
    }

    float radians(float partialTick) {
        return Mth.lerp(partialTick, this.before, this.now) * Mth.DEG_TO_RAD;
    }
}
