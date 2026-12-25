package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelDropBear do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class DropBearModel extends CitadelModel {
    private final ModelPart body, leg_left, leg_right, front_body, head, nose, ear_left, ear_right, arm_left, arm_right;

    public DropBearModel(ModelPart root) {
        super(root, "alex_drop_bear");
        body = part("body");
        leg_left = part("leg_left");
        leg_right = part("leg_right");
        front_body = part("front_body");
        head = part("head");
        nose = part("nose");
        ear_left = part("ear_left");
        ear_right = part("ear_right");
        arm_left = part("arm_left");
        arm_right = part("arm_right");
    }


    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("bite");
        keys("swipe_l");
        keys("swipe_r");
        keys("jumpup");
        float upsideDownProgress = ice.lean(Lean.CLING);
        float walkSpeed = 0.7F;
        float walkDegree = 0.7F;
        float idleSpeed = 0.2F;
        float idleDegree = 0.1F;
        float invert = upsideDownProgress > 0.0F ? -1.0F : 1.0F;
        lean("upsideDown", upsideDownProgress, 5.0F);
        walk(leg_left, walkSpeed, walkDegree, false, 0.0F, 0.0F, f, f1);
        bob(leg_left, walkSpeed, walkDegree, false, f, f1);
        walk(leg_right, walkSpeed, walkDegree, true, 0.0F, 0.0F, f, f1);
        bob(leg_right, walkSpeed, walkDegree, false, f, f1);
        walk(arm_right, walkSpeed, walkDegree, false, 0.0F, 0.0F, f, f1);
        walk(arm_left, walkSpeed, walkDegree, true, 0.0F, 0.0F, f, f1);
        bob(arm_left, walkSpeed, walkDegree, false, f, f1);
        bob(arm_right, walkSpeed, walkDegree, false, f, f1);
        flap(front_body, walkSpeed, walkDegree * 0.2F, false, -2.0F, 0.0F, f, f1);
        flap(head, walkSpeed, walkDegree * 0.2F, true, -2.0F, 0.0F, f, f1);
        bob(body, walkSpeed, walkDegree, false, f, f1);
        flap(ear_right, walkSpeed, walkDegree * 0.2F, false, -1.0F, 0.0F, f, f1);
        flap(ear_left, walkSpeed, walkDegree * 0.2F, true, -1.0F, 0.0F, f, f1);
        flap(ear_right, idleSpeed, idleDegree, false, -1.0F, 0.0F, age, 1.0F);
        flap(ear_left, idleSpeed, idleDegree, true, -1.0F, 0.0F, age, 1.0F);
        flap(nose, idleSpeed * 0.5F, idleDegree, false, 0.0F, 0.0F, age, 1.0F);
        head.yRot += yaw * 0.9F * invert * RAD;
        head.xRot += pitch * 0.9F * invert * RAD;
    }
}
