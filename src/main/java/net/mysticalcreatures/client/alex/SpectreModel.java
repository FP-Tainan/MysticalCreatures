package net.mysticalcreatures.client.alex;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A pose do ModelSpectre do original, traduzida por tools/ModeloCitadel.js e acertada à mão. */
public final class SpectreModel extends CitadelModel {
    private final ModelPart middle, spine, tail, wing_left, wing_right;

    public SpectreModel(ModelPart whole) {
        super(whole, "alex_spectre");
        middle = part("root");
        spine = part("spine");
        tail = part("tail");
        wing_left = part("wing_left");
        wing_right = part("wing_right");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        float flySpeed = 0.2F;
        float flyDegree = 0.6F;
        swing(spine, flySpeed, flyDegree * 0.05F, false, 0.0F, 0.0F, age, 1.0F);
        swing(tail, flySpeed, flyDegree * 0.7F, true, 3.0F, 0.0F, age, 1.0F);
        flap(wing_left, flySpeed, flyDegree * 0.85F, true, 7.0F, 0.0F, age, 1.0F);
        flap(wing_right, flySpeed, flyDegree * 0.85F, false, 7.0F, 0.0F, age, 1.0F);
        walk(middle, flySpeed, flyDegree * 0.15F, true, 7.3F, 0.0F, age, 1.0F);
        middle.xRot += ice.alex.dip * RAD;
    }
}
