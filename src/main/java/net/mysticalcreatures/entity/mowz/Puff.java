package net.mysticalcreatures.entity.mowz;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.mysticalcreatures.MysticalCreatures;

/**
 * A partícula das criaturas do Mowzie's Mobs. O original tem um tipo por desenho e peças que se somam; aqui é uma só, com o
 * desenho, a cor, o tamanho no começo e no fim, a vida e para onde ela olha (a câmera, ou uma folha parada no ar).
 */
public record Puff(Sprite sprite, int color, float alpha, float from, float to, int life, boolean flat, float yaw, float pitch, float drag, float gravity, float spin, Fade fade, boolean bright)
        implements ParticleOptions {
    /** Os desenhos, na ordem de {@code particles/puff.json}. */
    public enum Sprite { CLOUD, RING, RING_BIG, RING_SPARKS, BURST_IN, BURST_OUT, BURST_MESSY, ORB, GLOW, PIXEL, FLARE, FLARE_RADIAL, SUN, SUN_NOVA, SPARKLE, EYE, BUBBLE, LEAF, ARROW_HEAD,
        MOON_FULL, MOON_GIBBOUS, MOON_HALF, MOON_CRESCENT, MOON_NEW, SNOW }

    /** Como ela some: a névoa entra e sai devagar e quase transparente; o floco aparece e some; o anel vai perdendo a cor; o pulso cresce até a metade e volta. */
    public enum Fade { NONE, OUT, CLOUD, SNOW, IN, PULSE }

    public static final ParticleType<Puff> TYPE = FabricParticleTypes.complex(true, codec(), StreamCodec.of(Puff::write, Puff::read));

    private static MapCodec<Puff> codec() {
        return RecordCodecBuilder.mapCodec(in -> in.group(
                Codec.INT.xmap(i -> Sprite.values()[i], Sprite::ordinal).fieldOf("sprite").forGetter(Puff::sprite), Codec.INT.optionalFieldOf("color", 0xFFFFFF).forGetter(Puff::color),
                Codec.FLOAT.optionalFieldOf("alpha", 1.0F).forGetter(Puff::alpha), Codec.FLOAT.fieldOf("from").forGetter(Puff::from), Codec.FLOAT.fieldOf("to").forGetter(Puff::to),
                Codec.INT.fieldOf("life").forGetter(Puff::life), Codec.BOOL.optionalFieldOf("flat", false).forGetter(Puff::flat), Codec.FLOAT.optionalFieldOf("yaw", 0.0F).forGetter(Puff::yaw),
                Codec.FLOAT.optionalFieldOf("pitch", 0.0F).forGetter(Puff::pitch), Codec.FLOAT.optionalFieldOf("drag", 0.98F).forGetter(Puff::drag),
                Codec.FLOAT.optionalFieldOf("gravity", 0.0F).forGetter(Puff::gravity), Codec.FLOAT.optionalFieldOf("spin", 0.0F).forGetter(Puff::spin),
                Codec.INT.xmap(i -> Fade.values()[i], Fade::ordinal).optionalFieldOf("fade", Fade.OUT).forGetter(Puff::fade), Codec.BOOL.optionalFieldOf("bright", false).forGetter(Puff::bright))
                .apply(in, Puff::new));
    }

    private static void write(RegistryFriendlyByteBuf buf, Puff puff) {
        buf.writeByte(puff.sprite.ordinal());
        buf.writeInt(puff.color);
        for (float value : new float[] {puff.alpha, puff.from, puff.to, puff.yaw, puff.pitch, puff.drag, puff.gravity, puff.spin}) buf.writeFloat(value);
        buf.writeVarInt(puff.life);
        buf.writeByte(puff.fade.ordinal() << 2 | (puff.flat ? 1 : 0) | (puff.bright ? 2 : 0));
    }

    private static Puff read(RegistryFriendlyByteBuf buf) {
        Sprite sprite = Sprite.values()[buf.readByte()];
        int color = buf.readInt();
        float[] v = new float[8];
        for (int i = 0; i < v.length; i++) v[i] = buf.readFloat();
        int life = buf.readVarInt(), flags = buf.readByte();
        return new Puff(sprite, color, v[0], v[1], v[2], life, (flags & 1) != 0, v[3], v[4], v[5], v[6], v[7], Fade.values()[flags >> 2], (flags & 2) != 0);
    }

    static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("puff"), TYPE);
    }

    @Override
    public ParticleType<?> getType() {
        return TYPE;
    }

    // ---------------------------------------------------------------- as de sempre, nas medidas do original

    public static int rgb(double r, double g, double b) {
        return (int) (Math.clamp(r, 0.0, 1.0) * 255.0) << 16 | (int) (Math.clamp(g, 0.0, 1.0) * 255.0) << 8 | (int) (Math.clamp(b, 0.0, 1.0) * 255.0);
    }

    public static Puff of(Sprite sprite, int color, double from, double to, int life) {
        return new Puff(sprite, color, 1.0F, (float) from, (float) to, life, false, 0.0F, 0.0F, 0.98F, 0.0F, 0.0F, Fade.OUT, true);
    }

    /** O anel que cresce e some; a medida é a do original (um décimo de bloco). */
    public static Puff ring(int color, double size, int life) {
        return of(Sprite.RING, color, 0.0, size * 0.1, life);
    }

    /** A névoa macia; a medida é a do original (um vigésimo de bloco). */
    public static Puff cloud(int color, double size, int life, boolean grows) {
        double real = size * 0.05;
        return new Puff(Sprite.CLOUD, color, 0.2F, (float) (grows ? real * 0.3 : real), (float) real, life, false, 0.0F, 0.0F, 0.96F, 0.0F, 0.0F, Fade.CLOUD, false);
    }

    public static Puff snow(int life) {
        return new Puff(Sprite.SNOW, 0xFFFFFF, 1.0F, 0.15F, 0.15F, life, false, 0.0F, 0.0F, 0.98F, 0.0F, 0.0F, Fade.SNOW, false);
    }

    /** A bolinha de luz; a medida é a do original (um décimo de bloco). */
    public static Puff orb(int color, double size, int life) {
        return of(Sprite.ORB, color, size * 0.1, size * 0.1, life);
    }

    /** Parada no ar como uma folha, virada para este rumo (em radianos). */
    public Puff facing(double yaw, double pitch) {
        return new Puff(this.sprite, this.color, this.alpha, this.from, this.to, this.life, true, (float) yaw, (float) pitch, this.drag, this.gravity, this.spin, this.fade, this.bright);
    }

    /** Deitada no chão. */
    public Puff onGround() {
        return this.facing(0.0, Math.PI / 2.0);
    }

    public Puff alpha(double alpha) {
        return new Puff(this.sprite, this.color, (float) alpha, this.from, this.to, this.life, this.flat, this.yaw, this.pitch, this.drag, this.gravity, this.spin, this.fade, this.bright);
    }

    public Puff fade(Fade fade) {
        return new Puff(this.sprite, this.color, this.alpha, this.from, this.to, this.life, this.flat, this.yaw, this.pitch, this.drag, this.gravity, this.spin, fade, this.bright);
    }

    /** O freio no ar, a queda e quanto gira por tick (em radianos). */
    public Puff moving(double drag, double gravity, double spin) {
        return new Puff(this.sprite, this.color, this.alpha, this.from, this.to, this.life, this.flat, this.yaw, this.pitch, (float) drag, (float) gravity, (float) spin, this.fade, this.bright);
    }
}
