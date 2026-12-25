package net.mysticalcreatures.client.alex;

import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.JsonModels;

/** Um anel da centopeia, ou a ponta dela: as patas de cada um andam um pouco depois das do da frente. */
final class CentipedeLinkModel extends Model<CentipedeLinkModel.Step> {
    /** A vez deste anel na fila e o passo da cabeça. */
    record Step(int index, float f, float f1, float age) {}

    private static final float SPEED = 1.5F, DEGREE = 0.85F;
    private final Map<String, ModelPart> parts;
    private final boolean tail;

    CentipedeLinkModel(boolean tail) {
        this(tail, JsonModels.bake(tail ? "alex_centipede_tail" : "alex_centipede_body"));
    }

    private CentipedeLinkModel(boolean tail, ModelPart root) {
        super(root, RenderTypes::entityCutout);
        this.tail = tail;
        this.parts = JsonModels.parts(root, tail ? "alex_centipede_tail" : "alex_centipede_body");
    }

    @Override
    public void setupAnim(Step step) {
        super.setupAnim(step);
        float offset = (step.index + 1) * Mth.HALF_PI, late = offset * Mth.HALF_PI;
        if (this.tail) {
            this.pair(step, "leftLegTailF", "leftLeg2TailF", true, offset);
            this.pair(step, "leftLegTailB", "leftLegTailB2", true, offset + 0.5F);
            this.pair(step, "rightLegTailF", "rightLeg2TailF", false, offset);
            this.pair(step, "rightLegTailB", "rightLegTailB2", false, offset + 0.5F);
            float wag = Mth.cos(step.f * SPEED + offset + 1.0F) * DEGREE * 0.2F * step.f1;
            ModelPart left = this.parts.get("leftTail"), right = this.parts.get("rightTail");
            left.yRot -= wag;
            right.yRot += wag;
            left.xRot -= Mth.cos(step.age * 0.25F + offset + 1.5F) * 0.35F - 0.5F;
            right.xRot += Mth.cos(step.age * 0.25F + offset + 1.5F) * 0.35F + 0.5F;
        } else {
            this.pair(step, "leftLegBodyF", "leftLeg2BodyF", true, offset);
            this.pair(step, "leftLegBodyB", "leftLeg2BodyB", true, offset + 0.5F);
            this.pair(step, "rightLegBodyF", "rightLegBodyF2", false, offset);
            this.pair(step, "rightLegBodyB", "rightLegBodyB2", false, offset + 0.5F);
        }
        this.parts.get(this.tail ? "tail" : "body").y += (Mth.sin(step.f * SPEED - late) - 1.0F) * step.f1 * DEGREE;
    }

    /** A coxa vai e volta, e a canela sobe e desce. */
    private void pair(Step step, String thigh, String shin, boolean left, float offset) {
        float side = left ? -1.0F : 1.0F, turn = Mth.cos(step.f * SPEED + offset);
        this.parts.get(thigh).yRot += side * turn * DEGREE * step.f1;
        this.parts.get(shin).zRot += side * (turn * DEGREE * 0.5F + 0.1F) * step.f1;
    }
}
