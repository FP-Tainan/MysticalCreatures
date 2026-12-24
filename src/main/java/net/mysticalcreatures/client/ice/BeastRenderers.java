package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.MultiblockChestResources;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.GraveyardBlocks;
import net.mysticalcreatures.block.PixieBlocks;
import net.mysticalcreatures.block.PixieKeeper;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.entity.ice.IceEntities;
import net.mysticalcreatures.entity.ice.StymphalianFeather;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** O desenho das criaturas da fatia 22, dos blocos delas e dos itens que têm modelo. */
final class BeastRenderers {
    private BeastRenderers() {}

    static void register(MysticalCreaturesClient.Registrar r) {
        for (String name : new String[] {"troll", "ghost", "pixie", "cockatrice", "cockatrice_chick", "pixie_house", "gorgon", "siren", "gorgon_head", "gorgon_head_active", "cyclops", "stymphalian_bird", "sea_serpent", "death_worm", "hydra_body", "hydra_head"}) r.layer(JsonModels.location("ice_" + name), () -> JsonModels.layer("ice_" + name));
        r.kind("troll", 0.9F, JsonModels.location("ice_troll"), TrollModel::new);
        r.kind("graveyard_ghost", 0.0F, JsonModels.location("ice_ghost"), GhostModel::new);
        r.kind("pixie", 0.2F, JsonModels.location("ice_pixie"), PixieModel::new);
        r.kind("cockatrice", 0.6F, List.of(JsonModels.location("ice_cockatrice"), JsonModels.location("ice_cockatrice_chick")), List.of(CockatriceModel::new, CockatriceChickModel::new));
        r.kind("gorgon", 0.4F, JsonModels.location("ice_gorgon"), GorgonModel::new);
        r.kind("siren", 0.8F, JsonModels.location("ice_siren"), SirenModel::new);
        r.kind("stymphalian_bird", 0.6F, JsonModels.location("ice_stymphalian_bird"), StymphalianBirdModel::new);
        r.kind("cyclops", 1.6F, JsonModels.location("ice_cyclops"), CyclopsModel::new);
        r.kind("death_worm", 0.35F, JsonModels.location("ice_death_worm"), DeathWormModel::new);
        r.kind("sea_serpent", 1.0F, JsonModels.location("ice_sea_serpent"), SeaSerpentModel::new);
        r.kind("hydra", 1.2F, JsonModels.location("ice_hydra_body"), HydraBodyModel::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.SERPENT_BUBBLES, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.HYDRA_BREATH, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.STYMPHALIAN_FEATHER, FeatherRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.STONE_STATUE, StatueRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.THROWN_EGG, ThrownItemRenderer::new);
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, MysticalCreatures.id("beast_item"), BeastItem.Unbaked.MAP_CODEC);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(PixieBlocks.KEEPER), (BlockEntityRendererProvider<PixieKeeper, KeeperRenderer.State>) KeeperRenderer::new);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(GraveyardBlocks.HAUNTED_CHEST), (BlockEntityRendererProvider<GraveyardBlocks.HauntedChest, ChestRenderState>) GhostChestRenderer::new);
        BeastParticles.register();
        SirenSpell.register();
    }

    private static final class FeatherRenderer extends ArrowRenderer<StymphalianFeather, ArrowRenderState> {
        FeatherRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ArrowRenderState createRenderState() {
            return new ArrowRenderState();
        }

        @Override
        protected Identifier getTextureLocation(ArrowRenderState state) {
            return IceRenderers.texture("stymphalian_feather");
        }
    }

    /** O raio do olhar da cocatriz, como o do guardião, com a textura dela. */
    static void beam(CreatureRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        Vec3 way = state.ice.beam;
        if (way == null || way.lengthSqr() < 0.01) return;
        float length = (float) way.length() + 1.0F, time = state.ageInTicks, scroll = time * 0.5F % 1.0F, turn = time * 0.05F * -1.5F, heat = state.ice.heat * state.ice.heat;
        way = way.normalize();
        int color = 0xFF000000 | 64 + (int) (heat * 191.0F) << 16 | 32 + (int) (heat * 191.0F) << 8 | 128 - (int) (heat * 64.0F);
        poseStack.pushPose();
        poseStack.translate(0.0F, state.ice.beamFrom, 0.0F);
        poseStack.rotateDegrees(Axis.YP, (Mth.HALF_PI - (float) Math.atan2(way.z, way.x)) * Mth.RAD_TO_DEG);
        poseStack.rotateDegrees(Axis.XP, (float) Math.acos(way.y) * Mth.RAD_TO_DEG);
        float v0 = -1.0F + scroll, v1 = v0 + length * 2.5F, cap = Mth.floor(time) % 2 == 0 ? 0.5F : 0.0F;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(IceRenderers.texture("cockatrice_beam")), (pose, buffer) -> {
            for (int side = 0; side < 2; side++) {
                float a = turn + Mth.PI + side * -Mth.HALF_PI, b = a + Mth.PI;
                point(buffer, pose, Mth.cos(a) * 0.2F, length, Mth.sin(a) * 0.2F, color, 0.4999F, v1);
                point(buffer, pose, Mth.cos(a) * 0.2F, 0.0F, Mth.sin(a) * 0.2F, color, 0.4999F, v0);
                point(buffer, pose, Mth.cos(b) * 0.2F, 0.0F, Mth.sin(b) * 0.2F, color, 0.0F, v0);
                point(buffer, pose, Mth.cos(b) * 0.2F, length, Mth.sin(b) * 0.2F, color, 0.0F, v1);
            }
            float[][] corners = {{3.0F, 0.5F, cap + 0.5F}, {1.0F, 1.0F, cap + 0.5F}, {7.0F, 1.0F, cap}, {5.0F, 0.5F, cap}};
            for (float[] corner : corners) {
                float angle = turn + Mth.PI * corner[0] / 4.0F;
                point(buffer, pose, Mth.cos(angle) * 0.282F, length, Mth.sin(angle) * 0.282F, color, corner[1], corner[2]);
            }
        });
        poseStack.popPose();
    }

    private static void point(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, int color, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    static Model<Unit> still(net.minecraft.client.model.geom.ModelPart root) {
        return new Model.Simple(root, RenderTypes::entityCutout);
    }

    /** Um item com modelo de criatura: as armas do troll e as casas de pixie. */
    record BeastItem(Model<Unit> model, Identifier texture, float lift, boolean block) implements NoDataSpecialModelRenderer {
        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
            poseStack.pushPose();
            this.stand(poseStack);
            collector.submitModel(this.model, Unit.INSTANCE, poseStack, foil ? RenderTypes.armorCutoutNoCullGlint(this.texture) : RenderTypes.entityCutout(this.texture), light, overlay, -1, null, outline);
            poseStack.popPose();
        }

        private void stand(PoseStack poseStack) {
            poseStack.translate(0.5F, this.lift, 0.5F);
            // o bloco fica de pé, com a frente para quem olha; a arma já vem virada pelo desenho do item
            if (this.block) poseStack.rotateDegrees(Axis.XP, 180.0F);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            PoseStack poseStack = new PoseStack();
            this.stand(poseStack);
            this.model.root().getExtentsForGui(poseStack, output);
        }

        record Unbaked(String model, Identifier texture, float lift, boolean block) implements NoDataSpecialModelRenderer.Unbaked {
            static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.fieldOf("model").forGetter(Unbaked::model), Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture),
                    Codec.FLOAT.optionalFieldOf("lift", 0.0F).forGetter(Unbaked::lift), Codec.BOOL.optionalFieldOf("block", false).forGetter(Unbaked::block)).apply(i, Unbaked::new));

            @Override
            public MapCodec<Unbaked> type() {
                return MAP_CODEC;
            }

            @Override
            public BeastItem bake(SpecialModelRenderer.BakingContext context) {
                return new BeastItem(still(JsonModels.bake(this.model)), this.texture, this.lift, this.block);
            }
        }
    }

    /** A casa com a pixie espiando lá de dentro, e a pixie no jarro. */
    static final class KeeperRenderer implements BlockEntityRenderer<PixieKeeper, KeeperRenderer.State> {
        static final class State extends BlockEntityRenderState {
            final CreatureRenderState pixie = new CreatureRenderState();
            int house = -1, color = -1;
            float yaw, lift, turn;
        }

        private final Model<Unit> house;
        private final PixieModel pixie;

        KeeperRenderer(BlockEntityRendererProvider.Context context) {
            this.house = still(context.bakeLayer(JsonModels.location("ice_pixie_house")));
            this.pixie = new PixieModel(context.bakeLayer(JsonModels.location("ice_pixie")));
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(PixieKeeper keeper, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
            BlockEntityRenderer.super.extractRenderState(keeper, state, partialTick, camera, breaking);
            state.color = keeper.pixie();
            state.house = keeper.getBlockState().getBlock() instanceof PixieBlocks.House house ? house.type : -1;
            state.turn = state.house < 0 ? 0.0F : switch (keeper.getBlockState().getValue(PixieBlocks.House.FACING)) {
                case NORTH -> 180.0F;
                case EAST -> -90.0F;
                case WEST -> 90.0F;
                default -> 0.0F;
            };
            state.yaw = Mth.rotLerp(partialTick, keeper.yawO, keeper.yaw);
            state.pixie.ageInTicks = keeper.age() + partialTick;
            // a que já rendeu o pó do dia descansa no fundo do jarro
            state.pixie.sitting = keeper.hasDust();
            state.lift = keeper.hasDust() ? 0.9F : 0.6F;
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 1.501F, 0.5F);
            poseStack.rotateDegrees(Axis.XP, 180.0F);
            poseStack.rotateDegrees(Axis.YP, state.turn);
            if (state.house >= 0) collector.submitModel(this.house, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(IceRenderers.texture("pixie_house_" + state.house)), state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            if (state.color >= 0) {
                boolean jar = state.house < 0;
                float size = jar ? 0.5F : 0.55F;
                poseStack.translate(0.0F, jar ? state.lift : 0.95F, 0.0F);
                if (jar) poseStack.rotateDegrees(Axis.YP, state.yaw);
                poseStack.scale(size, size, size);
                Identifier texture = IceRenderers.texture("pixie_" + state.color);
                collector.submitModel(this.pixie, state.pixie, poseStack, RenderTypes.entityCutout(texture), state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                collector.order(1).submitModel(this.pixie, state.pixie, poseStack, RenderTypes.eyes(texture), state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            }
            poseStack.popPose();
        }
    }

    /** O baú do jogo escolhe a textura numa lista fechada; este desenha o mesmo modelo com as dele. */
    static final class GhostChestRenderer implements BlockEntityRenderer<GraveyardBlocks.HauntedChest, ChestRenderState> {
        private static final MultiblockChestResources<SpriteId> SPRITES = new MultiblockChestResources<>(sprite(""), sprite("_left"), sprite("_right"));
        private final ChestRenderer<GraveyardBlocks.HauntedChest> chest;
        private final MultiblockChestResources<ChestModel> models;
        private final SpriteGetter sprites;

        GhostChestRenderer(BlockEntityRendererProvider.Context context) {
            this.chest = new ChestRenderer<>(context);
            this.models = ChestRenderer.LAYERS.map(layer -> new ChestModel(context.bakeLayer(layer)));
            this.sprites = context.sprites();
        }

        private static SpriteId sprite(String side) {
            return Sheets.CHEST_MAPPER.apply(MysticalCreatures.id("ghost" + side));
        }

        @Override
        public ChestRenderState createRenderState() {
            return this.chest.createRenderState();
        }

        @Override
        public void extractRenderState(GraveyardBlocks.HauntedChest chest, ChestRenderState state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
            this.chest.extractRenderState(chest, state, partialTick, camera, breaking);
        }

        @Override
        public void submit(ChestRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.mulPose(ChestRenderer.modelTransformation(state.facing));
            float shut = 1.0F - state.open, open = 1.0F - shut * shut * shut;
            SpriteId sprite = SPRITES.select(state.type);
            ChestModel model = this.models.select(state.type);
            collector.submitModel(model, open, poseStack, state.lightCoords, OverlayTexture.NO_OVERLAY, -1, sprite, this.sprites, 0);
            if (state.breakProgress != null) {
                RenderType type = sprite.renderType(model.renderType());
                collector.order(1).submitCrumblingOverlay(model, open, poseStack, type, state.lightCoords, OverlayTexture.NO_OVERLAY, -1, state.breakProgress);
            }
            poseStack.popPose();
        }
    }
}
