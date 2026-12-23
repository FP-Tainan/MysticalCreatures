package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;

/** O MoCModelWereHuman: a forma humana do lobisomem é o bípede de sempre, com a textura de 64×32. */
public final class HumanModel extends CodedModel {
    private final ModelPart head, rightArm, leftArm, rightLeg, leftLeg;

    public HumanModel(ModelPart root) {
        super(root);
        this.head = this.part("head");
        this.rightArm = this.part("rightArm");
        this.leftArm = this.part("leftArm");
        this.rightLeg = this.part("rightLeg");
        this.leftLeg = this.part("leftLeg");
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F)
                .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F)), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F), PartPose.ZERO);
        root.addOrReplaceChild("rightArm", CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("leftArm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("rightLeg", CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(-1.9F, 12.0F, 0.0F));
        root.addOrReplaceChild("leftLeg", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(1.9F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        this.head.xRot = pitch * RAD;
        this.head.yRot = yaw * RAD;
        this.rightArm.xRot = Mth.cos(walk * 0.6662F + (float) Math.PI) * speed;
        this.leftArm.xRot = Mth.cos(walk * 0.6662F) * speed;
        this.rightLeg.xRot = Mth.cos(walk * 0.6662F) * 1.4F * speed;
        this.leftLeg.xRot = Mth.cos(walk * 0.6662F + (float) Math.PI) * 1.4F * speed;
        float open = Mth.cos(age * 0.09F) * 0.05F + 0.05F, sway = Mth.sin(age * 0.067F) * 0.05F;
        this.rightArm.zRot = open;
        this.leftArm.zRot = -open;
        this.rightArm.xRot += sway;
        this.leftArm.xRot -= sway;
    }
}
