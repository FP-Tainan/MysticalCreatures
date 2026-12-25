package net.mysticalcreatures.client.small;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** O snuffle: bamboleia ao andar, treme para gelar e bate a língua; o filhote não tem corcova nem chifres. */
public final class SnuffleModel extends CitadelModel {
    private static final float LEAN = -0.0436F, TONGUE = 0.3927F;
    private final ModelPart body, hump, tongue, horns, right_front_leg, left_front_leg, right_hind_leg, left_hind_leg;

    public SnuffleModel(ModelPart root) {
        super(root, "small_snuffle");
        body = part("body");
        hump = part("hump");
        tongue = part("tongue");
        horns = part("horns");
        right_front_leg = part("right_front_leg");
        left_front_leg = part("left_front_leg");
        right_hind_leg = part("right_hind_leg");
        left_hind_leg = part("left_hind_leg");
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        horns.visible = hump.visible = !ice.baby;
        boolean shaking = state.mowz.anim == MowzAnim.SNUFFLE_SHAKE;
        body.xRot = LEAN + 0.2F * (shaking ? Mth.sin(age * 1.2F) : Mth.sin(f * 0.6F) * f1);
        body.zRot = 0.12F * (shaking ? Mth.cos(age * 0.6F) : Mth.cos(f * 0.2F) * f1);
        float step = Mth.cos(f * 0.45F) * f1;
        right_hind_leg.xRot = left_front_leg.xRot = step * 1.5F;
        left_hind_leg.xRot = right_front_leg.xRot = -step * 1.5F;
        right_hind_leg.zRot = right_front_leg.zRot = step * 0.15F;
        left_hind_leg.zRot = left_front_leg.zRot = -step * 0.15F;
        tongue.xRot = TONGUE + Mth.sin(age * (shaking || ice.carrying ? 0.8F : 0.12F)) * 0.2F;
    }
}
