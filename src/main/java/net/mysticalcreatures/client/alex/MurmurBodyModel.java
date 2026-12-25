package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelMurmurBody do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MurmurBodyModel extends CitadelModel {
    private final ModelPart body, arms;

    public MurmurBodyModel(ModelPart root) {
        super(root, "alex_murmur_body");
        body = part("body");
        arms = part("arms");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float walkSpeed = 0.9F;
        float walkDegree = 0.6F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.1F;
        body.y -= Mth.abs(Mth.sin(0.9F * f) * f1 * 4.0F);
        walk(arms, walkSpeed * 2.0F, walkDegree * 0.3F, false, -1.0F, 0.15F, f, f1);
        swing(arms, walkSpeed, walkDegree * 0.3F, false, -3.0F, 0.0F, f, f1);
        lean("limbSwingAmount", f1, 1.0F);
        walk(arms, idleSpeed, idleDegree, false, -1.0F, 0.15F, age, 1.0F);
    }
}
