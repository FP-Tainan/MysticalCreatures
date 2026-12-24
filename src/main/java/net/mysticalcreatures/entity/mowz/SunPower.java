package net.mysticalcreatures.entity.mowz;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O Poder do Sol na mão de um jogador, com a mão vazia: um raio do céu, o raio solar, o clarão que empurra e a supernova. O clique no ar só
 * existe no cliente, que avisa o servidor qual golpe foi pedido.
 */
public final class SunPower {
    public enum Move { STRIKE(15), BEAM(75), FLARE(30), NOVA(100);
        final int ticks;

        Move(int ticks) {
            this.ticks = ticks;
        }
    }

    /** O pedido do cliente. */
    public record Ask(Move move) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(MysticalCreatures.id("sun_power"));

        private static void write(RegistryFriendlyByteBuf buf, Ask ask) {
            buf.writeByte(ask.move.ordinal());
        }

        private static Ask read(RegistryFriendlyByteBuf buf) {
            return new Ask(Move.values()[Math.floorMod(buf.readByte(), Move.values().length)]);
        }

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    private static final class Cast {
        final Move move;
        int tick;
        @Nullable SolarBeam beam;

        Cast(Move move) {
            this.move = move;
        }
    }

    public static final int MINUTE = 1200, HOUR = 60 * MINUTE;
    private static final Map<UUID, Cast> CASTS = new HashMap<>();

    private SunPower() {}

    static void register() {
        PayloadTypeRegistry.serverboundPlay().register(Ask.TYPE, StreamCodec.of(Ask::write, Ask::read));
        ServerPlayNetworking.registerGlobalReceiver(Ask.TYPE, (ask, context) -> cast(context.player(), ask.move));
        ServerTickEvents.END_SERVER_TICK.register(server -> CASTS.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            return player == null || !tick(player, entry.getValue());
        }));
        // o Umvuthi se recupera quando quem morreu para ele renasce por perto
        ServerPlayerEvents.AFTER_RESPAWN.register((before, player, alive) -> {
            if (!alive) player.level().getEntitiesOfClass(Umvuthi.class, player.getBoundingBox().inflate(50.0)).forEach(chief -> chief.setHealth(chief.getMaxHealth()));
        });
    }

    /** O poder por tantos ticks; o do item espera o primeiro golpe para começar a contar. */
    public static void bless(LivingEntity player, int ticks) {
        player.removeEffect(MowzEffects.SUNS_BLESSING);
        player.addEffect(new MobEffectInstance(MowzEffects.SUNS_BLESSING, ticks, 0, false, false, true));
    }

    public static boolean ready(Player player) {
        return player.isAlive() && !player.isSpectator() && player.getMainHandItem().isEmpty() && player.hasEffect(MowzEffects.SUNS_BLESSING);
    }

    /** Começa o golpe, se der; a supernova toma o lugar do clarão ou do raio que os dois cliques dela acabaram de começar. */
    public static boolean cast(ServerPlayer player, Move move) {
        if (!ready(player)) return false;
        ServerLevel level = player.level();
        Cast now = CASTS.get(player.getUUID());
        if (now != null) {
            if (move != Move.NOVA || now.move == Move.NOVA || now.tick > 11) return false;
            if (now.beam != null) now.beam.discard();
        }
        BlockHitResult ground = null;
        if (move == Move.STRIKE) {
            Vec3 eye = player.getEyePosition();
            ground = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(15.0)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (ground.getType() != HitResult.Type.BLOCK || ground.getDirection() != Direction.UP) return false;
        }
        MobEffectInstance blessing = player.getEffect(MowzEffects.SUNS_BLESSING);
        if (blessing != null && blessing.isInfiniteDuration()) bless(player, HOUR);
        Cast cast = new Cast(move);
        CASTS.put(player.getUUID(), cast);
        switch (move) {
            case STRIKE -> Sunstrike.call(level, player, ground.getBlockPos());
            case BEAM -> {
                cast.beam = SolarBeam.shoot(level, player);
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2, false, false));
            }
            default -> { }
        }
        player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), true);
        return true;
    }

    private static boolean tick(ServerPlayer player, Cast cast) {
        if (!player.isAlive()) return false;
        ServerLevel level = player.level();
        int tick = ++cast.tick;
        switch (cast.move) {
            case BEAM -> {
                if (tick == SolarBeam.WARM_UP) spend(player, 5 * MINUTE);
            }
            case FLARE -> flare(level, player, tick);
            case NOVA -> {
                if (tick < 84) player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 2, 4, false, false));
                if (tick <= SuperNova.STARTUP) player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 2, 1, false, false));
                Vec3 middle = player.position().add(0.0, player.getBbHeight() / 2.0, 0.0);
                SuperNova.charge(level, player, middle.add(player.getForward().multiply(0.6, 0.0, 0.6)), middle.add(0.0, -1.0, 0.0), tick);
                if (tick == SuperNova.STARTUP) spend(player, HOUR);
            }
            default -> { }
        }
        return tick < cast.move.ticks;
    }

    private static void flare(ServerLevel level, ServerPlayer player, int tick) {
        if (tick < 16) player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 2, 2, false, false));
        Vec3 middle = player.position().add(0.0, player.getBbHeight() / 2.0, 0.0);
        if (tick == 1) player.playSound(MysticalCreatures.sound("mowz.umvuthi.burst"), 1.7F, 1.5F);
        if (tick <= 6) Umvuthi.gather(level, middle);
        if (tick == 10) Umvuthi.flames(level, middle);
        if (tick != 12) return;
        level.sendParticles(Puff.of(Puff.Sprite.BURST_OUT, 0xFFDF42, 0.5, 3.0, 9), middle.x, middle.y, middle.z, 1, 0.0, 0.0, 0.0, 0.0);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(3.2), other -> other != player && player.distanceTo(other) <= 3.2F + other.getBbWidth() / 2.0F)) {
            if (!other.hurtServer(level, player.damageSources().playerAttack(player), 2.0F)) continue;
            Vec3 way = other.position().subtract(player.position()).normalize().scale(1.8);
            other.push(way.x, 0.1, way.z);
            other.syncVelocity = true;
        }
    }

    /** O golpe grande gasta minutos do poder. */
    private static void spend(ServerPlayer player, int cost) {
        MobEffectInstance blessing = player.getEffect(MowzEffects.SUNS_BLESSING);
        if (blessing == null) return;
        int left = blessing.getDuration() - cost;
        player.removeEffect(MowzEffects.SUNS_BLESSING);
        if (left > 0) player.addEffect(new MobEffectInstance(MowzEffects.SUNS_BLESSING, left, 0, false, false, true));
    }
}
