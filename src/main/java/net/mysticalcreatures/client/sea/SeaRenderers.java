package net.mysticalcreatures.client.sea;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.saint.SaintModel;
import net.mysticalcreatures.entity.sea.Colossoteus;
import net.mysticalcreatures.entity.sea.SeaCreature;
import net.mysticalcreatures.entity.sea.SeaEffects;
import net.mysticalcreatures.entity.sea.SeaEntities;
import net.mysticalcreatures.entity.sea.Sonar;

/** O desenho das criaturas do mar, do pulso de sonar e da faísca do choque. */
public final class SeaRenderers {
    private static final Map<String, Boolean> PRESENT = new HashMap<>();

    private SeaRenderers() {}

    public static void register() {
        // o segundo modelo é o do filhote e o terceiro, o do salto
        kind("colossoteus", 2.5F, "sea_colossoteus", "sea_baby_colossoteus", "sea_colossoteus_breach");
        kind("gran_maja", 2.0F, "sea_gran_maja");
        kind("alpha_reaverfish", 2.5F, "sea_alpha_reaverfish");
        // de pé, enterrado e nadando
        kind("maka_maka", 0.5F, "sea_maka_maka", "sea_maka_maka_buried", "sea_maka_maka_swim");
        for (String id : new String[] {"reaverfish", "bathotrap", "cnidaria", "megastar", "octus", "riffhead", "sea_sludge", "vertebrat", "zapfin", "ocean_dragon", "mermorph"}) kind(id, (float) Kind.byId(id).width * 0.45F, id.startsWith("sea_") ? id : "sea_" + id);
        kind("sea_phantom", 0.6F, "sea_phantom");
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, SeaEntities.SONAR, SonarRenderer::new);
        ParticleProviderRegistry.getInstance().register(SeaEffects.ELECTRICITY, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Spark(level, x, y, z, sprites));
    }

    private static void kind(String id, float shadow, String... models) {
        Kind kind = Kind.byId(id);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> {
            List<EntityModel<CreatureRenderState>> baked = new ArrayList<>();
            for (String model : models) baked.add(new SaintModel(model));
            return new CreatureRenderer(context, kind, baked, shadow);
        });
    }

    private static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/" + name + ".png");
    }

    public static void extract(SeaCreature creature, CreatureRenderState state) {
        List<String> skins = creature.kind().variants;
        state.mowz.texture = creature instanceof Colossoteus && state.ice.baby ? "sea/baby_colossoteus" : skins.get(Math.floorMod(creature.getVariant(), skins.size()));
        // o filhote tem modelo e medida próprios
        state.ageScale = 1.0F;
        // quem embica com o corpo todo não dobra a cabeça de novo
        if (state.ice.pitch != 0.0F) state.xRot = 0.0F;
    }

    /** Embica em volta do meio do corpo. */
    public static void scale(CreatureRenderState state, PoseStack poseStack) {
        if (state.ice.pitch == 0.0F) return;
        float middle = state.boundingBoxHeight * 0.5F;
        poseStack.translate(0.0F, -middle, 0.0F);
        poseStack.rotateDegrees(Axis.XP, state.ice.pitch);
        poseStack.translate(0.0F, middle, 0.0F);
    }

    /** O que brilha no escuro do fundo. */
    public static final class Glow extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        public Glow(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.isInvisible) return;
            String name = state.mowz.texture + "_e";
            if (PRESENT.computeIfAbsent(name, key -> Minecraft.getInstance().getResourceManager().getResource(texture(key)).isPresent()))
                collector.order(2).submitModel(this.getParentModel(), state, poseStack, RenderTypes.eyes(texture(name)), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }

    /** O pulso: três anéis, um atrás do outro, que se abrem conforme andam. */
    private static final class SonarRenderer extends EntityRenderer<Sonar, SonarRenderer.State> {
        private static final Identifier RING = texture("sea/sonar");

        static final class State extends EntityRenderState {
            Vec3 way = Vec3.ZERO;
        }

        SonarRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(Sonar sonar, State state, float partialTick) {
            super.extractRenderState(sonar, state, partialTick);
            state.way = sonar.getDeltaMovement();
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            Vec3 way = state.way.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : state.way.normalize();
            poseStack.pushPose();
            poseStack.translate(0.0F, state.boundingBoxHeight * 0.5F, 0.0F);
            poseStack.rotateDegrees(Axis.YP, (float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
            poseStack.rotateDegrees(Axis.XP, (float) (-Math.asin(way.y) * Mth.RAD_TO_DEG));
            float open = Math.min(1.0F, state.ageInTicks / 12.0F);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(RING), (pose, buffer) -> {
                for (int ring = 0; ring < 3; ring++) {
                    float half = (0.5F + open * 1.0F) * (1.0F - ring * 0.25F), z = 0.5F - ring * 0.6F;
                    int color = (220 - ring * 60) << 24 | 0xFFFFFF;
                    for (int face = 0; face < 2; face++) {
                        float side = face == 0 ? 1.0F : -1.0F;
                        corner(buffer, pose, -half * side, -half, z, color, 0.0F, 1.0F, side);
                        corner(buffer, pose, half * side, -half, z, color, 1.0F, 1.0F, side);
                        corner(buffer, pose, half * side, half, z, color, 1.0F, 0.0F, side);
                        corner(buffer, pose, -half * side, half, z, color, 0.0F, 0.0F, side);
                    }
                }
            });
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }

        private static void corner(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, int color, float u, float v, float side) {
            buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, side);
        }
    }

    /** A faísca: um quadro ao acaso, meio segundo no lugar. */
    private static final class Spark extends SingleQuadParticle {
        private final SpriteSet sprites;

        private Spark(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, 0.0, 0.0, 0.0, sprites.first());
            this.sprites = sprites;
            this.xd = this.yd = this.zd = 0.0;
            this.quadSize = 0.3F;
            this.lifetime = 8;
            this.setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (!this.removed) this.setSpriteFromAge(this.sprites);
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
}
