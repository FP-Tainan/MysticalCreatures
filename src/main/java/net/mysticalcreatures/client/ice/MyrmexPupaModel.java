package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;

/** A pose do ModelMyrmexPupa do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MyrmexPupaModel extends CitadelModel {
    private final ModelPart Body2, Body1, Body3, Body4, Body5;

    public MyrmexPupaModel(ModelPart root) {
        super(root, "ice_myrmex_pupa");
        Body2 = part("Body2");
        Body1 = part("Body1");
        Body3 = part("Body3");
        Body4 = part("Body4");
        Body5 = part("Body5");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("pupa_wiggle");
        float speed_idle = 0.025F;
        float degree_idle = 0.25F;
        ModelPart[] PARTS = {Body1, Body2, Body3, Body4, Body5};
        bob(Body2, speed_idle, degree_idle * 2.5F, true, age, 1.0F);
        chainSwing(PARTS, speed_idle, degree_idle * 0.15F, 1.0, age, 1.0F);
        chainFlap(PARTS, speed_idle, degree_idle * 0.15F, 1.0, age, 1.0F);
    }
}
