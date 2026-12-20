package net.mysticalcreatures.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/** Renderizador único: escolhe a textura e, quando a variante tem um próprio, o modelo pela variante do indivíduo. */
public class CreatureRenderer extends MobRenderer<Creature, CreatureRenderState, EntityModel<CreatureRenderState>> {
    private final Identifier[] textures;
    private final Identifier[] glows;
    /** Um modelo por variante; quando a criatura tem um só, a lista tem um. */
    private final List<EntityModel<CreatureRenderState>> models;
    private final boolean swims;

    public CreatureRenderer(EntityRendererProvider.Context context, Kind kind, List<EntityModel<CreatureRenderState>> models, float shadow) {
        super(context, models.getFirst(), shadow);
        this.models = List.copyOf(models);
        this.textures = kind.variants.stream().map(name -> MysticalCreatures.id("textures/entity/" + name + ".png")).toArray(Identifier[]::new);
        this.glows = kind.variants.stream().map(name -> kind.glowing.contains(name) ? MysticalCreatures.id("textures/entity/" + name + "_glow.png") : null).toArray(Identifier[]::new);
        this.swims = kind.move == Kind.Move.SWIM;
        if (!kind.glowing.isEmpty()) this.addLayer(new GlowLayer(this));
    }

    /** O modelo que a variante usa. */
    public EntityModel<CreatureRenderState> modelFor(int variant) {
        return this.models.get(Math.min(Math.max(variant, 0), this.models.size() - 1));
    }

    /** Segunda passada do modelo com a textura de brilho, sem sombra da luz do mundo. */
    static final class GlowLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        GlowLayer(net.minecraft.client.renderer.entity.RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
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
        state.variant = Math.floorMod(entity.getVariant(), this.textures.length);
        // a cara de fôlego do yeti tapa a da variante por um tempo
        int skin = entity.getSkin() >= 0 ? Math.floorMod(entity.getSkin(), this.textures.length) : state.variant;
        state.texture = this.textures[skin];
        state.glow = this.glows[skin];
        state.flying = entity.isFlying();
        state.aquatic = this.swims;
        state.running = entity.isAggressive();
        state.attackProgress = entity.attackProgress(partialTick);
        state.actionRole = entity.action().role;
        state.actionSeconds = entity.actionSeconds(partialTick);
        // a fera que tem animação de morte toca ela no lugar da queda de lado do jogo
        state.deathSeconds = 0.0F;
        if (state.deathTime > 0.0F && entity.kind().deathTicks > 0 && this.modelFor(state.variant) instanceof JsonModel json && json.hasAnimation("death")) {
            state.deathSeconds = state.deathTime / 20.0F;
            state.deathTime = 0.0F;
        }
    }

    /** Troca o modelo pelo da variante antes de desenhar: o desenho do jogo e as camadas usam o modelo do renderizador. */
    @Override
    public void submit(CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        this.model = this.modelFor(state.variant);
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return state.texture != null ? state.texture : this.textures[0];
    }
}
