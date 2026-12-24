package net.mysticalcreatures.entity.mowz;

/** O que o desenho das criaturas do Mowzie's Mobs precisa saber de cada uma, preenchido por ela mesma a cada quadro ({@link MowzieCreature#look}). */
public final class MowzLook {
    /** A animação em curso, em que tick ela está e a fração até o próximo. */
    public MowzAnim anim = MowzAnim.NONE;
    public int tick;
    public float partial;
    /** Acordado (os chefes dormem até alguém chegar perto). */
    public boolean active = true;
    /** Uma escolha da criatura: o lado do golpe, o cristal na mão, a planta aberta... */
    public boolean side, flag;
    /** Contas próprias de cada uma: o passo do Wroughtnaut, a altura das patas... */
    public final float[] values = new float[8];
    /** A textura no lugar da variante, em {@code textures/entity}; vazio = a da variante. */
    public String texture = "";
    public float alpha = 1.0F;
    /** Os olhos acesos. */
    public boolean glow = true;
    // só para os modelos do GeckoLib
    /** A pose de fundo, a animação do golpe no lugar do nome dela, e as que nunca param (a máscara tremendo, o piscar). */
    public String pose = "", clip = "";
    public final java.util.List<String> loops = new java.util.ArrayList<>();
    /** A máscara no rosto. */
    public String mask = "";
    /** O sol no lugar da cabeça, a luz da proteção em volta, e a cabeça que segue o olhar. */
    public boolean sun, sunblock, headLook;

    /** A cauda que balança sozinha (a Naga), e o tick e o chão de que ela precisa. */
    public @org.jspecify.annotations.Nullable NagaTail tail;
    public int age;
    public boolean onGround;

    void reset() {
        this.anim = MowzAnim.NONE;
        this.tick = 0;
        this.partial = 0.0F;
        this.active = this.glow = true;
        this.side = this.flag = false;
        java.util.Arrays.fill(this.values, 0.0F);
        this.texture = "";
        this.alpha = 1.0F;
        this.pose = this.clip = this.mask = "";
        this.loops.clear();
        this.sun = this.sunblock = this.headLook = this.onGround = false;
        this.tail = null;
        this.age = 0;
    }
}
