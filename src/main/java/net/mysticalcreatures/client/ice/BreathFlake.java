package net.mysticalcreatures.client.ice;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.ice.BreathParticle;
import org.jspecify.annotations.Nullable;

/** O desenho de {@link BreathParticle}: a brasa ou o floco que acelera da boca do dragão até onde o sopro bate, ou, sem alvo, só paira. */
final class BreathFlake extends SingleQuadParticle {
    private final @Nullable Vec3 way;
    private final double x0, z0;
    private final float size, boost;

    private BreathFlake(BreathParticle breath, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, xd, yd, zd, breath.ice() ? sprites.get(1 + random.nextInt(2), 2) : sprites.get(0, 2));
        this.x0 = x;
        this.z0 = z;
        this.size = breath.size();
        this.boost = 0.015F + random.nextFloat() * 0.015F;
        this.way = breath.at() == null ? null : breath.at().add(spread(random), spread(random), spread(random)).subtract(x, y, z);
        this.lifetime = this.way == null ? 10 : 30;
    }

    private static double spread(RandomSource random) {
        return (random.nextFloat() - random.nextFloat()) * 3.5;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.way == null) {
            this.xd += (this.x0 - this.x) * -0.01F * this.size * this.random.nextFloat();
            this.zd += (this.z0 - this.z) * -0.01F * this.size * this.random.nextFloat();
            this.yd += 0.015F * this.random.nextFloat();
        } else {
            this.xd += this.way.x * this.boost;
            this.yd += this.way.y * this.boost;
            this.zd += this.way.z * this.boost;
        }
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    private record Provider(SpriteSet sprites) implements ParticleProvider<BreathParticle> {
        @Override
        public Particle createParticle(BreathParticle breath, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new BreathFlake(breath, level, x, y, z, xd, yd, zd, this.sprites, random);
        }
    }

    static void register() {
        ParticleProviderRegistry.getInstance().register(BreathParticle.TYPE, Provider::new);
    }
}
