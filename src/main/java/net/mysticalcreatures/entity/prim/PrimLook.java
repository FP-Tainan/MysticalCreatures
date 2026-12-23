package net.mysticalcreatures.entity.prim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O que o desenho das criaturas do Primitive Mobs precisa saber de cada uma, preenchido por ela mesma a cada quadro ({@link PrimCreature#look}). */
public final class PrimLook {
    /** Uma textura por cima do corpo, na cor dada; com brilho próprio (olhos) ou não. */
    public record Overlay(String texture, int tint, boolean glows) {}

    /** A textura no lugar da variante, em {@code textures/entity}; vazio = a da variante. */
    public String texture = "";
    public final List<Overlay> overlays = new ArrayList<>();
    /** Itens presos a lugares do modelo: rightHand, leftHand, back, float. */
    public final Map<String, ItemStack> items = new LinkedHashMap<>();
    /** O bloco que ela segura ou veste (o do troll, a folha do lírio). */
    public @Nullable BlockState block;
    /** O estado do gesto do troll, e quanto dele já passou, de 0 a 1. */
    public int state;
    public float progress;
    /** Relógio próprio (a boca do mímico) ou a abertura das asas da harpia. */
    public float clock, reach;
    public float width = 1.0F, tall = 1.0F, lift, pitch;
    public int tint = -1;
    /** A cor de tintura dos olhos da aranha ou da lã do homem-ovelha; o tom exato é o cliente que sabe. */
    public @Nullable DyeColor dye;
    public boolean translucent, bright;
    /** De pé (lagarto com item, troll de pedra, esqueleto atacando com a espada), pedindo (espírito), tosquiado (homem-ovelha), a salvo (mineiro), voando, disfarçado, em perigo, energizado. */
    public boolean standing, begging, sheared, saved, flying, disguised, danger, powered, sitting;
    /** O quanto o creeper já inchou, de 0 a 1. */
    public float swelling;
    /** A cor do espírito do bosque: corpo (casca), topo (cerne) e folhas. */
    public int bark = -1, core = -1, leaves = -1;
    /** O raio do olho do vazio: até onde vai, quanto já carregou e se ele vê o alvo. */
    public @Nullable Vec3 beam;
    public float charge;
    public boolean sees;

    /** As peças de armadura que o esqueleto guerreiro veste. */
    public final Map<net.minecraft.world.entity.EquipmentSlot, ItemStack> worn = new java.util.EnumMap<>(net.minecraft.world.entity.EquipmentSlot.class);

    void reset() {
        this.worn.clear();
        this.texture = "";
        this.overlays.clear();
        this.items.clear();
        this.block = null;
        this.dye = null;
        this.state = 0;
        this.progress = this.clock = this.reach = this.lift = this.pitch = this.swelling = this.charge = 0.0F;
        this.width = this.tall = 1.0F;
        this.tint = this.bark = this.core = this.leaves = -1;
        this.translucent = this.bright = this.standing = this.begging = this.sheared = this.saved = this.flying = this.disguised = this.danger = this.powered = this.sitting = this.sees = false;
        this.beam = null;
    }

    void overlay(String texture, int tint) {
        this.overlays.add(new Overlay(texture, tint, false));
    }

    void glow(String texture, int tint) {
        this.overlays.add(new Overlay(texture, tint, true));
    }

    void item(String place, ItemStack stack) {
        if (!stack.isEmpty()) this.items.put(place, stack);
    }
}
