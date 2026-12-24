package net.mysticalcreatures.entity.ice;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/** A chama ou o floco do sopro: voa para {@code at} cada vez mais depressa; sem destino, só paira onde nasceu. */
public record BreathParticle(boolean ice, float size, @Nullable Vec3 at) implements ParticleOptions {
    public static final ParticleType<BreathParticle> TYPE = FabricParticleTypes.complex(true, codec(), StreamCodec.of(BreathParticle::write, BreathParticle::read));

    private static MapCodec<BreathParticle> codec() {
        return RecordCodecBuilder.mapCodec(in -> in.group(
                Codec.BOOL.optionalFieldOf("ice", false).forGetter(BreathParticle::ice), Codec.FLOAT.optionalFieldOf("size", 1.0F).forGetter(BreathParticle::size),
                Vec3.CODEC.optionalFieldOf("at").forGetter(particle -> Optional.ofNullable(particle.at)))
                .apply(in, (ice, size, at) -> new BreathParticle(ice, size, at.orElse(null))));
    }

    private static void write(RegistryFriendlyByteBuf buf, BreathParticle particle) {
        buf.writeBoolean(particle.ice);
        buf.writeFloat(particle.size);
        buf.writeBoolean(particle.at != null);
        if (particle.at != null) Vec3.STREAM_CODEC.encode(buf, particle.at);
    }

    private static BreathParticle read(RegistryFriendlyByteBuf buf) {
        return new BreathParticle(buf.readBoolean(), buf.readFloat(), buf.readBoolean() ? Vec3.STREAM_CODEC.decode(buf) : null);
    }

    static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("dragon_breath"), TYPE);
    }

    @Override
    public ParticleType<?> getType() {
        return TYPE;
    }
}
