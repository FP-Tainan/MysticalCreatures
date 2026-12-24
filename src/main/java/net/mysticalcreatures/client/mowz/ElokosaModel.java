package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.fangs.FangModel;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzLook;

/** A Elokosa: um arquivo com os dois corpos, o da noite e o do dia, que só aparecem juntos no meio da troca. */
public final class ElokosaModel extends FangModel {
    public static final String NAME = "mowz_elokosa";
    /** Na ordem de {@code MowzLook.values}: frente, trás, esquerda, direita e a corrida; e os do dia. */
    private final Gaits gaits = new Gaits(NAME, this::part, 0.65F, "walkForward", "walkBackward", "walkLeft", "walkRight", "run", "walkDay", "runDay");
    private final ModelPart top = this.part("root_shared"), night = this.part("root"), head = this.part("headLook"), dayHead = this.part("head_day");
    private final ModelPart arm = this.part("rightArm"), hand = this.part("rightHand"), dayArm = this.part("ArmR_Joint_day"), dayHand = this.part("HandR_day");
    private final ModelPart[] tufts = {this.part("tuft1"), this.part("tuft2"), this.part("tuft3"), this.part("tuft4")};
    private final ModelPart[] tail = {this.part("tail1"), this.part("tail2"), this.part("tail3"), this.part("tail4"), this.part("tail5"), this.part("tail6")};

    public ElokosaModel() {
        super(NAME);
    }

    @Override
    protected void finish(CreatureRenderState state) {
        MowzLook look = state.mowz;
        float form = -this.control("whichFormController");
        if (form <= 0.1F) this.hide(look.active ? "root_day" : "root");
        else if (form >= 1.0F) this.hide("root_day");
        boolean howler = look.side;
        float size = howler ? 1.185F : 1.085F;
        scale(this.top, size);
        if (howler) {
            scale(this.tail[0], 0.91561186F);
            for (ModelPart tuft : this.tufts) tuft.yScale *= 1.18F;
            this.hide("tailTuft");
        } else {
            this.hide("scythe");
            this.hide("beard");
        }
        float pitch = state.xRot * Mth.DEG_TO_RAD, yaw = Mth.wrapDegrees(state.yRot) * Mth.DEG_TO_RAD;
        if (look.anim == MowzAnim.ELOKOSA_LEAP_START_GROUND || look.anim == MowzAnim.ELOKOSA_LEAP_START_WALL || look.anim == MowzAnim.ELOKOSA_LEAP_START_CEILING) this.night.xRot = pitch * 0.2F;
        if (look.headLook) {
            this.head.xRot += pitch;
            this.head.yRot += yaw;
            this.dayHead.xRot += pitch;
            this.dayHead.yRot += yaw;
        }
        // sem bloco em cima na parede, a mão direita desce
        float low = this.control("wallClingController") * look.values[5];
        this.arm.xRot += 0.75F * low;
        this.arm.yRot -= 0.3F * low;
        this.hand.zRot += 0.4F * low;
        this.hand.xRot += 0.3F * low;
        this.dayArm.xRot += low;
        this.dayArm.yRot += 0.2F * low;
        this.dayHand.xRot += 0.8F * low;
        this.dayHand.yRot += 0.8F * low;
        // a cauda atrasa na virada e sobe na queda
        float loose = 1.0F - this.control("tailPhysicsBlendController");
        for (ModelPart part : this.tail) {
            part.yRot -= look.values[7] * 0.45F * loose;
            part.xRot -= look.values[6] * 0.4F * loose;
        }
        float move = Math.min(0.7F, state.walkAnimationSpeed * 2.0F), power = this.control("locomotionAnimController"), run = look.values[4];
        for (int i = 0; i < 4; i++) this.gaits.add(i, state.walkAnimationPos, move * power * look.values[i] * (1.0F - run));
        this.gaits.add(4, state.walkAnimationPos, move * power * run);
        this.gaits.add(5, state.walkAnimationPos, Math.min(move, 0.5F) * power * (1.0F - run));
        this.gaits.add(6, state.walkAnimationPos, move * move * power * run);
    }

    /** O quanto o corpo está tomado pela sombra da troca. */
    float shade() {
        return Math.clamp(-this.control("transformTextureController"), 0.0F, 1.0F);
    }

    private static void scale(ModelPart part, float size) {
        part.xScale *= size;
        part.yScale *= size;
        part.zScale *= size;
    }
}
