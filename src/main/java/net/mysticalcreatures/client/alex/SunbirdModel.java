package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelSunbird do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class SunbirdModel extends CitadelModel {
    private final ModelPart body, neck, head, left_wing, left_wing2, right_wing, right_wing2, tail1, left_leg, right_leg;

    public SunbirdModel(ModelPart root) {
        super(root, "alex_sunbird");
        body = part("body");
        neck = part("neck");
        head = part("head");
        left_wing = part("left_wing");
        left_wing2 = part("left_wing2");
        right_wing = part("right_wing");
        right_wing2 = part("right_wing2");
        tail1 = part("tail1");
        left_leg = part("left_leg");
        right_leg = part("right_leg");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float flySpeed = 0.2F;
        float flyDegree = 0.6F;
        flap(right_wing, flySpeed, flyDegree, false, 0.0F, 0.0F, age, 1.0F);
        flap(left_wing, flySpeed, flyDegree, true, 0.0F, 0.0F, age, 1.0F);
        flap(right_wing2, flySpeed, flyDegree, false, -1.2F, 0.0F, age, 1.0F);
        flap(left_wing2, flySpeed, flyDegree, true, -1.2F, 0.0F, age, 1.0F);
        swing(tail1, flySpeed, flyDegree * 0.1F, false, 1.0F, 0.0F, age, 1.0F);
        walk(tail1, flySpeed, flyDegree * 0.2F, false, 1.0F, 0.0F, f, f1);
        walk(left_leg, flySpeed, flyDegree * 0.2F, false, 3.0F, 0.0F, f, f1);
        walk(right_leg, flySpeed, flyDegree * 0.2F, false, 3.0F, 0.0F, f, f1);
        bob(body, flySpeed, flyDegree * 6.0F, false, f, f1);
        faceTarget(yaw, pitch, 1.0F, neck, head);
        body.xRot = ice.alex.dip * RAD;
    }
}
