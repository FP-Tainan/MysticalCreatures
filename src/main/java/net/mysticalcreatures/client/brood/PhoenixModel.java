package net.mysticalcreatures.client.brood;

import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;

/** O corpo das fênix: as asas nunca param, no chão ou no ar, e as pernas só andam no chão. A sela é uma peça dele. */
final class PhoenixModel extends EntityModel<CreatureRenderState> {
    private static final String NAME = "phoenix_bird";
    private static final String[] TIPS = {"UpperWing", "UpperWingFrame"}, ROOTS = {"LowerWing", "LowerWingFrame"};
    private final Map<String, ModelPart> parts;

    PhoenixModel() {
        super(JsonModels.bake(NAME));
        this.parts = JsonModels.parts(this.root(), NAME);
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        this.parts.get("saddle").visible = state.ice.alex.gear;
        // a ponta e a raiz da asa batem juntas, cada uma do seu ângulo
        float beat = Mth.cos(state.ageInTicks * 0.5F) * Mth.PI * 0.2F;
        this.wing(TIPS, beat - 2.70526F, -beat - 0.4363323F);
        this.wing(ROOTS, beat - Mth.PI * 7.0F / 9.0F, -beat - Mth.PI * 2.0F / 9.0F);
        float reach = state.ice.flying ? 0.0F : 1.4F * state.walkAnimationSpeed;
        this.leg("left", Mth.cos(state.walkAnimationPos * 0.6662F + Mth.PI) * reach);
        this.leg("right", Mth.cos(state.walkAnimationPos * 0.6662F) * reach);
    }

    private void wing(String[] pieces, float right, float left) {
        for (String piece : pieces) {
            this.parts.get("right" + piece).zRot = right;
            this.parts.get("left" + piece).zRot = left;
        }
    }

    private void leg(String side, float swing) {
        for (String piece : new String[] {"Thigh", "Leg", "Foot", "Toe"}) this.parts.get(side + piece).xRot += swing;
    }
}
