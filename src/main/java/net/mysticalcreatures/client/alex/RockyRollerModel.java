package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelRockyRoller do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class RockyRollerModel extends CitadelModel {
    private final ModelPart body, tail, head, left_arm, right_arm, left_leg, right_leg;

    public RockyRollerModel(ModelPart root) {
        super(root, "alex_rocky_roller");
        body = part("body");
        tail = part("tail");
        head = part("head");
        left_arm = part("left_arm");
        right_arm = part("right_arm");
        left_leg = part("left_leg");
        right_leg = part("right_leg");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float rollProgress = ice.lean(Lean.HIDE);
        float walkProgress = 5.0F - rollProgress;
        float walkSpeed = 1.2F;
        float walkDegree = 0.8F;
        float idleSpeed = 0.15F;
        float idleDegree = 0.3F;
        float rollDegree = 0.2F;
        float timeRolling = ice.alex.roll;
        lean("roll", rollProgress, 5.0F);
        lean("walk", walkProgress * f1, 5.0F);
        if (ice.alex.gear) {
            body.xRot = timeRolling * 0.2F * rollProgress * rollDegree;
            bob(body, rollDegree, 10.0F, true, timeRolling, 0.2F * rollProgress);
        } else {
            // desenrola pelo lado mais curto
            body.xRot = rollProgress * 0.2F * Mth.wrapDegrees(timeRolling * 0.2F * Mth.RAD_TO_DEG) * RAD;
        }
        swing(tail, idleSpeed, idleDegree, false, 1.0F, 0.0F, age, 1.0F);
        bob(head, idleSpeed * 0.5F, idleDegree * 1.5F, false, age, 1.0F);
        bob(left_arm, idleSpeed * 0.25F, idleDegree * 2.0F, true, age, 1.0F);
        bob(right_arm, idleSpeed * 0.25F, idleDegree * 2.0F, true, age, 1.0F);
        walk(right_arm, idleSpeed, idleDegree, true, 1.0F, 0.1F, age, 1.0F);
        walk(left_arm, idleSpeed, idleDegree, false, 1.0F, -0.1F, age, 1.0F);
        walk(right_leg, walkSpeed, walkDegree * 1.25F, false, 0.0F, 0.2F, f, f1);
        walk(left_leg, walkSpeed, walkDegree * 1.25F, true, 0.0F, 0.2F, f, f1);
        bob(right_leg, walkSpeed, walkDegree * 3.0F, false, f, f1);
        bob(left_leg, -walkSpeed, walkDegree * 3.0F, false, f, f1);
        bob(body, walkSpeed * 0.8F, walkDegree, true, f, f1 * walkProgress * 0.2F);
        walk(tail, walkSpeed, walkDegree * 0.35F, false, 3.0F, 0.0F, f, f1);
        head.yRot += yaw * RAD;
        head.xRot += pitch * RAD * 0.5F;
    }
}
