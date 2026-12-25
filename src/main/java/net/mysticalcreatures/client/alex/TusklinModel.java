package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A pose do ModelTusklin do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class TusklinModel extends CitadelModel {
    private final ModelPart body, leg_left, leg_right, arm_left, arm_right, head, ear_left, ear_right;

    public TusklinModel(ModelPart root) {
        super(root, "alex_tusklin");
        body = part("body");
        leg_left = part("leg_left");
        leg_right = part("leg_right");
        arm_left = part("arm_left");
        arm_right = part("arm_right");
        head = part("head");
        ear_left = part("ear_left");
        ear_right = part("ear_right");
    }


    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("rut");
        keys("gore_l");
        keys("gore_r");
        keys("fling");
        keys("buck");
        float walkSpeed = 1.0F;
        float walkDegree = 0.8F;
        float idleSpeed = 0.125F;
        float idleDegree = 0.5F;
        part("tusk_left").visible = part("tusk_right").visible = !ice.baby;
        if (ice.baby) {
            head.y -= 4.0F;
            head.z += 2.0F;
            scale(head, 1.6F);
            scale(ear_left, 2.2F);
            scale(ear_right, 2.2F);
            for (ModelPart limb : new ModelPart[] {leg_left, leg_right, arm_left, arm_right}) scale(limb, 1.0F, 1.4F, 1.0F);
        }
        walk(head, idleSpeed * 0.4F, idleDegree * 0.2F, true, 1.0F, -0.01F, age, 1.0F);
        flap(ear_right, idleSpeed * 0.7F, idleDegree * 0.2F, false, 0.0F, -0.01F, age, 1.0F);
        flap(ear_left, idleSpeed * 0.7F, idleDegree * 0.2F, true, 0.0F, -0.01F, age, 1.0F);
        walk(leg_left, walkSpeed, walkDegree * 1.85F, false, 0.0F, 0.0F, f, f1);
        walk(leg_right, walkSpeed, walkDegree * 1.85F, true, 0.0F, 0.0F, f, f1);
        walk(arm_left, walkSpeed, walkDegree * 1.85F, true, 0.0F, 0.0F, f, f1);
        walk(arm_right, walkSpeed, walkDegree * 1.85F, false, 0.0F, 0.0F, f, f1);
        bob(body, walkSpeed, walkDegree * 4.0F, true, f, f1);
        bob(head, walkSpeed * 0.6F, walkDegree * 2.0F, true, f, f1);
        bob(ear_right, walkSpeed, walkDegree * -0.75F, true, f, f1);
        bob(ear_left, walkSpeed, walkDegree * -0.75F, true, f, f1);
        if (look.anim == MowzAnim.NONE) faceTarget(yaw, pitch, 1.0F, head);
    }
}
