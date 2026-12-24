package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelSiren do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class SirenModel extends CitadelModel {
    private final ModelPart Tail_1, Body, Left_Arm, Head, HairR, Tail_2, Tail_3, Neck, Hair1, Hair2, Right_Arm, HairL;

    public SirenModel(ModelPart root) {
        super(root, "ice_siren");
        Tail_1 = part("Tail_1");
        Body = part("Body");
        Left_Arm = part("Left_Arm");
        Head = part("Head");
        HairR = part("HairR");
        Tail_2 = part("Tail_2");
        Tail_3 = part("Tail_3");
        Neck = part("Neck");
        Hair1 = part("Hair1");
        Hair2 = part("Hair2");
        Right_Arm = part("Right_Arm");
        HairL = part("HairL");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("bite");
        keys("pull");
        float speed_walk = 0.6F;
        float speed_idle = 0.05F;
        float degree_walk = 1.0F;
        float degree_idle = 0.5F;
        ModelPart[] TAIL_NO_BASE = {Tail_2, Tail_3};
        walk(Hair1, speed_idle, degree_idle * 0.3F, false, 2.0F, 0.0F, age, 1.0F);
        walk(Hair2, speed_idle, degree_idle * 0.2F, false, 2.0F, 0.0F, age, 1.0F);
        swing(HairL, speed_idle, degree_idle * 0.4F, true, 0.0F, -0.4F, age, 1.0F);
        swing(HairR, speed_idle, degree_idle * 0.4F, false, 0.0F, -0.4F, age, 1.0F);
        walk(Body, speed_idle, degree_idle * 0.3F, false, 2.0F, 0.0F, age, 1.0F);
        walk(Right_Arm, speed_idle, degree_idle * 0.2F, true, 0.0F, 0.1F, age, 1.0F);
        walk(Left_Arm, speed_idle, degree_idle * 0.2F, true, 0.0F, 0.1F, age, 1.0F);
        walk(Body, speed_idle, degree_idle * 0.2F, false, 0.0F, -0.1F, age, 1.0F);
        lean("swim", ice.lean(Lean.SWIM), 20.0F);
        if (ice.hovering) {
            flap(Right_Arm, speed_walk, degree_walk * 1.2F, false, 0.0F, 1.2F, f, f1);
            flap(Left_Arm, speed_walk, degree_walk * 1.2F, true, 0.0F, 1.2F, f, f1);
            chainWave(TAIL_NO_BASE, speed_walk, degree_walk * 0.4F, 0.0, f, f1);
            walk(Tail_1, speed_walk, degree_walk * 0.2F, true, 0.0F, 0.0F, f, f1);
        } else {
            walk(Right_Arm, speed_walk, degree_walk * 0.4F, false, 0.0F, 0.0F, f, f1);
            walk(Left_Arm, speed_walk, degree_walk * 0.4F, true, 0.0F, 0.0F, f, f1);
            chainFlap(TAIL_NO_BASE, speed_walk, degree_walk * 0.6F, 1.0, f, f1);
            swing(Tail_1, speed_walk, degree_walk * 0.2F, true, 0.0F, 0.0F, f, f1);
        }
        if (ice.flying) {
            switch (ice.pose) {
                case 1:
                lean("sing", ice.lean(Lean.SING), 20.0F);
                walk(Right_Arm, speed_idle * 1.5F, degree_idle * 0.6F, false, 2.0F, 0.0F, age, 1.0F);
                walk(Left_Arm, speed_idle * 1.5F, degree_idle * 0.6F, true, 2.0F, 0.0F, age, 1.0F);
                if (ice.onGround) {
                    chainFlap(TAIL_NO_BASE, speed_idle, degree_idle, 0.0, age, 1.0F);
                }
                break;
                case 2:
                lean("sing_2", ice.lean(Lean.SING), 20.0F);
                walk(Right_Arm, speed_idle * 1.5F, degree_idle * 0.6F, false, 2.0F, 0.0F, age, 1.0F);
                flap(Right_Arm, speed_idle * 1.5F, degree_idle * 0.6F, false, 2.0F, 0.0F, age, 1.0F);
                if (ice.onGround) {
                    chainFlap(TAIL_NO_BASE, speed_idle, degree_idle, 0.0, age, 1.0F);
                    swing(Tail_2, speed_idle, degree_idle * 0.4F, false, 0.0F, -0.4F, age, 1.0F);
                    swing(Tail_3, speed_idle, degree_idle * 0.4F, false, 0.0F, 0.6F, age, 1.0F);
                }
                break;
                default:
                lean("sing_3", ice.lean(Lean.SING), 20.0F);
                walk(Right_Arm, speed_idle * 1.5F, degree_idle * 0.6F, false, 2.0F, 0.0F, age, 1.0F);
                walk(Left_Arm, speed_idle * 1.5F, degree_idle * 0.6F, true, 2.0F, 0.0F, age, 1.0F);
                flap(Right_Arm, speed_idle * 1.5F, degree_idle * 0.6F, false, 2.0F, 0.0F, age, 1.0F);
                flap(Left_Arm, speed_idle * 1.5F, degree_idle * 0.6F, true, 2.0F, 0.0F, age, 1.0F);
                if (ice.onGround) {
                    chainFlap(TAIL_NO_BASE, speed_idle, degree_idle * 0.5F, -1.0, age, 1.0F);
                }
            }
        } else {
            faceTarget(yaw, pitch, 2.0F, Neck, Head);
        }
        trail(ice.tail, TAIL_NO_BASE);
    }
}
