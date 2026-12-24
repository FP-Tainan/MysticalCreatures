package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Hippogryph;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelHippogryph do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class HippogryphModel extends CitadelModel {
    private final ModelPart Body, WingR, WingR2, WingL, WingL2, HindThighR, HindLegR, HindFootR, BackLegR1_1, BackLegR2_1, Tail1, Neck, Neck2, Head,
            Head_box, BackLegR1, BackLegR2, Quill_R, Beak_box, HindThighL, HindLegL, HindFootL, Quill_L;

    public HippogryphModel(ModelPart root) {
        super(root, "ice_hippogryph");
        Body = part("Body");
        WingR = part("WingR");
        WingR2 = part("WingR2");
        WingL = part("WingL");
        WingL2 = part("WingL2");
        HindThighR = part("HindThighR");
        HindLegR = part("HindLegR");
        HindFootR = part("HindFootR");
        BackLegR1_1 = part("BackLegR1_1");
        BackLegR2_1 = part("BackLegR2_1");
        Tail1 = part("Tail1");
        Neck = part("Neck");
        Neck2 = part("Neck2");
        Head = part("Head");
        Head_box = part("Head_box");
        BackLegR1 = part("BackLegR1");
        BackLegR2 = part("BackLegR2");
        Quill_R = part("Quill_R");
        Beak_box = part("Beak_box");
        HindThighL = part("HindThighL");
        HindLegL = part("HindLegL");
        HindFootL = part("HindFootL");
        Quill_L = part("Quill_L");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("speak");
        keys("eat");
        keys("bite");
        keys("scratch");
        if (ice.baby) {
            scale(Body, 0.5F);
            scale(Head_box, 1.5F);
            scale(Beak_box, 0.75F);
            scale(Quill_L, 2.0F);
            scale(Quill_R, 2.0F);
            Body.setPos(0.0F, 18.0F, 4.0F);
        }
        lean(ice.baby ? "sit_baby" : "sit_low", ice.lean(Lean.SIT), 20.0F);
        lean("aloft", Math.max(ice.lean(Lean.HOVER), ice.lean(Lean.FLY)), 20.0F);
        lean("sit", ice.lean(Lean.SIT), 20.0F);
        float speed_walk = 0.4F;
        float speed_idle = 0.05F;
        float speed_fly = 0.35F + (ice.variant == Hippogryph.DODO ? 0.2F : 0.0F);
        float degree_walk = 0.5F;
        float degree_idle = 0.5F;
        float degree_fly = 0.5F + (ice.variant == Hippogryph.DODO ? 1.0F : 0.0F);
        bob(Body, speed_idle, degree_idle, false, age, 1.0F);
        bob(BackLegR1, -speed_idle, degree_idle, false, age, 1.0F);
        bob(BackLegR1_1, -speed_idle, degree_idle, false, age, 1.0F);
        bob(HindThighR, -speed_idle, degree_idle, false, age, 1.0F);
        bob(HindThighL, -speed_idle, degree_idle, false, age, 1.0F);
        ModelPart[] NECK = {Neck, Neck2, Head};
        chainWave(NECK, speed_idle, degree_idle * 0.15F, -2.0, age, 1.0F);
        if (!ice.flying && ice.air <= 50 && !ice.hovering) {
            faceTarget(yaw, pitch, 3.0F, NECK);
            bob(Body, speed_walk, degree_walk, false, f, f1);
            bob(BackLegR1, -speed_walk, degree_walk, false, f, f1);
            bob(BackLegR1_1, -speed_walk, degree_walk, false, f, f1);
            bob(HindThighR, -speed_walk, degree_walk, false, f, f1);
            bob(HindThighL, -speed_walk, degree_walk, false, f, f1);
            chainWave(NECK, speed_walk, degree_walk * 0.15F, -2.0, f, f1);
            walk(BackLegR1, speed_walk, degree_walk * -0.75F, true, 0.0F, 0.0F, f, f1);
            walk(BackLegR1_1, speed_walk, degree_walk * -0.75F, false, 0.0F, 0.0F, f, f1);
            walk(BackLegR2, speed_walk, degree_walk * 0.5F, false, 0.0F, 0.0F, f, f1);
            walk(BackLegR2_1, speed_walk, degree_walk * 0.5F, true, 0.0F, 0.0F, f, f1);
            walk(HindThighR, speed_walk, degree_walk * -0.75F, false, 0.0F, 0.0F, f, f1);
            walk(HindThighL, speed_walk, degree_walk * -0.75F, true, 0.0F, 0.0F, f, f1);
            walk(HindLegR, speed_walk, degree_walk * 0.5F, true, 0.0F, 0.0F, f, f1);
            walk(HindLegL, speed_walk, degree_walk * 0.5F, false, 0.0F, 0.0F, f, f1);
            walk(HindFootR, -speed_walk, degree_walk, true, 2.75F, 0.0F, f, f1);
            walk(HindFootL, -speed_walk, degree_walk, false, 2.75F, 0.0F, f, f1);
        } else {
            flap(WingL, speed_fly, degree_fly, false, 0.0F, 0.0F, age, 1.0F);
            flap(WingR, speed_fly, -degree_fly, false, 0.0F, 0.0F, age, 1.0F);
            flap(WingL2, speed_fly, degree_fly, false, 0.0F, 0.0F, age, 1.0F);
            flap(WingR2, speed_fly, -degree_fly, false, 0.0F, 0.0F, age, 1.0F);
        }
        // a cauda sobe com o passo
        Tail1.xRot = Math.clamp(-1.134464F + f1, (float) Math.toRadians(-80.0), 0.0F);
    }
}
