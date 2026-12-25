package net.mysticalcreatures.client.brood;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.CreatureRenderState;
import org.jspecify.annotations.Nullable;

/** Por cima do corpo: os olhos que se veem no escuro, o alerta da aranha do sculk e a folha da do brejo. */
public final class BroodLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private final Kind.Ice species;
    private final @Nullable BroodModel pad;

    public BroodLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, Kind.Ice species) {
        super(parent);
        this.species = species;
        this.pad = species == Kind.Ice.SWAMP_SPIDER ? new BroodModel("web_swamp_spider", true) : null;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        // o tom da grama vem em store, que as aranhas não usam para mais nada
        if (this.pad != null) collector.order(1).submitModel(this.pad, state, poseStack, RenderTypes.entityCutout(BroodRenderers.texture(state.mowz.texture)), light, LivingEntityRenderer.getOverlayCoords(state, 0.0F), state.ice.alex.store, null, state.outlineColor);
        switch (this.species) {
            case CAVERN_SPIDER, ICE_SPIDER, SCULK_SPIDER, SWAMP_SPIDER, REALISTIC_SPIDER -> this.body(RenderTypes.eyes(BroodRenderers.texture(state.mowz.texture + "_eyes")), light, 2, poseStack, collector, state);
            default -> { }
        }
        if (this.species == Kind.Ice.SCULK_SPIDER && state.ice.guard) this.body(RenderTypes.entityCutout(BroodRenderers.texture("brood/sculk_spider_alert")), LightCoordsUtil.FULL_BRIGHT, 1, poseStack, collector, state);
    }

    private void body(RenderType type, int light, int order, PoseStack poseStack, SubmitNodeCollector collector, CreatureRenderState state) {
        poseStack.pushPose();
        // um fio por fora da pele, para as duas não brigarem
        poseStack.scale(1.002F, 1.002F, 1.002F);
        collector.order(order).submitModel(this.getParentModel(), state, poseStack, type, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }
}
