package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** A pose do ModelPixie do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class PixieModel extends CitadelModel {
    private final ModelPart Body, Right_Arm, Right_Wing2, Right_Wing, Right_Leg, Dress, Head, Left_Wing, Left_Leg, Left_Wing2, Left_Arm;

    public PixieModel(ModelPart root) {
        super(root, "ice_pixie");
        Body = part("Body");
        Right_Arm = part("Right_Arm");
        Right_Wing2 = part("Right_Wing2");
        Right_Wing = part("Right_Wing");
        Right_Leg = part("Right_Leg");
        Dress = part("Dress");
        Head = part("Head");
        Left_Wing = part("Left_Wing");
        Left_Leg = part("Left_Leg");
        Left_Wing2 = part("Left_Wing2");
        Left_Arm = part("Left_Arm");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float speed_fly = 1.1F;
        float speed_idle = 0.05F;
        float degree_fly = 1.0F;
        float degree_idle = 0.5F;
        ModelPart[] LEFT_WINGS = {Left_Wing, Left_Wing2};
        ModelPart[] RIGHT_WINGS = {Right_Wing, Right_Wing2};
        Left_Leg.xRot = Mth.cos(f * 0.6662F + (float) Math.PI) * f1 * 0.5F;
        Right_Leg.xRot = Mth.cos(f * 0.6662F) * f1 * 0.5F;
        float f12 = Math.clamp(f1, 0.0F, (float) Math.toRadians(20.0));
        Body.xRot = f12;
        Head.xRot -= f12;
        if (state.holding) {
            faceTarget(yaw, pitch, 1.0F, Head);
            Left_Arm.xRot += (float) Math.toRadians(-35.0);
            Right_Arm.xRot += (float) Math.toRadians(-35.0);
            Body.xRot += (float) Math.toRadians(10.0);
            Left_Leg.xRot += (float) Math.toRadians(-10.0);
            Right_Leg.xRot += (float) Math.toRadians(-10.0);
            Head.xRot += (float) Math.toRadians(-10.0);
        } else {
            Right_Arm.xRot = Mth.cos(f * 0.6662F + (float) Math.PI) * f1 * 0.5F;
            Left_Arm.xRot = Mth.cos(f * 0.6662F) * f1 * 0.5F;
        }
        if (state.sitting) {
            Right_Arm.xRot += (float) (-Math.PI / 5);
            Left_Arm.xRot += (float) (-Math.PI / 5);
            Right_Leg.xRot = -1.4137167F;
            Right_Leg.yRot = (float) (Math.PI / 10);
            Right_Leg.zRot = 0.07853982F;
            Left_Leg.xRot = -1.4137167F;
            Left_Leg.yRot = (float) (-Math.PI / 10);
            Left_Leg.zRot = -0.07853982F;
            Dress.xRot += (float) Math.toRadians(-50.0);
            Dress.z += 0.25F;
            Dress.y += 0.35F;
            Left_Wing.zRot = (float) Math.toRadians(-28.0);
            Right_Wing.zRot = (float) Math.toRadians(28.0);
            Left_Wing2.zRot = (float) Math.toRadians(-8.0);
            Right_Wing2.zRot = (float) Math.toRadians(8.0);
        } else {
            chainWave(LEFT_WINGS, speed_fly, degree_fly * 0.75F, 1.0, age, 1.0F);
            chainWave(RIGHT_WINGS, speed_fly, degree_fly * 0.75F, 1.0, age, 1.0F);
        }
    }

}
