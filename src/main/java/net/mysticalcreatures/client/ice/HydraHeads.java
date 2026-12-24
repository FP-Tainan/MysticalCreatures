package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.ice.Hydra;
import net.mysticalcreatures.entity.ice.IceLook;

/** As cabeças da hidra, em leque na frente do corpo, com os olhos acesos. */
final class HydraHeads extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private final HydraHeadModel[] heads = new HydraHeadModel[Hydra.MOST];

    HydraHeads(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context) {
        super(parent);
        for (int head = 0; head < this.heads.length; head++) this.heads[head] = new HydraHeadModel(context.bakeLayer(JsonModels.location("ice_hydra_head")), head);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !(this.getParentModel() instanceof HydraBodyModel body)) return;
        IceLook.Heads look = state.ice.heads;
        Identifier skin = IceRenderers.texture("hydra_" + Math.floorMod(state.variant, 3)), eyes = IceRenderers.texture("hydra_eyes");
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        poseStack.pushPose();
        // o corpo balança com o passo, e as cabeças vão com ele
        body.setupAnim(state);
        body.to("BodyUpper", poseStack);
        for (int head = 0; head < look.count; head++) {
            poseStack.pushPose();
            poseStack.translate(Hydra.shift(look.count, head) * 0.5F, 0.0F, 0.0F);
            poseStack.rotateDegrees(Axis.YP, Hydra.turn(look.count, head));
            collector.submitModel(this.heads[head], state, poseStack, RenderTypes.entityCutout(skin), light, overlay, state.outlineColor);
            if (!look.dead && look.severed != head) collector.order(2).submitModel(this.heads[head], state, poseStack, RenderTypes.eyes(eyes), light, overlay, 0);
            poseStack.popPose();
        }
        poseStack.popPose();
    }
}
