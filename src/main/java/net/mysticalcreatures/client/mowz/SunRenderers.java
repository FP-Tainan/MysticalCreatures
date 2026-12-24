package net.mysticalcreatures.client.mowz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.mowz.SolarBeam;
import net.mysticalcreatures.entity.mowz.Sunstrike;
import net.mysticalcreatures.entity.mowz.SuperNova;
import org.joml.Quaternionf;

/** O desenho dos três poderes do sol que ficam no mundo: o raio do céu, o raio solar e a supernova. */
final class SunRenderers {
    private SunRenderers() {}

    /** O que todos têm: a luz vem deles, e aparecem mesmo com o centro fora da tela. */
    private abstract static class Bright<T extends Entity, S extends EntityRenderState> extends EntityRenderer<T, S> {
        Bright(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected boolean affectedByCulling(T entity) {
            return false;
        }
    }

    // ---------------------------------------------------------------- o raio do céu

    static final class StrikeRenderer extends Bright<Sunstrike, StrikeRenderer.State> {
        static final class State extends EntityRenderState {
            float height;
            int seed;
            /** Os nove pedaços de chão em volta que levam a marca. */
            final boolean[] ground = new boolean[9];
            double dx, dz;
        }

        private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(SunLayer.STRIKE);

        StrikeRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(Sunstrike entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.height = (float) (entity.level().getMaxY() - state.y);
            state.seed = entity.getId();
            BlockPos center = BlockPos.containing(entity.getX(), entity.getY() - 0.5, entity.getZ());
            state.dx = entity.getX() - center.getX();
            state.dz = entity.getZ() - center.getZ();
            if (state.ageInTicks > Sunstrike.LENGTH) {
                for (int i = 0; i < 9; i++) {
                    BlockPos pos = center.offset(i / 3 - 1, 0, i % 3 - 1);
                    state.ground[i] = i == 4 || entity.level().getBlockState(pos).isFaceSturdy(entity.level(), pos, Direction.UP) && !entity.level().getBlockState(pos.above()).isSolidRender();
                }
            }
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            float age = state.ageInTicks;
            if (age > Sunstrike.LENGTH) this.scorch(state, poseStack, collector);
            else if (age > 0.0F && state.height > 0.0F) {
                boolean drawing = age < Sunstrike.BLAST;
                float draw = age / Sunstrike.BLAST, strike = Math.clamp((age - Sunstrike.BLAST) / (Sunstrike.LENGTH - Sunstrike.BLAST), 0.0F, 1.0F);
                int color = ARGB.white((drawing ? Math.min(1.0F, draw * 2.0F) * 0.7F : 1.0F));
                int ring = Math.min(10, (int) ((drawing ? draw : strike) * 11.0F));
                float off = 0.1F * (ring % 2), low = -1.6F + off, high = 1.6F + off, u = ring / 16.0F, v = drawing ? 0.0F : 0.5F;
                collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> SunLayer.quad(pose, buffer, new float[][] {{low, 0, low}, {low, 0, high}, {high, 0, high}, {high, 0, low}}, u, v, u + 0.0625F, v + 0.5F, color));
                // o facho vira de lado para a câmera, mas fica em pé
                float r = drawing ? 2.0F - 1.75F * draw : 1.0F, top = state.height, frame = drawing ? 0.0F : Math.min(31, (int) (strike * 32.0F)) / 32.0F;
                poseStack.pushPose();
                poseStack.rotateDegrees(Axis.YP, -camera.yRot);
                collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> SunLayer.quad(pose, buffer, new float[][] {{-r, 0, 0}, {-r, top, 0}, {r, top, 0}, {r, 0, 0}}, 0.875F, frame, 1.0F, frame + 0.03125F, color));
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }

        /** A marca queimada, só nos blocos que têm chão. */
        private void scorch(State state, PoseStack poseStack, SubmitNodeCollector collector) {
            float flipX = (state.seed & 1) == 0 ? 1.0F : -1.0F, flipZ = (state.seed & 2) == 0 ? 1.0F : -1.0F;
            // some aos poucos nos últimos cinco segundos
            int color = ARGB.white(Math.clamp((Sunstrike.LINGER - state.ageInTicks) / 100.0F, 0.0F, 1.0F));
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SunLayer.STRIKE), (pose, buffer) -> {
                for (int i = 0; i < 9; i++) {
                    if (!state.ground[i]) continue;
                    float x0 = Math.max(-1.2F, (float) (i / 3 - 1 - state.dx)), x1 = Math.min(1.2F, (float) (i / 3 - state.dx)), z0 = Math.max(-1.2F, (float) (i % 3 - 1 - state.dz)), z1 = Math.min(1.2F, (float) (i % 3 - state.dz));
                    if (x0 >= x1 || z0 >= z1) continue;
                    SunLayer.quad(pose, buffer, new float[][] {{x0, -0.045F, z0}, {x0, -0.045F, z1}, {x1, -0.045F, z1}, {x1, -0.045F, z0}}, 0.75F + 0.0625F * (flipX * x0 / 2.4F + 0.5F), 0.5F + 0.5F * (flipZ * z0 / 2.4F + 0.5F),
                            0.75F + 0.0625F * (flipX * x1 / 2.4F + 0.5F), 0.5F + 0.5F * (flipZ * z1 / 2.4F + 0.5F), color);
                }
            });
        }
    }

    // ---------------------------------------------------------------- o raio solar

    static final class BeamRenderer extends Bright<SolarBeam, BeamRenderer.State> {
        static final class State extends EntityRenderState {
            Vec3 way = Vec3.ZERO;
            Direction side;
            int frame;
            float yaw, pitch;
            boolean own;
        }

        private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(MowzRenderers.texture("solar_beam"));

        BeamRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(SolarBeam entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.way = entity.end(partialTick).subtract(state.x, state.y, state.z);
            state.side = entity.side();
            state.yaw = entity.getYRot(partialTick);
            state.pitch = entity.getXRot(partialTick);
            state.frame = entity.frame(partialTick);
            Minecraft game = Minecraft.getInstance();
            state.own = entity.caster() == game.getCameraEntity() && game.options.getCameraType().isFirstPerson();
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.frame >= 0) {
                if (!state.own) flash(state, poseStack, collector, camera.orientation, 0.0F);
                float length = (float) state.way.length(), from = state.own ? -1.0F : 0.0F, v = 0.5F + 0.03125F * state.frame;
                poseStack.pushPose();
                // deitado, virado para o rumo do olhar e inclinado com ele: as duas folhas ficam de pé, abertas conforme a câmera
                poseStack.rotateDegrees(Axis.XP, 90.0F);
                poseStack.rotateDegrees(Axis.ZP, state.yaw);
                poseStack.rotateDegrees(Axis.XP, state.pitch);
                for (int turn : state.own ? new int[] {0} : new int[] {-1, 1}) {
                    poseStack.pushPose();
                    poseStack.rotateDegrees(Axis.YP, turn * (camera.xRot + 90.0F));
                    collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> SunLayer.quad(pose, buffer, new float[][] {{-1, from, 0}, {-1, length, 0}, {1, length, 0}, {1, from, 0}}, 0.0F, v, 0.078125F, v + 0.03125F, -1));
                    poseStack.popPose();
                }
                poseStack.popPose();
                poseStack.pushPose();
                poseStack.translate(state.way.x, state.way.y, state.way.z);
                flash(state, poseStack, collector, camera.orientation, 0.0F);
                if (state.side != null) flash(state, poseStack, collector, state.side.getRotation().rotateX(Mth.HALF_PI), -0.01F);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }

        /** A bola de luz de cada ponta, e a que se espalha na face do bloco. */
        private static void flash(State state, PoseStack poseStack, SubmitNodeCollector collector, Quaternionf facing, float z) {
            float u = 0.0625F * state.frame;
            poseStack.pushPose();
            poseStack.rotate(facing);
            collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> SunLayer.quad(pose, buffer, new float[][] {{-1.3F, -1.3F, z}, {-1.3F, 1.3F, z}, {1.3F, 1.3F, z}, {1.3F, -1.3F, z}}, u, 0.0F, u + 0.0625F, 0.5F, -1));
            poseStack.popPose();
        }
    }

    // ---------------------------------------------------------------- a supernova

    static final class NovaRenderer extends Bright<SuperNova, EntityRenderState> {
        private static final RenderType[] FRAMES = new RenderType[16];

        static {
            for (int i = 0; i < FRAMES.length; i++) FRAMES[i] = RenderTypes.entityTranslucentEmissive(MowzRenderers.texture("super_nova_" + (i + 1)));
        }

        NovaRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public EntityRenderState createRenderState() {
            return new EntityRenderState();
        }

        @Override
        public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            float share = Math.min(1.0F, state.ageInTicks / SuperNova.DURATION), size = Mth.sqrt(share) * 3.0F + 0.05F * Mth.cos(state.ageInTicks * 3.0F);
            int color = ARGB.white(Math.max(0.0F, (1.0F - share * share * share * share) * 0.4F));
            // quatro cubos, um dentro do outro, cada um virado um quarto de volta a mais
            for (int shell = 3; shell >= 0; shell--) {
                float r = 2.0F * size * (1.0F - 0.2F * shell);
                poseStack.pushPose();
                poseStack.translate(0.0F, 1.0F, 0.0F);
                poseStack.rotate(new Quaternionf().rotationZYX(shell * Mth.HALF_PI, shell * Mth.HALF_PI, shell * Mth.HALF_PI));
                collector.submitCustomGeometry(poseStack, FRAMES[Math.floorMod((int) state.ageInTicks, 16)], (pose, buffer) -> {
                    for (int side = -1; side <= 1; side += 2) {
                        float s = side * r;
                        SunLayer.quad(pose, buffer, new float[][] {{-r, -r, s}, {-r, r, s}, {r, r, s}, {r, -r, s}}, 0, 0, 1, 1, color);
                        SunLayer.quad(pose, buffer, new float[][] {{s, -r, -r}, {s, r, -r}, {s, r, r}, {s, -r, r}}, 0, 0, 1, 1, color);
                        SunLayer.quad(pose, buffer, new float[][] {{-r, s, -r}, {-r, s, r}, {r, s, r}, {r, s, -r}}, 0, 0, 1, 1, color);
                    }
                });
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }
}
