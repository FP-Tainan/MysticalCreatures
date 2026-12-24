package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.ice.IceEntities;
import net.mysticalcreatures.entity.ice.IceMenu;

/** O desenho das criaturas do Ice and Fire, a tela do inventário delas e as teclas de quem monta. */
public final class IceRenderers {
    private IceRenderers() {}

    public static void register(MysticalCreaturesClient.Registrar r) {
        for (String name : new String[] {"hippogryph", "amphithere", "hippocampus"}) r.layer(JsonModels.location("ice_" + name), () -> JsonModels.layer("ice_" + name));
        r.kind("hippogryph", 0.8F, JsonModels.location("ice_hippogryph"), HippogryphModel::new);
        r.kind("amphithere", 1.6F, JsonModels.location("ice_amphithere"), AmphithereModel::new);
        r.kind("hippocampus", 0.8F, JsonModels.location("ice_hippocampus"), HippocampusModel::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.HIPPOGRYPH_EGG, ThrownItemRenderer::new);
        MenuScreens.ScreenConstructor<IceMenu, IceScreen> screen = IceScreen::new;
        Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(IceMenu.TYPE), screen);
        IceKeys.register();
    }

    static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/ice/" + name + ".png");
    }

    public static void layers(CreatureRenderer renderer, Kind.Ice species) {
        switch (species) {
            case HIPPOGRYPH -> renderer.addMowzLayer(new IceLayer(renderer, "hippogryph_gear"));
            case HIPPOCAMPUS -> renderer.addMowzLayer(new IceLayer(renderer, "hippocampus_gear"));
            default -> { }
        }
    }

    /** O que a criatura conta ao desenho; de olhos fechados, a textura é outra. */
    public static void extract(IceCreature entity, CreatureRenderState state, float partialTick) {
        entity.look(state.ice, partialTick);
        if (state.ice.blink) state.mowz.texture = entity.kind().variants.get(Math.floorMod(entity.getVariant(), entity.kind().variants.size())) + "_blink";
    }

    public static void scale(Kind.Ice species, CreatureRenderState state, PoseStack poseStack) {
        float size = switch (species) {
            case HIPPOGRYPH -> 1.2F;
            case AMPHITHERE -> 2.0F;
            default -> 1.0F;
        } * state.ice.size;
        if (size != 1.0F) poseStack.scale(size, size, size);
    }
}
