package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelTroll do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class TrollModel extends CitadelModel {
    private final ModelPart body, upperBody, rightarm, rightarm2, head, jaw, leftleg, leftleg2, rightleg, rightleg2, leftarm, mouth, leftarm2;

    public TrollModel(ModelPart root) {
        super(root, "ice_troll");
        body = part("body");
        upperBody = part("upperBody");
        rightarm = part("rightarm");
        rightarm2 = part("rightarm2");
        head = part("head");
        jaw = part("jaw");
        leftleg = part("leftleg");
        leftleg2 = part("leftleg2");
        rightleg = part("rightleg");
        rightleg2 = part("rightleg2");
        leftarm = part("leftarm");
        mouth = part("mouth");
        leftarm2 = part("leftarm2");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("speak");
        keys("roar");
        keys("strike_horizontal");
        keys("strike_vertical");

        lean("stone", ice.lean(Lean.STONE), 20.0F);
        float speed_walk = 0.2F;
        float speed_idle = 0.05F;
        float degree_walk = 0.75F;
        float degree_idle = 0.5F;
        walk(rightleg, speed_walk, degree_walk * -0.75F, true, 0.0F, 0.0F, f, f1);
        walk(leftleg, speed_walk, degree_walk * -0.75F, false, 0.0F, 0.0F, f, f1);
        walk(rightleg2, speed_walk, degree_walk * -0.5F, true, 1.0F, -0.3F, f, f1);
        walk(leftleg2, speed_walk, degree_walk * -0.5F, false, 1.0F, 0.3F, f, f1);
        walk(leftarm, speed_walk, degree_walk * -0.75F, true, 0.0F, 0.0F, f, f1);
        walk(leftarm2, speed_walk, degree_walk * -0.5F, true, 1.0F, 0.3F, f, f1);
        swing(body, speed_walk, degree_walk * -0.5F, false, 0.0F, 0.0F, f, f1);
        swing(upperBody, speed_walk, degree_walk * -0.25F, true, 0.0F, 0.0F, f, f1);
        walk(rightarm, speed_walk, degree_walk * -0.25F, false, 0.0F, 0.0F, f, f1);
        walk(rightarm2, speed_walk, degree_walk * -0.125F, false, 1.0F, -0.3F, f, f1);
        walk(body, speed_idle, degree_idle * -0.1F, true, 0.0F, -0.1F, age, 1.0F);
        walk(rightleg, speed_idle, degree_idle * 0.1F, true, 0.0F, 0.1F, age, 1.0F);
        walk(leftleg, speed_idle, degree_idle * 0.1F, true, 0.0F, 0.1F, age, 1.0F);
        walk(jaw, speed_idle, degree_idle * -0.15F, true, 0.0F, -0.1F, age, 1.0F);
        walk(mouth, speed_idle, degree_idle * -0.15F, false, 0.0F, -0.1F, age, 1.0F);
        faceTarget(yaw, pitch, 1.0F, head);
    }

}
