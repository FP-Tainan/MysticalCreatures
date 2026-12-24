package net.mysticalcreatures.client.mowz;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.NagaTail;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A Naga: as asas que dobram e esticam a membrana entre os dedos, a mandíbula e a cauda que balança por conta própria. */
public final class NagaModel extends MowzModel {
    private static final float FAN = 0.61087F;
    private final ModelPart body = part("body"), neck = part("neck"), headJoint = part("headJoint"), jaw = part("jaw"), teethUpper = part("teethUpper"), underHead = part("underHead");
    private final ModelPart rootPart = part("root"), bodyBox = part("body_box"), neckBox = part("neck_box");
    /** Peças sem desenho que só guardam contas das animações: o quanto as asas fecham, o inchaço da garganta e o mergulho. */
    private final ModelPart wingFolder = part("wingFolder"), scaler = part("scaler"), swooper = part("swooper");
    private final Wing right = new Wing("R", 1.0F), left = new Wing("L", -1.0F);
    private final ModelPart backFin1 = part("backFin1"), backFin1Reversed = part("backFin1Reversed"), backFin2 = part("backFin2"), backFin2Reversed = part("backFin2Reversed"), tailFin = part("tailFin");
    private final ModelPart[] tail = parts("tail1", "tail2", "tail3", "tail4", "tail5"), mouth = parts("root", "body", "neck", "headJoint", "mouthSocket");
    private final ModelPart tail6 = part("tail6"), tailEnd = part("tailEnd");

    /** Uma asa; as contas da esquerda são as da direita ao contrário. */
    private final class Wing {
        final float way;
        final ModelPart joint, shoulder, upperArm, lowerArmJoint, lowerArm, handJoint, hand, backWing;
        final ModelPart[] fingers, webs;

        Wing(String side, float way) {
            this.way = way;
            this.joint = part("shoulder" + side + "Joint");
            this.shoulder = part("shoulder1_" + side);
            this.upperArm = part("upperArm_" + side);
            this.lowerArmJoint = part("lowerArmJoint_" + side);
            this.lowerArm = part("lowerArm_" + side);
            this.handJoint = part("handJoint_" + side);
            this.hand = part("hand_" + side);
            this.backWing = part("backWing_" + side);
            this.fingers = parts("wingFrame1_" + side, "wingFrame2_" + side, "wingFrame3_" + side, "wingFrame4_" + side);
            this.webs = parts("wingWebbing1_" + side, "wingWebbing2_" + side, "wingWebbing3_" + side, "wingWebbing4_" + side, "wingWebbing5_" + side, "wingWebbing6_" + side);
        }

        void beat(float speed, float degree, float backDegree, float timing, float backTiming, float lean, float f) {
            boolean invert = this.way < 0.0F;
            flap(this.shoulder, speed, degree, invert, timing, lean, f, 1.0F);
            flap(this.lowerArmJoint, speed, 0.7F * degree, invert, -0.6F + timing, 0.0F, f, 1.0F);
            flap(this.handJoint, speed, 0.6F * degree, invert, -1.2F + timing, 0.0F, f, 1.0F);
            flap(this.backWing, speed, backDegree * degree, invert, backTiming, -0.2F, f, 1.0F);
        }

        void fold(float fold) {
            float turn = fold * this.way;
            this.shoulder.yRot += 0.8F * turn;
            this.upperArm.yRot += 0.3F * turn;
            this.lowerArm.yRot -= 2.7F * turn;
            this.hand.yRot += 1.8F * turn;
            this.fingers[0].yRot += 0.8F * turn;
            this.fingers[1].yRot += 0.3F * turn;
            this.fingers[2].yRot -= 0.2F * turn;
            this.fingers[3].yRot -= 0.7F * turn;
        }

        /** Cada pedaço de membrana fica no meio dos dois dedos que a seguram e encolhe quando eles se juntam. */
        void web() {
            for (int i = 0; i < 3; i++) {
                float gap = (this.fingers[i + 1].yRot - this.fingers[i].yRot) * this.way, size = 0.8F * gap / FAN + 0.2F;
                this.webs[i].yRot += (gap - FAN) / 2.0F * this.way;
                scale(this.webs[i], 1.0F - size * 0.07F, 1.0F, size);
            }
            float hand = this.hand.yRot * this.way, size = 1.0F - 0.5F * hand;
            this.webs[3].yRot -= (this.fingers[3].yRot * this.way + hand - 1.8326F) / 2.0F * this.way;
            scale(this.webs[3], 1.0F - size * 0.02F, 1.0F, size);
            float open = (this.shoulder.yRot - this.shoulder.getInitialPose().yRot()) * this.way;
            this.webs[4].x += 12.0F * this.upperArm.yRot / FAN;
            scale(this.webs[4], 2.0F - open / 1.5F, 1.0F, 0.915F - open / 1.2F);
            scale(this.webs[5], 1.0F + open / 4.0F, 1.0F, 1.0F - open / 1.6F);
            this.webs[5].x -= 14.0F * open * this.way;
            // um fio de distância entre as membranas que se cruzam
            this.webs[3].y -= 0.01F;
            this.webs[4].y += 0.01F;
            this.webs[2].y += 0.01F;
        }
    }

    public NagaModel(ModelPart root) {
        super(root, "mowz_naga");
    }

    @Override
    protected void pose(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        settle();
        float hover = look.values[0], flapping = look.values[1];
        idle(age, hover, flapping, headYaw, headPitch);
        if (look.anim == MowzAnim.NAGA_FLAP) keys("flap");
        if (look.anim == MowzAnim.NAGA_SPIT) spit();
        if (look.anim == MowzAnim.NAGA_SWOOP) swoop(age);
        keys("hurt_to_fall");
        keys("land");
        keys("get_up");
        keys("die_air");
        keys("die_ground");
        keys("tail_demo");
        // a batida das animações: o quanto a peça das asas girou é o ponto da batida
        float speed = 0.27F, degree = 1.1F * (1.0F - (float) Math.pow(Math.sin(wingFolder.xRot * Math.PI - Math.PI / 2.0), 8.0)), beat = (wingFolder.xRot * Mth.TWO_PI - Mth.HALF_PI) / speed;
        float folder = 0.5F * Mth.cos(beat * speed + 1.4F) + 0.5F;
        fold(degree * (0.9F * folder + 0.05F));
        right.beat(speed, degree, 1.0F, 0.0F, -0.5F, 0.0F, beat);
        left.beat(speed, degree, 1.0F, 0.0F, -0.5F, 0.0F, beat);
        if (look.anim != MowzAnim.NAGA_DIE_AIR) {
            float glide = 1.0F - hover, pitch = -headPitch * RAD;
            rootPart.xRot += pitch * glide;
            left.joint.xRot -= Math.min(pitch, 0.0F) * glide * (1.0F - folder);
            right.joint.xRot -= Math.min(pitch, 0.0F) * glide * (1.0F - folder);
            fold(Math.clamp(pitch, 0.1F, 0.8F) * glide * (1.0F - flapping) * folder);
            body.zRot -= 10.0F * look.values[2] * RAD * glide;
        }
        float open = Math.min(jaw.xRot, 1.0F);
        scale(teethUpper, 1.0F, 1.0F, 0.5F + 0.5F * open);
        scale(underHead, 1.0F, 1.0F, 1.0F - 0.2F * open);
        underHead.z += 1.2F * open;
        right.fold(wingFolder.x);
        left.fold(wingFolder.y);
        right.web();
        left.web();
        tailFin.y -= 0.1F;
        drag();
    }

    private void fold(float by) {
        wingFolder.x += by;
        wingFolder.y += by;
    }

    /** Os acertos finos que o original faz antes de qualquer pose. */
    private void settle() {
        right.backWing.x -= 2.0F;
        left.backWing.x += 2.0F;
        scale(part("teethLower"), 1.01F);
        settle("spike2joint", 0.99F, 0.28F, -0.15F);
        settle("spike3joint", 0.99F, 0.28F, -0.15F);
        scale(part("spike3Bottom"), 1.0F, 1.8F, 1.0F);
        settle("spike4joint", 0.993F, 0.35F, 0.7F);
        settle("spike5joint", 1.02F, 0.15F, -0.42F);
        scale(part("tail1_box"), 1.03F, 1.0F, 1.0F);
        rootPart.y += 22.0F;
        backFin1.x += 0.003F;
        backFin1Reversed.x -= 0.02F;
        backFin2.x += 0.0015F;
        backFin2Reversed.x -= 0.02F;
        left.handJoint.y += 0.01F;
        right.handJoint.y += 0.01F;
        // o avesso de cada membrana
        for (Wing wing : new Wing[] {right, left}) {
            String side = wing == right ? "_RReversed" : "_LReversed";
            float[] width = {53.0F, 50.0F, 43.0F, 31.0F, -4.0F, 4.0F};
            reverse("backWing" + side, -30.0F * wing.way);
            for (int i = 0; i < width.length; i++) reverse("wingWebbing" + (i + 1) + side, -width[i] * wing.way);
        }
        reverse("tailFinReversed", 20.0F);
        backFin1Reversed.yRot = Mth.PI;
        backFin1Reversed.z = 20.0F;
    }

    private void settle(String spike, float width, float y, float z) {
        ModelPart joint = part(spike);
        scale(joint, width, 1.0F, 1.0F);
        joint.y += y;
        joint.z += z;
    }

    private void reverse(String name, float x) {
        ModelPart part = part(name);
        part.setRotation(Mth.PI, Mth.PI, 0.0F);
        part.x = x;
        part.y = -0.05F;
    }

    /** Pairando, bate as asas na idade dela; despencando ou caída, fica largada. */
    private void idle(float age, float hover, float flapping, float headYaw, float headPitch) {
        float speed = 0.28F, timing = -0.5F, strength = hover * flapping;
        fold(strength * (0.9F * (0.5F * Mth.cos(age * speed + 1.4F + timing) + 0.5F) + 0.05F));
        right.beat(speed, strength, 0.8F, timing, -1.5F + timing, -0.05F, age);
        left.beat(speed, strength, 0.8F, timing, -1.5F + timing, -0.05F, age);
        bob(rootPart, speed, 18.0F * strength, false, age - 0.5F, 1.0F);
        rootPart.y += 18.0F * strength;
        body.xRot -= 0.2F * hover;
        neck.xRot += 0.2F * hover;
        headJoint.xRot += 0.2F * hover;
        faceTarget(headYaw, headPitch, 2.0F, neck, headJoint);
        if (look.anim != MowzAnim.NONE || !look.flag && !look.side) return;
        rootPart.xRot += Mth.PI;
        rootPart.yRot += 0.8F;
        if (look.flag) {
            wingFolder.x += 0.4F;
            wingFolder.y += 0.2F;
            right.shoulder.zRot -= 1.0F;
            left.shoulder.zRot += 1.0F;
            left.lowerArm.zRot += 0.3F;
            right.lowerArm.zRot -= 0.3F;
            left.handJoint.zRot += 0.2F;
            right.handJoint.zRot -= 0.2F;
            neck.xRot += 0.3F;
            headJoint.xRot += 0.3F;
            return;
        }
        keys("pose");
        rootPart.y -= 16.0F;
        body.zRot += Mth.HALF_PI;
        wingFolder.x += 0.6F;
        wingFolder.y += 0.7F;
        right.shoulder.zRot -= 1.5F;
        left.shoulder.zRot += 1.0F;
        left.upperArm.xRot += 0.2F;
        left.upperArm.zRot += 0.4F;
        left.lowerArmJoint.xRot += 0.4F;
        left.lowerArmJoint.yRot -= 0.5F;
        neck.xRot += 0.4F;
        headJoint.xRot += 0.4F;
        for (ModelPart link : tail) link.xRot -= 0.35F;
    }

    /** O veneno sobe do peito para a garganta e dela para a boca. */
    private void spit() {
        keys("spit");
        scale(bodyBox, 1.0F + scaler.x, 1.0F + scaler.x * 2.0F, 1.0F + scaler.x);
        float throat = 0.6F * bulge(0.4F), head = 0.5F * bulge(-0.4F);
        scale(neckBox, 1.0F + throat, 1.0F + throat * 1.5F, 1.0F + throat);
        neck.y += throat * 6.0F;
        headJoint.y += (head - throat) * 6.0F;
        headJoint.z -= head * 6.0F;
        scale(headJoint, 1.0F + head);
    }

    private float bulge(float offset) {
        return Math.max((float) Math.pow(Math.sin(scaler.y * Math.PI + offset), 3.0), 0.0F);
    }

    /** A cambalhota para trás e o mergulho girando, com o corpo no rumo do voo. */
    private void swoop(float age) {
        keys("swoop");
        keys("swoop_2");
        keys.startKeyframe(15.0F);
        keys("swoop_3");
        float at = swooper.x, loop = at * (1.0F - Mth.cos(at * Mth.TWO_PI)) - at * at;
        float begin = blend(at, 0.1F, 20.0F), low = blend(at, 0.15F, 20.0F), mid = blend(at, 0.25F, 20.0F), high = blend(at, 0.7F, 20.0F), end = blend(at, 0.95F, 50.0F);
        rootPart.x += 30.0F * Mth.sin(at * Mth.TWO_PI);
        rootPart.z -= 10.0F * loop;
        rootPart.y += 10.0F * loop;
        rootPart.yRot += Mth.TWO_PI * at * at;
        wingFolder.x += 0.9F * begin - 0.4F * end;
        wingFolder.y += 0.9F * begin - 0.8F * end;
        right.shoulder.zRot += begin - 0.6F * end;
        left.shoulder.zRot -= begin - 0.2F * end;
        left.shoulder.yRot += 0.2F * end;
        body.xRot += low - 1.5F * high;
        body.zRot -= 0.6F * low - 0.6F * high;
        neck.xRot += 1.1F * high - 0.8F * mid;
        headJoint.xRot += 1.1F * high - 0.8F * mid;
        body.x += 10.0F * end;
        body.yRot += 0.2F * end;
        headJoint.yRot += 0.1F * end;
        neck.yRot += 0.1F * end;
        for (int i = 0; i < 4; i++) tail[i].yRot -= 0.3F * end;
        body.zRot += age % Mth.TWO_PI * swooper.y;
        if (look.tick >= 23) rootPart.xRot += look.values[3] * swooper.y;
    }

    private static float blend(float x, float center, float speed) {
        return (float) (1.0 / (1.0 + Math.exp(-speed * (x - center))));
    }

    // ---------------------------------------------------------------- a cauda

    private static float reach(PartPose pose) {
        return Mth.sqrt(pose.x() * pose.x() + pose.y() * pose.y() + pose.z() * pose.z());
    }

    private static Matrix4f place(Matrix4f at, ModelPart part) {
        return at.translate(part.x / 16.0F, part.y / 16.0F, part.z / 16.0F).rotateZYX(part.zRot, part.yRot, part.xRot).scale(part.xScale, part.yScale, part.zScale);
    }

    /** Do modelo para o mundo, a partir dos pés dela. */
    private Matrix4f toWorld() {
        return new Matrix4f().rotateY((180.0F - state.bodyRot) * RAD).scale(-1.0F, -1.0F, 1.0F).translate(0.0F, -1.501F, 0.0F);
    }

    private Vec3 inWorld(Matrix4f world, Matrix4f at) {
        Vector3f point = world.transformPosition(at.getTranslation(new Vector3f()));
        return new Vec3(state.x + point.x, state.y + point.y, state.z + point.z);
    }

    /** Entrega à cauda onde a pose a põe e vira cada gomo para onde o balanço o levou. */
    private void drag() {
        NagaTail swing = look.tail;
        if (swing == null) return;
        Matrix4f world = toWorld(), at = new Matrix4f();
        if (look.anim == MowzAnim.NAGA_SPIT) {
            for (ModelPart step : mouth) place(at, step);
            swing.mouth = inWorld(world, at);
            at.identity();
        }
        place(place(at, rootPart), body);
        Quaternionf holder = at.getUnnormalizedRotation(new Quaternionf());
        Vec3[] rest = new Vec3[tail.length + 1];
        for (int i = 0; i < tail.length; i++) rest[i] = inWorld(world, place(at, tail[i]));
        rest[tail.length] = inWorld(world, place(place(at, tail6), tailEnd));
        swing.follow(look.age, rest, look.onGround, state.y);
        Quaternionf back = new Quaternionf().rotationY((state.bodyRot - 180.0F) * RAD);
        for (int i = 0; i < tail.length; i++) {
            Vec3 way = swing.way(i, look.partial);
            Vector3f model = back.transform(new Vector3f((float) way.x, (float) way.y, (float) way.z)).mul(-1.0F, -1.0F, 1.0F);
            float pitch = (float) -Math.asin(Math.clamp(model.y, -1.0F, 1.0F));
            Quaternionf wanted = new Quaternionf().rotationZYX(0.0F, (float) Mth.atan2(model.x, model.z), pitch);
            Vector3f turn = holder.conjugate(new Quaternionf()).mul(wanted).getEulerAnglesZYX(new Vector3f());
            tail[i].setRotation(turn.x, turn.y, turn.z);
            // cada gomo mira o começo do seguinte, que fica a um gomo de distância na direção dele
            if (i > 0) tail[i].setPos(0.0F, 0.0F, reach(tail[i].getInitialPose()));
            holder = wanted;
            if (i == 0) scale(backFin1, 1.0F, 1.0F, 1.0F - 0.5F * pitch);
            if (i == 1) scale(backFin2, 1.0F, 1.0F, 1.0F - 0.2F * pitch);
        }
    }
}
