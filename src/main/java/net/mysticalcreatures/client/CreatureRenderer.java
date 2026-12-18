package net.mysticalcreatures.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/** Renderizador único: escolhe a textura pela variante do indivíduo. */
public class CreatureRenderer extends MobRenderer<Creature, CreatureRenderState, EntityModel<CreatureRenderState>> {
    private final Identifier[] textures;
    private final Identifier[] glows;
    private final boolean swims;

    public CreatureRenderer(EntityRendererProvider.Context context, Kind kind, EntityModel<CreatureRenderState> model, float shadow) {
        super(context, model, shadow);
        this.textures = kind.variants.stream().map(name -> MysticalCreatures.id("textures/entity/" + name + ".png")).toArray(Identifier[]::new);
        this.glows = kind.variants.stream().map(name -> kind.glowing.contains(name) ? MysticalCreatures.id("textures/entity/" + name + "_glow.png") : null).toArray(Identifier[]::new);
        this.swims = kind.move == Kind.Move.SWIM;
        if (!kind.glowing.isEmpty()) this.addLayer(new GlowLayer(this));
    }

    /** Segunda passada do modelo com a textura de brilho, sem sombra da luz do mundo. */
    private static final class GlowLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        GlowLayer(net.minecraft.client.renderer.entity.RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.glow == null) return;
            collector.order(1).submitModel(this.getParentModel(), state, poseStack, net.minecraft.client.renderer.rendertype.RenderTypes.eyes(state.glow),
                    light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new CreatureRenderState();
    }

    @Override
    public void extractRenderState(Creature entity, CreatureRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.texture = this.textures[Math.floorMod(entity.getVariant(), this.textures.length)];
        state.glow = this.glows[Math.floorMod(entity.getVariant(), this.glows.length)];
        state.flying = entity.isFlying();
        state.aquatic = this.swims;
        state.running = entity.isAggressive();
        state.attackProgress = entity.attackProgress(partialTick);
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return state.texture != null ? state.texture : this.textures[0];
    }
}
