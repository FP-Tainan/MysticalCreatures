package net.mysticalcreatures.client.alex;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.alex.AlexLook;
import net.mysticalcreatures.entity.alex.SoulVulture;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** O que cada uma tem por cima da pele: o brilho, a sela, o sangue na barriga, as chamas, os vultos do vidente e o filhote na atiradeira. */
final class AlexLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private static final List<Identifier> FLAMES = AlexRenderers.frames("soul_vulture_flames_", 3);
    private final Kind.Ice species;
    private final @Nullable FarseerModel skin;
    private final @Nullable StradpoleModel pole;
    private final CreatureRenderState poleState = new CreatureRenderState();

    AlexLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context, Kind.Ice species) {
        super(parent);
        this.species = species;
        this.skin = species == Kind.Ice.FARSEER ? new FarseerModel(context.bakeLayer(JsonModels.location("alex_farseer_skin")), "alex_farseer_skin") : null;
        this.pole = species == Kind.Ice.STRADDLER ? new StradpoleModel(context.bakeLayer(JsonModels.location("alex_stradpole"))) : null;
    }

    private void over(int order, RenderType type, int light, int color, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        collector.order(order).submitModel(this.getParentModel(), state, poseStack, type, light, OverlayTexture.NO_OVERLAY, color, null, 0);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        AlexLook look = state.ice.alex;
        switch (this.species) {
            case LAVIATHAN -> {
                if (look.gear) this.over(1, RenderTypes.entityCutout(AlexRenderers.texture("laviathan_gear")), light, -1, state, poseStack, collector);
                if (look.helmet) this.over(2, RenderTypes.entityCutout(AlexRenderers.texture("laviathan_helmet")), light, -1, state, poseStack, collector);
                if (!look.obsidian) this.over(3, RenderTypes.eyes(AlexRenderers.texture("laviathan_glow")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            }
            case CRIMSON_MOSQUITO -> {
                if (look.store > 0) this.over(1, RenderTypes.entityCutout(AlexRenderers.texture(state.mowz.texture.endsWith("_blue") ? "crimson_mosquito_blood_blue" : "crimson_mosquito_blood")), light, -1, state, poseStack, collector);
            }
            case VOID_WORM -> this.over(1, RenderTypes.eyes(AlexRenderers.texture("void_worm_head_glow")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            case WARPED_MOSCO -> {
                float pulse = 0.5F + (Mth.cos(state.ageInTicks * 0.2F) + 1.0F) * 0.2F;
                this.over(1, RenderTypes.eyes(AlexRenderers.texture("warped_mosco_glow")), LightCoordsUtil.FULL_BRIGHT, ARGB.colorFromFloat(1.0F, pulse * 0.5F, pulse, pulse), state, poseStack, collector);
            }
            case SOUL_VULTURE -> {
                this.over(1, RenderTypes.entityTranslucentEmissive(AlexRenderers.texture("soul_vulture_glow")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
                if (look.store > SoulVulture.HEART) this.over(2, RenderTypes.entityTranslucentEmissive(FLAMES.get((int) (state.ageInTicks / 3.0F) % 3)), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            }
            case STRADDLER -> {
                if (look.loaded) this.sling(poseStack, collector, light, state);
            }
            case FARSEER -> this.shades(poseStack, collector, light, state);
            default -> { }
        }
    }

    /** O filhote deitado nos chifres, que recua até ser atirado. */
    private void sling(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        if (this.pole == null || !(this.getParentModel() instanceof StraddlerModel body)) return;
        float back = Math.min(0.25F, (state.mowz.tick + state.mowz.partial - 6.0F) * 0.05F);
        this.poleState.ageInTicks = state.ageInTicks;
        poseStack.pushPose();
        body.setupAnim(state);
        body.to("body", poseStack);
        poseStack.translate(0.0F, -2.5F + back * 0.5F, 0.35F + back);
        collector.submitModel(this.pole, this.poleState, poseStack, RenderTypes.entityCutout(AlexRenderers.texture("stradpole")), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    /** As garras primeiro, enquanto ele sai; depois o olho que carrega, as feridas de estática e os dois vultos que o seguem. */
    private void shades(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        if (this.skin == null) return;
        AlexLook look = state.ice.alex;
        if (state.mowz.anim == MowzAnim.FARSEER_EMERGE) this.over(1, RenderTypes.entityCutout(AlexRenderers.texture("farseer_claws")), light, -1, state, poseStack, collector);
        if (look.opacity <= 0.0F) return;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        if (look.laser >= 0.0F) collector.order(2).submitModel(this.skin, state, poseStack, RenderTypes.entityTranslucentEmissive(AlexRenderers.texture("farseer_eye")), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0);
        if (state.hasRedOverlay || state.deathTime > 0.0F) collector.order(3).submitModel(this.skin, state, poseStack, RenderTypes.entityTranslucentEmissive(AlexRenderers.texture("farseer_scars")), LightCoordsUtil.FULL_BRIGHT, overlay, -1, null, 0);
        float angry = Math.min(1.0F, state.ice.lean(net.mysticalcreatures.entity.ice.Lean.ANGRY) / 5.0F), time = state.ageInTicks * 0.2F;
        Vec3 behind = look.hands.scale(-0.12).add(look.shake.scale(angry * 0.3));
        RenderType type = RenderTypes.entityTranslucentEmissive(AlexRenderers.texture(angry > 0.0F ? "farseer_angry" : "farseer"));
        for (int side = 0; side < 2; side++) {
            float wave = side == 0 ? Mth.sin(time) : Mth.cos(time), alpha = look.opacity * 0.35F * Math.max((wave + 1.0F) * 0.3F, angry * 0.6F);
            if (alpha < 0.02F) continue;
            double turn = state.ageInTicks * 0.3 + side * Math.PI;
            poseStack.pushPose();
            poseStack.translate((float) (behind.x + Math.cos(turn) * 0.12), (float) (behind.y + Math.sin(turn * 0.7) * 0.08), (float) (behind.z + Math.sin(turn) * 0.12));
            poseStack.rotateDegrees(Axis.YP, wave * 2.0F);
            collector.order(4 + side).submitModel(this.skin, state, poseStack, type, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(alpha, side == 0 ? 1.0F : 0.0F, 0.0F, side == 0 ? 0.0F : 1.0F), null, 0);
            poseStack.popPose();
        }
    }
}
