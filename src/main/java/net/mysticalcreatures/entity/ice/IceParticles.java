package net.mysticalcreatures.entity.ice;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.mysticalcreatures.MysticalCreatures;

/** As partículas das feras que não têm cor nem tamanho a escolher. */
public final class IceParticles {
    /** O sangue da górgona decapitada. */
    public static final SimpleParticleType BLOOD = FabricParticleTypes.simple();
    /** As notas que saem da sereia que canta. */
    public static final SimpleParticleType SIREN_MUSIC = FabricParticleTypes.simple();
    /** As bolhas que a serpente marinha sopra. */
    public static final SimpleParticleType SERPENT_BUBBLE = FabricParticleTypes.simple();

    private IceParticles() {}

    static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("blood"), BLOOD);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("siren_music"), SIREN_MUSIC);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id("serpent_bubble"), SERPENT_BUBBLE);
    }
}
