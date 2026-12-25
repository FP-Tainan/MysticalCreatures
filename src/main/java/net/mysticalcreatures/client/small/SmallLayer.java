package net.mysticalcreatures.client.small;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.CreatureRenderState;

/** Por cima do corpo: a felpa do snuffle, o que brilha no escuro e o que cada uma segura. */
public final class SmallLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private final Kind.Ice species;

    public SmallLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, Kind.Ice species) {
        super(parent);
        this.species = species;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        switch (this.species) {
            case SNUFFLE -> {
                if (!state.ice.baby && !state.ice.hiding) this.body(SmallRenderers.fluff(state), false, poseStack, collector, light, state);
            }
            case CINDERSHELL -> {
                if (!state.ice.baby) this.body("small/cindershell_glow", true, poseStack, collector, light, state);
            }
            case MINIPAD -> {
                if (!state.ice.alex.gear) break;
                this.body(state.mowz.texture + "_glow", true, poseStack, collector, light, state);
                this.body("small/minipad_eyes_glow", true, poseStack, collector, light, state);
            }
            // o original a desenha duas vezes, a segunda somada à luz
            case MEADOW_PIXIE -> this.body(state.mowz.texture, true, poseStack, collector, light, state);
            default -> { }
        }
        ItemStackRenderState item = state.boneItems.get(SmallRenderers.HELD);
        if (item == null || item.isEmpty() || !(this.getParentModel() instanceof SmallModel model)) return;
        poseStack.pushPose();
        if (model.toHolder(poseStack)) {
            this.place(state.ice.baby, poseStack);
            item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
        poseStack.popPose();
    }

    private void body(String texture, boolean glows, PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        RenderType type = glows ? RenderTypes.eyes(SmallRenderers.texture(texture)) : RenderTypes.entityCutout(SmallRenderers.texture(texture));
        collector.order(glows ? 2 : 1).submitModel(this.getParentModel(), state, poseStack, type, light, glows ? OverlayTexture.NO_OVERLAY : LivingEntityRenderer.getOverlayCoords(state, 0.0F), state.outlineColor);
    }

    /** De onde ela segura até onde o item aparece direito. */
    private void place(boolean baby, PoseStack poseStack) {
        switch (this.species) {
            // atravessado na boca
            case CINDERSHELL -> {
                poseStack.rotateDegrees(Axis.XP, 90.0F);
                if (baby) poseStack.scale(0.6F, 0.6F, 0.6F);
            }
            case GLACIER_YETI -> {
                poseStack.rotateDegrees(Axis.XP, baby ? -60.0F : -90.0F);
                if (!baby) poseStack.scale(1.4F, 1.4F, 1.4F);
            }
            case TAMED_BEE -> poseStack.rotateDegrees(Axis.XP, 180.0F);
            default -> {
                poseStack.rotateDegrees(Axis.XP, -90.0F);
                poseStack.rotateDegrees(Axis.YP, 180.0F);
                poseStack.scale(0.6F, 0.6F, 0.6F);
            }
        }
    }
}
