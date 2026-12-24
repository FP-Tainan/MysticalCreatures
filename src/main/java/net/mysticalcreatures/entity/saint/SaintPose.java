package net.mysticalcreatures.entity.saint;

/** As poses de fundo dos dragões do Saint's Dragons: cada uma é a animação de um papel no modelo, e uma se desfaz na outra. */
public enum SaintPose {
    IDLE("idle", Stance.GROUND), WALK("walk", Stance.GROUND), RUN("run", Stance.GROUND),
    IDLE_SECOND("idle2", Stance.SECOND), WALK_SECOND("walk2", Stance.SECOND), RUN_SECOND("run2", Stance.SECOND),
    SIT("sit", Stance.SIT), SLEEP("sleep", Stance.SLEEP), STUNNED("stunned", Stance.SLEEP),
    SWIM("swim", Stance.WATER), SWIM_IDLE("swim_idle", Stance.WATER),
    HOVER("fly_idle", Stance.HOVER), FLAP("flap", Stance.AIR), DASH("sprint_flap", Stance.AIR), GLIDE("fly_glide", Stance.AIR), DIVE("glide_down", Stance.AIR), FLOAT("hover", Stance.GROUND),
    BURROWED("burrow_idle", Stance.SLEEP), BURROWING("burrow_move", Stance.SLEEP), GUARD("tailguard_hold", Stance.GROUND);

    /** O que muda de lugar no corpo: a sela e a boca têm uma medida para cada um destes. */
    public enum Stance { GROUND, SIT, SLEEP, WATER, HOVER, AIR, SECOND }

    public static final int COUNT = values().length;
    private static final SaintPose[] ALL = values();
    public final String role;
    public final Stance stance;

    SaintPose(String role, Stance stance) {
        this.role = role;
        this.stance = stance;
    }

    public static SaintPose at(int index) {
        return ALL[index];
    }
}
