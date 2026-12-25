package net.mysticalcreatures.client.fangs;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.fangs.ClawHook;
import net.mysticalcreatures.item.FangItems;
import org.jspecify.annotations.Nullable;

/** O gancho da garra de captura, sempre de frente para quem olha, e a linha que vai dele à mão do dono. */
final class ClawHookRenderer extends EntityRenderer<ClawHook, ClawHookRenderer.State> {
    private static final int STEPS = 16;
    private static final float SIZE = 0.3F, LIFT = 0.125F, SAG = 0.3F;

    static final class State extends EntityRenderState {
        boolean netherite;
        @Nullable Vec3 hand;
    }

    ClawHookRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** A linha sai da tela muito antes do gancho. */
    @Override
    public boolean shouldRender(ClawHook hook, Frustum culler, double x, double y, double z, float partialTick) {
        return true;
    }

    @Override
    protected boolean affectedByCulling(ClawHook hook) {
        return false;
    }

    @Override
    public void extractRenderState(ClawHook hook, State state, float partialTick) {
        super.extractRenderState(hook, state, partialTick);
        state.netherite = hook.isNetherite();
        state.hand = hook.getOwner() instanceof Player owner ? this.hand(owner, partialTick).subtract(hook.getPosition(partialTick).add(0.0, LIFT, 0.0)) : null;
    }

    /** Onde está a mão que segura a garra; em primeira pessoa, o canto da tela em que ela aparece. */
    private Vec3 hand(Player owner, float partialTick) {
        float swing = Mth.sin(Mth.sqrt(owner.getSwingAnimation(partialTick)) * Mth.PI);
        HumanoidArm arm = FangItems.isCatchingClaw(owner.getMainHandItem()) ? owner.getMainArm() : owner.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        if (this.entityRenderDispatcher.options.getCameraType().isFirstPerson() && owner == Minecraft.getInstance().player) {
            float fov = this.entityRenderDispatcher.options.fov().get().intValue();
            return owner.getEyePosition(partialTick).add(this.entityRenderDispatcher.camera.getNearPlane(fov).getPointOnPlane(side * 0.525F, -0.1F).scale(960.0 / fov).yRot(swing * 0.5F).xRot(-swing * 0.7F));
        }
        float yaw = Mth.lerp(partialTick, owner.yBodyRotO, owner.yBodyRot) * Mth.DEG_TO_RAD, scale = owner.getScale();
        double sin = Mth.sin(yaw), cos = Mth.cos(yaw), right = side * 0.35 * scale, front = (0.35 + 0.45 * swing) * scale;
        return owner.getEyePosition(partialTick).add(-cos * right - sin * front, (owner.isCrouching() ? -0.1875 : 0.0) - 0.45 * scale, -sin * right + cos * front);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, LIFT, 0.0F);
        poseStack.pushPose();
        poseStack.rotate(camera.orientation);
        poseStack.scale(SIZE, SIZE, SIZE);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(FangRenderers.texture(state.netherite ? "claw_hook_netherite" : "claw_hook")), (pose, buffer) -> {
            corner(buffer, pose, state.lightCoords, 0, 0);
            corner(buffer, pose, state.lightCoords, 1, 0);
            corner(buffer, pose, state.lightCoords, 1, 1);
            corner(buffer, pose, state.lightCoords, 0, 1);
        });
        poseStack.popPose();
        Vec3 hand = state.hand;
        if (hand != null) {
            float width = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, buffer) -> {
                for (int i = 0; i < STEPS; i++) {
                    Vec3 from = along(hand, i), to = along(hand, i + 1);
                    knot(buffer, pose, from, to, width);
                    knot(buffer, pose, to, from, width);
                }
            });
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** A linha pende um pouco no meio. */
    private static Vec3 along(Vec3 hand, int step) {
        double t = (double) step / STEPS;
        return hand.scale(t).subtract(0.0, SAG * Math.sin(Math.PI * t), 0.0);
    }

    private static void knot(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, Vec3 next, float width) {
        Vec3 way = next.subtract(at).normalize();
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(0xFF000000).setNormal(pose, (float) way.x, (float) way.y, (float) way.z).setLineWidth(width);
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, int light, int x, int y) {
        buffer.addVertex(pose, x - 0.5F, y - 0.5F, 0.0F).setColor(-1).setUv(x, 1 - y).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    /** Se a garra na mão deste jogador já lançou o gancho: o desenho dela muda. */
    record Cast() implements ConditionalItemModelProperty {
        static final MapCodec<Cast> CODEC = MapCodec.unit(new Cast());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
            if (!(owner instanceof Player player) || !FangItems.isCatchingClaw(stack)) return false;
            ItemStack thrower = FangItems.isCatchingClaw(player.getMainHandItem()) ? player.getMainHandItem() : player.getOffhandItem();
            return thrower == stack && ClawHook.of(player) != null;
        }

        @Override
        public MapCodec<Cast> type() {
            return CODEC;
        }
    }
}
