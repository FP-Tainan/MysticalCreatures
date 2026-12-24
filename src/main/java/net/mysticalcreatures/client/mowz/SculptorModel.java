package net.mysticalcreatures.client.mowz;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.fangs.FangModel;
import net.mysticalcreatures.entity.mowz.MowzLook;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** O Escultor: as animações do original e, por cima, o respirar, o olhar, as contas do colar, a saia que segue as coxas e a manopla que se monta. */
public final class SculptorModel extends FangModel {
    public static final String NAME = "mowz_sculptor";
    /** A ordem em que a manopla se junta. */
    private static final String[] ASSEMBLY = {"centerRock", "sleeve", "rightRock1", "wrist", "pinky", "index", "thumb", "leftRock1", "leftRock2", "rightRock2"};
    /** Para onde cada conta foge do queixo, na vertical (para baixo) e em profundidade. */
    private static final float[][] BEADS = {{1.0F, 0.0F}, {1.0F, 0.0F}, {1.0F, 0.0F}, {0.5F, 0.25F}, {0.5F, 0.25F}, {0.5F, 1.0F}, {0.5F, 1.0F}, {0.25F, 0.75F}, {0.25F, 0.75F}};
    private static final float BREATH = 0.08F;

    private final ModelPart head = this.part("head"), headJoint = this.part("headJoint"), chest = this.part("chest"), chestJoint = this.part("chestJoint"), body = this.part("body"), mouth = this.part("mouth");
    private final ModelPart browL = this.part("eyebrowLeft"), browR = this.part("eyebrowRight"), backCloth = this.part("clothBack"), collar = this.part("prayer_beads");
    private final ModelPart footL = this.part("footLeft"), footR = this.part("footRight"), calfL = this.part("calfLeft"), calfR = this.part("calfRight"), thighL = this.part("thighLeft"), thighR = this.part("thighRight");
    private final ModelPart handL = this.part("handLeft"), handR = this.part("handRight"), armL = this.part("lowerArmLeft"), armR = this.part("lowerArmRight"), shoulderL = this.part("shoulderLeft"), shoulderR = this.part("shoulderRight");
    private final ModelPart front = this.part("skirtFront"), back = this.part("skirtBack"), cloth = this.part("clothFront"), cloth2 = this.part("clothFront2");
    private final ModelPart[] beads = new ModelPart[9], beard = {this.part("beard3"), this.part("beard4"), this.part("beard5Rot")};
    private final List<ModelPart> toBeard = this.path("beard2"), toCloth = this.path("clothFront");
    private final Side left = new Side("Left"), right = new Side("Right");

    /** Uma das metades da saia e os pontos por onde ela se guia. */
    private final class Side {
        final ModelPart joint, turn, panel;
        final List<ModelPart> toJoint, thigh, calf, end, frontEnd, backEnd;
        /** O quanto a coxa aponta para baixo. */
        float down;
        Vector3f knee = new Vector3f();

        Side(String side) {
            this.joint = SculptorModel.this.part("skirtJoint" + side);
            this.turn = SculptorModel.this.part("skirtJoint2" + side);
            this.panel = SculptorModel.this.part("skirt" + side);
            this.toJoint = SculptorModel.this.path("skirtJoint" + side);
            this.thigh = SculptorModel.this.path("thigh" + side);
            this.calf = SculptorModel.this.path("calf" + side);
            this.end = SculptorModel.this.path("skirtEnd" + side);
            this.frontEnd = SculptorModel.this.path("skirtFrontLoc" + side);
            this.backEnd = SculptorModel.this.path("skirtBackLoc" + side);
        }

        /** Gira a metade da saia o tanto que a coxa saiu da pose de descanso. */
        void follow(float side) {
            Vector3f hip = at(this.thigh), rest = at(this.end).add(-0.2F * side / 16.0F, 1.5F / 16.0F, 0.0F).sub(hip).normalize();
            this.knee = at(this.calf).sub(hip).normalize();
            this.down = (float) Math.pow(Math.max(this.knee.y, 0.0F), 3.0);
            this.joint.x -= side * Math.max(-0.9F * this.down, -0.7F);
            this.joint.z += Math.max(-0.7F * this.down, -0.5F);
            Quaternionf frame = turned(this.toJoint).invert();
            aim(this.turn, new Quaternionf().rotationTo(frame.transform(rest, new Vector3f()), frame.transform(this.knee, new Vector3f())));
        }
    }

    public SculptorModel() {
        super(NAME);
        for (int i = 0; i < this.beads.length; i++) this.beads[i] = this.part("bead" + (i + 1));
    }

    private static PoseStack walk(List<ModelPart> path) {
        PoseStack poseStack = new PoseStack();
        for (ModelPart part : path) part.translateAndRotate(poseStack);
        return poseStack;
    }

    /** Onde o osso está, em blocos, no espaço do modelo. */
    private static Vector3f at(List<ModelPart> path) {
        return walk(path).last().pose().transformPosition(new Vector3f());
    }

    private static Quaternionf turned(List<ModelPart> path) {
        Quaternionf turn = new Quaternionf();
        for (ModelPart part : path) turn.mul(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot));
        return turn;
    }

    private static void aim(ModelPart part, Quaternionf turn) {
        Vector3f angles = new Matrix3f().rotation(turn).getEulerAnglesZYX(new Vector3f());
        part.setRotation(angles.x, angles.y, angles.z);
    }

    @Override
    protected void finish(CreatureRenderState state) {
        MowzLook look = state.mowz;
        if (look.headLook) {
            float pitch = state.xRot * Mth.DEG_TO_RAD, yaw = Mth.wrapDegrees(state.yRot) * Mth.DEG_TO_RAD, torso = this.control("torsoAimController");
            this.head.xRot += pitch * (1.0F - torso);
            this.head.yRot += yaw * (1.0F - torso);
            this.chestJoint.xRot += pitch * torso;
            this.chestJoint.yRot += yaw * torso;
            this.breathe(state.ageInTicks * BREATH, this.control("idleAnimController"));
        }
        this.hide(this.control("handControllerLeft") == 0.0F ? "handClosedLeft" : "handOpenLeft");
        this.hide(this.control("handControllerRight") == 0.0F ? "handClosedRight" : "handOpenRight");
        this.collar();
        this.skirt();
        this.beard();
        this.gauntlet(this.control("gauntletProgressController"));
    }

    private void breathe(float time, float power) {
        float arms = power * (1.0F - this.control("idleAnimDisableArmsController")), late = Mth.sin(time + 0.5F), slow = Mth.sin(time + 1.5F);
        this.browL.y -= power * Mth.sin(time + 0.4F) * 0.1F;
        this.browR.y -= power * Mth.sin(time + 0.4F) * 0.1F;
        this.backCloth.xRot += power * Mth.sin(time - 1.0F) * 0.05F;
        this.footL.zRot += power * (-0.175F - late * 0.035F);
        this.calfL.zRot += power * (0.175F + late * 0.035F);
        this.thighL.zRot += power * (0.035F - slow * 0.035F);
        this.headJoint.xRot -= power * slow * 0.017F;
        this.chest.xRot += power * Mth.sin((time + 1.0F) * BREATH) * 0.017F;
        this.footR.yRot += 0.1309F;
        this.footR.zRot += power * (-0.35F + late * 0.035F);
        this.calfR.zRot += power * (0.567F - late * 0.035F);
        this.thighR.zRot += power * (-0.297F + slow * 0.035F);
        this.mouth.y += power * late * 0.1F;
        this.mouth.yScale = this.mouth.zScale + power * late * 0.05F;
        this.handL.yRot += arms * Mth.sin(time + 1.0F) * 0.05F;
        this.armL.xRot += arms * late * 0.05F;
        this.armL.yRot += arms * late * 0.05F;
        this.shoulderL.zRot += arms * Mth.sin(time - 0.5F) * 0.05F;
        this.handR.yRot -= arms * Mth.sin(time + 1.0F) * 0.05F;
        this.armR.xRot += arms * late * 0.05F;
        this.armR.yRot -= arms * late * 0.05F;
        this.shoulderR.zRot -= arms * Mth.sin(time - 0.5F) * 0.05F;
        this.body.xRot += power * Mth.cos(time + 0.5F) * 0.017F;
        this.body.y -= power * Mth.sin(time);
    }

    /** As contas saem de baixo do queixo quando ele olha para baixo. */
    private void collar() {
        Vector3f gaze = new Vector3f(0.0F, 0.0F, -1.0F).rotateY(-this.head.yRot).rotateX(-this.head.xRot);
        for (int i = 0; i < this.beads.length; i++) {
            ModelPart bead = this.beads[i];
            Vector3f way = new Vector3f(this.headJoint.x - this.collar.x - bead.x, this.collar.y + bead.y - this.headJoint.y, this.collar.z + bead.z - this.headJoint.z).normalize();
            float near = 3.0F * (float) Math.pow(Math.max(way.dot(gaze), 0.0F), 3.5) / Mth.sqrt(BEADS[i][0] * BEADS[i][0] + BEADS[i][1] * BEADS[i][1]);
            bead.y += BEADS[i][0] * near;
            bead.z += BEADS[i][1] * near;
        }
    }

    private void skirt() {
        this.left.follow(1.0F);
        this.right.follow(-1.0F);
        Vector3f legs = new Vector3f(0.0F, -this.left.knee.y - this.right.knee.y, this.left.knee.z + this.right.knee.z);
        float fold = (float) Mth.atan2(legs.y, legs.z);
        this.back.xRot += fold - 3.48F;
        this.front.xRot += Math.min(fold, -2.0F) - 3.48F;
        float turn = this.spread(this.front, this.left.frontEnd, this.right.frontEnd, 0.3F, 0.15F, 0.4F, 0.6F);
        this.spread(this.back, this.left.backEnd, this.right.backEnd, 0.15F, 0.1F, 0.0F, 0.5F);
        float straight = this.left.down * this.right.down, bent = Math.clamp(turn, -0.5F, 0.5F) * (1.0F - Math.min(1.0F, straight * 2.0F));
        this.right.panel.yRot -= bent - straight * 0.4F;
        this.left.panel.yRot -= bent + straight * 0.4F;
        this.cloth.setRotation(this.front.xRot, this.front.yRot, this.front.zRot);
        // a ponta do pano da frente cai sempre a prumo
        aim(this.cloth2, turned(this.toCloth).invert());
    }

    /** Estica o pano do meio entre as pontas das duas metades e devolve o quanto ele virou. */
    private float spread(ModelPart panel, List<ModelPart> left, List<ModelPart> right, float base, float wide, float least, float follow) {
        Vector3f one = at(right).mul(16.0F), gap = at(left).mul(16.0F).sub(one);
        panel.xScale *= Math.max(base + wide * gap.length(), least);
        float turn = (float) Mth.atan2(gap.z, gap.x);
        if (turn < 0.001F || turn > 3.141F) turn = 0.0F;
        panel.yRot = -turn * follow;
        panel.x += 0.5F * (one.x + gap.x * 0.5F);
        return turn;
    }

    /** A barba comprida pende: cada gomo desfaz um pouco do quanto a cabeça tombou. */
    private void beard() {
        Quaternionf frame = turned(this.toBeard);
        Vector3f gaze = turned(this.toBeard.subList(0, this.toBeard.indexOf(this.head) + 1)).transform(new Vector3f(0.0F, 0.0F, -1.0F));
        float fall = Math.clamp((float) Math.asin(Math.clamp(gaze.y, -1.0F, 1.0F)), -0.9F, 0.9F);
        for (ModelPart part : this.beard) {
            Quaternionf rest = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
            aim(part, new Quaternionf(frame).invert().rotateX(-fall * 0.3F).mul(frame).mul(rest));
        }
    }

    private void gauntlet(float progress) {
        if (progress <= 0.0F || progress > 1.15F) {
            this.hide("gauntlet");
            this.hide("gauntletUnparented");
            return;
        }
        for (int i = 0; i < ASSEMBLY.length; i++) {
            float turn = i / (float) ASSEMBLY.length + 0.2F;
            if (progress < turn) this.hide(ASSEMBLY[i]);
            if (progress >= turn || progress < turn - 0.1F) this.hide(ASSEMBLY[i] + "Unparented");
        }
    }

    /** Onde o cajado está: nas costas, na mão direita ou na esquerda. */
    String staffBone() {
        float where = this.control("staffController");
        return where <= -1.0F ? "itemHandRight" : where >= 1.0F ? "itemHandLeft" : "backItem";
    }
}
