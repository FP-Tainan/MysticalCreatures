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
    public static final class Registrar {
        private final Set<ModelLayerLocation> layers = new HashSet<>();

        public void layer(ModelLayerLocation location, Supplier<LayerDefinition> definition) {
            if (this.layers.add(location)) ModelLayerRegistry.registerModelLayer(location, definition::get);
        }

        public void kind(String id, float shadow, ModelLayerLocation layer, Function<ModelPart, ? extends EntityModel<CreatureRenderState>> factory) {
            Kind kind = Kind.byId(id);
            EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> new CreatureRenderer(context, kind, List.of(factory.apply(context.bakeLayer(layer))), shadow));
        }

        /** Criatura que troca de modelo pelo estado (o lobisomem): todos vão ao desenho, que escolhe. */
        public void kind(String id, float shadow, List<ModelLayerLocation> layers, List<Function<ModelPart, ? extends EntityModel<CreatureRenderState>>> factories) {
            Kind kind = Kind.byId(id);
            EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> {
                List<EntityModel<CreatureRenderState>> baked = new ArrayList<>();
                for (int i = 0; i < layers.size(); i++) baked.add(factories.get(i).apply(context.bakeLayer(layers.get(i))));
                return new CreatureRenderer(context, kind, baked, shadow);
            });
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

    private static void fang(String id, float shadow, String... models) {
        Kind kind = Kind.byId(id);
        if (models.length != kind.variants.size()) throw new IllegalArgumentException(id + ": um modelo por variante");
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> {
            List<EntityModel<CreatureRenderState>> baked = new ArrayList<>();
            for (String name : models) baked.add(new net.mysticalcreatures.client.fangs.FangModel(name));
            return new CreatureRenderer(context, kind, baked, shadow);
        });
    }

    /** As criaturas do Fangs n' Claws (fatia 16), com as sombras dos originais, o que elas lançam e as duas armaduras de penas. */
    private static void fangs() {
        fang("hobgoblin", 0.0F, "fng_ogre", "fng_ogre_siamese");
        fang("cave_cyclops", 0.0F, "fng_cave_ogre", "fng_cave_ogre_siamese");
        fang("hell_hobgoblin", 0.0F, "fng_hell_ogre");
        fang("dirt_golem", 0.0F, "fng_golem");
        fang("ice_golem", 0.0F, "fng_ice_golem");
        fang("fang_goblin", 0.3F, "fng_goblin");
        fang("dart_goblin", 0.3F, "fng_dart_goblin");
        fang("fang_imp", 0.25F, "fng_imp");
        fang("owlbear", 0.8F, "fng_owlbear", "fng_baby_owlbear");
        fang("shrike", 0.8F, "fng_owlbear", "fng_baby_owlbear");
        fang("evil_bat", 0.2F, "fng_evil_bat");
        fang("fire_ghost", 0.6F, "fng_fire_ghost");
        fang("mimic", 0.5F, "fng_mimic");
        fang("carnivorous_plant", 0.4F, "fng_carnivorous_plant", "fng_carnivorous_plant_sprout");
        fang("purple_worm", 1.6F, "purple_worm");
        net.mysticalcreatures.client.fangs.FangRenderers.register();
        String[] pieces = {"head", "chest", "legs", "feet"};
        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        for (int i = 0; i < pieces.length; i++) {
            ModelArmorRenderer.registerGeo("armor_owl_" + pieces[i], "owl_armor", slots[i], net.mysticalcreatures.item.FangItems.OWL_ARMOR[i]);
            ModelArmorRenderer.registerGeo("armor_owl_" + pieces[i], "shrike_armor", slots[i], net.mysticalcreatures.item.FangItems.SHRIKE_ARMOR[i]);
        }
    }

    @Override
    public void onInitializeClient() {
        Registrar registrar = new Registrar();
        GeneratedModels.register(registrar);
        // o estandarte dos homens-lagarto: de pé no bloco e inclinado nas costas do porta-estandarte
        ModelLayerRegistry.registerModelLayer(LizardBannerModel.STAND, LizardBannerModel::stand);
        ModelLayerRegistry.registerModelLayer(LizardBannerModel.BACK, LizardBannerModel::back);
        net.minecraft.core.Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(net.mysticalcreatures.block.ModBlocks.LIZARD_BANNER_ENTITY),
                (net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<net.mysticalcreatures.block.LizardBannerBlockEntity, LizardBannerRenderer.State>) LizardBannerRenderer::new);
        // os capacetes de modelo próprio do Luminous Beasts: a abóbora (cubo 10³) e o capuz do executor (dois cubos)
        ModelArmorRenderer.register("pumpkin_helmet", "pumpkin_helmet", head -> head.addOrReplaceChild("pumpkin",
                net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -10.0F, -5.0F, 10.0F, 10.0F, 10.0F,
                        new net.minecraft.client.model.geom.builders.CubeDeformation(0.5F)), net.minecraft.client.model.geom.PartPose.ZERO),
                net.mysticalcreatures.item.LuminousItems.PUMPKIN_HELMET);
        ModelArmorRenderer.register("executioner_cowl", "executioner_cowl", head -> head.addOrReplaceChild("cowl",
                net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F)
                        .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 11.0F, 8.0F, new net.minecraft.client.model.geom.builders.CubeDeformation(0.5F)),
                net.minecraft.client.model.geom.PartPose.ZERO), net.mysticalcreatures.item.LuminousItems.EXECUTIONER_COWL);
        // as armaduras GeckoLib dos goblins: as tangas (o mesmo modelo nas três cores) e as orelhas falsas
        ModelArmorRenderer.registerGeo("armor_loincloth", "purple_loincloth", net.minecraft.world.entity.EquipmentSlot.CHEST, net.mysticalcreatures.item.GoblinItems.PURPLE_LOINCLOTH);
        ModelArmorRenderer.registerGeo("armor_loincloth", "blue_loincloth", net.minecraft.world.entity.EquipmentSlot.CHEST, net.mysticalcreatures.item.GoblinItems.BLUE_LOINCLOTH);
        ModelArmorRenderer.registerGeo("armor_loincloth", "red_loincloth", net.minecraft.world.entity.EquipmentSlot.CHEST, net.mysticalcreatures.item.GoblinItems.RED_LOINCLOTH);
        ModelArmorRenderer.registerGeo("armor_fake_ears", "fake_goblin_ears", net.minecraft.world.entity.EquipmentSlot.HEAD, net.mysticalcreatures.item.GoblinItems.FAKE_GOBLIN_EARS);
        // a cabeça de lagarto do tral: o modelo Java convertido, no lugar da cabeça
        ModelArmorRenderer.registerGeo("armor_lizard_head", "lizard_head", net.minecraft.world.entity.EquipmentSlot.HEAD, net.mysticalcreatures.item.LizardItems.LIZARD_HEAD);
        ModelArmorRenderer.registerGeo("armor_mushroom_hat", "mushroom_hat", net.minecraft.world.entity.EquipmentSlot.HEAD, net.mysticalcreatures.item.TavernItems.MUSHROOM_HAT);
        // o chapéu de palha do Legendary: a copa, a aba e as quatro palhas soltas, como o modelo Java do original
        ModelArmorRenderer.register("straw_hat", "straw_hat", head -> {
            net.minecraft.client.model.geom.builders.PartDefinition hat = head.addOrReplaceChild("hat", net.minecraft.client.model.geom.builders.CubeListBuilder.create()
                    .texOffs(0, 1).addBox(-4.5F, -8.6F, -4.5F, 9.0F, 4.0F, 9.0F)
                    .texOffs(-10, 34).addBox(-5.5F, -4.6F, -5.5F, 12.0F, 0.0F, 12.0F), net.minecraft.client.model.geom.PartPose.offset(0.0F, 0.4F, 0.0F));
            hat.addOrReplaceChild("hat_r1", net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(-14, 18).addBox(-7.7956F, -1.5529F, -8.0F, 2.0F, 0.0F, 14.0F),
                    net.minecraft.client.model.geom.PartPose.offsetAndRotation(0.5F, -4.6F, 0.5F, 1.5708F, -1.309F, -1.5708F));
            hat.addOrReplaceChild("hat_r2", net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(-14, 18).addBox(-7.7956F, -1.5529F, -8.0F, 2.0F, 0.0F, 14.0F),
                    net.minecraft.client.model.geom.PartPose.offsetAndRotation(-0.5F, -4.6F, 0.5F, -3.1416F, 0.0F, -2.8798F));
            hat.addOrReplaceChild("hat_r3", net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(-13, 19).addBox(-7.7956F, -1.5529F, -8.0F, 2.0F, 0.0F, 13.0F),
                    net.minecraft.client.model.geom.PartPose.offsetAndRotation(0.5F, -4.6F, -0.5F, -1.5708F, 1.309F, -1.5708F));
            hat.addOrReplaceChild("hat_r4", net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(-14, 18).addBox(-2.0F, 0.0F, -8.0F, 2.0F, 0.0F, 14.0F),
                    net.minecraft.client.model.geom.PartPose.offsetAndRotation(-5.5F, -4.6F, 0.5F, 0.0F, 0.0F, -0.2618F));
        }, net.mysticalcreatures.item.LegendaryItems.STRAW_HAT);
        // os corvos que o espantalho do Legendary solta ao nascer e ao morrer
        net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(net.mysticalcreatures.Legendary.CROWS, CrowParticle.Provider::new);
        // a bolsa do fogo-fátuo não é uma criatura: tem desenho próprio
        // o bloco que os golens arremessam e o ovo que choca, do Mo'Creatures
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, net.mysticalcreatures.entity.moc.MocEntities.ROCK, net.mysticalcreatures.client.moc.RockRenderer::new);
        registrar.layer(net.mysticalcreatures.client.moc.EggRenderer.LAYER, net.mysticalcreatures.client.moc.EggRenderer::layer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, net.mysticalcreatures.entity.moc.MocEntities.EGG, net.mysticalcreatures.client.moc.EggRenderer::new);
        registrar.layer(JsonModels.location(PurseRenderer.MODEL), () -> JsonModels.layer(PurseRenderer.MODEL));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, net.mysticalcreatures.Legendary.WISP_PURSE, PurseRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, net.mysticalcreatures.Luminous.BEAST_BALL, net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, net.mysticalcreatures.entity.Lizards.LIZARD_BOLT, LizardBoltRenderer::new);
        // o bolso dos glitterons
        // um objeto por menu: o registro não aceita o mesmo valor duas vezes
        net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<net.mysticalcreatures.entity.PackMenu, PackScreen> glitteron = (menu, inventory, title) -> new PackScreen(menu, inventory, title);
        net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<net.mysticalcreatures.entity.PackMenu, PackScreen> chubby = (menu, inventory, title) -> new PackScreen(menu, inventory, title);
        net.minecraft.core.Registry.register(BuiltInClientRegistries.MENU_SCREEN, net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(net.mysticalcreatures.entity.PackMenu.GLITTERON), glitteron);
        net.minecraft.core.Registry.register(BuiltInClientRegistries.MENU_SCREEN, net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(net.mysticalcreatures.entity.PackMenu.CHUBBY), chubby);
        // os anões (fatia 14): o martelo no ar, as duas armaduras deles (as quatro peças do mesmo modelo) e a tela do golem
        registrar.layer(JsonModels.location(DwarfHammerRenderer.MODEL), () -> JsonModels.layer(DwarfHammerRenderer.MODEL));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, net.mysticalcreatures.entity.Dwarfs.HAMMER, DwarfHammerRenderer::new);
        String[] pieces = {"head", "chest", "legs", "feet"};
        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        for (int i = 0; i < pieces.length; i++) {
            ModelArmorRenderer.registerGeo("armor_dwarf_" + pieces[i], "dwarf_armor", slots[i], net.mysticalcreatures.item.DwarfItems.ARMOR.get(i));
            ModelArmorRenderer.registerGeo("armor_dwarf_" + pieces[i], "rusty_dwarf_armor", slots[i], net.mysticalcreatures.item.DwarfItems.RUSTY_ARMOR.get(i));
        }
        net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<net.mysticalcreatures.entity.GolemMenu, GolemScreen> golem = GolemScreen::new;
        net.minecraft.core.Registry.register(BuiltInClientRegistries.MENU_SCREEN, net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(net.mysticalcreatures.entity.GolemMenu.TYPE), golem);
        fangs();
        net.mysticalcreatures.client.prim.PrimRenderers.register(registrar);
        net.mysticalcreatures.client.mowz.MowzRenderers.register(registrar);
        net.mysticalcreatures.client.ice.IceRenderers.register(registrar);
        // o menu das montarias
        net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<net.mysticalcreatures.entity.MountMenu, MountScreen> mount = MountScreen::new;
        net.minecraft.core.Registry.register(BuiltInClientRegistries.MENU_SCREEN, net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(net.mysticalcreatures.entity.MountMenu.TYPE), mount);
    }
}
