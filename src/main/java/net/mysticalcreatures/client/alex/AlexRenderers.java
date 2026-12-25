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
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.ModelArmorRenderer;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.entity.alex.AlexEntities;
import net.mysticalcreatures.entity.alex.AlexLook;
import net.mysticalcreatures.entity.alex.AlexShot;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** O desenho das criaturas do Alex's Mobs: os corpos em fila, o vidente e o raio dele, os arreios do laviatã, a cabeça solta do murmur, os rasgos e os tiros. */
public final class AlexRenderers {
    /** O meio da altura de cada pedaço, em blocos: é em volta dele que o pedaço se inclina. */
    private static final float BONE_MIDDLE = 0.5F, WORM_MIDDLE = 0.8F, RING_MIDDLE = 0.45F;
    private static final float MURMUR = 0.85F;
    /** O item da mão, ou da boca, e o da outra mão. */
    static final String HELD = "alex_held", OTHER = "alex_other";
    private static @Nullable Links bone, worm;
    private static @Nullable CentipedeLinkModel ring, sting;
    private static @Nullable MurmurHeadModel skull;
    private static @Nullable Model<Unit> neck;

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
        for (String name : new String[] {"bone_serpent_head", "crimson_mosquito", "farseer", "farseer_skin", "laviathan", "soul_vulture", "straddler", "stradpole", "void_worm", "warped_mosco",
                "cosmaw", "cosmic_cod", "endergrade", "enderiophage", "mimicube", "mungus", "murmur_body", "skreecher", "spectre", "underminer_dwarf", "underminer_human", "warped_toad",
                "bunfungus", "centipede_head", "drop_bear", "flutter", "flutter_potted", "froststalker", "guster", "rocky_roller", "sea_bear", "skelewag", "sunbird", "tusklin"}) r.layer(JsonModels.location("alex_" + name), () -> JsonModels.layer("alex_" + name));
        r.kind("bone_serpent", 0.3F, JsonModels.location("alex_bone_serpent_head"), BoneSerpentHeadModel::new);
        r.kind("farseer", 0.9F, JsonModels.location("alex_farseer"), FarseerModel::new);
        r.kind("laviathan", 2.0F, JsonModels.location("alex_laviathan"), LaviathanModel::new);
        r.kind("void_worm", 1.0F, JsonModels.location("alex_void_worm"), VoidWormModel::new);
        r.kind("warped_mosco", 1.3F, JsonModels.location("alex_warped_mosco"), WarpedMoscoModel::new);
        r.kind("crimson_mosquito", 0.6F, JsonModels.location("alex_crimson_mosquito"), CrimsonMosquitoModel::new);
        r.kind("soul_vulture", 0.3F, JsonModels.location("alex_soul_vulture"), SoulVultureModel::new);
        r.kind("straddler", 0.6F, JsonModels.location("alex_straddler"), StraddlerModel::new);
        r.kind("stradpole", 0.25F, JsonModels.location("alex_stradpole"), StradpoleModel::new);
        r.kind("cosmaw", 0.9F, JsonModels.location("alex_cosmaw"), CosmawModel::new);
        r.kind("cosmic_cod", 0.25F, JsonModels.location("alex_cosmic_cod"), CosmicCodModel::new);
        r.kind("endergrade", 0.6F, JsonModels.location("alex_endergrade"), EndergradeModel::new);
        r.kind("enderiophage", 0.5F, JsonModels.location("alex_enderiophage"), EnderiophageModel::new);
        r.kind("mimicube", 0.3F, JsonModels.location("alex_mimicube"), MimicubeModel::new);
        r.kind("mungus", 0.5F, JsonModels.location("alex_mungus"), MungusModel::new);
        r.kind("murmur", 0.5F, JsonModels.location("alex_murmur_body"), MurmurBodyModel::new);
        r.kind("skreecher", 0.5F, JsonModels.location("alex_skreecher"), SkreecherModel::new);
        r.kind("spectre", 0.5F, JsonModels.location("alex_spectre"), SpectreModel::new);
        r.kind("underminer", 0.4F, List.of(JsonModels.location("alex_underminer_dwarf"), JsonModels.location("alex_underminer_human")), List.of(UnderminerModel::dwarf, UnderminerModel::human));
        r.kind("warped_toad", 0.6F, JsonModels.location("alex_warped_toad"), WarpedToadModel::new);
        r.kind("bunfungus", 0.6F, JsonModels.location("alex_bunfungus"), BunfungusModel::new);
        r.kind("centipede", 0.4F, JsonModels.location("alex_centipede_head"), CentipedeHeadModel::new);
        r.kind("dropbear", 0.7F, JsonModels.location("alex_drop_bear"), DropBearModel::new);
        r.kind("flutter", 0.25F, List.of(JsonModels.location("alex_flutter"), JsonModels.location("alex_flutter_potted")), List.of(FlutterModel::new, FlutterPottedModel::new));
        r.kind("froststalker", 0.4F, JsonModels.location("alex_froststalker"), FroststalkerModel::new);
        r.kind("guster", 0.25F, JsonModels.location("alex_guster"), GusterModel::new);
        r.kind("rocky_roller", 0.7F, JsonModels.location("alex_rocky_roller"), RockyRollerModel::new);
        r.kind("sea_bear", 1.2F, JsonModels.location("alex_sea_bear"), SeaBearModel::new);
        r.kind("skelewag", 0.5F, JsonModels.location("alex_skelewag"), SkelewagModel::new);
        r.kind("sunbird", 0.5F, JsonModels.location("alex_sunbird"), SunbirdModel::new);
        r.kind("tusklin", 1.0F, JsonModels.location("alex_tusklin"), TusklinModel::new);
        ModelArmorRenderer.registerGeo("armor_unsettling_kimono", "equipment/alex/unsettling_kimono", EquipmentSlot.CHEST, root -> {}, AlexItems.UNSETTLING_KIMONO);
        ModelArmorRenderer.registerGeo("armor_froststalker_helmet", "equipment/alex/froststalker_helmet", EquipmentSlot.HEAD, root -> {}, AlexItems.FROSTSTALKER_HELMET);
        ModelArmorRenderer.registerGeo("armor_rocky_chestplate", "equipment/alex/rocky_chestplate", EquipmentSlot.CHEST, root -> {}, AlexItems.ROCKY_CHESTPLATE);
        ModelArmorRenderer.registerGeo("armor_sombrero", "equipment/alex/sombrero", EquipmentSlot.HEAD, root -> {}, AlexItems.SOMBRERO);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, AlexEntities.VOID_PORTAL, VoidPortalRenderer::new);
        for (AlexShot.Flavor flavor : AlexShot.Flavor.values()) EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, AlexEntities.shot(flavor), context -> new AlexShotRenderer(context, flavor));
    }

    public static void layers(CreatureRenderer renderer, net.minecraft.client.renderer.entity.EntityRendererProvider.Context context, Kind.Ice species) {
        renderer.addMowzLayer(new AlexLayer(renderer, context, species));
    }

    public static void extract(IceCreature entity, CreatureRenderState state, ItemModelResolver items) {
        AlexLook look = state.ice.alex;
        String skin = switch (entity.kind().ice) {
            case FARSEER -> state.ice.lean(Lean.ANGRY) > 0.0F ? "farseer_angry" : "farseer";
            case LAVIATHAN -> look.obsidian ? "laviathan_obsidian" : "laviathan";
            case CRIMSON_MOSQUITO -> (Math.floorMod(entity.getVariant(), 2) == 1 ? "crimson_mosquito_fly" : "crimson_mosquito") + (state.ice.form != 0 ? "_blue" : "");
            case MURMUR -> state.ice.lean(Lean.ANGRY) > 0.0F ? "murmur_angry" : "murmur";
            case SPECTRE -> "spectre_bone";
            case WARPED_TOAD -> state.ice.lean(Lean.BLINK) > 0.0F ? "warped_toad_blink" : "warped_toad";
            case BUNFUNGUS -> state.ice.asleep ? "bunfungus_sleeping" : "bunfungus";
            case FROSTSTALKER -> look.gear ? "froststalker" : "froststalker_nospikes";
            case ROCKY_ROLLER -> look.gear ? "rocky_roller_rolling" : look.other ? "rocky_roller_angry" : "rocky_roller";
            default -> null;
        };
        if (skin != null) state.mowz.texture = "alex/" + skin;
        // o mosquito doente muda de cor, não de modelo; os anões e a flutter no vaso, sim
        if (entity.kind().ice != Kind.Ice.UNDERMINER && entity.kind().ice != Kind.Ice.FLUTTER) state.ice.form = 0;
        switch (entity.kind().ice) {
            case FARSEER -> state.mowz.alpha = Math.min(state.mowz.alpha, look.opacity);
            case SPECTRE, SUNBIRD -> state.lightCoords = LightCoordsUtil.pack(15, LightCoordsUtil.sky(state.lightCoords));
            case UNDERMINER -> {
                state.mowz.alpha = Math.min(state.mowz.alpha, look.opacity * 0.6F);
                hold(entity, HELD, look.opacity > 0.4F ? entity.getMainHandItem() : ItemStack.EMPTY, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, state, items);
            }
            case COSMAW, BUNFUNGUS -> hold(entity, HELD, entity.getMainHandItem(), ItemDisplayContext.GROUND, state, items);
            case MIMICUBE -> {
                look.gear = entity.getMainHandItem().getItem() instanceof ShieldItem;
                look.loaded = entity.getOffhandItem().getItem() instanceof ShieldItem;
                hold(entity, HELD, entity.getMainHandItem(), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, state, items);
                hold(entity, OTHER, entity.getOffhandItem(), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, state, items);
            }
            case ENDERIOPHAGE, MUNGUS, FLUTTER -> watch(entity, state);
            default -> { }
        }
    }

    private static void hold(IceCreature entity, String place, ItemStack stack, ItemDisplayContext context, CreatureRenderState state, ItemModelResolver items) {
        items.updateForLiving(state.boneItems.computeIfAbsent(place, key -> new ItemStackRenderState()), stack, context, entity);
    }

    /** O olho do enderiófago gira para quem olha; o do mungo corre para o lado dele, ou para o cogumelo do raio. */
    private static void watch(IceCreature entity, CreatureRenderState state) {
        AlexLook look = state.ice.alex;
        net.minecraft.world.entity.Entity seer = net.minecraft.client.Minecraft.getInstance().getCameraEntity();
        Vec3 eye = new Vec3(0.0, entity.getEyeHeight(), 0.0), at = look.to != null ? look.to : seer == null ? null : seer.getEyePosition().subtract(entity.position());
        if (at == null) return;
        Vec3 way = at.subtract(eye);
        if (entity.kind().ice == Kind.Ice.MUNGUS || entity.kind().ice == Kind.Ice.FLUTTER) {
            look.eyePitch = entity.kind().ice == Kind.Ice.MUNGUS ? (float) way.y : Math.clamp((float) -way.y - 0.5F, -2.0F, 0.0F);
            look.eyeYaw = (float) entity.getViewVector(1.0F).horizontal().dot(way.horizontal().normalize().scale(-1.0).yRot(Mth.HALF_PI));
        } else {
            look.eyeYaw = (float) -Mth.atan2(way.x, way.z) - state.bodyRot * Mth.DEG_TO_RAD;
            look.eyePitch = (float) -Math.clamp(way.y * 0.5, -Mth.HALF_PI, Mth.HALF_PI);
        }
    }

    /** O tamanho do original, para quem não o conta no corpo. */
    public static float size(Kind.Ice species) {
        return switch (species) {
            case CRIMSON_MOSQUITO, STRADDLER -> 1.2F;
            case MURMUR -> MURMUR;
            default -> 1.0F;
        };
    }

    /** Quanto o filhote é menor que o adulto. */
    public static float young(Kind.Ice species) {
        return switch (species) {
            case ENDERGRADE, WARPED_TOAD -> 0.35F;
            case TUSKLIN -> 0.45F;
            // o modelo dela já se encolhe
            case FLUTTER -> 1.0F;
            default -> 0.5F;
        };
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
            case CENTIPEDE -> rings(state, poseStack, collector);
            case SUNBIRD -> {
                if (look.swing > 0.0F && !state.isInvisible) shine(look.swing, state, poseStack, collector, camera);
            }
            case MURMUR -> {
                if (look.from != null && look.to != null && !state.isInvisible) head(look, look.from, look.to, state, poseStack, collector);
            }
            case MUNGUS -> {
                if (look.from != null && look.to != null) beam(look.from, look.to, state.ageInTicks, poseStack, collector);
            }
            default -> { }
        }
    }

    /** A cabeça do murmur onde ela estiver, e o pescoço esticado até os ombros, em pedaços de até um bloco. */
    private static void head(AlexLook look, Vec3 collar, Vec3 chin, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        if (skull == null || neck == null) {
            skull = new MurmurHeadModel(JsonModels.bake("alex_murmur_head"));
            neck = still("alex_murmur_neck");
        }
        RenderType type = RenderTypes.entityCutout(texture(state.ice.lean(Lean.ANGRY) > 0.0F ? "murmur_angry" : "murmur"));
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        poseStack.pushPose();
        poseStack.translate(chin);
        poseStack.rotateDegrees(Axis.YP, 180.0F - look.headYaw);
        poseStack.scale(-MURMUR, -MURMUR, MURMUR);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(skull, state, poseStack, type, state.lightCoords, overlay, state.outlineColor);
        poseStack.popPose();
        Vec3 way = collar.subtract(chin);
        double far = way.length();
        if (far < 0.05) return;
        int count = Mth.ceil(far);
        Quaternionf turn = new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, (float) (way.x / far), (float) (way.y / far), (float) (way.z / far));
        for (int i = 0; i < count; i++) {
            poseStack.pushPose();
            poseStack.translate(chin.add(way.scale((double) i / count)));
            poseStack.rotate(turn);
            poseStack.scale(MURMUR, (float) (far / count), MURMUR);
            poseStack.translate(0.0F, -0.75F, 0.0F);
            collector.submitModel(neck, Unit.INSTANCE, poseStack, type, state.lightCoords, overlay, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** O raio do mungo, em cruz, com a ponta aberta no bloco onde o cogumelo nasce. */
    private static void beam(Vec3 from, Vec3 to, float time, PoseStack poseStack, SubmitNodeCollector collector) {
        Vec3 way = to.subtract(from);
        double far = way.length();
        if (far < 0.1) return;
        float length = (float) far, scroll = -1.0F - time * 0.15F % 1.0F, end = length * 0.5F + scroll, row = Mth.floor(time) % 4 > 1 ? 0.5F : 0.0F;
        poseStack.pushPose();
        poseStack.translate(from);
        poseStack.rotateDegrees(Axis.YP, (float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
        poseStack.rotateDegrees(Axis.XP, (float) (Math.acos(way.y / far) * Mth.RAD_TO_DEG));
        collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(texture("mungus_beam")), (pose, buffer) -> {
            for (int side = 0; side < 2; side++) {
                float x = side == 0 ? 0.4F : 0.0F, z = side == 0 ? 0.0F : 0.4F;
                corner(buffer, pose, -x, length, -z, -1, 0.4999F, end);
                corner(buffer, pose, -x, 0.0F, -z, -1, 0.4999F, scroll);
                corner(buffer, pose, x, 0.0F, z, -1, 0.0F, scroll);
                corner(buffer, pose, x, length, z, -1, 0.0F, end);
            }
            corner(buffer, pose, -0.566F, length, 0.566F, -1, 0.5F, row + 0.5F);
            corner(buffer, pose, 0.566F, length, 0.566F, -1, 1.0F, row + 0.5F);
            corner(buffer, pose, 0.566F, length, -0.566F, -1, 1.0F, row);
            corner(buffer, pose, -0.566F, length, -0.566F, -1, 0.5F, row);
        });
        poseStack.popPose();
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

    /** Os anéis da centopeia, cada um com as patas no seu tempo. */
    private static void rings(CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.isInvisible) return;
        if (ring == null || sting == null) {
            ring = new CentipedeLinkModel(false);
            sting = new CentipedeLinkModel(true);
        }
        AlexLook.Links links = state.ice.alex.links;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        // morrendo, as patas se debatem
        boolean dying = state.deathTime > 0.0F;
        for (int i = 0; i < links.count; i++) {
            poseStack.pushPose();
            poseStack.translate(links.x[i], links.y[i] + RING_MIDDLE, links.z[i]);
            poseStack.rotateDegrees(Axis.YP, 180.0F - links.yaw[i]);
            poseStack.rotateDegrees(Axis.XP, -links.pitch[i]);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, RING_MIDDLE - 1.5F, 0.0F);
            collector.submitModel(links.tail[i] ? sting : ring, new CentipedeLinkModel.Step(i, dying ? state.ageInTicks : state.walkAnimationPos, dying ? 1.0F : Math.min(1.0F, state.walkAnimationSpeed), state.ageInTicks),
                    poseStack, RenderTypes.entityCutout(texture("centipede")), state.lightCoords, overlay, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** O sol que se abre atrás do sunbird e gira. */
    private static void shine(float power, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float size = (12.0F + Mth.sin(state.ageInTicks * 0.3F)) * power * 0.5F;
        poseStack.pushPose();
        poseStack.translate(0.0F, state.boundingBoxHeight * 0.5F, 0.0F);
        poseStack.rotate(camera.orientation);
        poseStack.rotateDegrees(Axis.ZP, state.ageInTicks * 8.0F);
        poseStack.scale(size, size, size);
        square(poseStack, collector.order(2), RenderTypes.energySwirl(texture("sunbird_shine"), 0.0F, 0.0F), 0xFF646464);
        poseStack.popPose();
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
