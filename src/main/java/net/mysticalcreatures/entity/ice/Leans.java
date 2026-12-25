package net.mysticalcreatures.entity.ice;

import net.minecraft.util.Mth;

/** Os progressos de um bicho, com os do tick anterior ao lado para o desenho não andar aos pulos. */
public final class Leans {
    private final float[] now = new float[Lean.COUNT], before = new float[Lean.COUNT];

    /** Guarda os do tick que passou; chamado uma vez por tick, antes de mexer neles. */
    public void begin() {
        System.arraycopy(this.now, 0, this.before, 0, this.now.length);
    }

    /** Sobe até {@code top} enquanto {@code on}, e desce até zero quando não. */
    public float toward(Lean lean, boolean on, float step, float top) {
        float value = this.now[lean.ordinal()];
        value = on ? Math.min(top, value + step) : Math.max(0.0F, value - step);
        return this.now[lean.ordinal()] = value;
    }

    /** Põe o progresso de uma vez, sem caminho. */
    public void set(Lean lean, float value) {
        this.now[lean.ordinal()] = this.before[lean.ordinal()] = value;
    }

    public float get(Lean lean) {
        return this.now[lean.ordinal()];
    }

    public void copyTo(float[] out, float partialTick) {
        for (int i = 0; i < out.length; i++) out[i] = Mth.lerp(partialTick, this.before[i], this.now[i]);
    }
}
