package net.mysticalcreatures.client.mowz;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.mowz.Sculptor;
import org.jspecify.annotations.Nullable;

/** A música do Escultor: as partes se trocam na virada do compasso, conforme a altura de quem sobe, e viram outra se ele for atacado. */
final class SculptorTheme {
    /** As partes, com a altura do percurso (de 0 a 1) em que cada uma entra. */
    private enum Section {
        COMBAT(-1.0F), INTRO(-1.0F), LEVEL1_1(0.0F), LEVEL1_2(0.1F), LEVEL2_1(0.35F), LEVEL2_2(0.5F), TRANSITION(-1.0F), LEVEL3_1(0.65F), LEVEL3_2(0.825F), ENDING(0.98F), OUTRO(-1.0F);

        final float height;

        Section(float height) {
            this.height = height;
        }
    }

    private static final int FADE = 40, BAR = 128, OPENING = 35, BRIDGE = 512, LINGER = 60;
    private final Player player;
    private @Nullable Sculptor boss;
    private Section section = Section.INTRO;
    private @Nullable Track track;
    private int ticks, swell = 20, linger = LINGER;

    SculptorTheme(Sculptor boss, Player player) {
        this.boss = boss;
        this.player = player;
        this.play(Section.INTRO);
    }

    boolean isHeld() {
        return this.boss != null;
    }

    void hold(Sculptor boss) {
        this.boss = boss;
    }

    /** {@code false} quando ela já se calou de vez. */
    boolean tick(Minecraft game) {
        if (this.boss != null && !BossFeel.heard(this.boss, this.player)) {
            // o fim do desafio não corta o desfecho; a morte corta
            if (!this.boss.isAlive()) this.linger = 0;
            this.boss = null;
        }
        if (this.boss != null) {
            this.linger = LINGER;
            this.swell = Math.min(FADE, this.swell + 1);
        } else if (this.section == Section.OUTRO && this.linger > 0 && this.track != null && game.getSoundManager().isActive(this.track)) {
            return true;
        } else if (this.linger > 0) this.linger--;
        else if (--this.swell <= 0) {
            if (this.track != null) this.track.end();
            return false;
        }
        if (this.boss != null) this.turn(this.boss, ++this.ticks);
        return true;
    }

    private void turn(Sculptor boss, int tick) {
        switch (this.section) {
            case COMBAT, OUTRO -> { }
            case INTRO -> {
                if (tick == OPENING) this.play(boss.isFighting() ? Section.COMBAT : Section.LEVEL1_1);
            }
            default -> {
                if (this.section == Section.ENDING && tick % 64 == 0 && boss.isPassed()) {
                    this.play(Section.OUTRO);
                    return;
                }
                if (this.section == Section.TRANSITION && tick == BRIDGE) {
                    float progress = boss.progress();
                    if (progress > Section.LEVEL3_1.height) {
                        this.play(progress > Section.LEVEL3_2.height ? Section.LEVEL3_2 : Section.LEVEL3_1);
                        return;
                    }
                }
                if (tick % BAR != 0) return;
                if (boss.isFighting()) this.play(Section.COMBAT);
                else this.measure(boss);
            }
        }
    }

    /** Na virada do compasso, a parte da altura em que se está; para descer é preciso cair um pouco mais. */
    private void measure(Sculptor boss) {
        if (boss.isPassed()) {
            this.play(Section.OUTRO);
            return;
        }
        Section now = this.section == Section.TRANSITION ? Section.LEVEL3_1 : this.section, next = Section.LEVEL1_1;
        for (Section one : Section.values()) if (one.height >= 0.0F && boss.progress() > (now.height >= one.height ? one.height - 0.05F : one.height)) next = one;
        if (next == now) return;
        if (now.compareTo(Section.TRANSITION) < 0 && (next == Section.LEVEL3_1 || next == Section.LEVEL3_2)) next = Section.TRANSITION;
        this.play(next);
    }

    private void play(Section section) {
        if (this.track != null) this.track.fading = true;
        this.section = section;
        this.ticks = 0;
        SoundEvent sound = MysticalCreatures.sound("mowz.music.sculptor_theme_" + section.name().toLowerCase(java.util.Locale.ROOT));
        this.track = sound == null ? null : new Track(sound, section != Section.INTRO && section != Section.OUTRO);
        if (this.track != null) Minecraft.getInstance().getSoundManager().play(this.track);
    }

    /** Uma parte tocando: entra e sai em um quarto de segundo, por cima da outra. */
    private final class Track extends AbstractTickableSoundInstance {
        private int level = 3;
        private boolean fading;

        Track(SoundEvent sound, boolean loops) {
            super(sound, SoundSource.MUSIC, RandomSource.create());
            this.looping = loops;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = this.loudness();
        }

        private float loudness() {
            return this.level / 5.0F * SculptorTheme.this.swell / FADE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        void end() {
            this.stop();
        }

        @Override
        public void tick() {
            this.level = Math.clamp(this.level + (this.fading ? -1 : 1), 0, 5);
            this.volume = this.loudness();
            if (this.fading && this.level == 0) this.stop();
        }
    }
}
