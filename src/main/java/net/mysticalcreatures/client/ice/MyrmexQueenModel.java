package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A pose do ModelMyrmexQueen do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MyrmexQueenModel extends CitadelModel {
    private final ModelPart Body4, Body5, Body5_box, Tail1, Tail1_box, Tail2, Tail2_box, Tail3, Tail3_box, Neck1, HeadBase, legTopR3_1, legMidR3_1,
            legBottomR3_1, Stinger, legTopR2_1, legTopR1_1, legMidR1_1, legBottomR1_1, legTopR1, legMidR1, MandibleL, legTopR2, legMidR2,
            legBottomR2, legTopR3, legMidR3, legMidR2_1, legBottomR2_1, legBottomR1, legBottomR3, MandibleR;

    public MyrmexQueenModel(ModelPart root) {
        super(root, "ice_myrmex_queen");
        Body4 = part("Body4");
        Body5 = part("Body5");
        Body5_box = part("Body5_box");
        Tail1 = part("Tail1");
        Tail1_box = part("Tail1_box");
        Tail2 = part("Tail2");
        Tail2_box = part("Tail2_box");
        Tail3 = part("Tail3");
        Tail3_box = part("Tail3_box");
        Neck1 = part("Neck1");
        HeadBase = part("HeadBase");
        legTopR3_1 = part("legTopR3_1");
        legMidR3_1 = part("legMidR3_1");
        legBottomR3_1 = part("legBottomR3_1");
        Stinger = part("Stinger");
        legTopR2_1 = part("legTopR2_1");
        legTopR1_1 = part("legTopR1_1");
        legMidR1_1 = part("legMidR1_1");
        legBottomR1_1 = part("legBottomR1_1");
        legTopR1 = part("legTopR1");
        legMidR1 = part("legMidR1");
        MandibleL = part("MandibleL");
        legTopR2 = part("legTopR2");
        legMidR2 = part("legMidR2");
        legBottomR2 = part("legBottomR2");
        legTopR3 = part("legTopR3");
        legMidR3 = part("legMidR3");
        legMidR2_1 = part("legMidR2_1");
        legBottomR2_1 = part("legBottomR2_1");
        legBottomR1 = part("legBottomR1");
        legBottomR3 = part("legBottomR3");
        MandibleR = part("MandibleR");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("dignest");
        keys("bite");
        keys("sting");
        // a barriga incha em onda quando ela põe um ovo; fora disso, respira
        boolean laying = look.anim == MowzAnim.MYRMEX_EGG;
        float swell = Math.clamp(look.tick, 0, 20) / 20.0F * Mth.PI;
        increaseScale(Body5_box, laying ? 0.5F * Math.abs(Mth.sin(swell + 0.5F)) : 0.0F);
        increaseScale(Tail1_box, laying ? 0.75F * Math.abs(Mth.sin(swell)) : -0.05F + 0.2F * Math.abs(Mth.sin(age * 0.15F + 1.0F)));
        increaseScale(Tail2_box, laying ? 0.75F * Math.abs(Mth.sin(swell - 0.5F)) : -0.05F + 0.2F * Math.abs(Mth.sin(age * 0.15F + 0.5F)));
        float last = laying ? 0.75F * Math.abs(Mth.sin(swell - 1.0F)) : -0.05F + 0.2F * Math.abs(Mth.sin(age * 0.15F));
        increaseScale(Tail3_box, last);
        Stinger.z += (laying ? 13.0F : 20.0F) * last;
        ModelPart[] GASTER = {Body4, Body5, Tail1, Tail2, Tail3, Stinger};
        ModelPart[] NECK = {Neck1, HeadBase};
        ModelPart[] LEGR1 = {legTopR1, legMidR1, legBottomR1};
        ModelPart[] LEGR2 = {legTopR2, legMidR2, legBottomR2};
        ModelPart[] LEGR3 = {legTopR3, legMidR3, legBottomR3};
        ModelPart[] LEGL1 = {legTopR1_1, legMidR1_1, legBottomR1_1};
        ModelPart[] LEGL2 = {legTopR2_1, legMidR2_1, legBottomR2_1};
        ModelPart[] LEGL3 = {legTopR3_1, legMidR3_1, legBottomR3_1};
        float speed_walk = 1.8F;
        float speed_idle = 0.05F;
        float degree_walk = 0.7F;
        float degree_idle = 0.15F;
        if (look.anim == MowzAnim.MYRMEX_DIGNEST) {
            animateLeg(LEGR1, speed_walk * 0.5F, degree_walk * 0.5F, false, 0.0F, 1.0F, age, 1.0F);
            animateLeg(LEGR3, speed_walk * 0.5F, degree_walk * 0.5F, false, 0.0F, 1.0F, age, 1.0F);
            animateLeg(LEGR2, speed_walk * 0.5F, degree_walk * 0.5F, true, 0.0F, 1.0F, age, 1.0F);
            animateLeg(LEGL1, speed_walk * 0.5F, degree_walk * 0.5F, false, 1.0F, -1.0F, age, 1.0F);
            animateLeg(LEGL3, speed_walk * 0.5F, degree_walk * 0.5F, false, 1.0F, -1.0F, age, 1.0F);
            animateLeg(LEGL2, speed_walk * 0.5F, degree_walk * 0.5F, true, 1.0F, -1.0F, age, 1.0F);
        }
        if (!ice.carrying) {
            faceTarget(yaw, pitch, 2.0F, NECK);
        }
        chainWave(GASTER, speed_idle, degree_idle * 0.15F, 0.0, age, 1.0F);
        chainWave(NECK, speed_idle, degree_idle * -0.15F, 2.0, age, 1.0F);
        swing(MandibleR, speed_idle * 2.0F, degree_idle * -0.75F, false, 1.0F, 0.2F, age, 1.0F);
        swing(MandibleL, speed_idle * 2.0F, degree_idle * -0.75F, true, 1.0F, 0.2F, age, 1.0F);
        animateLeg(LEGR1, speed_walk, degree_walk, false, 0.0F, 1.0F, f, f1);
        animateLeg(LEGR3, speed_walk, degree_walk, false, 0.0F, 1.0F, f, f1);
        animateLeg(LEGR2, speed_walk, degree_walk, true, 0.0F, 1.0F, f, f1);
        animateLeg(LEGL1, speed_walk, degree_walk, false, 1.0F, -1.0F, f, f1);
        animateLeg(LEGL3, speed_walk, degree_walk, false, 1.0F, -1.0F, f, f1);
        animateLeg(LEGL2, speed_walk, degree_walk, true, 1.0F, -1.0F, f, f1);
    }

    private static void animateLeg(ModelPart[] models, float speed, float degree, boolean reverse, float offset, float weight, float f, float f1) {
        flap(models[0], speed, degree * 0.4F, reverse, offset, weight * 0.2F, f, f1);
        flap(models[1], speed, degree * 2.0F, reverse, offset, weight * -0.4F, f, f1);
        flap(models[1], speed, -degree * 1.2F, reverse, offset, weight * 0.5F, f, f1);
        walk(models[0], speed, degree, reverse, offset, 0.0F, f, f1);
    }

    private static void increaseScale(ModelPart box, float more) {
        box.xScale += more;
        box.yScale += more;
        box.zScale += more;
    }
}
