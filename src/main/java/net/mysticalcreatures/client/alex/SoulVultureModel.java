package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelSoulVulture do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class SoulVultureModel extends CitadelModel {
    private final ModelPart body, leftWing, rightWing, heart, leftLeg, rightLeg, neck, head;

    public SoulVultureModel(ModelPart root) {
        super(root, "alex_soul_vulture");
        body = part("body");
        leftWing = part("leftWing");
        rightWing = part("rightWing");
        heart = part("heart");
        leftLeg = part("leftLeg");
        rightLeg = part("rightLeg");
        neck = part("neck");
        head = part("head");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float idleSpeed = 0.1F;
        float idleDegree = 0.1F;
        float flapSpeed = 0.4F;
        float flapDegree = 0.2F;
        float walkSpeed = 0.7F;
        float walkDegree = 0.4F;
        float flyProgress = ice.lean(Lean.FLY), tackleProgress = ice.lean(Lean.TACKLE);
        lean("fly", flyProgress, 5.0F);
        lean("tackle", tackleProgress, 5.0F);
        if (flyProgress > 0.0F) {
            walk(rightLeg, walkSpeed, walkDegree * 0.4F, false, 0.0F, 0.0F, f, f1);
            walk(leftLeg, walkSpeed, walkDegree * 0.4F, true, 0.0F, 0.0F, f, f1);
            bob(body, flapSpeed * 0.5F, flapDegree * 8.0F, true, age, 1.0F);
            walk(neck, flapSpeed, flapDegree * 0.5F, false, 0.0F, 0.0F, age, 1.0F);
            walk(head, flapSpeed, flapDegree * 1.0F, true, 0.0F, -0.1F, age, 1.0F);
            flap(rightWing, flapSpeed, flapDegree * 5.0F, true, 0.0F, 0.0F, age, 1.0F);
            flap(leftWing, flapSpeed, flapDegree * 5.0F, false, 0.0F, 0.0F, age, 1.0F);
        } else {
            walk(body, walkSpeed, walkDegree * 0.5F, false, 2.0F, 0.0F, f, f1);
            walk(neck, walkSpeed, walkDegree * 0.4F, true, 1.0F, 0.0F, f, f1);
            swing(rightWing, walkSpeed, walkDegree * 0.4F, true, 1.0F, 0.2F, f, f1);
            swing(leftWing, walkSpeed, walkDegree * 0.4F, false, 1.0F, 0.2F, f, f1);
            walk(rightLeg, walkSpeed, walkDegree * 1.85F, false, 0.0F, 0.0F, f, f1);
            walk(leftLeg, walkSpeed, walkDegree * 1.85F, true, 0.0F, 0.0F, f, f1);
        }
        walk(heart, idleSpeed, idleDegree, false, 2.0F, 0.0F, age, 1.0F);
        bob(heart, idleSpeed, idleDegree * 4.0F, false, age, 1.0F);
        walk(neck, idleSpeed, idleDegree, false, 0.0F, 0.0F, age, 1.0F);
        walk(head, idleSpeed, idleDegree, false, -1.0F, 0.2F, age, 1.0F);
        faceTarget(yaw, pitch, 2.0F, neck, head);
        scale(heart, 1.0F + Math.min(1.0F, ice.alex.store * 0.5F));
    }
}
