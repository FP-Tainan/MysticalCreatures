package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;

/** A pose do ModelGhost do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class GhostModel extends CitadelModel {
    private final ModelPart body, armRight, legRight, armLeft, head, jaw, legLeft;

    public GhostModel(ModelPart root) {
        super(root, "ice_ghost");
        body = part("body");
        armRight = part("armRight");
        legRight = part("legRight");
        armLeft = part("armLeft");
        head = part("head");
        jaw = part("jaw");
        legLeft = part("legLeft");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        body.visible = !ice.paper;
        keys("scare");
        keys("hit");
        faceTarget(yaw, pitch, 1.0F, head);
        float speed_walk = 0.6F;
        float speed_idle = 0.05F;
        float degree_walk = 1.0F;
        float degree_idle = 0.25F;
        float f12 = Math.clamp((float) Math.toRadians(-1.29F) + f1, 0.0F, (float) Math.toRadians(20.0));
        body.xRot = f12;
        head.xRot -= f12;
        armRight.xRot -= f12;
        armLeft.xRot -= f12;
        walk(jaw, speed_idle * 2.0F, degree_idle * 0.5F, false, 0.0F, 0.1F, age, 1.0F);
        walk(armRight, speed_idle * 1.5F, degree_idle * 0.4F, false, 2.0F, 0.0F, age, 1.0F);
        walk(armLeft, speed_idle * 1.5F, degree_idle * 0.4F, true, 2.0F, 0.0F, age, 1.0F);
        flap(armRight, speed_idle * 1.5F, degree_idle * 0.2F, false, 2.0F, 0.2F, age, 1.0F);
        flap(armRight, speed_idle * 1.5F, degree_idle * 0.2F, true, 2.0F, 0.2F, age, 1.0F);
        walk(legLeft, speed_idle * 1.5F, degree_idle * 0.4F, false, 2.0F, 0.2F, age, 1.0F);
        walk(legRight, speed_idle * 1.5F, degree_idle * 0.4F, false, 2.0F, 0.2F, age, 1.0F);
        flap(body, speed_idle, degree_idle * 0.1F, true, 3.0F, 0.0F, age, 1.0F);
        bob(body, speed_idle * 0.5F, degree_idle * 4.1F, false, age, 1.0F);
        bob(body, speed_walk * 0.75F, degree_walk * 2.1F, false, f, f1);
    }

}
