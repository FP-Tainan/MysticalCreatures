package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelSkreecher do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class SkreecherModel extends CitadelModel {
    private final ModelPart body, head, leftLeg, rightLeg, leftArmPivot, leftArm, rightArmPivot, rightArm;

    public SkreecherModel(ModelPart root) {
        super(root, "alex_skreecher");
        body = part("body");
        head = part("head");
        leftLeg = part("leftLeg");
        rightLeg = part("rightLeg");
        leftArmPivot = part("leftArmPivot");
        leftArm = part("leftArm");
        rightArmPivot = part("rightArmPivot");
        rightArm = part("rightArm");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float clingProgress = ice.lean(Lean.CLING);
        float groundProgress = 5.0F - clingProgress;
        float clapProgress = ice.lean(Lean.CLAP);
        float distanceToCeiling = ice.alex.reach;
        float armScale = 0.3F + distanceToCeiling * clingProgress * 0.2F + 0.7F * groundProgress * 0.2F;
        float armDegree = (5.0F - distanceToCeiling) * 0.2F;
        float walkSpeed = 1.0F;
        float walkDegree = 0.6F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.1F;
        float groundSpeed = groundProgress * 0.2F;
        float feetStill = (5.0F - clapProgress) * 0.2F;
        float clingSpeed = clingProgress * 0.2F;
        scale(rightArm, 1.0F, armScale, 1.0F);
        scale(leftArm, 1.0F, armScale, 1.0F);
        lean("cling", clingProgress, 5.0F);
        lean("clap", clapProgress, 5.0F);
        walk(body, idleSpeed, idleDegree, false, 0.0F, 0.0F, age, 1.0F);
        walk(rightLeg, idleSpeed, idleDegree, false, -1.0F, 0.0F, age, feetStill);
        walk(leftLeg, idleSpeed, idleDegree, false, -1.0F, 0.0F, age, feetStill);
        walk(leftArmPivot, idleSpeed, idleDegree, true, 0.0F, 0.0F, age, 1.0F);
        walk(rightArmPivot, idleSpeed, idleDegree, true, 0.0F, 0.0F, age, 1.0F);
        bob(head, idleSpeed, -idleDegree * 2.0F, false, f, 1.0F);
        walk(body, walkSpeed, walkDegree, false, 0.0F, 0.3F, f, f1 * groundSpeed);
        walk(head, walkSpeed, walkDegree * 0.5F, true, 0.3F, 0.3F, f, f1 * groundSpeed);
        swing(leftArm, walkSpeed, walkDegree, true, 0.0F, 0.0F, f, f1 * groundSpeed);
        swing(rightArm, walkSpeed, walkDegree, false, 0.0F, 0.0F, f, f1 * groundSpeed);
        walk(rightLeg, walkSpeed, walkDegree, false, 1.0F, 0.3F, f, f1 * groundSpeed * feetStill);
        walk(leftLeg, walkSpeed, walkDegree, false, 1.0F, 0.3F, f, f1 * groundSpeed * feetStill);
        swing(leftArm, walkSpeed, walkDegree, false, -2.0F, -0.2F, f, f1 * groundSpeed);
        swing(rightArm, walkSpeed, walkDegree, false, -2.0F, 0.2F, f, f1 * groundSpeed);
        swing(leftArm, walkSpeed, armDegree * walkDegree, false, 0.0F, 0.0F, f, f1 * clingSpeed);
        swing(rightArm, walkSpeed, armDegree * walkDegree, false, 0.0F, 0.0F, f, f1 * clingSpeed);
        walk(leftArm, walkSpeed, armDegree * walkDegree * 0.2F, true, 1.0F, 0.0F, f, f1 * clingSpeed);
        walk(rightArm, walkSpeed, armDegree * walkDegree * 0.2F, false, 1.0F, 0.0F, f, f1 * clingSpeed);
        walk(rightLeg, walkSpeed, walkDegree, false, 2.0F, 0.4F, f, f1 * clingSpeed * feetStill);
        walk(leftLeg, walkSpeed, walkDegree, true, 2.0F, -0.4F, f, f1 * clingSpeed * feetStill);
        swing(body, walkSpeed, walkDegree * 0.2F, false, 0.0F, 0.0F, f, f1 * clingSpeed);
        swing(head, walkSpeed, walkDegree * 0.2F, true, 0.0F, 0.0F, f, f1 * clingSpeed);
        swing(head, 10.0F, 0.05F, false, 0.0F, 0.0F, age, clapProgress * 0.2F);
        flap(leftLeg, 0.8F, 0.5F, false, 0.0F, -0.45F, age, clapProgress * 0.2F);
        flap(rightLeg, 0.8F, 0.5F, true, 0.0F, -0.45F, age, clapProgress * 0.2F);
        swing(leftLeg, 0.8F, 0.35F, false, 0.0F, -0.15F, age, clapProgress * 0.2F);
        swing(rightLeg, 0.8F, 0.35F, true, 0.0F, -0.15F, age, clapProgress * 0.2F);
        bob(body, idleSpeed * 3.0F, -idleDegree * 5.0F, false, age, clingSpeed);
        bob(rightArmPivot, idleSpeed * 3.0F, idleDegree * 8.0F, false, age, clingSpeed);
        bob(leftArmPivot, idleSpeed * 3.0F, idleDegree * 8.0F, false, age, clingSpeed);
        faceTarget(yaw, pitch, 1.0F, head);
    }
}
