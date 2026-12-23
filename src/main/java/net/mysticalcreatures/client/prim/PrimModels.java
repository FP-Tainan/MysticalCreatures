package net.mysticalcreatures.client.prim;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.mysticalcreatures.client.CodedModel;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.prim.PrimLook;

/** Os modelos do Primitive Mobs: a pose de cada um é a conta do original. */
final class PrimModels {
    private PrimModels() {}

    private static void look(ModelPart head, float yaw, float pitch) {
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
    }

    private static float swing(float walk, float speed, float phase, float reach) {
        return Mth.cos(walk * 0.6662F + phase) * reach * speed;
    }

    private static final float PI = Mth.PI;

    // ---------------------------------------------------------------- troll

    static final class Troll extends CodedModel {
        private final ModelPart head = this.part("head"), body = this.part("body"), mouth = this.part("mouth"), holder = this.part("blockHolder");
        private final ModelPart legLeft = this.part("legLeft"), legRight = this.part("legRight"), armLeft = this.part("armLeft"), armRight = this.part("armRight");

        Troll(ModelPart root) {
            super(root);
        }

        ModelPart holder() {
            return this.holder;
        }

        private static float from(float start, float end, float progress) {
            return Mth.lerp(Math.clamp(progress, 0.0F, 1.0F), start, end);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            PrimLook look = state.prim;
            PrimModels.look(this.head, yaw, pitch);
            float step = swing(walk, speed, PI, 0.8F), p = look.progress;
            this.legRight.xRot = step;
            this.legLeft.xRot = -step;
            // os braços: o quanto sobem, para os dois lados iguais
            switch (look.state) {
                case 1 -> this.arms(from(0.0F, 3.5F, p * 4.0F), from(0.1F, -0.22F, p * 4.0F));
                case 2 -> this.arms(from(3.5F, 0.0F, p * 8.0F), from(-0.22F, 0.1F, p * 8.0F));
                case 3 -> this.arms(from(0.0F, 3.5F, p * 3.0F), from(0.1F, -0.22F, p * 3.0F));
                case 4 -> {
                    this.arms(from(3.5F, 0.5F, p * 12.0F), 0.0F);
                    this.bend(from(0.0F, 1.0F, p * 12.0F));
                }
                case 5 -> {
                    this.arms(from(0.5F, 0.0F, p * 10.0F), 0.0F);
                    this.bend(from(1.0F, 0.0F, p * 10.0F));
                }
                case 6 -> this.arms(from(0.0F, 1.5F, p * 22.0F), 0.0F);
                case 7 -> this.arms(from(1.5F, 0.0F, p * 22.0F), 0.0F);
                default -> this.armLeft.xRot = this.armRight.xRot = step;
            }
            if (look.state == 1) this.holder.xRot = -this.armLeft.xRot;
            if (look.state == 2 || look.state == 4) {
                this.mouth.xRot = 0.15F;
                this.mouth.zRot = 0.0F;
            } else if (!look.standing) {
                this.mouth.xRot = Mth.sin(age * 0.5F) * 4.5F * RAD;
                this.mouth.zRot = Mth.cos(age * 0.5F) * 2.5F * RAD;
            }
        }

        private void arms(float lift, float open) {
            this.armLeft.xRot = lift;
            this.armRight.xRot = -lift;
            this.armLeft.zRot = open;
            this.armRight.zRot = -open;
        }

        /** Curvado sobre o chão que ele acabou de socar. */
        private void bend(float amount) {
            for (ModelPart part : new ModelPart[] {this.armLeft, this.armRight, this.body, this.head}) part.y += 3.2F * amount;
            this.head.z -= 1.6F * amount;
            this.body.xRot = Mth.lerp(amount, 0.9599311F, 1.32645F);
        }
    }

    // ---------------------------------------------------------------- bípedes

    /** O passo do bípede do jogo, com a pancada da mão que ele usa. */
    private static void biped(CreatureRenderState state, ModelPart head, ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg, float walk, float speed, float age, float yaw, float pitch) {
        look(head, yaw, pitch);
        rightArm.xRot = swing(walk, speed, PI, 1.0F);
        leftArm.xRot = swing(walk, speed, 0.0F, 1.0F);
        rightLeg.xRot = swing(walk, speed, 0.0F, 1.4F);
        leftLeg.xRot = swing(walk, speed, PI, 1.4F);
        if (state.prim.sitting) {
            rightArm.xRot -= PI / 5.0F;
            leftArm.xRot -= PI / 5.0F;
            rightLeg.xRot = leftLeg.xRot = -1.4137167F;
            rightLeg.yRot = PI / 10.0F;
            leftLeg.yRot = -PI / 10.0F;
        }
        float hit = state.attackProgress;
        if (hit > 0.0F) {
            ModelPart arm = state.prim.items.containsKey("leftHand") ? leftArm : rightArm;
            float turn = Mth.sin(Mth.sqrt(hit) * PI * 2.0F) * 0.2F, rest = 1.0F - hit;
            float down = Mth.sin((1.0F - rest * rest * rest * rest) * PI), push = Mth.sin(hit * PI) * -(head.xRot - 0.7F) * 0.75F;
            arm.xRot -= down * 1.2F + push;
            arm.yRot += turn * 2.0F;
            arm.zRot -= Mth.sin(hit * PI) * 0.4F;
        }
        float bobX = Mth.sin(age * 0.067F) * 0.05F, bobZ = Mth.cos(age * 0.09F) * 0.05F + 0.05F;
        rightArm.zRot += bobZ;
        leftArm.zRot -= bobZ;
        rightArm.xRot += bobX;
        leftArm.xRot -= bobX;
    }

    static final class Goblin extends CodedModel {
        private final ModelPart head = this.part("head"), rightArm = this.part("rightArm"), leftArm = this.part("leftArm"), rightLeg = this.part("rightLeg"), leftLeg = this.part("leftLeg"), bag = this.part("bag");

        Goblin(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            biped(state, this.head, this.rightArm, this.leftArm, this.rightLeg, this.leftLeg, walk, speed, age, yaw, pitch);
            this.bag.xRot += swing(walk, speed, 0.0F, 0.1F);
        }
    }

    /** O esqueleto do jogo; a armadura usa o mesmo corpo, com as partes que a peça cobre. */
    static final class Skeleton extends CodedModel {
        private final ModelPart head = this.part("head"), body = this.part("body"), rightArm = this.part("rightArm"), leftArm = this.part("leftArm"), rightLeg = this.part("rightLeg"), leftLeg = this.part("leftLeg");

        Skeleton(ModelPart root) {
            super(root);
        }

        Skeleton only(String... names) {
            for (String name : new String[] {"head", "body", "rightArm", "leftArm", "rightLeg", "leftLeg"}) this.part(name).visible = java.util.List.of(names).contains(name);
            return this;
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            biped(state, this.head, this.rightArm, this.leftArm, this.rightLeg, this.leftLeg, walk, speed, age, yaw, pitch);
            if (state.prim.danger) {
                // mira com o arco
                boolean left = state.prim.items.containsKey("leftHand");
                this.rightArm.yRot = (left ? -0.5F : -0.1F) + this.head.yRot;
                this.leftArm.yRot = (left ? 0.1F : 0.5F) + this.head.yRot;
                this.rightArm.xRot = this.leftArm.xRot = -PI / 2.0F + this.head.xRot;
                this.rightArm.zRot = this.leftArm.zRot = 0.0F;
            } else if (state.prim.standing) {
                // vai para cima com a espada, os braços à frente
                float hit = Math.max(state.attackProgress, 0.0F), rest = 1.0F - hit;
                float f = Mth.sin(hit * PI), g = Mth.sin((1.0F - rest * rest) * PI);
                this.rightArm.yRot = -(0.1F - f * 0.6F);
                this.leftArm.yRot = 0.1F - f * 0.6F;
                this.rightArm.xRot = this.leftArm.xRot = -PI / 2.0F - (f * 1.2F - g * 0.4F);
                this.rightArm.zRot = Mth.cos(age * 0.09F) * 0.05F + 0.05F;
                this.leftArm.zRot = -this.rightArm.zRot;
            }
        }
    }

    // ---------------------------------------------------------------- aldeões

    static final class Miner extends CodedModel {
        private final ModelPart head = this.part("head"), folded = this.part("arms"), rightLeg = this.part("rightLeg"), leftLeg = this.part("leftLeg");
        private final ModelPart[] left = this.parts("leftShoulder", "leftHand"), right = this.parts("rightShoulder", "rightHand");

        Miner(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            look(this.head, yaw, pitch);
            // a salvo ele cruza os braços, como qualquer aldeão
            show(state.prim.saved, this.folded);
            show(!state.prim.saved, this.left);
            show(!state.prim.saved, this.right);
            this.rightLeg.xRot = swing(walk, speed, 0.0F, 0.7F);
            this.leftLeg.xRot = swing(walk, speed, PI, 0.7F);
            for (ModelPart part : this.left) part.xRot = swing(walk, speed, 0.0F, 0.7F) + 1.396263F;
            for (ModelPart part : this.right) part.xRot = swing(walk, speed, PI, 0.7F) + 1.396263F;
        }
    }

    static final class Merchant extends CodedModel {
        private final ModelPart head = this.part("head"), nose = this.part("nose"), legLeft = this.part("legLeft"), legRight = this.part("legRight");

        Merchant(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            look(this.head, yaw, pitch);
            look(this.nose, yaw, pitch);
            this.legRight.xRot = swing(walk, speed, 0.0F, 0.7F);
            this.legLeft.xRot = swing(walk, speed, PI, 0.7F);
        }
    }

    /** O homem-ovelha: o corpo, ou só a lã (que se desenha por cima, tingida). */
    static final class Sheepman extends CodedModel {
        private final boolean wool;
        private final ModelPart head = this.part("head"), headWool = this.part("headWool"), body = this.part("body"), bodyWool = this.part("bodyWool"), folded = this.part("foldedArms");
        private final ModelPart legLeft = this.part("legLeft"), legRight = this.part("legRight"), legLeftWool = this.part("legLeftWool"), legRightWool = this.part("legRightWool"), armLeft = this.part("armLeft"), armRight = this.part("armRight");

        Sheepman(ModelPart root, boolean wool) {
            super(root);
            this.wool = wool;
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            look(this.head, yaw, pitch);
            look(this.headWool, yaw, pitch);
            float step = Mth.cos(walk * 1.3324F) * 0.6F * speed;
            this.legRight.xRot = this.legRightWool.xRot = step;
            this.legLeft.xRot = this.legLeftWool.xRot = -step;
            this.armRight.xRot = -step;
            this.armLeft.xRot = step;
            show(!this.wool, this.head, this.body, this.legLeft, this.legRight);
            show(!this.wool && state.prim.sheared, this.armLeft, this.armRight);
            show(this.wool, this.headWool, this.bodyWool, this.legLeftWool, this.legRightWool, this.folded);
            if (!this.wool) return;
            for (ModelPart part : new ModelPart[] {this.headWool, this.bodyWool, this.legLeftWool, this.legRightWool}) {
                part.xScale = part.yScale = part.zScale = 1.1F;
                // o original cresce tudo a partir da origem do modelo
                part.x *= 1.1F;
                part.y *= 1.1F;
                part.z *= 1.1F;
            }
            this.bodyWool.y -= 0.8F * 1.1F;
        }
    }

    // ---------------------------------------------------------------- monstros

    static final class Juggernaut extends CodedModel {
        private final ModelPart head = this.part("head");
        private final ModelPart[] sticks = new ModelPart[12];

        Juggernaut(ModelPart root) {
            super(root);
            for (int i = 0; i < this.sticks.length; i++) this.sticks[i] = this.part("stick" + i);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            look(this.head, yaw, pitch);
            this.ring(0, age * PI * -0.1F, 9.0F, 6.0F, 2.0F, 0.25F, age);
            this.ring(4, PI / 4.0F + age * PI * 0.03F, 11.0F, 5.0F, 2.0F, 0.25F, age);
            this.ring(8, 0.47123894F + age * PI * -0.05F, 13.0F, 4.0F, 1.5F, 0.5F, age);
        }

        /** Quatro varas em volta dele, subindo e descendo cada uma na sua hora. */
        private void ring(int first, float angle, float radius, float height, float step, float pace, float age) {
            for (int i = first; i < first + 4; i++, angle++) {
                this.sticks[i].x = Mth.cos(angle) * radius;
                this.sticks[i].y = height + Mth.cos((i * step + age) * pace);
                this.sticks[i].z = Mth.sin(angle) * radius;
            }
        }
    }

    static final class Harpy extends CodedModel {
        private final ModelPart head = this.part("head"), body = this.part("body"), wingLeft = this.part("wingLeft"), wingRight = this.part("wingRight");
        private final ModelPart[] left = this.parts("legLeft", "legLeftOverlay"), right = this.parts("legRight", "legRightOverlay");

        Harpy(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            look(this.head, yaw, pitch);
            this.body.xRot = 0.2443461F;
            boolean flying = state.prim.flying;
            for (ModelPart leg : this.left) leg.xRot = flying ? PI * 2.0F / 9.0F : swing(walk, speed, 0.0F, 1.4F);
            for (ModelPart leg : this.right) leg.xRot = flying ? PI * 2.0F / 9.0F : swing(walk, speed, PI, 1.4F);
            float flap = state.prim.clock;
            this.wingLeft.zRot = -0.0873F - flap;
            this.wingRight.zRot = 0.0873F + flap;
            this.wingLeft.y = this.wingRight.y = 5.0F + flap * 0.3F;
        }
    }

    /** A gosma: o miolo com os olhos, ou só a gelatina de fora. */
    static final class Slime extends CodedModel {
        Slime(ModelPart root, boolean gel, boolean brain) {
            super(root);
            show(gel, this.part("gel"));
            show(brain && !gel, this.part("core"));
            show(!gel, this.part("rightEye"), this.part("leftEye"), this.part("mouth"));
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {}
    }

    static final class Spewer extends CodedModel {
        private final boolean tentacles;
        private final ModelPart body = this.part("body"), mouth = this.part("mouth");
        private final ModelPart[] arms = new ModelPart[8];

        Spewer(ModelPart root, boolean tentacles) {
            super(root);
            this.tentacles = tentacles;
            for (int i = 0; i < this.arms.length; i++) this.arms[i] = this.part("tentacle" + i);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            float puff = 1.0F + state.prim.reach, breath = Mth.sin(age * 0.5F) * 0.03F + 1.0F;
            this.body.yRot = this.mouth.yRot = yaw * RAD;
            // o original incha o corpo a partir da origem do modelo e o devolve ao lugar
            this.body.xScale = this.body.yScale = this.body.zScale = puff;
            this.body.y = 21.0F * puff + (0.9F - puff) * 16.0F;
            this.mouth.xScale = this.mouth.yScale = this.mouth.zScale = breath;
            this.mouth.y = 21.0F * breath - 1.6F;
            show(this.tentacles, this.arms);
            for (int i = 0; i < this.arms.length; i++) {
                float offset = Mth.sin(i * 12.9898F);
                this.arms[i].xRot = (state.prim.danger ? Mth.sin(age * 0.75F + offset) * 10.0F : Mth.sin(age * 0.15F + offset) * 4.0F) * RAD;
            }
        }
    }

    /** A ferramenta assombrada não tem corpo: só o item, que a camada desenha. */
    static final class Empty extends CodedModel {
        Empty(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {}
    }

    static final class Tome extends CodedModel {
        private final ModelPart book1 = this.part("book1"), book2 = this.part("book2"), pages1 = this.part("pages1"), pages2 = this.part("pages2"), page1 = this.part("page1"), page2 = this.part("page2");

        Tome(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            float open = (Mth.sin(age * 0.18F) + 0.2F) * 0.2F;
            this.book1.zRot = this.pages1.zRot = open;
            this.book2.zRot = this.pages2.zRot = -open;
            this.page1.zRot = open + PI / 6.0F;
            this.page2.zRot = -open - PI / 6.0F;
        }
    }

    static final class Lurker extends CodedModel {
        private final ModelPart fin1 = this.part("fin1"), fin2 = this.part("fin2"), fin3 = this.part("fin3"), fin4 = this.part("fin4");
        private final ModelPart[] roots = this.parts("root1", "root2");

        Lurker(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            float beat = Mth.cos(walk * 1.3324F + PI) * 0.6F * speed;
            this.fin1.yRot = beat - 0.6806784F;
            this.fin2.yRot = -beat - 2.460914F;
            this.fin3.xRot = this.fin4.xRot = beat;
            show(state.prim.disguised, this.roots);
        }
    }

    static final class Mimic extends CodedModel {
        private final ModelPart top = this.part("top"), lock = this.part("lock");

        Mimic(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            this.top.xRot = this.lock.xRot = (Mth.sin(state.prim.clock) + 0.2F) * 0.2F - PI / 4.0F;
        }
    }

    static final class VoidEye extends CodedModel {
        private final ModelPart body1 = this.part("body1"), body2 = this.part("body2"), eye = this.part("eye");

        VoidEye(ModelPart root, boolean onlyEye) {
            super(root);
            show(!onlyEye, this.body1, this.body2);
        }

        ModelPart eye() {
            return this.eye;
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            this.body1.zRot -= age * 0.0225F;
            this.body2.zRot += age * 0.0225F;
            look(this.eye, yaw, pitch);
        }
    }

    static final class Spider extends CodedModel {
        private static final String[] LEGS = {"HindLeg", "MiddleHindLeg", "MiddleFrontLeg", "FrontLeg"};
        private static final float[] PHASE = {0.0F, PI, PI / 2.0F, PI * 1.5F};
        private final ModelPart head = this.part("head");
        private final ModelPart[] right = new ModelPart[4], left = new ModelPart[4];

        Spider(ModelPart root) {
            super(root);
            for (int i = 0; i < 4; i++) {
                this.right[i] = this.part("right" + LEGS[i]);
                this.left[i] = this.part("left" + LEGS[i]);
            }
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            look(this.head, yaw, pitch);
            for (int i = 0; i < 4; i++) {
                float turn = -Mth.cos(walk * 1.3324F + PHASE[i]) * 0.4F * speed, lift = Math.abs(Mth.sin(walk * 0.6662F + PHASE[i]) * 0.4F) * speed;
                this.right[i].yRot += turn;
                this.left[i].yRot -= turn;
                this.right[i].zRot += lift;
                this.left[i].zRot -= lift;
            }
        }
    }

    static final class Creeper extends CodedModel {
        private final ModelPart head = this.part("head");
        private final ModelPart[] legs = this.parts("leg1", "leg2", "leg3", "leg4");

        Creeper(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            look(this.head, yaw, pitch);
            this.legs[0].xRot = this.legs[3].xRot = swing(walk, speed, 0.0F, 1.4F);
            this.legs[1].xRot = this.legs[2].xRot = swing(walk, speed, PI, 1.4F);
        }
    }

    // ---------------------------------------------------------------- bichos

    static final class Lizard extends CodedModel {
        private final ModelPart body = this.part("body"), tail = this.part("tail"), head = this.part("head"), foldHead = this.part("foldHead");
        private final ModelPart leg1 = this.part("leg1"), leg2 = this.part("leg2"), leg3 = this.part("leg3"), leg4 = this.part("leg4");
        private final ModelPart[] folded = this.parts("foldHead", "foldFilch1", "foldFilch2");

        Lizard(ModelPart root) {
            super(root);
        }

        private static void put(ModelPart part, float x, float y, float z, float xRot, float yRot, float zRot) {
            part.setPos(x, y, z);
            part.setRotation(xRot, yRot, zRot);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            boolean standing = state.prim.standing;
            float beat = Mth.cos(walk * 1.3324F + PI) * speed;
            show(standing, this.head);
            show(!standing, this.folded);
            if (standing) {
                // com o achado nas mãos, corre de pé e de crista aberta
                put(this.leg1, -2.0F, 13.0F, -1.0F, 0.0F, 1.047198F, PI * 2.0F / 9.0F);
                put(this.leg2, 2.0F, 13.0F, -1.0F, 0.0F, -1.047198F, -PI * 2.0F / 9.0F);
                put(this.leg3, 2.0F, 20.0F, 5.0F, 0.0F, beat * 0.6F, 1.396263F);
                put(this.leg4, -2.0F, 20.0F, 5.0F, 0.0F, beat * 0.6F, -1.396263F);
                put(this.body, 0.0F, 16.0F, 2.0F, -0.9948377F, 0.0F, 0.0F);
                put(this.tail, 0.0F, 20.0F, 6.0F, 0.6806784F, -beat * 0.2F, 0.0F);
                look(this.head, yaw, pitch);
            } else {
                put(this.leg1, 2.0F, 22.0F, -4.0F, 0.0F, beat * 0.6F, 0.3839724F);
                put(this.leg2, -2.0F, 22.0F, -4.0F, 0.0F, -beat * 0.6F, -0.3839724F);
                put(this.leg3, 2.0F, 22.0F, 5.0F, 0.0F, beat * 0.6F, 0.3839724F);
                put(this.leg4, -2.0F, 22.0F, 5.0F, 0.0F, beat * 0.6F, -0.3839724F);
                put(this.body, 0.0F, 21.0F, 0.0F, 0.0F, 0.0F, 0.0F);
                put(this.tail, 0.0F, 21.0F, 6.0F, 0.0F, -beat * 0.2F, 0.0F);
                look(this.foldHead, yaw, pitch);
            }
        }
    }

    static final class Sprite extends CodedModel {
        private final ModelPart rightArm = this.part("rightArm"), leftArm = this.part("leftArm"), rightLeg = this.part("rightLeg"), leftLeg = this.part("leftLeg");
        private final ModelPart[] top = this.parts("head", "hat", "stem");

        Sprite(ModelPart root) {
            super(root);
        }

        ModelPart hand() {
            return this.rightArm;
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            for (ModelPart part : this.top) look(part, yaw, pitch);
            float step = Mth.cos(walk * 1.3324F + PI) * 0.8F * speed;
            this.leftArm.xRot = this.rightLeg.xRot = step;
            this.rightArm.xRot = this.leftLeg.xRot = -step;
            // estende a mão para pedir farinha de osso
            if (state.prim.begging) this.rightArm.xRot = -1.3F;
        }
    }

    /** As folhas do espírito do bosque: a copa e as três folhas soltas em volta dela. */
    static final class Leaves extends CodedModel {
        private final ModelPart head = this.part("head");
        private final ModelPart[] leaves = this.parts("leaf0", "leaf1", "leaf2");

        Leaves(ModelPart root) {
            super(root);
        }

        @Override
        protected void pose(CreatureRenderState state, float walk, float speed, float age, float yaw, float pitch) {
            look(this.head, yaw, pitch);
            for (int i = 0; i < this.leaves.length; i++) {
                this.leaves[i].yRot = yaw * RAD + 2.0F * (i + 1);
                this.leaves[i].xRot = pitch * RAD * 0.5F;
            }
        }
    }
}
