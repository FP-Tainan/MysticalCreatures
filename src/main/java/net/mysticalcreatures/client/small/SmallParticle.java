package net.mysticalcreatures.client.small;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.LightCoordsUtil;

/** A cura que sobe do ancião e dos livros, o pólen aceso do minipad e o rastro da fada do prado. */
final class SmallParticle extends SingleQuadParticle {
    enum Mode { HEAL, POLLEN, TRAIL }

    private final Mode mode;
    private final SpriteSet sprites;
    private final float full;

    SmallParticle(Mode mode, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.mode = mode;
        this.sprites = sprites;
        this.xd = xd;
        this.yd = mode == Mode.POLLEN ? yd * 0.2 : yd;
        this.zd = zd;
        switch (mode) {
            case HEAL -> {
                this.quadSize *= this.random.nextFloat() * 0.6F + 0.4F;
                this.lifetime = 20 + this.random.nextInt(15);
            }
            case POLLEN -> {
                this.quadSize *= 0.5F;
                this.lifetime = 10;
            }
            case TRAIL -> {
                this.quadSize *= 0.75F;
                this.gravity = 0.02F;
                this.hasPhysics = false;
                this.lifetime = 10 + this.random.nextInt(30);
            }
        }
        this.full = this.quadSize;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.removed) return;
        if (this.mode == Mode.HEAL) this.yd += this.random.nextDouble() * 0.01;
        if (this.mode != Mode.TRAIL) this.setSpriteFromAge(this.sprites);
    }

    /** O rastro cresce num instante e some encolhendo. */
    @Override
    public float getQuadSize(float partialTick) {
        if (this.mode != Mode.TRAIL) return this.full;
        float age = (this.age + partialTick) / this.lifetime;
        return this.full * Math.clamp(Math.min(age * 16.0F, (1.0F - age) * 2.0F), 0.0F, 1.0F);
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return this.mode == Mode.HEAL ? super.getLightCoords(partialTick) : LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return this.mode == Mode.HEAL ? SingleQuadParticle.Layer.OPAQUE : SingleQuadParticle.Layer.TRANSLUCENT;
    }
}
