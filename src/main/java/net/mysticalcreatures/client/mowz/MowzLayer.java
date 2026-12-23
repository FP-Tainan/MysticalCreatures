package net.mysticalcreatures.client.mowz;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;

/** O que vai por cima do corpo das criaturas do Mowzie's Mobs: os itens presos nas peças, os olhos acesos e as partes translúcidas. */
public final class MowzLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    /** Peças desenhadas à parte: acesas no escuro, ou com esta transparência. */
    public record Extra(Set<String> parts, float alpha, boolean glowing) {}

    private record Pass(MowzModel model, Extra extra) {}

    private final List<Pass> passes;

    public MowzLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context, String model, Function<ModelPart, MowzModel> factory, List<Extra> extras) {
        super(parent);
        this.passes = extras.stream().map(extra -> new Pass(factory.apply(context.bakeLayer(JsonModels.location(model))).drawing(extra.parts, true), extra)).toList();
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible || state.texture == null) return;
        for (Pass pass : this.passes) {
            if (pass.extra.glowing && !state.mowz.glow) continue;
            collector.order(1).submitModel(pass.model, state, poseStack, pass.extra.glowing ? RenderTypes.eyes(state.texture) : RenderTypes.entityTranslucent(state.texture), light,
                    pass.extra.glowing ? OverlayTexture.NO_OVERLAY : LivingEntityRenderer.getOverlayCoords(state, 0.0F), ARGB.white(pass.extra.alpha), null, state.outlineColor);
        }
        if (!(this.getParentModel() instanceof MowzModel model)) return;
        for (var entry : state.boneItems.entrySet()) {
            ItemStackRenderState item = entry.getValue();
            if (item.isEmpty()) continue;
            poseStack.pushPose();
            if (model.to(entry.getKey(), poseStack)) item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }
}
