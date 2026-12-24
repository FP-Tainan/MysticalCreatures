package net.mysticalcreatures.entity.mowz;

/** As animações das criaturas do Mowzie's Mobs, com a duração em ticks do original; é por elas que os golpes contam o tempo. */
public enum MowzAnim {
    NONE(0),
    // o Ferrous Wroughtnaut
    NAUT_DIE(130), NAUT_HURT(15), NAUT_ATTACK(50), NAUT_ATTACK_TWICE(36), NAUT_ATTACK_THRICE(59), NAUT_VERTICAL_ATTACK(105), NAUT_STOMP_ATTACK(40), NAUT_ACTIVATE(45), NAUT_DEACTIVATE(15),
    // o Frostmaw
    FROST_DIE(94), FROST_ROAR(76), FROST_SWIPE(28), FROST_SWIPE_TWICE(57), FROST_ICE_BREATH(92), FROST_ICE_BALL(50), FROST_ACTIVATE(118), FROST_ACTIVATE_NO_CRYSTAL(100), FROST_DEACTIVATE(25),
    FROST_DODGE(15), FROST_LAND(14), FROST_SLAM(113),
    // o povo Umvuthana
    TRIBE_DIE(70), TRIBE_HURT(12), TRIBE_EMERGE(21), TRIBE_RETRACT(11), TRIBE_ALERT(15), TRIBE_ROAR(35), TRIBE_ATTACK(22), TRIBE_BLOCK(10), TRIBE_BLOCK_COUNTER(18),
    TRIBE_HEAL_START(18), TRIBE_HEAL_LOOP(MowzAnim.HOLD), TRIBE_HEAL_END(16), TRIBE_TELEPORT_START(7), TRIBE_TELEPORT_LOOP(7), TRIBE_TELEPORT_END(13),
    // o Umvuthi
    CHIEF_DIE(115), CHIEF_HURT(13), CHIEF_BELLY_DRUM(40), CHIEF_TALK(23), CHIEF_ROAR(70), CHIEF_SUN_STRIKE(21), CHIEF_FLARE(30), CHIEF_SPAWN_STRIX(17), CHIEF_SOLAR_BEAM(100), CHIEF_BLESS(84), CHIEF_SUPERNOVA(100);

    /** Fica até alguém trocar. */
    public static final int HOLD = Integer.MAX_VALUE;
    private static final MowzAnim[] ALL = values();
    public final int ticks;

    MowzAnim(int ticks) {
        this.ticks = ticks;
    }

    static MowzAnim byIndex(int index) {
        return index > 0 && index < ALL.length ? ALL[index] : NONE;
    }

    /** O nome da animação no arquivo do modelo: tudo depois do prefixo da criatura. */
    public String clip() {
        String name = this.name().toLowerCase(java.util.Locale.ROOT);
        return name.substring(name.indexOf('_') + 1);
    }
}
