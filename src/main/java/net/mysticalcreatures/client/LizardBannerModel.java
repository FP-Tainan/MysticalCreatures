package net.mysticalcreatures.client;

import java.util.EnumSet;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.mysticalcreatures.MysticalCreatures;

/**
 * O estandarte de guerra dos homens-lagarto, com a geometria do tral (ModelLizardBannerStand e ModelLizardBanner):
 * mastro de 3 blocos, travessa, enfeites e a bandeira de 22×41. De pé, para o bloco; inclinado para trás, nas costas.
 */
final class LizardBannerModel extends Model<Unit> {
    static final Identifier TEXTURE = MysticalCreatures.id("textures/block/lizard_banner_model.png");
    static final ModelLayerLocation STAND = new ModelLayerLocation(MysticalCreatures.id("lizard_banner"), "stand");
    static final ModelLayerLocation BACK = new ModelLayerLocation(MysticalCreatures.id("lizard_banner"), "back");

    LizardBannerModel(ModelPart root) {
        super(root, RenderTypes::entityCutout);
    }

    /** No bloco: o mastro sai do chão. */
    static LayerDefinition stand() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("Root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        parts(root);
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Nas costas do porta-estandarte: 30 px acima dos pés, 6 px atrás e uns 17,5° inclinado. */
    static LayerDefinition back() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("Root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        parts(root.addOrReplaceChild("Staff", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -30.0F, 6.0F, -0.3054F, 0.0F, 0.0F)));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void parts(PartDefinition parent) {
        PartPose flipped = PartPose.offsetAndRotation(0.0F, -43.75F, 1.2703F, -3.1416F, 0.0F, 3.1416F);
        parent.addOrReplaceChild("pole_r1", CubeListBuilder.create().texOffs(0, 41).addBox(-2.0F, -4.25F, -0.2703F, 4.0F, 48.0F, 3.0F, new CubeDeformation(0.0F)), flipped);
        parent.addOrReplaceChild("pole_r2", CubeListBuilder.create().texOffs(14, 47).addBox(-2.0F, -4.25F, -0.2703F, 4.0F, 48.0F, 3.0F, new CubeDeformation(0.15F)), flipped);
        parent.addOrReplaceChild("bar_r1", CubeListBuilder.create().texOffs(14, 41).addBox(-13.0F, -7.25F, -0.2703F, 26.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), flipped);
        parent.addOrReplaceChild("bar_r2", CubeListBuilder.create().texOffs(28, 58).addBox(-8.0458F, -16.1775F, -0.2703F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.1F)),
                PartPose.offsetAndRotation(0.0F, -43.75F, 1.2703F, 3.1416F, 0.0F, -2.3562F));
        parent.addOrReplaceChild("bar_r3", CubeListBuilder.create().texOffs(28, 58).mirror().addBox(4.0458F, -16.1775F, -0.2703F, 4.0F, 4.0F, 3.0F, new CubeDeformation(0.1F)).mirror(false),
                PartPose.offsetAndRotation(0.0F, -43.75F, 1.2703F, -3.1416F, 0.0F, 2.3562F));
        parent.addOrReplaceChild("bar_r4", CubeListBuilder.create().texOffs(28, 47).addBox(-1.5F, -16.25F, -0.2703F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), flipped);
        parent.addOrReplaceChild("bar_r5", CubeListBuilder.create().texOffs(40, 47).addBox(-1.5F, -8.25F, -0.2703F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), flipped);
        parent.addOrReplaceChild("bar_r6", CubeListBuilder.create().texOffs(39, 52).addBox(-1.0F, -15.25F, 0.2297F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)), flipped);
        parent.addOrReplaceChild("bar_r7", CubeListBuilder.create().texOffs(33, 51).addBox(-2.5F, -23.25F, 1.1047F, 5.0F, 7.0F, 0.0F, EnumSet.of(Direction.NORTH)), flipped);
        parent.addOrReplaceChild("bar_r7b", CubeListBuilder.create().texOffs(28, 51).addBox(-2.5F, -23.25F, 1.3547F, 5.0F, 7.0F, 0.0F, EnumSet.of(Direction.SOUTH)), flipped);
        PartPose turned = PartPose.offsetAndRotation(0.0F, -43.75F, 1.2703F, 0.0F, 1.5708F, 0.0F);
        parent.addOrReplaceChild("bar_r8", CubeListBuilder.create().texOffs(33, 51).addBox(-1.2703F, -23.25F, -0.125F, 5.0F, 7.0F, 0.0F, EnumSet.of(Direction.NORTH)), turned);
        parent.addOrReplaceChild("bar_r8b", CubeListBuilder.create().texOffs(28, 51).addBox(-1.2703F, -23.25F, 0.125F, 5.0F, 7.0F, 0.0F, EnumSet.of(Direction.SOUTH)), turned);
        parent.addOrReplaceChild("bar_r9", CubeListBuilder.create().texOffs(44, 0).addBox(-13.0F, -7.25F, -0.2703F, 26.0F, 3.0F, 3.0F, new CubeDeformation(0.25F)), flipped);
        PartPose flag = PartPose.offset(0.0F, -43.75F, 1.2703F);
        parent.addOrReplaceChild("flag_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-11.0F, -5.4207F, -3.1453F, 22.0F, 41.0F, 0.0F, EnumSet.of(Direction.NORTH)), flag);
        parent.addOrReplaceChild("flag_r1b", CubeListBuilder.create().texOffs(0, 0).addBox(-11.0F, -5.4207F, -2.8953F, 22.0F, 41.0F, 0.0F, EnumSet.of(Direction.SOUTH)), flag);
    }
}
