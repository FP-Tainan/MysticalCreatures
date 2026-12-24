package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** A pose do ModelHydraHead do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class HydraHeadModel extends CitadelModel {
    private final ModelPart Neck1, Neck2, Neck3, Neck4, Head1, neckSpike2, neckSpike1;
    private final int headIndex;

    /** @param headIndex qual das nove é esta; cada uma balança no seu tempo */
    public HydraHeadModel(ModelPart root, int headIndex) {
        super(root, "ice_hydra_head");
        this.headIndex = headIndex;
        Neck1 = part("Neck1");
        Neck2 = part("Neck2");
        Neck3 = part("Neck3");
        Neck4 = part("Neck4");
        Head1 = part("Head1");
        neckSpike2 = part("neckSpike2");
        neckSpike1 = part("neckSpike1");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float speed_walk = 0.6F;
        float speed_idle = 0.05F;
        float degree_walk = 0.2F;
        float degree_idle = 0.5F;
        ModelPart[] ENTIRE_HEAD = {Neck1, Neck2, Neck3, Neck4};
        chainFlap(ENTIRE_HEAD, speed_idle, degree_idle * 0.15F, -3 + headIndex % 4, age, 1.0F);
        chainSwing(ENTIRE_HEAD, speed_idle, degree_idle * 0.05F, -3 + headIndex % 3, age, 1.0F);
        chainWave(ENTIRE_HEAD, speed_idle * 1.5F, degree_idle * 0.05F, -2 + headIndex % 3, age, 1.0F);
        faceTarget(yaw, pitch, 1.0F, Head1);
        walk(neckSpike1, speed_idle * 1.5F, degree_idle * 0.4F, false, 2.0F, -0.1F, age, 1.0F);
        walk(neckSpike2, speed_idle * 1.5F, degree_idle * 0.4F, false, 3.0F, -0.1F, age, 1.0F);
        chainSwing(ENTIRE_HEAD, speed_walk, degree_walk * 0.75F, -3.0, f, f1);
        float speakProgress = ice.heads.speak[headIndex];
        lean("speak", Mth.sin((float) (speakProgress * Math.PI)) * 10.0F, 10.0F);
        float strikeProgress = ice.heads.strike[headIndex];
        lean("strike", strikeProgress, 10.0F);
        float breathProgress = ice.heads.breath[headIndex];
        lean("breath", breathProgress, 10.0F);
        Neck2.visible = ice.heads.severed != headIndex && !ice.heads.dead;
    }
}
