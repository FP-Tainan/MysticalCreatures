package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelStraddler do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class StraddlerModel extends CitadelModel {
    private final ModelPart body, hair, hair_left, hair_right, leg_left, leg_right;

    public StraddlerModel(ModelPart root) {
        super(root, "alex_straddler");
        body = part("body");
        hair = part("hair");
        hair_left = part("hair_left");
        hair_right = part("hair_right");
        leg_left = part("leg_left");
        leg_right = part("leg_right");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("launch");
        float walkSpeed = 0.5F;
        float walkDegree = 0.6F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.1F;
        walk(hair_left, idleSpeed, idleDegree, false, 0.0F, -0.1F, age, 1.0F);
        swing(hair_left, idleSpeed, idleDegree, false, 1.0F, 0.0F, age, 1.0F);
        walk(hair_right, idleSpeed, idleDegree, false, 0.0F, -0.1F, age, 1.0F);
        swing(hair_right, idleSpeed, idleDegree, true, 1.0F, 0.0F, age, 1.0F);
        walk(hair, idleSpeed, idleDegree, false, 3.0F, 0.0F, age, 1.0F);
        walk(leg_right, walkSpeed, walkDegree * 1.5F, false, 0.0F, 0.0F, f, f1);
        walk(leg_left, walkSpeed, walkDegree * 1.5F, true, 0.0F, 0.0F, f, f1);
        swing(body, walkSpeed, walkDegree * 0.3F, false, 0.0F, 0.0F, f, f1);
        flap(body, walkSpeed, walkDegree * 0.3F, false, -2.0F, 0.0F, f, f1);
        walk(body, walkSpeed, walkDegree * 0.3F, false, -1.0F, 0.0F, f, f1);
        swing(hair_left, walkSpeed, walkDegree * 0.8F, false, -1.0F, 0.0F, f, f1);
        swing(hair_right, walkSpeed, walkDegree * 0.8F, false, -1.0F, 0.0F, f, f1);
        if (!ice.alex.loaded) {
            body.xRot += pitch * 0.5F * RAD;
            leg_right.xRot -= pitch * 0.5F * RAD;
            leg_left.xRot -= pitch * 0.5F * RAD;
        }
    }
}
