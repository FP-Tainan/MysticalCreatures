package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;

/** A pose do MoCModelWere do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class WerewolfModel extends CodedModel {
    private final ModelPart head, nose, snout, teethU, teethL, mouth, lEar, rEar, neck, neck2,
            sideburnL, sideburnR, chest, abdomen, tailA, tailC, tailB, tailD, rLegA, rFoot,
            rLegB, rLegC, lLegB, lFoot, lLegC, lLegA, rArmB, rArmC, lArmB, rHand,
            rArmA, lArmA, lArmC, lHand, rFinger1, rFinger2, rFinger3, rFinger4, rFinger5, lFinger1,
            lFinger2, lFinger3, lFinger4, lFinger5;

    public WerewolfModel(ModelPart root) {
        super(root);
        this.head = this.part("head");
        this.nose = this.part("nose");
        this.snout = this.part("snout");
        this.teethU = this.part("teethU");
        this.teethL = this.part("teethL");
        this.mouth = this.part("mouth");
        this.lEar = this.part("lEar");
        this.rEar = this.part("rEar");
        this.neck = this.part("neck");
        this.neck2 = this.part("neck2");
        this.sideburnL = this.part("sideburnL");
        this.sideburnR = this.part("sideburnR");
        this.chest = this.part("chest");
        this.abdomen = this.part("abdomen");
        this.tailA = this.part("tailA");
        this.tailC = this.part("tailC");
        this.tailB = this.part("tailB");
        this.tailD = this.part("tailD");
        this.rLegA = this.part("rLegA");
        this.rFoot = this.part("rFoot");
        this.rLegB = this.part("rLegB");
        this.rLegC = this.part("rLegC");
        this.lLegB = this.part("lLegB");
        this.lFoot = this.part("lFoot");
        this.lLegC = this.part("lLegC");
        this.lLegA = this.part("lLegA");
        this.rArmB = this.part("rArmB");
        this.rArmC = this.part("rArmC");
        this.lArmB = this.part("lArmB");
        this.rHand = this.part("rHand");
        this.rArmA = this.part("rArmA");
        this.lArmA = this.part("lArmA");
        this.lArmC = this.part("lArmC");
        this.lHand = this.part("lHand");
        this.rFinger1 = this.part("rFinger1");
        this.rFinger2 = this.part("rFinger2");
        this.rFinger3 = this.part("rFinger3");
        this.rFinger4 = this.part("rFinger4");
        this.rFinger5 = this.part("rFinger5");
        this.lFinger1 = this.part("lFinger1");
        this.lFinger2 = this.part("lFinger2");
        this.lFinger3 = this.part("lFinger3");
        this.lFinger4 = this.part("lFinger4");
        this.lFinger5 = this.part("lFinger5");
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        boolean hunched = state.moc.hunched;
        float RLegXRot = Mth.cos(walk * 0.6662F + 3.141593F) * 0.8F * speed;
        float LLegXRot = Mth.cos(walk * 0.6662F) * 0.8F * speed;
        head.yRot = yaw * RAD;
        if (!hunched) {
            head.y = -8.0F;
            head.z = -6.0F;
            head.xRot = pitch * RAD;
            neck.xRot = -34.0F * RAD;
            neck.y = -5.0F;
            neck.z = -2.0F;
            neck2.y = -1.0F;
            neck2.z = -6.0F;
            chest.y = -6.0F;
            chest.z = -2.5F;
            chest.xRot = 36.0F * RAD;
            abdomen.xRot = 15.0F * RAD;
            lLegA.z = 3.0F;
            lArmA.y = -4.0F;
            lArmA.z = -2.0F;
            tailA.y = 9.5F;
            tailA.z = 6.0F;
        } else {
            head.y = 0.0F;
            head.z = -11.0F;
            head.xRot = (15.0F + pitch) * RAD;
            neck.xRot = -10.0F * RAD;
            neck.y = 2.0F;
            neck.z = -6.0F;
            neck2.y = 9.0F;
            neck2.z = -9.0F;
            chest.y = 1.0F;
            chest.z = -7.5F;
            chest.xRot = 60.0F * RAD;
            abdomen.xRot = 75.0F * RAD;
            lLegA.z = 7.0F;
            lArmA.y = 4.5F;
            lArmA.z = -6.0F;
            tailA.y = 7.5F;
            tailA.z = 10.0F;
        }
        nose.y = snout.y = teethU.y = lEar.y = rEar.y = teethL.y = mouth.y = sideburnL.y = sideburnR.y = head.y;
        nose.z = snout.z = teethU.z = lEar.z = rEar.z = teethL.z = mouth.z = sideburnL.z = sideburnR.z = head.z;
        lArmB.y = lArmC.y = lHand.y = lFinger1.y = lFinger2.y = lFinger3.y = lFinger4.y = lFinger5.y = rArmA.y = rArmB.y = lArmA.y;
        rArmC.y = rHand.y = rFinger1.y = rFinger2.y = rFinger3.y = rFinger4.y = rFinger5.y = lArmA.y;
        lArmB.z = lArmC.z = lHand.z = lFinger1.z = lFinger2.z = lFinger3.z = lFinger4.z = lFinger5.z = rArmA.z = rArmB.z = lArmA.z;
        rArmC.z = rHand.z = rFinger1.z = rFinger2.z = rFinger3.z = rFinger4.z = rFinger5.z = lArmA.z;
        rLegA.z = rLegB.z = rLegC.z = rFoot.z = lLegB.z = lLegC.z = lFoot.z = lLegA.z;
        tailB.y = tailA.y;
        tailB.z = tailA.z;
        tailC.y = tailA.y;
        tailC.z = tailA.z;
        tailD.y = tailA.y;
        tailD.z = tailA.z;
        nose.yRot = snout.yRot = teethU.yRot = lEar.yRot = rEar.yRot = teethL.yRot = mouth.yRot = head.yRot;
        teethL.xRot = head.xRot + 2.530727F;
        mouth.xRot = head.xRot + 2.530727F;
        sideburnL.xRot = -0.2094395F + head.xRot;
        sideburnL.yRot = 0.418879F + head.yRot;
        sideburnR.xRot = -0.2094395F + head.xRot;
        sideburnR.yRot = -0.418879F + head.yRot;
        nose.xRot = 0.2792527F + head.xRot;
        snout.xRot = teethU.xRot = lEar.xRot = rEar.xRot = head.xRot;
        rLegA.xRot = -0.8126625F + RLegXRot;
        rLegB.xRot = -0.8445741F + RLegXRot;
        rLegC.xRot = -0.2860688F + RLegXRot;
        rFoot.xRot = RLegXRot;
        lLegA.xRot = -0.8126625F + LLegXRot;
        lLegB.xRot = -0.8445741F + LLegXRot;
        lLegC.xRot = -0.2860688F + LLegXRot;
        lFoot.xRot = LLegXRot;
        rArmA.zRot = -(Mth.cos(age * 0.09F) * 0.05F) + 0.05F;
        lArmA.zRot = Mth.cos(age * 0.09F) * 0.05F - 0.05F;
        rArmA.xRot = LLegXRot;
        lArmA.xRot = RLegXRot;
        rArmB.zRot = 0.3490659F + rArmA.zRot;
        lArmB.zRot = -0.3490659F + lArmA.zRot;
        rArmB.xRot = (float) (Math.PI / 12) + rArmA.xRot;
        lArmB.xRot = (float) (Math.PI / 12) + lArmA.xRot;
        rArmC.zRot = rArmA.zRot;
        lArmC.zRot = lArmA.zRot;
        rArmC.xRot = -0.3490659F + rArmA.xRot;
        lArmC.xRot = -0.3490659F + lArmA.xRot;
        rHand.zRot = rArmA.zRot;
        lHand.zRot = lArmA.zRot;
        rHand.xRot = rArmA.xRot;
        lHand.xRot = lArmA.xRot;
        rFinger1.xRot = rFinger2.xRot = rFinger3.xRot = rFinger4.xRot = rFinger5.xRot = rArmA.xRot;
        lFinger1.xRot = lFinger2.xRot = lFinger3.xRot = lFinger4.xRot = lFinger5.xRot = lArmA.xRot;
        rFinger1.zRot = rFinger2.zRot = rFinger3.zRot = rFinger4.zRot = rFinger5.zRot = rArmA.zRot;
        lFinger1.zRot = lFinger2.zRot = lFinger3.zRot = lFinger4.zRot = lFinger5.zRot = lArmA.zRot;
    }
}
