package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;

/** O MoCModelWraith: a cabeça e o manto não se mexem; os braços vão estendidos e batem juntos. */
public final class WraithModel extends CodedModel {
    private final ModelPart rightArm, leftArm;

    public WraithModel(ModelPart root) {
        super(root);
        this.rightArm = this.part("rightArm");
        this.leftArm = this.part("leftArm");
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 40).addBox(-4.0F, -8.0F, -4.0F, 1.0F, 1.0F, 1.0F)
                .texOffs(0, 0).addBox(-5.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(36, 0).addBox(-6.0F, 0.0F, -2.0F, 10.0F, 20.0F, 4.0F), PartPose.ZERO);
        root.addOrReplaceChild("rightArm", CubeListBuilder.create().texOffs(16, 16).addBox(-5.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("leftArm", CubeListBuilder.create().texOffs(16, 16).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("rightLeg", CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 2.0F, 2.0F, 2.0F), PartPose.offset(-2.0F, 12.0F, 0.0F));
        root.addOrReplaceChild("leftLeg", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2.0F, 0.0F, -2.0F, 2.0F, 2.0F, 2.0F), PartPose.offset(2.0F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        this.rightArm.yRot = -0.1F;
        this.leftArm.yRot = 0.1F;
        if (state.moc.attack != 0) {
            this.rightArm.xRot = this.leftArm.xRot = -(Mth.cos(state.moc.attack * 0.12F) * 4.0F);
        } else {
            float sway = Mth.sin(age * 0.067F) * 0.05F;
            this.rightArm.xRot = -1.570796F + sway;
            this.leftArm.xRot = -1.570796F - sway;
        }
        float open = Mth.cos(age * 0.09F) * 0.05F + 0.05F;
        this.rightArm.zRot = open;
        this.leftArm.zRot = -open;
    }
}
