package net.mysticalcreatures.entity.rift;

import java.util.EnumMap;
import java.util.Map;
import net.mysticalcreatures.Kind;

/**
 * O jeito de cada enderman do Enderman Overhaul: o que muda dele para o do jogo. Sem nada dito, ele treme de raiva, balança o braço ao bater, se
 * teleporta, se queima na água e larga as partículas roxas de sempre.
 */
public final class RiftBreed {
    /** O que sai do corpo. */
    public enum Speck { NONE, PORTAL, SAND, DUST, SNOW, BUBBLE, SOUL, FRIEND }

    /** De quem é a voz. */
    public enum Voice { ENDER, CAVE, PLANT, TALL, DARK_OAK, FLOWER }

    private static final Map<Kind.Ice, RiftBreed> ALL = new EnumMap<>(Kind.Ice.class);
    /** Abre a boca de raiva. */
    public boolean gapes;
    /** Corre, em vez de andar, atrás da presa. */
    public boolean runs;
    /** A raiva o apressa, como a do enderman do jogo. */
    public boolean hastes;
    public boolean shakes = true, swings = true, blinks = true;
    /** A água o queima. */
    public boolean melts = true;
    /** Encarado, se enfurece. */
    public boolean minds = true;
    /** Carrega blocos, e o comprimento do braço, que diz onde o bloco fica. */
    public boolean carries;
    public float arm;
    /** Até onde (ao quadrado) ele para quando o encaram; de mais longe, se teleporta para perto da presa. */
    public double sight = 256.0;
    public Speck speck = Speck.PORTAL;
    public Voice voice = Voice.ENDER;

    static {
        breed(Kind.Ice.BADLANDS_ENDERMAN).run().haste().carry(28.0F).shed(Speck.SAND);
        breed(Kind.Ice.CAVE_ENDERMAN).run().haste().carry(29.0F).shed(Speck.DUST).see(24.0).speak(Voice.CAVE);
        breed(Kind.Ice.CORAL_ENDERMAN).dry().shed(Speck.BUBBLE).see(64.0);
        breed(Kind.Ice.CRIMSON_FOREST_ENDERMAN).gape().run().haste().shed(Speck.NONE).see(32.0).speak(Voice.PLANT);
        breed(Kind.Ice.DARK_OAK_ENDERMAN).steady().carry(29.0F).speak(Voice.DARK_OAK);
        breed(Kind.Ice.DESERT_ENDERMAN).shed(Speck.SAND);
        breed(Kind.Ice.END_ENDERMAN).steady().still().rooted().see(24.0).speak(Voice.CAVE);
        breed(Kind.Ice.END_ISLANDS_ENDERMAN).steady().rooted().heedless().see(32.0).speak(Voice.TALL);
        breed(Kind.Ice.FLOWER_FIELDS_ENDERMAN).steady().heedless().speak(Voice.FLOWER);
        breed(Kind.Ice.ICE_SPIKES_ENDERMAN).gape().shed(Speck.SNOW);
        breed(Kind.Ice.MUSHROOM_FIELDS_ENDERMAN).steady().heedless().carry(27.0F);
        breed(Kind.Ice.NETHER_WASTES_ENDERMAN).gape().run().haste().carry(33.0F).see(64.0);
        breed(Kind.Ice.SAVANNA_ENDERMAN).run().haste().carry(25.0F).see(32.0);
        breed(Kind.Ice.SNOWY_ENDERMAN).run().haste().carry(29.0F).shed(Speck.SNOW).see(42.0);
        breed(Kind.Ice.SOULSAND_VALLEY_ENDERMAN).still().shed(Speck.SOUL).see(32.0).speak(Voice.CAVE);
        breed(Kind.Ice.SWAMP_ENDERMAN).gape().haste().dry().shed(Speck.NONE).see(32.0).speak(Voice.PLANT);
        breed(Kind.Ice.WARPED_FOREST_ENDERMAN).gape().run().steady().still().shed(Speck.NONE).see(32.0).speak(Voice.PLANT);
        breed(Kind.Ice.WINDSWEPT_HILLS_ENDERMAN).steady().shed(Speck.NONE).speak(Voice.TALL);
        // os mascotes não ligam para quem os encara
        breed(Kind.Ice.PET_ENDERMAN).run().haste().heedless().shed(Speck.FRIEND);
        breed(Kind.Ice.HAMMERHEAD_PET_ENDERMAN).haste().heedless().shed(Speck.FRIEND);
        breed(Kind.Ice.AXOLOTL_PET_ENDERMAN).run().haste().heedless().dry().shed(Speck.FRIEND);
    }

    private RiftBreed() {}

    private static RiftBreed breed(Kind.Ice species) {
        RiftBreed breed = new RiftBreed();
        ALL.put(species, breed);
        return breed;
    }

    public static RiftBreed of(Kind.Ice species) {
        return ALL.get(species);
    }

    private RiftBreed gape() {
        this.gapes = true;
        return this;
    }

    private RiftBreed run() {
        this.runs = true;
        return this;
    }

    private RiftBreed haste() {
        this.hastes = true;
        return this;
    }

    /** Não treme. */
    private RiftBreed steady() {
        this.shakes = false;
        return this;
    }

    /** Não balança o braço ao bater. */
    private RiftBreed still() {
        this.swings = false;
        return this;
    }

    /** Não se teleporta. */
    private RiftBreed rooted() {
        this.blinks = false;
        return this;
    }

    /** A água não o queima. */
    private RiftBreed dry() {
        this.melts = false;
        return this;
    }

    /** Pode-se encará-lo. */
    private RiftBreed heedless() {
        this.minds = false;
        return this;
    }

    private RiftBreed carry(float arm) {
        this.carries = true;
        this.arm = arm;
        return this;
    }

    private RiftBreed see(double sight) {
        this.sight = sight;
        return this;
    }

    private RiftBreed shed(Speck speck) {
        this.speck = speck;
        return this;
    }

    private RiftBreed speak(Voice voice) {
        this.voice = voice;
        return this;
    }
}
