package net.mysticalcreatures.client.alex;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.RockRoll;
import org.jspecify.annotations.Nullable;

/** O jogador enrolado no peitoral rochoso: uma bola que gira para a frente. */
public final class RollingRock {
    private static final RenderStateDataKey<Float> TURN = RenderStateDataKey.create(() -> "mysticalcreatures:rock_roll");
    private static final Identifier SKIN = MysticalCreatures.id("textures/entity/equipment/alex/rocky_chestplate.png");
    private static @Nullable Model<Unit> ball;

    private RollingRock() {}

    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partialTick) {
        state.setData(TURN, RockRoll.isRolling(entity) ? (entity.tickCount + partialTick) * 30.0F : null);
    }

    public static boolean submit(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        Float turn = state.getData(TURN);
        if (turn == null) return false;
        if (ball == null) ball = AlexRenderers.still("alex_rock_roll");
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.45F, 0.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F - state.bodyRot);
        poseStack.rotateDegrees(Axis.XP, -turn);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.2F, -0.2F); // o meio do modelo, para girar em volta de si
        collector.submitModel(ball, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(SKIN), state.lightCoords, LivingEntityRenderer.getOverlayCoords(state, 0.0F), state.outlineColor);
        poseStack.popPose();
        return true;
    }
}
