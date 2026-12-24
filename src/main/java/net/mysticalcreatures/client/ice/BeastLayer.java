package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Locale;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Troll;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O que as criaturas da fatia 22 levam por cima do corpo: a arma e os olhos do troll, o brilho e o furto da pixie, a lista de compras do fantasma. */
final class BeastLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    static final String HELD = "held";
    private final Kind.Ice species;

    BeastLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, Kind.Ice species) {
        super(parent);
        this.species = species;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        IceLook look = state.ice;
        switch (this.species) {
            case TROLL -> {
                String weapon = Troll.Weapon.values()[Math.clamp(look.weapon, 0, Troll.Weapon.values().length - 1)].name().toLowerCase(Locale.ROOT);
                collector.order(1).submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityCutout(IceRenderers.texture("troll_weapon/" + weapon)), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
                this.glow("troll_" + Troll.BREEDS.get(Math.floorMod(state.variant, Troll.BREEDS.size())) + "_eyes", poseStack, collector, light, state);
            }
            case PIXIE -> {
                ItemStackRenderState held = state.boneItems.get(HELD);
                if (held != null && !held.isEmpty()) {
                    poseStack.pushPose();
                    poseStack.translate(-0.0875F, 1.08125F, -0.23125F);
                    poseStack.rotateDegrees(Axis.XP, 200.0F);
                    poseStack.rotateDegrees(Axis.YP, 180.0F);
                    held.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
                    poseStack.popPose();
                }
                this.glow("pixie_" + Math.floorMod(state.variant, 5), poseStack, collector, light, state);
            }
            case GHOST -> {
                if (look.paper) paper(poseStack, collector, state);
            }
            case GORGON -> {
                if (state.mowz.anim == MowzAnim.GORGON_SCARE || state.mowz.anim == MowzAnim.GORGON_HIT) this.glow("gorgon_eyes", poseStack, collector, light, state);
            }
            case SEA_SERPENT -> {
                if (look.ancient) collector.order(1).submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityCutout(IceRenderers.texture("ancient_overlay" + (look.blink ? "_blink" : ""))), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
            default -> { }
        }
    }

    private void glow(String texture, PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        collector.order(2).submitModel(this.getParentModel(), state, poseStack, RenderTypes.eyes(IceRenderers.texture(texture)), light, OverlayTexture.NO_OVERLAY, 0);
    }

    /** A folha flutuando: a frente na metade direita da textura, o verso na outra. */
    private static void paper(PoseStack poseStack, SubmitNodeCollector collector, CreatureRenderState state) {
        int color = ARGB.colorFromFloat(state.mowz.alpha, 1.0F, 1.0F, 1.0F);
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.8F + Mth.sin(state.ageInTicks * 0.15F) * 0.1F, 0.0F);
        poseStack.scale(0.6F, 0.6F, 0.6F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(IceRenderers.texture("haunted_shopping_list")), (pose, buffer) -> {
            face(buffer, pose, 1.0F, 1.0F, 0.5F, color);
            face(buffer, pose, -1.0F, 0.0F, 0.5F, color);
        });
        poseStack.popPose();
    }

    private static void face(VertexConsumer buffer, PoseStack.Pose pose, float side, float u0, float u1, int color) {
        float[][] corners = {{-1.0F, -2.0F, 0.0F}, {1.0F, -2.0F, 0.0F}, {1.0F, 2.0F, 1.0F}, {-1.0F, 2.0F, 1.0F}};
        for (int i = 0; i < 4; i++) {
            float[] corner = corners[i];
            buffer.addVertex(pose, corner[0] * -side, corner[1], 0.0F).setColor(color).setUv(corner[0] < 0.0F ? u0 : u1, corner[2]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, side);
        }
    }
}
