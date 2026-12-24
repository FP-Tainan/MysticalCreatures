package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.entity.ice.IceEntities;
import net.mysticalcreatures.entity.ice.Myrmex;
import net.mysticalcreatures.entity.ice.MyrmexEgg;
import net.mysticalcreatures.entity.ice.MyrmexSentinel;

/** O desenho dos myrmex: a larva e a pupa são as mesmas para toda casta, e só o tamanho muda. */
final class MyrmexRenderers {
    private static final String MOUTH = "myrmex_mouth";

    private MyrmexRenderers() {}

    static void register(MysticalCreaturesClient.Registrar r) {
        for (String name : new String[] {"larva", "pupa", "worker", "soldier", "sentinel", "royal", "queen"}) r.layer(JsonModels.location("ice_myrmex_" + name), () -> JsonModels.layer("ice_myrmex_" + name));
        caste(r, "worker", 0.3F, "worker", MyrmexWorkerModel::new);
        caste(r, "soldier", 0.5F, "soldier", MyrmexSoldierModel::new);
        caste(r, "sentinel", 0.75F, "sentinel", MyrmexSentinelModel::new);
        caste(r, "royal", 0.95F, "royal", MyrmexRoyalModel::new);
        caste(r, "queen", 1.75F, "queen", MyrmexQueenModel::new);
        caste(r, "swarmer", 0.25F, "royal", MyrmexRoyalModel::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.MYRMEX_EGG, EggRenderer::new);
    }

    private static void caste(MysticalCreaturesClient.Registrar r, String caste, float shadow, String model, Function<ModelPart, EntityModel<CreatureRenderState>> grown) {
        r.kind("myrmex_" + caste, shadow, List.of(JsonModels.location("ice_myrmex_" + model), JsonModels.location("ice_myrmex_larva"), JsonModels.location("ice_myrmex_pupa")),
                List.of(grown, MyrmexLarvaModel::new, MyrmexPupaModel::new));
    }

    static void extract(Myrmex myrmex, CreatureRenderState state, ItemModelResolver items) {
        String breed = "ice/myrmex_" + (myrmex.isJungle() ? "jungle_" : "desert_");
        state.mowz.texture = breed + switch (myrmex.stage()) {
            case LARVA -> "larva";
            case PUPA -> "pupa";
            case ADULT -> myrmex.kind().ice == Kind.Ice.MYRMEX_SWARMER ? "royal" : myrmex.kind().id.substring("myrmex_".length()).toLowerCase(Locale.ROOT)
                    + (myrmex instanceof MyrmexSentinel sentinel && sentinel.isHiding() ? "_hidden" : "");
        };
        // a medida da larva e da pupa já está na conta do corpo
        state.ageScale = 1.0F;
        items.updateForLiving(state.boneItems.computeIfAbsent(MOUTH, key -> new ItemStackRenderState()), myrmex.getMainHandItem(), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, myrmex);
    }

    /** O tamanho de cada casta, do que o modelo tem. */
    static float size(Kind.Ice species, int stage) {
        float grown = switch (species) {
            case MYRMEX_WORKER -> 0.6F;
            case MYRMEX_SOLDIER, MYRMEX_SENTINEL -> 0.8F;
            case MYRMEX_ROYAL -> 1.25F;
            case MYRMEX_QUEEN -> 1.75F;
            default -> 0.25F;
        };
        return stage == Myrmex.Stage.LARVA.ordinal() ? grown / 2.0F : stage == Myrmex.Stage.PUPA.ordinal() ? grown / 1.5F : grown;
    }

    /** O que a operária leva entre as presas. */
    static final class MouthLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        MouthLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            ItemStackRenderState item = state.boneItems.get(MOUTH);
            if (item == null || item.isEmpty() || state.ice.stage != Myrmex.Stage.ADULT.ordinal() || !(this.getParentModel() instanceof MyrmexWorkerModel model)) return;
            poseStack.pushPose();
            model.setupAnim(state);
            if (model.to("HeadBase", poseStack)) {
                poseStack.translate(0.0F, 0.15F, -1.05F);
                poseStack.rotateDegrees(Axis.XP, 160.0F);
                poseStack.rotateDegrees(Axis.YP, 180.0F);
                poseStack.scale(1.2F, 1.2F, 1.2F);
                item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
            poseStack.popPose();
        }
    }

    private static final class EggState extends EntityRenderState {
        DragonRenderers.EggPose pose = new DragonRenderers.EggPose(0.0F, 0.0F, false);
        boolean jungle;
        float yaw;
    }

    /** O ovo tem a forma do ovo de dragão. */
    private static final class EggRenderer extends EntityRenderer<MyrmexEgg, EggState> {
        private final DragonRenderers.EggModel model = new DragonRenderers.EggModel();

        EggRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.3F;
        }

        @Override
        public EggState createRenderState() {
            return new EggState();
        }

        @Override
        public void extractRenderState(MyrmexEgg egg, EggState state, float partialTick) {
            super.extractRenderState(egg, state, partialTick);
            state.jungle = egg.isJungle();
            state.yaw = egg.getYRot(partialTick);
            state.pose = new DragonRenderers.EggPose(state.ageInTicks, 0.0F, false);
        }

        @Override
        public void submit(EggState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, 180.0F - state.yaw);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            collector.submitModel(this.model, state.pose, poseStack, RenderTypes.entityCutout(IceRenderers.texture("myrmex_" + (state.jungle ? "jungle" : "desert") + "_egg")), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }
}
