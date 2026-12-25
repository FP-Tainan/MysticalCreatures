package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelSeaBear do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class SeaBearModel extends CitadelModel {
    private final ModelPart body, head, tail, left_arm, right_arm, left_leg, right_leg;

    public SeaBearModel(ModelPart root) {
        super(root, "alex_sea_bear");
        body = part("body");
        head = part("head");
        tail = part("tail");
        left_arm = part("left_arm");
        right_arm = part("right_arm");
        left_leg = part("left_leg");
        right_leg = part("right_leg");
    }


    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("point");
        keys("attack");
        float idleSpeed = 0.14F;
        float idleDegree = 0.25F;
        float swimSpeed = 0.8F;
        float swimDegree = 0.75F;
        float landProgress = ice.lean(Lean.LAND);
        lean("land", landProgress, 5.0F);
        flap(left_arm, idleSpeed, idleDegree, true, 1.0F, 0.1F, age, 1.0F);
        flap(right_arm, idleSpeed, idleDegree, false, 1.0F, 0.1F, age, 1.0F);
        flap(left_leg, idleSpeed, idleDegree, true, 3.0F, 0.1F, age, 1.0F);
        flap(right_leg, idleSpeed, idleDegree, false, 3.0F, 0.1F, age, 1.0F);
        swing(tail, idleSpeed, idleDegree, true, 5.0F, 0.0F, age, 1.0F);
        bob(body, idleSpeed, idleDegree * 2.0F, false, age, 1.0F);
        walk(body, swimSpeed, swimDegree * 0.1F, false, -3.0F, 0.0F, f, f1);
        swing(body, swimSpeed, swimDegree * 0.2F, false, 2.0F, 0.0F, f, f1);
        swing(head, swimSpeed, swimDegree * 0.2F, true, 2.0F, 0.0F, f, f1);
        walk(left_arm, swimSpeed, swimDegree * 0.3F, false, -3.0F, 0.1F, f, f1);
        walk(right_arm, swimSpeed, swimDegree * 0.3F, false, -3.0F, 0.1F, f, f1);
        flap(left_arm, swimSpeed, swimDegree, true, 0.0F, 0.4F, f, f1);
        flap(right_arm, swimSpeed, swimDegree, false, 0.0F, 0.4F, f, f1);
        flap(left_leg, swimSpeed, swimDegree, true, 2.0F, 0.2F, f, f1);
        flap(right_leg, swimSpeed, swimDegree, false, 2.0F, 0.2F, f, f1);
        swing(tail, swimSpeed, swimDegree * 1.2F, true, 4.0F, 0.0F, f, f1);
        faceTarget(yaw, pitch, 1.0F, head);
    }
}
