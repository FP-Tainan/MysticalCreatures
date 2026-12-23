package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;

/** A pose do MoCModelMiniGolem do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class MiniGolemModel extends CodedModel {
    private final ModelPart head, headRed, leftShoulder, leftArm, leftArmRingA, leftArmRingB, rightShoulder, rightArm, rightArmRingA, rightArmRingB,
            rightLeg, rightFoot, leftLeg, leftFoot;
    private final ModelPart[] calm, red;

    public MiniGolemModel(ModelPart root) {
        super(root);
        this.head = this.part("head");
        this.headRed = this.part("headRed");
        this.leftShoulder = this.part("leftShoulder");
        this.leftArm = this.part("leftArm");
        this.leftArmRingA = this.part("leftArmRingA");
        this.leftArmRingB = this.part("leftArmRingB");
        this.rightShoulder = this.part("rightShoulder");
        this.rightArm = this.part("rightArm");
        this.rightArmRingA = this.part("rightArmRingA");
        this.rightArmRingB = this.part("rightArmRingB");
        this.rightLeg = this.part("rightLeg");
        this.rightFoot = this.part("rightFoot");
        this.leftLeg = this.part("leftLeg");
        this.leftFoot = this.part("leftFoot");
        this.calm = this.parts("head", "body");
        this.red = this.parts("headRed", "bodyRed");
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        boolean hasRock = state.moc.rock, angry = state.moc.angry;
        show(!angry, this.calm);
        show(angry, this.red);
        float hRotY = yaw * RAD;
        float RLegXRot = Mth.cos(walk * 0.6662F + 3.141593F) * 0.8F * speed;
        float LLegXRot = Mth.cos(walk * 0.6662F) * 0.8F * speed;
        rightLeg.xRot = RLegXRot;
        rightFoot.xRot = RLegXRot;
        leftLeg.xRot = LLegXRot;
        leftFoot.xRot = LLegXRot;
        head.yRot = (float) (-Math.PI / 4) + hRotY;
        headRed.yRot = (float) (-Math.PI / 4) + hRotY;
        if (hasRock) {
            leftShoulder.zRot = 0.0F;
            leftShoulder.xRot = -180.0F * RAD;
            rightShoulder.zRot = 0.0F;
            rightShoulder.xRot = -180.0F * RAD;
        } else {
            leftShoulder.zRot = Mth.cos(age * 0.09F) * 0.05F - 0.05F;
            leftShoulder.xRot = RLegXRot;
            rightShoulder.zRot = -(Mth.cos(age * 0.09F) * 0.05F) + 0.05F;
            rightShoulder.xRot = LLegXRot;
        }
        rightArm.xRot = rightArmRingA.xRot = rightArmRingB.xRot = rightShoulder.xRot;
        rightArm.zRot = rightArmRingA.zRot = rightArmRingB.zRot = rightShoulder.zRot;
        leftArm.xRot = leftArmRingA.xRot = leftArmRingB.xRot = leftShoulder.xRot;
        leftArm.zRot = leftArmRingA.zRot = leftArmRingB.zRot = leftShoulder.zRot;
    }
}
