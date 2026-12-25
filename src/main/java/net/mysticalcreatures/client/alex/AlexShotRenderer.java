package net.mysticalcreatures.client.alex;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.alex.AlexShot;
import org.jspecify.annotations.Nullable;

/** Os tiros: o cubo do verme, que gira dentro do outro e perde o azul conforme desiste; os cuspes e o gelo, que voam como flechas; a areia, em gotas; o grão de pólen. */
final class AlexShotRenderer extends EntityRenderer<AlexShot, AlexShotRenderer.State> {
    private static final Identifier CUBE = AlexRenderers.texture("void_worm_shot");
    private final AlexShot.Flavor flavor;
    private final Identifier texture;
    private final @Nullable CubeModel cube;
    private final @Nullable Model<Unit> grain;

    static final class State extends EntityRenderState {
        Vec3 way = Vec3.ZERO;
        int color = -1;
    }

    AlexShotRenderer(EntityRendererProvider.Context context, AlexShot.Flavor flavor) {
        super(context);
        this.flavor = flavor;
        this.texture = AlexRenderers.texture(switch (flavor) {
            case HEMOLYMPH -> "hemolymph";
            case SAND -> "sand_shot";
            case ICE -> "ice_shard";
            case POLLEN -> "pollen_ball";
            default -> "mosquito_spit";
        });
        this.grain = flavor == AlexShot.Flavor.POLLEN ? AlexRenderers.still("alex_pollen_ball") : flavor == AlexShot.Flavor.SAND ? new Model.Simple(context.bakeLayer(ModelLayers.LLAMA_SPIT), RenderTypes::entityCutout) : null;
        this.cube = flavor == AlexShot.Flavor.VOID ? new CubeModel(JsonModels.bake("alex_void_worm_shot")) : null;
    }

    private static final class CubeModel extends Model<State> {
        private final ModelPart glass, cube;

        CubeModel(ModelPart root) {
            super(root, RenderTypes::entityTranslucent);
            this.glass = JsonModels.parts(root, "alex_void_worm_shot").get("glass");
            this.cube = JsonModels.parts(root, "alex_void_worm_shot").get("cube");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            float age = state.ageInTicks, outer = 1.0F + 0.25F * Math.abs(Mth.sin(age * 0.6F)), inner = 1.0F + 0.5F * Math.abs(Mth.cos(age * 0.2F));
            this.glass.xRot += age * 0.25F;
            this.cube.xRot += age * 0.5F;
            this.glass.xScale = this.glass.yScale = this.glass.zScale = outer;
            this.cube.xScale = this.cube.yScale = this.cube.zScale = inner;
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(AlexShot shot, State state, float partialTick) {
        super.extractRenderState(shot, state, partialTick);
        state.way = shot.getDeltaMovement();
        state.color = shot.color();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Vec3 way = state.way.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : state.way.normalize();
        poseStack.pushPose();
        poseStack.translate(0.0F, state.boundingBoxHeight * 0.5F, 0.0F);
        poseStack.rotateDegrees(Axis.YP, (float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
        poseStack.rotateDegrees(Axis.XP, (float) (-Math.asin(way.y) * Mth.RAD_TO_DEG));
        if (this.cube != null) {
            float calm = Math.clamp((state.ageInTicks - AlexShot.LOOSE) / (AlexShot.CHASE - AlexShot.LOOSE), 0.0F, 1.0F);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.35F, 0.0F);
            collector.submitModel(this.cube, state, poseStack, RenderTypes.entityTranslucent(CUBE), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(1.0F, Mth.lerp(calm, 0.2F, 1.0F), Mth.lerp(calm, 0.2F, 1.0F), 1.0F), null, state.outlineColor);
        } else if (this.grain != null) {
            boolean sand = this.flavor == AlexShot.Flavor.SAND;
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            if (sand) poseStack.rotateDegrees(Axis.YP, 90.0F);
            poseStack.translate(0.0F, sand ? -0.1F : -1.5F, 0.0F);
            collector.submitModel(this.grain, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(this.texture), sand ? state.lightCoords : LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.color, null, state.outlineColor);
        } else {
            this.dart(state, poseStack, collector);
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** Quatro lâminas em cruz e o fundo, como a flecha do jogo. */
    private void dart(State state, PoseStack poseStack, SubmitNodeCollector collector) {
        float size = this.flavor == AlexShot.Flavor.HEMOLYMPH ? 0.075F : 0.05F, far = 8.0F * size, wide = 2.0F * size, v = this.flavor == AlexShot.Flavor.BLOOD ? 0.25F : 0.15625F, u = 0.5F;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(this.texture), (pose, buffer) -> {
            for (int blade = 0; blade < 4; blade++) {
                float angle = blade * Mth.HALF_PI + Mth.PI / 4.0F, x = Mth.cos(angle) * wide, y = Mth.sin(angle) * wide;
                AlexRenderers.corner(buffer, pose, -x, -y, -far, -1, 0.0F, 0.0F);
                AlexRenderers.corner(buffer, pose, -x, -y, far, -1, u, 0.0F);
                AlexRenderers.corner(buffer, pose, x, y, far, -1, u, v);
                AlexRenderers.corner(buffer, pose, x, y, -far, -1, 0.0F, v);
            }
            AlexRenderers.corner(buffer, pose, -wide, -wide, far * 0.875F, -1, 0.0F, v);
            AlexRenderers.corner(buffer, pose, wide, -wide, far * 0.875F, -1, v, v);
            AlexRenderers.corner(buffer, pose, wide, wide, far * 0.875F, -1, v, v * 2.0F);
            AlexRenderers.corner(buffer, pose, -wide, wide, far * 0.875F, -1, 0.0F, v * 2.0F);
        });
    }
}
