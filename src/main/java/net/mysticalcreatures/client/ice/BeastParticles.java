package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.fabricmc.fabric.api.client.particle.v1.ParticleGroupRegistry;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.ice.IceParticles;
import net.mysticalcreatures.entity.ice.TintParticle;
import org.jspecify.annotations.Nullable;

/** O pó da pixie, o sangue da górgona, as notas da sereia e as aparições: a do fantasma e a da sereia. */
final class BeastParticles {
    private static final ParticleRenderType SCARES = new ParticleRenderType("mysticalcreatures:ghost_scare", "MCGS");
    private static final String[] GHOSTS = {"white", "blue", "green"};

    private BeastParticles() {}

    static void register() {
        ParticleProviderRegistry.getInstance().register(TintParticle.PIXIE_DUST, sprites -> new Dust.Provider(sprites, 8.0));
        ParticleProviderRegistry.getInstance().register(TintParticle.HYDRA_VENOM, sprites -> new Dust.Provider(sprites, 4.0));
        ParticleProviderRegistry.getInstance().register(IceParticles.SERPENT_BUBBLE, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Bubble(level, x, y, z, sprites));
        ParticleProviderRegistry.getInstance().register(TintParticle.GHOST_SCARE, new Scare.Provider(false));
        ParticleProviderRegistry.getInstance().register(TintParticle.SIREN_FACE, new Scare.Provider(true));
        ParticleProviderRegistry.getInstance().register(IceParticles.BLOOD, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Blood(level, x, y, z, sprites));
        ParticleProviderRegistry.getInstance().register(IceParticles.SIREN_MUSIC, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Note(level, x, y, z, sprites));
        ParticleGroupRegistry.register(SCARES, Scares::new);
    }

    /** Um grão que nasce miúdo, cresce logo e brilha até sumir. */
    private static final class Dust extends SingleQuadParticle {
        private Dust(int color, ClientLevel level, double x, double y, double z, SpriteSet sprites, double life, RandomSource random) {
            super(level, x, y, z, 0.0, 0.0, 0.0, sprites.get(random));
            this.xd *= 0.1F;
            this.yd *= 0.1F;
            this.zd *= 0.1F;
            float shade = random.nextFloat() * 0.4F + 0.6F;
            this.rCol = (random.nextFloat() * 0.2F + 0.8F) * ARGB.redFloat(color) * shade;
            this.gCol = (random.nextFloat() * 0.2F + 0.8F) * ARGB.greenFloat(color) * shade;
            this.bCol = (random.nextFloat() * 0.2F + 0.8F) * ARGB.blueFloat(color) * shade;
            this.lifetime = (int) (life / (random.nextDouble() * 0.8 + 0.2));
        }

        @Override
        public float getQuadSize(float partialTick) {
            return this.quadSize * Math.clamp((this.age + partialTick) / this.lifetime * 32.0F, 0.0F, 1.0F);
        }

        @Override
        protected int getLightCoords(float partialTick) {
            return LightCoordsUtil.FULL_BRIGHT;
        }

        @Override
        protected SingleQuadParticle.Layer getLayer() {
            return SingleQuadParticle.Layer.TRANSLUCENT;
        }

        private record Provider(SpriteSet sprites, double life) implements ParticleProvider<TintParticle> {
            @Override
            public Particle createParticle(TintParticle dust, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
                return new Dust(dust.tint(), level, x, y, z, this.sprites, this.life, random);
            }
        }
    }

    /** A bolha grande da serpente, que se vê no fundo escuro. */
    private static final class Bubble extends SingleQuadParticle {
        private Bubble(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, 0.0, 0.0, 0.0, sprites.first());
            this.quadSize = 0.3F;
        }

        @Override
        protected int getLightCoords(float partialTick) {
            return LightCoordsUtil.FULL_BRIGHT;
        }

        @Override
        protected SingleQuadParticle.Layer getLayer() {
            return SingleQuadParticle.Layer.TRANSLUCENT;
        }
    }

    /** A gota sobe devagar e vai minguando. */
    private static final class Blood extends SingleQuadParticle {
        private Blood(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, 0.0, Math.random() * 0.2 + 0.1, 0.0, sprites.first());
            this.yd += 0.01;
            // o original freia a cada quadro: em um tique, a sessenta quadros por segundo, são três vezes
            this.friction = 0.42F;
        }

        @Override
        public float getQuadSize(float partialTick) {
            return 0.01125F * Math.max(0.0F, this.lifetime - this.age - partialTick);
        }

        @Override
        protected int getLightCoords(float partialTick) {
            return LightCoordsUtil.FULL_BRIGHT;
        }

        @Override
        protected SingleQuadParticle.Layer getLayer() {
            return SingleQuadParticle.Layer.TRANSLUCENT;
        }
    }

    /** A nota do canto, que vai mudando de cor. */
    private static final class Note extends SingleQuadParticle {
        private float hue = 1.0F;

        private Note(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, 0.0, 0.0, 0.0, sprites.first());
            this.paint();
        }

        @Override
        public void tick() {
            super.tick();
            this.hue += 0.015F;
            this.paint();
        }

        private void paint() {
            this.rCol = shade(this.hue);
            this.gCol = shade(this.hue + 1.0F / 3.0F);
            this.bCol = shade(this.hue + 2.0F / 3.0F);
        }

        private static float shade(float hue) {
            return Math.max(0.0F, Mth.sin(hue * Mth.TWO_PI) * 0.65F + 0.35F);
        }

        @Override
        protected SingleQuadParticle.Layer getLayer() {
            return SingleQuadParticle.Layer.TRANSLUCENT;
        }
    }

    /** O fantasma inteiro atravessando a vista de quem joga, de um lado ou do outro; ou a sereia, de baixo para cima. */
    private static final class Scare extends Particle {
        private final int color;
        private final boolean fromLeft, siren;

        private Scare(boolean siren, int color, ClientLevel level, double x, double y, double z, RandomSource random) {
            super(level, x, y, z);
            this.siren = siren;
            this.color = Math.floorMod(color, GHOSTS.length);
            this.fromLeft = random.nextBoolean();
            this.gravity = 0.0F;
            this.lifetime = siren ? 30 : 15;
        }

        @Override
        public ParticleRenderType getGroup() {
            return SCARES;
        }

        float time(float partialTick) {
            return this.age + partialTick;
        }

        /** De 0 a 1, quanto da passagem já foi. */
        float at(float partialTick) {
            return this.time(partialTick) / this.lifetime;
        }

        private record Provider(boolean siren) implements ParticleProvider<TintParticle> {
            @Override
            public Particle createParticle(TintParticle scare, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
                return new Scare(this.siren, scare.tint(), level, x, y, z, random);
            }
        }
    }

    private static final class Scares extends ParticleGroup<Scare> {
        private @Nullable GhostModel ghost;
        private @Nullable SirenModel siren;

        Scares(ParticleEngine engine) {
            super(engine);
        }

        @Override
        public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTick) {
            if (!Minecraft.getInstance().options.getCameraType().isFirstPerson()) return new Seen(List.of());
            if (this.ghost == null) this.ghost = new GhostModel(Minecraft.getInstance().getEntityModels().bakeLayer(JsonModels.location("ice_ghost")));
            if (this.siren == null) this.siren = new SirenModel(Minecraft.getInstance().getEntityModels().bakeLayer(JsonModels.location("ice_siren")));
            EntityModel<CreatureRenderState> ghost = this.ghost, siren = this.siren;
            return new Seen(this.particles.stream().map(scare -> see(scare, scare.siren ? siren : ghost, camera, partialTick)).toList());
        }

        private static Ghostly see(Scare scare, EntityModel<CreatureRenderState> model, Camera camera, float partialTick) {
            float at = scare.at(partialTick), turn = 150.0F * at - 60.0F;
            if (scare.fromLeft) turn = -turn;
            PoseStack poseStack = new PoseStack();
            poseStack.rotate(camera.rotation());
            // a câmera do original tinha a frente do outro lado
            poseStack.rotateDegrees(Axis.YP, 180.0F);
            if (scare.siren) {
                poseStack.rotateDegrees(Axis.XP, 150.0F * at - 60.0F);
                poseStack.scale(-1.0F, -1.0F, 1.0F);
                poseStack.translate(0.0F, -1.101F, 1.5F);
            } else {
                poseStack.rotateDegrees(Axis.YP, turn);
                poseStack.rotateDegrees(Axis.ZP, turn);
                poseStack.scale(-1.0F, -1.0F, 1.0F);
                poseStack.translate(0.0F, 0.3F, 1.25F);
            }
            CreatureRenderState state = new CreatureRenderState();
            state.ageInTicks = scare.time(partialTick);
            return new Ghostly(model, state, poseStack, scare.siren ? "siren_" + scare.color : "ghost_" + GHOSTS[scare.color], ARGB.colorFromFloat(0.05F + 0.5F * Mth.sin(at * Mth.PI), 1.0F, 1.0F, 1.0F));
        }
    }

    private record Ghostly(EntityModel<CreatureRenderState> model, CreatureRenderState state, PoseStack poseStack, String texture, int tint) {}

    private record Seen(List<Ghostly> ghosts) implements ParticleGroupRenderState {
        @Override
        public void submit(SubmitNodeCollector collector, CameraRenderState camera) {
            for (Ghostly ghost : this.ghosts) {
                collector.submitModel(ghost.model, ghost.state, ghost.poseStack, RenderTypes.entityTranslucent(IceRenderers.texture(ghost.texture)), LightCoordsUtil.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, ghost.tint, null, 0);
            }
        }
    }
}
