package net.mysticalcreatures.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.LizardBannerBlock;
import net.mysticalcreatures.block.LizardBannerBlockEntity;
import org.jspecify.annotations.Nullable;

/** Desenha o estandarte de 3 blocos virado para o lado do bloco, como o LizardBannerRenderer do tral. */
final class LizardBannerRenderer implements BlockEntityRenderer<LizardBannerBlockEntity, LizardBannerRenderer.State> {
    private final LizardBannerModel model;

    LizardBannerRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new LizardBannerModel(context.bakeLayer(LizardBannerModel.STAND));
    }

    static final class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LizardBannerBlockEntity blockEntity, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.facing = blockEntity.getBlockState().getValue(LizardBannerBlock.FACING);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 1.5F, 0.5F);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        // a frente do modelo olha para o norte; o y do giro troca de sinal com o espelho
        poseStack.rotateDegrees(Axis.YP, switch (state.facing) {
            case EAST -> 90.0F;
            case WEST -> -90.0F;
            case SOUTH -> 180.0F;
            default -> 0.0F;
        });
        collector.submitModel(this.model, Unit.INSTANCE, poseStack, this.model.renderType(LizardBannerModel.TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        if (state.breakProgress != null) {
            collector.order(1).submitCrumblingOverlay(this.model, Unit.INSTANCE, poseStack, this.model.renderType(LizardBannerModel.TEXTURE),
                    state.lightCoords, OverlayTexture.NO_OVERLAY, -1, state.breakProgress);
        }
        poseStack.popPose();
    }
}
