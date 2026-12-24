package net.mysticalcreatures.entity.fangs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** O que o desenho das criaturas do Fangs n' Claws precisa saber de cada uma, preenchido por ela mesma a cada quadro ({@link FangCreature#look}). */
public final class FangLook {
    /** Uma textura por cima do corpo; com um corante, na cor da coleira dele. */
    public record Overlay(String texture, @Nullable DyeColor dye) {}

    /** A textura no lugar da variante, em {@code textures/entity}; vazio = a da variante. */
    public String texture = "";
    public final List<Overlay> overlays = new ArrayList<>();
    /** A pose de fundo no lugar de parado, andar e correr; vazio = a de sempre. */
    public String pose = "";
    /** As animações que nunca param, por cima da pose de fundo. */
    public final List<String> loops = new ArrayList<>();
    /** A pose parada no último quadro (a planta já escondida). */
    public boolean poseAtEnd;
    /** Corre em vez de andar. */
    public boolean running;
    /** Graus a mais que o corpo todo gira (o mímico, de costas no modelo). */
    public float spin;
    /** Não aparece (o verme roxo dentro do chão). */
    public boolean hidden;
    /** Os olhos acesos. */
    public boolean glow = true;
    /** A cabeça acompanha o olhar. */
    public boolean headLook = true;
    /** Graus a mais que a cabeça baixa, além do olhar (a owlbear correndo). */
    public float headPitch;
    public float size = 1.0F, alpha = 1.0F;
    /** Tamanho de cada osso; 0 = escondido. */
    public final Map<String, Float> bones = new HashMap<>();
    /** Quanto girar cada osso além da animação, em graus. */
    public final Map<String, float[]> turns = new HashMap<>();
    /** Itens presos a ossos (os peixes congelados do golem de gelo). */
    public final Map<String, ItemStack> items = new HashMap<>();
    /** A segunda cabeça, que olha em volta por conta própria: a fase dela. */
    public float secondHead;
    /** A tinta do pasto do bioma na camada de grama. */
    public boolean biomeGrass;

    public void reset() {
        this.texture = this.pose = "";
        this.overlays.clear();
        this.loops.clear();
        this.bones.clear();
        this.turns.clear();
        this.items.clear();
        this.glow = this.headLook = true;
        this.size = this.alpha = 1.0F;
        this.secondHead = this.headPitch = this.spin = 0.0F;
        this.biomeGrass = this.poseAtEnd = this.hidden = this.running = false;
    }

    void overlay(String texture) {
        this.overlays.add(new Overlay(texture, null));
    }

    void turn(String bone, float x, float y, float z) {
        this.turns.put(bone, new float[] {x, y, z});
    }
}
