package net.mysticalcreatures.client;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.mysticalcreatures.MysticalCreatures;

/**
 * Armadura de modelo próprio: peças com o nome das do corpo ("head", "body"...) que copiam a pose de quem veste. São os
 * capacetes de modelo Java do Luminous Beasts (a abóbora e o capuz do executor) e as armaduras GeckoLib dos goblins (as
 * tangas e as orelhas falsas), estas montadas com a UV por face.
 */
public final class ModelArmorRenderer implements ArmorRenderer {
    private final Model<Object> model;
    private final Identifier texture;
    private final EquipmentSlot slot;

    private ModelArmorRenderer(ModelPart root, Identifier texture, EquipmentSlot slot) {
        this(new Model<>(root, RenderTypes::armorCutoutNoCull) {}, texture, slot);
    }

    private ModelArmorRenderer(Model<Object> model, Identifier texture, EquipmentSlot slot) {
        this.model = model;
        this.texture = texture;
        this.slot = slot;
    }

    @Override
    public void render(PoseStack poseStack, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
            HumanoidModel<HumanoidRenderState> contextModel) {
        if (slot != this.slot) return;
        ArmorRenderer.submitTransformCopyingModel(contextModel, state, this.model, state, false, collector, poseStack,
                RenderTypes.armorCutoutNoCull(this.texture), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }

    /** Registra a camada (tela 64×64) e o desenho do item. */
    static void register(String name, String texture, Consumer<PartDefinition> head, ItemLike item) {
        register(name, texture, 64, head, item);
    }

    /** O mesmo, com outra altura de tela. */
    public static void register(String name, String texture, int height, Consumer<PartDefinition> head, ItemLike item) {
        ModelLayerLocation layer = new ModelLayerLocation(MysticalCreatures.id(name), "main");
        ModelLayerRegistry.registerModelLayer(layer, () -> {
            MeshDefinition mesh = new MeshDefinition();
            head.accept(mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO));
            return LayerDefinition.create(mesh, 64, height);
        });
        Identifier location = MysticalCreatures.id("textures/entity/equipment/" + texture + ".png");
        ArmorRenderer.register(context -> new ModelArmorRenderer(context.bakeLayer(layer), location, EquipmentSlot.HEAD), item);
    }

    /** Armadura GeckoLib convertida ({@code models_entity/<model>.json}), com a textura {@code textures/entity/equipment/<texture>.png}. */
    static void registerGeo(String model, String texture, EquipmentSlot slot, ItemLike item) {
        registerGeo(model, "equipment/" + texture, slot, root -> {}, item);
    }

    /** O mesmo, com peças que se mexem com quem veste. */
    public static void registerSwinging(String model, String texture, EquipmentSlot slot, BiConsumer<Map<String, ModelPart>, HumanoidRenderState> swing, ItemLike item) {
        Identifier location = MysticalCreatures.id("textures/entity/" + texture + ".png");
        ArmorRenderer.register(context -> {
            ModelPart root = JsonModels.bake(model);
            Map<String, ModelPart> parts = JsonModels.parts(root, model);
            return new ModelArmorRenderer(new Model<>(root, RenderTypes::armorCutoutNoCull) {
                @Override
                public void setupAnim(Object state) {
                    super.setupAnim(state);
                    if (state instanceof HumanoidRenderState humanoid) swing.accept(parts, humanoid);
                }
            }, location, slot);
        }, item);
    }

    /** O mesmo, com a textura em qualquer pasta de {@code textures/entity} e um ajuste no modelo pronto. */
    public static void registerGeo(String model, String texture, EquipmentSlot slot, Consumer<ModelPart> adjust, ItemLike item) {
        Identifier location = MysticalCreatures.id("textures/entity/" + texture + ".png");
        ArmorRenderer.register(context -> {
            ModelPart root = JsonModels.bake(model);
            adjust.accept(root);
            return new ModelArmorRenderer(root, location, slot);
        }, item);
    }
}
