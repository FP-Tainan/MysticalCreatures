package net.mysticalcreatures.client.alex;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.ice.CitadelModel;

/** O minerador fantasma: o anão e o humano têm peças de mesmo nome e a mesma pose, a dos bichos de duas pernas do jogo. */
public final class UnderminerModel extends CitadelModel {
    /** No anão, a cabeça, os braços e as pernas saem do corpo; no humano, cada peça sai do chão. */
    private final boolean whole;
    private final ModelPart body, head, leftArm, rightArm, leftLeg, rightLeg;

    UnderminerModel(ModelPart root, String name, boolean whole) {
        super(root, name);
        this.whole = whole;
        body = part("body");
        head = part("head");
        leftArm = part("leftArm");
        rightArm = part("rightArm");
        leftLeg = part("leftLeg");
        rightLeg = part("rightLeg");
    }

    static UnderminerModel dwarf(ModelPart root) {
        return new UnderminerModel(root, "alex_underminer_dwarf", true);
    }

    static UnderminerModel human(ModelPart root) {
        return new UnderminerModel(root, "alex_underminer_human", false);
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        head.yRot = yaw * RAD;
        head.xRot = pitch * RAD;
        float step = f * 0.6662F, swing = ice.alex.swing;
        rightArm.xRot = -Mth.cos(step) * f1 * 0.5F - Mth.PI / 10.0F;
        leftArm.xRot = Mth.cos(step) * f1;
        rightLeg.xRot = Mth.cos(step) * 1.4F * f1;
        leftLeg.xRot = -Mth.cos(step) * 1.4F * f1;
        if (swing > 0.0F) {
            // a picaretada: o corpo gira com o braço, e as pernas ficam
            float turn = Mth.sin(Mth.sqrt(swing) * Mth.TWO_PI) * 0.2F, rest = 1.0F - swing, fall = 1.0F - rest * rest * rest * rest;
            body.yRot = turn;
            if (whole) {
                head.yRot -= turn;
                leftLeg.yRot -= turn;
                rightLeg.yRot -= turn;
            } else {
                rightArm.x = -Mth.cos(turn) * 5.0F;
                rightArm.z = Mth.sin(turn) * 5.0F;
                leftArm.x = Mth.cos(turn) * 5.0F;
                leftArm.z = -Mth.sin(turn) * 5.0F;
            }
            rightArm.xRot -= Mth.sin(fall * Mth.PI) * 1.2F - Mth.sin(swing * Mth.PI) * (head.xRot - 0.7F) * 0.75F;
            rightArm.yRot += turn * 2.0F;
            rightArm.zRot -= Mth.sin(swing * Mth.PI) * 0.4F;
            leftArm.xRot += turn;
        }
        float sway = Mth.cos(age * 0.09F) * 0.05F + 0.05F, lift = Mth.sin(age * 0.067F) * 0.05F;
        rightArm.zRot += sway;
        rightArm.xRot += lift;
        leftArm.zRot -= sway;
        leftArm.xRot -= lift;
    }

    /** Leva a mão direita para onde o item é desenhado. */
    void toHand(PoseStack poseStack) {
        poseStack.translate(0.0F, whole ? 0.25F : 0.2F, 0.0F);
        to("rightArm", poseStack);
        poseStack.translate(whole ? -0.03F : -0.1F, whole ? 0.5F : 0.45F, -0.15F);
    }
}
