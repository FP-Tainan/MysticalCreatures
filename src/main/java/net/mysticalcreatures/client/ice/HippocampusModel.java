package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelHippocampus do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class HippocampusModel extends CitadelModel {
    private final ModelPart Body, Tail_1, Neck, Head, Head_box, BottomJaw, Tail_2, Tail_3, FrontThighL, FrontLegL, FinRBack, FrontThighR, FrontLegR,
            TopJaw, FinLBack;

    public HippocampusModel(ModelPart root) {
        super(root, "ice_hippocampus");
        Body = part("Body");
        Tail_1 = part("Tail_1");
        Neck = part("Neck");
        Head = part("Head");
        Head_box = part("Head_box");
        BottomJaw = part("BottomJaw");
        Tail_2 = part("Tail_2");
        Tail_3 = part("Tail_3");
        FrontThighL = part("FrontThighL");
        FrontLegL = part("FrontLegL");
        FinRBack = part("FinRBack");
        FrontThighR = part("FrontThighR");
        FrontLegR = part("FrontLegR");
        TopJaw = part("TopJaw");
        FinLBack = part("FinLBack");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("speak");
        if (ice.baby) {
            scale(Body, 0.5F);
            scale(Head_box, 1.5F);
            TopJaw.setPos(0.0F, -0.1F, -7.6F);
            Body.setPos(0.0F, 12.5F, 4.0F);
            BottomJaw.setPos(0.0F, 0.3F, -7.5F);
        }
        float speed_walk = 0.9F;
        float speed_idle = 0.05F;
        float speed_swim = 0.35F;
        float degree_walk = 1.5F;
        float degree_idle = 0.5F;
        float degree_swim = 0.75F;
        lean("land_body", ice.lean(Lean.LAND), 20.0F);
        lean("land_legs", ice.lean(Lean.LAND), 20.0F);
        lean("land_low", ice.lean(Lean.LAND), 20.0F);
        lean("sit", ice.lean(Lean.SIT), 20.0F);
        lean("sit_flukes", ice.lean(Lean.SIT), 20.0F);
        lean("sit_land", ice.lean(Lean.SIT) * ice.lean(Lean.LAND) * 0.05F, 20.0F);
        if (ice.onGround && !ice.inWater) {
            lean("sit_legs", ice.lean(Lean.SIT), 20.0F);
        }
        lean("sit_tail", ice.lean(Lean.SIT) * ice.lean(Lean.LAND) * 0.05F, 20.0F);
        ModelPart[] TAIL = {Tail_1, Tail_2, Tail_3};
        ModelPart[] TAIL_W_BODY = {Body, Tail_1, Tail_2, Tail_3};
        ModelPart[] LEG_L = {FrontThighL, FrontLegL};
        ModelPart[] LEG_R = {FrontThighR, FrontLegR};
        ModelPart[] NECK = {Neck, Head};
        if (ice.inWater) {
            chainWave(NECK, speed_swim, degree_swim * 0.15F, -2.0, f, f1);
            chainWave(TAIL_W_BODY, speed_swim, degree_swim * 0.15F, -3.0, f, f1);
            walk(Tail_3, speed_swim, degree_swim * -0.5F, false, 0.0F, 0.0F, f, f1);
            chainWave(LEG_L, speed_swim, degree_swim * 0.75F, 1.0, f, f1);
            chainWave(LEG_R, speed_swim, degree_swim * 0.75F, 1.0, f, f1);
            walk(Tail_1, speed_idle, degree_idle * 0.15F, false, 0.0F, 0.0F, age, 1.0F);
            walk(Tail_2, speed_idle, degree_idle * 0.25F, false, 0.0F, 0.0F, age, 1.0F);
        } else {
            chainWave(LEG_L, speed_walk, degree_walk * 0.5F, 1.0, f, f1);
            chainWave(LEG_R, speed_walk, degree_walk * 0.5F, 1.0, f, f1);
            walk(Body, speed_walk, degree_walk * 0.05F, false, 0.0F, 0.1F, f, f1);
            walk(Tail_1, speed_walk, degree_walk * 0.05F, false, 1.0F, 0.1F, f, f1);
            walk(Tail_2, speed_walk, degree_walk * 0.05F, false, 2.0F, 0.1F, f, f1);
            walk(FrontThighL, speed_idle, degree_idle * 0.25F, false, 0.0F, -0.1F, age, 1.0F);
            walk(FrontThighR, speed_idle, degree_idle * 0.25F, false, 0.0F, -0.1F, age, 1.0F);
            walk(FrontLegL, speed_idle, degree_idle * 0.25F, false, 0.0F, -0.1F, age, 1.0F);
            walk(FrontLegR, speed_idle, degree_idle * 0.25F, false, 0.0F, -0.1F, age, 1.0F);
            swing(FinLBack, speed_idle, degree_idle * 0.25F, false, 0.0F, -0.1F, age, 1.0F);
            swing(FinRBack, speed_idle, degree_idle * 0.25F, true, 0.0F, -0.1F, age, 1.0F);
        }
        chainWave(NECK, speed_idle, degree_idle * 0.15F, -2.0, age, 1.0F);
        trail(ice.tail, TAIL);
    }
}
