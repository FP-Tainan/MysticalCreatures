package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;

/** A pose do ModelMyrmexLarva do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MyrmexLarvaModel extends CitadelModel {
    private final ModelPart Body2, Body3, Body4, Body5, Body4_1, Body1, Body5_1, Body4_2;

    public MyrmexLarvaModel(ModelPart root) {
        super(root, "ice_myrmex_larva");
        Body2 = part("Body2");
        Body3 = part("Body3");
        Body4 = part("Body4");
        Body5 = part("Body5");
        Body4_1 = part("Body4_1");
        Body1 = part("Body1");
        Body5_1 = part("Body5_1");
        Body4_2 = part("Body4_2");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("pupa_wiggle");
        float speed_idle = 0.025F;
        float degree_idle = 0.25F;
        ModelPart[] PARTS = {Body1, Body2, Body3, Body4, Body4_1, Body4_2, Body5, Body5_1};
        bob(Body2, speed_idle, degree_idle * 2.5F, true, age, 1.0F);
        chainSwing(PARTS, speed_idle, degree_idle * 0.15F, 1.0, age, 1.0F);
        chainFlap(PARTS, speed_idle, degree_idle * 0.15F, 1.0, age, 1.0F);
    }
}
