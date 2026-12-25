package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelCentipedeHead do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class CentipedeHeadModel extends CitadelModel {
    private final ModelPart antenna_left, antenna_right, fangs;

    public CentipedeHeadModel(ModelPart root) {
        super(root, "alex_centipede_head");
        antenna_left = part("antenna_left");
        antenna_right = part("antenna_right");
        fangs = part("fangs");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        swing(antenna_left, 0.25F, 0.35F, true, 1.0F, -0.1F, age, 1.0F);
        swing(antenna_right, 0.25F, 0.35F, false, 1.0F, -0.1F, age, 1.0F);
        swing(fangs, 0.25F, 0.035F, false, 0.0F, 0.0F, age, 1.0F);
        fangs.z = -6.2F;
    }
}
