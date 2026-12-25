package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelLaviathan do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class LaviathanModel extends CitadelModel {
    private final ModelPart middle, body, leftArm, rightArm, leftLeg, rightLeg, tail, neck, neck2, head, bottom_jaw;

    public LaviathanModel(ModelPart whole) {
        super(whole, "alex_laviathan");
        middle = part("root");
        body = part("body");
        leftArm = part("leftArm");
        rightArm = part("rightArm");
        leftLeg = part("leftLeg");
        rightLeg = part("rightLeg");
        tail = part("tail");
        neck = part("neck");
        neck2 = part("neck2");
        head = part("head");
        bottom_jaw = part("bottom_jaw");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        if (ice.baby) {
            scale(part("head"), 1.45F);
        }
        float clampedNeckRot = Math.clamp(-ice.alex.headHeight / 3.0F, -1.0F, 1.0F), headYaw = ice.alex.headYaw;
        float headStillProgress = 1.0F - Math.abs(clampedNeckRot);
        float swimProgress = ice.lean(Lean.SWIM);
        float onLandProgress = Math.max(0.0F, 5.0F - swimProgress);
        float biteProgress = ice.lean(Lean.SNAP);
        neck.xRot += clampedNeckRot;
        neck.z += Math.abs(clampedNeckRot) * 2.0F;
        neck2.xRot -= clampedNeckRot * 0.4F;
        neck2.z += Math.abs(clampedNeckRot) * 2.0F;
        head.xRot -= clampedNeckRot * 0.6F;
        head.z += Math.abs(clampedNeckRot) * 2.0F;
        neck.y -= Math.min(Math.abs(headYaw) / 50.0F, 1.0F);
        neck.yRot += headYaw * 0.65F * RAD;
        neck2.yRot += headYaw * 0.6F * RAD;
        head.yRot += headYaw * 0.45F * RAD;
        lean("onLand", onLandProgress, 5.0F);
        lean("bite", biteProgress, 5.0F);
        float idleSpeed = 0.04F;
        float idleDegree = 0.3F;
        float walkSpeed = swimProgress >= 5.0F ? 0.3F : 0.9F;
        float walkDegree = 0.5F + swimProgress * 0.05F;
        ModelPart[] neckBoxes = {neck, neck2, head};
        chainWave(neckBoxes, idleSpeed, idleDegree * 0.2F, 9.0, age, 1.0F);
        walk(tail, idleSpeed, idleDegree * 0.4F, false, 1.3F, -0.2F, age, 1.0F);
        walk(bottom_jaw, idleSpeed * 2.0F, idleDegree * 0.4F, false, 1.0F, 0.1F, age, 1.0F);
        swing(leftLeg, walkSpeed, walkDegree, true, 2.0F, 0.2F, f, f1 * onLandProgress * 0.2F);
        swing(rightLeg, walkSpeed, walkDegree, false, 2.0F, 0.2F, f, f1 * onLandProgress * 0.2F);
        swing(leftArm, walkSpeed, walkDegree, false, 2.0F, -0.25F, f, f1 * onLandProgress * 0.2F);
        swing(rightArm, walkSpeed, walkDegree, true, 2.0F, -0.25F, f, f1 * onLandProgress * 0.2F);
        bob(body, -walkSpeed * 0.5F, walkDegree * 3.0F, true, f, f1);
        chainSwing(neckBoxes, walkSpeed, walkDegree * 0.3F, -21.0, f, f1 * swimProgress * 0.2F * headStillProgress);
        swing(tail, walkSpeed, walkDegree * 0.5F, false, -3.0F, 0.0F, f, f1 * swimProgress * 0.2F);
        flap(leftLeg, walkSpeed, walkDegree, true, 2.0F, 0.2F, f, f1 * swimProgress * 0.2F);
        flap(rightLeg, walkSpeed, walkDegree, false, 2.0F, 0.2F, f, f1 * swimProgress * 0.2F);
        flap(leftArm, walkSpeed, walkDegree, false, 2.0F, -0.25F, f, f1 * swimProgress * 0.2F);
        flap(rightArm, walkSpeed, walkDegree, true, 2.0F, -0.25F, f, f1 * swimProgress * 0.2F);
        flap(leftLeg, idleSpeed, idleDegree, false, 1.0F, 0.2F, age, swimProgress * 0.2F);
        flap(rightLeg, idleSpeed, idleDegree, true, 1.0F, 0.2F, age, swimProgress * 0.2F);
        flap(leftArm, idleSpeed, idleDegree, false, 1.0F, 0.2F, age, swimProgress * 0.2F);
        flap(rightArm, idleSpeed, idleDegree, true, 1.0F, 0.2F, age, swimProgress * 0.2F);
        tail.z -= f1 * swimProgress * 0.2F;
        body.x += (float) ice.alex.shake.x * 16.0F;
        body.z += (float) ice.alex.shake.z * 16.0F;
    }
}
