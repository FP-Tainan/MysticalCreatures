package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzLook;

/** A pose do ModelFrostmaw do original, traduzida por tools/ModeloMowzie.js e acertada à mão. */
public final class FrostmawModel extends MowzModel {
    private final ModelPart waist, chest, chest_box, armLeftJoint, armLeft1, armLeftJoint2, armLeft2, leftHand, legLeftJoint, legLeft1, legLeft2,
            armRightJoint, armRightJoint2, armRight2, rightHand, rightThumb, legRightJoint, legRight1, headJoint, jawJoint, leftThumb,
            leftFoot, rightFingersJoint, rightFingers, leftFingersJoint, leftFingers, eyeLidLeft, legRight2, headBack, eyeLidRight,
            rightFoot, iceCrystalJoint, iceCrystal, iceCrystalHand, backHair, handController, swingOffsetController, roarController,
            standUpController, mouthSocket, rootPart;

    public FrostmawModel(ModelPart root) {
        super(root, "mowz_frostmaw");
        this.rootPart = part("root");
        waist = part("waist");
        chest = part("chest");
        chest_box = part("chest_box");
        armLeftJoint = part("armLeftJoint");
        armLeft1 = part("armLeft1");
        armLeftJoint2 = part("armLeftJoint2");
        armLeft2 = part("armLeft2");
        leftHand = part("leftHand");
        legLeftJoint = part("legLeftJoint");
        legLeft1 = part("legLeft1");
        legLeft2 = part("legLeft2");
        armRightJoint = part("armRightJoint");
        armRightJoint2 = part("armRightJoint2");
        armRight2 = part("armRight2");
        rightHand = part("rightHand");
        rightThumb = part("rightThumb");
        legRightJoint = part("legRightJoint");
        legRight1 = part("legRight1");
        headJoint = part("headJoint");
        jawJoint = part("jawJoint");
        leftThumb = part("leftThumb");
        leftFoot = part("leftFoot");
        rightFingersJoint = part("rightFingersJoint");
        rightFingers = part("rightFingers");
        leftFingersJoint = part("leftFingersJoint");
        leftFingers = part("leftFingers");
        eyeLidLeft = part("eyeLidLeft");
        legRight2 = part("legRight2");
        headBack = part("headBack");
        eyeLidRight = part("eyeLidRight");
        rightFoot = part("rightFoot");
        iceCrystalJoint = part("iceCrystalJoint");
        iceCrystal = part("iceCrystal");
        iceCrystalHand = part("iceCrystalHand");
        backHair = part("backHair");
        handController = part("handController");
        swingOffsetController = part("swingOffsetController");
        roarController = part("roarController");
        standUpController = part("standUpController");
        mouthSocket = part("mouthSocket");
    }

    @Override
    protected void pose(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        eyeLidLeft.visible = eyeLidRight.visible = false;
        articulateQuadruped(2.0F, waist, headJoint, legLeft1, legLeft2, legRight1, legRight2, armLeftJoint, armLeftJoint2, armRightJoint, armRightJoint2, 0.6F, 0.6F, -0.65F, -0.65F);
        legLeftJoint.xRot -= waist.xRot - waist.getInitialPose().xRot();
        legRightJoint.xRot -= waist.xRot - waist.getInitialPose().xRot();
        animate(limbSwing, limbSwingAmount, age, headYaw, headPitch);
    }

    private void animate(float limbSwing, float limbSwingAmount, float frame, float headYaw, float headPitch) {
        if (look.anim == MowzAnim.FROST_SWIPE) {
            keys("swipe");
            if (look.side) {
                keys("swipe_2");
                float swingFrame = swingOffsetController.x;
                if (look.tick <= 14) {
                    waist.xRot += 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legRightJoint.xRot -= 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legLeftJoint.xRot -= 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.y -= 6.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.xRot += 0.4F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRight2.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRight2.yRot += 1.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                }
            } else {
                keys("swipe_3");
                float swingFrame = swingOffsetController.x;
                if (look.tick <= 14) {
                    waist.xRot += 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legLeftJoint.xRot -= 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legRightJoint.xRot -= 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.y -= 6.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.xRot += 0.4F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeft2.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeft2.yRot -= 1.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                }
            }
        }
        if (look.anim == MowzAnim.FROST_SWIPE_TWICE) {
            keys("swipe_twice");
            if (look.side) {
                keys("swipe_twice_2");
                float swingFrame = swingOffsetController.x;
                if (look.tick <= 15) {
                    waist.xRot += 0.3F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    headJoint.xRot -= 0.3F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legRightJoint.xRot -= 0.3F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legLeftJoint.xRot -= 0.3F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.y -= 6.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.xRot += 0.4F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRight2.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRight2.yRot += 1.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                }
                if (look.tick > 15 && look.tick <= 25) {
                    waist.xRot += 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legLeftJoint.xRot -= 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legRightJoint.xRot -= 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.y -= 6.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.xRot += 0.4F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeft2.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeft2.yRot -= 1.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                }
            } else {
                keys("swipe_twice_3");
                float swingFrame = swingOffsetController.x;
                if (look.tick <= 15) {
                    waist.xRot += 0.3F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    headJoint.xRot -= 0.3F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legLeftJoint.xRot -= 0.3F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legRightJoint.xRot -= 0.3F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.y -= 6.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.xRot += 0.4F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeft2.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeft2.yRot -= 1.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                }
                if (look.tick > 15 && look.tick <= 25) {
                    waist.xRot += 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legRightJoint.xRot -= 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    legLeftJoint.xRot -= 0.1F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armLeftJoint.y -= 6.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRightJoint.xRot += 0.4F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRight2.xRot -= 0.2F * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                    armRight2.yRot += 1.0 * (0.0817 * -swingFrame * (swingFrame - 7.0F));
                }
            }
        }
        if (look.anim == MowzAnim.FROST_ROAR) {
            keys("roar");
        }
        if (look.anim == MowzAnim.FROST_ICE_BREATH) {
            keys("ice_breath");
            iceCrystal.yRot += frame;
        }
        if (look.anim == MowzAnim.FROST_ICE_BALL) {
            keys("ice_ball");
            iceCrystal.yRot += frame;
        }
        if (look.anim == MowzAnim.FROST_ACTIVATE) {
            eyeLidLeft.visible = false;
            eyeLidRight.visible = false;
            keys("activate");
        }
        if (look.anim == MowzAnim.FROST_ACTIVATE_NO_CRYSTAL) {
            eyeLidLeft.visible = false;
            eyeLidRight.visible = false;
            keys("activate_no_crystal");
        }
        if (look.anim == MowzAnim.FROST_DEACTIVATE) {
            keys("deactivate");
        }
        if (look.anim == MowzAnim.FROST_LAND) {
            keys("land");
        }
        if (look.anim == MowzAnim.FROST_SLAM) {
            keys("slam");
        }
        if (look.anim == MowzAnim.FROST_DODGE) {
            keys("dodge");
        }
        if (look.anim == MowzAnim.FROST_DIE) {
            keys("die");
            if (look.tick > 50) {
                eyeLidLeft.visible = true;
                eyeLidRight.visible = true;
            }
        }
        float globalSpeed = 0.5F;
        float globalHeightQuad = 1.2F * (1.0F - standUpController.x);
        float globalDegreeQuad = 0.8F * (1.0F - standUpController.x);
        float frontDegree = 1.1F;
        float frontOffset = (float) (Math.PI / 2);
        float globalHeightBi = 1.0F * standUpController.x;
        float globalDegreeBi = 1.0F * standUpController.x;
        float lookLimit = 50.0F;
        if (headYaw > lookLimit) {
            headYaw = lookLimit;
        }
        if (headYaw < -lookLimit) {
            headYaw = -lookLimit;
        }
        if (look.anim == MowzAnim.FROST_ROAR) {
            headYaw /= frame;
            headPitch /= frame;
        }
        waist.z += 10.0F;
        if (look.active) {
            if (look.anim != MowzAnim.FROST_ACTIVATE
            && look.anim != MowzAnim.FROST_ACTIVATE_NO_CRYSTAL
            && look.anim != MowzAnim.FROST_DEACTIVATE) {
                faceTarget(headYaw * (1.0F - standUpController.x), headPitch, 1.0F, headJoint);
                float yawAmount = headYaw / (180.0F / (float)Math.PI);
                headJoint.zRot += yawAmount * standUpController.x;
                bob(waist, globalSpeed, globalHeightQuad * 3.0F, false, limbSwing, limbSwingAmount);
                walk(
                    waist,
                    globalSpeed,
                    globalHeightQuad * 0.12F,
                    false,
                    frontOffset,
                    0.08F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    headJoint,
                    globalSpeed,
                    globalHeightQuad * 0.12F,
                    true,
                    frontOffset + 0.4F,
                    0.08F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    legLeftJoint,
                    globalSpeed,
                    globalHeightQuad * 0.12F,
                    true,
                    frontOffset,
                    0.08F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    legRightJoint,
                    globalSpeed,
                    globalHeightQuad * 0.12F,
                    true,
                    frontOffset,
                    0.08F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    armLeftJoint,
                    globalSpeed,
                    globalHeightQuad * 0.12F,
                    true,
                    frontOffset,
                    0.08F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    armRightJoint,
                    globalSpeed,
                    globalHeightQuad * 0.12F,
                    true,
                    frontOffset,
                    0.08F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                swing(waist, 0.5F * globalSpeed, globalDegreeQuad * 0.2F, true, 0.0F, 0.0F, limbSwing, limbSwingAmount);
                swing(headJoint, 0.5F * globalSpeed, globalDegreeQuad * 0.2F, false, 0.0F, 0.0F, limbSwing, limbSwingAmount);
                flap(waist, 0.5F * globalSpeed, 0.15F * globalHeightQuad, false, 1.0F, 0.0F, limbSwing, limbSwingAmount);
                flap(legLeft1, 0.5F * globalSpeed, 0.15F * globalHeightQuad, true, 1.0F, 0.0F, limbSwing, limbSwingAmount);
                flap(legRight1, 0.5F * globalSpeed, 0.15F * globalHeightQuad, true, 1.0F, 0.0F, limbSwing, limbSwingAmount);
                flap(chest, 0.5F * globalSpeed, 0.15F * globalHeightQuad, true, 1.0F, 0.0F, limbSwing, limbSwingAmount);
                swing(
                    legLeft1,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeQuad,
                    false,
                    0.0F,
                    0.6F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                swing(
                    legRight1,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeQuad,
                    false,
                    0.0F,
                    -0.6F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    legLeft1,
                    0.5F * globalSpeed,
                    0.7F * globalDegreeQuad,
                    false,
                    0.0F,
                    0.4F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    legRight1,
                    0.5F * globalSpeed,
                    0.7F * globalDegreeQuad,
                    true,
                    0.0F,
                    -0.4F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    legLeft2,
                    0.5F * globalSpeed,
                    0.6F * globalDegreeQuad,
                    false,
                    -1.8F,
                    0.2F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    legRight2,
                    0.5F * globalSpeed,
                    0.6F * globalDegreeQuad,
                    true,
                    -1.8F,
                    -0.2F * (1.0F - standUpController.x),
                    limbSwing,
                    limbSwingAmount
                );
                walk(leftFoot, 0.5F * globalSpeed, 0.4F * globalDegreeQuad, false, -1.5F, 0.4F * globalDegreeQuad, limbSwing, limbSwingAmount);
                walk(rightFoot, 0.5F * globalSpeed, 0.4F * globalDegreeQuad, true, -1.5F, -0.4F * globalDegreeQuad, limbSwing, limbSwingAmount);
                swing(chest, 0.5F * globalSpeed, 0.3F * globalDegreeQuad * frontDegree, false, frontOffset, 0.0F, limbSwing, limbSwingAmount);
                swing(headJoint, 0.5F * globalSpeed, 0.3F * globalDegreeQuad * frontDegree, true, frontOffset, 0.0F, limbSwing, limbSwingAmount);
                swing(
                    armLeft2,
                    0.5F * globalSpeed,
                    0.3F * globalDegreeQuad * frontDegree,
                    true,
                    frontOffset,
                    0.4F * globalDegreeQuad * frontDegree,
                    limbSwing,
                    limbSwingAmount
                );
                swing(
                    armRight2,
                    0.5F * globalSpeed,
                    0.3F * globalDegreeQuad * frontDegree,
                    true,
                    frontOffset,
                    -0.4F * globalDegreeQuad * frontDegree,
                    limbSwing,
                    limbSwingAmount
                );
                flap(chest, 0.5F * globalSpeed, 0.1F * globalDegreeQuad * frontDegree, true, frontOffset + 1.0F, 0.0F, limbSwing, limbSwingAmount);
                flap(armLeftJoint, 0.5F * globalSpeed, 0.1F * globalDegreeQuad * frontDegree, false, frontOffset + 1.0F, 0.0F, limbSwing, limbSwingAmount);
                flap(
                    armRightJoint, 0.5F * globalSpeed, 0.1F * globalDegreeQuad * frontDegree, false, frontOffset + 1.0F, 0.0F, limbSwing, limbSwingAmount
                );
                flap(headJoint, 0.5F * globalSpeed, 0.1F * globalDegreeQuad * frontDegree, false, frontOffset + 1.0F, 0.0F, limbSwing, limbSwingAmount);
                walk(
                    armLeftJoint,
                    0.5F * globalSpeed,
                    0.4F * globalDegreeQuad * frontDegree,
                    true,
                    frontOffset,
                    -0.7F * globalDegreeQuad * frontDegree,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    armRightJoint,
                    0.5F * globalSpeed,
                    0.4F * globalDegreeQuad * frontDegree,
                    false,
                    frontOffset,
                    0.7F * globalDegreeQuad * frontDegree,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    armLeftJoint2,
                    0.5F * globalSpeed,
                    0.4F * globalDegreeQuad * frontDegree,
                    true,
                    frontOffset + 2.0F,
                    0.6F * globalDegreeQuad * frontDegree,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    armRightJoint2,
                    0.5F * globalSpeed,
                    0.4F * globalDegreeQuad * frontDegree,
                    false,
                    frontOffset + 2.0F,
                    -0.6F * globalDegreeQuad * frontDegree,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    leftHand,
                    0.5F * globalSpeed,
                    0.5F * globalDegreeQuad * frontDegree,
                    false,
                    frontOffset + 1.5F,
                    0.05F * globalDegreeQuad * frontDegree,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    rightHand,
                    0.5F * globalSpeed,
                    0.5F * globalDegreeQuad * frontDegree,
                    true,
                    frontOffset + 1.5F,
                    0.05F * globalDegreeQuad * frontDegree,
                    limbSwing,
                    limbSwingAmount
                );
                flap(rootPart, 0.5F * globalSpeed, 0.1F * globalHeightBi, true, -0.7F, 0.0F, limbSwing, limbSwingAmount);
                bob(waist, globalSpeed, globalHeightBi * 3.0F, false, limbSwing, limbSwingAmount);
                walk(waist, globalSpeed, 0.05F * globalHeightBi, false, -1.0F, 0.1F * standUpController.x, limbSwing, limbSwingAmount);
                walk(
                    legLeftJoint, globalSpeed, 0.05F * globalHeightBi, true, -1.0F, 0.1F * standUpController.x, limbSwing, limbSwingAmount
                );
                walk(
                    legRightJoint, globalSpeed, 0.05F * globalHeightBi, true, -1.0F, 0.1F * standUpController.x, limbSwing, limbSwingAmount
                );
                walk(chest, globalSpeed, 0.05F * globalHeightBi, false, -2.0F, 0.05F * standUpController.x, limbSwing, limbSwingAmount);
                walk(
                    headJoint, globalSpeed, 0.1F * globalHeightBi, true, -2.0F, -0.1F * standUpController.x, limbSwing, limbSwingAmount
                );
                flap(chest, 0.5F * globalSpeed, 0.2F * globalHeightBi, false, -1.0F, 0.0F, limbSwing, limbSwingAmount);
                flap(headJoint, 0.5F * globalSpeed, -0.2F * globalHeightBi, false, -1.0F, 0.0F, limbSwing, limbSwingAmount);
                walk(
                    armLeftJoint,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeBi * frontDegree,
                    false,
                    frontOffset,
                    0.4F * globalDegreeBi,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    armLeftJoint2,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeBi * frontDegree,
                    true,
                    frontOffset + 2.0F,
                    0.6F * globalDegreeBi,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    leftHand,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeBi * frontDegree,
                    true,
                    frontOffset + 1.5F,
                    0.05F * globalDegreeBi,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    armRightJoint,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeBi * frontDegree,
                    true,
                    frontOffset,
                    -0.4F * globalDegreeBi,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    armRightJoint2,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeBi * frontDegree,
                    false,
                    frontOffset + 2.0F,
                    -0.6F * globalDegreeBi,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    rightHand,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeBi * frontDegree,
                    false,
                    frontOffset + 1.5F,
                    -0.05F * globalDegreeBi,
                    limbSwing,
                    limbSwingAmount
                );
                swing(
                    legLeft1, 0.5F * globalSpeed, 0.2F * globalDegreeBi, false, 0.0F, 0.6F * standUpController.x, limbSwing, limbSwingAmount
                );
                swing(
                    legRight1,
                    0.5F * globalSpeed,
                    0.2F * globalDegreeBi,
                    false,
                    0.0F,
                    -0.6F * standUpController.x,
                    limbSwing,
                    limbSwingAmount
                );
                walk(
                    legLeft1, 0.5F * globalSpeed, 0.7F * globalDegreeBi, false, 0.0F, 0.4F * standUpController.x, limbSwing, limbSwingAmount
                );
                walk(
                    legRight1, 0.5F * globalSpeed, 0.7F * globalDegreeBi, true, 0.0F, -0.4F * standUpController.x, limbSwing, limbSwingAmount
                );
                walk(
                    legLeft2, 0.5F * globalSpeed, 0.6F * globalDegreeBi, false, -1.8F, 0.2F * standUpController.x, limbSwing, limbSwingAmount
                );
                walk(
                    legRight2,
                    0.5F * globalSpeed,
                    0.6F * globalDegreeBi,
                    true,
                    -1.8F,
                    -0.2F * standUpController.x,
                    limbSwing,
                    limbSwingAmount
                );
                walk(leftFoot, 0.5F * globalSpeed, 0.4F * globalDegreeBi, false, -1.5F, 0.4F * globalDegreeBi, limbSwing, limbSwingAmount);
                walk(rightFoot, 0.5F * globalSpeed, 0.4F * globalDegreeBi, true, -1.5F, -0.4F * globalDegreeBi, limbSwing, limbSwingAmount);
                if (look.values[4] == 0.0F
                && (look.anim != MowzAnim.FROST_SLAM || look.tick < 118)
                && look.anim != MowzAnim.FROST_DIE) {
                    walk(waist, 0.08F, 0.05F, false, 0.0F, 0.0F, frame, 1.0F);
                    walk(headJoint, 0.08F, 0.05F, true, 0.8F, 0.0F, frame, 1.0F);
                    walk(legRightJoint, 0.08F, 0.05F, true, 0.0F, 0.0F, frame, 1.0F);
                    walk(legLeftJoint, 0.08F, 0.05F, true, 0.0F, 0.0F, frame, 1.0F);
                    walk(armLeftJoint, 0.08F, 0.05F, true, 0.0F, 0.0F, frame, 1.0F);
                    walk(armRightJoint, 0.08F, 0.05F, true, 0.0F, 0.0F, frame, 1.0F);
                    walk(armLeftJoint2, 0.08F, 0.07F, true, 0.0F, 0.0F, frame, 1.0F);
                    walk(armRightJoint2, 0.08F, 0.07F, true, 0.0F, 0.0F, frame, 1.0F);
                    walk(leftHand, 0.08F, 0.07F, false, 0.0F, 0.0F, frame, 1.0F);
                    walk(rightHand, 0.08F, 0.07F, false, 0.0F, 0.0F, frame, 1.0F);
                    armLeftJoint.z += 1.8F * Math.cos(frame * 0.08F);
                    armRightJoint.z += 1.8F * Math.cos(frame * 0.08F);
                    armLeftJoint.y -= 0.4F * Math.cos(frame * 0.08F);
                    armRightJoint.y -= 0.4F * Math.cos(frame * 0.08F);
                }
            }
            if (look.anim != MowzAnim.FROST_DIE) {
                eyeLidRight.visible = false;
                eyeLidLeft.visible = false;
            }
        } else if (look.anim != MowzAnim.FROST_ACTIVATE && look.anim != MowzAnim.FROST_ACTIVATE_NO_CRYSTAL) {
            eyeLidLeft.visible = true;
            eyeLidRight.visible = true;
            rootPart.zRot += 0.9F;
            rootPart.x -= 20.0F;
            chest.zRot -= 0.1F;
            chest.xRot += 0.2F;
            chest.yRot += 0.2F;
            headJoint.zRot -= 0.3F;
            armRightJoint.zRot -= 0.8F;
            armRightJoint.xRot += 0.2F;
            armRightJoint.yRot -= 0.5F;
            armRightJoint.y += 8.0F;
            armRight2.yRot += 0.2F;
            armLeftJoint.xRot -= 1.3F;
            armLeft1.xRot -= 0.8F;
            armLeftJoint2.xRot += 1.3F;
            armLeftJoint2.zRot += 0.3F;
            armRightJoint2.yRot += 0.5F;
            leftHand.xRot -= 0.65F;
            handController.x += 0.8F;
            rightHand.xRot -= 1.7F;
            rightHand.yRot += 0.8F;
            rightHand.zRot -= 3.3F;
            handController.y += 0.8F;
            legLeftJoint.xRot += 0.7F;
            legLeft1.xRot -= 0.6F;
            legLeft2.xRot -= 0.6F;
            legLeft2.zRot += 0.2F;
            legLeftJoint.yRot += 0.9F;
            legLeftJoint.zRot += 0.2F;
            legLeft2.yRot += 0.3F;
            legRightJoint.yRot -= 0.4F;
            legRight1.xRot += 1.1F;
            legRight1.zRot += 0.45F;
            legRight2.xRot -= 0.3F;
            float chestScale = (float)(1.05 + 0.05F * Math.cos(frame * 0.05F));
            scale(chest_box, chestScale, chestScale, chestScale);
            scale(backHair, chestScale, chestScale, chestScale);
            backHair.z -= (chestScale - 1.05) * 20.0;
            headJoint.xRot += (float)(0.04F * Math.cos(frame * 0.05F - 1.0F));
        }
        jawJoint.xRot += 0.08 * roarController.x * Math.cos(2.0F * frame);
        scale(headBack, 1.0F, 1.0F - roarController.y, 1.0F);
        rightFingersJoint.xRot -= handController.y * Math.PI / 2.0;
        rightFingers.xRot -= handController.y * Math.PI / 2.0;
        rightThumb.yRot += (float)(handController.y * Math.PI);
        rightThumb.zRot += handController.y * 0.7F;
        rightThumb.z -= handController.y * 6.0F;
        leftFingersJoint.xRot -= handController.x * Math.PI / 2.0;
        leftFingers.xRot -= handController.x * Math.PI / 2.0;
        leftThumb.yRot -= (float)(handController.x * Math.PI);
        leftThumb.zRot -= handController.x * 0.7F;
        leftThumb.z -= handController.x * 6.0F;
        iceCrystalJoint.xRot = -headJoint.xRot - chest.xRot - waist.xRot - rootPart.xRot + 0.9F;
        iceCrystal.y += (2.0 * Math.cos(0.15F * frame) + 5.0);
        scale(iceCrystal, 2.0F);
        iceCrystal.zRot += (float) Math.PI;
        iceCrystal.y = iceCrystal.y
        - 6.0F * (1.0F - Math.min(jawJoint.xRot - jawJoint.getInitialPose().xRot(), 1.0F));
        iceCrystalHand.y -= (1.7F * Math.cos(0.1F * frame) - 1.0);
        iceCrystalHand.yRot -= frame * 0.05F;
        iceCrystalHand.zRot += Math.PI;
        if (look.flag) {
            iceCrystal.visible = look.anim != MowzAnim.FROST_ACTIVATE || look.tick > 28;
            iceCrystalHand.visible = !look.active;
        } else {
            iceCrystal.visible = false;
            iceCrystalHand.visible = false;
        }
    }
}
