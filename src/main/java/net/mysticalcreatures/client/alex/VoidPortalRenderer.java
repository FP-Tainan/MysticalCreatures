package net.mysticalcreatures.client.alex;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.entity.alex.VoidPortal;
import org.joml.Quaternionf;

/** O rasgo do verme: abre em dez quadros, fica aberto e se fecha pelos mesmos dez. */
final class VoidPortalRenderer extends EntityRenderer<VoidPortal, VoidPortalRenderer.State> {
    private static final List<Identifier> GROW = AlexRenderers.frames("portal/portal_grow_", 10), IDLE = AlexRenderers.frames("portal/portal_idle_", 3);

    static final class State extends EntityRenderState {
        Direction side = Direction.UP;
        float life;
    }

    VoidPortalRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(VoidPortal portal, State state, float partialTick) {
        super.extractRenderState(portal, state, partialTick);
        state.side = portal.side();
        state.life = portal.life() - partialTick;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float open = Math.min(state.ageInTicks, state.life);
        Identifier frame = open < VoidPortal.GROW ? GROW.get(Math.clamp((int) (open * 0.5F), 0, 9)) : IDLE.get((int) (state.ageInTicks / 3.0F) % 3);
        poseStack.pushPose();
        // o giro do lado leva o "para cima" até ele; a face do quadrado olha para o sul
        poseStack.rotate(state.side.getRotation());
        poseStack.rotate(new Quaternionf().rotationX((float) (-Math.PI / 2.0)));
        poseStack.scale(2.0F, 2.0F, 2.0F);
        AlexRenderers.square(poseStack, collector, RenderTypes.entityTranslucentEmissive(frame), -1);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
