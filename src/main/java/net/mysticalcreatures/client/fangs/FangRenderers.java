package net.mysticalcreatures.client.fangs;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.object.projectile.TridentModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.FallingBlockRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.fangs.AcidSplit;
import net.mysticalcreatures.entity.fangs.FangEntities;
import net.mysticalcreatures.entity.fangs.FlungBlock;
import net.mysticalcreatures.entity.fangs.FrozenBox;
import net.mysticalcreatures.entity.fangs.ThrownPitchfork;
import net.mysticalcreatures.entity.fangs.WormArm;
import org.joml.Vector3fc;

/** O desenho do que o Fangs n' Claws põe no mundo além das criaturas, e o do forcado na mão. */
public final class FangRenderers {
    private FangRenderers() {}

    static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/fangs/" + name + ".png");
    }

    public static void register() {
        FangParticle.register();
        net.minecraft.core.Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, MysticalCreatures.id("pitchfork"), PitchforkItem.Unbaked.MAP_CODEC);
        net.minecraft.core.Registry.register(BuiltInClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, MysticalCreatures.id("catching_claw/cast"), ClawHookRenderer.Cast.CODEC);
        ModelLayerRegistry.registerModelLayer(SplitModel.LAYER, SplitModel::layer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.FLUNG_BLOCK, BlockRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.POISONOUS_DART, context -> new Shaft(context, "poisonous_dart"));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.GIANT_FEATHER, context -> new Shaft(context, "feather_projectile"));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.FIRE_PITCHFORK, PitchforkRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.HELLFIRE_PITCHFORK, PitchforkRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.EVIL_EYE, ThrownItemRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.FROZEN_BOX, IceRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.ACID_SPLIT, SplitRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.ACID_CLOUD, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.WORM_PART, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.WORM_ARM, ArmRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, FangEntities.CLAW_HOOK, ClawHookRenderer::new);
    }

    /** O dardo e a pena: a flecha do jogo com outra textura. */
    static final class Shaft extends ArrowRenderer<AbstractArrow, ArrowRenderState> {
        private final Identifier texture;

        Shaft(EntityRendererProvider.Context context, String name) {
            super(context);
            this.texture = texture(name);
        }

        @Override
        protected Identifier getTextureLocation(ArrowRenderState state) {
            return this.texture;
        }

        @Override
        public ArrowRenderState createRenderState() {
            return new ArrowRenderState();
        }
    }

    /** O bloco do golem, girando no ar: o que ele puxa do chão, menor e mais devagar. */
    static final class BlockRenderer extends EntityRenderer<FlungBlock, BlockRenderer.State> {
        static final class State extends FallingBlockRenderState {
            boolean pulled;
        }

        BlockRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(FlungBlock entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.pulled = entity.isPulled();
            BlockPos pos = BlockPos.containing(entity.getX(), entity.getBoundingBox().maxY, entity.getZ());
            state.movingBlockRenderState.randomSeedPos = BlockPos.ZERO;
            state.movingBlockRenderState.blockPos = pos;
            state.movingBlockRenderState.blockState = entity.blockState();
            if (entity.level() instanceof ClientLevel level) {
                state.movingBlockRenderState.biome = level.getBiome(pos);
                state.movingBlockRenderState.cardinalLighting = level.cardinalLighting();
                state.movingBlockRenderState.lightEngine = level.getLightEngine();
            }
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            if (!state.pulled) poseStack.scale(1.5F, 1.5F, 1.5F);
            poseStack.rotateDegrees(Axis.YP, state.ageInTicks * (state.pulled ? 6.0F : 14.0F));
            poseStack.rotateDegrees(Axis.XP, state.ageInTicks * (state.pulled ? 4.0F : 9.0F));
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            collector.submitMovingBlock(poseStack, state.movingBlockRenderState, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    // ---------------------------------------------------------------- forcado

    /** O tridente do jogo com a textura do forcado e, no de fogo, as chamas que se mexem por cima. */
    static void pitchfork(TridentModel model, boolean hellfire, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        Identifier base = texture(hellfire ? "hellfire_pitchfork" : "fire_pitchfork");
        collector.submitModel(model, Unit.INSTANCE, poseStack, foil ? RenderTypes.entitySolidGlint(base) : RenderTypes.entityCutout(base), light, overlay, outline);
        ClientLevel level = Minecraft.getInstance().level;
        long frame = level == null ? 0L : level.getGameTime() / 10L % 4L;
        collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityTranslucentEmissive(texture("fire_pitchfork_fire_" + frame)), light, overlay, outline);
    }

    static final class PitchforkRenderer extends EntityRenderer<ThrownPitchfork, PitchforkRenderer.State> {
        static final class State extends EntityRenderState {
            float yRot, xRot;
            boolean foil, hellfire;
        }

        private final TridentModel model;

        PitchforkRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.model = new TridentModel(context.bakeLayer(ModelLayers.TRIDENT));
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(ThrownPitchfork entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.yRot = entity.getYRot(partialTick);
            state.xRot = entity.getXRot(partialTick);
            state.foil = entity.isFoil();
            state.hellfire = entity.isHellfire();
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, state.yRot - 90.0F);
            poseStack.rotateDegrees(Axis.ZP, state.xRot + 90.0F);
            pitchfork(this.model, state.hellfire, poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.foil, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }

        @Override
        protected AABB getBoundingBoxForCulling(ThrownPitchfork entity, float partialTick) {
            return super.getBoundingBoxForCulling(entity, partialTick).inflate(1.5);
        }
    }

    /** O forcado na mão. */
    record PitchforkItem(TridentModel model, boolean hellfire) implements NoDataSpecialModelRenderer {
        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
            pitchfork(this.model, this.hellfire, poseStack, collector, light, overlay, foil, outline);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            this.model.root().getExtentsForGui(new PoseStack(), output);
        }

        record Unbaked(boolean hellfire) implements NoDataSpecialModelRenderer.Unbaked {
            static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.BOOL.optionalFieldOf("hellfire", false).forGetter(Unbaked::hellfire)).apply(i, Unbaked::new));

            @Override
            public MapCodec<Unbaked> type() {
                return MAP_CODEC;
            }

            @Override
            public PitchforkItem bake(SpecialModelRenderer.BakingContext context) {
                return new PitchforkItem(new TridentModel(context.entityModelSet().bakeLayer(ModelLayers.TRIDENT)), this.hellfire);
            }
        }
    }

    // ---------------------------------------------------------------- gelo

    /** O bloco de gelo em volta de quem congelou, do tamanho dele; nas faces de lado a textura acompanha a altura. */
    static final class IceRenderer extends EntityRenderer<FrozenBox, IceRenderer.State> {
        static final class State extends EntityRenderState {
            float wide = 1.0F, tall = 1.0F;
        }

        private static final Identifier TEXTURE = texture("frozen");

        IceRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(FrozenBox entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            LivingEntity target = entity.target();
            state.wide = target != null ? target.getBbWidth() * 1.2F : 1.0F;
            state.tall = target != null ? target.getBbHeight() : 1.0F;
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            float r = state.wide * 0.5F, h = state.tall, third = 1.0F / 3.0F, side = third * Math.min(h / state.wide, 3.0F);
            int light = state.lightCoords;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEXTURE), (pose, buffer) -> {
                face(pose, buffer, light, new float[][] {{-r, h, -r}, {r, h, -r}, {r, 0, -r}, {-r, 0, -r}}, third, side, 0, 0, -1);
                face(pose, buffer, light, new float[][] {{r, h, r}, {-r, h, r}, {-r, 0, r}, {r, 0, r}}, third, side, 0, 0, 1);
                face(pose, buffer, light, new float[][] {{-r, h, r}, {-r, h, -r}, {-r, 0, -r}, {-r, 0, r}}, third, side, -1, 0, 0);
                face(pose, buffer, light, new float[][] {{r, h, -r}, {r, h, r}, {r, 0, r}, {r, 0, -r}}, third, side, 1, 0, 0);
                face(pose, buffer, light, new float[][] {{-r, h, r}, {r, h, r}, {r, h, -r}, {-r, h, -r}}, third, third, 0, 1, 0);
                face(pose, buffer, light, new float[][] {{-r, 0, -r}, {r, 0, -r}, {r, 0, r}, {-r, 0, r}}, third, third, 0, -1, 0);
            });
            super.submit(state, poseStack, collector, camera);
        }

        private static void face(PoseStack.Pose pose, VertexConsumer buffer, int light, float[][] corners, float u, float v, float nx, float ny, float nz) {
            float[][] uv = {{0, 0}, {u, 0}, {u, v}, {0, v}};
            for (int i = 0; i < 4; i++) {
                buffer.addVertex(pose, corners[i][0], corners[i][1], corners[i][2]).setColor(255, 255, 255, 160).setUv(uv[i][0], uv[i][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(pose, nx, ny, nz);
            }
        }
    }

    // ---------------------------------------------------------------- ácido

    static final class SplitModel extends EntityModel<EntityRenderState> {
        static final ModelLayerLocation LAYER = new ModelLayerLocation(MysticalCreatures.id("acid_split"), "main");

        SplitModel(net.minecraft.client.model.geom.ModelPart root) {
            super(root);
        }

        static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("acid", CubeListBuilder.create().texOffs(0, 24).addBox(-3.0F, -6.0F, -1.0F, 6.0F, 6.0F, 5.0F)
                    .texOffs(0, 12).addBox(-2.0F, -5.0F, -1.0F, 4.0F, 4.0F, 8.0F).texOffs(0, 0).addBox(-3.0F, -6.0F, -7.0F, 6.0F, 6.0F, 6.0F), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 64);
        }
    }

    static final class SplitRenderer extends EntityRenderer<AcidSplit, SplitRenderer.State> {
        static final class State extends EntityRenderState {
            float yRot, xRot, size = 1.0F;
        }

        private static final Identifier TEXTURE = texture("acid_split");
        private final SplitModel model;

        SplitRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.model = new SplitModel(context.bakeLayer(SplitModel.LAYER));
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(AcidSplit entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.yRot = entity.getYRot(partialTick);
            state.xRot = entity.getXRot(partialTick);
            state.size = entity.size();
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, state.yRot - 180.0F);
            poseStack.rotateDegrees(Axis.XP, state.xRot);
            poseStack.scale(3.0F * state.size, 3.0F * state.size, 3.0F * state.size);
            poseStack.translate(0.0F, 0.3F, 0.0F);
            collector.submitModel(this.model, state, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    // ---------------------------------------------------------------- o braço do verme

    static final class ArmRenderer extends EntityRenderer<WormArm, CreatureRenderState> {
        private static final Identifier TEXTURE = texture("purple_worm_arm");
        private final FangModel model = new FangModel("purple_worm_arm");

        ArmRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.6F;
        }

        @Override
        public CreatureRenderState createRenderState() {
            return new CreatureRenderState();
        }

        @Override
        public void extractRenderState(WormArm entity, CreatureRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.bodyRot = entity.getYRot(partialTick);
            state.actionRole = switch (entity.state()) {
                case WormArm.EMERGING -> "spawn";
                case WormArm.LEFT -> "attack_left";
                case WormArm.RIGHT -> "attack_right";
                default -> "despawn";
            };
            state.actionSeconds = entity.phaseTicks(partialTick) / 20.0F;
        }

        @Override
        public void submit(CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, 180.0F - state.bodyRot);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            collector.submitModel(this.model, state, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }

        @Override
        protected AABB getBoundingBoxForCulling(WormArm entity, float partialTick) {
            return super.getBoundingBoxForCulling(entity, partialTick).inflate(5.0);
        }
    }
}
