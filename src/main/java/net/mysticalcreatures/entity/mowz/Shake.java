package net.mysticalcreatures.entity.mowz;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;

/** O chão tremendo: o servidor avisa quem está por perto e a câmera de cada um balança, mais perto do ponto e menos longe dele. */
public record Shake(Vec3 at, float radius, float power, int ticks, int fade) implements CustomPacketPayload {
    public static final Type<Shake> TYPE = new Type<>(MysticalCreatures.id("shake"));

    static void register() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, StreamCodec.of(Shake::write, Shake::read));
    }

    private static void write(RegistryFriendlyByteBuf buf, Shake shake) {
        Vec3.STREAM_CODEC.encode(buf, shake.at);
        buf.writeFloat(shake.radius);
        buf.writeFloat(shake.power);
        buf.writeVarInt(shake.ticks);
        buf.writeVarInt(shake.fade);
    }

    private static Shake read(RegistryFriendlyByteBuf buf) {
        return new Shake(Vec3.STREAM_CODEC.decode(buf), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt());
    }

    public static void send(ServerLevel level, Vec3 at, float radius, float power, int ticks, int fade) {
        Shake shake = new Shake(at, radius, power, ticks, fade);
        for (ServerPlayer player : PlayerLookup.around(level, at, radius)) if (ServerPlayNetworking.canSend(player, TYPE)) ServerPlayNetworking.send(player, shake);
    }

    @Override
    public Type<Shake> type() {
        return TYPE;
    }
}
