package net.mysticalcreatures.client.alex;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.entity.alex.AlexEntities;
import net.mysticalcreatures.entity.alex.AlexLook;
import net.mysticalcreatures.entity.alex.AlexShot;
import net.mysticalcreatures.entity.ice.IceCreature;
import org.jspecify.annotations.Nullable;

/** O desenho das criaturas do Alex's Mobs: os corpos em fila, o vidente e o raio dele, os arreios do laviatã, os rasgos e os tiros. */
public final class AlexRenderers {
    /** O meio da altura de cada pedaço, em blocos: é em volta dele que o pedaço se inclina. */
    private static final float BONE_MIDDLE = 0.5F, WORM_MIDDLE = 0.8F;
    private static @Nullable Links bone, worm;

    private AlexRenderers() {}

    /** Os modelos do pedaço do meio e da ponta. */
    private record Links(Model<Unit> body, Model<Unit> tail) {
        Links(String body, String tail) {
            this(still(body), still(tail));
        }
    }

    static Model<Unit> still(String name) {
        return new Model.Simple(JsonModels.bake(name), RenderTypes::entityCutout);
    }

    public static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/alex/" + name + ".png");
    }

    public static void register(MysticalCreaturesClient.Registrar r) {
        for (String name : new String[] {"bone_serpent_head", "crimson_mosquito", "farseer", "farseer_skin", "laviathan", "soul_vulture", "straddler", "stradpole", "void_worm", "warped_mosco"}) r.layer(JsonModels.location("alex_" + name), () -> JsonModels.layer("alex_" + name));
        r.kind("bone_serpent", 0.3F, JsonModels.location("alex_bone_serpent_head"), BoneSerpentHeadModel::new);
        r.kind("farseer", 0.9F, JsonModels.location("alex_farseer"), FarseerModel::new);
        r.kind("laviathan", 2.0F, JsonModels.location("alex_laviathan"), LaviathanModel::new);
        r.kind("void_worm", 1.0F, JsonModels.location("alex_void_worm"), VoidWormModel::new);
        r.kind("warped_mosco", 1.3F, JsonModels.location("alex_warped_mosco"), WarpedMoscoModel::new);
        r.kind("crimson_mosquito", 0.6F, JsonModels.location("alex_crimson_mosquito"), CrimsonMosquitoModel::new);
        r.kind("soul_vulture", 0.3F, JsonModels.location("alex_soul_vulture"), SoulVultureModel::new);
        r.kind("straddler", 0.6F, JsonModels.location("alex_straddler"), StraddlerModel::new);
        r.kind("stradpole", 0.25F, JsonModels.location("alex_stradpole"), StradpoleModel::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, AlexEntities.VOID_PORTAL, VoidPortalRenderer::new);
        for (AlexShot.Flavor flavor : AlexShot.Flavor.values()) EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, AlexEntities.shot(flavor), context -> new AlexShotRenderer(context, flavor));
    }

    public static void layers(CreatureRenderer renderer, net.minecraft.client.renderer.entity.EntityRendererProvider.Context context, Kind.Ice species) {
        renderer.addMowzLayer(new AlexLayer(renderer, context, species));
    }

    public static void extract(IceCreature entity, CreatureRenderState state) {
        AlexLook look = state.ice.alex;
        String skin = switch (entity.kind().ice) {
            case FARSEER -> state.ice.lean(net.mysticalcreatures.entity.ice.Lean.ANGRY) > 0.0F ? "farseer_angry" : "farseer";
            case LAVIATHAN -> look.obsidian ? "laviathan_obsidian" : "laviathan";
            case CRIMSON_MOSQUITO -> (Math.floorMod(entity.getVariant(), 2) == 1 ? "crimson_mosquito_fly" : "crimson_mosquito") + (state.ice.form != 0 ? "_blue" : "");
            default -> null;
        };
        if (skin != null) state.mowz.texture = "alex/" + skin;
        // o mosquito doente muda de cor, não de modelo
        state.ice.form = 0;
        if (entity.kind().ice == Kind.Ice.FARSEER) state.mowz.alpha = Math.min(state.mowz.alpha, look.opacity);
    }

    /** O tamanho do original. */
    public static float size(Kind.Ice species) {
        return species == Kind.Ice.CRIMSON_MOSQUITO || species == Kind.Ice.STRADDLER ? 1.2F : 1.0F;
    }

    /** O que se desenha fora do modelo: a fila de pedaços, o raio, o rasgo e as rédeas. */
    public static void after(Kind.Ice species, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        AlexLook look = state.ice.alex;
        switch (species) {
            case BONE_SERPENT -> {
                if (bone == null) bone = new Links("alex_bone_serpent_body", "alex_bone_serpent_tail");
                links(bone, "bone_serpent_mid", "bone_serpent_tail", BONE_MIDDLE, false, state, poseStack, collector);
            }
            case VOID_WORM -> {
                if (worm == null) worm = new Links("alex_void_worm_body", "alex_void_worm_tail");
                links(worm, "void_worm_body", "void_worm_tail", WORM_MIDDLE, true, state, poseStack, collector);
            }
            case FARSEER -> {
                if (look.emerge > 0.0F) tear(look.emerge, state, poseStack, collector, camera);
                if (look.laser >= 0.0F && look.from != null && look.to != null) laser(look, state.ageInTicks, poseStack, collector);
            }
            case LAVIATHAN -> {
                if (look.from != null && look.to != null) reins(look.from, look.to, state, poseStack, collector);
            }
            default -> { }
        }
    }

    private static void links(Links models, String body, String tail, float middle, boolean glows, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.isInvisible) return;
        AlexLook.Links links = state.ice.alex.links;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        for (int i = 0; i < links.count; i++) {
            Model<Unit> model = links.tail[i] ? models.tail : models.body;
            String skin = links.tail[i] ? tail : body;
            // cada pedaço da serpente ondula um pouco depois do da frente
            float size = links.size[i], bob = glows ? 0.0F : (Mth.sin(state.ageInTicks * 0.2F - (i + 1) * Mth.HALF_PI) - 1.0F) * 0.044F;
            poseStack.pushPose();
            poseStack.translate(links.x[i], links.y[i] + middle * size - bob, links.z[i]);
            poseStack.rotateDegrees(Axis.YP, 180.0F - links.yaw[i]);
            poseStack.rotateDegrees(Axis.XP, -links.pitch[i]);
            if (links.roll[i] != 0.0F) poseStack.rotateDegrees(Axis.ZP, -links.roll[i] * 0.5F);
            poseStack.scale(-size, -size, size);
            poseStack.translate(0.0F, middle - 1.5F, 0.0F);
            collector.submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(texture(links.hurt[i] ? skin + "_hurt" : skin)), state.lightCoords, overlay, state.outlineColor);
            if (glows && !links.hurt[i]) collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.eyes(texture(skin + "_glow")), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    /** O rasgo de onde o vidente sai, sempre virado para quem olha. */
    private static void tear(float emerge, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int frame = Math.min(3, (int) (Math.min(emerge, 1.0F - emerge) * 12.0F));
        float alpha = Math.clamp(Math.min(emerge * 6.0F, (1.0F - emerge) * 6.0F), 0.0F, 1.0F);
        poseStack.pushPose();
        poseStack.translate(0.0F, state.boundingBoxHeight * 0.5F, 0.0F);
        poseStack.rotate(camera.orientation);
        poseStack.translate(0.0F, 0.0F, -0.4F);
        poseStack.scale(1.5F, 1.5F, 1.5F);
        square(poseStack, collector.order(-1), RenderTypes.entityTranslucentEmissive(texture("farseer_portal_" + frame)), ARGB.white(alpha));
        poseStack.popPose();
    }

    /** Um quadrado de dois por dois em volta do meio, visto dos dois lados. */
    static void square(PoseStack poseStack, net.minecraft.client.renderer.OrderedSubmitNodeCollector collector, net.minecraft.client.renderer.rendertype.RenderType type, int color) {
        collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> {
            corner(buffer, pose, -1.0F, -1.0F, 0.0F, color, 0.0F, 1.0F);
            corner(buffer, pose, 1.0F, -1.0F, 0.0F, color, 1.0F, 1.0F);
            corner(buffer, pose, 1.0F, 1.0F, 0.0F, color, 1.0F, 0.0F);
            corner(buffer, pose, -1.0F, 1.0F, 0.0F, color, 0.0F, 0.0F);
        });
    }

    static void corner(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, int color, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    /** O raio do olho: um leque de estática que se fecha enquanto carrega, em cruz para se ver de qualquer lado. */
    private static void laser(AlexLook look, float time, PoseStack poseStack, SubmitNodeCollector collector) {
        Vec3 way = look.to.subtract(look.from);
        double far = way.length();
        if (far < 0.1) return;
        float length = (float) far * look.laser, wide = (1.5F - look.laser) * 0.9F, scroll = time * 0.37F % 1.0F, jump = Mth.floor(time * 0.7F) % 4 * 0.25F;
        poseStack.pushPose();
        poseStack.translate(look.from);
        poseStack.rotateDegrees(Axis.YP, (float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
        poseStack.rotateDegrees(Axis.XP, (float) (-Math.asin(way.y / far) * Mth.RAD_TO_DEG));
        collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(texture("static")), (pose, buffer) -> {
            for (int side = 0; side < 2; side++) {
                float x = side == 0 ? wide : 0.0F, y = side == 0 ? 0.0F : wide;
                corner(buffer, pose, -x * 0.12F, -y * 0.12F, 0.0F, -1, scroll, jump);
                corner(buffer, pose, x * 0.12F, y * 0.12F, 0.0F, -1, scroll + 0.25F, jump);
                corner(buffer, pose, x, y, length, 0x30FFFFFF, scroll + 1.0F, jump + 1.0F);
                corner(buffer, pose, -x, -y, length, 0x30FFFFFF, scroll, jump + 1.0F);
            }
        });
        poseStack.popPose();
    }

    /** As rédeas são duas guias do jogo, uma de cada lado da cabeça. */
    private static void reins(Vec3 head, Vec3 hands, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        Vec3 way = hands.subtract(head).horizontal();
        Vec3 side = way.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-way.z, 0.0, way.x).normalize();
        Vec3 here = new Vec3(state.x, state.y, state.z);
        for (int hand = -1; hand <= 1; hand += 2) {
            EntityRenderState.LeashState rein = new EntityRenderState.LeashState();
            rein.offset = head.add(side.scale(hand * 0.5));
            rein.start = here.add(rein.offset);
            rein.end = here.add(hands).add(side.scale(hand * 0.35));
            rein.startBlockLight = rein.endBlockLight = LightCoordsUtil.block(state.lightCoords);
            rein.startSkyLight = rein.endSkyLight = LightCoordsUtil.sky(state.lightCoords);
            rein.slack = true;
            collector.submitLeash(poseStack, rein);
        }
    }

    static List<Identifier> frames(String name, int count) {
        List<Identifier> frames = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) frames.add(texture(name + i));
        return List.copyOf(frames);
    }
}
