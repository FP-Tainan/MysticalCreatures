package net.mysticalcreatures.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public class CreatureRenderState extends LivingEntityRenderState {
    public @Nullable Identifier texture;
    /** Textura que brilha no escuro, quando a variante tem. */
    public @Nullable Identifier glow;
    public boolean sleeping, flying, aquatic, running, sitting;
    /** Segura item na mão: troca a pose dos braços (os fantasmas). */
    public boolean holding;
    /** Mirando com o arco (o gnomo arqueiro com alvo): os dois braços à frente. */
    public boolean aiming;
    /** O item da mão e o da cabeça, desenhados nos ossos {@code item} (ou {@code bow}) e {@code glow_1}. */
    public final net.minecraft.client.renderer.item.ItemStackRenderState heldItem = new net.minecraft.client.renderer.item.ItemStackRenderState(),
            hatItem = new net.minecraft.client.renderer.item.ItemStackRenderState();
    /** Virando outro bicho (o esqueleto na neve fofa, o zumbi afogado): treme. */
    public boolean converting;
    /** Cogumelo na cabeça do fantasma, que o modelo mostra com ossos próprios: 0 nenhum, 1 vermelho, 2 marrom. */
    public int mushroom;
    /** Variante do indivíduo, que escolhe a textura e, quando há, o modelo. */
    public int variant;
    /** Avanço da animação de ataque, de 0 a 1; -1 quando não está atacando. */
    public float attackProgress = -1.0F;
    /** Papel da animação da ação em curso (rugido, tiro...) e há quantos segundos ela começou; vazio = nenhuma. */
    public String actionRole = "";
    public float actionSeconds;
    /** Segundos desde a morte, nas feras que seguram a animação de morte; 0 = viva ou a queda do jogo. */
    public float deathSeconds;
    /** Segundos desde o último ferimento, para quem tem a animação "hit"; -1 = não está ferido. */
    public float hurtSeconds = -1.0F;
    /** Montaria: mostra sela e rédea, baú e as peças de armadura do modelo; escalando (a acencia). */
    public boolean mount, saddled, chested, armored, climbing;
    /** A textura da armadura de cavalo por cima do corpo, e a cor da de couro; null = sem armadura. */
    public @Nullable Identifier armorTexture;
    public int armorTint = -1;
    /** Camadas por cima da textura (os desenhos da colelytra), na ordem. */
    public final java.util.List<Identifier> overlays = new java.util.ArrayList<>();
    /** O pavio do barril do estalajadeiro esqueleto, de 0 a 1. */
    public float fuse;
    /** A gema que o anão aldeão quer, sobre a cabeça dele. */
    /** O que as criaturas do Mo'Creatures contam ao modelo delas. */
    public final net.mysticalcreatures.entity.moc.MocLook moc = new net.mysticalcreatures.entity.moc.MocLook();
    /** O que as do Fangs n' Claws contam ao modelo delas, os itens nos ossos, a semente da inclinação dos peixes e a cor do pasto. */
    public final net.mysticalcreatures.entity.fangs.FangLook fangs = new net.mysticalcreatures.entity.fangs.FangLook();
    /** O que as do Primitive Mobs contam ao desenho; os itens delas também vão em {@link #boneItems}. */
    public final net.mysticalcreatures.entity.prim.PrimLook prim = new net.mysticalcreatures.entity.prim.PrimLook();
    /** O que as do Mowzie's Mobs contam ao modelo delas. */
    public final net.mysticalcreatures.entity.mowz.MowzLook mowz = new net.mysticalcreatures.entity.mowz.MowzLook();
    /** O que as do Ice and Fire contam a mais. */
    public final net.mysticalcreatures.entity.ice.IceLook ice = new net.mysticalcreatures.entity.ice.IceLook();
    public final java.util.Map<String, net.minecraft.client.renderer.item.ItemStackRenderState> boneItems = new java.util.LinkedHashMap<>();
    public long itemSeed;
    public int grassTint = -1;
    public final net.minecraft.client.renderer.item.ItemStackRenderState requestItem = new net.minecraft.client.renderer.item.ItemStackRenderState();
    /** O estandarte dos homens-lagarto nas costas (no espaço da sela); a escala acompanha a altura do bicho. */
    public boolean banner;
    public float bannerScale = 1.0F;
}
