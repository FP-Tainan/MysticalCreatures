package net.mysticalcreatures.client.mowz;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.fangs.FangModel;
import net.mysticalcreatures.entity.mowz.MowzLook;

/** O modelo GeckoLib do Umvuthi: as pernas que ele cruza em cima do trono, a respiração, a barriga que balança e as penas que se arrepiam. */
public final class ChiefModel extends FangModel {
    public static final String NAME = "mowz_umvuthi";
    /** As penas: o eixo em que cada fileira levanta, e se é para o outro lado. */
    private static final String[] X = names("neckFeathersFront", 4, "chestFeathersFront", 3, "chestFeathersLeft", 3, "chestFeathersRight", 3, "bellyFeathersFront", 3, "bellyFeathersRight", 5, "bellyFeathersLeft", 5, "chestDraperyFront", 0),
            X_BACK = names("neckFeathersBack", 5, "chestDraperyBack", 0), Z = names("neckFeathersRight", 5, "chestDraperyRight", 0), Z_BACK = names("neckFeathersLeft", 5, "chestDraperyLeft", 0);

    private record Feather(ModelPart part, boolean side, float way, float phase) {}

    private final List<Feather> feathers = new ArrayList<>();
    private final ModelPart body = this.part("body"), chest = this.part("chest"), stomach = this.part("stomach"), tail = this.part("tail"), neck = this.part("neck"), neck2 = this.part("neck2"), head = this.part("head"),
            headJoint = this.part("headJoint"), mask = this.part("mask"), leftArm = this.part("leftArmJoint"), rightArm = this.part("rightArmJoint"), leftLowerArm = this.part("leftLowerArm"), rightLowerArm = this.part("rightLowerArm"),
            leftHand = this.part("leftHand"), rightHand = this.part("rightHand"), leftThigh = this.part("leftThigh"), rightThigh = this.part("rightThigh"), leftCalf = this.part("leftCalf"), rightCalf = this.part("rightCalf"),
            leftAnkle = this.part("leftAnkle"), rightAnkle = this.part("rightAnkle"), leftFoot = this.part("leftFoot"), rightFoot = this.part("rightFoot");

    public ChiefModel() {
        super(NAME);
        this.plume(X, false, 1.0F);
        this.plume(X_BACK, false, -1.0F);
        this.plume(Z, true, 1.0F);
        this.plume(Z_BACK, true, -1.0F);
    }

    private static String[] names(Object... rows) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < rows.length; i += 2) {
            int count = (int) rows[i + 1];
            if (count == 0) names.add((String) rows[i]);
            for (int k = 1; k <= count; k++) names.add((String) rows[i] + k);
        }
        return names.toArray(String[]::new);
    }

    private void plume(String[] bones, boolean side, float way) {
        for (String bone : bones) {
            // a altura do osso no modelo dá o atraso da onda
            float y = 24.0F, z = 0.0F;
            for (ModelPart part : this.path(bone)) {
                y -= part.getInitialPose().y();
                z += part.getInitialPose().z();
            }
            // estas duas fileiras da barriga ficam por baixo e levantam para o outro lado
            boolean under = bone.equals("bellyFeathersFront2") || bone.equals("bellyFeathersRight3") || bone.equals("bellyFeathersLeft3");
            this.feathers.add(new Feather(this.part(bone), side, under ? -way : way, y * -0.15F + z * -0.1F));
        }
    }

    @Override
    protected void finish(CreatureRenderState state) {
        MowzLook look = state.mowz;
        float time = state.ageInTicks, lift = look.values[0], down = 1.0F - lift;
        // as coxas sobem e se abrem
        this.leftThigh.xRot -= lift;
        this.rightThigh.xRot -= lift;
        this.leftThigh.zRot += 1.5F * lift;
        this.rightThigh.zRot -= 1.5F * lift;
        this.leftThigh.yRot += 0.5F * lift;
        this.rightThigh.yRot -= 0.5F * lift;
        float raise = this.control("featherRaiseController");
        if (look.headLook) {
            float pitch = state.xRot * Mth.DEG_TO_RAD, yaw = Math.clamp(Mth.wrapDegrees(state.yRot), -140.0F, 140.0F) * Mth.DEG_TO_RAD;
            for (ModelPart part : new ModelPart[] {this.neck, this.neck2, this.head}) {
                part.xRot += pitch / 3.0F;
                part.yRot += yaw / 3.0F;
            }
            float sin = Mth.sin(time * 0.08F), cos = Mth.cos(time * 0.08F);
            raise += Mth.sin((time - 1.2F) * 0.08F) * 0.1F;
            this.body.xRot -= sin * 0.035F;
            this.chest.y -= -0.7F + sin * 0.014F;
            this.chest.xRot += sin * 0.017F;
            this.neck.xRot += Mth.cos((time - 0.3F) * 0.08F) * 0.052F;
            this.neck2.xRot += Mth.cos((time - 0.5F) * 0.08F) * 0.052F;
            this.headJoint.xRot -= Mth.cos((time - 0.6F) * 0.08F) * 0.1F;
            this.leftArm.xRot -= sin * 0.052F;
            this.rightArm.xRot -= sin * 0.052F;
            this.leftLowerArm.yRot += cos * 0.035F;
            this.rightLowerArm.yRot -= cos * 0.035F;
            this.leftHand.yRot += sin * 0.087F;
            this.rightHand.yRot -= sin * 0.087F;
            this.leftThigh.yRot += cos * 0.052F * down - sin * 0.035F * lift;
            this.rightThigh.yRot -= cos * 0.052F * down - sin * 0.035F * lift;
            this.leftThigh.zRot -= sin * 0.052F * down;
            this.rightThigh.zRot += sin * 0.052F * down;
            float calf = Mth.sin((time - 0.2F) * 0.08F) * 0.087F * down, ankle = Mth.cos((time - 0.2F) * 0.08F) * 0.087F * down, foot = Mth.cos((time - 0.4F) * 0.08F) * 0.14F;
            this.leftCalf.xRot -= calf;
            this.rightCalf.xRot -= calf;
            this.leftAnkle.xRot += ankle;
            this.rightAnkle.xRot += ankle;
            this.leftFoot.xRot += foot;
            this.rightFoot.xRot += foot;
            float aim = this.control("armAimController");
            this.leftArm.xRot += pitch * aim;
            this.leftArm.yRot += yaw * aim;
        }
        float jiggle = this.control("bellyBounceController") * 0.1F * Mth.cos(2.5F * time);
        this.stomach.xScale += jiggle;
        this.stomach.yScale += jiggle;
        this.stomach.zScale += jiggle;
        this.chest.y -= jiggle * 3.0F;
        this.leftThigh.x -= jiggle * 5.0F;
        this.rightThigh.x += jiggle * 5.0F;
        this.tail.z += jiggle * 4.0F;
        float shake = this.control("featherShakeController") * 0.13F;
        for (Feather feather : this.feathers) {
            float turn = feather.way * (shake * Mth.cos(1.4F * time + feather.phase) + raise);
            if (feather.side) feather.part.zRot += turn;
            else feather.part.xRot -= turn;
        }
        this.mask.xScale = 1.0F / this.body.xScale;
        this.mask.yScale = 1.0F / this.body.yScale;
        this.mask.zScale = 1.0F / this.body.zScale;
    }
}
