package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A pose do ModelDreadScuttler do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class DreadScuttlerModel extends CitadelModel {
    private final ModelPart legTopR1, legTopR2_1, legMidR2_1, Neck1, HeadBase, palpTopL1, palpMidL1, legTopR2, legMidR2, legBottomR2, palpTopR1,
            palpMidR1, legTopR3_1, legMidR3_1, legMidR1_1, legTopR1_1, legMidR1_2, legBottomR1_1, legTopR3, legMidR3, legBottomR3, Body4, Body5,
            Tail1, legBottomR3_1, legBottomR1, Tail2, legBottomR2_1;

    public DreadScuttlerModel(ModelPart root) {
        super(root, "ice_dread_scuttler");
        legTopR1 = part("legTopR1");
        legTopR2_1 = part("legTopR2_1");
        legMidR2_1 = part("legMidR2_1");
        Neck1 = part("Neck1");
        HeadBase = part("HeadBase");
        palpTopL1 = part("palpTopL1");
        palpMidL1 = part("palpMidL1");
        legTopR2 = part("legTopR2");
        legMidR2 = part("legMidR2");
        legBottomR2 = part("legBottomR2");
        palpTopR1 = part("palpTopR1");
        palpMidR1 = part("palpMidR1");
        legTopR3_1 = part("legTopR3_1");
        legMidR3_1 = part("legMidR3_1");
        legMidR1_1 = part("legMidR1_1");
        legTopR1_1 = part("legTopR1_1");
        legMidR1_2 = part("legMidR1_2");
        legBottomR1_1 = part("legBottomR1_1");
        legTopR3 = part("legTopR3");
        legMidR3 = part("legMidR3");
        legBottomR3 = part("legBottomR3");
        Body4 = part("Body4");
        Body5 = part("Body5");
        Tail1 = part("Tail1");
        legBottomR3_1 = part("legBottomR3_1");
        legBottomR1 = part("legBottomR1");
        Tail2 = part("Tail2");
        legBottomR2_1 = part("legBottomR2_1");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("bite");
        keys("spawn");
        float speed_idle = 0.05F;
        float degree_idle = 0.5F;
        float speed_walk = 0.9F;
        float degree_walk = 0.3F;
        ModelPart[] GASTER = {Body4, Body5, Tail1, Tail2};
        ModelPart[] NECK = {Neck1, HeadBase};
        ModelPart[] LEGR1 = {legTopR1, legMidR1_2, legBottomR1};
        ModelPart[] LEGR2 = {legTopR2, legMidR2, legBottomR2};
        ModelPart[] LEGR3 = {legTopR3, legMidR3, legBottomR3};
        ModelPart[] LEGL1 = {legTopR1_1, legMidR1_1, legBottomR1_1};
        ModelPart[] LEGL2 = {legTopR2_1, legMidR2_1, legBottomR2_1};
        ModelPart[] LEGL3 = {legTopR3_1, legMidR3_1, legBottomR3_1};
        chainWave(GASTER, speed_idle, degree_idle * 0.25F, 0.0, age, 1.0F);
        chainWave(NECK, speed_idle, degree_idle * -0.15F, 2.0, age, 1.0F);
        swing(palpTopR1, speed_idle * 2.0F, degree_idle * -0.5F, false, 1.0F, 0.2F, age, 1.0F);
        swing(palpTopL1, speed_idle * 2.0F, degree_idle * -0.5F, true, 1.0F, 0.2F, age, 1.0F);
        walk(palpTopR1, speed_idle * 2.0F, degree_idle * -0.5F, true, 1.0F, 0.2F, age, 1.0F);
        walk(palpTopL1, speed_idle * 2.0F, degree_idle * -0.5F, true, 1.0F, 0.2F, age, 1.0F);
        walk(palpMidR1, speed_idle * 2.0F, degree_idle * -0.5F, true, 1.0F, 0.2F, age, 1.0F);
        walk(palpMidL1, speed_idle * 2.0F, degree_idle * -0.5F, true, 1.0F, 0.2F, age, 1.0F);
        if (look.anim == MowzAnim.DREAD_SPAWN && look.tick < 39) {
            f = age;
            f1 = 1.0F;
        }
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
}
