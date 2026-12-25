package net.mysticalcreatures.entity.rift;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.mysticalcreatures.MysticalCreatures;

/** As partículas dos endermen: todas voltam para o corpo de quem as soltou, como as roxas do jogo. */
public final class RiftEffects {
    public static final SimpleParticleType SAND = FabricParticleTypes.simple(), DUST = FabricParticleTypes.simple(), SNOW = FabricParticleTypes.simple(), BUBBLE = FabricParticleTypes.simple(),
            SOUL = FabricParticleTypes.simple(), FRIEND = FabricParticleTypes.simple();

    private RiftEffects() {}

    public static void register() {
        put("rift_sand", SAND);
        put("rift_dust", DUST);
        put("rift_snow", SNOW);
        put("rift_bubble", BUBBLE);
        put("rift_soul", SOUL);
        put("rift_friend", FRIEND);
    }

    private static void put(String id, SimpleParticleType type) {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id(id), type);
    }
}
