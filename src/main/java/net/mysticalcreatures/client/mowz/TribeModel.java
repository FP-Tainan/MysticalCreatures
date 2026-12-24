package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.fangs.FangModel;
import net.mysticalcreatures.entity.mowz.MowzLook;

/**
 * O modelo GeckoLib da tribo Umvuthana; o andar dela é feito de ondas ({@link Gaits}).
 */
public final class TribeModel extends FangModel {
    public static final String NAME = "mowz_umvuthana";
    /** Na ordem de {@code MowzLook.values}: frente, trás, esquerda, direita e a corrida. */
    private final Gaits gaits = new Gaits(NAME, this::part, 1.4F, "walkForward", "walkBackward", "walkLeft", "walkRight", "run");
    private final ModelPart top = this.part("root"), head = this.part("head"), neck = this.part("neck"), hips = this.part("hips"), mask = this.part("mask");

    public TribeModel() {
        super(NAME);
    }

    @Override
    protected void finish(CreatureRenderState state) {
        MowzLook look = state.mowz;
        boolean raptor = look.mask.equals("fury"), elite = raptor || look.mask.equals("faith");
        for (String bone : new String[] {"crest1", "crestLeft", "crestRight"}) if (!elite) this.hide(bone);
        this.hide(raptor ? "leftIndexClaw" : "leftIndexTalon");
        this.hide(raptor ? "rightIndexClaw" : "rightIndexTalon");
        float size = elite ? 0.93F : 0.83F;
        this.top.xScale *= size;
        this.top.yScale *= size;
        this.top.zScale *= size;
        // o corpo se encolhe para dentro da máscara, e ela não
        if (!state.actionRole.startsWith("teleport")) {
            this.mask.xScale = 1.0F / this.hips.xScale;
            this.mask.yScale = 1.0F / this.hips.yScale;
            this.mask.zScale = 1.0F / this.hips.zScale;
        }
        if (look.headLook) {
            float pitch = state.xRot * Mth.DEG_TO_RAD / 2.0F, yaw = Mth.wrapDegrees(state.yRot) * Mth.DEG_TO_RAD / 2.0F;
            this.head.xRot += pitch;
            this.head.yRot += yaw;
            this.neck.xRot += pitch;
            this.neck.yRot += yaw;
        }
        float power = Math.min(0.7F, state.walkAnimationSpeed * 2.0F) * this.control("locomotionAnimController"), run = look.values[4];
        if (power <= 0.001F) return;
        for (int i = 0; i < 5; i++) this.gaits.add(i, state.walkAnimationPos, power * (i == 4 ? run : look.values[i] * (1.0F - run)));
    }

    /** O osso que leva a máscara agora: o rosto, ou a mão que acabou de tirá-la. */
    String maskBone() {
        return this.control("maskPlacementSwitchController") >= 1.0F ? "maskHand" : "maskTwitcher";
    }
}
