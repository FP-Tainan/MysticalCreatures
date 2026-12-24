package net.mysticalcreatures.entity.ice;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.mysticalcreatures.MysticalCreatures;

/** As teclas do mod que quem monta está segurando; vai ao servidor só quando mudam. */
public record RideKeys(int keys) implements CustomPacketPayload {
    public static final Type<RideKeys> TYPE = new Type<>(MysticalCreatures.id("ride_keys"));

    static void register() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, StreamCodec.of(RideKeys::write, RideKeys::read));
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (held, context) -> {
            if (context.player().getControlledVehicle() instanceof IceMount mount) mount.setKeys(held.keys);
        });
    }

    private static void write(RegistryFriendlyByteBuf buf, RideKeys held) {
        buf.writeByte(held.keys);
    }

    private static RideKeys read(RegistryFriendlyByteBuf buf) {
        return new RideKeys(buf.readByte() & 15);
    }

    @Override
    public Type<RideKeys> type() {
        return TYPE;
    }
}
