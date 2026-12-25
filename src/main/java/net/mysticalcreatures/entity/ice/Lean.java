package net.mysticalcreatures.entity.ice;

/** Os progressos do Ice and Fire: quanto do caminho até a pose (sentado, pairando, voando...) o corpo já andou, em ticks. */
public enum Lean {
    SIT, SLEEP, HOVER, FLY, DEAD, RIDE, TACKLE, DIVE, BREATH, SWIM, LAND, GROUND, FLAP, STONE, STARE, SING, JUMP,
    // o Alex's Mobs
    ANGRY, SNAP, WALK, LEFT, RIGHT, SUCK, BLINK, FALL, CLING, CLAP, CLUTCH, SWELL, HIDE, BEG;

    static final int COUNT = values().length;
}
