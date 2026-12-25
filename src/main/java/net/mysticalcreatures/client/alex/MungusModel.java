package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelMungus do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MungusModel extends CitadelModel {
    private final ModelPart body, hair, eye, leg_left, leg_right, nose, sack;

    public MungusModel(ModelPart root) {
        super(root, "alex_mungus");
        body = part("body");
        hair = part("hair");
        eye = part("eye");
        leg_left = part("leg_left");
        leg_right = part("leg_right");
        nose = part("nose");
        sack = part("sack");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        if (ice.baby) {
            scale(part("eye"), 1.5F);
            scale(part("nose"), 1.5F);
            scale(part("leg_left"), 1.3F);
            scale(part("leg_right"), 1.3F);
        }
        float walkSpeed = 0.7F;
        float walkDegree = 0.6F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.1F;
        float swell = Math.min(ice.lean(Lean.SWELL), 10.0F);
        float glowyBob = swell * 0.22F + 0.95F + (Mth.cos(age * (0.1F + swell * 0.2F)) + 1.0F) * (0.05F + swell * 0.02F);
        // o olho corre para o lado de quem olha, ou do cogumelo do raio
        eye.y = ice.alex.eyePitch > 0.0F ? -11.0F : -10.0F;
        eye.x += Mth.sqrt(Math.abs(ice.alex.eyeYaw)) * 2.0F * Math.signum(ice.alex.eyeYaw);
        walk(hair, idleSpeed, idleDegree, false, 1.0F, -0.1F, age, 1.0F);
        flap(nose, idleSpeed, idleDegree, false, 0.0F, 0.0F, age, 1.0F);
        scale(sack, glowyBob, glowyBob, glowyBob + swell * 0.2F);
        sack.z += swell * 0.02F;
        lean("limbSwingAmount", f1, 1.0F);
        walk(leg_right, walkSpeed, walkDegree * 1.1F, true, 1.0F, 0.0F, f, f1);
        bob(leg_right, walkSpeed, walkDegree, false, f, f1);
        walk(leg_left, walkSpeed, walkDegree * 1.1F, false, 1.0F, 0.0F, f, f1);
        bob(leg_left, walkSpeed, walkDegree, false, f, f1);
        flap(body, walkSpeed, walkDegree * 0.4F, false, 0.5F, 0.0F, f, f1);
        flap(nose, walkSpeed, walkDegree * 0.2F, false, 1.0F, 0.0F, f, f1);
        bob(body, walkSpeed, walkDegree * 3.0F, true, f, f1);
    }
}
