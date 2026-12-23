package net.mysticalcreatures.client.prim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.color.ColorLerper;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.prim.PrimLook;

/** O que as criaturas do Primitive Mobs têm por cima do corpo: olhos, gelatina, lava, lã, folhas, armadura e o que elas seguram. */
public final class PrimLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private static final Identifier LAVA = Identifier.withDefaultNamespace("textures/block/lava_flow.png"), CHARGE = Identifier.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final float LAVA_FRAME = 1.0F / 32.0F;

    private final Kind.Prim prim;
    private final EquipmentLayerRenderer equipment;
    /** O segundo modelo da espécie: a gelatina, a lava, a lã, as folhas, a carga ou só o olho. */
    private final @org.jspecify.annotations.Nullable EntityModel<CreatureRenderState> over;
    private final Map<EquipmentSlot, PrimModels.Skeleton> armor = new EnumMap<>(EquipmentSlot.class);

    public PrimLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context, Kind.Prim prim) {
        super(parent);
        this.prim = prim;
        this.equipment = context.getEquipmentRenderer();
        this.over = switch (prim) {
            case BRAIN_SLIME, TREASURE_SLIME -> new PrimModels.Slime(bake(context, "slime"), true, false);
            case FLAME_SPEWER -> new PrimModels.Spewer(bake(context, "spewer_lava"), true);
            case SHEEPMAN -> new PrimModels.Sheepman(bake(context, "sheepman"), true);
            case GROVE_SPRITE -> new PrimModels.Leaves(bake(context, "grove_leaves"));
            case ROCKET_CREEPER, FESTIVE_CREEPER, SUPPORT_CREEPER -> new PrimModels.Creeper(bake(context, "creeper_charge"));
            case VOID_EYE -> new PrimModels.VoidEye(bake(context, "void_eye"), true);
            default -> null;
        };
        if (prim == Kind.Prim.SKELETON_WARRIOR) {
            this.armor.put(EquipmentSlot.HEAD, new PrimModels.Skeleton(bake(context, "skeleton_armor")).only("head"));
            this.armor.put(EquipmentSlot.CHEST, new PrimModels.Skeleton(bake(context, "skeleton_armor")).only("body", "rightArm", "leftArm"));
            this.armor.put(EquipmentSlot.LEGS, new PrimModels.Skeleton(bake(context, "skeleton_leggings")).only("body", "rightLeg", "leftLeg"));
            this.armor.put(EquipmentSlot.FEET, new PrimModels.Skeleton(bake(context, "skeleton_armor")).only("rightLeg", "leftLeg"));
        }
    }

    private static ModelPart bake(EntityRendererProvider.Context context, String name) {
        return context.bakeLayer(JsonModels.location("prim_" + name));
    }

    private static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/" + name + ".png");
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        PrimLook look = state.prim;
        EntityModel<CreatureRenderState> body = this.getParentModel();
        if (!state.isInvisible) {
            switch (this.prim) {
                case BRAIN_SLIME, TREASURE_SLIME -> this.skin(1, this.over, RenderTypes.entityTranslucent(state.texture), look.tint, poseStack, collector, light, state);
                case SHEEPMAN -> {
                    if (!look.sheared) this.skin(1, this.over, RenderTypes.entityCutout(state.texture), wool(look), poseStack, collector, light, state);
                }
                case FLAME_SPEWER -> {
                    // a lava escorre por ele enquanto está quente; atirando, esfria
                    int heat = ARGB.white(look.charge);
                    float flow = Math.round(state.ageInTicks) * LAVA_FRAME % 1.0F;
                    if (look.charge > 0.0F) {
                        this.skin(1, this.over, RenderTypes.breezeWind(LAVA, 0.0F, flow), heat, poseStack, collector, LightCoordsUtil.FULL_BRIGHT, state);
                        this.skin(2, body, RenderTypes.entityTranslucentEmissive(texture("prim/flame_spewer_lava")), heat, poseStack, collector, light, state);
                    }
                }
                case GROVE_SPRITE -> {
                    this.skin(1, body, RenderTypes.entityCutout(texture("prim/grove_stump")), look.core, poseStack, collector, light, state);
                    this.skin(2, this.over, RenderTypes.entityCutout(texture(look.danger ? "prim/grove_cinder_leaf" : "prim/grove_leaf")), look.leaves, poseStack, collector, light, state);
                }
                case MIMIC -> this.skin(1, body, RenderTypes.entityCutout(texture("prim/mimic")), -1, poseStack, collector, light, state);
                case MOTHER_SPIDER, BABY_SPIDER -> this.skin(1, body, RenderTypes.eyes(texture("prim/spider_eyes")), look.dye == null ? 0xFFA60202 : ColorLerper.Type.SHEEP.getColor(look.dye), poseStack, collector, light, state);
                case ROCKET_CREEPER, FESTIVE_CREEPER, SUPPORT_CREEPER -> {
                    float flow = state.ageInTicks * 0.01F % 1.0F;
                    if (look.powered) collector.order(1).submitModel(this.over, state, poseStack, RenderTypes.energySwirl(CHARGE, flow, flow), light, OverlayTexture.NO_OVERLAY, 0xFF808080, null, state.outlineColor);
                }
                // olhando para a presa, o olho aparece até através da parede
                case VOID_EYE -> this.skin(1, this.over, look.danger ? RenderTypes.textSeeThrough(texture("prim/void_eye_seen")) : RenderTypes.eyes(texture("prim/void_eye_seen")), -1, poseStack, collector, LightCoordsUtil.FULL_BRIGHT, state);
                default -> {}
            }
        }
        this.armor.forEach((slot, model) -> {
            ItemStack stack = look.worn.getOrDefault(slot, ItemStack.EMPTY);
            Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
            if (equippable == null || equippable.assetId().isEmpty()) return;
            this.equipment.renderLayers(slot == EquipmentSlot.LEGS ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID, equippable.assetId().get(), model, state, stack,
                    poseStack, collector, light, state.outlineColor);
        });
        for (Map.Entry<String, ItemStackRenderState> entry : state.boneItems.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            poseStack.pushPose();
            this.place(entry.getKey(), poseStack, state);
            entry.getValue().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    private void skin(int order, EntityModel<CreatureRenderState> model, RenderType type, int tint, PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
        collector.order(order).submitModel(model, state, poseStack, type, light, LivingEntityRenderer.getOverlayCoords(state, 0.0F), tint, null, state.outlineColor);
    }

    private static int wool(PrimLook look) {
        return look.dye == null ? -1 : ColorLerper.Type.SHEEP.getColor(look.dye);
    }

    /** De que jeito cada espécie segura o item, como no original. */
    static ItemDisplayContext context(Kind.Prim prim, String place) {
        boolean right = place.equals("float") || place.equals("rightHand") && (prim == Kind.Prim.GOBLIN || prim == Kind.Prim.SKELETON_WARRIOR);
        return right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
    }

    private void place(String place, PoseStack pose, CreatureRenderState state) {
        if (place.equals("float")) {
            this.hang(pose, state);
            return;
        }
        if (place.equals("back")) {
            // de través nas costas
            boolean miner = this.prim == Kind.Prim.LOST_MINER;
            pose.rotateDegrees(Axis.YP, -90.0F);
            pose.translate(miner ? 0.25F : 0.1F, 0.15F, -0.1F);
            return;
        }
        switch (this.prim) {
            case TROLLAGER -> {
                pose.scale(1.5F, 1.5F, 1.5F);
                ((PrimModels.Troll) this.getParentModel()).holder().translateAndRotate(pose);
                pose.translate(0.5F, 0.5F, 0.0F);
            }
            case LILY_LURKER -> {
                pose.rotateDegrees(Axis.XP, 90.0F);
                pose.translate(-0.025F, -0.2F, -0.9F);
                pose.scale(2.0F, 2.0F, 2.0F);
            }
            case FILCH_LIZARD -> {
                pose.rotateDegrees(Axis.YP, 90.0F);
                pose.rotateDegrees(Axis.ZP, 200.0F);
                pose.translate(-0.55F, -1.0F, -0.05F);
            }
            case GROVE_SPRITE -> {
                this.at("rightArm", pose);
                pose.rotateDegrees(Axis.XP, -90.0F);
                pose.rotateDegrees(Axis.YP, 180.0F);
                pose.translate(0.0375F, 0.125F, -0.275F);
            }
            case LOST_MINER -> {
                this.at("rightHand", pose);
                pose.translate(-0.25F, -0.5F, -0.1F);
                pose.rotateDegrees(Axis.XP, 90.0F);
                pose.rotateDegrees(Axis.YP, 180.0F);
            }
            default -> {
                boolean left = place.equals("leftHand");
                ModelPart arm = this.at(left ? "leftArm" : "rightArm", null);
                float shift = this.prim == Kind.Prim.SKELETON_WARRIOR ? left ? -1.0F : 1.0F : 0.0F;
                arm.x += shift;
                arm.translateAndRotate(pose);
                arm.x -= shift;
                pose.rotateDegrees(Axis.XP, -90.0F);
                pose.rotateDegrees(Axis.YP, 180.0F);
                pose.translate((left ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
            }
        }
    }

    private ModelPart at(String name, @org.jspecify.annotations.Nullable PoseStack pose) {
        ModelPart part = this.getParentModel().root().getChild(name);
        if (pose != null) part.translateAndRotate(pose);
        return part;
    }

    /** O item solto: o da ferramenta assombrada, que voa inclinada, e o da gosma, boiando na gelatina. */
    private void hang(PoseStack pose, CreatureRenderState state) {
        ItemStack stack = state.prim.items.getOrDefault("float", ItemStack.EMPTY);
        boolean solid = state.boneItems.get("float").usesBlockLight();
        if (this.prim == Kind.Prim.HAUNTED_TOOL) {
            float bob = (Mth.sin(state.ageInTicks * 0.18F) + 0.5F) * 0.3F;
            pose.translate(0.0F, bob - 0.5F, -0.75F);
            pose.rotateDegrees(Axis.XP, 225.0F);
            if (solid) {
                pose.translate(0.0F, 0.0625F, -0.25F);
                pose.scale(0.375F, 0.375F, 0.375F);
                return;
            }
        } else {
            pose.rotateDegrees(Axis.XP, 180.0F);
            if (solid) {
                pose.translate(0.0F, -1.15F, 0.0F);
                pose.scale(0.525F, 0.525F, 0.525F);
                return;
            }
        }
        boolean tool = this.prim == Kind.Prim.TREASURE_SLIME && (stack.has(DataComponents.TOOL) || stack.has(DataComponents.WEAPON));
        float size = tool ? 0.35F : 0.7F;
        pose.translate(0.0F, -1.35F, 0.0F);
        pose.scale(size, size, size);
    }
}
