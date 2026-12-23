package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.moc.MocLook;

/** A pose do MoCModelSilverSkeleton do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class SilverSkeletonModel extends CodedModel {
    private final ModelPart head, rightArm, rightHand, rightSwordA, rightSwordB, rightSwordC, leftArm, leftHand, leftSwordA, leftSwordB,
            leftSwordC, rightThigh, rightKnee, rightLeg, leftThigh, leftKnee, leftLeg;

    public SilverSkeletonModel(ModelPart root) {
        super(root);
        this.head = this.part("head");
        this.rightArm = this.part("rightArm");
        this.rightHand = this.part("rightHand");
        this.rightSwordA = this.part("rightSwordA");
        this.rightSwordB = this.part("rightSwordB");
        this.rightSwordC = this.part("rightSwordC");
        this.leftArm = this.part("leftArm");
        this.leftHand = this.part("leftHand");
        this.leftSwordA = this.part("leftSwordA");
        this.leftSwordB = this.part("leftSwordB");
        this.leftSwordC = this.part("leftSwordC");
        this.rightThigh = this.part("rightThigh");
        this.rightKnee = this.part("rightKnee");
        this.rightLeg = this.part("rightLeg");
        this.leftThigh = this.part("leftThigh");
        this.leftKnee = this.part("leftKnee");
        this.leftLeg = this.part("leftLeg");
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        MocLook moc = state.moc;
        int leftAttack = moc.left, rightAttack = moc.right;
        boolean riding = moc.riding;
        // correndo, o corpo todo se inclina para a frente
        if (moc.sprinting && speed > 0.3F) this.root.xRot = speed * 20.0F * RAD;
        if (riding) this.root.y += 8.0F;
        float hRotY = yaw * RAD;
        float hRotX = pitch * RAD;
        head.xRot = hRotX;
        head.yRot = hRotY;
        float RLegXRot = Mth.cos(walk * 0.6662F + 3.141593F) * 0.8F * speed;
        float LLegXRot = Mth.cos(walk * 0.6662F) * 0.8F * speed;
        float RLegXRotB = RLegXRot;
        float LLegXRotB = LLegXRot;
        if (leftAttack == 0) {
            leftArm.zRot = Mth.cos(age * 0.09F) * 0.05F - 0.05F;
            leftArm.xRot = RLegXRot;
        } else {
            float armMov = -(Mth.cos(leftAttack * 0.18F) * 3.0F);
            leftArm.xRot = armMov;
        }
        if (rightAttack == 0) {
            rightArm.zRot = -(Mth.cos(age * 0.09F) * 0.05F) + 0.05F;
            rightArm.xRot = LLegXRot;
        } else {
            float armMov = -(Mth.cos(rightAttack * 0.18F) * 3.0F);
            rightArm.xRot = armMov;
        }
        leftHand.xRot = leftSwordA.xRot = leftSwordB.xRot = leftSwordC.xRot = leftArm.xRot;
        leftHand.zRot = leftSwordA.zRot = leftSwordB.zRot = leftSwordC.zRot = leftArm.zRot;
        rightHand.xRot = rightSwordA.xRot = rightSwordB.xRot = rightSwordC.xRot = rightArm.xRot;
        rightHand.zRot = rightSwordA.zRot = rightSwordB.zRot = rightSwordC.zRot = rightArm.zRot;
        if (riding) {
            rightLeg.xRot = 0.0F;
            rightThigh.xRot = -60.0F * RAD;
            rightThigh.yRot = 20.0F * RAD;
            rightKnee.yRot = 20.0F * RAD;
            rightKnee.xRot = -60.0F * RAD;
            leftLeg.xRot = 0.0F;
            leftThigh.yRot = -20.0F * RAD;
            leftKnee.yRot = -20.0F * RAD;
            leftThigh.xRot = -60.0F * RAD;
            leftKnee.xRot = -60.0F * RAD;
        } else {
            rightThigh.yRot = rightKnee.yRot = leftThigh.yRot = leftKnee.yRot = 0.0F;
            rightThigh.xRot = RLegXRot;
            leftThigh.xRot = LLegXRot;
            rightKnee.xRot = rightThigh.xRot;
            leftKnee.xRot = leftThigh.xRot;
            float RLegXRot2 = Mth.cos((walk + 0.1F) * 0.6662F + 3.141593F) * 0.8F * speed;
            float LLegXRot2 = Mth.cos((walk + 0.1F) * 0.6662F) * 0.8F * speed;
            if (speed > 0.15F) {
                if (RLegXRot > RLegXRot2) {
                    RLegXRotB = RLegXRot + 0.43633232F;
                }
                if (LLegXRot > LLegXRot2) {
                    LLegXRotB = LLegXRot + 0.43633232F;
                }
            }
            rightLeg.xRot = LLegXRotB;
            leftLeg.xRot = RLegXRotB;
        }
    }
}
