package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelCosmicCod do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class CosmicCodModel extends CitadelModel {
    private final ModelPart middle, body, left_fin, right_fin, tail, tail_tip;

    public CosmicCodModel(ModelPart whole) {
        super(whole, "alex_cosmic_cod");
        middle = part("root");
        body = part("body");
        left_fin = part("left_fin");
        right_fin = part("right_fin");
        tail = part("tail");
        tail_tip = part("tail_tip");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float idleSpeed = 0.14F;
        float idleDegree = 0.25F;
        float swimSpeed = 0.8F;
        float swimDegree = 0.5F;
        swing(tail, idleSpeed, idleDegree, true, 1.0F, 0.0F, age, 1.0F);
        flap(left_fin, idleSpeed, idleDegree, true, 3.0F, 0.0F, age, 1.0F);
        flap(right_fin, idleSpeed, idleDegree, false, 3.0F, 0.0F, age, 1.0F);
        bob(body, idleSpeed, idleDegree * 4.0F, false, age, 1.0F);
        swing(tail, swimSpeed, swimDegree, true, 2.0F, 0.0F, f, f1);
        swing(tail_tip, swimSpeed, swimDegree * 0.5F, true, 2.5F, 0.0F, f, f1);
        flap(left_fin, swimSpeed, swimDegree, true, 1.0F, 0.3F, f, f1);
        flap(right_fin, swimSpeed, swimDegree, false, 1.0F, 0.3F, f, f1);
        middle.xRot += pitch * RAD;
    }
}
