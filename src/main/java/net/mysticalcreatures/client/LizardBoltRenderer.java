package net.mysticalcreatures.client;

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
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.LizardBolt;

/** A bala da escopeta do engenheiro lagarto: o modelo do original, virado para onde voa. */
public class LizardBoltRenderer extends EntityRenderer<LizardBolt, LizardBoltRenderer.State> {
    static final String MODEL = "liz_lizard_bolt";
    private static final Identifier TEXTURE = MysticalCreatures.id("textures/entity/lizard_bolt.png");
    private final Model<Object> model;

    public LizardBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model<>(context.bakeLayer(JsonModels.location(MODEL)), RenderTypes::entityCutout) {};
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, state.yRot - 90.0F);
        poseStack.rotateDegrees(Axis.ZP, 90.0F + state.xRot);
        collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LizardBolt entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.xRot = entity.getXRot(partialTick);
        state.yRot = entity.getYRot(partialTick);
    }

    public static class State extends EntityRenderState {
        public float xRot, yRot;
    }
}
