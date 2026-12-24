package net.mysticalcreatures.client.mowz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.entity.mowz.EarthSpike;
import net.mysticalcreatures.entity.mowz.Fissure;
import net.mysticalcreatures.entity.mowz.Geomancy;

/** O desenho do que a geomancia ergue: blocos do jogo, inteiros, na pose dos ossos do original. */
final class StoneRenderers {
    private StoneRenderers() {}

    static class StoneState extends EntityRenderState {
        final MovingBlockRenderState block = new MovingBlockRenderState();
        float yaw;
    }

    abstract static class StoneRenderer<T extends Geomancy, S extends StoneState> extends EntityRenderer<T, S> {
        StoneRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void extractRenderState(T entity, S state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.yaw = entity.getYRot(partialTick);
            BlockPos pos = BlockPos.containing(entity.getX(), entity.getBoundingBox().maxY, entity.getZ());
            state.block.randomSeedPos = BlockPos.ZERO;
            state.block.blockPos = pos;
            state.block.blockState = entity.block();
            if (entity.level() instanceof ClientLevel level) {
                state.block.biome = level.getBiome(pos);
                state.block.cardinalLighting = level.cardinalLighting();
                state.block.lightEngine = level.getLightEngine();
            }
        }

        /** Um bloco inteiro, com o meio da base dele neste ponto. */
        static void block(StoneState state, PoseStack poseStack, SubmitNodeCollector collector) {
            if (state.block.blockState.getRenderShape() != RenderShape.MODEL) return;
            poseStack.pushPose();
            poseStack.translate(-0.5F, 0.0F, -0.5F);
            collector.submitMovingBlock(poseStack, state.block, state.outlineColor);
            poseStack.popPose();
        }
    }

    // ---------------------------------------------------------------- o espinho

    static final class SpikeRenderer extends StoneRenderer<EarthSpike, StoneState> {
        /** Osso do GeckoLib: o de cima na lista (ou -1), o pivô e o giro em graus. */
        private record Bone(int parent, float x, float y, float z, float rx, float ry, float rz, boolean drawn) {
            void enter(PoseStack poseStack, float rise) {
                poseStack.translate(0.0F, rise / 16.0F, 0.0F);
                poseStack.translate(-this.x / 16.0F, this.y / 16.0F, this.z / 16.0F);
                poseStack.rotateDegrees(Axis.ZP, this.rz);
                poseStack.rotateDegrees(Axis.YP, -this.ry);
                poseStack.rotateDegrees(Axis.XP, -this.rx);
            }

            void leave(PoseStack poseStack) {
                poseStack.translate(this.x / 16.0F, -this.y / 16.0F, -this.z / 16.0F);
            }
        }

        private static final Bone[] BONES = {
                new Bone(-1, 0.0F, -14.0F, 4.0F, 16.1735F, 0.0F, 0.0F, false), new Bone(0, 0.0F, -14.0F, 4.0F, 0.0F, -21.69365F, -6.1191F, true), new Bone(1, 0.0F, 2.0F, 4.0F, 0.0F, 0.0F, 0.0F, true),
                new Bone(1, -3.75F, -4.0F, 0.5F, -6.3378F, -14.94159F, 5.17544F, true), new Bone(3, -3.75F, -20.0F, 0.5F, 0.0F, 0.0F, 0.0F, true),
                new Bone(1, 5.0F, -11.0F, 8.0F, 7.43656F, -44.5119F, -10.54684F, true), new Bone(5, 5.0F, -27.0F, 8.0F, 0.0F, 0.0F, 0.0F, true)};

        SpikeRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public StoneState createRenderState() {
            return new StoneState();
        }

        /** Brota num quinto de segundo, passa um pouco e assenta. */
        private static float rise(int bone, float seconds) {
            float settle = 1.0F - (float) Math.pow(1.0F - Math.clamp(seconds / 0.48F, 0.0F, 1.0F), 3.0);
            return switch (bone) {
                case 1 -> seconds < 0.16F ? Mth.lerp((float) Math.pow(seconds / 0.16F, 5.0), -22.0F, 2.0F) : 2.0F * (float) Math.pow(1.0F - Math.clamp((seconds - 0.16F) / 0.32F, 0.0F, 1.0F), 3.0);
                case 3 -> -4.0F * (1.0F - settle);
                case 5 -> -6.0F * (1.0F - settle);
                default -> 0.0F;
            };
        }

        @Override
        public void submit(StoneState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            float seconds = state.ageInTicks / 20.0F;
            for (int i = 0; i < BONES.length; i++) {
                if (!BONES[i].drawn) continue;
                poseStack.pushPose();
                poseStack.rotateDegrees(Axis.YP, 180.0F - state.yaw);
                List<Integer> path = new ArrayList<>();
                for (int at = BONES[i].parent; at >= 0; at = BONES[at].parent) path.addFirst(at);
                for (int at : path) {
                    BONES[at].enter(poseStack, rise(at, seconds));
                    BONES[at].leave(poseStack);
                }
                BONES[i].enter(poseStack, rise(i, seconds));
                block(state, poseStack, collector);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    // ---------------------------------------------------------------- a rachadura

    static final class CrackRenderer extends EntityRenderer<Fissure.Crack, CrackRenderer.State> {
        static final class State extends EntityRenderState {
            int stage;
            /** Quatro cantos por face, cada um com x, y, z, u e v. */
            final List<float[]> faces = new ArrayList<>();
        }

        private static final RenderType[] TYPES = new RenderType[6];
        private static final float SIZE = 2.0F, REACH = 1.45F, OFF = 0.004F;
        private static final Direction[] SIDES = {Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH};

        static {
            for (int i = 0; i < TYPES.length; i++) TYPES[i] = RenderTypes.entityTranslucent(MowzRenderers.texture("crack_" + i));
        }

        CrackRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        private static boolean full(Level level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            return state.getRenderShape() != RenderShape.INVISIBLE && state.isCollisionShapeFullBlock(level, pos);
        }

        /** A rachadura inteira cobre quatro blocos, girada para onde a fenda corre. */
        private static float[] corner(float x, float y, float z, float turn) {
            float cos = Mth.cos(turn), sin = Mth.sin(turn);
            return new float[] {x, y, z, (x * cos - z * sin) / 4.0F + 0.5F, (x * sin + z * cos) / 4.0F + 0.5F};
        }

        private static float[] face(float[]... corners) {
            float[] all = new float[20];
            for (int i = 0; i < 4; i++) System.arraycopy(corners[i], 0, all, i * 5, 5);
            return all;
        }

        private static float[] moved(float[] corner, float dx, float dy, float dz) {
            return new float[] {corner[0] + dx, corner[1] + dy, corner[2] + dz, corner[3], corner[4]};
        }

        @Override
        public void extractRenderState(Fissure.Crack entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.stage = entity.stage();
            state.faces.clear();
            Level level = entity.level();
            float turn = -(entity.getYRot() + 180.0F) * Mth.DEG_TO_RAD;
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(entity.getX() - REACH, entity.getY() - 1.0, entity.getZ() - REACH), BlockPos.containing(entity.getX() + REACH, entity.getY() + 1.0, entity.getZ() + REACH))) {
                if (!full(level, pos.below()) || full(level, pos)) continue;
                float x0 = Math.max(-SIZE, (float) (pos.getX() - entity.getX())), x1 = Math.min(SIZE, (float) (pos.getX() + 1 - entity.getX())), z0 = Math.max(-SIZE, (float) (pos.getZ() - entity.getZ())),
                        z1 = Math.min(SIZE, (float) (pos.getZ() + 1 - entity.getZ())), y = (float) (pos.getY() - entity.getY()) + OFF;
                float[][] corners = {corner(x0, y, z0, turn), corner(x1, y, z0, turn), corner(x1, y, z1, turn), corner(x0, y, z1, turn)};
                state.faces.add(face(corners[3], corners[2], corners[1], corners[0]));
                // onde o chão desce um degrau, ela escorre pela parede
                for (int i = 0; i < 4; i++) {
                    BlockPos down = pos.relative(SIDES[i]).below(2);
                    if (!full(level, down) || full(level, down.above())) continue;
                    float dx = SIDES[i].getStepX() * OFF, dz = SIDES[i].getStepZ() * OFF;
                    float[] from = moved(corners[(i + 3) % 4], dx, 0.0F, dz), to = moved(corners[i], dx, 0.0F, dz);
                    state.faces.add(face(from, to, moved(to, 0.0F, -1.0F, 0.0F), moved(from, 0.0F, -1.0F, 0.0F)));
                }
            }
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            List<float[]> faces = List.copyOf(state.faces);
            int light = state.lightCoords, color = ARGB.colorFromFloat(0.65F, 0.0F, 0.0F, 0.0F);
            if (!faces.isEmpty()) collector.submitCustomGeometry(poseStack, TYPES[state.stage], (pose, buffer) -> {
                for (float[] face : faces) for (int i = 0; i < 20; i += 5) vertex(pose, buffer, face, i, color, light);
            });
            super.submit(state, poseStack, collector, camera);
        }

        private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float[] v, int i, int color, int light) {
            buffer.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(color).setUv(v[i + 3], v[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
        }
    }
}
