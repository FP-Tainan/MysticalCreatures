package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelStradpole do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class StradpoleModel extends CitadelModel {
    private final ModelPart body, hair_left, hair_right, tail;

    public StradpoleModel(ModelPart root) {
        super(root, "alex_stradpole");
        body = part("body");
        hair_left = part("hair_left");
        hair_right = part("hair_right");
        tail = part("tail");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float walkSpeed = 1.0F;
        float walkDegree = 0.4F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.25F;
        flap(hair_right, idleSpeed, idleDegree, true, 1.0F, 0.0F, age, 1.0F);
        flap(hair_left, idleSpeed, idleDegree, false, 1.0F, 0.0F, age, 1.0F);
        flap(body, walkSpeed, walkDegree * 0.2F, true, 0.0F, 0.0F, f, f1);
        swing(body, walkSpeed, walkDegree * 0.4F, true, 2.0F, 0.0F, f, f1);
        swing(tail, walkSpeed * 1.4F, walkDegree * 2.0F, false, 2.0F, 0.0F, f, f1);
        faceTarget(yaw, pitch, 1.2F, body);
    }
}
