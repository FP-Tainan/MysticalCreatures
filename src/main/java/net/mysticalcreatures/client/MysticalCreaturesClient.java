package net.mysticalcreatures.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.mysticalcreatures.Kind;

public final class MysticalCreaturesClient implements ClientModInitializer {
    /** Por onde {@link GeneratedModels} registra as camadas de modelo e liga cada criatura ao seu modelo. */
    static final class Registrar {
        private final Set<ModelLayerLocation> layers = new HashSet<>();

        void layer(ModelLayerLocation location, Supplier<LayerDefinition> definition) {
            if (this.layers.add(location)) ModelLayerRegistry.registerModelLayer(location, definition::get);
        }

        void kind(String id, float shadow, ModelLayerLocation layer, Function<ModelPart, ? extends EntityModel<CreatureRenderState>> factory) {
            Kind kind = Kind.byId(id);
            EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> new CreatureRenderer(context, kind, List.of(factory.apply(context.bakeLayer(layer))), shadow));
        }

        /** Criatura com um modelo por variante, na ordem das variantes (como o kodama e os gobs no original). */
        void kind(String id, float shadow, String... models) {
            Kind kind = Kind.byId(id);
            if (models.length != kind.variants.size()) throw new IllegalArgumentException(id + ": um modelo por variante");
            for (String name : models) this.layer(JsonModels.location(name), () -> JsonModels.layer(name));
            EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> {
                List<EntityModel<CreatureRenderState>> baked = new ArrayList<>();
                for (String name : models) baked.add(new JsonModel(context.bakeLayer(JsonModels.location(name)), name));
                return new CreatureRenderer(context, kind, baked, shadow);
            });
        }
    }

    @Override
    public void onInitializeClient() {
        Registrar registrar = new Registrar();
        GeneratedModels.register(registrar);
        // a bolsa do fogo-fátuo não é uma criatura: tem desenho próprio
        registrar.layer(JsonModels.location(PurseRenderer.MODEL), () -> JsonModels.layer(PurseRenderer.MODEL));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, net.mysticalcreatures.Legendary.WISP_PURSE, PurseRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, net.mysticalcreatures.Luminous.BEAST_BALL, net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        // o bolso dos glitterons
        // um objeto por menu: o registro não aceita o mesmo valor duas vezes
        net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<net.mysticalcreatures.entity.PackMenu, PackScreen> glitteron = (menu, inventory, title) -> new PackScreen(menu, inventory, title);
        net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<net.mysticalcreatures.entity.PackMenu, PackScreen> chubby = (menu, inventory, title) -> new PackScreen(menu, inventory, title);
        net.minecraft.core.Registry.register(BuiltInClientRegistries.MENU_SCREEN, net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(net.mysticalcreatures.entity.PackMenu.GLITTERON), glitteron);
        net.minecraft.core.Registry.register(BuiltInClientRegistries.MENU_SCREEN, net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(net.mysticalcreatures.entity.PackMenu.CHUBBY), chubby);
        // o menu das montarias
        net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<net.mysticalcreatures.entity.MountMenu, MountScreen> mount = MountScreen::new;
        net.minecraft.core.Registry.register(BuiltInClientRegistries.MENU_SCREEN, net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(net.mysticalcreatures.entity.MountMenu.TYPE), mount);
    }
}
