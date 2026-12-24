package net.mysticalcreatures.entity.ice;

import java.util.Arrays;

/** O que as criaturas do Ice and Fire contam ao desenho além do que todo bicho animado conta. */
public final class IceLook {
    /** Os progressos do momento, na ordem de {@link Lean}. */
    public final float[] leans = new float[Lean.COUNT];
    public boolean baby, flying, hovering, onGround = true, inWater, saddled, ridden, chested, male = true, blink;
    public int variant, armor;
    /** Há quantos ticks o chão sumiu debaixo dele. */
    public int air;
    /** O balanço atrasado da cauda e o tombo do corpo na curva, em radianos. */
    public float tail, roll;
    /** O giro do corpo com o olhar, no voo (o anfíptero embica). */
    public float pitch;
    /** O tamanho do corpo; 1 = o do modelo. */
    public float size = 1.0F;
    /** A camada colorida do hipocampo com nome de arco-íris: 0 = sem. */
    public int rainbow;
    public final DragonLook dragon = new DragonLook();

    public float lean(Lean lean) {
        return this.leans[lean.ordinal()];
    }

    void reset() {
        Arrays.fill(this.leans, 0.0F);
        this.baby = this.flying = this.hovering = this.inWater = this.saddled = this.ridden = this.chested = this.blink = false;
        this.onGround = this.male = true;
        this.variant = this.armor = this.air = this.rainbow = 0;
        this.tail = this.roll = this.pitch = 0.0F;
        this.size = 1.0F;
        this.dragon.reset();
    }
}
