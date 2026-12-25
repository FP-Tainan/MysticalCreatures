package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.ice.Lean;

/** A pose do ModelVoidWorm do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class VoidWormModel extends CitadelModel {
    private final ModelPart middle, neck;

    public VoidWormModel(ModelPart whole) {
        super(whole, "alex_void_worm");
        middle = part("root");
        neck = part("neck");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        middle.xRot += pitch * RAD;
        middle.y += -3.0F - Math.clamp(pitch * -0.125F, -10.0F, 10.0F) * 0.3F;
        middle.z += -15.0F + f1 * 10.0F;
        neck.zRot += ice.alex.roll * RAD * 0.5F;
        lean("jaw", ice.lean(Lean.SNAP), 5.0F);
    }
}
