package net.mysticalcreatures.entity.mowz;

import net.minecraft.util.Mth;

/** O ControlledAnimation do original: um contador que sobe e desce entre o repouso e a pose cheia, igual nos dois lados. */
final class Ramp {
    private final int span;
    private int time, before;
    private boolean falling;

    Ramp(int span) {
        this.span = span;
    }

    /** No começo do tick, antes de mexer: guarda onde estava, para o desenho passar de um ao outro. */
    void next() {
        this.before = this.time;
    }

    void step(int by) {
        this.falling = by < 0;
        this.time = Math.clamp(this.time + by, 0, this.span);
    }

    void toward(boolean full) {
        if (full ? this.time < this.span : this.time > 0) this.step(full ? 1 : -1);
    }

    int time() {
        return this.time;
    }

    int before() {
        return this.before;
    }

    float share() {
        return (float) this.time / this.span;
    }

    private float curve(float partialTick) {
        return Mth.sin(Mth.HALF_PI * Mth.lerp(partialTick, this.before, this.time) / this.span);
    }

    /** O caminho suave, de 0 a 1. */
    float smooth(float partialTick) {
        float curve = this.curve(partialTick);
        return curve * curve;
    }

    /** Quase nada até o fim da subida, e o caminho suave na volta: a diferença para {@link #smooth} é o arranque. */
    float late(float partialTick) {
        return this.falling ? this.smooth(partialTick) : (float) Math.pow(this.curve(partialTick), 10.0);
    }
}
