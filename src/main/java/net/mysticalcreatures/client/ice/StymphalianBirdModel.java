package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A pose do ModelStymphalianBird do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class StymphalianBirdModel extends CitadelModel {
    private final ModelPart Body, WingL, WingL2, WingL3, Neck1, Neck2, HeadBase, WingR, WingR2, LowerBody, BackLegR1, BackLegR2, ToeL4_1, ToeR2,
            Crest1, Crest2, Crest3, BackLegL1, BackLegL2, WingR3, ToeL1, ToeR3, ToeR1, ToeL2, ToeL3, ToeL4;

    public StymphalianBirdModel(ModelPart root) {
        super(root, "ice_stymphalian_bird");
        Body = part("Body");
        WingL = part("WingL");
        WingL2 = part("WingL2");
        WingL3 = part("WingL3");
        Neck1 = part("Neck1");
        Neck2 = part("Neck2");
        HeadBase = part("HeadBase");
        WingR = part("WingR");
        WingR2 = part("WingR2");
        LowerBody = part("LowerBody");
        BackLegR1 = part("BackLegR1");
        BackLegR2 = part("BackLegR2");
        ToeL4_1 = part("ToeL4_1");
        ToeR2 = part("ToeR2");
        Crest1 = part("Crest1");
        Crest2 = part("Crest2");
        Crest3 = part("Crest3");
        BackLegL1 = part("BackLegL1");
        BackLegL2 = part("BackLegL2");
        WingR3 = part("WingR3");
        ToeL1 = part("ToeL1");
        ToeR3 = part("ToeR3");
        ToeR1 = part("ToeR1");
        ToeL2 = part("ToeL2");
        ToeL3 = part("ToeL3");
        ToeL4 = part("ToeL4");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("peck");
        keys("speak");
        keys("shoot_arrows");
        float speed_walk = 0.3F;
        float speed_idle = 0.05F;
        float speed_fly = 0.4F;
        float degree_walk = 0.4F;
        float degree_idle = 0.5F;
        float degree_fly = 0.7F;
        ModelPart[] NECK = {Neck1, Neck2, HeadBase};
        ModelPart[] FEATHERS = {Crest1, Crest2, Crest3};
        ModelPart[] WING_LEFT = {WingL, WingL2, WingL3};
        ModelPart[] WING_RIGHT = {WingR, WingR2, WingR3};
        faceTarget(yaw, pitch, 2.0F, HeadBase);
        faceTarget(yaw, pitch, 2.0F, Neck2);
        if (ice.lean(Lean.FLY) > 0.0F) {
            lean("fly", ice.lean(Lean.FLY), 20.0F);
            chainFlap(
                WING_LEFT, speed_fly + (look.anim == MowzAnim.STYMPHALIAN_SHOOT_ARROWS ? 0.25F : 0.0F), -degree_fly * 0.5F, 0.0, age, 1.0F
            );
            chainFlap(
                WING_RIGHT, speed_fly + (look.anim == MowzAnim.STYMPHALIAN_SHOOT_ARROWS ? 0.25F : 0.0F), degree_fly * 0.5F, 0.0, age, 1.0F
            );
            if (look.anim != MowzAnim.STYMPHALIAN_SHOOT_ARROWS) {
                chainWave(NECK, speed_fly, degree_fly * 0.15F, 4.0, age, 1.0F);
                bob(Body, speed_fly * 0.5F, degree_fly * 2.5F, true, age, 1.0F);
                walk(BackLegL1, speed_fly, degree_fly * 0.15F, true, 1.0F, 0.2F, age, 1.0F);
                walk(BackLegR1, speed_fly, degree_fly * 0.15F, false, 1.0F, -0.2F, age, 1.0F);
            }
        } else {
            chainWave(NECK, speed_idle, degree_idle * 0.15F, 4.0, age, 1.0F);
            chainWave(FEATHERS, speed_idle, degree_idle * -0.1F, 0.0, age, 1.0F);
            walk(LowerBody, speed_idle, degree_idle * 0.1F, false, 0.0F, 0.1F, age, 1.0F);
            walk(Body, speed_idle, degree_idle * 0.05F, true, 1.0F, 0.0F, age, 1.0F);
            walk(BackLegR1, speed_idle, degree_idle * -0.1F, false, 0.0F, 0.1F, age, 1.0F);
            walk(BackLegR1, speed_idle, degree_idle * -0.05F, true, 1.0F, 0.0F, age, 1.0F);
            walk(BackLegL1, speed_idle, degree_idle * -0.1F, false, 0.0F, 0.1F, age, 1.0F);
            walk(BackLegL1, speed_idle, degree_idle * -0.05F, true, 1.0F, 0.0F, age, 1.0F);
            chainWave(NECK, speed_walk, degree_walk * 0.5F, -3.0, f, f1);
            chainWave(FEATHERS, speed_walk, degree_walk * -0.1F, 0.0, f, f1);
            walk(LowerBody, speed_walk, degree_walk * 0.1F, false, 0.0F, 0.0F, f, f1);
            walk(Body, speed_walk, degree_walk * 0.25F, true, 1.0F, 0.0F, f, f1);
            walk(BackLegR1, speed_walk, degree_walk * 0.1F, false, 0.0F, 0.0F, f, f1);
            walk(BackLegR1, speed_walk, degree_walk * 0.25F, true, 1.0F, 0.0F, f, f1);
            walk(BackLegL1, speed_walk, degree_walk * 0.1F, false, 0.0F, 0.0F, f, f1);
            walk(BackLegL1, speed_walk, degree_walk * 0.25F, true, 1.0F, 0.0F, f, f1);
            walk(BackLegL1, speed_walk, degree_walk, true, 1.0F, -0.1F, f, f1);
            walk(BackLegL2, speed_walk, degree_walk, true, 1.0F, -0.1F, f, f1);
            walk(BackLegR1, speed_walk, degree_walk, false, 1.0F, 0.1F, f, f1);
            walk(BackLegR2, speed_walk, degree_walk, false, 1.0F, 0.1F, f, f1);
            walk(ToeL1, speed_walk, degree_walk * 1.25F, false, 1.0F, 0.1F, f, f1);
            walk(ToeL2, speed_walk, degree_walk * -1.75F, true, 1.0F, 0.1F, f, f1);
            walk(ToeL3, speed_walk, degree_walk * -1.75F, true, 1.0F, 0.1F, f, f1);
            walk(ToeL4, speed_walk, degree_walk * -1.75F, true, 1.0F, 0.1F, f, f1);
            walk(ToeR1, speed_walk, degree_walk * 1.25F, true, 1.0F, -0.1F, f, f1);
            walk(ToeR2, speed_walk, degree_walk * -1.75F, false, 1.0F, -0.1F, f, f1);
            walk(ToeR3, speed_walk, degree_walk * -1.75F, false, 1.0F, -0.1F, f, f1);
            walk(ToeL4_1, speed_walk, degree_walk * -1.75F, false, 1.0F, -0.1F, f, f1);
        }
    }
}
