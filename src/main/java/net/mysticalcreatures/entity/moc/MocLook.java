package net.mysticalcreatures.entity.moc;

/**
 * O que o desenho das criaturas do Mo'Creatures precisa saber de cada uma, preenchido por ela mesma a cada quadro
 * ({@link MocCreature#look}). Os contadores são os do original: 0 = parado, e sobem enquanto o gesto dura.
 */
public final class MocLook {
    /** A textura, em {@code textures/entity}, sem a extensão. */
    public String texture = "";
    /** O tipo do original, a partir de 1. */
    public int type = 1;
    public int attack, left, right, arm, mouth, wing, tail, poison;
    /** O ogro: o braço que bate (1 esquerdo, 2 direito, 3 os dois) e a cabeça que se mexe (1 a 3). */
    public int armToAnimate, movingHead;
    public boolean ridden, riding, onAir, sitting, saddled, chested, ghost, adult, angry, rock, hunched, human, babies, sprinting, climbing, vertical, carried, diving, shaking;
    /** A armadura da serpe: 0 nenhuma, 1 ferro, 2 ouro, 3 diamante. */
    public int armor;
    /** Tamanho do desenho, quanto ele desce (em blocos, no espaço do modelo), a inclinação e o tombo em graus. */
    public float size = 1.0F, lift, pitch, roll;
    /** Transparência e clareza da cor (1 = normal). */
    public float alpha = 1.0F, shade = 1.0F;
    /** O golem: a textura do brilho que corre por ele, o bloco de cada um dos 23 lugares e as poses do peito e dos braços. */
    public String effect = "";
    public int[] cubes = new int[0];
    public boolean openChest, throwing, summoning;

    /** De volta ao neutro, antes de cada quadro. */
    void reset() {
        this.texture = this.effect = "";
        this.type = 1;
        this.attack = this.left = this.right = this.arm = this.mouth = this.wing = this.tail = this.poison = this.armToAnimate = this.movingHead = this.armor = 0;
        this.ridden = this.riding = this.onAir = this.sitting = this.saddled = this.chested = this.ghost = this.angry = this.rock = this.hunched = this.human = this.babies = false;
        this.sprinting = this.climbing = this.vertical = this.carried = this.diving = this.shaking = this.openChest = this.throwing = this.summoning = false;
        this.adult = true;
        this.size = this.alpha = this.shade = 1.0F;
        this.lift = this.pitch = this.roll = 0.0F;
        this.cubes = new int[0];
    }
}
