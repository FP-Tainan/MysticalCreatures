package net.mysticalcreatures.client.ice;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Siren;
import net.mysticalcreatures.entity.ice.TintParticle;

/** O que o canto da sereia faz com quem joga: puxa para ela, avermelha a vista e às vezes mostra o rosto dela. */
final class SirenSpell {
    private static final Identifier TINT = MysticalCreatures.id("siren");

    private SirenSpell() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SirenSpell::tick);
    }

    private static void tick(Minecraft game) {
        LocalPlayer player = game.player;
        if (player == null || game.isPaused()) return;
        Siren siren = player.isCreative() || player.isSpectator() || !player.isAlive() ? null : Siren.charmer(player);
        // o jogo também põe efeitos nesta lista: só o da sereia entra e sai aqui
        if (player.getActivePostEffects().contains(TINT) != (siren != null)) {
            List<Identifier> effects = new ArrayList<>(player.getActivePostEffects());
            if (siren != null) effects.add(TINT);
            else effects.remove(TINT);
            player.setActivePostEffects(effects);
        }
        if (siren == null) return;
        siren.draw(player);
        if (player.getRandom().nextInt(40) == 0) player.level().addParticle(new TintParticle(TintParticle.SIREN_FACE, siren.getVariant()), player.getX(), player.getY(), player.getZ(), 0.0, 0.0, 0.0);
    }
}
