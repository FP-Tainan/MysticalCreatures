package net.mysticalcreatures.client.mowz;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzLook;

/**
 * Os modelos do Mowzie's Mobs que se mexem por código (os do LLibrary): as contas de balanço do original com os mesmos nomes, e
 * os quadros das animações, que o conversor guardou em {@code "keys"} no arquivo do modelo.
 */
public abstract class MowzModel extends CodedModel {
    protected MowzLook look = new MowzLook();
    /** O resto do estado, para quem precisa saber onde está no mundo. */
    protected CreatureRenderState state = new CreatureRenderState();
    protected final Keys keys = new Keys();
    private final String name;
    private final Map<String, ModelPart> byName;
    private final Map<String, List<ModelPart>> paths = new HashMap<>();
    private final Map<String, List<Step>> tracks;

    protected MowzModel(ModelPart root, String name) {
        super(root);
        this.name = name;
        this.byName = JsonModels.parts(root, name);
        this.tracks = TRACKS.computeIfAbsent(name, MowzModel::read);
    }

    @Override
    protected final void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
        this.state = state;
        this.look = state.mowz;
        this.keys.start();
        this.pose(walk, speed, age, yaw, pitch);
    }

    protected abstract void pose(float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch);

    /** Só estas peças aparecem (os olhos acesos), ou todas menos elas (o corpo de um bicho com partes translúcidas). */
    public final MowzModel drawing(Set<String> names, boolean only) {
        this.byName.forEach((part, model) -> model.skipDraw = names.contains(part) != only);
        return this;
    }

    /** Leva a pilha até esta peça; falso se ela, ou quem a segura, está escondida. */
    public final boolean to(String part, PoseStack stack) {
        List<ModelPart> path = this.paths.computeIfAbsent(part, wanted -> {
            Map<String, String> tree = JsonModels.partTree(this.name);
            List<ModelPart> chain = new ArrayList<>();
            for (String at = wanted; at != null && !at.isEmpty(); at = tree.get(at)) chain.addFirst(this.byName.get(at));
            return chain;
        });
        for (ModelPart step : path) if (!step.visible) return false;
        this.root().translateAndRotate(stack);
        for (ModelPart step : path) step.translateAndRotate(stack);
        return true;
    }

    // ---------------------------------------------------------------- as contas do LLibrary

    private static float turn(float speed, float degree, boolean invert, float offset, float weight, float f, float f1) {
        float turn = Mth.cos(f * speed + offset) * degree * f1 + weight * f1;
        return invert ? -turn : turn;
    }

    protected static void walk(ModelPart part, float speed, float degree, boolean invert, float offset, float weight, float f, float f1) {
        part.xRot += turn(speed, degree, invert, offset, weight, f, f1);
    }

    protected static void swing(ModelPart part, float speed, float degree, boolean invert, float offset, float weight, float f, float f1) {
        part.yRot += turn(speed, degree, invert, offset, weight, f, f1);
    }

    protected static void flap(ModelPart part, float speed, float degree, boolean invert, float offset, float weight, float f, float f1) {
        part.zRot += turn(speed, degree, invert, offset, weight, f, f1);
    }

    protected static float moveBox(float speed, float degree, boolean bounce, float f, float f1) {
        return bounce ? -Math.abs(Mth.sin(f * speed) * f1 * degree) : Mth.sin(f * speed) * f1 * degree - f1 * degree;
    }

    protected static void bob(ModelPart part, float speed, float degree, boolean bounce, float f, float f1) {
        part.y += moveBox(speed, degree, bounce, f, f1);
    }

    protected static void faceTarget(float yaw, float pitch, float divisor, ModelPart... parts) {
        for (ModelPart part : parts) {
            part.yRot += yaw * RAD / (divisor * parts.length);
            part.xRot += pitch * RAD / (divisor * parts.length);
        }
    }

    private static float link(ModelPart[] parts, float speed, float degree, double rootOffset, float f, float f1, int index) {
        return Mth.cos(f * speed + (float) (rootOffset * Math.PI / (2 * parts.length)) * index) * f1 * degree;
    }

    protected static void chainSwing(ModelPart[] parts, float speed, float degree, double rootOffset, float f, float f1) {
        for (int i = 0; i < parts.length; i++) parts[i].yRot += link(parts, speed, degree, rootOffset, f, f1, i);
    }

    protected static void chainWave(ModelPart[] parts, float speed, float degree, double rootOffset, float f, float f1) {
        for (int i = 0; i < parts.length; i++) parts[i].xRot += link(parts, speed, degree, rootOffset, f, f1, i);
    }

    protected static void chainFlap(ModelPart[] parts, float speed, float degree, double rootOffset, float f, float f1) {
        for (int i = 0; i < parts.length; i++) parts[i].zRot += link(parts, speed, degree, rootOffset, f, f1, i);
    }

    protected static void scale(ModelPart part, float x, float y, float z) {
        part.xScale = Math.max(1.0E-6F, x);
        part.yScale = Math.max(1.0E-6F, y);
        part.zScale = Math.max(1.0E-6F, z);
    }

    protected static void scale(ModelPart part, float size) {
        scale(part, size, size, size);
    }

    /** As quatro patas em alturas diferentes: o corpo desce e se inclina, e cada par dobra o joelho de quem está mais alto. As alturas vêm nas contas 0 a 3. */
    protected final void articulateQuadruped(float bodyLength, ModelPart body, ModelPart neck, ModelPart backLeft, ModelPart backLeftCalf, ModelPart backRight, ModelPart backRightCalf,
            ModelPart frontLeft, ModelPart frontLeftCalf, ModelPart frontRight, ModelPart frontRightCalf, float backThigh, float backCalf, float frontThigh, float frontCalf) {
        float[] height = this.look.values;
        if (height[0] <= 0.0F && height[1] <= 0.0F && height[2] <= 0.0F && height[3] <= 0.0F) return;
        float back = (height[0] + height[1]) / 2.0F, front = (height[2] + height[3]) / 2.0F, tilt = (float) (Mth.atan2(bodyLength, back - front) - Math.PI / 2.0);
        body.y += 16.0F * back;
        body.xRot += tilt;
        frontLeft.xRot -= tilt;
        frontRight.xRot -= tilt;
        neck.xRot -= tilt;
        pair(height[0], height[1], back, backLeft, backLeftCalf, backRight, backRightCalf, backThigh, backCalf);
        pair(height[2], height[3], front, frontLeft, frontLeftCalf, frontRight, frontRightCalf, frontThigh, frontCalf);
    }

    private static void pair(float left, float right, float average, ModelPart leftThigh, ModelPart leftCalf, ModelPart rightThigh, ModelPart rightCalf, float thigh, float calf) {
        float difLeft = Math.max(0.0F, right - left), difRight = Math.max(0.0F, left - right);
        leftThigh.y += 16.0F * (Math.max(left, average) - average);
        rightThigh.y += 16.0F * (Math.max(right, average) - average);
        leftThigh.xRot -= thigh * difLeft;
        leftCalf.xRot += calf * difLeft;
        rightThigh.xRot -= thigh * difRight;
        rightCalf.xRot += calf * difRight;
    }

    // ---------------------------------------------------------------- os quadros

    private enum Op { ANIM, HOLD, KEY, END, BACK, ROTATE, MOVE }

    private record Step(Op op, String part, float x, float y, float z, MowzAnim anim) {}

    private static final Map<String, Map<String, List<Step>>> TRACKS = new ConcurrentHashMap<>();

    private static Map<String, List<Step>> read(String model) {
        Map<String, List<Step>> tracks = new HashMap<>();
        JsonObject data = JsonModels.data(model);
        if (!data.has("keys")) return tracks;
        data.getAsJsonObject("keys").entrySet().forEach(entry -> {
            List<Step> steps = new ArrayList<>();
            for (String line : entry.getValue().getAsString().split(";")) {
                String[] word = line.trim().split(" ");
                steps.add(switch (word[0]) {
                    case "anim" -> new Step(Op.ANIM, "", 0.0F, 0.0F, 0.0F, MowzAnim.valueOf(word[1]));
                    case "hold" -> new Step(Op.HOLD, "", Float.parseFloat(word[1]), 0.0F, 0.0F, null);
                    case "key" -> new Step(Op.KEY, "", Float.parseFloat(word[1]), 0.0F, 0.0F, null);
                    case "back" -> new Step(Op.BACK, "", Float.parseFloat(word[1]), 0.0F, 0.0F, null);
                    case "end" -> new Step(Op.END, "", 0.0F, 0.0F, 0.0F, null);
                    case "r", "m" -> new Step(word[0].equals("r") ? Op.ROTATE : Op.MOVE, word[1], Float.parseFloat(word[2]), Float.parseFloat(word[3]), Float.parseFloat(word[4]), null);
                    default -> throw new IllegalStateException(model + ": quadro desconhecido: " + line);
                });
            }
            tracks.put(entry.getKey(), steps);
        });
        return tracks;
    }

    /** Toca uma sequência de quadros do arquivo; sem a animação na frente, continua a de antes. */
    protected final void keys(String track) {
        List<Step> steps = this.tracks.get(track);
        if (steps == null) throw new IllegalArgumentException(this.name + " não tem os quadros " + track);
        for (Step step : steps) {
            switch (step.op) {
                case ANIM -> this.keys.setAnimation(step.anim);
                case HOLD -> this.keys.setStaticKeyframe(step.x);
                case KEY -> this.keys.startKeyframe(step.x);
                case BACK -> this.keys.resetKeyframe(step.x);
                case END -> this.keys.endKeyframe();
                case ROTATE -> this.keys.rotate(this.byName.get(step.part), step.x, step.y, step.z);
                case MOVE -> this.keys.move(this.byName.get(step.part), step.x, step.y, step.z);
            }
        }
    }

    /**
     * O ModelAnimator do LLibrary: cada quadro dura tantos ticks e leva as peças, numa curva de seno, do que o quadro anterior
     * somava até o que este soma.
     */
    protected final class Keys {
        private Map<ModelPart, float[]> before = new HashMap<>(), now = new HashMap<>();
        private float start, end;
        private boolean mine;

        void start() {
            this.before.clear();
            this.now.clear();
            this.start = this.end = 0.0F;
            this.mine = false;
        }

        void setAnimation(MowzAnim anim) {
            this.start = this.end = 0.0F;
            this.mine = MowzModel.this.look.anim == anim;
        }

        void startKeyframe(float ticks) {
            if (!this.mine) return;
            this.start = this.end;
            this.end += ticks;
        }

        void setStaticKeyframe(float ticks) {
            this.startKeyframe(ticks);
            this.finish(true);
        }

        void resetKeyframe(float ticks) {
            this.startKeyframe(ticks);
            this.endKeyframe();
        }

        void rotate(ModelPart part, float x, float y, float z) {
            this.add(part, 0, x, y, z);
        }

        void move(ModelPart part, float x, float y, float z) {
            this.add(part, 3, x, y, z);
        }

        private void add(ModelPart part, int from, float x, float y, float z) {
            if (!this.mine) return;
            float[] sum = this.now.computeIfAbsent(part, key -> new float[6]);
            sum[from] += x;
            sum[from + 1] += y;
            sum[from + 2] += z;
        }

        void endKeyframe() {
            this.finish(false);
        }

        private void finish(boolean still) {
            if (!this.mine) return;
            int tick = MowzModel.this.look.tick;
            if (tick >= this.start && tick < this.end) {
                float grow = still ? 0.0F : Mth.sin((tick - this.start + MowzModel.this.look.partial) / (this.end - this.start) * Mth.HALF_PI);
                this.before.forEach((part, sum) -> apply(part, sum, 1.0F - grow));
                if (!still) this.now.forEach((part, sum) -> apply(part, sum, grow));
            }
            if (still) return;
            Map<ModelPart, float[]> old = this.before;
            this.before = this.now;
            this.now = old;
            this.now.clear();
        }

        private static void apply(ModelPart part, float[] sum, float share) {
            part.xRot += sum[0] * share;
            part.yRot += sum[1] * share;
            part.zRot += sum[2] * share;
            part.x += sum[3] * share;
            part.y += sum[4] * share;
            part.z += sum[5] * share;
        }
    }
}
