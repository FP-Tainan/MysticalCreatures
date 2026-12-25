package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelFlutterPotted do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class FlutterPottedModel extends CitadelModel {
    private final ModelPart middle, pot, pot_box, left_foot, right_foot, body, eyes, front_petal, left_petal, right_petal, back_petal;

    public FlutterPottedModel(ModelPart whole) {
        super(whole, "alex_flutter_potted");
        middle = part("root");
        pot = part("pot");
        pot_box = part("pot_box");
        left_foot = part("left_foot");
        right_foot = part("right_foot");
        body = part("body");
        eyes = part("eyes");
        front_petal = part("front_petal");
        left_petal = part("left_petal");
        right_petal = part("right_petal");
        back_petal = part("back_petal");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float idleSpeed = 0.25F;
        float idleDegree = 0.1F;
        float walkSpeed = 1.6F;
        float walkDegree = 1.2F;
        float shootProgress = ice.lean(Lean.SNAP), flyProgress = ice.lean(Lean.FLY), sitProgress = ice.lean(Lean.SIT);
        float groundProgress = (5.0F - flyProgress) * 0.2F;
        float tentacleProgress = (5.0F - f1 * 5.0F) * flyProgress * 0.2F;
        float invertTentacle = ice.lean(Lean.CLUTCH) * flyProgress * 0.2F;
        float flutterPitch = ice.alex.dip * RAD;
        // os olhos seguem quem olha, e a conta disso é do desenhista
        if (ice.alex.other) {
            eyes.x += Mth.sin(age);
            body.yRot += Mth.sin(age) * 0.1F;
            eyes.y = -0.5F;
        } else {
            eyes.y = ice.alex.eyePitch;
            eyes.x += Mth.sqrt(Math.abs(ice.alex.eyeYaw)) * 1.5F * Math.signum(ice.alex.eyeYaw);
        }
        walk(left_foot, walkSpeed, walkDegree, false, 1.0F, -0.1F, f, f1 * groundProgress);
        walk(right_foot, walkSpeed, walkDegree, false, 1.0F, -0.1F, f, f1 * groundProgress);
        walk(middle, walkSpeed, walkDegree * 0.2F, false, 1.0F, 0.1F, f, f1 * groundProgress);
        flap(middle, walkSpeed * 0.5F, walkDegree * 0.2F, false, 2.0F, 0.0F, f, f1 * groundProgress);
        bob(middle, walkSpeed * 0.5F, walkDegree * 6.0F, true, f, f1 * groundProgress);
        walk(front_petal, idleSpeed, idleDegree, true, 1.0F, 0.1F, age, 1.0F);
        walk(back_petal, idleSpeed, idleDegree, true, 1.0F, 0.1F, age, 1.0F);
        flap(right_petal, idleSpeed, idleDegree, false, 1.0F, 0.1F, age, 1.0F);
        flap(left_petal, idleSpeed, idleDegree, true, 1.0F, 0.1F, age, 1.0F);
        flap(body, 0.4F, 0.2F, false, 2.0F, 0.0F, f, f1 * flyProgress * 0.2F);
        flap(pot, 0.4F, 0.2F, true, 2.0F, 0.0F, f, f1 * flyProgress * 0.2F);
        lean("shoot", Math.max(shootProgress, invertTentacle), 5.0F);
        lean("shoot_2", Math.max(invertTentacle - shootProgress, 0.0F), 5.0F);
        lean("fly", flyProgress, 5.0F);
        lean("tentacle", tentacleProgress, 5.0F);
        lean("sit", sitProgress, 5.0F);
        lean("fly_2", Math.max(flyProgress, sitProgress), 5.0F);
        middle.xRot -= flutterPitch * flyProgress * 0.1F;
        body.yRot += Mth.wrapDegrees(shootProgress * 360.0F * 0.2F) * RAD;
        float petalScale = 1.0F + invertTentacle * 0.05F;
        scale(front_petal, 1.0F, petalScale, 1.0F);
        scale(back_petal, 1.0F, petalScale, 1.0F);
        scale(left_petal, 1.0F, petalScale, 1.0F);
        scale(right_petal, 1.0F, petalScale, 1.0F);
        if (ice.baby) {
            body.y += 1.5F;
            pot.y += 0.5F;
            scale(body, 0.5F);
            scale(left_foot, 0.5F);
            scale(right_foot, 0.5F);
        }
    }
}
