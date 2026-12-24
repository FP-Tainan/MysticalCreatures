package net.mysticalcreatures.client.mowz;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.mowz.MowzLook;

/** O que vai por cima da Elokosa: os olhos acesos, a lua da noite na palma das mãos e a sombra que a toma na troca de forma. */
public final class ElokosaLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private static final Identifier GLOW = MowzRenderers.texture("elokosa_glowmask"), HOWLER_GLOW = MowzRenderers.texture("elokosa_elite_glowmask"), SHADE = MowzRenderers.texture("elokosa_transforming");
    private static final Map<String, Identifier> MOONS = Map.of("full", MowzRenderers.texture("elokosa_paw_full"), "gibbous", MowzRenderers.texture("elokosa_paw_gibbous"),
            "half", MowzRenderers.texture("elokosa_paw_half"), "crescent", MowzRenderers.texture("elokosa_paw_crescent"));

    public ElokosaLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (!(this.getParentModel() instanceof ElokosaModel model) || state.isInvisible) return;
        MowzLook look = state.mowz;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        Identifier moon = MOONS.get(look.mask);
        if (moon != null) collector.order(1).submitModel(model, state, poseStack, RenderTypes.entityTranslucent(moon), light, overlay, -1, null, state.outlineColor);
        collector.order(2).submitModel(model, state, poseStack, RenderTypes.entityTranslucentEmissive(look.side ? HOWLER_GLOW : GLOW), light, OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
        float shade = model.shade();
        if (shade > 0.0F) collector.order(3).submitModel(model, state, poseStack, RenderTypes.entityTranslucent(SHADE), light, overlay, ARGB.color(shade, 0xFFFFFF), null, state.outlineColor);
    }
}
