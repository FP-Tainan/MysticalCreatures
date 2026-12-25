package net.mysticalcreatures.client.rift;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.rift.EnderBullet;

/** O projétil do enderman das ilhas: gira sem parar e brilha no escuro. */
final class EnderBulletRenderer extends EntityRenderer<EnderBullet, EnderBulletRenderer.State> {
    static final class State extends EntityRenderState {
        final CreatureRenderState body = new CreatureRenderState();
    }

    private static final Identifier SKIN = RiftRenderers.texture("rift/ender_bullet");
    private final RiftModel model = new RiftModel("rift_bullet");

    EnderBulletRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected int getBlockLightLevel(EnderBullet bullet, BlockPos pos) {
        return 15;
    }

    @Override
    public void extractRenderState(EnderBullet bullet, State state, float partialTick) {
        super.extractRenderState(bullet, state, partialTick);
        state.body.ageInTicks = state.ageInTicks;
        state.body.ice.reset();
        state.body.ice.saint.role = "spin";
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, state.body, poseStack, RenderTypes.entityTranslucentEmissive(SKIN), state.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
