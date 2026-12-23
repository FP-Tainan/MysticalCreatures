package net.mysticalcreatures.client.moc;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.moc.MocLook;

/** A pose do MoCModelScorpion do original, traduzida por tools/ModelRendererJava.js e acertada à mão. */
public final class ScorpionModel extends CodedModel {
    private final ModelPart mouthL, mouthR, body, tail1, tail2, tail3, tail4, tail5, sting1, sting2,
            lArm1, lArm2, lArm3, lArm4, rArm1, rArm2, rArm3, rArm4, leg1A, leg1B,
            leg1C, leg2A, leg2B, leg2C, leg3A, leg3B, leg3C, leg4A, leg4B, leg4C,
            leg5A, leg5B, leg5C, leg6A, leg6B, leg6C, leg7A, leg7B, leg7C, leg8A,
            leg8B, leg8C, baby1, baby2, baby3, baby4, baby5;
    private final ModelPart[] babiesOnBack;

    public ScorpionModel(ModelPart root) {
        super(root);
        this.mouthL = this.part("mouthL");
        this.mouthR = this.part("mouthR");
        this.body = this.part("body");
        this.tail1 = this.part("tail1");
        this.tail2 = this.part("tail2");
        this.tail3 = this.part("tail3");
        this.tail4 = this.part("tail4");
        this.tail5 = this.part("tail5");
        this.sting1 = this.part("sting1");
        this.sting2 = this.part("sting2");
        this.lArm1 = this.part("lArm1");
        this.lArm2 = this.part("lArm2");
        this.lArm3 = this.part("lArm3");
        this.lArm4 = this.part("lArm4");
        this.rArm1 = this.part("rArm1");
        this.rArm2 = this.part("rArm2");
        this.rArm3 = this.part("rArm3");
        this.rArm4 = this.part("rArm4");
        this.leg1A = this.part("leg1A");
        this.leg1B = this.part("leg1B");
        this.leg1C = this.part("leg1C");
        this.leg2A = this.part("leg2A");
        this.leg2B = this.part("leg2B");
        this.leg2C = this.part("leg2C");
        this.leg3A = this.part("leg3A");
        this.leg3B = this.part("leg3B");
        this.leg3C = this.part("leg3C");
        this.leg4A = this.part("leg4A");
        this.leg4B = this.part("leg4B");
        this.leg4C = this.part("leg4C");
        this.leg5A = this.part("leg5A");
        this.leg5B = this.part("leg5B");
        this.leg5C = this.part("leg5C");
        this.leg6A = this.part("leg6A");
        this.leg6B = this.part("leg6B");
        this.leg6C = this.part("leg6C");
        this.leg7A = this.part("leg7A");
        this.leg7B = this.part("leg7B");
        this.leg7C = this.part("leg7C");
        this.leg8A = this.part("leg8A");
        this.leg8B = this.part("leg8B");
        this.leg8C = this.part("leg8C");
        this.baby1 = this.part("baby1");
        this.baby2 = this.part("baby2");
        this.baby3 = this.part("baby3");
        this.baby4 = this.part("baby4");
        this.baby5 = this.part("baby5");
        this.babiesOnBack = this.parts("baby1", "baby2", "baby3", "baby4", "baby5");
    }

    @Override
    protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        MocLook moc = state.moc;
        boolean poisoning = moc.poison != 0, isTalking = moc.mouth != 0, babies = moc.babies, sitting = moc.sitting;
        int attacking = moc.arm;
        show(babies, this.babiesOnBack);
        if (!poisoning) {
            body.xRot = 5.0F * RAD;
            tail1.xRot = 35.0F * RAD;
            tail1.y = 16.0F;
            tail1.z = 12.0F;
            tail2.xRot = 65.0F * RAD;
            tail2.y = 13.0F;
            tail2.z = 16.5F;
            tail3.xRot = 90.0F * RAD;
            tail3.y = 8.0F;
            tail3.z = 18.5F;
            tail4.xRot = 143.0F * RAD;
            tail4.y = 3.0F;
            tail4.z = 18.0F;
            tail5.xRot = 175.0F * RAD;
            tail5.y = -0.2F;
            tail5.z = 14.0F;
            sting1.xRot = 24.0F * RAD;
            sting1.y = -1.0F;
            sting1.z = 7.0F;
            sting2.xRot = -12.0F * RAD;
            sting2.y = 2.6F;
            sting2.z = 8.8F;
        } else {
            body.xRot = 50.0F * RAD;
            tail1.xRot = 100.0F * RAD;
            tail1.y = 9.0F;
            tail1.z = 10.0F;
            tail2.xRot = 160.0F * RAD;
            tail2.y = 3.0F;
            tail2.z = 9.5F;
            tail3.xRot = -170.0F * RAD;
            tail3.y = 1.0F;
            tail3.z = 3.5F;
            tail4.xRot = -156.0F * RAD;
            tail4.y = 1.8F;
            tail4.z = -2.0F;
            tail5.xRot = -154.0F * RAD;
            tail5.y = 3.8F;
            tail5.z = -7.0F;
            sting1.xRot = -57.0F * RAD;
            sting1.y = 6.0F;
            sting1.z = -12.0F;
            sting2.xRot = -93.7F * RAD;
            sting2.y = 8.0F;
            sting2.z = -15.2F;
        }
        float MouthRot = 0.0F;
        if (isTalking) {
            MouthRot = Mth.cos(age * 1.1F) * 0.2F;
        }
        mouthR.yRot = 22.0F * RAD + MouthRot;
        mouthL.yRot = -22.0F * RAD - MouthRot;
        lArm1.xRot = -20.0F * RAD;
        lArm2.x = 10.0F;
        lArm2.y = 14.0F;
        lArm2.z = -6.0F;
        lArm3.x = 12.0F;
        lArm3.y = 15.0F;
        lArm3.z = -11.0F;
        lArm4.x = 11.0F;
        lArm4.y = 15.0F;
        lArm4.z = -11.0F;
        lArm4.yRot = 0.0F;
        rArm1.xRot = -20.0F * RAD;
        rArm2.x = -10.0F;
        rArm2.y = 14.0F;
        rArm2.z = -6.0F;
        rArm3.x = -12.0F;
        rArm3.y = 15.0F;
        rArm3.z = -11.0F;
        rArm4.x = -11.0F;
        rArm4.y = 15.0F;
        rArm4.z = -11.0F;
        rArm4.yRot = 0.0F;
        if (attacking == 0) {
            float lHand = 0.0F;
            float f2a = age % 100.0F;
            if (f2a > 0.0F & f2a < 20.0F) {
                lHand = f2a * RAD;
            }
            lArm3.yRot = 9.0F * RAD - lHand;
            lArm4.yRot = lHand;
            float RHand = 0.0F;
            float f2b = age % 75.0F;
            if (f2b > 30.0F & f2b < 50.0F) {
                RHand = (f2b - 29.0F) * RAD;
            }
            rArm3.yRot = -9.0F * RAD + RHand;
            rArm4.yRot = -RHand;
        } else {
            if (attacking > 0 && attacking < 5) {
                lArm1.xRot = 50.0F * RAD;
                lArm2.x = 8.0F;
                lArm2.y = 15.0F;
                lArm2.z = -13.0F;
                lArm3.x = 10.0F;
                lArm3.y = 16.0F;
                lArm3.z = -18.0F;
                lArm4.x = 9.0F;
                lArm4.y = 16.0F;
                lArm4.z = -18.0F;
                lArm4.yRot = 40.0F * RAD;
            }
            if (attacking >= 5 && attacking < 10) {
                lArm1.xRot = 70.0F * RAD;
                lArm2.x = 7.0F;
                lArm2.y = 16.0F;
                lArm2.z = -14.0F;
                lArm3.x = 9.0F;
                lArm3.y = 17.0F;
                lArm3.z = -19.0F;
                lArm4.x = 8.0F;
                lArm4.y = 17.0F;
                lArm4.z = -19.0F;
                lArm4.yRot = 0.0F;
            }
            if (attacking >= 10 && attacking < 15) {
                rArm1.xRot = 50.0F * RAD;
                rArm2.x = -8.0F;
                rArm2.y = 15.0F;
                rArm2.z = -13.0F;
                rArm3.x = -10.0F;
                rArm3.y = 16.0F;
                rArm3.z = -18.0F;
                rArm4.x = -9.0F;
                rArm4.y = 16.0F;
                rArm4.z = -18.0F;
                rArm4.yRot = -40.0F * RAD;
            }
            if (attacking >= 15 && attacking < 20) {
                rArm1.xRot = 70.0F * RAD;
                rArm2.x = -7.0F;
                rArm2.y = 16.0F;
                rArm2.z = -14.0F;
                rArm3.x = -9.0F;
                rArm3.y = 17.0F;
                rArm3.z = -19.0F;
                rArm4.x = -8.0F;
                rArm4.y = 17.0F;
                rArm4.z = -19.0F;
                rArm4.yRot = 0.0F;
            }
        }
        if (babies) {
            float fmov = age % 100.0F;
            float fb1 = 0.0F;
            float fb2 = 142.0F * RAD;
            float fb3 = 49.0F * RAD;
            float fb4 = 155.0F * RAD;
            float fb5 = -68.0F * RAD;
            if (fmov > 0.0F && fmov < 20.0F) {
                fb2 -= Mth.cos(age * 0.8F) * 0.3F;
                fb3 -= Mth.cos(age * 0.6F) * 0.2F;
                fb1 += Mth.cos(age * 0.4F) * 0.4F;
                fb5 += Mth.cos(age * 0.7F) * 0.5F;
            }
            if (fmov > 30.0F && fmov < 50.0F) {
                fb4 -= Mth.cos(age * 0.8F) * 0.4F;
                fb1 += Mth.cos(age * 0.7F) * 0.1F;
                fb3 -= Mth.cos(age * 0.6F) * 0.2F;
            }
            if (fmov > 80.0F) {
                fb5 += Mth.cos(age * 0.2F) * 0.4F;
                fb2 -= Mth.cos(age * 0.6F) * 0.3F;
                fb4 -= Mth.cos(age * 0.4F) * 0.2F;
            }
            baby1.yRot = fb1;
            baby2.yRot = fb2;
            baby3.yRot = fb3;
            baby4.yRot = fb4;
            baby5.yRot = fb5;
        }
        float f9 = -(Mth.cos(walk * 0.6662F * 2.0F + 0.0F) * 0.4F) * speed;
        float f10 = -(Mth.cos(walk * 0.6662F * 2.0F + 3.141593F) * 0.4F) * speed;
        float f11 = -(Mth.cos(walk * 0.6662F * 2.0F + 1.570796F) * 0.4F) * speed;
        float f12 = -(Mth.cos(walk * 0.6662F * 2.0F + (float) (Math.PI * 3.0 / 2.0)) * 0.4F) * speed;
        float f13 = Math.abs(Mth.sin(walk * 0.6662F + 0.0F) * 0.4F) * speed;
        float f14 = Math.abs(Mth.sin(walk * 0.6662F + 3.141593F) * 0.4F) * speed;
        float f15 = Math.abs(Mth.sin(walk * 0.6662F + 1.570796F) * 0.4F) * speed;
        float f16 = Math.abs(Mth.sin(walk * 0.6662F + (float) (Math.PI * 3.0 / 2.0)) * 0.4F) * speed;
        if (sitting) {
            leg1A.xRot = -10.0F * RAD;
            leg1A.zRot = 35.0F * RAD;
            leg1B.zRot = 20.0F * RAD;
            leg1C.zRot = 35.0F * RAD;
            leg2A.xRot = -30.0F * RAD;
            leg2A.zRot = 35.0F * RAD;
            leg2B.zRot = 20.0F * RAD;
            leg2C.zRot = 35.0F * RAD;
            leg3A.xRot = -45.0F * RAD;
            leg3A.zRot = 35.0F * RAD;
            leg3B.zRot = 20.0F * RAD;
            leg3C.zRot = 35.0F * RAD;
            leg4A.xRot = -60.0F * RAD;
            leg4A.zRot = 35.0F * RAD;
            leg4B.zRot = 20.0F * RAD;
            leg4C.zRot = 35.0F * RAD;
            leg5A.xRot = -10.0F * RAD;
            leg5A.zRot = -35.0F * RAD;
            leg5B.zRot = -20.0F * RAD;
            leg5C.zRot = -35.0F * RAD;
            leg6A.xRot = -30.0F * RAD;
            leg6A.zRot = -35.0F * RAD;
            leg6B.zRot = -20.0F * RAD;
            leg6C.zRot = -35.0F * RAD;
            leg7A.xRot = -45.0F * RAD;
            leg7A.zRot = -35.0F * RAD;
            leg7B.zRot = -20.0F * RAD;
            leg7C.zRot = -35.0F * RAD;
            leg8A.xRot = -60.0F * RAD;
            leg8A.zRot = -35.0F * RAD;
            leg8B.zRot = -20.0F * RAD;
            leg8C.zRot = -35.0F * RAD;
        } else {
            leg1A.xRot = -10.0F * RAD;
            leg1A.zRot = 75.0F * RAD;
            leg1B.zRot = 60.0F * RAD;
            leg1C.zRot = 75.0F * RAD;
            leg1A.xRot += f9;
            leg1B.xRot = leg1C.xRot = leg1A.xRot;
            leg1A.zRot += f13;
            leg1B.zRot += f13;
            leg1C.zRot += f13;
            leg2A.xRot = -30.0F * RAD;
            leg2A.zRot = 70.0F * RAD;
            leg2B.zRot = 60.0F * RAD;
            leg2C.zRot = 70.0F * RAD;
            leg2A.xRot += f10;
            leg2B.xRot = leg2C.xRot = leg2A.xRot;
            leg2A.zRot += f14;
            leg2B.zRot += f14;
            leg2C.zRot += f14;
            leg3A.xRot = -45.0F * RAD;
            leg3A.zRot = 70.0F * RAD;
            leg3B.zRot = 60.0F * RAD;
            leg3C.zRot = 70.0F * RAD;
            leg3A.xRot += f11;
            leg3B.xRot = leg3C.xRot = leg3A.xRot;
            leg3A.zRot += f15;
            leg3B.zRot += f15;
            leg3C.zRot += f15;
            leg4A.xRot = -60.0F * RAD;
            leg4A.zRot = 70.0F * RAD;
            leg4B.zRot = 60.0F * RAD;
            leg4C.zRot = 70.0F * RAD;
            leg4A.xRot += f12;
            leg4B.xRot = leg4C.xRot = leg4A.xRot;
            leg4A.zRot += f16;
            leg4B.zRot += f16;
            leg4C.zRot += f16;
            leg5A.xRot = -10.0F * RAD;
            leg5A.zRot = -75.0F * RAD;
            leg5B.zRot = -60.0F * RAD;
            leg5C.zRot = -75.0F * RAD;
            leg5A.xRot -= f9;
            leg5B.xRot = leg5C.xRot = leg5A.xRot;
            leg5A.zRot -= f13;
            leg5B.zRot -= f13;
            leg5C.zRot -= f13;
            leg6A.xRot = -30.0F * RAD;
            leg6A.zRot = -70.0F * RAD;
            leg6B.zRot = -60.0F * RAD;
            leg6C.zRot = -70.0F * RAD;
            leg6A.xRot -= f10;
            leg6B.xRot = leg6C.xRot = leg6A.xRot;
            leg6A.zRot -= f14;
            leg6B.zRot -= f14;
            leg6C.zRot -= f14;
            leg7A.xRot = -45.0F * RAD;
            leg7A.zRot = -70.0F * RAD;
            leg7B.zRot = -60.0F * RAD;
            leg7C.zRot = -70.0F * RAD;
            leg7A.xRot -= f11;
            leg7B.xRot = leg7C.xRot = leg7A.xRot;
            leg7A.zRot -= f15;
            leg7B.zRot -= f15;
            leg7C.zRot -= f15;
            leg8A.xRot = -60.0F * RAD;
            leg8A.zRot = -70.0F * RAD;
            leg8B.zRot = -60.0F * RAD;
            leg8C.zRot = -70.0F * RAD;
            leg8A.xRot -= f12;
            leg8B.xRot = leg8C.xRot = leg8A.xRot;
            leg8A.zRot -= f16;
            leg8B.zRot -= f16;
            leg8C.zRot -= f16;
        }
    }
}
