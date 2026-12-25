package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelCosmaw do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class CosmawModel extends CitadelModel {
    private final ModelPart body, leftArm, rightArm, leftFin, rightFin, mouthArm1, mouthArm2, topJaw, lowerJaw, eyesBase, tail, leftLeg, rightLeg,
            tailFin;

    public CosmawModel(ModelPart root) {
        super(root, "alex_cosmaw");
        body = part("body");
        leftArm = part("leftArm");
        rightArm = part("rightArm");
        leftFin = part("leftFin");
        rightFin = part("rightFin");
        mouthArm1 = part("mouthArm1");
        mouthArm2 = part("mouthArm2");
        topJaw = part("topJaw");
        lowerJaw = part("lowerJaw");
        eyesBase = part("eyesBase");
        tail = part("tail");
        leftLeg = part("leftLeg");
        rightLeg = part("rightLeg");
        tailFin = part("tailFin");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        if (ice.baby) {
            scale(part("eyesBase"), 1.5F);
        }
        float walkSpeed = 0.7F;
        float walkDegree = 0.4F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.2F;
        float clutchProgress = ice.lean(Lean.CLUTCH), biteProgress = ice.lean(Lean.SNAP);
        float openProgress = Math.max(Math.max(ice.lean(Lean.SUCK), clutchProgress), biteProgress);
        float dip = Math.clamp(ice.alex.dip, -45.0F, 45.0F);
        float cosmawPitch = dip * RAD * (5.0F - clutchProgress) * 0.2F;
        float cosmawPitchPos = dip / 90.0F * (5.0F - clutchProgress) * 0.2F;
        body.xRot += cosmawPitch;
        eyesBase.xRot -= cosmawPitch;
        mouthArm1.xRot -= cosmawPitch * 0.2F;
        mouthArm2.xRot -= cosmawPitch * 1.7F;
        lowerJaw.xRot -= cosmawPitch * 0.3F;
        topJaw.xRot -= cosmawPitch * 0.3F;
        if (cosmawPitchPos > 0.0F) {
            mouthArm2.y -= Math.min(cosmawPitchPos * 6.0F, 3.0F);
        } else {
            mouthArm2.z -= cosmawPitchPos * 3.0F;
            mouthArm2.y += cosmawPitchPos;
        }
        walk(body, idleSpeed, idleDegree * 0.1F, false, -1.0F, 0.05F, age, 1.0F);
        walk(tail, idleSpeed, idleDegree * -0.15F, true, -1.0F, 0.05F, age, 1.0F);
        swing(leftFin, idleSpeed, idleDegree * 0.22F, false, -2.0F, 0.05F, age, 1.0F);
        swing(rightFin, idleSpeed, idleDegree * 0.22F, true, -2.0F, 0.05F, age, 1.0F);
        walk(eyesBase, idleSpeed, idleDegree * 0.1F, true, -1.0F, 0.05F, age, 1.0F);
        walk(lowerJaw, idleSpeed, idleDegree * 0.2F, true, 1.0F, -0.05F, age, 1.0F);
        walk(topJaw, idleSpeed, idleDegree * 0.2F, true, 1.0F, 0.05F, age, 1.0F);
        walk(mouthArm1, idleSpeed, idleDegree * 0.4F, false, 2.0F, 0.05F, age, 1.0F);
        walk(mouthArm2, idleSpeed, idleDegree * 0.6F, true, 2.0F, 0.05F, age, 1.0F);
        bob(body, idleSpeed * 2.0F, idleDegree * 4.0F, false, age, 1.0F);
        walk(leftArm, idleSpeed, idleDegree * 0.3F, false, -2.0F, -0.05F, age, 1.0F);
        walk(rightArm, idleSpeed, idleDegree * 0.3F, false, -2.0F, -0.05F, age, 1.0F);
        walk(leftLeg, idleSpeed, idleDegree * 0.3F, false, -3.0F, -0.05F, age, 1.0F);
        walk(rightLeg, idleSpeed, idleDegree * 0.3F, false, -3.0F, -0.05F, age, 1.0F);
        swing(tail, walkSpeed, walkDegree * 0.5F, false, -1.0F, 0.0F, f, f1);
        swing(tailFin, walkSpeed, walkDegree * 0.25F, false, -1.0F, 0.0F, f, f1);
        flap(leftFin, walkSpeed, walkDegree * 0.7F, false, -2.0F, 0.05F, f, f1);
        flap(rightFin, walkSpeed, walkDegree * 0.7F, true, -2.0F, 0.05F, f, f1);
        walk(leftArm, walkSpeed, walkDegree * 0.3F, false, -2.0F, -0.05F, f, f1);
        walk(rightArm, walkSpeed, walkDegree * 0.3F, false, -2.0F, -0.05F, f, f1);
        bob(body, walkSpeed, walkDegree * 4.0F, false, f, f1);
        lean("open", openProgress, 5.0F);
        lean("clutch", clutchProgress, 5.0F);
        lean("bite", biteProgress, 5.0F);
        float eyeYaw = Math.clamp(yaw, -40.0F, 40.0F) * RAD;
        eyesBase.yRot += eyeYaw * 0.35F;
    }
}
