package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.DragonCharge;
import net.mysticalcreatures.entity.ice.DragonEgg;
import net.mysticalcreatures.entity.ice.Element;
import net.mysticalcreatures.entity.ice.IceEntities;
import net.mysticalcreatures.entity.ice.Trophy;
import org.jspecify.annotations.Nullable;

/** O que não é criatura mas vem dos dragões: o ovo (no chão e no gelo), a bola do sopro e as caveiras de enfeite. */
final class DragonRenderers {
    private DragonRenderers() {}

    static void register() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.BODY_PART, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.DRAGON_EGG, EggRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.DRAGON_CHARGE, ChargeRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, IceEntities.TROPHY, TrophyRenderer::new);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(IceBlocks.FROZEN_EGG), (BlockEntityRendererProvider<IceBlocks.FrozenEgg, FrozenEggRenderer.State>) FrozenEggRenderer::new);
        BreathFlake.register();
    }

    // ---------------------------------------------------------------- o ovo

    /** Quanto ele treme agora, e se está de cabeça para baixo (o do gelo, que o original desenha sem virar). */
    record EggPose(float time, float sway, boolean turned) {}

    static final class EggModel extends Model<EggPose> {
        private final ModelPart egg;

        EggModel() {
            super(shape(), RenderTypes::entityCutout);
            this.egg = this.root().getChild("egg");
        }

        private static ModelPart shape() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition egg = mesh.getRoot().addOrReplaceChild("egg", CubeListBuilder.create().texOffs(0, 12).addBox(-3.0F, -2.8F, -3.0F, 6.0F, 6.0F, 6.0F), PartPose.offset(0.0F, 19.6F, 0.0F));
            egg.addOrReplaceChild("belly", CubeListBuilder.create().texOffs(22, 2).addBox(-2.5F, -0.6F, -2.5F, 5.0F, 5.0F, 5.0F), PartPose.ZERO);
            egg.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -4.6F, -2.5F, 5.0F, 5.0F, 5.0F), PartPose.ZERO)
                    .addOrReplaceChild("tip", CubeListBuilder.create().texOffs(28, 16).addBox(-2.0F, -4.8F, -2.0F, 4.0F, 4.0F, 4.0F), PartPose.offset(0.0F, -0.9F, 0.0F));
            return mesh.getRoot().bake(64, 32);
        }

        @Override
        public void setupAnim(EggPose pose) {
            super.setupAnim(pose);
            if (pose.turned) this.egg.xRot = -Mth.PI;
            this.egg.xRot -= Mth.cos(pose.time * 0.3F + 1.0F) * pose.sway;
            this.egg.zRot += Mth.cos(pose.time * 0.3F) * pose.sway;
        }
    }

    private static Identifier egg(int egg) {
        return IceRenderers.dragon("egg_" + Element.eggColor(egg));
    }

    static final class EggState extends EntityRenderState {
        EggPose pose = new EggPose(0.0F, 0.0F, false);
        int egg;
        float yaw;
    }

    static final class EggRenderer extends EntityRenderer<DragonEgg, EggState> {
        private final EggModel model = new EggModel();

        EggRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.3F;
        }

        @Override
        public EggState createRenderState() {
            return new EggState();
        }

        @Override
        public void extractRenderState(DragonEgg egg, EggState state, float partialTick) {
            super.extractRenderState(egg, state, partialTick);
            state.egg = egg.egg();
            state.yaw = egg.getYRot(partialTick);
            // só treme onde está chocando
            state.pose = new EggPose(state.ageInTicks, egg.isWarm() ? 0.3F : 0.0F, false);
        }

        @Override
        public void submit(EggState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, 180.0F - state.yaw);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            collector.submitModel(this.model, state.pose, poseStack, RenderTypes.entityCutout(egg(state.egg)), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    static final class FrozenEggRenderer implements BlockEntityRenderer<IceBlocks.FrozenEgg, FrozenEggRenderer.State> {
        static final class State extends BlockEntityRenderState {
            EggPose pose = new EggPose(0.0F, 0.0F, true);
            int egg;
        }

        private final EggModel model = new EggModel();

        FrozenEggRenderer(BlockEntityRendererProvider.Context context) {}

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(IceBlocks.FrozenEgg egg, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
            BlockEntityRenderer.super.extractRenderState(egg, state, partialTick, camera, breaking);
            state.egg = egg.egg();
            float time = egg.getLevel() == null ? 0.0F : egg.getLevel().getGameTime() % 24000L + partialTick;
            state.pose = new EggPose(time, 0.1F, true);
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.5F, -0.8F, 0.5F);
            collector.submitModel(this.model, state.pose, poseStack, RenderTypes.entityCutout(egg(state.egg)), state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }

    // ---------------------------------------------------------------- a bola do sopro

    static final class ChargeState extends EntityRenderState {
        final MovingBlockRenderState block = new MovingBlockRenderState();
        Element element = Element.FIRE;
        float yaw;
    }

    /** A de fogo é um bloco de magma e a de gelo, um de gelo de dragão; a de raio são três caveiras girando, uma dentro da outra. */
    static final class ChargeRenderer extends EntityRenderer<DragonCharge, ChargeState> {
        private static final class Spark extends Model<ChargeState> {
            Spark() {
                super(shape(), RenderTypes::entityCutout);
            }

            private static ModelPart shape() {
                MeshDefinition mesh = new MeshDefinition();
                mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(-0.5F))
                        .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.ZERO);
                return mesh.getRoot().bake(64, 32);
            }
        }

        private final Spark spark = new Spark();

        ChargeRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public ChargeState createRenderState() {
            return new ChargeState();
        }

        @Override
        protected int getBlockLightLevel(DragonCharge charge, BlockPos pos) {
            return charge.element() == Element.ICE ? super.getBlockLightLevel(charge, pos) : 15;
        }

        @Override
        public void extractRenderState(DragonCharge charge, ChargeState state, float partialTick) {
            super.extractRenderState(charge, state, partialTick);
            state.element = charge.element();
            state.yaw = charge.getYRot(partialTick);
            BlockPos pos = BlockPos.containing(charge.getX(), charge.getBoundingBox().maxY, charge.getZ());
            state.block.randomSeedPos = BlockPos.ZERO;
            state.block.blockPos = pos;
            state.block.blockState = (state.element == Element.ICE ? IceBlocks.DRAGON_ICE : Blocks.MAGMA_BLOCK).defaultBlockState();
            if (charge.level() instanceof ClientLevel level) {
                state.block.biome = level.getBiome(pos);
                state.block.cardinalLighting = level.cardinalLighting();
                state.block.lightEngine = level.getLightEngine();
            }
        }

        @Override
        public void submit(ChargeState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.element == Element.LIGHTNING) {
                this.spark(state, 0.25F, 0.25F, 20.0F, 1.0F, true, poseStack, collector);
                this.spark(state, 0.25F, 0.25F, 15.0F, 1.5F, false, poseStack, collector);
                this.spark(state, 0.5F, 0.75F, 10.0F, 2.5F, false, poseStack, collector);
            } else {
                poseStack.pushPose();
                poseStack.translate(-0.5F, 0.0F, -0.5F);
                collector.submitMovingBlock(poseStack, state.block, state.outlineColor);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }

        private void spark(ChargeState state, float middle, float up, float spin, float size, boolean core, PoseStack poseStack, SubmitNodeCollector collector) {
            float flow = state.ageInTicks * 0.01F % 1.0F;
            poseStack.pushPose();
            poseStack.translate(0.0F, middle, 0.0F);
            poseStack.rotateDegrees(Axis.YP, state.yaw - 180.0F);
            poseStack.rotateDegrees(Axis.XP, state.ageInTicks * spin);
            poseStack.translate(0.0F, up, 0.0F);
            poseStack.scale(size, size, size);
            collector.order(core ? 0 : 1).submitModel(this.spark, state, poseStack, core ? RenderTypes.eyes(IceRenderers.dragon("charge_core")) : RenderTypes.energySwirl(IceRenderers.dragon("charge"), flow, flow), state.lightCoords,
                    OverlayTexture.NO_OVERLAY, core ? -1 : 0xFF808080, null, state.outlineColor);
            poseStack.popPose();
        }
    }

    // ---------------------------------------------------------------- as caveiras

    static final class TrophyState extends EntityRenderState {
        Trophy.Head head = Trophy.Head.FIRE_DRAGON;
        boolean wall;
        int stage;
        float size, yaw;
    }

    /** Só a cabeça do modelo da criatura; na parede ela olha para baixo. */
    private static final class Skull extends Model<TrophyState> {
        private final float x, y, z, size, tilt, wallZ;

        Skull(ModelPart head, float x, float y, float z, float size, float tilt, float wallZ) {
            super(head, RenderTypes::entityTranslucent);
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
            this.tilt = tilt;
            this.wallZ = wallZ;
        }

        @Override
        public void setupAnim(TrophyState state) {
            super.setupAnim(state);
            this.root().setRotation((state.wall ? 50.0F : this.tilt) * Mth.DEG_TO_RAD, 0.0F, 0.0F);
        }
    }

    static final class TrophyRenderer extends EntityRenderer<Trophy, TrophyState> {
        private final Map<Trophy.Head, Skull> skulls = new EnumMap<>(Trophy.Head.class);

        TrophyRenderer(EntityRendererProvider.Context context) {
            super(context);
            for (Element element : Element.values()) this.skulls.put(Trophy.Head.values()[element.ordinal()], new Skull(head(context, element.id + "_dragon", "Head"), 0.0F, 0.0F, 0.5F, 1.0F, 0.0F, -0.1F));
            this.skulls.put(Trophy.Head.HIPPOGRYPH, new Skull(head(context, "ice_hippogryph", "Head"), 0.0F, 0.0F, 0.3F, 1.2F, -5.0F, 0.0F));
            this.skulls.put(Trophy.Head.CYCLOPS, new Skull(head(context, "ice_cyclops", "Head"), 0.0F, 1.8F, 0.0F, 2.25F, 0.0F, 0.0F));
            this.skulls.put(Trophy.Head.COCKATRICE, new Skull(head(context, "ice_cockatrice", "head"), 0.0F, 0.0F, 0.5F, 1.0F, 0.0F, 0.35F));
            this.skulls.put(Trophy.Head.STYMPHALIAN_BIRD, new Skull(head(context, "ice_stymphalian_bird", "HeadBase"), 0.0F, 0.0F, 0.15F, 1.0F, 0.0F, 0.35F));
            this.skulls.put(Trophy.Head.TROLL, new Skull(head(context, "ice_troll", "head"), 0.0F, 1.0F, 0.15F, 1.0F, -20.0F, 0.35F));
            this.skulls.put(Trophy.Head.SEA_SERPENT, new Skull(head(context, "ice_sea_serpent", "Head"), 0.0F, -0.35F, 1.3F, 2.5F, 0.0F, 0.0F));
            this.skulls.put(Trophy.Head.HYDRA, new Skull(head(context, "ice_hydra_head", "Head1"), 0.0F, -0.2F, 0.4F, 2.0F, 0.0F, 0.0F));
            this.skulls.put(Trophy.Head.AMPHITHERE, new Skull(head(context, "ice_amphithere", "Head"), 0.0F, -0.2F, 1.2F, 2.0F, 0.0F, 0.0F));
        }

        private static ModelPart head(EntityRendererProvider.Context context, String model, String part) {
            return JsonModels.parts(context.bakeLayer(JsonModels.location(model)), model).get(part);
        }

        @Override
        public TrophyState createRenderState() {
            return new TrophyState();
        }

        @Override
        public void extractRenderState(Trophy trophy, TrophyState state, float partialTick) {
            super.extractRenderState(trophy, state, partialTick);
            state.head = trophy.head();
            state.wall = trophy.isOnWall();
            state.stage = Dragon.stageAt(trophy.days());
            state.size = state.head.isDragon() ? Dragon.sizeAt(trophy.days()) / 3.0F : 1.0F;
            state.yaw = trophy.getYRot(partialTick);
        }

        @Override
        public void submit(TrophyState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            Skull skull = this.skulls.get(state.head);
            if (skull == null) return;
            Identifier texture = state.head.isDragon() ? IceRenderers.dragon(state.head.element().id + "_skeleton_" + state.stage) : IceRenderers.texture("skull/" + state.head.name().toLowerCase(java.util.Locale.ROOT));
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.XP, -180.0F);
            poseStack.rotateDegrees(Axis.YP, state.yaw + 180.0F);
            poseStack.scale(state.size, state.size, state.size);
            poseStack.translate(skull.x, skull.y + (state.wall ? -0.24F : -0.12F), skull.z + (state.wall ? skull.wallZ : 0.0F));
            poseStack.scale(skull.size, skull.size, skull.size);
            collector.submitModel(skull, state, poseStack, RenderTypes.entityTranslucent(texture), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }
}
