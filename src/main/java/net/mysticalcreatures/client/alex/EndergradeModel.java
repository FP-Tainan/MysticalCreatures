package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelEndergrade do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class EndergradeModel extends CitadelModel {
    private final ModelPart bodymain, legbackL, legbackR, legmidL, legmidR, bodyfront, mouth, legfrontL, legfrontR, tail;

    public EndergradeModel(ModelPart root) {
        super(root, "alex_endergrade");
        bodymain = part("bodymain");
        legbackL = part("legbackL");
        legbackR = part("legbackR");
        legmidL = part("legmidL");
        legmidR = part("legmidR");
        bodyfront = part("bodyfront");
        mouth = part("mouth");
        legfrontL = part("legfrontL");
        legfrontR = part("legfrontR");
        tail = part("tail");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        if (ice.baby) {
            scale(part("head"), 1.75F);
        }
        ModelPart[] bodyParts = {bodyfront, bodymain, tail};
        ModelPart[] legPartsRight = {legfrontR, legmidR, legbackR};
        ModelPart[] legPartsLeft = {legfrontL, legmidL, legbackL};
        float walkSpeed = 1.7F;
        float walkDegree = 0.7F;
        float biteProgress = ice.lean(Lean.SNAP);
        scale(mouth, 1.0F, 1.0F, 1.0F + biteProgress * 0.4F);
        bodymain.xRot += ice.alex.dip * RAD;
        mouth.z = -3.0F - biteProgress * 0.2F;
        chainWave(bodyParts, walkSpeed, walkDegree * 0.3F, -1.0, f, f1);
        chainWave(legPartsRight, walkSpeed, walkDegree, -1.0, f, f1);
        chainWave(legPartsLeft, walkSpeed, walkDegree, -1.0, f, f1);
        chainFlap(legPartsRight, walkSpeed, walkDegree, 3.0, f, f1);
        chainFlap(legPartsLeft, walkSpeed, -walkDegree, 3.0, f, f1);
        swing(tail, walkSpeed, walkDegree * 0.5F, false, 0.0F, 0.0F, f, f1);
    }
}
