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
import net.mysticalcreatures.entity.DwarfHammer;

/** O martelo do ferreiro anão esqueleto no ar: o modelo do original, virado para onde voa. */
public class DwarfHammerRenderer extends EntityRenderer<DwarfHammer, DwarfHammerRenderer.State> {
    static final String MODEL = "dwf_hammer";
    private static final Identifier TEXTURE = MysticalCreatures.id("textures/entity/dwarf_hammer.png");
    private final Model<Object> model;

    public DwarfHammerRenderer(EntityRendererProvider.Context context) {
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
    public void extractRenderState(DwarfHammer entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.xRot = entity.getXRot(partialTick);
        state.yRot = entity.getYRot(partialTick);
    }

    public static class State extends EntityRenderState {
        public float xRot, yRot;
    }
}
