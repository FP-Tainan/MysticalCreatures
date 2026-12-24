package net.mysticalcreatures.client.ice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.ice.DragonLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * Os três dragões. O original guarda uma escultura inteira para cada pose; o corpo vai de uma para a outra conforme os progressos,
 * e o andar, o bater de asas e o nado são rodas de quatro, seis e cinco poses.
 */
public final class DragonModel extends CitadelModel {
    private static final String[] POSES = {"male", "female", "sleeping", "hovering", "flying", "sitting", "shoulder", "tackle", "charge3", "stream", "dead",
            "walk1", "walk2", "walk3", "walk4", "flight1", "flight2", "flight3", "flight4", "flight5", "flight6", "swim1", "swim2", "swim3", "swim4", "swim5"};
    private static final int MALE = 0, FEMALE = 1, SLEEPING = 2, HOVERING = 3, FLYING = 4, SITTING = 5, SHOULDER = 6, TACKLE = 7, CHARGE = 8, STREAM = 9, DEAD = 10, WALK = 11, FLIGHT = 15, SWIM = 21;

    /** Uma peça e o giro e o lugar dela em cada pose; nada = o mesmo do repouso. */
    private static final class Bone {
        final ModelPart part;
        final float[] rest;
        final float[][] at = new float[POSES.length][];
        /** Se a pose gira a peça; quando só a desloca, o original a deixa quieta. */
        final boolean[] turns = new boolean[POSES.length];
        final boolean horn, wing, tail, finger, thigh, body;

        Bone(String name, ModelPart part, String parent) {
            PartPose rest = part.getInitialPose();
            this.part = part;
            this.rest = new float[] {rest.xRot(), rest.yRot(), rest.zRot(), rest.x(), rest.y(), rest.z()};
            this.horn = name.contains("Horn");
            this.wing = name.equals("armL1") || name.equals("armR1") || "armL1".equals(parent) || "armR1".equals(parent);
            this.tail = name.contains("Tail");
            this.finger = name.contains("Finger");
            this.thigh = name.startsWith("Thigh");
            this.body = name.equals("BodyUpper");
        }

        float[] pose(int pose) {
            float[] at = this.at[pose];
            return at == null ? this.rest : at;
        }

        /** Anda esta parte do caminho até a pose, pelo lado mais curto de cada giro. */
        void go(int pose, float share) {
            if (!this.turns[pose]) return;
            float[] to = this.at[pose];
            this.part.xRot += distance(this.part.xRot, to[0]) * share;
            this.part.yRot += distance(this.part.yRot, to[1]) * share;
            this.part.zRot += distance(this.part.zRot, to[2]) * share;
            this.shift(to, share);
        }

        void shift(float[] to, float share) {
            this.part.x += (to[3] - this.part.x) * share;
            this.part.y += (to[4] - this.part.y) * share;
            this.part.z += (to[5] - this.part.z) * share;
        }

        void set(float x, float y, float z) {
            this.part.xRot = x;
            this.part.yRot = y;
            this.part.zRot = z;
        }

        boolean same(int one, int other) {
            float[] a = this.pose(one), b = this.pose(other);
            return a[0] == b[0] && a[1] == b[1] && a[2] == b[2];
        }
    }

    private final List<Bone> bones = new ArrayList<>();
    private final boolean fins;
    private final ModelPart bodyUpper, bodyLower, thighL, thighR, legL, legR, armL1, armL2, armR1, armR2;
    private final ModelPart[] neck, tail, tailAndBody, toesL, toesR;

    public DragonModel(ModelPart root, String name) {
        super(root, name);
        Map<String, String> tree = JsonModels.partTree(name);
        Map<String, Bone> byName = new HashMap<>();
        for (var entry : JsonModels.parts(root, name).entrySet()) {
            Bone bone = new Bone(entry.getKey(), entry.getValue(), tree.get(entry.getKey()));
            byName.put(entry.getKey(), bone);
            this.bones.add(bone);
        }
        Map<String, List<Held>> poses = poses(name);
        this.fins = poses.containsKey("swim1");
        for (int i = 0; i < POSES.length; i++) {
            List<Held> pose = poses.get(POSES[i]);
            if (pose == null) continue;
            for (Held held : pose) {
                Bone bone = byName.get(held.part());
                float[] at = held.at();
                bone.at[i] = new float[] {held.x(), held.y(), held.z(), at == null ? bone.rest[3] : at[0], at == null ? bone.rest[4] : at[1], at == null ? bone.rest[5] : at[2]};
                bone.turns[i] = held.x() != bone.rest[0] || held.y() != bone.rest[1] || held.z() != bone.rest[2];
            }
        }
        this.bodyUpper = this.part("BodyUpper");
        this.bodyLower = this.part("BodyLower");
        this.thighL = this.part("ThighL");
        this.thighR = this.part("ThighR");
        this.legL = this.part("LegL");
        this.legR = this.part("LegR");
        this.armL1 = this.part("armL1");
        this.armL2 = this.part("armL2");
        this.armR1 = this.part("armR1");
        this.armR2 = this.part("armR2");
        this.neck = this.chain("Neck1", "Neck2", "Neck3", "Head");
        this.tail = this.chain("Tail1", "Tail2", "Tail3", "Tail4");
        this.tailAndBody = this.chain("BodyLower", "Tail1", "Tail2", "Tail3", "Tail4");
        this.toesL = this.chain("ToeL1", "ToeL2", "ToeL3");
        this.toesR = this.chain("ToeR1", "ToeR2", "ToeR3");
    }

    private ModelPart[] chain(String... names) {
        ModelPart[] parts = new ModelPart[names.length];
        for (int i = 0; i < names.length; i++) parts[i] = this.part(names[i]);
        return parts;
    }

    private static float distance(float from, float to) {
        float way = (to - from) % Mth.TWO_PI;
        return way > Mth.PI ? way - Mth.TWO_PI : way < -Mth.PI ? way + Mth.TWO_PI : way;
    }

    @Override
    protected void move(float f, float f1, float age, float yaw, float pitch) {
        DragonLook dragon = this.ice.dragon;
        if (dragon.corpse) {
            this.fall();
            return;
        }
        this.keys(this.fins ? "ice_charge" : "fire_charge");
        for (String track : new String[] {"speak", "bite", "shake", "tail", "wings", "roar", "epic_roar", "eat"}) this.keys(track);
        float hover = this.ice.lean(Lean.HOVER) / 20.0F, fly = this.ice.lean(Lean.FLY) / 20.0F;
        boolean walking = !this.ice.hovering && !this.ice.flying && hover <= 0.0F && fly <= 0.0F;
        this.shape(dragon, walking, hover, fly, f1);
        faceTarget(yaw, pitch, 2.0F, this.neck);
        float idle = dragon.asleep ? 0.025F : 0.05F, sway = dragon.asleep ? 0.25F : 0.5F;
        if (!walking) {
            bob(this.bodyUpper, -0.2F, 2.5F, false, age, 1.0F);
            walk(this.bodyUpper, -0.2F, 0.05F, false, 0.0F, 0.0F, age, 1.0F);
            chainWave(this.tailAndBody, 0.2F, -0.05F, 0.0, age, 1.0F);
            chainWave(this.neck, 0.2F, 0.1F, -4.0, age, 1.0F);
            chainWave(this.toesL, 0.2F, 0.1F, -2.0, age, 1.0F);
            chainWave(this.toesR, 0.2F, 0.1F, -2.0, age, 1.0F);
            walk(this.thighR, -0.2F, 0.05F, false, 0.0F, 0.0F, age, 1.0F);
            walk(this.thighL, -0.2F, 0.05F, true, 0.0F, 0.0F, age, 1.0F);
        } else {
            bob(this.bodyUpper, 0.4F, 0.85F, false, f, f1);
            bob(this.thighR, 0.2F, 0.85F, false, f, f1);
            bob(this.thighL, 0.2F, 0.85F, false, f, f1);
            chainSwing(this.tail, 0.2F, 0.125F, -2.0, f, f1);
            chainWave(this.tail, 0.2F, 0.075F, 2.0, f, f1);
            chainSwing(this.neck, 0.2F, 0.075F, 2.0, f, f1);
            chainWave(this.neck, 0.2F, 0.025F, -2.0, f, f1);
            chainSwing(this.tail, idle, sway * 0.25F, -2.0, age, 1.0F);
            chainWave(this.tail, idle, sway * 0.15F, -2.0, age, 1.0F);
            chainWave(this.neck, idle, sway * -0.15F, -3.0, age, 1.0F);
            walk(this.neck[0], idle, sway * 0.05F, false, 0.0F, 0.0F, age, 1.0F);
        }
        bob(this.bodyUpper, idle, sway * 1.3F, false, age, 1.0F);
        for (ModelPart limb : new ModelPart[] {this.thighR, this.thighL, this.armR1, this.armL1}) bob(limb, idle, -sway * 1.3F, false, age, 1.0F);
        if (dragon.blowing) {
            chainFlap(this.neck, 0.7F, 0.1F, 2.0, age, 1.0F);
            chainSwing(this.neck, 0.455F, 0.01F, 1.0, age, 1.0F);
        }
        if (dragon.breathing && !this.ice.ridden) trail(dragon.turn, this.neck);
        trail(this.ice.tail, this.tailAndBody);
        if (fly > 0.0F || hover > 0.0F) this.bodyUpper.zRot += this.ice.roll;
        else if (this.state.boundingBoxWidth >= 2.0F) this.stand(dragon.legs, this.ice.size);
    }

    /** O corpo morto vai caindo de lado, até a pose do fim. */
    private void fall() {
        float share = this.ice.lean(Lean.DEAD) / 20.0F;
        if (share <= 0.0F) return;
        for (Bone bone : this.bones) {
            if (bone.turns[DEAD]) {
                float[] to = bone.at[DEAD];
                if (bone.thigh) {
                    // as coxas não vão pelo caminho mais curto: dariam a volta por dentro do corpo
                    bone.part.xRot += (to[0] - bone.part.xRot) * share;
                    bone.part.yRot += (to[1] - bone.part.yRot) * share;
                    bone.part.zRot += (to[2] - bone.part.zRot) * share;
                    bone.shift(to, share);
                } else {
                    bone.go(DEAD, share);
                }
            }
            if (this.fins && bone.body) bone.part.y += 7.0F * share;
        }
    }

    /** Peça por peça, na ordem do original: a fêmea, o passo, cada progresso e, no ar, a roda das asas por cima de tudo. */
    private void shape(DragonLook dragon, boolean walking, float hover, float fly, float speed) {
        boolean swimming = this.fins && this.ice.inWater && this.ice.lean(Lean.SWIM) > 0.0F;
        int first = swimming ? SWIM : walking ? WALK : FLIGHT, count = swimming ? 5 : walking ? 4 : 6, cycle = swimming ? dragon.swim : walking ? dragon.walk : dragon.flap;
        int now = Math.min(cycle / 10, count - 1), next = first + now, last = first + (now + count - 1) % count;
        float turn = Math.min((cycle % 10 + dragon.partial * (first == WALK ? 1.0F : 2.0F)) / 10.0F, 1.0F), pace = Math.min(speed * 2.0F, 1.0F);
        boolean still = this.look.anim == MowzAnim.DRAGON_WING_BLAST || this.look.anim == MowzAnim.DRAGON_EPIC_ROAR;
        float sleep = this.ice.lean(Lean.SLEEP) / 20.0F, ride = this.ice.lean(Lean.RIDE) / 20.0F, sit = ride > 0.0F ? 0.0F : this.ice.lean(Lean.SIT) / 20.0F, tackle = this.ice.lean(Lean.TACKLE) / 5.0F, breath = this.ice.lean(Lean.BREATH);
        for (Bone bone : this.bones) {
            if (!this.ice.male && !bone.same(FEMALE, MALE)) {
                float[] female = bone.pose(FEMALE);
                bone.set(female[0], female[1], female[2]);
            }
            float[] from = bone.pose(last), to = bone.pose(next);
            if (walking && !bone.horn && !(bone.wing && still)) {
                bone.part.xRot += pace * distance(bone.rest[0], from[0] + turn * distance(from[0], to[0]));
                bone.part.yRot += pace * distance(bone.rest[1], from[1] + turn * distance(from[1], to[1]));
                bone.part.zRot += pace * distance(bone.rest[2], from[2] + turn * distance(from[2], to[2]));
            }
            if (sleep > 0.0F) bone.go(SLEEPING, sleep);
            if (hover > 0.0F && !bone.wing && !bone.tail) bone.go(HOVERING, hover);
            if (fly > 0.0F) bone.go(FLYING, fly);
            if (sit > 0.0F) bone.go(SITTING, sit);
            if (ride > 0.0F && !bone.horn) bone.go(SHOULDER, ride);
            if (tackle > 0.0F && !bone.wing && !bone.same(TACKLE, FLYING)) bone.go(TACKLE, tackle);
            if (breath > 0.0F && !bone.wing && !bone.finger) {
                if (dragon.breathing) bone.go(CHARGE, Math.min(breath, 5.0F) / 5.0F);
                bone.go(STREAM, Math.clamp(breath - 5.0F, 0.0F, 5.0F) / 5.0F);
            }
            if (!walking && !bone.same(next, FLYING)) bone.set(from[0] + turn * distance(from[0], to[0]), from[1] + turn * distance(from[1], to[1]), from[2] + turn * distance(from[2], to[2]));
        }
    }

    /** No desnível: o corpo desce até a pata mais baixa e se inclina, e as pernas do lado mais alto dobram. */
    private void stand(float[] legs, float size) {
        if (legs[0] <= 0.0F && legs[1] <= 0.0F && legs[2] <= 0.0F && legs[3] <= 0.0F) return;
        float back = (legs[0] + legs[1]) / 2.0F, front = (legs[2] + legs[3]) / 2.0F, unit = 16.0F / size, tilt = (float) (Mth.atan2(0.7F * size, back - front) - Math.PI / 2.0);
        this.bodyUpper.y += unit * back;
        this.bodyUpper.xRot += tilt;
        this.bodyLower.xRot -= tilt;
        this.thighL.y += unit * tilt;
        this.thighR.y += unit * tilt;
        this.armL1.xRot -= tilt;
        this.armR1.xRot -= tilt;
        this.neck[0].xRot -= tilt;
        bend(unit, legs[0], legs[1], back, this.thighL, this.legL, this.thighR, this.legR, 1.0F, 0.5F);
        bend(unit, legs[2], legs[3], front, this.armL1, this.armL2, this.armR1, this.armR2, -0.15F, -0.15F);
        for (ModelPart toe : this.toesR) toe.xRot -= 0.5F * Math.min(0.0F, legs[1] - legs[0]);
        for (ModelPart toe : this.toesL) toe.xRot -= 0.5F * Math.min(0.0F, legs[0] - legs[1]);
    }

    private static void bend(float unit, float left, float right, float middle, ModelPart leftThigh, ModelPart leftCalf, ModelPart rightThigh, ModelPart rightCalf, float thigh, float calf) {
        float lift = Math.max(0.0F, right - left), other = Math.max(0.0F, left - right);
        leftThigh.y += unit * (Math.max(left, middle) - middle);
        rightThigh.y += unit * (Math.max(right, middle) - middle);
        leftThigh.xRot -= thigh * lift;
        leftCalf.xRot += calf * lift;
        rightThigh.xRot -= thigh * other;
        rightCalf.xRot += calf * other;
    }
}
