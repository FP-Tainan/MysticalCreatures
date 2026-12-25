package net.mysticalcreatures.entity.rift;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.mysticalcreatures.MysticalCreatures;

/** O clarão na tela do jogador que acabou de ser atirado para outro lugar. */
public record RiftFlash() implements CustomPacketPayload {
    public static final Type<RiftFlash> TYPE = new Type<>(MysticalCreatures.id("rift_flash"));
    private static final RiftFlash FLASH = new RiftFlash();

    static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, StreamCodec.<RegistryFriendlyByteBuf, RiftFlash>unit(FLASH));
    }

    public static void send(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, TYPE)) ServerPlayNetworking.send(player, FLASH);
    }

    @Override
    public Type<RiftFlash> type() {
        return TYPE;
    }
}
