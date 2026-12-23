package net.mysticalcreatures.entity.fangs;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.mysticalcreatures.MysticalCreatures;

/** As partículas do Fangs n' Claws; o desenho de cada uma está em {@code client/fangs/FangParticle}. */
public final class FangParticles {
    public static final SimpleParticleType FIRE = FabricParticleTypes.simple(), FIRE_EXPLOSION = FabricParticleTypes.simple(true), ORANGE_SMOKE = FabricParticleTypes.simple();
    /** A bolha do ácido, a menor do rastro da cuspida, a névoa e a poça que se espalha no chão. */
    public static final SimpleParticleType ACID_BUBBLE = FabricParticleTypes.simple(), ACID_TRAIL = FabricParticleTypes.simple(), ACID_CLOUD = FabricParticleTypes.simple(true),
            ACID_SPLASH = FabricParticleTypes.simple(true);
    /** A estrela que gira na cabeça de quem está atordoado: a velocidade leva o número da entidade e o ângulo de partida. */
    public static final SimpleParticleType STUN_STAR = FabricParticleTypes.simple();
    public static final SimpleParticleType BLACK_FOG = FabricParticleTypes.simple();

    private FangParticles() {}

    static void register() {
        add("fang_fire", FIRE);
        add("fire_explosion", FIRE_EXPLOSION);
        add("orange_smoke", ORANGE_SMOKE);
        add("acid_bubble", ACID_BUBBLE);
        add("acid_trail", ACID_TRAIL);
        add("acid_cloud", ACID_CLOUD);
        add("acid_splash", ACID_SPLASH);
        add("stun_star", STUN_STAR);
        add("black_fog", BLACK_FOG);
    }

    private static void add(String id, SimpleParticleType type) {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, MysticalCreatures.id(id), type);
    }
}
