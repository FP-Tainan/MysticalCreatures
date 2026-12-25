package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A pose do ModelWarpedMosco do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class WarpedMoscoModel extends CitadelModel {
    private final ModelPart body, legfront_left, kneefront_left, legfront_right, kneefront_right, legback_left, kneeback_left, legback_right,
            kneeback_right, chest, wingtop_left, wingtop_right, wingbottom_left, wingbottom_right, shoulder_left, arm_left, hand_left,
            shoulder_right, arm_right, hand_right, head, antenna_left, antenna_right, proboscis;

    public WarpedMoscoModel(ModelPart root) {
        super(root, "alex_warped_mosco");
        body = part("body");
        legfront_left = part("legfront_left");
        kneefront_left = part("kneefront_left");
        legfront_right = part("legfront_right");
        kneefront_right = part("kneefront_right");
        legback_left = part("legback_left");
        kneeback_left = part("kneeback_left");
        legback_right = part("legback_right");
        kneeback_right = part("kneeback_right");
        chest = part("chest");
        wingtop_left = part("wingtop_left");
        wingtop_right = part("wingtop_right");
        wingbottom_left = part("wingbottom_left");
        wingbottom_right = part("wingbottom_right");
        shoulder_left = part("shoulder_left");
        arm_left = part("arm_left");
        hand_left = part("hand_left");
        shoulder_right = part("shoulder_right");
        arm_right = part("arm_right");
        hand_right = part("hand_right");
        head = part("head");
        antenna_left = part("antenna_left");
        antenna_right = part("antenna_right");
        proboscis = part("proboscis");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("punch_r");
        keys("punch_l");
        keys("slam");
        keys("suck");
        keys("spit");
        float flySpeed = 0.5F;
        float flyDegree = 0.5F;
        float walkSpeed = 0.5F;
        float walkDegree = 0.6F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.1F;
        float flyLeftProgress = ice.lean(Lean.LEFT), flyRightProgress = ice.lean(Lean.RIGHT);
        float flyProgress = Math.max(flyLeftProgress, flyRightProgress);
        float walkProgress = (5.0F - flyProgress) * f1;
        walk(antenna_left, idleSpeed, idleDegree, false, 0.0F, -0.1F, age, 1.0F);
        walk(antenna_right, idleSpeed, idleDegree, false, 0.0F, -0.1F, age, 1.0F);
        walk(shoulder_left, idleSpeed, idleDegree, false, 0.0F, -0.1F, age, 1.0F);
        walk(shoulder_right, idleSpeed, idleDegree, false, 0.0F, -0.1F, age, 1.0F);
        flap(shoulder_left, idleSpeed, idleDegree * 0.5F, false, 0.0F, -0.1F, age, 1.0F);
        flap(shoulder_right, idleSpeed, idleDegree * 0.5F, true, 0.0F, -0.1F, age, 1.0F);
        walk(hand_left, idleSpeed, idleDegree, false, 1.0F, -0.1F, age, 1.0F);
        walk(hand_right, idleSpeed, idleDegree, false, 1.0F, -0.1F, age, 1.0F);
        walk(head, idleSpeed, idleDegree * 0.25F, false, -1.0F, 0.05F, age, 1.0F);
        walk(chest, idleSpeed, idleDegree * 0.15F, false, -2.0F, 0.05F, age, 1.0F);
        bob(body, idleSpeed, idleDegree * 5.0F, false, age, 1.0F);
        walk(legfront_right, idleSpeed, idleDegree, false, 1.0F, -0.1F, age, 1.0F);
        walk(kneefront_right, idleSpeed, idleDegree, true, 1.0F, -0.1F, age, 1.0F);
        walk(legfront_left, idleSpeed, idleDegree, false, 1.0F, -0.1F, age, 1.0F);
        walk(kneefront_left, idleSpeed, idleDegree, true, 1.0F, -0.1F, age, 1.0F);
        walk(legback_right, idleSpeed, idleDegree, true, 1.0F, -0.1F, age, 1.0F);
        walk(kneeback_right, idleSpeed, idleDegree, false, 1.0F, -0.1F, age, 1.0F);
        walk(legback_left, idleSpeed, idleDegree, true, 1.0F, -0.1F, age, 1.0F);
        walk(kneeback_left, idleSpeed, idleDegree, false, 1.0F, -0.1F, age, 1.0F);
        lean("walk", walkProgress, 5.0F);
        lean("fly", flyProgress, 5.0F);
        lean("flyLeft", flyLeftProgress, 5.0F);
        lean("flyRight", flyRightProgress, 5.0F);
        if (flyProgress <= 0.0F) {
            walk(kneefront_left, walkSpeed, walkDegree * 0.4F, true, 0.0F, -0.1F, f, f1);
            walk(legfront_left, walkSpeed, walkDegree * 0.8F, false, 2.0F, -0.3F, f, f1);
            walk(kneefront_right, walkSpeed, walkDegree * 0.4F, false, 0.0F, 0.1F, f, f1);
            walk(legfront_right, walkSpeed, walkDegree * 0.8F, true, 2.0F, 0.3F, f, f1);
            walk(kneeback_left, walkSpeed, walkDegree * 0.4F, false, 0.0F, -0.1F, f, f1);
            walk(legback_left, walkSpeed, walkDegree * 0.8F, true, 2.0F, -0.3F, f, f1);
            walk(kneeback_right, walkSpeed, walkDegree * 0.4F, true, 0.0F, 0.1F, f, f1);
            walk(legback_right, walkSpeed, walkDegree * 0.8F, false, 2.0F, 0.3F, f, f1);
            swing(chest, walkSpeed, walkDegree * 0.3F, false, 1.0F, 0.0F, f, f1);
            walk(shoulder_left, walkSpeed, walkDegree * 0.6F, true, 0.0F, 0.0F, f, f1);
            walk(shoulder_right, walkSpeed, walkDegree * 0.6F, false, 0.0F, 0.0F, f, f1);
            walk(arm_left, walkSpeed, walkDegree * 0.6F, true, 0.6F, 0.9F, f, f1);
            walk(arm_right, walkSpeed, walkDegree * 0.6F, false, 0.6F, -0.9F, f, f1);
            walk(hand_left, walkSpeed, walkDegree * 0.6F, true, 0.6F, 0.3F, f, f1);
            walk(hand_right, walkSpeed, walkDegree * 0.6F, false, 0.6F, -0.3F, f, f1);
            swing(legfront_left, walkSpeed, walkDegree * 0.4F, false, 1.0F, 0.0F, f, f1);
            swing(legfront_right, walkSpeed, walkDegree * 0.4F, true, 1.0F, 0.0F, f, f1);
            swing(legback_left, walkSpeed, walkDegree * 0.4F, true, 1.0F, 0.0F, f, f1);
            swing(legback_right, walkSpeed, walkDegree * 0.4F, false, 1.0F, 0.0F, f, f1);
            bob(body, walkSpeed, walkDegree * 5.0F, false, f, f1);
        } else {
            swing(wingbottom_left, flySpeed * 3.3F, flyDegree, true, 0.0F, 0.2F, age, 1.0F);
            swing(wingbottom_right, flySpeed * 3.3F, flyDegree, false, 0.0F, 0.2F, age, 1.0F);
            swing(wingtop_left, flySpeed * 3.3F, flyDegree * 1.3F, true, 1.0F, 0.5F, age, 1.0F);
            swing(wingtop_right, flySpeed * 3.3F, flyDegree * 1.3F, false, 1.0F, 0.5F, age, 1.0F);
            bob(body, flySpeed, flyDegree * 5.0F, false, age, 1.0F);
        }
        if (look.anim != MowzAnim.WARPED_MOSCO_SUCK) {
            head.yRot += yaw * 0.6F * RAD;
            head.xRot += pitch * 0.9F * RAD;
        }
    }
}
