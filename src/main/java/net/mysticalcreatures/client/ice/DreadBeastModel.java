package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;

/** A pose do ModelDreadBeast do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class DreadBeastModel extends CitadelModel {
    private final ModelPart Body, Neck1, HeadBase, LegL1, BackLegR1, LegR1, Tail, LegR2, pelt_2, BackLegR2, pelt_3, BackLegL1, BackLegL2, Jaw, Tail2,
            LegL2, pelt, Tail3, pelt_4, pelt_1;

    public DreadBeastModel(ModelPart root) {
        super(root, "ice_dread_beast");
        Body = part("Body");
        Neck1 = part("Neck1");
        HeadBase = part("HeadBase");
        LegL1 = part("LegL1");
        BackLegR1 = part("BackLegR1");
        LegR1 = part("LegR1");
        Tail = part("Tail");
        LegR2 = part("LegR2");
        pelt_2 = part("pelt_2");
        BackLegR2 = part("BackLegR2");
        pelt_3 = part("pelt_3");
        BackLegL1 = part("BackLegL1");
        BackLegL2 = part("BackLegL2");
        Jaw = part("Jaw");
        Tail2 = part("Tail2");
        LegL2 = part("LegL2");
        pelt = part("pelt");
        Tail3 = part("Tail3");
        pelt_4 = part("pelt_4");
        pelt_1 = part("pelt_1");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("bite");
        keys("spawn");
        float speed_walk = 0.45F;
        float speed_idle = 0.05F;
        float degree_walk = 1.0F;
        float degree_idle = 0.5F;
        ModelPart[] NECK = {Neck1, HeadBase};
        ModelPart[] TAIL = {Tail, Tail2, Tail3};
        chainWave(NECK, speed_idle, degree_idle * 0.15F, -1.0, age, 1.0F);
        walk(Jaw, speed_idle, degree_idle * 0.35F, true, 1.0F, -0.1F, age, 1.0F);
        walk(pelt, speed_idle, degree_idle * 0.2F, false, 3.0F, -0.1F, age, 1.0F);
        walk(pelt_1, speed_idle, degree_idle * 0.2F, false, 3.0F, -0.1F, age, 1.0F);
        walk(pelt_2, speed_idle, degree_idle * 0.2F, false, 3.0F, -0.1F, age, 1.0F);
        walk(pelt_3, speed_idle, degree_idle * 0.2F, false, 3.0F, -0.1F, age, 1.0F);
        walk(pelt_4, speed_idle, degree_idle * 0.2F, false, 3.0F, -0.1F, age, 1.0F);
        chainSwing(TAIL, speed_idle, degree_idle * 0.75F, -2.0, age, 1.0F);
        chainWave(TAIL, speed_idle, degree_idle * 0.15F, 0.0, age, 1.0F);
        chainWave(NECK, speed_walk, degree_walk * 0.15F, -1.0, f, f1);
        chainWave(TAIL, speed_walk, degree_walk * 0.15F, 2.0, f, f1);
        bob(Body, speed_walk, degree_walk * 1.15F, false, f, f1);
        walk(BackLegR1, speed_walk, degree_walk * -0.75F, true, 0.0F, 0.0F, f, f1);
        walk(BackLegL1, speed_walk, degree_walk * -0.75F, true, 0.0F, 0.0F, f, f1);
        walk(BackLegR2, speed_walk, degree_walk * -0.5F, true, 1.0F, 0.3F, f, f1);
        walk(BackLegL2, speed_walk, degree_walk * -0.5F, true, 1.0F, 0.3F, f, f1);
        walk(LegR1, speed_walk, degree_walk * -0.75F, false, 0.0F, 0.0F, f, f1);
        walk(LegL1, speed_walk, degree_walk * -0.75F, false, 0.0F, 0.0F, f, f1);
        walk(LegR2, speed_walk, degree_walk * -0.5F, false, -1.0F, 0.3F, f, f1);
        walk(LegL2, speed_walk, degree_walk * -0.5F, false, -1.0F, 0.3F, f, f1);
        float f12 = Math.min(-0.95609134F + f1, (float) Math.toRadians(-20.0));
        Tail.xRot = f12;
    }

}
