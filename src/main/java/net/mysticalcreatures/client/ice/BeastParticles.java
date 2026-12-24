package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.client.particle.v1.ParticleGroupRegistry;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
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
import net.mysticalcreatures.entity.ice.TintParticle;
import org.jspecify.annotations.Nullable;

/** O pó da pixie e o susto do fantasma. */
final class BeastParticles {
    private static final ParticleRenderType SCARES = new ParticleRenderType("mysticalcreatures:ghost_scare", "MCGS");
    private static final String[] GHOSTS = {"white", "blue", "green"};

    private BeastParticles() {}

    static void register() {
        ParticleProviderRegistry.getInstance().register(TintParticle.PIXIE_DUST, Dust.Provider::new);
        ParticleProviderRegistry.getInstance().register(TintParticle.GHOST_SCARE, new Scare.Provider());
        ParticleGroupRegistry.register(SCARES, Scares::new);
    }

    /** Um grão que nasce miúdo, cresce logo e brilha até sumir. */
    private static final class Dust extends SingleQuadParticle {
        private Dust(int color, ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
            super(level, x, y, z, 0.0, 0.0, 0.0, sprites.get(random));
            this.xd *= 0.1F;
            this.yd *= 0.1F;
            this.zd *= 0.1F;
            float shade = random.nextFloat() * 0.4F + 0.6F;
            this.rCol = (random.nextFloat() * 0.2F + 0.8F) * ARGB.redFloat(color) * shade;
            this.gCol = (random.nextFloat() * 0.2F + 0.8F) * ARGB.greenFloat(color) * shade;
            this.bCol = (random.nextFloat() * 0.2F + 0.8F) * ARGB.blueFloat(color) * shade;
            this.lifetime = (int) (8.0 / (random.nextDouble() * 0.8 + 0.2));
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

        private record Provider(SpriteSet sprites) implements ParticleProvider<TintParticle> {
            @Override
            public Particle createParticle(TintParticle dust, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
                return new Dust(dust.tint(), level, x, y, z, this.sprites, random);
            }
        }
    }

    /** O fantasma inteiro atravessando a vista de quem joga, de um lado ou do outro. */
    private static final class Scare extends Particle {
        private final int color;
        private final boolean fromLeft;

        private Scare(int color, ClientLevel level, double x, double y, double z, RandomSource random) {
            super(level, x, y, z);
            this.color = Math.floorMod(color, GHOSTS.length);
            this.fromLeft = random.nextBoolean();
            this.gravity = 0.0F;
            this.lifetime = 15;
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

        private static final class Provider implements ParticleProvider<TintParticle> {
            @Override
            public Particle createParticle(TintParticle scare, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
                return new Scare(scare.tint(), level, x, y, z, random);
            }
        }
    }

    private static final class Scares extends ParticleGroup<Scare> {
        private @Nullable GhostModel model;

        Scares(ParticleEngine engine) {
            super(engine);
        }

        @Override
        public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTick) {
            if (!Minecraft.getInstance().options.getCameraType().isFirstPerson()) return new Seen(List.of());
            if (this.model == null) this.model = new GhostModel(Minecraft.getInstance().getEntityModels().bakeLayer(JsonModels.location("ice_ghost")));
            GhostModel model = Objects.requireNonNull(this.model);
            return new Seen(this.particles.stream().map(scare -> see(scare, model, camera, partialTick)).toList());
        }

        private static Ghostly see(Scare scare, GhostModel model, Camera camera, float partialTick) {
            float at = scare.at(partialTick), turn = 150.0F * at - 60.0F;
            if (scare.fromLeft) turn = -turn;
            PoseStack poseStack = new PoseStack();
            poseStack.rotate(camera.rotation());
            poseStack.rotateDegrees(Axis.YP, turn);
            poseStack.rotateDegrees(Axis.ZP, turn);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, 0.3F, 1.25F);
            CreatureRenderState state = new CreatureRenderState();
            state.ageInTicks = scare.time(partialTick);
            return new Ghostly(model, state, poseStack, scare.color, ARGB.colorFromFloat(0.05F + 0.5F * Mth.sin(at * Mth.PI), 1.0F, 1.0F, 1.0F));
        }
    }

    private record Ghostly(GhostModel model, CreatureRenderState state, PoseStack poseStack, int ghost, int tint) {}

    private record Seen(List<Ghostly> ghosts) implements ParticleGroupRenderState {
        @Override
        public void submit(SubmitNodeCollector collector, CameraRenderState camera) {
            for (Ghostly ghost : this.ghosts) {
                collector.submitModel(ghost.model, ghost.state, ghost.poseStack, RenderTypes.entityTranslucent(IceRenderers.texture("ghost_" + GHOSTS[ghost.ghost])), LightCoordsUtil.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, ghost.tint, null, 0);
            }
        }
    }
}
