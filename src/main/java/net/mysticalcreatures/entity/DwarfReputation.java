package net.mysticalcreatures.entity;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.mysticalcreatures.MysticalCreatures;

/**
 * A reputação do jogador com os anões (Dwarfs Tyranny, fatia 14): de -5 a 5, uma só para todas as vilas, guardada no
 * jogador e mantida na morte. Sobe com missões do rei e gemas pedidas, desce ao comprar e ao ferir anões. Em -5 os guardas
 * e o rei atacam; depois de um dia inteiro assim ela volta sozinha para -4. No original havia uma barra na tela; aqui cada
 * mudança aparece acima da barra de itens.
 */
public final class DwarfReputation {
    public static final double MIN = -5.0, MAX = 5.0;
    private static final int RECOVERY_TICKS = 24000;

    private static AttachmentType<Double> VALUE;
    /** Ticks vividos em -5, para a volta sozinha. */
    private static AttachmentType<Integer> OUTCAST;

    private DwarfReputation() {}

    static void register() {
        VALUE = AttachmentRegistry.<Double>builder().persistent(Codec.DOUBLE).copyOnDeath().buildAndRegister(MysticalCreatures.id("dwarf_reputation"));
        OUTCAST = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath().buildAndRegister(MysticalCreatures.id("dwarf_outcast"));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) recover(player, 20);
        });
    }

    /** A reputação de quem é jogador; 0 para qualquer outro. */
    public static double of(Entity entity) {
        return entity instanceof Player player ? player.getAttachedOrElse(VALUE, 0.0) : 0.0;
    }

    public static void set(Player player, double value) {
        double before = of(player), after = Math.clamp(value, MIN, MAX);
        player.setAttached(VALUE, after);
        if (after > MIN) player.removeAttached(OUTCAST);
        if (after != before && player instanceof ServerPlayer server && server.connection != null) {
            server.sendOverlayMessage(Component.translatable("message.mysticalcreatures.dwarfs.reputation", number(after))
                    .withStyle(after > before ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
    }

    public static void add(Player player, double change) {
        set(player, of(player) + change);
    }

    /** Os guardas e o rei atacam: jogador em -5, vulnerável e fora do pacífico. */
    public static boolean isHostile(Entity entity) {
        return entity instanceof Player player && of(player) <= MIN && !player.isCreative() && !player.isSpectator() && player.isAlive()
                && player.level().getDifficulty() != Difficulty.PEACEFUL;
    }

    /** Conta o tempo em -5; ao fim de um dia, volta para -4. */
    public static void recover(ServerPlayer player, int ticks) {
        if (of(player) > MIN || !player.isAlive()) return;
        int spent = player.getAttachedOrElse(OUTCAST, 0) + ticks;
        if (spent >= RECOVERY_TICKS) set(player, MIN + 1.0);
        else player.setAttached(OUTCAST, spent);
    }

    /** A reputação como aparece na tela: sem casas quando é inteira. */
    public static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.valueOf(value);
    }
}
