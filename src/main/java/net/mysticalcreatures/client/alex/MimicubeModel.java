package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelMimicube do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class MimicubeModel extends CitadelModel {
    private final ModelPart body, innerbody;

    public MimicubeModel(ModelPart root) {
        super(root, "alex_mimicube");
        body = part("body");
        innerbody = part("innerbody");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float idleSpeed = 0.1F;
        float idleDegree = 1.0F;
        bob(innerbody, idleDegree, idleSpeed, false, f, f1);
        flap(innerbody, idleSpeed * 1.3F, idleDegree * 0.05F, false, 2.0F, 0.0F, age, 1.0F);
        innerbody.y -= ice.alex.squish * 5.0F;
        scale(body, 1.0F, 1.0F + ice.alex.squish, 1.0F);
    }
}
