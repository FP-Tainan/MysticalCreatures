package net.mysticalcreatures.client.mowz;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.mysticalcreatures.entity.mowz.Rubble;

/** O desenho de {@link Rubble}: o pedacinho de bloco do jogo, com o tamanho, o freio e a órbita dele. */
final class RubbleParticle extends TerrainParticle {
    private final Rubble rubble;
    private final double cx, cy, cz;

    private RubbleParticle(Rubble rubble, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
        super(level, x, y, z, 0.0, 0.0, 0.0, rubble.state());
        this.rubble = rubble;
        this.cx = x;
        this.cy = y;
        this.cz = z;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.lifetime = Math.max(1, rubble.life());
        this.friction = rubble.drag();
        this.gravity = rubble.gravity();
        this.quadSize = rubble.size();
        this.hasPhysics = false;
        if (this.orbits()) {
            this.circle(0.0F);
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
        }
    }

    private boolean orbits() {
        return this.rubble.turns() != 0.0F;
    }

    private void circle(float share) {
        float angle = Mth.TWO_PI * (this.rubble.phase() + this.rubble.turns() * share), radius = Mth.lerp(share, this.rubble.near(), this.rubble.wide());
        this.setPos(this.cx + this.xd * this.age + Mth.sin(angle) * radius, this.cy + this.yd * this.age + this.rubble.rise() * share, this.cz + this.zd * this.age + Mth.cos(angle) * radius);
    }

    @Override
    public void tick() {
        if (!this.orbits()) {
            super.tick();
            return;
        }
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) this.remove();
        else this.circle((float) this.age / this.lifetime);
    }

    /** Na órbita ele cresce no primeiro décimo da vida e encolhe no último. */
    @Override
    public float getQuadSize(float partialTick) {
        if (!this.orbits()) return this.quadSize;
        float share = Math.min((this.age + partialTick) / this.lifetime, 1.0F);
        return this.quadSize * Math.clamp(Math.min(share, 1.0F - share) * 10.0F, 0.0F, 1.0F);
    }

    static void register() {
        ParticleProviderRegistry.getInstance().register(Rubble.TYPE, (Rubble rubble, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) -> make(rubble, level, x, y, z, xd, yd, zd));
    }

    private static Particle make(Rubble rubble, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
        return rubble.state().isAir() ? null : new RubbleParticle(rubble, level, x, y, z, xd, yd, zd);
    }
}
