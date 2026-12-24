package net.mysticalcreatures.entity.ice;

import net.minecraft.world.phys.Vec3;

/** O que só os dragões contam ao desenho. */
public final class DragonLook {
    /** A idade em cinco fases, a cor e as quatro peças da armadura (quatro bits cada). */
    public int stage = 1, gear;
    public boolean skeletal, asleep, corpse, breathing, blowing;
    /** Em que tick estão os ciclos do andar (0 a 39), do bater de asas (0 a 58) e do nado (0 a 48). */
    public int walk, flap, swim;
    /** O tick quebrado do momento, para as poses dos ciclos não andarem aos pulos. */
    public float partial;
    /** O balanço do corpo todo na curva, em radianos. */
    public float turn;
    /** Quanto o chão sobe debaixo de cada pata. */
    public final float[] legs = new float[4];
    /** De onde sai e onde acaba o raio do sopro, contados do pé do dragão; nada = não está soprando raio. */
    public Vec3 boltFrom = Vec3.ZERO, boltTo = Vec3.ZERO;
    public boolean bolt;

    void reset() {
        this.stage = 1;
        this.gear = this.walk = this.flap = this.swim = 0;
        this.skeletal = this.asleep = this.corpse = this.breathing = this.blowing = this.bolt = false;
        this.partial = this.turn = 0.0F;
        java.util.Arrays.fill(this.legs, 0.0F);
    }
}
