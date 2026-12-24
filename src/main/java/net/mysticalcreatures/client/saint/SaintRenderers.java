package net.mysticalcreatures.client.saint;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.saint.Breed;
import net.mysticalcreatures.entity.saint.SaintDragon;
import net.mysticalcreatures.entity.saint.SaintEntities;
import net.mysticalcreatures.entity.saint.SaintSpike;

/** O desenho dos dragões do Saint's Dragons e do que eles atiram e fazem brotar. */
public final class SaintRenderers {
    private static final Map<String, Boolean> PRESENT = new HashMap<>();

    private SaintRenderers() {}

    public static void register() {
        for (Breed breed : Breed.values()) {
            Kind kind = Kind.byId(breed.id);
            EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context ->
                    new CreatureRenderer(context, kind, List.of(new SaintModel("saint_" + breed.id), new SaintModel("saint_baby_" + breed.id)), (float) kind.width * 0.45F));
        }
        small("ivy", 0.5F, "ivy");
        small("moop", 0.25F, "saint_moop");
        small("mossback", 0.3F, "saint_mossback", "saint_baby_mossback");
        shot(SaintEntities.MAGMA, "saint_magma", 1.0F, true);
        shot(SaintEntities.FIREBALL, "saint_fireball", 1.0F, true);
        shot(SaintEntities.VENOM, "saint_venom_orb", 1.4F, true);
        shot(SaintEntities.ROCK, "saint_amethyst_pillar", 0.55F, false);
        spike(SaintEntities.MAGMA_PILLAR, "saint_magma_pillar", true);
        spike(SaintEntities.AMETHYST_PILLAR, "saint_amethyst_pillar", false);
        spike(SaintEntities.VENOM_SPINE, "saint_venom_spine", false);
    }

    private static void small(String id, float shadow, String... models) {
        Kind kind = Kind.byId(id);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> {
            List<EntityModel<CreatureRenderState>> baked = new ArrayList<>();
            for (String model : models) baked.add(new SaintModel(model));
            return new CreatureRenderer(context, kind, baked, shadow);
        });
    }

    private static <T extends Entity> void shot(EntityType<T> type, String model, float size, boolean bright) {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, type, context -> new ShotRenderer<>(context, model, size, bright));
    }

    private static void spike(EntityType<SaintSpike> type, String model, boolean bright) {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, type, context -> new SpikeRenderer(context, model, bright));
    }

    static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/saint/" + name + ".png");
    }

    /** Nem toda cor tem a camada de brilho; a que não tem não desenha nada. */
    private static boolean present(String name) {
        return PRESENT.computeIfAbsent(name, key -> Minecraft.getInstance().getResourceManager().getResource(texture(key)).isPresent());
    }

    /** O filhote tem textura e medida próprias; a fêmea, a pele dela. */
    public static void extract(SaintDragon dragon, CreatureRenderState state) {
        state.mowz.texture = "saint/" + skin(dragon) + (dragon.isFemale() ? "_female" : "");
        state.ageScale = 1.0F;
    }

    private static String skin(SaintDragon dragon) {
        String id = dragon.breed().id;
        List<String> variants = dragon.kind().variants;
        return dragon.isBaby() ? id + "/baby_" + id : variants.get(Math.floorMod(dragon.getVariant(), variants.size())).substring("saint/".length());
    }

    /** No ar ele embica e se inclina na curva com o corpo todo. */
    public static void scale(CreatureRenderState state, PoseStack poseStack) {
        if (state.ice.pitch != 0.0F) poseStack.rotateDegrees(Axis.XP, state.ice.pitch);
        if (state.ice.roll != 0.0F) poseStack.rotateDegrees(Axis.ZP, state.ice.roll);
    }

    /** O brilho dos olhos e das escamas, o corpo carregado, a sela e o baú; e o monte de terra de quem cava. */
    public static final class Layer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        private final Model<Unit> mound = new Model.Simple(JsonModels.bake("saint_burrow_mound"), RenderTypes::entityCutout);

        public Layer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.ice.saint.mound) collector.submitModel(this.mound, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(texture("burrow_mound")), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            if (state.isInvisible || state.ice.baby) return;
            String id = state.ice.saint.breed.id, skin = state.mowz.texture.substring("saint/".length()), male = skin.endsWith("_female") ? skin.substring(0, skin.length() - "_female".length()) : skin;
            if (!state.ice.saint.closed) this.shine(skin, male, "_emissive", 2, poseStack, collector, light, state);
            if (state.ice.saint.glowing) this.shine(skin, male, "_glow", 3, poseStack, collector, light, state);
            if (state.ice.saddled) this.wear(id + "/saddle", 4, poseStack, collector, light, state);
            if (state.ice.chested) this.wear(id + "/chest", 5, poseStack, collector, light, state);
        }

        private void shine(String skin, String male, String end, int order, PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
            String name = present(skin + end) ? skin + end : male + end;
            if (present(name)) collector.order(order).submitModel(this.getParentModel(), state, poseStack, RenderTypes.eyes(texture(name)), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }

        private void wear(String name, int order, PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state) {
            collector.order(order).submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityCutout(texture(name)), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }

    /** A espada na mão da Ivy, só enquanto ela luta. */
    public static final class SwordLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        public SwordLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (!state.ice.saint.armed || state.heldItem.isEmpty() || !(this.getParentModel() instanceof SaintModel model)) return;
            poseStack.pushPose();
            model.toHand(poseStack);
            // de volta ao espaço do GeckoLib, e deitada na palma como lá
            poseStack.rotateDegrees(Axis.ZP, 180.0F);
            poseStack.rotateDegrees(Axis.XP, -90.0F);
            state.heldItem.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** O projétil, que gira enquanto voa. */
    private static final class ShotRenderer<T extends Entity> extends EntityRenderer<T, EntityRenderState> {
        private final Model<Unit> model;
        private final Identifier texture;
        private final float size;
        private final boolean bright;

        ShotRenderer(EntityRendererProvider.Context context, String name, float size, boolean bright) {
            super(context);
            this.model = new Model.Simple(JsonModels.bake(name), RenderTypes::entityCutout);
            this.texture = texture("effect/" + name.substring("saint_".length()));
            this.size = size;
            this.bright = bright;
        }

        @Override
        public EntityRenderState createRenderState() {
            return new EntityRenderState();
        }

        @Override
        public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0F, state.boundingBoxHeight / 2.0F, 0.0F);
            poseStack.rotateDegrees(Axis.YP, state.ageInTicks * 14.0F);
            poseStack.rotateDegrees(Axis.XP, state.ageInTicks * 9.0F);
            poseStack.scale(-this.size, -this.size, this.size);
            // o miolo do modelo fica meio bloco acima do chão dele
            poseStack.translate(0.0F, -1.501F + 0.5F, 0.0F);
            collector.submitModel(this.model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(this.texture), this.bright ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    /** O pilar e o espinho: sobem do chão, ficam e se recolhem. */
    private static final class SpikeRenderer extends EntityRenderer<SaintSpike, SpikeRenderer.State> {
        static final class State extends EntityRenderState {
            float grown, yaw;
        }

        private final Model<Unit> model;
        private final Identifier texture;
        private final boolean bright;

        SpikeRenderer(EntityRendererProvider.Context context, String name, boolean bright) {
            super(context);
            this.model = new Model.Simple(JsonModels.bake(name), RenderTypes::entityCutout);
            this.texture = texture("effect/" + name.substring("saint_".length()));
            this.bright = bright;
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(SaintSpike spike, State state, float partialTick) {
            super.extractRenderState(spike, state, partialTick);
            float age = spike.age() + partialTick;
            state.grown = Math.clamp(Math.min(age / SaintSpike.BITE, (SaintSpike.LIFE - age) / SaintSpike.SINK), 0.0F, 1.0F);
            state.yaw = spike.getYRot(partialTick);
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.grown <= 0.0F) return;
            poseStack.pushPose();
            poseStack.translate(0.0F, (state.grown - 1.0F) * (state.boundingBoxHeight + 0.6F), 0.0F);
            poseStack.rotateDegrees(Axis.YP, state.yaw);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            collector.submitModel(this.model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(this.texture), this.bright ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }
}
