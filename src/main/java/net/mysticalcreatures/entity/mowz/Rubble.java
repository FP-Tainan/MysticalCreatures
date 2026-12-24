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
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.MysticalCreatures;

/**
 * O entulho da geomancia: um pedacinho de bloco que voa e cai, ou que gira em volta de onde nasceu. Na órbita ({@code turns} diferente
 * de zero) ele dá tantas voltas a partir de {@code phase}, do raio {@code near} ao raio {@code wide}, e sobe {@code rise} blocos.
 */
public record Rubble(BlockState state, float size, int life, float drag, float gravity, float phase, float turns, float near, float wide, float rise) implements ParticleOptions {
    public static final ParticleType<Rubble> TYPE = FabricParticleTypes.complex(true, codec(), StreamCodec.of(Rubble::write, Rubble::read));

    private static MapCodec<Rubble> codec() {
        return RecordCodecBuilder.mapCodec(in -> in.group(
                BlockState.CODEC.fieldOf("state").forGetter(Rubble::state), Codec.FLOAT.fieldOf("size").forGetter(Rubble::size), Codec.INT.fieldOf("life").forGetter(Rubble::life),
                Codec.FLOAT.optionalFieldOf("drag", 0.94F).forGetter(Rubble::drag), Codec.FLOAT.optionalFieldOf("gravity", 1.0F).forGetter(Rubble::gravity),
                Codec.FLOAT.optionalFieldOf("phase", 0.0F).forGetter(Rubble::phase), Codec.FLOAT.optionalFieldOf("turns", 0.0F).forGetter(Rubble::turns),
                Codec.FLOAT.optionalFieldOf("near", 0.0F).forGetter(Rubble::near), Codec.FLOAT.optionalFieldOf("wide", 0.0F).forGetter(Rubble::wide),
                Codec.FLOAT.optionalFieldOf("rise", 0.0F).forGetter(Rubble::rise)).apply(in, Rubble::new));
    }

    private static final StreamCodec<io.netty.buffer.ByteBuf, BlockState> STATE = ByteBufCodecs.idMapper(Block::stateById, Block::getId);

    private static void write(RegistryFriendlyByteBuf buf, Rubble rubble) {
        STATE.encode(buf, rubble.state);
        buf.writeVarInt(rubble.life);
        for (float value : new float[] {rubble.size, rubble.drag, rubble.gravity, rubble.phase, rubble.turns, rubble.near, rubble.wide, rubble.rise}) buf.writeFloat(value);
    }

    private static Rubble read(RegistryFriendlyByteBuf buf) {
        BlockState state = STATE.decode(buf);
        int life = buf.readVarInt();
        float[] v = new float[8];
        for (int i = 0; i < v.length; i++) v[i] = buf.readFloat();
        return new Rubble(state, v[0], life, v[1], v[2], v[3], v[4], v[5], v[6], v[7]);
    }

    static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("rubble"), TYPE);
    }

    @Override
    public ParticleType<?> getType() {
        return TYPE;
    }

    /** O que salta do chão e cai; a medida é a do original (um décimo de bloco). */
    public static Rubble fly(BlockState state, double size, int life) {
        return new Rubble(state, (float) Math.max(0.01, size * 0.1), life, 0.94F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    /** O que gira em volta do ponto onde nasce, cresce, sobe e some. */
    public static Rubble orbit(BlockState state, double size, int life, double phase, double turns, double near, double wide, double rise) {
        return new Rubble(state, (float) Math.max(0.01, size * 0.1), life, 1.0F, 0.0F, (float) phase, (float) turns, (float) near, (float) wide, (float) rise);
    }
}
