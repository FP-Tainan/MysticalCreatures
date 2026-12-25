package net.mysticalcreatures.client.small;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.small.Ribbit;
import net.mysticalcreatures.item.SmallItems;
import org.jspecify.annotations.Nullable;

/**
 * A banda dos ribbits: as cinco faixas têm o mesmo tamanho e começam no mesmo instante, cada uma no lugar de quem toca o instrumento
 * dela, muda quando não há ninguém. Assim quem entra depois, até o jogador com a maraca, já entra no compasso.
 */
public final class Band {
    /** Até onde a banda se ouve, um pouco além do alcance do som, para ela não recomeçar a cada passo. */
    private static final double HEARING = 48.0;
    /** Quanto ela espera em silêncio antes de parar de vez. */
    private static final int LINGER = 60;
    private static final String[] PARTS = {"bass", "bongo", "flute", "guitar", "maraca"};
    private static final List<Part> PLAYING = new ArrayList<>();
    private static int silence;

    private Band() {}

    static void tick(Minecraft game) {
        ClientLevel level = game.level;
        Player listener = game.player;
        if (level == null || listener == null) {
            stop();
            return;
        }
        if (game.isPaused()) return;
        @Nullable Entity[] players = performers(level, listener);
        boolean anyone = Arrays.stream(players).anyMatch(one -> one != null);
        if (anyone) silence = 0;
        else if (PLAYING.isEmpty() || ++silence > LINGER) {
            stop();
            return;
        }
        if (PLAYING.isEmpty()) for (int i = 0; i < PARTS.length; i++) {
            SoundEvent sound = MysticalCreatures.sound("small.music_" + PARTS[i]);
            if (sound == null) continue;
            Part part = new Part(sound, i, listener);
            PLAYING.add(part);
            game.getSoundManager().play(part);
        }
        for (Part part : PLAYING) part.follow(players[part.index]);
    }

    /** O mais perto de quem ouve em cada instrumento. */
    private static @Nullable Entity[] performers(ClientLevel level, Player listener) {
        @Nullable Entity[] nearest = new Entity[PARTS.length];
        for (Ribbit ribbit : level.getEntitiesOfClass(Ribbit.class, listener.getBoundingBox().inflate(HEARING), one -> one.isAlive() && one.instrument() != null)) take(nearest, ribbit.instrument().ordinal(), ribbit, listener);
        for (Player player : level.players()) if (player.isUsingItem() && player.getUseItem().is(SmallItems.MARACA) && player.distanceTo(listener) < HEARING) take(nearest, PARTS.length - 1, player, listener);
        return nearest;
    }

    private static void take(@Nullable Entity[] nearest, int index, Entity one, Player listener) {
        Entity now = nearest[index];
        if (now == null || one.distanceToSqr(listener) < now.distanceToSqr(listener)) nearest[index] = one;
    }

    private static void stop() {
        PLAYING.forEach(Part::end);
        PLAYING.clear();
        silence = 0;
    }

    /** Quantas faixas tocam agora, e quantas delas com alguém no instrumento. */
    public static int playing(boolean heard) {
        return (int) PLAYING.stream().filter(part -> !heard || part.player != null).count();
    }

    /** A faixa de um instrumento. */
    private static final class Part extends AbstractTickableSoundInstance {
        private final int index;
        private @Nullable Entity player;

        Part(SoundEvent sound, int index, Player listener) {
            super(sound, SoundSource.RECORDS, RandomSource.create());
            this.index = index;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            this.x = listener.getX();
            this.y = listener.getY();
            this.z = listener.getZ();
        }

        void follow(@Nullable Entity player) {
            this.player = player;
        }

        void end() {
            this.stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Entity player = this.player;
            // entra e sai num quarto de segundo
            this.volume = Math.clamp(this.volume + (player == null ? -0.2F : 0.2F), 0.0F, 1.0F);
            if (player == null) return;
            this.x = player.getX();
            this.y = player.getY() + 0.5;
            this.z = player.getZ();
        }
    }
}
