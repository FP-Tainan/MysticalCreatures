package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Set;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.mowz.MowzModel;
import net.mysticalcreatures.entity.ice.DragonLook;
import net.mysticalcreatures.entity.ice.Element;

/** O que vai por cima do couro do dragão: as marcas do macho, os olhos acesos, as quatro peças da armadura e o estandarte. */
final class DragonLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    static final String BANNER = "BodyUpper";
    private static final String[] PIECES = {"head", "neck", "body", "tail"};
    private final Element element;
    private final MowzModel eyes;

    DragonLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context, Element element) {
        super(parent);
        this.element = element;
        String model = element.id + "_dragon";
        this.eyes = new DragonModel(context.bakeLayer(JsonModels.location(model)), model).drawing(Set.of("HeadFront"), true);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        DragonLook dragon = state.ice.dragon;
        String color = this.element.colors.get(Math.floorMod(state.variant, 4));
        if (state.ice.male && !dragon.skeletal) this.draw("male_" + color, 1, poseStack, collector, light, state, LivingEntityRenderer.getOverlayCoords(state, 0.0F));
        if (!dragon.corpse && !dragon.asleep && !state.ice.blink) {
            collector.order(2).submitModel(this.eyes, state, poseStack, RenderTypes.eyes(IceRenderers.dragon(color + "_" + dragon.stage + "_eyes")), light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        }
        for (int piece = 0; piece < 4; piece++) {
            int metal = dragon.gear >> piece * 4 & 15;
            if (metal > 0) this.draw(this.element.id + "_armor_" + PIECES[piece] + "_" + metal, 3 + piece, poseStack, collector, light, state, OverlayTexture.NO_OVERLAY);
        }
        ItemStackRenderState banner = state.boneItems.get(BANNER);
        if (banner == null || banner.isEmpty() || !(this.getParentModel() instanceof MowzModel model)) return;
        poseStack.pushPose();
        if (model.to(BANNER, poseStack)) {
            // do tamanho do estandarte comum, por maior que o dragão esteja
            poseStack.translate(0.0F, -0.2F, 0.4F);
            poseStack.rotateDegrees(Axis.XP, 180.0F);
            float size = 1.0F / state.ice.size;
            poseStack.scale(size, size, size);
            banner.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
        poseStack.popPose();
    }

    private void draw(String name, int order, PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, int overlay) {
        collector.order(order).submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityCutout(IceRenderers.dragon(name)), light, overlay, -1, null, state.outlineColor);
    }
}
