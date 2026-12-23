package net.mysticalcreatures.client.fangs;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.Camera;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.fangs.AcidCloud;
import net.mysticalcreatures.entity.fangs.FangParticles;
import org.joml.Quaternionf;

/** As partículas do Fangs n' Claws: fogo, explosão, fumaça, bolha, névoa e poça de ácido, a estrela do atordoado e a névoa escura. */
public final class FangParticle extends SingleQuadParticle {
    private enum Mode { FIRE, EXPLOSION, SMOKE, BUBBLE, TRAIL, CLOUD, SPLASH, STAR, FOG }

    private static final int SPLASH_FRAMES = 12, SPLASH_TICKS = 60, SPLASH_FADE = 40;
    private final Mode mode;
    private final SpriteSet sprites;
    private boolean bright;
    private int fade;
    private float grow = 1.0F;
    private final float firstSize;
    /** A estrela: de quem ela gira em volta e de que ângulo parte. */
    private int owner;
    private float offset;

    private FangParticle(Mode mode, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.mode = mode;
        this.sprites = sprites;
        this.hasPhysics = false;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        switch (mode) {
            case FIRE -> {
                this.scale((this.random.nextFloat() * 0.8F + 0.6F) * 4.0F);
                this.lifetime = 8 + this.random.nextInt(9);
                this.gravity = -0.04F;
                this.yd += this.random.nextFloat() / 120.0F;
                this.fade = 4;
                this.bright = true;
                this.uvFlip = UvFlip.randomHorizontal(this.random);
                this.setSpriteFromAge(sprites);
            }
            case EXPLOSION -> {
                this.scale(this.random.nextFloat() * 3.0F + 2.5F);
                this.lifetime = 20 + this.random.nextInt(21);
                this.grow = 1.02F;
                this.yd += this.random.nextFloat() / 100.0F + 0.0025F;
                this.fade = 8;
                this.bright = true;
                this.uvFlip = UvFlip.randomHorizontal(this.random);
                this.setSpriteFromAge(sprites);
            }
            case SMOKE -> {
                this.friction = 0.96F;
                this.gravity = -0.1F;
                this.xd = xd + (this.random.nextFloat() * 2.0F - 1.0F) * 0.04F;
                this.yd = yd + this.random.nextFloat() * 0.04F;
                this.zd = zd + (this.random.nextFloat() * 2.0F - 1.0F) * 0.04F;
                this.scale(0.75F);
                this.lifetime = (int) (8.0F / (this.random.nextFloat() * 0.8F + 0.2F));
                this.setColor(0.7F + this.random.nextFloat() * 0.3F, 0.2F + this.random.nextFloat() * 0.3F, this.random.nextFloat() * 0.08F);
                this.bright = true;
                this.setSpriteFromAge(sprites);
            }
            case BUBBLE, TRAIL -> {
                this.scale((0.9F + this.random.nextFloat() * 0.5F) * 2.0F * (mode == Mode.TRAIL ? 0.6F : 1.0F));
                this.lifetime = 10 + this.random.nextInt(11);
                this.friction = 0.95F;
            }
            case CLOUD -> {
                this.scale(7.0F);
                this.lifetime = 100 + this.random.nextInt(41);
                this.setSprite(sprites.get(this.random));
                this.alpha = 0.9F;
                this.shade();
            }
            case SPLASH -> {
                this.quadSize = 2.0F * (float) (xd > 0.0 ? xd : 1.0);
                this.xd = this.yd = this.zd = 0.0;
                this.lifetime = SPLASH_TICKS + SPLASH_FADE;
                this.roll = this.oRoll = this.random.nextInt(4) * Mth.HALF_PI;
            }
            case STAR -> {
                this.owner = (int) xd;
                this.offset = (float) yd;
                this.xd = this.yd = this.zd = 0.0;
                this.quadSize = 0.225F;
                this.lifetime = 30 + this.random.nextInt(6);
                this.bright = true;
            }
            case FOG -> {
                this.quadSize = 0.6F + this.random.nextFloat() * 0.8F;
                this.lifetime = 30 + this.random.nextInt(21);
                this.friction = 0.94F;
                this.grow = 1.025F;
                this.setColor(0.04F, 0.04F, 0.04F);
                this.alpha = 0.75F;
            }
        }
        this.firstSize = this.quadSize;
        if (mode == Mode.STAR) {
            this.orbit();
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
        }
    }

    @Override
    public void tick() {
        boolean popping = (this.mode == Mode.BUBBLE || this.mode == Mode.TRAIL) && this.age >= this.lifetime - 5;
        if (popping) this.xd = this.yd = this.zd = 0.0;
        super.tick();
        if (this.removed) return;
        this.quadSize *= this.grow;
        if (this.fade > 0 && this.age > this.lifetime - this.fade) this.alpha = Math.max(0.0F, (this.lifetime - this.age) / (float) this.fade);
        switch (this.mode) {
            case FIRE, EXPLOSION, SMOKE -> this.setSpriteFromAge(this.sprites);
            case BUBBLE, TRAIL -> {
                // estoura nos últimos cinco quadros
                int left = this.lifetime - this.age;
                if (left <= 5) this.setSprite(this.sprites.get(Math.clamp(6 - left, 1, 5), 5));
            }
            case CLOUD -> {
                this.quadSize = this.firstSize * (1.0F + (float) this.age / this.lifetime);
                if (this.age > this.lifetime - 60) this.alpha = Math.max(0.0F, this.alpha - 0.015F);
                this.shade();
            }
            case SPLASH -> {
                if (this.age > SPLASH_TICKS) this.alpha = Math.max(0.0F, 1.0F - (this.age - SPLASH_TICKS) / (float) SPLASH_FADE);
                // recolhida na garrafa, a mancha some junto
                if (this.age % 5 == 0 && this.age < SPLASH_TICKS && this.level.getEntitiesOfClass(AcidCloud.class, new AABB(this.x - 1.0, this.y - 1.0, this.z - 1.0, this.x + 1.0, this.y + 1.0, this.z + 1.0)).isEmpty()) this.remove();
            }
            case STAR -> this.orbit();
            case FOG -> this.alpha = 0.75F * (1.0F - (float) this.age / this.lifetime);
            default -> { }
        }
    }

    /** O verde do ácido escurece com a idade. */
    private void shade() {
        float t = Math.clamp((float) this.age / this.lifetime, 0.0F, 1.0F);
        this.setColor(Mth.lerp(t, 0.4627F, 0.1373F), Mth.lerp(t, 0.9451F, 0.8314F), Mth.lerp(t, 0.3294F, 0.2824F));
    }

    private void orbit() {
        Entity entity = this.level.getEntity(this.owner);
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
            this.remove();
            return;
        }
        double angle = Math.toRadians(this.age * 10.0F + this.offset), radius = living.getBbWidth() * 0.5 + 0.2;
        Vec3 view = Vec3.directionFromRotation(0.0F, living.yBodyRot).scale(living.getBbWidth() * 0.85);
        this.setPos(living.getX() + view.x + Math.cos(angle) * radius, living.getEyeY() + 0.5 + living.getBbHeight() * 0.12, living.getZ() + view.z + Math.sin(angle) * radius);
    }

    /** A poça é uma folha deitada; as outras olham para a câmera. */
    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        if (this.mode != Mode.SPLASH) {
            super.extract(state, camera, partialTick);
            return;
        }
        this.extractRotatedQuad(state, camera, new Quaternionf().rotateX(-Mth.HALF_PI).rotateZ(this.roll), partialTick);
    }

    private float row(int more) {
        int frame = Math.min(this.age * SPLASH_FRAMES / SPLASH_TICKS, SPLASH_FRAMES - 1);
        return Mth.lerp((frame + more) / (float) SPLASH_FRAMES, this.sprite.getV0(), this.sprite.getV1());
    }

    @Override
    protected float getV0() {
        return this.mode == Mode.SPLASH ? this.row(0) : super.getV0();
    }

    @Override
    protected float getV1() {
        return this.mode == Mode.SPLASH ? this.row(1) : super.getV1();
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return this.bright ? LightCoordsUtil.FULL_BRIGHT : super.getLightCoords(partialTick);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    private record Provider(Mode mode, SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
            return new FangParticle(this.mode, level, x, y, z, xd, yd, zd, this.sprites);
        }
    }

    private static void add(SimpleParticleType type, Mode mode) {
        ParticleProviderRegistry.getInstance().register(type, sprites -> new Provider(mode, sprites));
    }

    static void register() {
        add(FangParticles.FIRE, Mode.FIRE);
        add(FangParticles.FIRE_EXPLOSION, Mode.EXPLOSION);
        add(FangParticles.ORANGE_SMOKE, Mode.SMOKE);
        add(FangParticles.ACID_BUBBLE, Mode.BUBBLE);
        add(FangParticles.ACID_TRAIL, Mode.TRAIL);
        add(FangParticles.ACID_CLOUD, Mode.CLOUD);
        add(FangParticles.ACID_SPLASH, Mode.SPLASH);
        add(FangParticles.STUN_STAR, Mode.STAR);
        add(FangParticles.BLACK_FOG, Mode.FOG);
    }
}
