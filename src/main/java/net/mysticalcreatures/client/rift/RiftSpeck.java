package net.mysticalcreatures.client.rift;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;

/** Nasce longe e volta para o corpo, crescendo, como a partícula roxa dos endermen do jogo. */
final class RiftSpeck extends SingleQuadParticle {
    private final double startX, startY, startZ;
    private final SpriteSet sprites;
    /** O floco de neve muda de quadro com a idade. */
    private final boolean melts;

    RiftSpeck(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, boolean melts) {
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.setPos(x, y, z);
        this.startX = x;
        this.startY = y;
        this.startZ = z;
        this.quadSize = 0.1F * (this.random.nextFloat() * 0.2F + 0.5F);
        this.lifetime = (int) (Math.random() * 10.0) + 40;
        this.sprites = sprites;
        this.melts = melts;
        if (melts) this.setSpriteFromAge(sprites);
    }

    @Override
    protected Layer getLayer() {
        return Layer.OPAQUE;
    }

    @Override
    public void move(double x, double y, double z) {
        this.setBoundingBox(this.getBoundingBox().move(x, y, z));
        this.setLocationFromBoundingbox();
    }

    @Override
    public float getQuadSize(float partialTick) {
        float left = 1.0F - (this.age + partialTick) / this.lifetime;
        return this.quadSize * (1.0F - left * left);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        float life = (float) this.age / this.lifetime, out = 1.0F - (-life + life * life * 2.0F);
        this.x = this.startX + this.xd * out;
        this.y = this.startY + this.yd * out + (1.0F - life);
        this.z = this.startZ + this.zd * out;
        if (this.melts) this.setSpriteFromAge(this.sprites);
    }
}
