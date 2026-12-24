package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A pose do ModelCyclops do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class CyclopsModel extends CitadelModel {
    private final ModelPart body, UpperBody, Head, Belly, Loin, leftleg, leftleg2, Jaw, LoinBack, leftarm, rightarm, rightarm2, rightleg, rightleg2,
            leftarm2;

    public CyclopsModel(ModelPart root) {
        super(root, "ice_cyclops");
        body = part("body");
        UpperBody = part("UpperBody");
        Head = part("Head");
        Belly = part("Belly");
        Loin = part("Loin");
        leftleg = part("leftleg");
        leftleg2 = part("leftleg2");
        Jaw = part("Jaw");
        LoinBack = part("LoinBack");
        leftarm = part("leftarm");
        rightarm = part("rightarm");
        rightarm2 = part("rightarm2");
        rightleg = part("rightleg");
        rightleg2 = part("rightleg2");
        leftarm2 = part("leftarm2");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("stomp");
        keys("kick");
        keys("eatplayer");
        keys("roar");
        Loin.xRot = Math.min(0.0F, Math.min(leftleg.xRot, rightleg.xRot));
        LoinBack.xRot = Loin.xRot - Math.max(leftleg.xRot, rightleg.xRot);
        float speed_walk = 0.2F;
        float speed_idle = 0.05F;
        float degree_walk = 0.75F;
        float degree_idle = 0.5F;
        walk(rightleg, speed_walk, degree_walk * -0.75F, true, 0.0F, 0.0F, f, f1);
        walk(leftleg, speed_walk, degree_walk * -0.75F, false, 0.0F, 0.0F, f, f1);
        walk(rightleg2, speed_walk, degree_walk * -0.5F, true, 1.0F, -0.3F, f, f1);
        walk(leftleg2, speed_walk, degree_walk * -0.5F, false, 1.0F, 0.3F, f, f1);
        walk(rightarm, speed_walk, degree_walk * -0.75F, false, 0.0F, 0.0F, f, f1);
        walk(leftarm, speed_walk, degree_walk * -0.75F, true, 0.0F, 0.0F, f, f1);
        walk(rightarm2, speed_walk, degree_walk * -0.5F, false, 1.0F, -0.3F, f, f1);
        walk(leftarm2, speed_walk, degree_walk * -0.5F, true, 1.0F, 0.3F, f, f1);
        swing(body, speed_walk, degree_walk * -0.5F, false, 0.0F, 0.0F, f, f1);
        swing(UpperBody, speed_walk, degree_walk * -0.25F, true, 0.0F, 0.0F, f, f1);
        swing(Belly, speed_walk, degree_walk * -0.25F, false, 0.0F, 0.0F, f, f1);
        walk(UpperBody, speed_idle, degree_idle * -0.1F, true, 0.0F, -0.1F, age, 1.0F);
        flap(leftarm, speed_idle, degree_idle * -0.1F, true, 0.0F, 0.0F, age, 1.0F);
        flap(rightarm, speed_idle, degree_idle * -0.1F, false, 0.0F, 0.0F, age, 1.0F);
        flap(leftarm2, speed_idle, degree_idle * -0.1F, true, 0.0F, -0.1F, age, 1.0F);
        flap(rightarm2, speed_idle, degree_idle * -0.1F, false, 0.0F, -0.1F, age, 1.0F);
        if (look.anim != MowzAnim.CYCLOPS_EATPLAYER) {
            faceTarget(yaw, pitch, 1.0F, Head);
        }
        walk(Jaw, speed_idle, degree_idle * -0.15F, true, 0.0F, -0.1F, age, 1.0F);
    }
}
