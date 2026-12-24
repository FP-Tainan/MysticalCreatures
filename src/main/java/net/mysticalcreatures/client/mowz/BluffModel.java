package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.fangs.FangModel;

/** O Rochedo: as varas de pedra giram sem parar em volta do miolo, que balança. */
public final class BluffModel extends FangModel {
    private static final float RAD = Mth.PI / 180.0F;
    private final ModelPart root = this.part("root"), head = this.part("head"), core = this.part("core");
    private final ModelPart[] rings = {this.part("rotation1"), this.part("rotation2"), this.part("rotation3")};

    public BluffModel() {
        super("mowz_bluff");
    }

    @Override
    protected void finish(CreatureRenderState state) {
        if (!state.mowz.anim.name().equals("BLUFF_DIE")) {
            float age = state.ageInTicks;
            for (ModelPart ring : this.rings) ring.yRot -= age / 4.0F;
            this.core.yRot += age / 4.0F;
            this.core.y -= Mth.sin(age / 5.0F) * 0.8F;
            this.core.xRot -= Mth.sin(age / 9.0F);
        }
        this.head.xRot += state.xRot * RAD;
        this.root.yRot += Mth.wrapDegrees(state.yRot) * RAD;
    }
}
