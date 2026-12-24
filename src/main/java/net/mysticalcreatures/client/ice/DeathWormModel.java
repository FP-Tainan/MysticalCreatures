package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelDeathWorm do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class DeathWormModel extends CitadelModel {
    private final ModelPart Body, TopJaw, Body2, Body3, Body4, Body5, Body6, Body7, Body8, Body9, Tail1, Tail2, Tail3, ToothL, ToothB, Tail4,
            BottomJaw, ToothT, ToothL_1;

    public DeathWormModel(ModelPart root) {
        super(root, "ice_death_worm");
        Body = part("Body");
        TopJaw = part("TopJaw");
        Body2 = part("Body2");
        Body3 = part("Body3");
        Body4 = part("Body4");
        Body5 = part("Body5");
        Body6 = part("Body6");
        Body7 = part("Body7");
        Body8 = part("Body8");
        Body9 = part("Body9");
        Tail1 = part("Tail1");
        Tail2 = part("Tail2");
        Tail3 = part("Tail3");
        ToothL = part("ToothL");
        ToothB = part("ToothB");
        Tail4 = part("Tail4");
        BottomJaw = part("BottomJaw");
        ToothT = part("ToothT");
        ToothL_1 = part("ToothL_1");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        keys("bite");
        float speed_idle = 0.1F;
        float degree_idle = 0.5F;
        float speed_walk = 0.2F;
        float degree_walk = 0.15F;
        ModelPart[] WORM = { Body, Body2, Body3, Body4, Body5, Body6, Body7, Body8, Body9, Tail1, Tail2, Tail3, Tail4 };
        walk(ToothT, speed_idle, degree_idle * 0.15F, true, 0.1F, 0.0F, age, 1.0F);
        walk(ToothB, speed_idle, degree_idle * 0.15F, false, 0.1F, 0.0F, age, 1.0F);
        swing(ToothL, speed_idle, degree_idle * 0.15F, true, 0.1F, 0.0F, age, 1.0F);
        swing(ToothL_1, speed_idle, degree_idle * 0.15F, false, 0.1F, 0.0F, age, 1.0F);
        walk(TopJaw, speed_idle * 0.5F, degree_idle * 0.15F, true, -0.1F, 0.0F, age, 1.0F);
        walk(BottomJaw, speed_idle * 0.5F, degree_idle * 0.15F, false, -0.1F, 0.0F, age, 1.0F);
        chainSwing(WORM, speed_walk, degree_walk * 0.1F, -3.0, age, 1.0F);
        chainSwing(WORM, speed_walk, degree_walk, -3.0, f, f1);
        chainFlap(WORM, speed_walk, degree_walk * 0.75F, -3.0, f, f1);
        lean("jump", ice.lean(Lean.JUMP), 20.0F);
        trail(ice.tail, WORM);
        if (ice.flying) {
            Body.xRot += pitch * (float) (Math.PI / 180.0);
        }
    }
}
