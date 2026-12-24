package net.mysticalcreatures.entity.ice;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.mysticalcreatures.MysticalCreatures;

/** As partículas do Ice and Fire que só mudam por um número: a cor, ou quem aparece. */
public record TintParticle(ParticleType<TintParticle> type, int tint) implements ParticleOptions {
    /** O pó que cai da pixie, na cor dela. */
    public static final ParticleType<TintParticle> PIXIE_DUST = type(false);
    /** O fantasma que passa na cara de quem joga; o número é a cor dele. */
    public static final ParticleType<TintParticle> GHOST_SCARE = type(true);
    /** O rosto da sereia na vista de quem ela enfeitiçou; o número é o cabelo dela. */
    public static final ParticleType<TintParticle> SIREN_FACE = type(true);
    /** O veneno que a hidra sopra. */
    public static final ParticleType<TintParticle> HYDRA_VENOM = type(false);

    private static ParticleType<TintParticle> type(boolean always) {
        // o tipo entra em cada partícula, e só existe depois de criado
        @SuppressWarnings("unchecked")
        ParticleType<TintParticle>[] own = new ParticleType[1];
        own[0] = FabricParticleTypes.complex(always, Codec.INT.optionalFieldOf("tint", 0).xmap(tint -> new TintParticle(own[0], tint), TintParticle::tint),
                ByteBufCodecs.VAR_INT.map(tint -> new TintParticle(own[0], tint), TintParticle::tint).cast());
        return own[0];
    }

    static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("pixie_dust"), PIXIE_DUST);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("ghost_scare"), GHOST_SCARE);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("siren_face"), SIREN_FACE);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("hydra_venom"), HYDRA_VENOM);
    }

    @Override
    public ParticleType<?> getType() {
        return this.type;
    }
}
