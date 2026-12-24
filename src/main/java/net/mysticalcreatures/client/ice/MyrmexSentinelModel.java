package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelMyrmexSentinel do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MyrmexSentinelModel extends CitadelModel {
    private final ModelPart Body2, Neck1, HeadBase, MandibleR, legTopR2_1, MandibleL, legTopR1, legTopR1_1, legMidR1_1, legBottomR1_1, legTopR3,
            legMidR3, legBottomR3, legTopR3_1, legMidR3_1, legBottomR3_1, Tail1, Tail2, Tail3, Tail4, Tail5, Tail6, legMidR1, legMidR2_1,
            legBottomR2_1, Tail7, legBottomR1, Tail8, Tail9, Stinger, legTopR2, legMidR2, legBottomR2;

    public MyrmexSentinelModel(ModelPart root) {
        super(root, "ice_myrmex_sentinel");
        Body2 = part("Body2");
        Neck1 = part("Neck1");
        HeadBase = part("HeadBase");
        MandibleR = part("MandibleR");
        legTopR2_1 = part("legTopR2_1");
        MandibleL = part("MandibleL");
        legTopR1 = part("legTopR1");
        legTopR1_1 = part("legTopR1_1");
        legMidR1_1 = part("legMidR1_1");
        legBottomR1_1 = part("legBottomR1_1");
        legTopR3 = part("legTopR3");
        legMidR3 = part("legMidR3");
        legBottomR3 = part("legBottomR3");
        legTopR3_1 = part("legTopR3_1");
        legMidR3_1 = part("legMidR3_1");
        legBottomR3_1 = part("legBottomR3_1");
        Tail1 = part("Tail1");
        Tail2 = part("Tail2");
        Tail3 = part("Tail3");
        Tail4 = part("Tail4");
        Tail5 = part("Tail5");
        Tail6 = part("Tail6");
        legMidR1 = part("legMidR1");
        legMidR2_1 = part("legMidR2_1");
        legBottomR2_1 = part("legBottomR2_1");
        Tail7 = part("Tail7");
        legBottomR1 = part("legBottomR1");
        Tail8 = part("Tail8");
        Tail9 = part("Tail9");
        Stinger = part("Stinger");
        legTopR2 = part("legTopR2");
        legMidR2 = part("legMidR2");
        legBottomR2 = part("legBottomR2");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("grab");
        keys("sting");
        keys("nibble");
        keys("slash");
        ModelPart[] TAIL = {
            Tail1, Tail2, Tail3, Tail4, Tail5, Tail6, Tail7, Tail8, Tail9, Stinger
        };
        ModelPart[] NECK = {Neck1, HeadBase};
        ModelPart[] ARML1 = {legTopR1, legMidR1, legBottomR1};
        ModelPart[] LEGR2 = {legTopR2, legMidR2, legBottomR2};
        ModelPart[] LEGR3 = {legTopR3, legMidR3, legBottomR3};
        ModelPart[] ARMR1 = {legTopR1_1, legMidR1_1, legBottomR1_1};
        ModelPart[] LEGL2 = {legTopR2_1, legMidR2_1, legBottomR2_1};
        ModelPart[] LEGL3 = {legTopR3_1, legMidR3_1, legBottomR3_1};
        float speed_walk = 0.9F;
        float speed_idle = ice.hiding ? 0.015F : 0.035F;
        float degree_walk = 0.5F;
        float degree_idle = ice.hiding ? 0.1F : 0.25F;
        if (!ice.carrying) {
            faceTarget(yaw, pitch, 2.0F, NECK);
        }
        chainWave(TAIL, speed_idle, degree_idle * 0.15F, 0.0, age, 1.0F);
        chainWave(NECK, speed_idle, degree_idle * -0.15F, 2.0, age, 1.0F);
        swing(MandibleR, speed_idle * 2.0F, degree_idle * -0.75F, false, 1.0F, 0.2F, age, 1.0F);
        swing(MandibleL, speed_idle * 2.0F, degree_idle * -0.75F, true, 1.0F, 0.2F, age, 1.0F);
        animateLeg(LEGR3, speed_walk, degree_walk, false, 0.0F, 1.0F, f, f1);
        animateLeg(LEGR2, speed_walk, degree_walk, true, 0.0F, 1.0F, f, f1);
        animateLeg(LEGL3, speed_walk, degree_walk, false, 1.0F, -1.0F, f, f1);
        animateLeg(LEGL2, speed_walk, degree_walk, true, 1.0F, -1.0F, f, f1);
        bob(Body2, speed_walk, degree_walk, false, f, f1);
        chainWave(ARML1, speed_idle, degree_idle * -0.25F, 0.0, age, 1.0F);
        chainWave(ARMR1, speed_idle, degree_idle * -0.25F, 0.0, age, 1.0F);
        lean("holding", ice.lean(Lean.STARE), 20.0F);
        lean("hiding", ice.lean(Lean.GROUND), 20.0F);
    }

    private static void animateLeg(ModelPart[] models, float speed, float degree, boolean reverse, float offset, float weight, float f, float f1) {
        flap(models[0], speed, degree * 0.4F, reverse, offset, weight * 0.2F, f, f1);
        flap(models[1], speed, degree * 2.0F, reverse, offset, weight * -0.4F, f, f1);
        flap(models[1], speed, -degree * 1.2F, reverse, offset, weight * 0.5F, f, f1);
        walk(models[0], speed, degree, reverse, offset, 0.0F, f, f1);
    }
}
