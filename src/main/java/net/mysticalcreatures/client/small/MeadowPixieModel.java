package net.mysticalcreatures.client.small;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;

/** A fada do prado: um corpinho redondo e duas asas que batem sem parar. */
public final class MeadowPixieModel extends CitadelModel {
    private final ModelPart left_wing, right_wing;

    public MeadowPixieModel(ModelPart root) {
        super(root, "small_meadow_pixie");
        left_wing = part("left_wing");
        right_wing = part("right_wing");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        left_wing.yRot = Mth.cos(age * 1.7F) * Mth.HALF_PI * 0.5F + Mth.HALF_PI * 0.25F;
        right_wing.yRot = -left_wing.yRot;
    }
}
