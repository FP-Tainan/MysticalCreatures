package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelCrimsonMosquito do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class CrimsonMosquitoModel extends CitadelModel {
    private final ModelPart body, wingL, wingR, legL1, legL2, legL3, legR1, legR2, legR3, tail, antennaL, antennaR, mouth;

    public CrimsonMosquitoModel(ModelPart root) {
        super(root, "alex_crimson_mosquito");
        body = part("body");
        wingL = part("wingL");
        wingR = part("wingR");
        legL1 = part("legL1");
        legL2 = part("legL2");
        legL3 = part("legL3");
        legR1 = part("legR1");
        legR2 = part("legR2");
        legR3 = part("legR3");
        tail = part("tail");
        antennaL = part("antennaL");
        antennaR = part("antennaR");
        mouth = part("mouth");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float flySpeed = 0.5F;
        float flyDegree = 0.5F;
        float flyProgress = ice.lean(Lean.FLY), shootProgress = ice.lean(Lean.SNAP);
        walk(antennaR, flySpeed, flyDegree * 0.15F, false, 0.0F, 0.1F, age, 1.0F);
        walk(antennaL, flySpeed, flyDegree * 0.15F, false, 0.0F, 0.1F, age, 1.0F);
        boolean flappingWings = flyProgress > 0.0F;
        lean("shoot", shootProgress, 5.0F);
        if (ice.riding) {
            lean("pose", 5.0F, 5.0F);
            lean("pose_2", 5.0F, 5.0F);
            scale(mouth, 1.0F, (float)(0.85F + Math.sin(age) * 0.15F), 1.0F);
        } else {
            scale(mouth, 1.0F, 1.0F, 1.0F);
        }
        if (shootProgress > 0.0F) {
            scale(mouth, 1.0F + shootProgress * 0.1F, 1.0F - shootProgress * 0.1F, 1.0F + shootProgress * 0.1F);
        }
        if (flappingWings) {
            flap(wingL, flySpeed * 3.3F, flyDegree, true, 0.0F, 0.2F, age, 1.0F);
            flap(wingR, flySpeed * 3.3F, flyDegree, false, 0.0F, 0.2F, age, 1.0F);
        } else {
            wingR.xRot = 0.5236F;
            wingR.yRot = 1.2217F;
            wingL.xRot = 0.5236F;
            wingL.yRot = -1.2217F;
        }
        if (flyProgress > 0.0F) {
            lean("fly", flyProgress, 5.0F);
            bob(body, flySpeed * 0.5F, flyDegree * 5.0F, false, age, 1.0F);
            flap(legL1, flySpeed, flyDegree * 0.5F, true, 1.0F, 0.1F, age, 1.0F);
            flap(legR1, flySpeed, flyDegree * 0.5F, false, 1.0F, 0.1F, age, 1.0F);
            flap(legL2, flySpeed, flyDegree * 0.5F, true, 2.0F, 0.1F, age, 1.0F);
            flap(legR2, flySpeed, flyDegree * 0.5F, false, 2.0F, 0.1F, age, 1.0F);
            flap(legL3, flySpeed, flyDegree * 0.5F, true, 2.0F, 0.1F, age, 1.0F);
            flap(legR3, flySpeed, flyDegree * 0.5F, false, 2.0F, 0.1F, age, 1.0F);
            walk(tail, flySpeed, flyDegree * 0.15F, false, 0.0F, -0.1F, age, 1.0F);
        }
        // a barriga cresce com o que ele bebeu
        tail.xRot -= ice.alex.store * 0.05F;
        scale(tail, 1.0F + ice.alex.store * 0.1F);
        if (ice.alex.shake.lengthSqr() > 0.0) {
            body.x += (float) ice.alex.shake.x * 16.0F;
            body.z += (float) ice.alex.shake.z * 16.0F;
        }
    }
}
