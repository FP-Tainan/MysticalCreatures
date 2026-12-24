package net.mysticalcreatures.client.ice;

import net.minecraft.client.model.geom.ModelPart;
import net.mysticalcreatures.entity.mowz.MowzAnim;

public final class DreadGhoulModel extends CitadelModel {
    private final ModelPart body, head, armRight, armLeft, legRight, legLeft;

    public DreadGhoulModel(ModelPart root) {
        super(root, "ice_dread_ghoul");
        this.body = part("body");
        this.head = part("head");
        this.armRight = part("armRight");
        this.armLeft = part("armLeft");
        this.legRight = part("legRight");
        this.legLeft = part("legLeft");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        faceTarget(yaw, pitch, 1.0F, this.head);
        keys("slash");
        keys("spawn");
        if (this.look.anim == MowzAnim.DREAD_SPAWN && this.look.tick < 30) {
            swing(this.armRight, 0.5F, 0.5F, false, 2.0F, -0.7F, age, 1.0F);
            swing(this.armLeft, 0.5F, 0.5F, true, 2.0F, -0.7F, age, 1.0F);
            flap(this.armRight, 0.5F, 0.5F, true, 1.0F, 0.0F, age, 1.0F);
            flap(this.armLeft, 0.5F, 0.5F, true, 1.0F, 0.0F, age, 1.0F);
        }
        flap(this.armLeft, 0.05F, 0.15F, false, 2.0F, -0.1F, age, 1.0F);
        flap(this.armRight, 0.05F, 0.15F, true, 2.0F, -0.1F, age, 1.0F);
        walk(this.head, 0.05F, 0.1F, true, 1.0F, -0.05F, age, 1.0F);
        walk(this.legRight, 0.6F, 1.0F, false, 0.0F, 0.0F, f, f1);
        walk(this.legLeft, 0.6F, 1.0F, true, 0.0F, 0.0F, f, f1);
        flap(this.legRight, 0.6F, 0.1F, true, 3.0F, -0.05F, f, f1);
        flap(this.legLeft, 0.6F, 0.1F, true, 3.0F, 0.05F, f, f1);
        flap(this.body, 0.6F, 0.1F, true, 1.0F, 0.0F, f, f1);
        walk(this.armRight, 0.6F, 1.0F, true, -2.0F, 0.0F, f, f1);
        walk(this.armLeft, 0.6F, 1.0F, false, -2.0F, 0.0F, f, f1);
        flap(this.armRight, 0.6F, 0.8F, true, -2.0F, -0.1F, f, f1);
        flap(this.armLeft, 0.6F, 0.8F, true, -2.0F, 0.1F, f, f1);
        flap(this.head, 0.6F, 0.2F, false, 0.0F, 0.0F, f, f1);
    }
}
