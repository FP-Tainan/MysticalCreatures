package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelGorgon do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class GorgonModel extends CitadelModel {
    private final ModelPart Tail_1, Head, SnakeBaseR4, SnakeBodyR4, SnakeBaseR7, SnakeBaseL5, SnakeBaseR6, Tail_3, Tail_4, Tail_5, Tail_6, Tail_7,
            Tail_8, SnakeBaseR2, SnakeBodyR2, SnakeHeadR2, SnakeHeadR4, SnakeBaseL4, SnakeBaseR1, SnakeBaseR3, SnakeBodyR3, SnakeHeadR3, SnakeBaseL1,
            SnakeBodyL1, SnakeBaseL3, SnakeBodyL3, SnakeHeadL1, SnakeBaseL6, SnakeBodyR1, SnakeHeadR1, Right_Arm, SnakeBaseR5, Tail_9, SnakeHeadL3,
            SnakeBaseL2, SnakeBodyL2, SnakeHeadL2, SnakeBaseL7, Left_Arm, Neck;

    public GorgonModel(ModelPart root) {
        super(root, "ice_gorgon");
        Tail_1 = part("Tail_1");
        Head = part("Head");
        SnakeBaseR4 = part("SnakeBaseR4");
        SnakeBodyR4 = part("SnakeBodyR4");
        SnakeBaseR7 = part("SnakeBaseR7");
        SnakeBaseL5 = part("SnakeBaseL5");
        SnakeBaseR6 = part("SnakeBaseR6");
        Tail_3 = part("Tail_3");
        Tail_4 = part("Tail_4");
        Tail_5 = part("Tail_5");
        Tail_6 = part("Tail_6");
        Tail_7 = part("Tail_7");
        Tail_8 = part("Tail_8");
        SnakeBaseR2 = part("SnakeBaseR2");
        SnakeBodyR2 = part("SnakeBodyR2");
        SnakeHeadR2 = part("SnakeHeadR2");
        SnakeHeadR4 = part("SnakeHeadR4");
        SnakeBaseL4 = part("SnakeBaseL4");
        SnakeBaseR1 = part("SnakeBaseR1");
        SnakeBaseR3 = part("SnakeBaseR3");
        SnakeBodyR3 = part("SnakeBodyR3");
        SnakeHeadR3 = part("SnakeHeadR3");
        SnakeBaseL1 = part("SnakeBaseL1");
        SnakeBodyL1 = part("SnakeBodyL1");
        SnakeBaseL3 = part("SnakeBaseL3");
        SnakeBodyL3 = part("SnakeBodyL3");
        SnakeHeadL1 = part("SnakeHeadL1");
        SnakeBaseL6 = part("SnakeBaseL6");
        SnakeBodyR1 = part("SnakeBodyR1");
        SnakeHeadR1 = part("SnakeHeadR1");
        Right_Arm = part("Right_Arm");
        SnakeBaseR5 = part("SnakeBaseR5");
        Tail_9 = part("Tail_9");
        SnakeHeadL3 = part("SnakeHeadL3");
        SnakeBaseL2 = part("SnakeBaseL2");
        SnakeBodyL2 = part("SnakeBodyL2");
        SnakeHeadL2 = part("SnakeHeadL2");
        SnakeBaseL7 = part("SnakeBaseL7");
        Left_Arm = part("Left_Arm");
        Neck = part("Neck");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("scare");
        keys("hit");
        float speed_walk = 0.6F;
        float speed_idle = 0.05F;
        float degree_walk = 1.0F;
        float degree_idle = 0.5F;
        ModelPart[] TAIL = {Tail_4, Tail_5, Tail_6, Tail_7, Tail_8, Tail_9};
        ModelPart[] SNAKEL1 = {SnakeBaseL1, SnakeBodyL1, SnakeHeadL1};
        ModelPart[] SNAKEL2 = {SnakeBaseL2, SnakeBodyL2, SnakeHeadL2};
        ModelPart[] SNAKEL3 = {SnakeBaseL3, SnakeBodyL3, SnakeHeadL3};
        ModelPart[] SNAKEL4 = {SnakeBaseL4, SnakeBaseL4, SnakeBaseL4};
        ModelPart[] SNAKEL5 = {SnakeBaseL5, SnakeBaseL5, SnakeBaseL5};
        ModelPart[] SNAKEL6 = {SnakeBaseL6, SnakeBaseL6, SnakeBaseL6};
        ModelPart[] SNAKEL7 = {SnakeBaseL7, SnakeBaseL7, SnakeBaseL7};
        ModelPart[] SNAKER1 = {SnakeBaseR1, SnakeBodyR1, SnakeHeadR1};
        ModelPart[] SNAKER2 = {SnakeBaseR2, SnakeBodyR2, SnakeHeadR2};
        ModelPart[] SNAKER3 = {SnakeBaseR3, SnakeBodyR3, SnakeHeadR3};
        ModelPart[] SNAKER4 = {SnakeBaseR4, SnakeBodyR4, SnakeHeadR4};
        ModelPart[] SNAKER5 = {SnakeBaseR5, SnakeBaseR5, SnakeBaseR5};
        ModelPart[] SNAKER6 = {SnakeBaseR6, SnakeBaseR6, SnakeBaseR6};
        ModelPart[] SNAKER7 = {SnakeBaseR7, SnakeBaseR7, SnakeBaseR7};
        chainFlap(TAIL, speed_walk, degree_walk * 0.75F, -3.0, f, f1);
        walk(Right_Arm, speed_idle * 1.5F, degree_idle * 0.4F, false, 2.0F, -0.3F, age, 1.0F);
        walk(Left_Arm, speed_idle * 1.5F, degree_idle * 0.4F, true, 2.0F, 0.3F, age, 1.0F);
        flap(Right_Arm, speed_idle * 1.5F, degree_idle * 0.2F, false, 2.0F, 0.2F, age, 1.0F);
        flap(Left_Arm, speed_idle * 1.5F, degree_idle * 0.2F, true, 2.0F, 0.2F, age, 1.0F);
        Right_Arm.xRot = Mth.cos(f * 0.6662F + (float) Math.PI) * 2.0F * f1 * 0.5F;
        Left_Arm.xRot = Mth.cos(f * 0.6662F) * 2.0F * f1 * 0.5F;
        float f12 = Math.clamp((float) Math.toRadians(-1.29F) + f1, 0.0F, (float) Math.toRadians(20.0));
        Tail_1.xRot = f12;
        Tail_3.xRot -= f12;
        Head.xRot -= f12;
        for (ModelPart[] snake : new ModelPart[][] {SNAKEL1, SNAKEL2, SNAKEL3, SNAKEL4, SNAKEL5, SNAKEL6, SNAKEL7, SNAKER1, SNAKER2, SNAKER3, SNAKER4, SNAKER5, SNAKER6, SNAKER7}) {
            chainFlap(snake, speed_idle, degree_idle * 0.75F, -3.0, age, 1.0F);
            chainSwing(snake, speed_idle, degree_idle * 0.75F, -3.0, age, 1.0F);
        }
        faceTarget(yaw, pitch, 1.0F, Head);
        float deathProg = ice.lean(Lean.DEAD);
        lean("dead", deathProg, 20.0F);
        Neck.visible = deathProg <= 0.0F;
    }
}
