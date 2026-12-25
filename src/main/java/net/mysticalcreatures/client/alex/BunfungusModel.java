package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelBunfungus do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class BunfungusModel extends CitadelModel {
    private final ModelPart body, tail, head, left_ear, right_ear, snout_r1, left_arm, right_arm, left_leg, left_foot, right_leg, right_foot;

    public BunfungusModel(ModelPart root) {
        super(root, "alex_bunfungus");
        body = part("body");
        tail = part("tail");
        head = part("head");
        left_ear = part("left_ear");
        right_ear = part("right_ear");
        snout_r1 = part("snout_r1");
        left_arm = part("left_arm");
        right_arm = part("right_arm");
        left_leg = part("left_leg");
        left_foot = part("left_foot");
        right_leg = part("right_leg");
        right_foot = part("right_foot");
    }


    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("eat");
        keys("belly");
        keys("slam");
        float idleSpeed = 0.1F;
        float idleDegree = 0.1F;
        float walkSpeed = 0.7F;
        float walkDegree = 2.0F;
        float sleepProgress = ice.lean(Lean.SLEEP), fallProgress = ice.lean(Lean.FALL), interestedProgress = ice.lean(Lean.BEG);
        float jumpProgress = Math.max(0.0F, ice.lean(Lean.JUMP) - fallProgress);
        float walkMod = 1.0F - Math.max(jumpProgress, fallProgress) * 0.2F;
        float limbSwingMod = Math.min(f1, 0.38F) * walkMod;
        lean("sleep", sleepProgress, 5.0F);
        lean("limbSwingMod", limbSwingMod, 0.38F);
        lean("jump", jumpProgress, 5.0F);
        lean("fall", fallProgress, 5.0F);
        lean("interested", interestedProgress, 5.0F);
        if (sleepProgress == 0.0F) {
            faceTarget(yaw, pitch, 1.3F, head);
        }
        flap(left_ear, idleSpeed, idleDegree, false, 1.0F, 0.2F, age, 1.0F);
        flap(right_ear, idleSpeed, idleDegree, true, 1.0F, 0.2F, age, 1.0F);
        swing(left_ear, idleSpeed, idleDegree, false, 2.0F, 0.2F, age, 1.0F);
        swing(right_ear, idleSpeed, idleDegree, true, 2.0F, 0.2F, age, 1.0F);
        walk(tail, idleSpeed, idleDegree, false, 2.0F, 0.2F, age, 1.0F);
        walk(right_arm, idleSpeed, idleDegree, false, -2.0F, -0.1F, age, 1.0F);
        walk(left_arm, idleSpeed, idleDegree, false, -2.0F, -0.1F, age, 1.0F);
        flap(snout_r1, idleSpeed * 8.0F, idleDegree, false, -2.0F, 0.0F, age, 1.0F);
        flap(body, walkSpeed, walkDegree * 0.5F, false, 0.0F, 0.0F, f, limbSwingMod);
        swing(body, walkSpeed, walkDegree * 0.5F, false, 1.0F, 0.0F, f, limbSwingMod);
        swing(right_foot, walkSpeed, walkDegree * 0.5F, false, -2.5F, 0.0F, f, limbSwingMod);
        swing(left_foot, walkSpeed, walkDegree * 0.5F, false, -2.5F, 0.0F, f, limbSwingMod);
        left_foot.xRot -= (left_leg.xRot + body.xRot);
        left_foot.zRot -= body.zRot;
        right_foot.xRot -= (right_leg.xRot + body.xRot);
        right_foot.zRot -= body.zRot;
        left_leg.y += 2.0F * walkDegree * limbSwingMod * (Mth.sin(f * walkSpeed + 2.5F) - 1.0F);
        right_leg.y += 2.0F * walkDegree * limbSwingMod * (Mth.sin(2.5F - f * walkSpeed) - 1.0F);
        flap(head, walkSpeed, walkDegree * 0.5F, true, 0.0F, 0.0F, f, limbSwingMod);
        swing(head, walkSpeed, walkDegree * 0.5F, true, 1.0F, 0.0F, f, limbSwingMod);
        flap(tail, walkSpeed, walkDegree * 0.5F, true, 0.0F, 0.0F, f, limbSwingMod);
        swing(tail, walkSpeed, walkDegree * 0.5F, false, 2.0F, 0.0F, f, limbSwingMod);
    }
}
