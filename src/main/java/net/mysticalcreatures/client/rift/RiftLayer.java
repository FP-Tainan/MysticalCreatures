package net.mysticalcreatures.client.rift;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.entity.rift.RiftBreed;

/** O bloco nas mãos do enderman, e os outros dois brilhos do das ilhas do End. */
final class RiftLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
    private static final BlockDisplayContext CARRIED = BlockDisplayContext.create();
    private static final List<Identifier> STARS = List.of(RiftRenderers.texture("rift/end_islands_enderman_glow_2"), RiftRenderers.texture("rift/end_islands_enderman_glow_3"));
    private final BlockModelResolver blocks;
    private final Kind.Ice species;

    RiftLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context, Kind.Ice species) {
        super(parent);
        this.blocks = context.getBlockModelResolver();
        this.species = species;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        if (this.species == Kind.Ice.END_ISLANDS_ENDERMAN) {
            int order = 2;
            for (Identifier star : STARS) collector.order(order++).submitModel(this.getParentModel(), state, poseStack, RenderTypes.eyes(star), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0);
        }
        BlockState carried = state.getData(RiftRenderers.CARRIED);
        if (carried == null || !(this.getParentModel() instanceof RiftModel body)) return;
        BlockModelRenderState block = new BlockModelRenderState();
        this.blocks.update(block, carried, CARRIED);
        poseStack.pushPose();
        body.setupAnim(state);
        body.toHands(poseStack, RiftBreed.of(this.species).arm);
        poseStack.rotateDegrees(Axis.XP, 20.0F);
        poseStack.rotateDegrees(Axis.YP, 45.0F);
        poseStack.scale(-0.5F, -0.5F, 0.5F);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        block.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }
}
