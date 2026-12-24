package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;

/** O Lanterno: a bolha de luz que incha e murcha a cada sopro. */
public final class LanternModel extends MowzModel {
    private final ModelPart gel = part("body_box"), center = part("center"), bubbles = part("bubbles"), size = part("scaleController");

    public LanternModel(ModelPart root) {
        super(root, "mowz_lantern");
    }

    @Override
    protected void pose(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        keys("puff");
        keys("die");
        scale(gel, size.x, size.y, size.z);
        scale(bubbles, size.x, size.y, size.z);
        scale(center, size.x * 2.0F, size.y * 2.0F, size.z * 2.0F);
    }
}
