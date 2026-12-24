package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelCockatrice do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class CockatriceModel extends CitadelModel {
    private final ModelPart lowerBody, upperBody, neck, neck2, head, tail1, tail2, tail3, tail4, leftUpperArm, leftLowerArm, rightThigh, rightLeg,
            rightFoot, leftThigh, RightUpperArm, RightLowerArm, leftLeg, leftFoot;

    public CockatriceModel(ModelPart root) {
        super(root, "ice_cockatrice");
        lowerBody = part("lowerBody");
        upperBody = part("upperBody");
        neck = part("neck");
        neck2 = part("neck2");
        head = part("head");
        tail1 = part("tail1");
        tail2 = part("tail2");
        tail3 = part("tail3");
        tail4 = part("tail4");
        leftUpperArm = part("leftUpperArm");
        leftLowerArm = part("leftLowerArm");
        rightThigh = part("rightThigh");
        rightLeg = part("rightLeg");
        rightFoot = part("rightFoot");
        leftThigh = part("leftThigh");
        RightUpperArm = part("RightUpperArm");
        RightLowerArm = part("RightLowerArm");
        leftLeg = part("leftLeg");
        leftFoot = part("leftFoot");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("eat");
        keys("jumpat");
        keys("wattleshake");
        keys("bite");
        keys("speak");
        float speed_walk = 0.6F;
        float speed_idle = 0.05F;
        float degree_walk = 0.5F;
        float degree_idle = 0.5F;
        ModelPart[] NECK = {neck, neck2, head};
        ModelPart[] TAIL = {tail1, tail2, tail3, tail4};
        chainWave(NECK, speed_idle, degree_idle * 0.1F, 4.0, age, 1.0F);
        chainSwing(TAIL, speed_idle, degree_idle * 0.5F, 0.0, age, 1.0F);
        walk(lowerBody, speed_idle, degree_idle * 0.1F, false, 0.0F, 0.1F, age, 1.0F);
        walk(upperBody, speed_idle, degree_idle * 0.05F, true, 1.0F, 0.0F, age, 1.0F);
        walk(leftUpperArm, speed_idle, degree_idle * 0.2F, false, 1.0F, 0.1F, age, 1.0F);
        walk(RightUpperArm, speed_idle, degree_idle * 0.2F, false, 1.0F, 0.1F, age, 1.0F);
        walk(leftLowerArm, speed_idle, degree_idle * 0.2F, false, 1.0F, 0.1F, age, 1.0F);
        walk(RightLowerArm, speed_idle, degree_idle * 0.2F, false, 1.0F, 0.1F, age, 1.0F);
        flap(leftUpperArm, speed_idle, degree_idle * 0.2F, true, 2.0F, -0.3F, age, 1.0F);
        flap(RightUpperArm, speed_idle, degree_idle * 0.2F, false, 2.0F, -0.3F, age, 1.0F);
        faceTarget(yaw, pitch, 2.0F, head);
        faceTarget(yaw, pitch, 2.0F, neck);
        chainWave(NECK, speed_walk, degree_walk * 0.5F, 4.0, f, f1);
        walk(lowerBody, speed_walk, degree_walk * 0.1F, false, 0.0F, 0.0F, f, f1);
        walk(upperBody, speed_walk, degree_walk * 0.05F, true, 1.0F, 0.0F, f, f1);
        walk(leftThigh, speed_walk, degree_walk, true, 1.0F, 0.1F, f, f1);
        walk(rightThigh, speed_walk, degree_walk, false, 1.0F, 0.1F, f, f1);
        walk(leftLeg, speed_walk, degree_walk, true, 1.0F, 0.1F, f, f1);
        walk(rightLeg, speed_walk, degree_walk, false, 1.0F, 0.1F, f, f1);
        walk(leftFoot, speed_walk, degree_walk * -1.75F, true, 1.0F, -0.1F, f, f1);
        walk(rightFoot, speed_walk, degree_walk * -1.75F, false, 1.0F, -0.1F, f, f1);
        lean("stare", ice.lean(Lean.STARE), 20.0F);
        lean("sit", ice.lean(Lean.SIT), 20.0F);
    }
}
