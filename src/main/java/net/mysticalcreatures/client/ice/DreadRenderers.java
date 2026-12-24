package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Set;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.equine.AbstractEquineModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.UndeadHorseRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemDisplayContext;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.entity.ice.Dread;
import net.mysticalcreatures.entity.ice.DreadGhoul;
import net.mysticalcreatures.entity.ice.DreadQueen;
import net.mysticalcreatures.entity.ice.DreadSkull;
import net.mysticalcreatures.entity.ice.IceEntities;

/** O desenho dos mortos do pavor, do cavalo e da caveira. */
final class DreadRenderers {
    private DreadRenderers() {}

    static void register(MysticalCreaturesClient.Registrar r) {
        for (String name : new String[] {"thrall", "thrall_mail", "thrall_greaves", "ghoul", "beast", "scuttler", "knight", "lich", "lich_skull", "queen"}) r.layer(JsonModels.location("ice_dread_" + name), () -> JsonModels.layer("ice_dread_" + name));
        for (String name : new String[] {"thrall", "knight", "lich", "queen"}) r.kind("dread_" + name, 0.5F, JsonModels.location("ice_dread_" + name), root -> new DreadModel(root, "ice_dread_" + name));
        r.kind("dread_ghoul", 0.5F, JsonModels.location("ice_dread_ghoul"), DreadGhoulModel::new);
        r.kind("dread_beast", 0.5F, JsonModels.location("ice_dread_beast"), DreadBeastModel::new);
        r.kind("dread_scuttler", 0.75F, JsonModels.location("ice_dread_scuttler"), DreadScuttlerModel::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.DREAD_HORSE, HorseRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.DREAD_SKULL, SkullRenderer::new);
    }

    /** O que eles levam nas mãos, e a cara de cada momento. */
    static void extract(Dread dread, CreatureRenderState state, ItemModelResolver items) {
        if (dread instanceof DreadGhoul ghoul) state.mowz.texture = "ice/dread_ghoul_" + (Math.floorMod(ghoul.getVariant(), 3) + 1) + switch (ghoul.mouth()) {
            case 0 -> "";
            case 1 -> "_mid";
            default -> "_open";
        };
        else if (dread instanceof DreadQueen queen) {
            state.mowz.texture = queen.isAsleep() ? "ice/dread_queen_inactive" : queen.isWounded() ? "ice/dread_queen_injured" : "ice/dread_queen";
            state.mowz.flag = queen.isWounded();
        }
        items.updateForLiving(state.boneItems.computeIfAbsent("main", key -> new ItemStackRenderState()), dread.getMainHandItem(), ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, dread);
        items.updateForLiving(state.boneItems.computeIfAbsent("off", key -> new ItemStackRenderState()), dread.getOffhandItem(), ItemDisplayContext.THIRD_PERSON_LEFT_HAND, dread);
    }

    static final class Layer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        private final Kind.Ice species;
        /** Elmo, peito, pernas e botas: cada peça só mostra as partes dela. */
        private final List<DreadModel> mail;

        Layer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent, EntityRendererProvider.Context context, Kind.Ice species) {
            super(parent);
            this.species = species;
            this.mail = species != Kind.Ice.DREAD_THRALL ? List.of() : List.of(piece(context, "thrall_mail", "head", "headware"), piece(context, "thrall_mail", "body", "armRight", "armLeft"),
                    piece(context, "thrall_greaves", "body", "legRight", "legLeft"), piece(context, "thrall_mail", "legRight", "legLeft"));
        }

        private static DreadModel piece(EntityRendererProvider.Context context, String model, String... parts) {
            DreadModel piece = new DreadModel(context.bakeLayer(JsonModels.location("ice_dread_" + model)), "ice_dread_" + model);
            piece.drawing(Set.of(parts), false);
            return piece;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.isInvisible) return;
            for (int i = 0; i < this.mail.size(); i++) {
                if ((state.ice.armor & 1 << i) == 0) continue;
                String texture = i == 2 ? "thrall_legs" : "thrall_chest_" + (Math.floorMod(state.variant, 8) + 1);
                collector.order(1).submitModel(this.mail.get(i), state, poseStack, RenderTypes.armorCutoutNoCull(IceRenderers.texture(texture)), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
            if (this.getParentModel() instanceof DreadModel model) {
                this.hold(model, false, state, poseStack, collector, light);
                this.hold(model, true, state, poseStack, collector, light);
            }
            if (state.ice.asleep || state.deathTime > 0.0F) return;
            String eyes = "dread_" + this.species.name().substring(6).toLowerCase(java.util.Locale.ROOT) + "_eyes";
            collector.order(2).submitModel(this.getParentModel(), state, poseStack, RenderTypes.eyes(IceRenderers.texture(eyes)), light, OverlayTexture.NO_OVERLAY, 0);
        }

        private void hold(DreadModel model, boolean left, CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int light) {
            ItemStackRenderState item = state.boneItems.get(left ? "off" : "main");
            if (item == null || item.isEmpty()) return;
            poseStack.pushPose();
            model.setupAnim(state);
            if (model.toHand(left, poseStack)) item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    private static final class HorseRenderer extends UndeadHorseRenderer {
        private static final Identifier BODY = IceRenderers.texture("dread_knight_horse");
        private static final RenderType EYES = RenderTypes.eyes(IceRenderers.texture("dread_knight_horse_eyes"));

        HorseRenderer(EntityRendererProvider.Context context) {
            super(context, EquipmentClientInfo.LayerType.SKELETON_HORSE_SADDLE, ModelLayers.SKELETON_HORSE_SADDLE, Type.SKELETON, Type.SKELETON_BABY);
            this.addLayer(new EyesLayer<EquineRenderState, AbstractEquineModel<EquineRenderState>>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        public Identifier getTextureLocation(EquineRenderState state) {
            return state.isBaby ? super.getTextureLocation(state) : BODY;
        }
    }

    /** A caveira voa de cara para a frente. */
    private static final class SkullRenderer extends EntityRenderer<DreadSkull, SkullRenderer.State> {
        static final class State extends EntityRenderState {
            float yaw, pitch;
        }

        private final Model<Unit> model;

        SkullRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.model = BeastRenderers.still(context.bakeLayer(JsonModels.location("ice_dread_lich_skull")));
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(DreadSkull skull, State state, float partialTick) {
            super.extractRenderState(skull, state, partialTick);
            state.yaw = skull.getYRot(partialTick);
            state.pitch = skull.getXRot(partialTick);
        }

        @Override
        protected int getBlockLightLevel(DreadSkull skull, net.minecraft.core.BlockPos pos) {
            return 15;
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.02F, 0.0F);
            poseStack.rotateDegrees(Axis.YP, state.yaw);
            poseStack.rotateDegrees(Axis.XP, -state.pitch);
            // o modelo vem de cabeça para baixo, com a cara para -z
            poseStack.rotateDegrees(Axis.XP, 180.0F);
            collector.submitModel(this.model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(IceRenderers.texture("dread_lich_skull")), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }
}
