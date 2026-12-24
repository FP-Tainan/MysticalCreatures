package net.mysticalcreatures.client.mowz;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.mysticalcreatures.entity.mowz.Puff;
import org.joml.Quaternionf;

/** O desenho de {@link Puff}: cresce ou encolhe, some do jeito dela e olha para a câmera, ou fica parada como uma folha que se vê dos dois lados. */
final class MowzParticle extends SingleQuadParticle {
    private static final int FLAKES = 8, SPRITES = Puff.Sprite.values().length - 1 + FLAKES;
    private final Puff puff;

    private MowzParticle(Puff puff, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(puff.sprite().ordinal() + (puff.sprite() == Puff.Sprite.SNOW ? random.nextInt(FLAKES) : 0), SPRITES - 1));
        this.puff = puff;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.lifetime = Math.max(1, puff.life());
        this.friction = puff.drag();
        this.gravity = puff.gravity();
        this.hasPhysics = false;
        this.setColor(ARGB.red(puff.color()) / 255.0F, ARGB.green(puff.color()) / 255.0F, ARGB.blue(puff.color()) / 255.0F);
        this.alpha = this.shade(0.0F);
    }

    private float shade(float share) {
        return Math.clamp(this.puff.alpha() * switch (this.puff.fade()) {
            case NONE -> 1.0F;
            case OUT -> 1.0F - share;
            case IN -> share;
            case PULSE -> 4.0F * share * (1.0F - share);
            case CLOUD -> (float) (1.0 - Math.exp(5.0F * (share - 1.0F)) - Math.pow(2000.0, -share));
            case SNOW -> (float) (1.0 - Math.exp(10.0F * (share - 1.0F)) - Math.pow(2000.0, -share));
        }, 0.0F, 1.0F);
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        this.roll += this.puff.spin();
        super.tick();
    }

    @Override
    public float getQuadSize(float partialTick) {
        float share = Math.min((this.age + partialTick) / this.lifetime, 1.0F), size = Mth.lerp(share, this.puff.from(), this.puff.to());
        return this.puff.sprite() == Puff.Sprite.SPARKLE && this.puff.fade() == Puff.Fade.PULSE ? size * 4.0F * share * (1.0F - share) : size;
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        this.alpha = this.shade(Math.min((this.age + partialTick) / this.lifetime, 1.0F));
        if (this.alpha <= 0.004F) return;
        if (!this.puff.flat()) {
            super.extract(state, camera, partialTick);
            return;
        }
        float roll = Mth.lerp(partialTick, this.oRoll, this.roll);
        this.extractRotatedQuad(state, camera, new Quaternionf().rotateY(this.puff.yaw()).rotateX(this.puff.pitch()).rotateZ(roll), partialTick);
        this.extractRotatedQuad(state, camera, new Quaternionf().rotateY(this.puff.yaw()).rotateX(this.puff.pitch()).rotateY(Mth.PI).rotateZ(-roll), partialTick);
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return this.puff.bright() ? LightCoordsUtil.FULL_BRIGHT : super.getLightCoords(partialTick);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    private record Provider(SpriteSet sprites) implements ParticleProvider<Puff> {
        @Override
        public Particle createParticle(Puff puff, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new MowzParticle(puff, level, x, y, z, xd, yd, zd, this.sprites, random);
        }
    }

    static void register() {
        ParticleProviderRegistry.getInstance().register(Puff.TYPE, Provider::new);
    }
}
