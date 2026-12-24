package net.mysticalcreatures.client.mowz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.fangs.FangModel;
import net.mysticalcreatures.entity.mowz.MowzLook;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** O que vai por cima do corpo do povo do sol: a máscara no rosto, o sol no lugar da cabeça, a luz da proteção e o clarão. */
public final class SunLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    static final Identifier SWIRL = MowzRenderers.texture("sunblock_glow"), SUN = MowzRenderers.texture("sun"), CHIEF_SUN = MowzRenderers.texture("sun_effect"), STRIKE = MowzRenderers.texture("sunstrike");
    /** Os vinte triângulos do sol do Umvuthi, cada um fechado em quatro cantos. */
    private static final float[][] CORNERS = {{-2, 1, -1}, {0, 1, -1}, {-1, 0, 1}, {-1, 0, -3}, {-3, -1, 0}, {-3, -1, -2}, {1, -1, 0}, {1, -1, -2}, {0, -3, -1}, {-2, -3, -1}, {-1, -2, 1}, {-1, -2, -3}};
    private static final int[][] SIDES = {{0, 1, 2}, {0, 1, 3}, {0, 4, 5}, {1, 6, 7}, {1, 7, 3}, {0, 3, 5}, {0, 4, 2}, {1, 2, 6}, {8, 6, 7}, {4, 5, 9}, {8, 9, 10}, {8, 9, 11}, {3, 5, 11}, {3, 7, 11}, {2, 4, 10}, {2, 6, 10}, {4, 9, 10}, {6, 8, 10}, {7, 8, 11}, {5, 9, 11}};
    private final Map<String, ModelPart> masks = new HashMap<>();

    public SunLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
        super(parent);
    }

    /** O modelo de armadura da máscara, no tamanho em que a tribo a usa. */
    private ModelPart mask(String mask) {
        return this.masks.computeIfAbsent(mask, name -> {
            ModelPart root = JsonModels.bake("armor_umvuthana_mask_" + name);
            sized(root, 0.9F, 0.0F);
            return root;
        });
    }

    /** A máscara de outro tamanho, encolhida em volta dela mesma, e um tanto para a frente. */
    static void sized(ModelPart root, float size, float forward) {
        ModelPart mask = root.getChild("head").getChild("mask");
        PartPose still = mask.getInitialPose();
        PartPose pose = new PartPose(still.x(), still.y(), still.z() + forward, still.xRot(), still.yRot(), still.zRot(), size, size, size);
        mask.setInitialPose(pose);
        mask.loadPose(pose);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (!(this.getParentModel() instanceof FangModel model) || state.isInvisible) return;
        MowzLook look = state.mowz;
        float time = state.ageInTicks;
        if (look.sunblock) collector.order(1).submitModel(model, state, poseStack, RenderTypes.energySwirl(SWIRL, time * 0.02F % 1.0F, time * 0.01F % 1.0F), light, OverlayTexture.NO_OVERLAY, 0xFF808080, null, state.outlineColor);
        if (model instanceof TribeModel tribe) {
            if (!look.mask.isEmpty()) {
                poseStack.pushPose();
                to(tribe.root(), tribe.path(tribe.maskBone()), poseStack);
                poseStack.scale(1.511F, 1.511F, 1.511F);
                poseStack.translate(0.0F, -0.55F, 0.15F);
                // o corpo de armadura do original fica marcado como filhote, e a máscara encolhe e desce até o rosto
                poseStack.scale(0.75F, 0.75F, 0.75F);
                poseStack.translate(0.0F, 1.0F, 0.0F);
                collector.submitModelPart(this.mask(look.mask), poseStack, RenderTypes.entityCutout(MysticalCreatures.id("textures/entity/equipment/umvuthana_mask_" + look.mask + ".png")), light, OverlayTexture.NO_OVERLAY, null);
                poseStack.popPose();
            }
            if (look.sun) halo(tribe, poseStack, collector, time);
        } else {
            if (look.sun) chiefSun(model, poseStack, collector, time, look.values[1]);
            if (look.anim == net.mysticalcreatures.entity.mowz.MowzAnim.CHIEF_FLARE && look.tick > 12.0F && look.tick < 21.0F) flare(poseStack, collector, look.tick - 12.0F);
        }
    }

    private static void to(ModelPart root, List<ModelPart> path, PoseStack poseStack) {
        root.translateAndRotate(poseStack);
        for (ModelPart part : path) part.translateAndRotate(poseStack);
    }

    /** A mesma posição, virada para a câmera e sem o giro do corpo. */
    private static PoseStack facing(PoseStack poseStack, float x, float y, float z, float size) {
        Matrix4f pose = poseStack.last().pose();
        Vector3f at = pose.transformPosition(x, y, z, new Vector3f());
        PoseStack stack = new PoseStack();
        stack.translate(at.x, at.y, at.z);
        if (size == 0.0F) size = pose.transformDirection(1.0F, 0.0F, 0.0F, new Vector3f()).length();
        stack.scale(size, size, size);
        stack.rotate(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
        return stack;
    }

    private static void halo(TribeModel model, PoseStack poseStack, SubmitNodeCollector collector, float time) {
        poseStack.pushPose();
        to(model.root(), model.path("head"), poseStack);
        float r = 1.2F + Mth.sin(time * 4.0F) * 0.085F;
        collector.submitCustomGeometry(facing(poseStack, 0.0F, 0.0F, 0.0F, 0.0F), RenderTypes.entityTranslucentEmissive(SUN), (pose, buffer) -> quad(pose, buffer, new float[][] {{-r, -r, 0}, {-r, r, 0}, {r, r, 0}, {r, -r, 0}}, 0, 0, 1, 1, -1));
        poseStack.popPose();
    }

    private static void chiefSun(FangModel model, PoseStack poseStack, SubmitNodeCollector collector, float time, float size) {
        List<ModelPart> path = model.path("sun_render");
        if (path.isEmpty()) return;
        poseStack.pushPose();
        to(model.root(), path, poseStack);
        poseStack.rotateDegrees(Axis.ZP, 180.0F);
        poseStack.translate(0.06F, 0.0F, 0.0F);
        poseStack.scale(0.06F, 0.06F, 0.06F);
        float grow = (0.9F + Mth.sin(time * 4.0F) * 0.07F) * size;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(CHIEF_SUN), (pose, buffer) -> {
            for (int shell = 0; shell < 4; shell++) solid(pose, buffer, 1.0F + grow * shell, grow * shell, ARGB.colorFromFloat(0.2F, 1.0F, 1.0F, 0.4F));
            solid(pose, buffer, 1.2F * size, 0.0F, -1);
        });
        poseStack.popPose();
    }

    private static void solid(PoseStack.Pose pose, VertexConsumer buffer, float size, float shift, int color) {
        for (int[] side : SIDES) for (int i = 0; i < 4; i++) {
            float[] at = CORNERS[side[i % 3]];
            vertex(pose, buffer, at[0] * size + shift, at[1] * size + shift, at[2] * size + shift, 0.0F, 0.5F, color);
        }
    }

    /** O clarão em volta dele, em dez quadros. */
    private static void flare(PoseStack poseStack, SubmitNodeCollector collector, float tick) {
        int frame = Math.min(10, tick * 2.0F <= 6.0F ? (int) (tick * 2.0F) : (int) (6.0F + (tick - 3.0F)));
        float u = 0.0625F * frame, off = 0.219F * (frame % 2), low = -3.5F + off, high = 3.5F + off;
        // um bloco acima dos pés: o modelo está de cabeça para baixo, com o chão em 1,5
        collector.submitCustomGeometry(facing(poseStack, 0.0F, 0.5F, 0.0F, 0.8F), RenderTypes.entityTranslucentEmissive(STRIKE), (pose, buffer) -> quad(pose, buffer, new float[][] {{low, low, 0}, {low, high, 0}, {high, high, 0}, {high, low, 0}}, u, 0.5F, u + 0.0625F, 1.0F,
                ARGB.white(tick < 8.0F ? 0.8F : 0.4F)));
    }

    /** Quatro cantos, com a textura de (u0, v0) no primeiro a (u1, v1) no terceiro. */
    static void quad(PoseStack.Pose pose, VertexConsumer buffer, float[][] at, float u0, float v0, float u1, float v1, int color) {
        vertex(pose, buffer, at[0][0], at[0][1], at[0][2], u0, v0, color);
        vertex(pose, buffer, at[1][0], at[1][1], at[1][2], u0, v1, color);
        vertex(pose, buffer, at[2][0], at[2][1], at[2][2], u1, v1, color);
        vertex(pose, buffer, at[3][0], at[3][1], at[3][2], u1, v0, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
