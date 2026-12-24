package net.mysticalcreatures.entity.ice;

import com.mojang.serialization.Codec;
import java.util.List;

import net.minecraft.util.StringRepresentable;
import net.mysticalcreatures.Kind;

/** O elemento de um dragão: as cores dele, o nome do que ele deixa no chão e a força do sopro. */
public enum Element implements StringRepresentable {
    FIRE("fire", "charred", 2.0F, List.of("red", "green", "bronze", "gray")),
    ICE("ice", "frozen", 2.5F, List.of("blue", "white", "sapphire", "silver")),
    LIGHTNING("lightning", "crackled", 3.5F, List.of("electric", "amethyst", "copper", "black"));

    public static final Codec<Element> CODEC = StringRepresentable.fromEnum(Element::values);
    /** O nome nos arquivos. */
    public final String id;
    /** O nome do chão que ele estragou. */
    public final String ground;
    /** Quanto o sopro tira, para cada idade do dragão. */
    public final float power;
    /** As quatro cores, na ordem das variantes. */
    public final List<String> colors;

    Element(String id, String ground, float power, List<String> colors) {
        this.id = id;
        this.ground = ground;
        this.power = power;
        this.colors = colors;
    }

    public static Element of(Kind.Ice species) {
        return switch (species) {
            case ICE_DRAGON -> ICE;
            case LIGHTNING_DRAGON -> LIGHTNING;
            default -> FIRE;
        };
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    /** O dragão deste elemento. */
    public Kind dragon() {
        return Kind.byId(this.id + "_dragon");
    }

    /** Os ovos numerados de 0 a 11: o elemento e a cor. */
    public static Element ofEgg(int egg) {
        return values()[Math.clamp(egg / 4, 0, 2)];
    }

    public int egg(int variant) {
        return this.ordinal() * 4 + Math.clamp(variant, 0, 3);
    }

    public static String eggColor(int egg) {
        return ofEgg(egg).colors.get(egg & 3);
    }
}
