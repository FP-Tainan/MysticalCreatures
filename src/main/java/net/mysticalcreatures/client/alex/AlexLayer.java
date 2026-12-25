package net.mysticalcreatures.client.alex;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MushroomCowRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.alex.AlexLook;
import net.mysticalcreatures.entity.alex.Mungus;
import net.mysticalcreatures.entity.alex.SoulVulture;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** O que cada uma tem por cima da pele: o brilho, a sela, o sangue na barriga, as chamas, os vultos do vidente, o filhote na atiradeira, o que carrega e o que cresce nela. */
final class AlexLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private static final List<Identifier> FLAMES = AlexRenderers.frames("soul_vulture_flames_", 3);
    private static final List<String> SKINS = List.of("enderiophage", "enderiophage_overworld", "enderiophage_nether");
    /** Onde cada cogumelo fica, a partir do corpo, e quanto ele se deita. */
    private static final float[][] BACK = {{0.2F, -1.4F, 0.15F, 0.0F}, {-0.2F, -1.5F, -0.2F, 0.0F}, {0.76F, -0.4F, 0.1F, 90.0F}, {-0.76F, -1.0F, 0.1F, -60.0F}, {-0.76F, -0.1F, 0.1F, -100.0F}};
    private final Kind.Ice species;
    private final @Nullable FarseerModel skin;
    private final @Nullable StradpoleModel pole;
    private final CreatureRenderState poleState = new CreatureRenderState();
    private final @Nullable Model<Unit> helmet;
    private final EquipmentLayerRenderer equipment;
    private final BlockModelResolver blocks;

    AlexLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context, Kind.Ice species) {
        super(parent);
        this.species = species;
        this.skin = species == Kind.Ice.FARSEER ? new FarseerModel(context.bakeLayer(JsonModels.location("alex_farseer_skin")), "alex_farseer_skin") : null;
        this.pole = species == Kind.Ice.STRADDLER ? new StradpoleModel(context.bakeLayer(JsonModels.location("alex_stradpole"))) : null;
        this.helmet = species == Kind.Ice.MIMICUBE ? AlexRenderers.still("alex_helmet") : null;
        this.equipment = context.getEquipmentRenderer();
        this.blocks = context.getBlockModelResolver();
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
            case COSMAW -> {
                this.glow("cosmaw_glow", 1.0F, state, poseStack, collector);
                this.fish(poseStack, collector, light, state);
            }
            case COSMIC_COD -> this.over(1, RenderTypes.eyes(AlexRenderers.texture("cosmic_cod_eyes")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            case ENDERGRADE -> {
                if (state.ice.saddled) this.over(1, RenderTypes.entityCutout(AlexRenderers.texture("endergrade_saddle")), light, -1, state, poseStack, collector);
            }
            case DROPBEAR -> this.over(1, RenderTypes.eyes(AlexRenderers.texture("dropbear_eyes")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            case CENTIPEDE -> this.over(1, RenderTypes.eyes(AlexRenderers.texture("centipede_eyes")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            case GUSTER -> this.over(1, RenderTypes.eyes(AlexRenderers.texture(Math.floorMod(state.variant, 3) == 2 ? "guster_eye_soul" : "guster_eye")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            case SUNBIRD -> {
                if (look.swing > 0.0F) this.glow("sunbird_glow", look.swing, state, poseStack, collector);
            }
            case TUSKLIN -> {
                if (look.helmet) this.over(1, RenderTypes.entityCutout(AlexRenderers.texture("tusklin_saddle")), light, -1, state, poseStack, collector);
                if (look.gear) this.over(2, RenderTypes.entityCutout(AlexRenderers.texture("tusklin_hooves")), light, -1, state, poseStack, collector);
            }
            case BUNFUNGUS -> this.carrot(poseStack, collector, light, state);
            case ENDERIOPHAGE -> this.over(1, RenderTypes.eyes(AlexRenderers.texture(SKINS.get(Math.floorMod(state.variant, 3)) + "_glow")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            case MIMICUBE -> {
                this.copied(poseStack, collector, light, state);
                this.over(3, RenderTypes.entityTranslucent(AlexRenderers.texture("mimicube_outer")), light, -1, state, poseStack, collector);
            }
            case MUNGUS -> {
                this.glow("mungus_sack", 0.75F + (Mth.cos(state.ageInTicks * 0.2F) + 1.0F) * 0.125F, state, poseStack, collector);
                if (look.to != null) this.over(2, RenderTypes.eyes(AlexRenderers.texture("mungus_beam_overlay")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
                if (look.store > 0) this.shrooms(poseStack, collector, light, state);
            }
            case SKREECHER -> this.glow("skreecher_glow", Mth.sin(state.ageInTicks * 0.1F) * 0.35F + 0.5F, state, poseStack, collector);
            case SPECTRE -> {
                this.over(1, RenderTypes.eyes(AlexRenderers.texture("spectre_glow")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
                this.glow("spectre", (Mth.sin(state.ageInTicks * 0.1F) + 1.5F) * 0.1F + 0.5F, state, poseStack, collector);
                if (look.gear) this.over(2, RenderTypes.entityCutout(AlexRenderers.texture("spectre_lead")), LightCoordsUtil.FULL_BRIGHT, -1, state, poseStack, collector);
            }
            case UNDERMINER -> this.pickaxe(poseStack, collector, light, state);
            case WARPED_TOAD -> this.glow(state.mowz.texture.endsWith("_blink") ? "warped_toad_glow_blink" : "warped_toad_glow", 0.75F + (Mth.cos(state.ageInTicks * 0.2F) + 1.0F) * 0.125F, state, poseStack, collector);
            default -> { }
        }
    }

    private void glow(String skin, float alpha, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        this.over(1, RenderTypes.entityTranslucentEmissive(AlexRenderers.texture(skin)), LightCoordsUtil.FULL_BRIGHT, ARGB.white(alpha), state, poseStack, collector);
    }

    private static void item(String place, PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        state.boneItems.get(place).submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }

    private static boolean holds(String place, CreatureRenderState state) {
        ItemStackRenderState item = state.boneItems.get(place);
        return item != null && !item.isEmpty();
    }

    /** O que o bunfungus come, na mão direita. */
    private void carrot(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        if (!holds(AlexRenderers.HELD, state) || !(this.getParentModel() instanceof BunfungusModel body)) return;
        poseStack.pushPose();
        body.setupAnim(state);
        body.to("right_arm", poseStack);
        poseStack.translate(0.3F, 0.45F, -0.15F);
        poseStack.rotateDegrees(Axis.YP, 90.0F);
        poseStack.rotateDegrees(Axis.XP, -90.0F);
        poseStack.scale(1.15F, 1.15F, 1.15F);
        item(AlexRenderers.HELD, poseStack, collector, light, state);
        poseStack.popPose();
    }

    /** O bacalhau na ponta da boca do Cosmaw. */
    private void fish(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        if (!holds(AlexRenderers.HELD, state) || !(this.getParentModel() instanceof CosmawModel body)) return;
        poseStack.pushPose();
        body.setupAnim(state);
        body.to("mouthArm2", poseStack);
        poseStack.translate(0.0F, 0.1F, -1.35F);
        poseStack.rotateDegrees(Axis.XP, -45.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F);
        poseStack.rotateDegrees(Axis.ZP, 135.0F);
        poseStack.scale(2.0F, 2.0F, 2.0F);
        item(AlexRenderers.HELD, poseStack, collector, light, state);
        poseStack.popPose();
    }

    private void pickaxe(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        if (!holds(AlexRenderers.HELD, state) || !(this.getParentModel() instanceof UnderminerModel body)) return;
        poseStack.pushPose();
        body.setupAnim(state);
        body.toHand(poseStack);
        poseStack.rotateDegrees(Axis.XP, -90.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F);
        item(AlexRenderers.HELD, poseStack, collector, light, state);
        poseStack.popPose();
    }

    /** O que o mimicubo copiou boia dentro dele: o elmo no miolo e um item de cada lado, que giram até ficar do tamanho certo. */
    private void copied(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        if (this.helmet == null || !(this.getParentModel() instanceof MimicubeModel body)) return;
        AlexLook look = state.ice.alex;
        body.setupAnim(state);
        Equippable worn = look.hat.get(DataComponents.EQUIPPABLE);
        if (worn != null && worn.assetId().isPresent()) {
            float size = 1.0F + 0.3F * (1.0F - look.swap[0]);
            poseStack.pushPose();
            body.to("innerbody", poseStack);
            poseStack.translate(0.0F, 0.32F, 0.0F);
            poseStack.scale(size, size, size);
            poseStack.rotateDegrees(Axis.YP, 360.0F * look.swap[0]);
            this.equipment.renderLayers(EquipmentClientInfo.LayerType.HUMANOID, worn.assetId().get(), this.helmet, Unit.INSTANCE, look.hat, poseStack, collector, light, state.outlineColor);
            poseStack.popPose();
        }
        for (int side = 0; side < 2; side++) {
            String place = side == 0 ? AlexRenderers.HELD : AlexRenderers.OTHER;
            if (!holds(place, state)) continue;
            float swap = look.swap[side + 1], size = 0.9F * (1.0F - swap), sway = (side == 0 ? Mth.cos(state.ageInTicks * 0.1F) : Mth.sin(state.ageInTicks * 0.1F)) * 0.1F;
            poseStack.pushPose();
            body.to("innerbody", poseStack);
            poseStack.translate(side == 0 ? -0.5F : 0.45F, -sway, -0.1F);
            poseStack.scale(size, size, size);
            poseStack.rotateDegrees(Axis.XP, 180.0F);
            poseStack.rotateDegrees(Axis.YP, 180.0F);
            if (side == 0 ? look.gear : look.loaded) {
                poseStack.translate(side == 0 ? -0.1F : -0.2F, 0.0F, -0.4F);
                poseStack.rotateDegrees(Axis.YP, 90.0F);
            }
            poseStack.rotateDegrees(Axis.ZP, side == 0 ? -10.0F : 10.0F);
            poseStack.rotateDegrees(Axis.XP, 360.0F * swap - (side == 0 ? 40.0F * look.swing : 0.0F));
            item(place, poseStack, collector, light, state);
            poseStack.popPose();
        }
    }

    /** Os cogumelos das costas do mungo, até cinco, cada um no lugar dele. */
    private void shrooms(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        if (!(this.getParentModel() instanceof MungusModel body)) return;
        int count = state.ice.alex.store;
        BlockModelRenderState shroom = new BlockModelRenderState();
        this.blocks.update(shroom, Mungus.Shroom.values()[Math.floorMod(state.ice.variant, 4)].block.defaultBlockState(), MushroomCowRenderer.BLOCK_DISPLAY_CONTEXT);
        body.setupAnim(state);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        for (int i = 0; i < 5; i++) {
            // com um só, a criatura decide de que lado ele nasce
            if (count > 1 ? i >= count : i != (state.ice.alex.other ? 1 : 0)) continue;
            float[] at = BACK[i];
            poseStack.pushPose();
            body.to("body", poseStack);
            poseStack.translate(at[0], at[1], at[2]);
            poseStack.rotateDegrees(Axis.ZP, at[3]);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            shroom.submit(poseStack, collector, light, overlay, state.outlineColor);
            poseStack.popPose();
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
