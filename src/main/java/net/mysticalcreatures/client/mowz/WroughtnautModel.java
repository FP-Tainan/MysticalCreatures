package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzLook;

/** A pose do ModelWroughtnaut do original, traduzida por tools/ModeloMowzie.js e acertada à mão. */
public final class WroughtnautModel extends MowzModel {
    private final ModelPart rootBox, waist, stomachJoint, shoulderRight, upperArmRightJoint, upperArmRight, lowerArmRight, handRightJoint, handRight,
            axeBase, axeHandle, thighRightJoint, calfRightJoint, thighLeftJoint, shoulderLeft, upperArmLeftJoint, upperArmLeft,
            lowerArmLeftJoint, lowerArmLeft, handLeftJoint, groinBack, neck, head, handLeft, calfLeftJoint, footRightJoint,
            footLeftJoint, footLeft, footRight, groinFront, waistBendController, swordJoint, sword, eyeLeft, eyeRight;

    public WroughtnautModel(ModelPart root) {
        super(root, "mowz_wroughtnaut");
        rootBox = part("rootBox");
        waist = part("waist");
        stomachJoint = part("stomachJoint");
        shoulderRight = part("shoulderRight");
        upperArmRightJoint = part("upperArmRightJoint");
        upperArmRight = part("upperArmRight");
        lowerArmRight = part("lowerArmRight");
        handRightJoint = part("handRightJoint");
        handRight = part("handRight");
        axeBase = part("axeBase");
        axeHandle = part("axeHandle");
        thighRightJoint = part("thighRightJoint");
        calfRightJoint = part("calfRightJoint");
        thighLeftJoint = part("thighLeftJoint");
        shoulderLeft = part("shoulderLeft");
        upperArmLeftJoint = part("upperArmLeftJoint");
        upperArmLeft = part("upperArmLeft");
        lowerArmLeftJoint = part("lowerArmLeftJoint");
        lowerArmLeft = part("lowerArmLeft");
        handLeftJoint = part("handLeftJoint");
        groinBack = part("groinBack");
        neck = part("neck");
        head = part("head");
        handLeft = part("handLeft");
        calfLeftJoint = part("calfLeftJoint");
        footRightJoint = part("footRightJoint");
        footLeftJoint = part("footLeftJoint");
        footLeft = part("footLeft");
        footRight = part("footRight");
        groinFront = part("groinFront");
        waistBendController = part("waistBendController");
        swordJoint = part("swordJoint");
        sword = part("sword");
        eyeLeft = part("eyeLeft");
        eyeRight = part("eyeRight");
    }

    private void stand(float limbSwing, float limbSwingAmount, float headYaw, float headPitch, float age) {
        eyeLeft.visible = eyeRight.visible = look.active;
        if (look.anim != MowzAnim.NAUT_ACTIVATE && look.anim != MowzAnim.NAUT_DEACTIVATE) {
            if (!look.active && look.anim != MowzAnim.NAUT_DIE) {
                shoulderLeft.zRot -= 0.4F;
                shoulderRight.zRot += 0.4F;
                shoulderLeft.yRot -= 0.4F;
                shoulderRight.yRot += 0.4F;
                upperArmLeft.zRot += 0.5F;
                upperArmRight.zRot += 0.5F;
                upperArmLeft.yRot -= 0.5F;
                upperArmRight.yRot += 0.5F;
                lowerArmLeft.zRot += 1.5F;
                lowerArmRight.zRot -= 1.5F;
                lowerArmLeft.yRot++;
                lowerArmRight.yRot++;
                axeBase.y += 30.0F;
                axeBase.z += 3.5F;
                axeBase.yRot += 0.35F;
                handRight.xRot -= 0.9F;
                handRightJoint.zRot -= 0.88F;
                handRightJoint.xRot -= 0.2F;
                handLeftJoint.yRot -= 0.3F;
                handLeftJoint.xRot += 0.8F;
                neck.xRot += 0.5F;
                rootBox.y -= 5.0F;
                thighRightJoint.xRot += 0.35F;
                thighRightJoint.yRot += 0.5F;
                thighLeftJoint.xRot += 0.35F;
                thighLeftJoint.yRot -= 0.5F;
                calfRightJoint.xRot -= 0.6F;
                calfLeftJoint.xRot -= 0.6F;
                footLeft.xRot += 0.25F;
                footRight.xRot += 0.25F;
            } else {
                shoulderLeft.zRot -= 0.4F;
                shoulderRight.zRot += 0.35F;
                shoulderLeft.yRot -= 0.3F;
                shoulderRight.yRot += 0.2F;
                upperArmLeft.zRot += 0.5F;
                upperArmRight.zRot += 0.5F;
                upperArmLeft.yRot -= 0.5F;
                upperArmRight.yRot += 0.3F;
                lowerArmLeft.zRot += 1.5F;
                lowerArmRight.zRot -= 1.3F;
                lowerArmLeft.yRot += 0.3F;
                lowerArmRight.yRot += 0.7F;
                handRight.zRot += 0.3F;
                handRight.xRot -= 0.2F;
                handLeftJoint.xRot += 1.6F;
                handLeftJoint.zRot -= 0.5F;
                axeHandle.yRot += 0.8F;
                float y = Mth.wrapDegrees(headYaw) / (180.0F / (float)Math.PI);
                head.yRot += Math.clamp(y, (float) (-Math.PI / 4), (float) (Math.PI / 4));
                neck.xRot += (headPitch > 0.0F ? headPitch * 1.4F : headPitch) / (180.0F / (float)Math.PI);
            }
        }
        float frame = age;
        limbSwing = (float)(((Math.PI * 4) * frame - 30.0F * Mth.sin((float)((Math.PI / 10) * (frame - 9.0F))) - 84.82300164692441) / (Math.PI * 4)) + 5.0F;
        limbSwingAmount = (float)Math.pow(Mth.sin((float)(look.values[0] * Math.PI * 0.05)), 2.0);
        float globalSpeed = (float) (Math.PI / 20);
        float globalDegree = 0.8F;
        float height = 2.0F;
        waist.z -= limbSwingAmount * 3.0F * Math.pow(Math.sin(globalSpeed * (frame - 13.0F)), 2.0);
        bob(waist, 2.0F * globalSpeed, 1.0F * height, false, limbSwing, limbSwingAmount);
        swing(waist, 1.0F * globalSpeed, 0.3F * globalDegree, false, 0.0F, 0.0F, limbSwing, limbSwingAmount);
        swing(stomachJoint, 1.0F * globalSpeed, 0.6F * globalDegree, true, 0.0F, 0.0F, limbSwing, limbSwingAmount);
        swing(head, 1.0F * globalSpeed, 0.3F * globalDegree, false, 0.0F, 0.0F, limbSwing, limbSwingAmount);
        swing(thighLeftJoint, 1.0F * globalSpeed, 0.4F * globalDegree, true, 0.0F, 0.5F, limbSwing, limbSwingAmount);
        walk(thighLeftJoint, 1.0F * globalSpeed, 0.4F * globalDegree, false, 0.0F, 0.3F * globalDegree, limbSwing, limbSwingAmount);
        walk(calfLeftJoint, 1.0F * globalSpeed, 0.5F * globalDegree, false, -2.2F, 0.1F * globalDegree, limbSwing, limbSwingAmount);
        walk(footLeftJoint, 1.0F * globalSpeed, 0.4F * globalDegree, false, -2.1F, 0.26F * globalDegree, limbSwing, limbSwingAmount);
        swing(thighRightJoint, 1.0F * globalSpeed, 0.4F * globalDegree, true, 0.0F, -0.5F, limbSwing, limbSwingAmount);
        walk(thighRightJoint, 1.0F * globalSpeed, 0.4F * globalDegree, true, 0.0F, -0.3F * globalDegree, limbSwing, limbSwingAmount);
        walk(calfRightJoint, 1.0F * globalSpeed, 0.5F * globalDegree, true, -2.2F, -0.1F * globalDegree, limbSwing, limbSwingAmount);
        walk(footRightJoint, 1.0F * globalSpeed, 0.4F * globalDegree, true, -2.1F, -0.26F * globalDegree, limbSwing, limbSwingAmount);
        walk(groinFront, 2.0F * globalSpeed, 0.16000001F, true, -0.5F, 0.1F, limbSwing, limbSwingAmount);
        walk(groinBack, 2.0F * globalSpeed, 0.16000001F, false, -0.5F, 0.1F, limbSwing, limbSwingAmount);
        walk(neck, 2.0F * globalSpeed, 0.080000006F, true, -0.5F, 0.1F, limbSwing, limbSwingAmount);
        flap(shoulderLeft, 2.0F * globalSpeed, 0.040000003F, false, -0.5F, 0.0F, limbSwing, limbSwingAmount);
        flap(shoulderRight, 2.0F * globalSpeed, 0.040000003F, true, -0.5F, 0.0F, limbSwing, limbSwingAmount);
        swing(shoulderLeft, 1.0F * globalSpeed, 0.080000006F, true, 0.0F, -0.3F, limbSwing, limbSwingAmount);
        swing(shoulderRight, 1.0F * globalSpeed, 0.080000006F, true, 0.0F, -0.3F, limbSwing, limbSwingAmount);
        flap(upperArmLeftJoint, 2.0F * globalSpeed, 0.040000003F, true, -1.0F, 0.0F, limbSwing, limbSwingAmount);
        flap(upperArmRightJoint, 2.0F * globalSpeed, 0.040000003F, true, -1.0F, 0.0F, limbSwing, limbSwingAmount);
        flap(handLeft, 2.0F * globalSpeed, 0.2F, false, -0.5F, 0.5F, limbSwing, limbSwingAmount);
        walk(lowerArmLeftJoint, 2.0F * globalSpeed, 0.1F, true, -0.5F, 0.0F, limbSwing, limbSwingAmount);
        walk(handLeft, 2.0F * globalSpeed, 0.2F, false, -0.5F, 0.6F, limbSwing, limbSwingAmount);
        lowerArmLeftJoint.yRot -= 0.65F * limbSwingAmount;
        swordJoint.x += 2.0F;
        swordJoint.z -= 3.0F;
        swordJoint.yRot += 1.3F;
        swordJoint.xRot -= 0.5F;
        swordJoint.zRot -= 0.5F;
        sword.x -= 8.0F;
        sword.z -= 5.5F;
        sword.y -= 5.0F;
        scale(sword, 1.7F);
    }

    @Override
    protected void pose(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        stand(limbSwing, limbSwingAmount, headYaw, headPitch, age);
        if (look.anim == MowzAnim.NAUT_ATTACK) {
            if (!look.side) {
                keys("attack");
                float frame = waistBendController.x;
                if (look.tick <= 33) {
                    stomachJoint.xRot += 0.06 * -frame * (frame - 7.0F);
                    neck.xRot -= 0.06 * -frame * (frame - 7.0F);
                }
            } else {
                keys("attack_2");
                float frame = waistBendController.x;
                if (look.tick <= 33) {
                    stomachJoint.xRot += 0.06 * -frame * (frame - 7.0F);
                    neck.xRot -= 0.06 * -frame * (frame - 7.0F);
                }
            }
        } else if (look.anim == MowzAnim.NAUT_ATTACK_TWICE) {
            if (!look.side) {
                keys("attack_twice");
                float frame = waistBendController.x;
                if (look.tick > 11 && look.tick < 18) {
                    stomachJoint.xRot += 0.06 * -frame * (frame - 7.0F);
                    neck.xRot -= 0.06 * -frame * (frame - 7.0F);
                }
            } else {
                keys("attack_twice_2");
                float frame = waistBendController.x;
                if (look.tick > 11 && look.tick < 18) {
                    stomachJoint.xRot += 0.06 * -frame * (frame - 7.0F);
                    neck.xRot -= 0.06 * -frame * (frame - 7.0F);
                }
            }
        } else if (look.anim == MowzAnim.NAUT_ATTACK_THRICE) {
            keys("attack_thrice");
            if (!look.side) {
                keys("attack_thrice_2");
            } else {
                keys("attack_thrice_3");
            }
            float frame = waistBendController.x;
            if (look.tick > 14 && look.tick < 33) {
                stomachJoint.xRot += 0.05 * -frame * (frame - 7.0F);
                neck.xRot -= 0.05 * -frame * (frame - 7.0F);
            }
        } else if (look.anim == MowzAnim.NAUT_VERTICAL_ATTACK) {
            keys("vertical_attack");
            neck.xRot += Math.sin(age * 2.0F) * waistBendController.x * 0.1;
        } else if (look.anim == MowzAnim.NAUT_HURT) {
            keys("hurt");
        } else if (look.anim == MowzAnim.NAUT_DIE) {
            keys("die");
            swing(stomachJoint, 0.5F, 0.2F * waistBendController.x, false, 0.0F, 0.0F, age, 1.0F);
            walk(neck, 1.5F, 0.1F * waistBendController.x, false, 0.0F, 0.0F, age, 1.0F);
            swing(shoulderRight, 1.5F, 0.05F * waistBendController.x, true, 0.0F, 0.0F, age, 1.0F);
            swing(shoulderLeft, 1.5F, 0.05F * waistBendController.x, false, 0.0F, 0.0F, age, 1.0F);
        } else if (look.anim == MowzAnim.NAUT_ACTIVATE) {
            keys("activate");
            float frame = waistBendController.x;
            if (look.tick <= 27) {
                thighRightJoint.xRot += 0.01 * frame * (frame - 13.0F);
                calfRightJoint.xRot -= 0.02 * frame * (frame - 13.0F);
            }
            if (look.tick >= 28) {
                thighLeftJoint.xRot += 0.01 * (frame - 13.0F) * (frame - 26.0F);
                calfLeftJoint.xRot -= 0.02 * (frame - 13.0F) * (frame - 26.0F);
            }
            rootBox.zRot -= 0.05 * frame * (frame - 13.0F) * (frame - 26.0F) / 845.0;
        } else if (look.anim == MowzAnim.NAUT_DEACTIVATE) {
            keys("deactivate");
        } else if (look.anim == MowzAnim.NAUT_STOMP_ATTACK) {
            keys("stomp_attack");
        }
    }
}
