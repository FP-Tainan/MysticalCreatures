package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O Grutáceo: seis patas que correm em ondas, e a queda de costas batendo as pernas. */
public final class GrottolModel extends MowzModel {
    private final ModelPart body, leg1RightJoint, leg1RightUpper, leg1LeftJoint, leg1LeftUpper, leg3LeftJoint, clawLeftUpper, clawLeftLower,
            leg3RightJoint, leg3RightUpper, leg3RightLower, clawRightUpper, leg3LeftUpper, leg3LeftLower, foot3Left, leg2LeftJoint,
            leg2LeftUpper, leg2LeftLower, foot2Left, clawRightLower, leg1LeftLower, leg2RightJoint, leg2RightUpper, head,
            leg1RightLower, foot1Right, leg2RightLower, foot3Right, foot2Right, foot1Left, dieAnimController;

    public GrottolModel(ModelPart root) {
        super(root, "mowz_grottol");
        body = part("body");
        leg1RightJoint = part("leg1RightJoint");
        leg1RightUpper = part("leg1RightUpper");
        leg1LeftJoint = part("leg1LeftJoint");
        leg1LeftUpper = part("leg1LeftUpper");
        leg3LeftJoint = part("leg3LeftJoint");
        clawLeftUpper = part("clawLeftUpper");
        clawLeftLower = part("clawLeftLower");
        leg3RightJoint = part("leg3RightJoint");
        leg3RightUpper = part("leg3RightUpper");
        leg3RightLower = part("leg3RightLower");
        clawRightUpper = part("clawRightUpper");
        leg3LeftUpper = part("leg3LeftUpper");
        leg3LeftLower = part("leg3LeftLower");
        foot3Left = part("foot3Left");
        leg2LeftJoint = part("leg2LeftJoint");
        leg2LeftUpper = part("leg2LeftUpper");
        leg2LeftLower = part("leg2LeftLower");
        foot2Left = part("foot2Left");
        clawRightLower = part("clawRightLower");
        leg1LeftLower = part("leg1LeftLower");
        leg2RightJoint = part("leg2RightJoint");
        leg2RightUpper = part("leg2RightUpper");
        head = part("head");
        leg1RightLower = part("leg1RightLower");
        foot1Right = part("foot1Right");
        leg2RightLower = part("leg2RightLower");
        foot3Right = part("foot3Right");
        foot2Right = part("foot2Right");
        foot1Left = part("foot1Left");
        dieAnimController = part("dieAnimController");
    }

    @Override
    protected void pose(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        faceTarget(Math.clamp(headYaw, -30.0F, 30.0F), headPitch, 1.0F, head);
        limbSwingAmount = Math.min(limbSwingAmount, 0.5F);
        float globalSpeed = 1.5F, globalDegree = 0.5F;
        swing(leg1LeftJoint, globalSpeed, globalDegree * 1.2F, false, 0.0F, 0.1F, limbSwing, limbSwingAmount);
        flap(leg1LeftUpper, globalSpeed, globalDegree * 0.5F, true, 1.57F, 0.2F, limbSwing, limbSwingAmount);
        flap(leg1LeftLower, globalSpeed, globalDegree * 0.8F, true, 1.57F, 0.0F, limbSwing, limbSwingAmount);
        flap(foot1Left, globalSpeed, globalDegree * 1.3F, false, 1.57F, 0.0F, limbSwing, limbSwingAmount);
        swing(leg2LeftJoint, globalSpeed, globalDegree * 1.2F, false, 1.57F, 0.1F, limbSwing, limbSwingAmount);
        flap(leg2LeftUpper, globalSpeed, globalDegree * 0.5F, true, 3.14F, 0.2F, limbSwing, limbSwingAmount);
        flap(leg2LeftLower, globalSpeed, globalDegree * 0.8F, true, 3.14F, 0.0F, limbSwing, limbSwingAmount);
        flap(foot2Left, globalSpeed, globalDegree * 1.3F, false, 3.14F, 0.0F, limbSwing, limbSwingAmount);
        swing(leg3LeftJoint, globalSpeed, globalDegree * 1.2F, false, 3.14F, 0.1F, limbSwing, limbSwingAmount);
        flap(leg3LeftUpper, globalSpeed, globalDegree * 0.5F, true, 4.71F, 0.2F, limbSwing, limbSwingAmount);
        flap(leg3LeftLower, globalSpeed, globalDegree * 0.8F, true, 4.71F, 0.0F, limbSwing, limbSwingAmount);
        flap(foot3Left, globalSpeed, globalDegree * 1.3F, false, 4.71F, 0.0F, limbSwing, limbSwingAmount);
        swing(leg1RightJoint, globalSpeed, globalDegree * 1.2F, false, 0.0F, -0.1F, limbSwing, limbSwingAmount);
        flap(leg1RightUpper, globalSpeed, globalDegree * 0.5F, true, 1.57F, -0.2F, limbSwing, limbSwingAmount);
        flap(leg1RightLower, globalSpeed, globalDegree * 0.8F, true, 1.57F, 0.0F, limbSwing, limbSwingAmount);
        flap(foot1Right, globalSpeed, globalDegree * 1.3F, false, 1.57F, 0.0F, limbSwing, limbSwingAmount);
        swing(leg2RightJoint, globalSpeed, globalDegree * 1.2F, false, 1.57F, -0.1F, limbSwing, limbSwingAmount);
        flap(leg2RightUpper, globalSpeed, globalDegree * 0.5F, true, 3.14F, -0.2F, limbSwing, limbSwingAmount);
        flap(leg2RightLower, globalSpeed, globalDegree * 0.8F, true, 3.14F, 0.0F, limbSwing, limbSwingAmount);
        flap(foot2Right, globalSpeed, globalDegree * 1.3F, false, 3.14F, 0.0F, limbSwing, limbSwingAmount);
        swing(leg3RightJoint, globalSpeed, globalDegree * 1.2F, false, 3.14F, -0.1F, limbSwing, limbSwingAmount);
        flap(leg3RightUpper, globalSpeed, globalDegree * 0.5F, true, 4.71F, -0.2F, limbSwing, limbSwingAmount);
        flap(leg3RightLower, globalSpeed, globalDegree * 0.8F, true, 4.71F, 0.0F, limbSwing, limbSwingAmount);
        flap(foot3Right, globalSpeed, globalDegree * 1.3F, false, 4.71F, 0.0F, limbSwing, limbSwingAmount);
        keys("idle");
        if (look.anim == MowzAnim.GROTTOL_DIE) {
            keys("die");
            body.y -= 18.0F * (-4.0F * dieAnimController.x * dieAnimController.x + 4.0F * dieAnimController.x);
            globalSpeed = 1.0F;
            globalDegree = 0.5F * dieAnimController.y;
            flap(body, globalSpeed, globalDegree * 0.2F, true, 0.0F, 0.0F, age, 1.0F);
            body.x -= 1.0F * globalDegree * Math.cos(age * globalSpeed);
            flap(leg1LeftUpper, globalSpeed, globalDegree * 0.5F, true, 1.57F, -0.9F, age, 1.0F);
            flap(leg1LeftLower, globalSpeed, globalDegree * 0.8F, true, 2.0700002F, 0.4F, age, 1.0F);
            flap(foot1Left, globalSpeed, globalDegree * 0.5F, false, 2.5700002F, -0.1F, age, 1.0F);
            flap(leg2LeftUpper, globalSpeed, globalDegree * 0.5F, true, 3.14F, -0.9F, age, 1.0F);
            flap(leg2LeftLower, globalSpeed, globalDegree * 0.8F, true, 3.64F, 0.4F, age, 1.0F);
            flap(foot2Left, globalSpeed, globalDegree * 0.5F, false, 4.1400003F, -0.1F, age, 1.0F);
            flap(leg3LeftUpper, globalSpeed, globalDegree * 0.5F, true, 4.71F, -0.9F, age, 1.0F);
            flap(leg3LeftLower, globalSpeed, globalDegree * 0.8F, true, 5.21F, 0.4F, age, 1.0F);
            flap(foot3Left, globalSpeed, globalDegree * 0.5F, false, 5.71F, -0.1F, age, 1.0F);
            flap(leg1RightUpper, globalSpeed, globalDegree * 0.5F, true, 1.57F, 0.9F, age, 1.0F);
            flap(leg1RightLower, globalSpeed, globalDegree * 0.8F, true, 2.0700002F, -0.4F, age, 1.0F);
            flap(foot1Right, globalSpeed, globalDegree * 0.5F, false, 2.5700002F, 0.1F, age, 1.0F);
            flap(leg2RightUpper, globalSpeed, globalDegree * 0.5F, true, 3.14F, 0.9F, age, 1.0F);
            flap(leg2RightLower, globalSpeed, globalDegree * 0.8F, true, 3.64F, -0.4F, age, 1.0F);
            flap(foot2Right, globalSpeed, globalDegree * 0.5F, false, 4.1400003F, 0.1F, age, 1.0F);
            flap(leg3RightUpper, globalSpeed, globalDegree * 0.5F, true, 4.71F, 0.9F, age, 1.0F);
            flap(leg3RightLower, globalSpeed, globalDegree * 0.8F, true, 5.21F, -0.4F, age, 1.0F);
            flap(foot3Right, globalSpeed, globalDegree * 0.5F, false, 5.71F, 0.1F, age, 1.0F);
            flap(clawLeftUpper, globalSpeed, globalDegree * 0.5F, true, 0.0F, -0.3F, age, 1.0F);
            flap(clawLeftLower, globalSpeed, globalDegree * 0.5F, true, 0.5F, 0.0F, age, 1.0F);
            flap(clawRightUpper, globalSpeed, globalDegree * 0.5F, true, 0.0F, 0.3F, age, 1.0F);
            flap(clawRightLower, globalSpeed, globalDegree * 0.5F, true, 0.5F, 0.0F, age, 1.0F);
        }
        keys("burrow");
    }
}
