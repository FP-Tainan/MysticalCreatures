package net.mysticalcreatures.client.rift;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.rift.RiftFlash;

/** O clarão de quem foi atirado para outro lugar: branco, e some em meio segundo. */
final class RiftScreen {
    private static final int TICKS = 10;
    private static int left;

    private RiftScreen() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(RiftFlash.TYPE, (flash, context) -> left = TICKS);
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (left > 0) left--;
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, MysticalCreatures.id("rift_flash"), RiftScreen::draw);
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        if (left > 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), ARGB.white(0.35F * left / TICKS));
    }
}
