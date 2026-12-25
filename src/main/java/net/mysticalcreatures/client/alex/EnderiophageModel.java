package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelEnderiophage do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class EnderiophageModel extends CitadelModel {
    private final ModelPart body, mouth, sheath, sheath_box, collar, capsid, capsid_box, eye, tailmid_left, tailmid_right, tailback_left,
            tailback_right, tailfront_left, tailfront_right;

    public EnderiophageModel(ModelPart root) {
        super(root, "alex_enderiophage");
        body = part("body");
        mouth = part("mouth");
        sheath = part("sheath");
        sheath_box = part("sheath_box");
        collar = part("collar");
        capsid = part("capsid");
        capsid_box = part("capsid_box");
        eye = part("eye");
        tailmid_left = part("tailmid_left");
        tailmid_right = part("tailmid_right");
        tailback_left = part("tailback_left");
        tailback_right = part("tailback_right");
        tailfront_left = part("tailfront_left");
        tailfront_right = part("tailfront_right");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float idleSpeed = 0.25F;
        float idleDegree = 0.1F;
        float walkSpeed = 2.0F;
        float walkDegree = 0.6F;
        float flyProgress = ice.lean(Lean.FLY), phagePitch = pitch * RAD;
        float tentacleProgress = (5.0F - f1 * 10.0F) * flyProgress * 0.2F;
        bob(eye, idleSpeed, idleDegree * -8.0F, false, age, 1.0F);
        flap(tailback_left, idleSpeed, idleDegree, true, -2.0F, 0.5F, age, 1.0F);
        flap(tailback_right, idleSpeed, idleDegree, false, -2.0F, 0.5F, age, 1.0F);
        walk(tailback_left, idleSpeed, idleDegree, false, -2.0F, 0.25F, age, 1.0F);
        walk(tailback_right, idleSpeed, idleDegree, false, -2.0F, 0.25F, age, 1.0F);
        flap(tailmid_left, idleSpeed, idleDegree, true, -2.0F, 0.5F, age, 1.0F);
        flap(tailmid_right, idleSpeed, idleDegree, false, -2.0F, 0.5F, age, 1.0F);
        flap(tailfront_left, idleSpeed, idleDegree, true, -2.0F, 0.5F, age, 1.0F);
        flap(tailfront_right, idleSpeed, idleDegree, false, -2.0F, 0.5F, age, 1.0F);
        walk(tailfront_left, idleSpeed, idleDegree, true, -2.0F, 0.25F, age, 1.0F);
        walk(tailfront_right, idleSpeed, idleDegree, true, -2.0F, 0.25F, age, 1.0F);
        bob(body, idleSpeed, idleDegree * 8.0F, false, age, 1.0F);
        body.y += 8.0F;
        if (flyProgress != 5.0F) {
            f1 *= 1.0F - flyProgress * 0.2F;
            walk(sheath, walkSpeed, walkDegree * 0.2F, true, 1.0F, 0.05F, f, f1);
            swing(tailfront_right, walkSpeed, walkDegree * -1.2F, false, 0.0F, -0.3F, f, f1);
            swing(tailfront_left, walkSpeed, walkDegree * -1.2F, false, 0.0F, 0.3F, f, f1);
            flap(tailfront_right, walkSpeed, walkDegree * -1.6F, false, 0.0F, -0.2F, f, f1);
            flap(tailfront_left, walkSpeed, walkDegree * -1.6F, false, 0.0F, 0.2F, f, f1);
            walk(tailfront_right, walkSpeed, walkDegree * -1.6F, true, 0.0F, 0.3F, f, f1);
            walk(tailfront_left, walkSpeed, walkDegree * -1.6F, false, 0.0F, -0.3F, f, f1);
            swing(tailmid_right, walkSpeed, walkDegree * -1.2F, false, -2.5F, 0.2F, f, f1);
            swing(tailmid_left, walkSpeed, walkDegree * -1.2F, false, -2.5F, -0.2F, f, f1);
            flap(tailmid_right, walkSpeed, walkDegree * -1.6F, false, -2.5F, 0.5F, f, f1);
            flap(tailmid_left, walkSpeed, walkDegree * -1.6F, false, -2.5F, -0.5F, f, f1);
            walk(tailmid_right, walkSpeed, walkDegree * -1.6F, true, -2.5F, 0.3F, f, f1);
            walk(tailmid_left, walkSpeed, walkDegree * -1.6F, false, -2.5F, -0.3F, f, f1);
            swing(tailback_right, walkSpeed, walkDegree * -1.2F, false, -5.0F, -0.2F, f, f1);
            swing(tailback_left, walkSpeed, walkDegree * -1.2F, false, -5.0F, 0.2F, f, f1);
            flap(tailback_right, walkSpeed, walkDegree * -1.6F, false, -5.0F, 0.5F, f, f1);
            flap(tailback_left, walkSpeed, walkDegree * -1.6F, false, -5.0F, -0.5F, f, f1);
            walk(tailback_right, walkSpeed, walkDegree * -1.6F, true, -5.0F, 0.3F, f, f1);
            walk(tailback_left, walkSpeed, walkDegree * -1.6F, false, -5.0F, -0.3F, f, f1);
            bob(body, walkSpeed * 1.5F, walkDegree * 6.0F, false, f, f1);
            lean("limbSwingAmount", f1, 1.0F);
        }
        eye.visible = !ice.blink;
        if (ice.riding) {
            body.xRot += (float) (Math.PI / 2);
            scale(sheath_box, 1.0F, (float)(0.85F + Math.sin(age) * 0.15F), 1.0F);
            collar.y -= (float)(Math.sin(age) * 0.15F - 0.15F) * 12.0F;
            float puff = 0.85F + Mth.sin(age + 2.0F) * 0.15F;
            scale(capsid_box, puff, 1.0F + Mth.sin(age) * 0.15F, puff);
            mouth.y += (Math.sin(age) + 1.0) * 2.0;
            tentacleProgress = -2.0F;
        } else {
            scale(sheath_box, 1.0F, 1.0F, 1.0F);
            scale(capsid_box, 1.0F, 1.0F, 1.0F);
            body.xRot -= phagePitch * flyProgress * 0.2F;
        }
        lean("tentacle", tentacleProgress, 5.0F);
        eye.yRot += ice.alex.eyeYaw;
        eye.xRot += ice.alex.eyePitch + phagePitch * flyProgress * 0.2F;
    }
}
