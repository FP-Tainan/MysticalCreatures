package net.mysticalcreatures.entity.small;

import java.util.List;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.mysticalcreatures.MysticalCreatures;

/** As partículas da fatia 29: a cura do ancião, o pólen que o minipad solta de noite, na ordem das cores dele, e o rastro da fada do prado. */
public final class SmallEffects {
    public static SimpleParticleType CACTEM_HEAL;
    public static List<SimpleParticleType> MINIPAD_POLLEN, PIXIE_TRAIL;

    private SmallEffects() {}

    static void register() {
        CACTEM_HEAL = particle("cactem_heal");
        MINIPAD_POLLEN = List.of(particle("pink_pollen"), particle("light_pink_pollen"), particle("yellow_pollen"));
        PIXIE_TRAIL = List.of(particle("pink_pixie_trail"), particle("blue_pixie_trail"), particle("purple_pixie_trail"));
    }

    private static SimpleParticleType particle(String id) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id(id), FabricParticleTypes.simple());
    }
}
