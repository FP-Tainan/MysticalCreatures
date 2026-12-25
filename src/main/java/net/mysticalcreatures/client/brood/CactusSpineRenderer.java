package net.mysticalcreatures.client.brood;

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
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.brood.CactusSpine;

/** O espinho no ar e fincado: duas lâminas cruzadas. */
final class CactusSpineRenderer extends EntityRenderer<CactusSpine, CactusSpineRenderer.State> {
    static final class State extends EntityRenderState {
        float yRot, xRot;
    }

    private static final Identifier TEXTURE = BroodRenderers.texture("brood/cactus_spine");
    private final Model<Unit> model = new Model<>(JsonModels.bake("cactus_spine"), RenderTypes::entityCutout) {};

    CactusSpineRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CactusSpine spine, State state, float partialTick) {
        super.extractRenderState(spine, state, partialTick);
        state.yRot = spine.getYRot(partialTick);
        state.xRot = spine.getXRot(partialTick);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.1F, 0.0F);
        poseStack.rotateDegrees(Axis.YP, state.yRot - 90.0F);
        poseStack.rotateDegrees(Axis.ZP, state.xRot + 90.0F);
        collector.submitModel(this.model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
