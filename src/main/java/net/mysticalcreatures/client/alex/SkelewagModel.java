package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelSkelewag do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class SkelewagModel extends CitadelModel {
    private final ModelPart body, head, flag, left_fin, right_fin, tail, tail_fin;

    public SkelewagModel(ModelPart root) {
        super(root, "alex_skelewag");
        body = part("body");
        head = part("head");
        flag = part("flag");
        left_fin = part("left_fin");
        right_fin = part("right_fin");
        tail = part("tail");
        tail_fin = part("tail_fin");
    }


    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("stab");
        keys("slash");
        float idleSpeed = 0.2F;
        float idleDegree = 0.3F;
        float swimSpeed = 0.55F;
        float swimDegree = 0.5F;
        float landProgress = ice.lean(Lean.LAND), fallApartProgress = Math.min(1.0F, state.deathTime / 20.0F);
        lean("land", landProgress, 5.0F);
        lean("fallApart", fallApartProgress, 1.0F);
        ModelPart[] tailBoxes = {body, tail, tail_fin};
        chainSwing(tailBoxes, idleSpeed, idleDegree * 0.1F, 3.0, age, 1.0F);
        bob(body, idleSpeed, idleDegree, false, age, 1.0F);
        bob(left_fin, idleSpeed, idleDegree, false, age, 1.0F);
        bob(right_fin, idleSpeed, idleDegree, false, age, 1.0F);
        swing(flag, idleSpeed, idleDegree * 0.2F, false, 3.0F, 0.05F, age, 1.0F);
        chainSwing(tailBoxes, swimSpeed, swimDegree, -2.0, f, f1);
        swing(head, swimSpeed, swimDegree, true, -0.5F, 0.0F, f, f1);
        flap(left_fin, swimSpeed, swimDegree, true, -1.0F, 0.0F, f, f1);
        flap(right_fin, swimSpeed, swimDegree, false, -1.0F, 0.0F, f, f1);
        bob(left_fin, swimSpeed, -1.5F * swimDegree, false, f, f1);
        bob(right_fin, swimSpeed, -1.5F * swimDegree, false, f, f1);
        swing(flag, swimSpeed, swimDegree * 0.6F, false, 2.0F, 0.3F, f, f1);
        body.xRot += pitch * RAD;
        head.xRot -= pitch * 0.5F * RAD;
    }
}
