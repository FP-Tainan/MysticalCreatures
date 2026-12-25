package net.mysticalcreatures.client.small;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.AABB;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.small.CactemSpear;

/** A lança do cactem no ar e fincada. */
final class SpearRenderer extends EntityRenderer<CactemSpear, SpearRenderer.State> {
    static final class State extends EntityRenderState {
        float yRot, xRot;
        boolean foil;
    }

    private static final Identifier TEXTURE = SmallRenderers.texture("small/cactem_spear");
    private final Model<Unit> model = new Model<>(JsonModels.bake("small_cactem_spear"), RenderTypes::entityCutout) {};

    SpearRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CactemSpear spear, State state, float partialTick) {
        super.extractRenderState(spear, state, partialTick);
        state.yRot = spear.getYRot(partialTick);
        state.xRot = spear.getXRot(partialTick);
        state.foil = spear.isFoil();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // a ponta do modelo olha para trás
        poseStack.rotateDegrees(Axis.YP, state.yRot + 180.0F);
        poseStack.rotateDegrees(Axis.XP, state.xRot);
        collector.submitModel(this.model, Unit.INSTANCE, poseStack, state.foil ? RenderTypes.entitySolidGlint(TEXTURE) : RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected AABB getBoundingBoxForCulling(CactemSpear spear, float partialTick) {
        return super.getBoundingBoxForCulling(spear, partialTick).inflate(1.5);
    }
}
