package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.ice.RideKeys;

/** As teclas de quem monta: descer, golpear e soprar. As do original, e mudam nas opções do jogo como qualquer outra. */
public final class IceKeys {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MysticalCreatures.id("mounts"));
    private static final KeyMapping DOWN = key("down", InputConstants.KEY_X), STRIKE = key("strike", InputConstants.KEY_G), BREATH = key("breath", InputConstants.KEY_R), POWER = key("power", InputConstants.KEY_V);
    private static int sent;

    private IceKeys() {}

    private static KeyMapping key(String id, int code) {
        return new KeyMapping("key.mysticalcreatures." + id, code, CATEGORY);
    }

    static void register() {
        KeyMappingHelper.registerKeyMapping(DOWN);
        KeyMappingHelper.registerKeyMapping(STRIKE);
        KeyMappingHelper.registerKeyMapping(BREATH);
        KeyMappingHelper.registerKeyMapping(POWER);
        ClientTickEvents.END_CLIENT_TICK.register(IceKeys::tick);
    }

    private static void tick(Minecraft game) {
        if (game.player == null || !(game.player.getControlledVehicle() instanceof IceMount mount)) {
            sent = 0;
            return;
        }
        int held = game.gui.screen() != null ? 0 : (DOWN.isDown() ? IceMount.KEY_DOWN : 0) | (STRIKE.isDown() ? IceMount.KEY_STRIKE : 0) | (BREATH.isDown() ? IceMount.KEY_BREATH : 0) | (POWER.isDown() ? IceMount.KEY_POWER : 0);
        if (held == sent) return;
        sent = held;
        mount.setKeys(held);
        if (ClientPlayNetworking.canSend(RideKeys.TYPE)) ClientPlayNetworking.send(new RideKeys(held));
    }
}
