package net.mysticalcreatures.client.brood;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.brood.BroodEffects;

/** A teia em volta do jogador preso, e na tela de quem está dentro dela. */
public final class Cocoon {
    private static final RenderStateDataKey<Boolean> STUCK = RenderStateDataKey.create(() -> "mysticalcreatures:webbed");
    private static final Identifier SKIN = BroodRenderers.texture("brood/webbed_overlay"), SCREEN = MysticalCreatures.id("textures/gui/webbed_screen.png");

    private Cocoon() {}

    static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new Layer(avatar));
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, MysticalCreatures.id("webbed"), Cocoon::screen);
    }

    public static void extract(LivingEntity entity, LivingEntityRenderState state) {
        state.setData(STUCK, BroodEffects.isStuck(entity) ? true : null);
    }

    private static void screen(GuiGraphicsExtractor graphics) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || !BroodEffects.isStuck(game.player) || !game.options.getCameraType().isFirstPerson()) return;
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        graphics.blit(GuiPipeline.TEXTURED, SCREEN, 0, 0, 0.0F, 0.0F, width, height, width, height);
    }

    private static final class Layer extends RenderLayer<AvatarRenderState, PlayerModel> {
        Layer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            if (state.getData(STUCK) == null || state.isInvisible) return;
            poseStack.pushPose();
            poseStack.scale(1.12F, 1.05F, 1.12F);
            collector.order(2).submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityTranslucent(SKIN), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }
}
