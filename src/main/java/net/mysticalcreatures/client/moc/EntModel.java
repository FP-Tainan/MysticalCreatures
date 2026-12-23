package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;

/** A pose do MoCModelEnt do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class EntModel extends CodedModel {
    private final ModelPart lArm, lWrist, lHand, lFingers, rArm, rWrist, rHand, rFingers, lLeg, lThigh,
            lKnee, lAnkle, lFoot, rLeg, rThigh, rKnee, rAnkle, rFoot, neck, face,
            head, nose, mouth, treeBase, leave1, leave2, leave3, leave4, leave5, leave6,
            leave7, leave8, leave9, leave10, leave11, leave12, leave13, leave14, leave15, leave16;

    public EntModel(ModelPart root) {
        super(root);
        this.lArm = this.part("lArm");
        this.lWrist = this.part("lWrist");
        this.lHand = this.part("lHand");
        this.lFingers = this.part("lFingers");
        this.rArm = this.part("rArm");
        this.rWrist = this.part("rWrist");
        this.rHand = this.part("rHand");
        this.rFingers = this.part("rFingers");
        this.lLeg = this.part("lLeg");
        this.lThigh = this.part("lThigh");
        this.lKnee = this.part("lKnee");
        this.lAnkle = this.part("lAnkle");
        this.lFoot = this.part("lFoot");
        this.rLeg = this.part("rLeg");
        this.rThigh = this.part("rThigh");
        this.rKnee = this.part("rKnee");
        this.rAnkle = this.part("rAnkle");
        this.rFoot = this.part("rFoot");
        this.neck = this.part("neck");
        this.face = this.part("face");
        this.head = this.part("head");
        this.nose = this.part("nose");
        this.mouth = this.part("mouth");
        this.treeBase = this.part("treeBase");
        this.leave1 = this.part("leave1");
        this.leave2 = this.part("leave2");
        this.leave3 = this.part("leave3");
        this.leave4 = this.part("leave4");
        this.leave5 = this.part("leave5");
        this.leave6 = this.part("leave6");
        this.leave7 = this.part("leave7");
        this.leave8 = this.part("leave8");
        this.leave9 = this.part("leave9");
        this.leave10 = this.part("leave10");
        this.leave11 = this.part("leave11");
        this.leave12 = this.part("leave12");
        this.leave13 = this.part("leave13");
        this.leave14 = this.part("leave14");
        this.leave15 = this.part("leave15");
        this.leave16 = this.part("leave16");
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        float RArmXRot = Mth.cos(walk * 0.6662F + (float) Math.PI) * 2.0F * speed * 0.5F;
        float LArmXRot = Mth.cos(walk * 0.6662F) * 2.0F * speed * 0.5F;
        float RLegXRot = Mth.cos(walk * 0.6662F) * 1.0F * speed;
        float LLegXRot = Mth.cos(walk * 0.6662F + (float) Math.PI) * 1.0F * speed;
        lWrist.zRot = Mth.cos(age * 0.09F) * 0.05F - 0.05F;
        lWrist.xRot = LArmXRot;
        rWrist.zRot = -(Mth.cos(age * 0.09F) * 0.05F) + 0.05F;
        rWrist.xRot = RArmXRot;
        lHand.xRot = lFingers.xRot = lArm.xRot = lWrist.xRot;
        lHand.zRot = lFingers.zRot = lWrist.zRot;
        lArm.zRot = -10.0F * RAD + lWrist.zRot;
        rHand.xRot = rFingers.xRot = rArm.xRot = rWrist.xRot;
        rHand.zRot = rFingers.zRot = rWrist.zRot;
        rArm.zRot = 10.0F * RAD + rWrist.zRot;
        rLeg.xRot = RLegXRot;
        lLeg.xRot = LLegXRot;
        lThigh.xRot = lKnee.xRot = lAnkle.xRot = lLeg.xRot;
        rThigh.xRot = rKnee.xRot = rAnkle.xRot = rLeg.xRot;
        lFoot.xRot = 15.0F * RAD + lLeg.xRot;
        rFoot.xRot = 15.0F * RAD + rLeg.xRot;
        neck.yRot = yaw * RAD;
        mouth.yRot = face.yRot = nose.yRot = head.yRot = treeBase.yRot = leave1.yRot = leave2.yRot = leave3.yRot = leave4.yRot = leave5.yRot = leave6.yRot = neck.yRot;
        leave7.yRot = leave8.yRot = leave9.yRot = leave10.yRot = leave11.yRot = leave12.yRot = leave13.yRot = leave14.yRot = leave15.yRot = leave16.yRot = neck.yRot;
    }
}
