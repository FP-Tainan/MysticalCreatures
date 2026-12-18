package net.mysticalcreatures.client;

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
        void layer(ModelLayerLocation location, Supplier<LayerDefinition> definition) {
            ModelLayerRegistry.registerModelLayer(location, definition::get);
        }

        void kind(String id, float shadow, ModelLayerLocation layer, Function<ModelPart, ? extends EntityModel<CreatureRenderState>> factory) {
            Kind kind = Kind.byId(id);
            EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> new CreatureRenderer(context, kind, factory.apply(context.bakeLayer(layer)), shadow));
        }
    }

    @Override
    public void onInitializeClient() {
        GeneratedModels.register(new Registrar());
    }
}
