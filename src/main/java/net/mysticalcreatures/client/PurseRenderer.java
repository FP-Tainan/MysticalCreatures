package net.mysticalcreatures.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.WispPurse;

/** A bolsa do fogo-fátuo: o modelo próprio, com a textura e o brilho do fogo-fátuo que a deixou; cai ou descansa no chão. */
public class PurseRenderer extends MobRenderer<WispPurse, CreatureRenderState, EntityModel<CreatureRenderState>> {
    static final String MODEL = "leg_wisp_purse";
    private final Identifier[] textures = new Identifier[WispPurse.VARIANTS.length];
    private final Identifier[] glows = new Identifier[WispPurse.VARIANTS.length];

    public PurseRenderer(EntityRendererProvider.Context context) {
        super(context, new JsonModel(context.bakeLayer(JsonModels.location(MODEL)), MODEL), 0.2F);
        for (int i = 0; i < WispPurse.VARIANTS.length; i++) {
            String name = WispPurse.VARIANTS[i];
            this.textures[i] = MysticalCreatures.id("textures/entity/" + name + ".png");
            this.glows[i] = Kind.byId(name).glowing.contains(name) ? MysticalCreatures.id("textures/entity/" + name + "_glow.png") : null;
        }
        this.addLayer(new CreatureRenderer.GlowLayer(this));
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new CreatureRenderState();
    }

    @Override
    public void extractRenderState(WispPurse entity, CreatureRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.variant = Math.floorMod(entity.getVariant(), this.textures.length);
        state.texture = this.textures[state.variant];
        state.glow = this.glows[state.variant];
        state.actionRole = entity.onGround() ? "ground" : "fall";
        state.actionSeconds = entity.animationSeconds(partialTick);
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return state.texture != null ? state.texture : this.textures[0];
    }
}
