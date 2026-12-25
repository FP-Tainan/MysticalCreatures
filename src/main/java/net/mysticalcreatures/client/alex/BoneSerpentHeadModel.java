package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelBoneSerpentHead do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class BoneSerpentHeadModel extends CitadelModel {
    private final ModelPart head, jaw;

    public BoneSerpentHeadModel(ModelPart root) {
        super(root, "alex_bone_serpent_head");
        head = part("head");
        jaw = part("jaw");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        head.xRot = pitch * RAD;
        float walkSpeed = 0.35F;
        float walkDegree = 3.0F;
        float idleSpeed = 0.1F;
        float idleDegree = 0.2F;
        walk(jaw, idleSpeed * 0.5F, idleDegree * 0.3F, false, -1.2F, 0.0F, age, 1.0F);
        head.y += Mth.sin(f * walkSpeed) * f1 * walkDegree - f1 * walkDegree;
        walk(jaw, walkSpeed * 1.0F, walkDegree * 0.03F, false, -1.2F, 0.0F, f, f1);
        head.y += Mth.sin(age * idleSpeed) * idleDegree - idleDegree;
    }
}
