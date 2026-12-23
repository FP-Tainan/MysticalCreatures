package net.mysticalcreatures.client.fangs;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.CommonColors;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.fangs.FangLook;

/** O que vai por cima do corpo das criaturas do Fangs n' Claws: a grama, a neve, a coleira, a boca do mímico e os itens nos ossos. */
public final class FangLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    public FangLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (!(this.getParentModel() instanceof FangModel model) || state.isInvisible) return;
        int order = 1;
        for (FangLook.Overlay overlay : state.fangs.overlays) {
            int tint = overlay.dye() != null ? ARGB.opaque(CommonColors.TEXTURE_TINT_COLORS.pick(overlay.dye())) : state.fangs.biomeGrass ? state.grassTint : -1;
            collector.order(order++).submitModel(model, state, poseStack, RenderTypes.entityCutout(MysticalCreatures.id("textures/entity/" + overlay.texture() + ".png")), light,
                    LivingEntityRenderer.getOverlayCoords(state, 0.0F), tint, null, state.outlineColor);
        }
        for (Map.Entry<String, ItemStackRenderState> entry : state.boneItems.entrySet()) {
            List<ModelPart> path = model.path(entry.getKey());
            if (entry.getValue().isEmpty() || path.isEmpty()) continue;
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            for (ModelPart part : path) part.translateAndRotate(poseStack);
            // o espaço do GeckoLib: o conversor vira o modelo 180 graus em Z
            poseStack.rotateDegrees(Axis.ZP, 180.0F);
            if (entry.getKey().startsWith("fish")) frozen(poseStack, state.itemSeed, entry.getKey().charAt(4) - '1');
            else held(poseStack, path);
            entry.getValue().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** O item na mão: o original gira e encolhe a partir da origem do modelo, não da mão. No espaço dele o x é o contrário do nosso. */
    private static void held(PoseStack poseStack, List<ModelPart> path) {
        float x = 0.0F, y = 24.0F, z = 0.0F;
        for (ModelPart part : path) {
            x -= part.getInitialPose().x();
            y -= part.getInitialPose().y();
            z += part.getInitialPose().z();
        }
        poseStack.translate(-x / 16.0F, -y / 16.0F, -z / 16.0F);
        poseStack.translate(0.0F, 0.1F, 0.1F);
        poseStack.scale(0.7F, 0.7F, 0.7F);
        poseStack.rotateDegrees(Axis.XP, -90.0F);
        poseStack.translate(x / 16.0F, y / 16.0F, z / 16.0F);
    }

    /** O peixe preso no gelo, torto de um jeito que é sempre o mesmo em cada golem. */
    private static void frozen(PoseStack poseStack, long seed, int index) {
        poseStack.scale(0.5F, 0.5F, 0.5F);
        Axis[] axes = {Axis.XP, Axis.YP, Axis.ZP};
        for (int i = 0; i < axes.length; i++) poseStack.rotateDegrees(axes[i], (float) Math.floorMod(seed + index * 987654L + i * 111111L, 360L));
    }
}
