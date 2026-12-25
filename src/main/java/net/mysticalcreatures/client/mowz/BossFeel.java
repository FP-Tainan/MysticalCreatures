package net.mysticalcreatures.client.mowz;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.alex.AlexEffects;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.entity.mowz.Sculptor;
import net.mysticalcreatures.entity.mowz.Shake;
import org.jspecify.annotations.Nullable;

/** O que o jogador sente perto dos chefes do Mowzie's Mobs: a câmera que treme e a música da luta. */
public final class BossFeel {
    private static final class Tremor {
        final Shake shake;
        int age;

        Tremor(Shake shake) {
            this.shake = shake;
        }

        float power(Vec3 eye, float partialTick) {
            float time = this.age + partialTick, left = time < this.shake.ticks() ? 1.0F : 1.0F - (time - this.shake.ticks()) / (this.shake.fade() + 1.0F);
            if (left <= 0.0F) return 0.0F;
            float near = 1.0F - Math.clamp((float) (this.shake.at().distanceTo(eye) / this.shake.radius()), 0.0F, 1.0F);
            return this.shake.power() * left * left * near * near;
        }
    }

    private static final float QUAKE = 0.04F;
    private static final List<Tremor> TREMORS = new ArrayList<>();
    private static @Nullable Theme theme;
    private static @Nullable SculptorTheme sculptor;

    private BossFeel() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Shake.TYPE, (shake, context) -> TREMORS.add(new Tremor(shake)));
        ClientTickEvents.END_CLIENT_TICK.register(BossFeel::tick);
    }

    private static void tick(Minecraft game) {
        if (game.level == null || game.player == null) {
            TREMORS.clear();
            theme = null;
            sculptor = null;
            return;
        }
        if (game.isPaused()) return;
        TREMORS.removeIf(tremor -> ++tremor.age > tremor.shake.ticks() + tremor.shake.fade());
        if (theme != null && theme.isStopped()) theme = null;
        if (sculptor != null && !sculptor.tick(game)) sculptor = null;
        if (theme != null && theme.boss != null || sculptor != null && sculptor.isHeld()) return;
        for (Entity entity : game.level.entitiesForRendering()) {
            if (!(entity instanceof MowzieCreature boss) || !heard(boss, game.player)) continue;
            // a do Escultor é feita de partes, que mudam com a altura de quem sobe
            if (boss instanceof Sculptor master) {
                if (theme != null) return;
                if (sculptor == null) sculptor = new SculptorTheme(master, game.player);
                else sculptor.hold(master);
                return;
            }
            if (sculptor != null) return;
            // a mesma luta que voltou: a música sobe de novo de onde estava; outro chefe espera a anterior calar
            if (theme != null) {
                if (theme.name.equals(boss.music())) theme.boss = boss;
                return;
            }
            SoundEvent sound = MysticalCreatures.sound("mowz.music." + boss.music());
            if (sound == null) return;
            theme = new Theme(sound, boss, game.player);
            game.getSoundManager().play(theme);
            return;
        }
    }

    static boolean heard(MowzieCreature boss, Player player) {
        return boss.playsMusic() && !boss.music().isEmpty() && !boss.isRemoved() && boss.isHeardBy(player);
    }

    /** Quanto a câmera sai do lugar agora: para cima, para o lado e de giro, em graus; nada = parada. */
    public static float @Nullable [] tremble(Entity viewer, float partialTick) {
        // o tremor do rocky roller vem como efeito em quem estava perto
        boolean quakes = viewer instanceof LivingEntity living && living.hasEffect(AlexEffects.EARTHQUAKE);
        if (TREMORS.isEmpty() && !quakes) return null;
        float sum = 0.0F, time = viewer.tickCount + partialTick;
        Vec3 eye = viewer.getEyePosition(partialTick);
        for (Tremor tremor : TREMORS) sum += tremor.power(eye, partialTick);
        if (quakes) sum += QUAKE;
        if (sum <= 0.0F) return null;
        float power = Math.min(sum, 1.0F) * 25.0F;
        return new float[] {power * Mth.cos(time * 3.0F + 2.0F), power * Mth.cos(time * 5.0F + 1.0F), power * Mth.cos(time * 4.0F)};
    }

    /** A música de um chefe: entra e sai em dois segundos e repete enquanto a luta dura. */
    private static final class Theme extends AbstractTickableSoundInstance {
        private static final int FADE = 40;
        private final Player player;
        private final String name;
        private @Nullable MowzieCreature boss;
        private int swell = 1;

        Theme(SoundEvent sound, MowzieCreature boss, Player player) {
            super(sound, SoundSource.MUSIC, RandomSource.create());
            this.boss = boss;
            this.name = boss.music();
            this.player = player;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = 1.0F / FADE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (this.boss != null && !heard(this.boss, this.player)) this.boss = null;
            this.swell = Math.clamp(this.swell + (this.boss != null ? 1 : -1), 0, FADE);
            this.volume = this.swell / (float) FADE;
            if (this.swell == 0) this.stop();
        }
    }
}
