package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelWarpedToad do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class WarpedToadModel extends CitadelModel {
    private final ModelPart body, tongue, left_arm, right_arm, left_gland, right_gland, left_leg, left_foot_pivot, left_foot, right_leg,
            right_foot_pivot, right_foot;

    public WarpedToadModel(ModelPart root) {
        super(root, "alex_warped_toad");
        body = part("body");
        tongue = part("tongue");
        left_arm = part("left_arm");
        right_arm = part("right_arm");
        left_gland = part("left_gland");
        right_gland = part("right_gland");
        left_leg = part("left_leg");
        left_foot_pivot = part("left_foot_pivot");
        left_foot = part("left_foot");
        right_leg = part("right_leg");
        right_foot_pivot = part("right_foot_pivot");
        right_foot = part("right_foot");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float attackProgress = ice.lean(Lean.SNAP);
        float walkSpeed = 1.2F;
        float walkDegree = 0.5F;
        float swimSpeed = 0.4F;
        float swimDegree = 0.9F;
        float blinkProgress = Math.max(attackProgress, ice.lean(Lean.BLINK));
        float sitProgress = ice.lean(Lean.SIT);
        float swimProgress = ice.lean(Lean.SWIM);
        float fallProgress = ice.lean(Lean.FALL);
        float jumpProgress = Math.max(0.0F, ice.lean(Lean.JUMP) - fallProgress);
        float glowyBob = 0.75F + (Mth.cos(age * 0.2F) + 1.0F) * 0.125F + attackProgress * 0.1F;
        float tongueScale = 1.0F + attackProgress * 0.285F * ice.alex.reach;
        float tongueCorners = 1.0F - attackProgress * 0.1F;
        scale(right_gland, glowyBob, glowyBob, glowyBob);
        scale(left_gland, glowyBob, glowyBob, glowyBob);
        scale(tongue, tongueCorners, tongueCorners, tongueScale);
        lean("blink", blinkProgress, 5.0F);
        lean("attack", attackProgress, 5.0F);
        lean("sit", sitProgress, 5.0F);
        lean("swim", swimProgress, 5.0F);
        float walkAmount = (5.0F - swimProgress) * 0.2F - Math.max(jumpProgress, fallProgress) * 0.2F;
        float walkSwingAmount = f1 * walkAmount;
        float swimSwingAmount = f1 * 0.2F * swimProgress;
        swing(right_leg, swimSpeed, swimDegree, false, -2.5F, -0.3F, f, swimSwingAmount);
        swing(left_leg, swimSpeed, swimDegree, true, -2.5F, -0.3F, f, swimSwingAmount);
        flap(right_foot, swimSpeed, swimDegree, false, -1.0F, -0.3F, f, swimSwingAmount);
        flap(left_foot, swimSpeed, swimDegree, true, -1.0F, -0.3F, f, swimSwingAmount);
        flap(right_arm, swimSpeed, swimDegree, false, -2.5F, -0.1F, f, swimSwingAmount);
        flap(left_arm, swimSpeed, swimDegree, true, -2.5F, -0.1F, f, swimSwingAmount);
        swing(right_arm, swimSpeed, swimDegree, false, -2.5F, 0.3F, f, swimSwingAmount);
        swing(left_arm, swimSpeed, swimDegree, true, -2.5F, 0.3F, f, swimSwingAmount);
        swing(body, swimSpeed, swimDegree * 0.1F, false, 0.0F, 0.0F, f, swimSwingAmount);
        lean("pose", Math.min(walkSwingAmount, 0.5F), 0.5F);
        flap(body, walkSpeed, walkDegree * 0.35F, false, 0.0F, 0.0F, f, walkSwingAmount);
        swing(body, walkSpeed, walkDegree * 0.35F, false, 1.0F, 0.0F, f, walkSwingAmount);
        walk(left_arm, walkSpeed, walkDegree, false, -2.5F, -0.3F, f, walkSwingAmount);
        walk(right_arm, walkSpeed, walkDegree, true, -2.5F, 0.3F, f, walkSwingAmount);
        walk(right_leg, walkSpeed, walkDegree, false, -2.5F, 0.1F, f, walkSwingAmount);
        walk(left_leg, walkSpeed, walkDegree, true, -2.5F, -0.1F, f, walkSwingAmount);
        left_foot_pivot.xRot -= walkAmount * (left_leg.xRot + body.xRot);
        left_foot_pivot.zRot -= walkAmount * body.zRot;
        right_foot_pivot.xRot -= walkAmount * (right_leg.xRot + body.xRot);
        right_foot_pivot.zRot -= walkAmount * body.zRot;
        left_arm.z = left_arm.z
        + 1.5F * (float)(Math.sin(f * walkSpeed - 2.5) * walkSwingAmount * walkDegree - walkSwingAmount * walkDegree);
        left_arm.y = left_arm.y
        + 0.5F * (float)(Math.sin(f * walkSpeed - 2.5) * walkSwingAmount * walkDegree - walkSwingAmount * walkDegree);
        right_arm.z = right_arm.z
        + 1.5F * (float)(Math.sin(-(f * walkSpeed) + 2.5) * walkSwingAmount * walkDegree - walkSwingAmount * walkDegree);
        right_arm.y = right_arm.y
        + 0.5F * (float)(Math.sin(-(f * walkSpeed) + 2.5) * walkSwingAmount * walkDegree - walkSwingAmount * walkDegree);
        float leftLegS = (float)(Math.sin(f * walkSpeed - 2.5) * walkSwingAmount * walkDegree - walkSwingAmount * walkDegree);
        float rightLegs = (float)(Math.sin(-(f * walkSpeed) + 2.5) * walkSwingAmount * walkDegree - walkSwingAmount * walkDegree);
        left_leg.y += 1.5F * leftLegS;
        right_leg.y += 1.5F * rightLegs;
        left_leg.z -= 3.0F * leftLegS;
        right_leg.z -= 3.0F * rightLegs;
        left_foot_pivot.z -= 1.5F * leftLegS;
        right_foot_pivot.z -= 1.5F * rightLegs;
        if (attackProgress > 0.0F) {
            tongue.xRot += pitch * RAD;
        }
        lean("fall", fallProgress, 5.0F);
        lean("jump", jumpProgress, 5.0F);
        lean("fall_2", fallProgress, 5.0F);
        lean("jump_2", jumpProgress, 5.0F);
    }
}
