package net.mysticalcreatures.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * Os corvos do espantalho (Legendary Creatures): o desenho é uma textura animada de 12 quadros, que o atlas das
 * partículas toca sozinho. Sobem com o empurrão de quem os solta, sem gravidade, trocam de rumo a cada 5 ticks e somem
 * nos últimos 20% da vida.
 */
final class CrowParticle extends SingleQuadParticle {
    private float angle;

    private CrowParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, xd, yd, zd, sprites.first());
        this.angle = this.random.nextFloat() * (float) (Math.PI * 2);
        float size = 0.5F + this.random.nextFloat() * 0.5F;
        this.lifetime = this.random.nextInt(10) + (int) (20.0F * size);
        this.quadSize *= size * 0.8F + this.random.nextFloat() * 0.4F;
        this.xd = xd / size;
        this.yd = yd / size + this.random.nextDouble() * 0.05;
        this.zd = zd / size;
        this.gravity = 0.0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.age % 5 == 0) this.angle = this.random.nextFloat() * (float) (Math.PI * 2);
        this.xd += Math.cos(this.angle) * 5.0E-4;
        this.zd += Math.sin(this.angle) * 5.0E-4;
        float life = (float) this.age / this.lifetime;
        this.alpha = life < 0.8F ? 1.0F : Math.max(0.0F, 1.0F - (life - 0.8F) * 5.0F);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                RandomSource random) {
            return new CrowParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
