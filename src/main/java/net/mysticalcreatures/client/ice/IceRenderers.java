package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.LightLayer;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.client.alex.AlexRenderers;
import net.mysticalcreatures.client.brood.BroodLayer;
import net.mysticalcreatures.client.brood.BroodRenderers;
import net.mysticalcreatures.client.rift.RiftRenderers;
import net.mysticalcreatures.client.saint.SaintRenderers;
import net.mysticalcreatures.entity.ice.Cockatrice;
import net.mysticalcreatures.entity.ice.Cyclops;
import net.mysticalcreatures.entity.ice.DeathWorm;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.DragonLook;
import net.mysticalcreatures.entity.ice.Dread;
import net.mysticalcreatures.entity.ice.Element;
import net.mysticalcreatures.entity.ice.Ghost;
import net.mysticalcreatures.entity.ice.Gorgon;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.ice.IceEntities;
import net.mysticalcreatures.entity.ice.IceMenu;
import net.mysticalcreatures.entity.ice.Myrmex;
import net.mysticalcreatures.entity.ice.Pixie;
import net.mysticalcreatures.entity.ice.Siren;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.client.sea.SeaRenderers;
import net.mysticalcreatures.client.small.SmallLayer;
import net.mysticalcreatures.client.small.SmallRenderers;
import net.mysticalcreatures.entity.saint.SaintDragon;
import net.mysticalcreatures.entity.sea.SeaCreature;
import net.mysticalcreatures.entity.small.SmallCreature;

/** O desenho das criaturas do Ice and Fire, a tela do inventário delas e as teclas de quem monta. */
public final class IceRenderers {
    private IceRenderers() {}

    public static void register(MysticalCreaturesClient.Registrar r) {
        for (String name : new String[] {"hippogryph", "amphithere", "hippocampus"}) r.layer(JsonModels.location("ice_" + name), () -> JsonModels.layer("ice_" + name));
        r.kind("hippogryph", 0.8F, JsonModels.location("ice_hippogryph"), HippogryphModel::new);
        r.kind("amphithere", 1.6F, JsonModels.location("ice_amphithere"), AmphithereModel::new);
        r.kind("hippocampus", 0.8F, JsonModels.location("ice_hippocampus"), HippocampusModel::new);
        for (Element element : Element.values()) {
            String name = element.id + "_dragon";
            r.layer(JsonModels.location(name), () -> JsonModels.layer(name));
            r.kind(name, 1.0F, JsonModels.location(name), root -> new DragonModel(root, name));
        }
        DragonRenderers.register();
        BeastRenderers.register(r);
        DreadRenderers.register(r);
        MyrmexRenderers.register(r);
        SaintRenderers.register();
        SeaRenderers.register();
        AlexRenderers.register(r);
        SmallRenderers.register(r);
        BroodRenderers.register();
        RiftRenderers.register();
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.HIPPOGRYPH_EGG, ThrownItemRenderer::new);
        MenuScreens.ScreenConstructor<IceMenu, IceScreen> screen = IceScreen::new;
        Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(IceMenu.TYPE), screen);
        IceKeys.register();
    }

    static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/ice/" + name + ".png");
    }

    static Identifier dragon(String name) {
        return texture("dragon/" + name);
    }

    public static void layers(CreatureRenderer renderer, EntityRendererProvider.Context context, Kind.Ice species) {
        switch (species) {
            case HIPPOGRYPH -> renderer.addMowzLayer(new IceLayer(renderer, "hippogryph_gear"));
            case HIPPOCAMPUS -> renderer.addMowzLayer(new IceLayer(renderer, "hippocampus_gear"));
            case FIRE_DRAGON, ICE_DRAGON, LIGHTNING_DRAGON -> renderer.addMowzLayer(new DragonLayer(renderer, context, Element.of(species)));
            case HYDRA -> renderer.addMowzLayer(new HydraHeads(renderer, context));
            case TROLL, GHOST, PIXIE, GORGON, SEA_SERPENT -> renderer.addMowzLayer(new BeastLayer(renderer, species));
            case DREAD_THRALL, DREAD_GHOUL, DREAD_BEAST, DREAD_SCUTTLER, DREAD_KNIGHT, DREAD_LICH, DREAD_QUEEN -> renderer.addMowzLayer(new DreadRenderers.Layer(renderer, context, species));
            case MYRMEX_WORKER -> renderer.addMowzLayer(new MyrmexRenderers.MouthLayer(renderer));
            case ATROXIIA, CINDERVANE, IGNIVORUS, NULLJAW, RAEVYX, STEGONAUT, VARASUCHUS, VOLITANS -> renderer.addMowzLayer(new SaintRenderers.Layer(renderer));
            case IVY -> renderer.addMowzLayer(new SaintRenderers.SwordLayer(renderer));
            default -> {
                if (species.isSea()) renderer.addMowzLayer(new SeaRenderers.Glow(renderer));
                if (species.isAlex()) AlexRenderers.layers(renderer, context, species);
                if (species.isSmall()) renderer.addMowzLayer(new SmallLayer(renderer, species));
                if (species.isBrood() && !species.isPhoenix()) renderer.addMowzLayer(new BroodLayer(renderer, species));
                if (species.isRift()) RiftRenderers.layers(renderer, context, species);
            }
        }
    }

    /** O que a criatura conta ao desenho; de olhos fechados, a textura é outra. */
    public static void extract(IceCreature entity, CreatureRenderState state, ItemModelResolver items, float partialTick) {
        entity.look(state.ice, partialTick);
        if (entity instanceof Dragon dragon) {
            Element element = dragon.element();
            DragonLook look = state.ice.dragon;
            boolean closed = state.ice.blink || look.asleep || look.corpse;
            state.mowz.texture = "ice/dragon/" + (look.skeletal ? element.id + "_skeleton_" + look.stage : element.colors.get(Math.floorMod(entity.getVariant(), 4)) + "_" + look.stage + (closed ? "_sleeping" : ""));
            // o tamanho do filhote já está na conta do corpo
            state.ageScale = 1.0F;
            items.updateForLiving(state.boneItems.computeIfAbsent(DragonLayer.BANNER, key -> new ItemStackRenderState()), dragon.banner(), ItemDisplayContext.NONE, dragon);
        } else if (entity instanceof Cockatrice cockatrice) {
            state.mowz.texture = "ice/cockatrice_" + (cockatrice.isHen() ? 1 : 0) + (state.ice.baby ? "_chick" : "");
            // o filhote tem modelo e medida próprios
            state.ageScale = 1.0F;
        } else if (entity instanceof Gorgon) {
            state.mowz.texture = entity.isDeadOrDying() ? "ice/gorgon_dead" : entity.anim() == MowzAnim.GORGON_SCARE ? "ice/gorgon_active" : "ice/gorgon";
        } else if (entity instanceof Siren siren) {
            state.mowz.texture = "ice/siren_" + Math.floorMod(siren.getVariant(), 3) + (siren.isAggressive() ? "_aggressive" : "");
        } else if (entity instanceof Cyclops cyclops && cyclops.isBlind()) {
            state.mowz.texture = "ice/cyclops_" + Math.floorMod(entity.getVariant(), 4) + "_injured";
        } else if (state.ice.blink && !entity.kind().ice.isAlex() && !entity.kind().ice.isSmall() && !entity.kind().ice.isBrood() && !entity.kind().ice.isRift()) state.mowz.texture = entity.kind().variants.get(Math.floorMod(entity.getVariant(), entity.kind().variants.size())) + "_blink";
        if (entity instanceof SaintDragon dragon) SaintRenderers.extract(dragon, state);
        if (entity instanceof SeaCreature creature) SeaRenderers.extract(creature, state);
        if (entity.kind().ice.isAlex()) AlexRenderers.extract(entity, state, items);
        if (entity instanceof SmallCreature creature) {
            if (creature.kind().ice.isBrood()) BroodRenderers.extract(creature, state);
            else if (creature.kind().ice.isRift()) RiftRenderers.extract(creature, state);
            else SmallRenderers.extract(creature, state, items, partialTick);
        }
        if (entity instanceof net.mysticalcreatures.entity.saint.Mossback && state.ice.baby) {
            state.mowz.texture = "saint/baby_mossback";
            state.ageScale = 1.0F;
        }
        if (entity instanceof Dread dread) DreadRenderers.extract(dread, state, items);
        if (entity instanceof Myrmex myrmex) MyrmexRenderers.extract(myrmex, state, items);
        if (entity instanceof Pixie pixie) items.updateForLiving(state.boneItems.computeIfAbsent(BeastLayer.HELD, key -> new ItemStackRenderState()), pixie.getMainHandItem(), ItemDisplayContext.FIXED, pixie);
        // enterrado na areia, o verme fica com a luz de cima
        if (entity instanceof DeathWorm worm && worm.isBuried()) state.lightCoords = LightCoordsUtil.pack(worm.light(LightLayer.BLOCK), worm.light(LightLayer.SKY));
        // o fantasma se vê no escuro como de dia
        if (entity instanceof Ghost) state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
    }

    /** Qual dos modelos da espécie é o de agora: o segundo é o do filhote; nos myrmex, o segundo é a larva e o terceiro a pupa; as que mudam de forma dizem qual. */
    public static int model(CreatureRenderState state) {
        if (state.ice.form != 0) return state.ice.form;
        if (state.ice.stage != Myrmex.Stage.ADULT.ordinal()) return state.ice.stage + 1;
        return state.ice.baby ? 1 : 0;
    }

    /** O que sai do olho ou da boca até a presa. */
    public static void ray(Kind.Ice species, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (species == Kind.Ice.LIGHTNING_DRAGON) bolt(state, poseStack, collector);
        else if (species == Kind.Ice.RAEVYX && state.ice.saint.beamFrom != null && state.ice.saint.beamTo != null) DragonBolt.submit(state.ice.saint.beamFrom, state.ice.saint.beamTo, state.ageInTicks, 7L, 0.12F, poseStack, collector);
        else if (species == Kind.Ice.COCKATRICE) BeastRenderers.beam(state, poseStack, collector);
        else if (species.isAlex()) AlexRenderers.after(species, state, poseStack, collector, camera);
    }

    /** O raio que o dragão sopra, da boca até onde acerta. */
    private static void bolt(CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        DragonLook dragon = state.ice.dragon;
        if (dragon.bolt) DragonBolt.submit(dragon.boltFrom, dragon.boltTo, state.ageInTicks, state.variant + 1L, 0.05F * (0.5F + 0.6F * Math.min(state.ice.size * 1.05F, 7.0F)), poseStack, collector);
    }

    public static void scale(Kind.Ice species, CreatureRenderState state, PoseStack poseStack) {
        if (species.isSaint()) SaintRenderers.scale(state, poseStack);
        if (species.isSea()) SeaRenderers.scale(state, poseStack);
        if (species.isSmall()) SmallRenderers.scale(species, state, poseStack);
        if (species.isRift()) RiftRenderers.scale(state, poseStack);
        // o dragão embica com o corpo todo
        if (state.ice.pitch != 0.0F && species.isDragon()) poseStack.rotateDegrees(Axis.XP, state.ice.pitch);
        float size = switch (species) {
            case HIPPOGRYPH -> 1.2F;
            case AMPHITHERE -> 2.0F;
            case PIXIE -> 0.55F;
            case GORGON -> 0.85F;
            case STYMPHALIAN_BIRD -> 0.75F;
            case CYCLOPS -> 2.25F;
            case HYDRA -> 1.75F;
            case COCKATRICE -> state.ice.baby ? 0.5F : 1.0F;
            case DREAD_THRALL, DREAD_KNIGHT, DREAD_LICH, DREAD_GHOUL -> 0.95F;
            case DREAD_QUEEN -> 1.15F;
            case MYRMEX_WORKER, MYRMEX_SOLDIER, MYRMEX_SENTINEL, MYRMEX_ROYAL, MYRMEX_QUEEN, MYRMEX_SWARMER -> MyrmexRenderers.size(species, state.ice.stage);
            default -> species.isAlex() ? AlexRenderers.size(species) * (state.ice.baby ? AlexRenderers.young(species) : 1.0F) : 1.0F;
        } * BroodRenderers.scale(species, state) * state.ice.size;
        if (size != 1.0F) poseStack.scale(size, size, size);
        if (species == Kind.Ice.SIREN) poseStack.translate(0.0F, 0.0F, -0.5F);
        // o Cosmaw flutua meio bloco acima do modelo
        if (species == Kind.Ice.COSMAW) poseStack.translate(0.0F, -0.5F, 0.0F);
        if (species == Kind.Ice.PIXIE && state.sitting) poseStack.translate(0.0F, 0.5F, 0.0F);
    }
}
