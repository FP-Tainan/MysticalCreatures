package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.alex.AlexLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.minecraft.world.phys.Vec3;

/** A pose do ModelFarseer do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class FarseerModel extends CitadelModel {
    private final ModelPart middle, bodyCube1, head, leftUpperMask, rightUpperMask, leftLowerMask, rightLowerMask, bodyCube2, leftArm, leftArm2,
            rightArm, rightArm2;

    public FarseerModel(ModelPart whole) {
        this(whole, "alex_farseer");
    }

    /** O mesmo corpo com outra pele: a do olho aceso e a das feridas, um nada maiores. */
    FarseerModel(ModelPart whole, String name) {
        super(whole, name);
        middle = part("root");
        bodyCube1 = part("bodyCube1");
        head = part("head");
        leftUpperMask = part("leftUpperMask");
        rightUpperMask = part("rightUpperMask");
        leftLowerMask = part("leftLowerMask");
        rightLowerMask = part("rightLowerMask");
        bodyCube2 = part("bodyCube2");
        leftArm = part("leftArm");
        leftArm2 = part("leftArm2");
        rightArm = part("rightArm");
        rightArm2 = part("rightArm2");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("emerge");
        AlexLook alex = ice.alex;
        // enquanto sai do rasgo ele não balança: é a animação que manda
        float still = alex.emerge > 0.0F ? 0.0F : 1.0F, angryProgress = ice.lean(Lean.ANGRY), idleSpeed = 0.15F, idleDegree = still;
        float armYaw = alex.armYaw * RAD;
        Vec3 topArmOffset = alex.arms.scale(-4.0), bottomArmOffset = alex.hands.scale(-5.0), body1Offset = alex.chest.scale(-3.0), body2Offset = alex.waist.scale(-5.0), angryShake = alex.shake.scale(angryProgress * 0.1);
        lean("angry", angryProgress, 5.0F);
        lean("clasp1", alex.clasp[0] * still, 5.0F);
        lean("clasp2", alex.clasp[1] * still, 5.0F);
        lean("clasp3", alex.clasp[2] * still, 5.0F);
        lean("clasp4", alex.clasp[3] * still, 5.0F);
        lean("strike1", alex.strike[0] * still, 5.0F);
        lean("strike2", alex.strike[1] * still, 5.0F);
        lean("strike3", alex.strike[2] * still, 5.0F);
        lean("strike4", alex.strike[3] * still, 5.0F);
        leftArm.x += ((float) topArmOffset.x + Mth.sin(age * idleSpeed + 1.3F)) * idleDegree;
        leftArm.y += ((float) topArmOffset.y + Mth.sin(age * idleSpeed + 1.6F)) * idleDegree;
        leftArm.z += ((float) topArmOffset.z + Mth.cos(age * idleSpeed + 1.9F)) * idleDegree;
        leftArm.yRot += armYaw;
        leftArm2.x += ((float) bottomArmOffset.x + Mth.sin(age * idleSpeed + 2.3F)) * idleDegree;
        leftArm2.y += ((float) bottomArmOffset.y + Mth.sin(age * idleSpeed + 2.6F)) * idleDegree;
        leftArm2.z += ((float) bottomArmOffset.z + Mth.cos(age * idleSpeed + 2.9F)) * idleDegree;
        leftArm2.yRot += armYaw;
        rightArm.x += ((float) topArmOffset.x + Mth.sin(age * idleSpeed + 3.3F)) * idleDegree;
        rightArm.y += ((float) topArmOffset.y + Mth.sin(age * idleSpeed + 3.6F)) * idleDegree;
        rightArm.z += ((float) topArmOffset.z + Mth.cos(age * idleSpeed + 3.9F)) * idleDegree;
        rightArm.yRot += armYaw;
        rightArm2.x += ((float) bottomArmOffset.x + Mth.sin(age * idleSpeed + 4.3F)) * idleDegree;
        rightArm2.y += ((float) bottomArmOffset.y + Mth.sin(age * idleSpeed + 4.6F)) * idleDegree;
        rightArm2.z += ((float) bottomArmOffset.z + Mth.cos(age * idleSpeed + 4.9F)) * idleDegree;
        rightArm2.yRot += armYaw;
        bodyCube1.x += ((float) body1Offset.x + Mth.sin(age * idleSpeed + 7.3F)) * idleDegree;
        bodyCube1.y += ((float) body1Offset.y + Mth.sin(age * idleSpeed + 7.6F)) * idleDegree;
        bodyCube1.z += ((float) body1Offset.z + Mth.cos(age * idleSpeed + 7.9F)) * idleDegree;
        bodyCube2.x += ((float) body2Offset.x + Mth.sin(age * idleSpeed + 5.3F)) * idleDegree;
        bodyCube2.y += ((float) body2Offset.y + Mth.sin(age * idleSpeed + 5.6F)) * idleDegree;
        bodyCube2.z += ((float) body2Offset.z + Mth.cos(age * idleSpeed + 5.9F)) * idleDegree;
        head.x += (float) angryShake.x;
        head.y += (float) angryShake.y;
        head.z += (float) angryShake.z;
        bob(middle, idleSpeed, idleDegree, false, age, 1.0F);
        swing(leftArm, idleSpeed, idleDegree * 0.2F, true, 1.0F, 0.0F, age, 1.0F);
        swing(rightArm, idleSpeed, idleDegree * 0.2F, false, 2.0F, 0.0F, age, 1.0F);
        swing(leftArm2, idleSpeed, idleDegree * 0.2F, true, 3.0F, 0.0F, age, 1.0F);
        swing(rightArm2, idleSpeed, idleDegree * 0.2F, false, 4.0F, 0.0F, age, 1.0F);
        walk(leftUpperMask, idleSpeed * 8.0F, 0.05F, true, 1.0F, 0.2F, age, angryProgress * 0.2F);
        walk(rightUpperMask, idleSpeed * 8.0F, 0.05F, true, 2.0F, 0.2F, age, angryProgress * 0.2F);
        walk(rightLowerMask, idleSpeed * 8.0F, 0.05F, false, 3.0F, 0.2F, age, angryProgress * 0.2F);
        walk(leftLowerMask, idleSpeed * 8.0F, 0.05F, false, 4.0F, 0.2F, age, angryProgress * 0.2F);
        float headY = yaw * still * RAD;
        float headZ = pitch * still * RAD;
        head.yRot += headY;
        head.xRot += headZ;
    }
}
