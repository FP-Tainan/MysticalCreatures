package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelFroststalker do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class FroststalkerModel extends CitadelModel {
    private final ModelPart body, tail1, tail2, neck, head, armleft, armright, legleft, legright;

    public FroststalkerModel(ModelPart root) {
        super(root, "alex_froststalker");
        body = part("body");
        tail1 = part("tail1");
        tail2 = part("tail2");
        neck = part("neck");
        head = part("head");
        armleft = part("armleft");
        armright = part("armright");
        legleft = part("legleft");
        legright = part("legright");
    }


    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("bite");
        keys("speak");
        keys("slash_l");
        keys("slash_r");
        keys("shove");
        float walkSpeed = 0.7F;
        float walkDegree = 0.4F;
        float spikeSpeed = 0.9F;
        float spikeDegree = 0.4F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.4F;
        float turnAngle = ice.alex.roll, bipedProgress = ice.lean(Lean.HOVER);
        float quadProgress = 5.0F - bipedProgress;
        float tackleProgress = ice.lean(Lean.TACKLE), spikeProgress = ice.lean(Lean.ANGRY);
        part("icespikesleft").visible = part("icespikesright").visible = ice.alex.gear;
        part("horn").visible = !ice.baby;
        if (ice.baby) scale(head, 1.5F);
        ModelPart[] tailBoxes = {tail1, tail2};
        chainSwing(tailBoxes, idleSpeed, idleDegree * 0.3F, -2.0, age, 1.0F);
        walk(neck, idleSpeed * 0.4F, idleDegree * 0.2F, false, 1.0F, -0.01F, age, 1.0F);
        walk(head, idleSpeed * 0.4F, idleDegree * 0.2F, true, 1.0F, -0.01F, age, 1.0F);
        chainSwing(tailBoxes, walkSpeed, walkDegree, -3.0, f, f1);
        walk(body, walkSpeed, walkDegree * 0.1F, false, -1.0F, 0.0F, f, f1 * bipedProgress * 0.2F);
        walk(legleft, walkSpeed, walkDegree * 1.85F, false, 3.0F, 0.0F, f, f1);
        walk(legright, walkSpeed, walkDegree * 1.85F, true, 3.0F, 0.0F, f, f1);
        walk(armleft, walkSpeed, walkDegree * 1.85F, true, 2.0F, 0.0F, f, f1 * quadProgress * 0.2F);
        walk(armright, walkSpeed, walkDegree * 1.85F, false, 2.0F, 0.0F, f, f1 * quadProgress * 0.2F);
        bob(body, walkSpeed * 0.5F, walkDegree * 4.0F, true, f, f1 * bipedProgress * 0.2F);
        lean("biped", bipedProgress, 5.0F);
        lean("quad", quadProgress, 5.0F);
        flap(neck, walkSpeed, walkDegree * 0.5F, false, 4.0F, 0.0F, f, f1 * quadProgress * 0.2F);
        flap(head, walkSpeed, walkDegree * 0.5F, true, 4.0F, 0.0F, f, f1 * quadProgress * 0.2F);
        walk(armleft, walkSpeed, walkDegree * 0.5F, true, 3.0F, 0.12F, f, f1 * bipedProgress * 0.2F);
        walk(armright, walkSpeed, walkDegree * 0.5F, true, 3.0F, 0.12F, f, f1 * bipedProgress * 0.2F);
        walk(neck, walkSpeed, walkDegree * 0.5F, false, 2.0F, -0.1F, f, f1 * bipedProgress * 0.2F);
        walk(head, walkSpeed, walkDegree * 0.5F, true, 2.0F, -0.1F, f, f1 * bipedProgress * 0.2F);
        armleft.y -= bipedProgress * 0.5F;
        armright.y -= bipedProgress * 0.5F;
        float yawAmount = turnAngle * RAD * 0.5F * bipedProgress * 0.2F * f1;
        head.yRot -= yawAmount * 0.5F;
        neck.yRot -= yawAmount;
        body.zRot += yawAmount;
        legleft.zRot -= yawAmount;
        legright.y += 1.5F * yawAmount;
        legleft.y -= 1.5F * yawAmount;
        legright.zRot -= yawAmount;
        lean("tackle", tackleProgress, 5.0F);
        chainSwing(tailBoxes, spikeSpeed, spikeDegree, 0.0, age, spikeProgress * 0.2F);
        flap(body, spikeSpeed, spikeDegree, false, 0.0F, 0.0F, age, spikeProgress * 0.2F);
        flap(neck, spikeSpeed, spikeDegree, false, 1.0F, 0.0F, age, spikeProgress * 0.2F);
        flap(head, spikeSpeed, spikeDegree, true, 2.0F, 0.0F, age, spikeProgress * 0.2F);
        swing(body, spikeSpeed, spikeDegree * 0.5F, false, 1.0F, 0.0F, age, spikeProgress * 0.2F);
        flap(legleft, spikeSpeed, spikeDegree, true, 0.0F, 0.0F, age, spikeProgress * 0.2F);
        flap(legright, spikeSpeed, spikeDegree, true, 0.0F, 0.0F, age, spikeProgress * 0.2F);
        faceTarget(yaw, pitch, 1.0F, head, neck);
    }
}
