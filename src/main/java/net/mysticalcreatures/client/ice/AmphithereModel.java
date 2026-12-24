package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A pose do ModelAmphithere do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class AmphithereModel extends CitadelModel {
    private final ModelPart BodyUpper, WingR, WingR2, BodyLower, Tail1, Tail2, Tail3, Tail4, Neck1, Neck2, Neck3, Head_box, HeadFront, WingL, WingL2,
            Jaw;

    public AmphithereModel(ModelPart root) {
        super(root, "ice_amphithere");
        BodyUpper = part("BodyUpper");
        WingR = part("WingR");
        WingR2 = part("WingR2");
        BodyLower = part("BodyLower");
        Tail1 = part("Tail1");
        Tail2 = part("Tail2");
        Tail3 = part("Tail3");
        Tail4 = part("Tail4");
        Neck1 = part("Neck1");
        Neck2 = part("Neck2");
        Neck3 = part("Neck3");
        Head_box = part("Head_box");
        HeadFront = part("HeadFront");
        WingL = part("WingL");
        WingL2 = part("WingL2");
        Jaw = part("Jaw");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("bite");
        keys("bite_rider");
        keys("wing_blast");
        keys("tail_whip");
        keys("speak");
        if (ice.baby) {
            scale(BodyUpper, 0.5F);
            scale(Head_box, 1.5F);
            scale(HeadFront, 1.0F);
        }
        float speed_walk = 0.4F;
        float speed_idle = 0.05F;
        float speed_fly = 0.2F;
        float degree_walk = 0.5F;
        float degree_idle = 0.5F;
        float degree_flap = 0.5F * (ice.lean(Lean.FLAP) / 10.0F);
        ModelPart[] TAIL = {Tail1, Tail2, Tail3, Tail4};
        ModelPart[] ENTIRE_BODY = {BodyUpper, BodyLower, Tail1, Tail2, Tail3, Tail4};
        ModelPart[] NECK = {Neck1, Neck2, Neck3};
        if (ice.lean(Lean.GROUND) >= 10.0F) {
            chainSwing(ENTIRE_BODY, speed_walk, 0.125F, 2.0, f, f1);
            chainSwing(NECK, speed_walk, -degree_walk, 4.0, f, f1);
        }
        chainWave(NECK, speed_idle, degree_idle * 0.15F, 4.0, age, 1.0F);
        chainSwing(TAIL, speed_idle, degree_idle * 0.1F, 2.0, age, 1.0F);
        flap(WingL, speed_fly, degree_flap, false, 0.0F, 0.0F, age, 1.0F);
        flap(WingR, speed_fly, -degree_flap, false, 0.0F, 0.0F, age, 1.0F);
        flap(WingL2, speed_fly, degree_flap, false, 0.0F, 0.0F, age, 1.0F);
        flap(WingR2, speed_fly, -degree_flap, false, 0.0F, 0.0F, age, 1.0F);
        lean("dive", ice.lean(Lean.DIVE), 20.0F);
        lean("ground", ice.lean(Lean.GROUND), 20.0F);
        lean("sit", ice.lean(Lean.SIT), 20.0F);
        if (ice.lean(Lean.GROUND) <= 0.0F && look.anim != MowzAnim.AMPHITHERE_WING_BLAST && !ice.onGround) {
            BodyUpper.zRot += ice.roll;
            trail(ice.tail, TAIL);
        }
    }
}
