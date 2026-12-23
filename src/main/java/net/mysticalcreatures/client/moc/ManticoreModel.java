package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.moc.MocLook;

/** A pose do MoCModelNewBigCat do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class ManticoreModel extends CodedModel {
    private final ModelPart chest, neckBase, collar, headBack, leftHarness, rightHarness, lowerJaw, neckHair, innerWing, midWing,
            outerWing, innerWingR, midWingR, outerWingR, abdomen, tailRoot, tail2, tail3, tail4, tailTip,
            tailTusk, leftFootHarness, rightFootHarness, sTailRoot, sTail2, sTail3, sTail4, sTail5, stingerLump, stinger,
            leftUpperLeg, leftLowerLeg, rightUpperLeg, rightLowerLeg, leftHindUpperLeg, leftHindFoot, rightHindUpperLeg, rightHindFoot;
    private final ModelPart[] saddleParts;
    private final ModelPart storage;

    public ManticoreModel(ModelPart root) {
        super(root);
        this.chest = this.part("chest");
        this.neckBase = this.part("neckBase");
        this.collar = this.part("collar");
        this.headBack = this.part("headBack");
        this.leftHarness = this.part("leftHarness");
        this.rightHarness = this.part("rightHarness");
        this.lowerJaw = this.part("lowerJaw");
        this.neckHair = this.part("neckHair");
        this.innerWing = this.part("innerWing");
        this.midWing = this.part("midWing");
        this.outerWing = this.part("outerWing");
        this.innerWingR = this.part("innerWingR");
        this.midWingR = this.part("midWingR");
        this.outerWingR = this.part("outerWingR");
        this.abdomen = this.part("abdomen");
        this.tailRoot = this.part("tailRoot");
        this.tail2 = this.part("tail2");
        this.tail3 = this.part("tail3");
        this.tail4 = this.part("tail4");
        this.tailTip = this.part("tailTip");
        this.tailTusk = this.part("tailTusk");
        this.leftFootHarness = this.part("leftFootHarness");
        this.rightFootHarness = this.part("rightFootHarness");
        this.sTailRoot = this.part("sTailRoot");
        this.sTail2 = this.part("sTail2");
        this.sTail3 = this.part("sTail3");
        this.sTail4 = this.part("sTail4");
        this.sTail5 = this.part("sTail5");
        this.stingerLump = this.part("stingerLump");
        this.stinger = this.part("stinger");
        this.leftUpperLeg = this.part("leftUpperLeg");
        this.leftLowerLeg = this.part("leftLowerLeg");
        this.rightUpperLeg = this.part("rightUpperLeg");
        this.rightLowerLeg = this.part("rightLowerLeg");
        this.leftHindUpperLeg = this.part("leftHindUpperLeg");
        this.leftHindFoot = this.part("leftHindFoot");
        this.rightHindUpperLeg = this.part("rightHindUpperLeg");
        this.rightHindFoot = this.part("rightHindFoot");
        this.saddleParts = this.parts("neckHarness", "harnessStick", "saddle");
        this.storage = this.part("storageChest");
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        MocLook moc = state.moc;
        boolean movingTail = moc.tail != 0, isSitting = moc.sitting, hasMane = true, onAir = moc.onAir, isGhost = moc.ghost, hasStinger = true, isFlyer = true;
        boolean isMovingVertically = moc.vertical, isRidden = moc.ridden, isSaddled = moc.saddled, flapwings = moc.wing != 0, floating = onAir, poisoning = moc.poison != 0;
        int openMouthCounter = moc.mouth;
        show(isSaddled, this.saddleParts);
        show(isSaddled && isRidden, this.leftHarness, this.rightHarness);
        this.collar.visible = false;
        this.storage.visible = moc.chested;
        float RLegXRot = Mth.cos(walk * 0.8F + 3.141593F) * 0.8F * speed;
        float LLegXRot = Mth.cos(walk * 0.8F) * 0.8F * speed;
        float gallopRLegXRot = Mth.cos(walk * 0.6F + 3.141593F) * 0.8F * speed;
        float gallopLLegXRot = Mth.cos(walk * 0.6F) * 0.8F * speed;
        float stingYOffset = 8.0F;
        float stingZOffset = 0.0F;
        if (movingTail) {
            tail2.yRot = Mth.cos(age * 0.3F);
        } else {
            tail2.yRot = 0.0F;
        }
        if (isSitting) {
            stingYOffset = 17.0F;
            stingZOffset = -3.0F;
            chest.y = 14.0F;
            abdomen.xRot = -10.0F * RAD;
            chest.xRot = -45.0F * RAD;
            rightUpperLeg.xRot = 35.0F * RAD;
            rightLowerLeg.xRot = 5.0F * RAD;
            leftUpperLeg.xRot = 35.0F * RAD;
            leftLowerLeg.xRot = 5.0F * RAD;
            neckBase.xRot = 20.0F * RAD;
            rightHindUpperLeg.y = 1.0F;
            rightHindUpperLeg.xRot = -50.0F * RAD;
            leftHindUpperLeg.y = 1.0F;
            leftHindUpperLeg.xRot = -50.0F * RAD;
            rightHindFoot.xRot = 90.0F * RAD;
            leftHindFoot.xRot = 90.0F * RAD;
            tailRoot.xRot = 100.0F * RAD;
            tail2.xRot = 35.0F * RAD;
            tail3.xRot = 10.0F * RAD;
            neckHair.y = 2.0F;
            collar.xRot = 0.0F * RAD;
            collar.y = 7.0F;
            collar.z = -4.0F;
        } else {
            stingYOffset = 8.0F;
            stingZOffset = 0.0F;
            chest.y = 8.0F;
            abdomen.xRot = chest.xRot = 0.0F;
            neckBase.xRot = -14.0F * RAD;
            tailRoot.xRot = 87.0F * RAD;
            tail2.xRot = -30.0F * RAD;
            tail3.xRot = -17.0F * RAD;
            rightLowerLeg.xRot = -21.5F * RAD;
            leftLowerLeg.xRot = -21.5F * RAD;
            rightHindUpperLeg.y = leftHindUpperLeg.y = 3.0F;
            rightHindFoot.xRot = 27.0F * RAD;
            leftHindFoot.xRot = 27.0F * RAD;
            collar.z = -2.0F;
            neckHair.y = -0.5F;
            if (hasMane) {
                collar.y = 9.0F;
            } else {
                collar.y = 6.0F;
            }
            collar.xRot = 20.0F * RAD + Mth.cos(walk * 0.8F) * 0.5F * speed;
            boolean galloping = speed >= 0.97F;
            if (!onAir && !isGhost) {
                if (galloping) {
                    rightUpperLeg.xRot = 15.0F * RAD + gallopRLegXRot;
                    leftUpperLeg.xRot = 15.0F * RAD + gallopRLegXRot;
                    rightHindUpperLeg.xRot = -25.0F * RAD + gallopLLegXRot;
                    leftHindUpperLeg.xRot = -25.0F * RAD + gallopLLegXRot;
                    abdomen.yRot = 0.0F;
                } else {
                    rightUpperLeg.xRot = 15.0F * RAD + RLegXRot;
                    leftHindUpperLeg.xRot = -25.0F * RAD + RLegXRot;
                    leftUpperLeg.xRot = 15.0F * RAD + LLegXRot;
                    rightHindUpperLeg.xRot = -25.0F * RAD + LLegXRot;
                    if (!hasStinger) {
                        abdomen.yRot = Mth.cos(walk * 0.3F) * 0.25F * speed;
                    }
                }
            } else if (!isGhost && (!isFlyer || !(speed > 0.0F))) {
                if (isMovingVertically) {
                    rightUpperLeg.xRot = -35.0F * RAD;
                    leftUpperLeg.xRot = -35.0F * RAD;
                    rightHindUpperLeg.xRot = 35.0F * RAD;
                    leftHindUpperLeg.xRot = 35.0F * RAD;
                }
            } else {
                float speedMov = speed * 0.5F;
                rightUpperLeg.xRot = 45.0F * RAD + speedMov;
                leftUpperLeg.xRot = 45.0F * RAD + speedMov;
                rightHindUpperLeg.xRot = 10.0F * RAD + speedMov;
                leftHindUpperLeg.xRot = 10.0F * RAD + speedMov;
            }
            if (isRidden) {
                leftFootHarness.xRot = -60.0F * RAD;
                rightFootHarness.xRot = -60.0F * RAD;
            } else {
                leftFootHarness.xRot = RLegXRot / 3.0F;
                rightFootHarness.xRot = RLegXRot / 3.0F;
                leftFootHarness.zRot = RLegXRot / 5.0F;
                rightFootHarness.zRot = -RLegXRot / 5.0F;
            }
            float TailXRot = Mth.cos(walk * 0.4F) * 0.15F * speed;
            tailRoot.xRot = 87.0F * RAD + TailXRot;
            tail2.xRot = -30.0F * RAD + TailXRot;
            tail3.xRot = -17.0F * RAD + TailXRot;
            tail4.xRot = 21.0F * RAD + TailXRot;
            tailTip.xRot = 21.0F * RAD + TailXRot;
            tailTusk.xRot = 21.0F * RAD + TailXRot;
        }
        float HeadXRot = pitch * RAD;
        headBack.xRot = 14.0F * RAD + HeadXRot;
        headBack.yRot = yaw * RAD;
        float mouthMov = 0.0F;
        if (openMouthCounter != 0) {
            if (openMouthCounter < 10) {
                mouthMov = 22 + openMouthCounter * 3;
            } else if (openMouthCounter > 20) {
                mouthMov = 22 + (90 - openMouthCounter * 3);
            } else {
                mouthMov = 55.0F;
            }
        }
        lowerJaw.xRot = mouthMov * RAD;
        if (isSaddled) {
            leftHarness.xRot = 25.0F * RAD + headBack.xRot;
            leftHarness.yRot = headBack.yRot;
            rightHarness.xRot = 25.0F * RAD + headBack.xRot;
            rightHarness.yRot = headBack.yRot;
        }
        if (isFlyer) {
            float WingRot = 0.0F;
            if (flapwings) {
                WingRot = Mth.cos(age * 0.3F + 3.141593F) * 1.2F;
            } else {
                WingRot = Mth.cos(walk * 0.5F) * 0.1F;
            }
            if (floating) {
                outerWing.yRot = -0.3228859F + WingRot / 2.0F;
                outerWingR.yRot = 0.3228859F - WingRot / 2.0F;
            } else {
                WingRot = 60.0F * RAD;
                outerWing.yRot = -90.0F * RAD;
                outerWingR.yRot = 90.0F * RAD;
            }
            innerWingR.y = innerWing.y;
            innerWingR.z = innerWing.z;
            outerWing.x = innerWing.x + Mth.cos(WingRot) * 12.0F;
            outerWingR.x = innerWingR.x - Mth.cos(WingRot) * 12.0F;
            midWing.y = midWingR.y = innerWing.y;
            outerWing.y = innerWing.y + Mth.sin(WingRot) * 12.0F;
            outerWingR.y = innerWingR.y + Mth.sin(WingRot) * 12.0F;
            midWing.z = midWingR.z = outerWing.z = outerWingR.z = innerWing.z;
            midWing.zRot = WingRot;
            innerWing.zRot = WingRot;
            outerWing.zRot = WingRot;
            innerWingR.zRot = -WingRot;
            midWingR.zRot = -WingRot;
            outerWingR.zRot = -WingRot;
            if (hasStinger) {
                if (!poisoning) {
                    sTailRoot.xRot = 33.0F * RAD;
                    sTailRoot.y = stingYOffset;
                    sTailRoot.z = stingZOffset;
                    sTail2.xRot = 54.5F * RAD;
                    sTail2.y = stingYOffset;
                    sTail2.z = stingZOffset;
                    sTail3.xRot = 95.1F * RAD;
                    sTail3.y = stingYOffset;
                    sTail3.z = stingZOffset;
                    sTail4.xRot = 141.8F * RAD;
                    sTail4.y = stingYOffset;
                    sTail4.z = stingZOffset;
                    sTail5.xRot = 173.9F * RAD;
                    sTail5.y = stingYOffset;
                    sTail5.z = stingZOffset;
                    stingerLump.xRot = 116.4F * RAD;
                    stingerLump.y = stingYOffset;
                    stingerLump.z = stingZOffset;
                    stinger.xRot = 69.5F * RAD;
                    stinger.y = stingYOffset;
                    stinger.z = stingZOffset;
                } else if (!isSitting) {
                    sTailRoot.xRot = 95.2F * RAD;
                    sTailRoot.y = 14.5F;
                    sTailRoot.z = 2.0F;
                    sTail2.xRot = 128.5F * RAD;
                    sTail2.y = 15.0F;
                    sTail2.z = 4.0F;
                    sTail3.xRot = 169.0F * RAD;
                    sTail3.y = 14.0F;
                    sTail3.z = 3.8F;
                    sTail4.xRot = 177.0F * RAD;
                    sTail4.y = 13.5F;
                    sTail4.z = -8.5F;
                    sTail5.xRot = 180.0F * RAD;
                    sTail5.y = 11.5F;
                    sTail5.z = -17.0F;
                    stingerLump.xRot = 35.4F * RAD;
                    stingerLump.y = -4.0F;
                    stingerLump.z = -28.0F;
                    stinger.xRot = 25.5F * RAD;
                    stinger.y = 4.0F;
                    stinger.z = -29.0F;
                }
            }
        }
    }
}
