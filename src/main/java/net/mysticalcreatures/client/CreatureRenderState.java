package net.mysticalcreatures.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public class CreatureRenderState extends LivingEntityRenderState {
    public @Nullable Identifier texture;
    /** Textura que brilha no escuro, quando a variante tem. */
    public @Nullable Identifier glow;
    public boolean sleeping, flying, aquatic, running;
    /** Variante do indivíduo, que escolhe a textura e, quando há, o modelo. */
    public int variant;
    /** Avanço da animação de ataque, de 0 a 1; -1 quando não está atacando. */
    public float attackProgress = -1.0F;
    /** Papel da animação da ação em curso (rugido, tiro...) e há quantos segundos ela começou; vazio = nenhuma. */
    public String actionRole = "";
    public float actionSeconds;
    /** Segundos desde a morte, nas feras que seguram a animação de morte; 0 = viva ou a queda do jogo. */
    public float deathSeconds;
}
