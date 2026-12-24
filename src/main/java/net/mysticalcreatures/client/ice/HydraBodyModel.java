package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;

/** A pose do ModelHydraBody do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class HydraBodyModel extends CitadelModel {
    private final ModelPart BodyUpper, BodySpike1, BodyLower, Tail1, Tail2, Tail3, Tail4, Tail5, TailSpike2, TailSpike3, BodySpike3, BodySpike2,
            TailSpike1;

    public HydraBodyModel(ModelPart root) {
        super(root, "ice_hydra_body");
        BodyUpper = part("BodyUpper");
        BodySpike1 = part("BodySpike1");
        BodyLower = part("BodyLower");
        Tail1 = part("Tail1");
        Tail2 = part("Tail2");
        Tail3 = part("Tail3");
        Tail4 = part("Tail4");
        Tail5 = part("Tail5");
        TailSpike2 = part("TailSpike2");
        TailSpike3 = part("TailSpike3");
        BodySpike3 = part("BodySpike3");
        BodySpike2 = part("BodySpike2");
        TailSpike1 = part("TailSpike1");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float speed_walk = 0.6F;
        float speed_idle = 0.05F;
        float degree_walk = 1.0F;
        float degree_idle = 0.25F;
        ModelPart[] TAIL = {BodyLower, Tail1, Tail2, Tail3, Tail4, Tail5};
        chainSwing(TAIL, speed_walk, degree_walk * 0.75F, -3.0, f, f1);
        swing(BodyUpper, speed_walk * 1.5F, degree_walk * 0.12F, true, 3.0F, 0.0F, f, f1);
        swing(Tail5, speed_idle * 1.5F, degree_idle * 0.2F, false, 3.0F, 0.0F, age, 1.0F);
        swing(Tail4, speed_idle * 1.5F, degree_idle * 0.2F, false, 2.0F, 0.0F, age, 1.0F);
        walk(BodySpike1, speed_idle * 1.5F, degree_idle * 0.4F, false, 2.0F, -0.2F, age, 1.0F);
        walk(BodySpike2, speed_idle * 1.5F, degree_idle * 0.4F, false, 3.0F, -0.2F, age, 1.0F);
        walk(BodySpike3, speed_idle * 1.5F, degree_idle * 0.4F, false, 4.0F, -0.2F, age, 1.0F);
        walk(TailSpike1, speed_idle * 1.5F, degree_idle * 0.4F, false, 2.0F, -0.2F, age, 1.0F);
        walk(TailSpike2, speed_idle * 1.5F, degree_idle * 0.4F, false, 3.0F, -0.2F, age, 1.0F);
        walk(TailSpike3, speed_idle * 1.5F, degree_idle * 0.4F, false, 4.0F, -0.2F, age, 1.0F);
    }
}
