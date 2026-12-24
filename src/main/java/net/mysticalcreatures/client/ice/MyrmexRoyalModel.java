package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelMyrmexRoyal do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MyrmexRoyalModel extends CitadelModel {
    private final ModelPart Body2, legTopR1_1, legMidR1_1, legBottomR1_1, Body4, Neck1, HeadBase, MandibleR, legTopR2, legMidR2, wingL2, wingL,
            Body5, Tail1, Tail2, legTopR3_1, legTopR3, legMidR3, MandibleL, legTopR1, wingR, wingR2, legBottomR3, legMidR1, legBottomR1, legTopR2_1,
            legMidR2_1, legBottomR2_1, legMidR3_1, legBottomR2, legBottomR3_1, Stinger;

    public MyrmexRoyalModel(ModelPart root) {
        super(root, "ice_myrmex_royal");
        Body2 = part("Body2");
        legTopR1_1 = part("legTopR1_1");
        legMidR1_1 = part("legMidR1_1");
        legBottomR1_1 = part("legBottomR1_1");
        Body4 = part("Body4");
        Neck1 = part("Neck1");
        HeadBase = part("HeadBase");
        MandibleR = part("MandibleR");
        legTopR2 = part("legTopR2");
        legMidR2 = part("legMidR2");
        wingL2 = part("wingL2");
        wingL = part("wingL");
        Body5 = part("Body5");
        Tail1 = part("Tail1");
        Tail2 = part("Tail2");
        legTopR3_1 = part("legTopR3_1");
        legTopR3 = part("legTopR3");
        legMidR3 = part("legMidR3");
        MandibleL = part("MandibleL");
        legTopR1 = part("legTopR1");
        wingR = part("wingR");
        wingR2 = part("wingR2");
        legBottomR3 = part("legBottomR3");
        legMidR1 = part("legMidR1");
        legBottomR1 = part("legBottomR1");
        legTopR2_1 = part("legTopR2_1");
        legMidR2_1 = part("legMidR2_1");
        legBottomR2_1 = part("legBottomR2_1");
        legMidR3_1 = part("legMidR3_1");
        legBottomR2 = part("legBottomR2");
        legBottomR3_1 = part("legBottomR3_1");
        Stinger = part("Stinger");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("bite");
        keys("sting");
        ModelPart[] GASTER = {Body4, Body5, Tail1, Tail2, Stinger};
        ModelPart[] NECK = {Neck1, HeadBase};
        ModelPart[] LEGR1 = {legTopR1, legMidR1, legBottomR1};
        ModelPart[] LEGR2 = {legTopR2, legMidR2, legBottomR2};
        ModelPart[] LEGR3 = {legTopR3, legMidR3, legBottomR3};
        ModelPart[] LEGL1 = {legTopR1_1, legMidR1_1, legBottomR1_1};
        ModelPart[] LEGL2 = {legTopR2_1, legMidR2_1, legBottomR2_1};
        ModelPart[] LEGL3 = {legTopR3_1, legMidR3_1, legBottomR3_1};
        ModelPart[] LEFT_WINGS = {wingL, wingL2};
        ModelPart[] RIGHT_WINGS = {wingR, wingR2};
        float speed_walk = 0.9F;
        float speed_idle = 0.05F;
        float degree_walk = 0.3F;
        float degree_idle = 0.25F;
        float speed_fly = 1.1F;
        float degree_fly = 1.0F;
        if (!ice.carrying) {
            faceTarget(yaw, pitch, 2.0F, NECK);
        }
        chainWave(GASTER, speed_idle, degree_idle * 0.25F, 0.0, age, 1.0F);
        chainWave(NECK, speed_idle, degree_idle * -0.15F, 2.0, age, 1.0F);
        swing(MandibleR, speed_idle * 2.0F, degree_idle * -0.75F, false, 1.0F, 0.2F, age, 1.0F);
        swing(MandibleL, speed_idle * 2.0F, degree_idle * -0.75F, true, 1.0F, 0.2F, age, 1.0F);
        if (ice.flying && !ice.onGround) {
            chainWave(LEFT_WINGS, speed_fly, degree_fly * 0.75F, 2.0, age, 1.0F);
            chainWave(RIGHT_WINGS, speed_fly, degree_fly * 0.75F, 2.0, age, 1.0F);
            bob(Body2, speed_fly, degree_fly * 10.0F, false, 0.0F, 0.0F);
        } else {
            animateLeg(LEGR1, speed_walk, degree_walk, false, 0.0F, 1.0F, f, f1);
            animateLeg(LEGR3, speed_walk, degree_walk, false, 0.0F, 1.0F, f, f1);
            animateLeg(LEGR2, speed_walk, degree_walk, true, 0.0F, 1.0F, f, f1);
            animateLeg(LEGL1, speed_walk, degree_walk, false, 1.0F, -1.0F, f, f1);
            animateLeg(LEGL3, speed_walk, degree_walk, false, 1.0F, -1.0F, f, f1);
            animateLeg(LEGL2, speed_walk, degree_walk, true, 1.0F, -1.0F, f, f1);
        }
        lean("fly", ice.lean(Lean.FLY), 20.0F);
    }

    private static void animateLeg(ModelPart[] models, float speed, float degree, boolean reverse, float offset, float weight, float f, float f1) {
        flap(models[0], speed, degree * 0.4F, reverse, offset, weight * 0.2F, f, f1);
        flap(models[1], speed, degree * 2.0F, reverse, offset, weight * -0.4F, f, f1);
        flap(models[1], speed, -degree * 1.2F, reverse, offset, weight * 0.5F, f, f1);
        walk(models[0], speed, degree, reverse, offset, 0.0F, f, f1);
    }
}
