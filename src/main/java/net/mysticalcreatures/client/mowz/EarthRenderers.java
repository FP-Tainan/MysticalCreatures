package net.mysticalcreatures.client.mowz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.MonasteryBlocks;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.ModelArmorRenderer;
import net.mysticalcreatures.entity.mowz.Boulder;
import net.mysticalcreatures.entity.mowz.CourseRock;
import net.mysticalcreatures.entity.mowz.EarthPower;
import net.mysticalcreatures.entity.mowz.Geomancy;
import net.mysticalcreatures.entity.mowz.MowzEntities;
import net.mysticalcreatures.entity.mowz.Pillar;
import net.mysticalcreatures.entity.mowz.RockSling;
import net.mysticalcreatures.item.EarthItems;
import org.joml.Quaternionf;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** O desenho do que é do Escultor: as rochas do percurso e o pilar, a manopla e o cajado, a armadura geomante e o gongo. */
final class EarthRenderers {
    private EarthRenderers() {}

    static void register() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.BOULDER, BoulderRenderer<Boulder>::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.COURSE_ROCK, BoulderRenderer<CourseRock>::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.ROCK_SLING, SlingRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.PILLAR, PillarRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.PILLAR_PIECE, NoopRenderer::new);
        Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, MysticalCreatures.id("earth_item"), EarthItem.Unbaked.MAP_CODEC);
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(MonasteryBlocks.GONG_ENTITY),
                (BlockEntityRendererProvider<MonasteryBlocks.GongEntity, GongRenderer.State>) GongRenderer::new);
        ModelArmorRenderer.registerGeo("armor_geomancer_head", "equipment/geomancer_armor", EquipmentSlot.HEAD, root -> {}, EarthItems.BEADS);
        ModelArmorRenderer.registerGeo("armor_geomancer_chest", "equipment/geomancer_armor", EquipmentSlot.CHEST, root -> {}, EarthItems.ROBE);
        ModelArmorRenderer.registerSwinging("armor_geomancer_legs", "equipment/geomancer_armor", EquipmentSlot.LEGS, EarthRenderers::swing, EarthItems.BELT);
        ModelArmorRenderer.registerGeo("armor_geomancer_feet", "equipment/geomancer_armor", EquipmentSlot.FEET, root -> {}, EarthItems.SANDALS);
        // quem mexe no próprio corpo é o cliente: os poderes da manopla rodam dos dois lados
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (game.player != null && !game.isPaused()) EarthPower.tick(game.player);
        });
    }

    /** Os panos do cinto: o da frente sai do caminho das pernas, o de trás voa como capa. */
    private static void swing(Map<String, ModelPart> parts, net.minecraft.client.renderer.entity.state.HumanoidRenderState state) {
        float walk = Math.min(state.walkAnimationSpeed, 1.0F) / Math.max(state.speedValue, 1.0F);
        parts.get("cloth").xRot = -Math.abs(Mth.cos(state.walkAnimationPos * 0.6662F + Mth.PI) * walk) - walk * 0.5F;
        float lift = 0.0F, lean = Math.min(state.walkAnimationSpeed, 1.0F) * 40.0F;
        if (state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar) {
            lift = avatar.capeFlap;
            lean = avatar.capeLean;
        }
        parts.get("backCloth").xRot = (6.0F + lean / 2.0F + lift) * Mth.DEG_TO_RAD;
    }

    // ---------------------------------------------------------------- as rochas

    static final class BoulderState extends StoneRenderers.StoneState {
        Geomancy.Tier tier = Geomancy.Tier.SMALL;
        float frame, sway;
        boolean active, crumbling;
    }

    static final class BoulderRenderer<T extends Boulder> extends StoneRenderers.StoneRenderer<T, BoulderState> {
        /** O meio da base de cada bloco, em dezesseis avos, na ordem do original. */
        private static final float[][] SMALL = {{0, -8, 0}}, MEDIUM = {{0, 0, 0}, {0, -10, 0}, {0, -0.01F, 8}, {8, -0.01F, 0}, {-8, -0.01F, 0}, {0, -0.01F, -8}},
                LARGE = {{0, -8, 0}, {0, 0, 0}, {0, 16, 0}, {16, 16, 0}, {-16, 16, 0}, {0, 16, -16}, {0, 16, 16}, {10, 16, 10}, {10, 16, -10}, {-10, 16, -10}, {-10, 16, 10}, {0, 0, -8}, {-8, 0, 0}, {8, 0, 0}, {0, 0, 8}},
                HUGE = {{0, -16, 0}, {0, -8, 0}, {0, 16, 0}, {24, 16, 0}, {-24, 16, 0}, {0, 16, -24}, {0, 16, 24}, {16, 16, 16}, {16, 16, -16}, {-16, 16, -16}, {-16, 16, 16}, {0, -24, 0}, {0, 0, -16}, {-16, 0, 0},
                        {16, 0, 0}, {0, 0, 16}, {0, -16, -8}, {0, -16, 8}, {-8, -16, 0}, {8, -16, 0}, {8, 0, 8}, {-8, 0, 8}, {-8, 0, -8}, {8, 0, -8}, {16, 16, 0}, {-16, 16, 0}, {0, 16, -16}, {0, 16, 16}};

        BoulderRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public BoulderState createRenderState() {
            return new BoulderState();
        }

        @Override
        public void extractRenderState(T entity, BoulderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.tier = entity.tier();
            state.active = entity.isActive();
            state.frame = entity.risen() + partialTick;
            state.sway = entity.sway;
            state.crumbling = entity instanceof CourseRock rock && rock.isCrumbling();
        }

        /** Sobe do chão depressa no começo e depois boia. */
        private static float height(Geomancy.Tier tier, float frame, float sway) {
            float time = frame + sway;
            return switch (tier) {
                case NONE, SMALL -> -32.0F * (float) Math.pow(0.6F * (frame + 1.0F), -3.0) + 2.0F * Mth.cos(0.1F * time);
                case MEDIUM -> -32.0F * (float) Math.pow(0.2F * (frame + 1.0F), -3.0) + 2.4F * Mth.cos(0.07F * time);
                case LARGE -> -8.0F / (0.05F * (frame + 1.0F)) + 2.8F * Mth.cos(0.04F * time);
                case HUGE -> -74.0F + Math.min(90.0F, 1.2F * frame) + 3.2F * Mth.cos(0.03F * time);
            };
        }

        @Override
        public void submit(BoulderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.active) {
                poseStack.pushPose();
                float frame = state.frame;
                if (state.crumbling) poseStack.rotate(new Quaternionf().rotationXYZ(0.03F * Mth.cos(frame * 4.0F + 234.0F), 0.03F * Mth.cos(frame * 2.2F + 45.0F), 0.03F * Mth.cos(frame * 3.5F + 409.0F)));
                poseStack.translate(0.0F, 0.5F + height(state.tier, frame, state.sway) / 16.0F, 0.0F);
                float[][] blocks = switch (state.tier) {
                    case NONE, SMALL -> SMALL;
                    case MEDIUM -> MEDIUM;
                    case LARGE -> LARGE;
                    case HUGE -> HUGE;
                };
                for (int i = 0; i < blocks.length; i++) {
                    poseStack.pushPose();
                    poseStack.translate(blocks[i][0] / 16.0F, blocks[i][1] / 16.0F, blocks[i][2] / 16.0F);
                    // um fio de diferença entre eles, para as faces no mesmo plano não brigarem
                    float size = 0.995F + (i * 7 % 11) * 0.001F;
                    poseStack.scale(size, size, size);
                    block(state, poseStack, collector);
                    poseStack.popPose();
                }
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    /** A pedrinha do cajado: o próprio bloco pela metade, rolando. */
    static final class SlingRenderer extends StoneRenderers.StoneRenderer<RockSling, StoneRenderers.StoneState> {
        SlingRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public StoneRenderers.StoneState createRenderState() {
            return new StoneRenderers.StoneState();
        }

        @Override
        public void submit(StoneRenderers.StoneState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            float turn = state.ageInTicks / 20.0F * 360.0F;
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.25F - 2.0F * (float) Math.pow(0.6F * (state.ageInTicks + 1.0F), -3.0), 0.0F);
            poseStack.rotateDegrees(Axis.YP, 180.0F - state.yaw);
            poseStack.rotateDegrees(Axis.YP, -60.0F - turn);
            poseStack.rotateDegrees(Axis.XP, -turn);
            poseStack.scale(0.5F, 0.5F, 0.5F);
            poseStack.translate(0.0F, -0.5F, 0.0F);
            block(state, poseStack, collector);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    // ---------------------------------------------------------------- o pilar

    static final class PillarState extends StoneRenderers.StoneState {
        float height;
        int wide;
    }

    static final class PillarRenderer extends StoneRenderers.StoneRenderer<Pillar, PillarState> {
        PillarRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public PillarState createRenderState() {
            return new PillarState();
        }

        @Override
        protected boolean affectedByCulling(Pillar entity) {
            return false;
        }

        @Override
        public void extractRenderState(Pillar entity, PillarState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.height = entity.height(partialTick);
            state.wide = entity.wide();
        }

        /** Camadas de blocos inteiros do topo para baixo; do miolo só se vê a de cima. */
        @Override
        public void submit(PillarState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            int layers = Mth.ceil(state.height) + 1, last = state.wide - 1;
            for (int layer = 0; layer < layers; layer++) for (int x = 0; x <= last; x++) for (int z = 0; z <= last; z++) {
                if (layer > 0 && x > 0 && x < last && z > 0 && z < last) continue;
                poseStack.pushPose();
                poseStack.translate(x - last / 2.0F, state.height - 1.0F - layer, z - last / 2.0F);
                block(state, poseStack, collector);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    // ---------------------------------------------------------------- o cajado e a manopla

    private static final Identifier STAFF = MowzRenderers.texture("sculptor_staff"), GAUNTLET = MowzRenderers.texture("earthrend_gauntlet");

    private static Model<Unit> still(ModelPart root) {
        return new Model<>(root, RenderTypes::entityCutout) {};
    }

    /** O cajado na mão ou nas costas do Escultor, na pose da mão direita do item, e encolhendo quando ele some. */
    static final class StaffLayer extends RenderLayer<CreatureRenderState, EntityModel<CreatureRenderState>> {
        private final Model<Unit> staff = still(JsonModels.bake("mowz_sculptor_staff"));

        StaffLayer(RenderLayerParent<CreatureRenderState, EntityModel<CreatureRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            float size = 1.2F * (1.0F - Math.min(state.mowz.values[0] * 2.0F, 1.0F));
            if (!(this.getParentModel() instanceof SculptorModel model) || state.isInvisible || size <= 0.0F) return;
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            for (ModelPart part : model.path(model.staffBone())) part.translateAndRotate(poseStack);
            poseStack.scale(-size, -size, size);
            poseStack.translate(0.0F, -17.25F / 16.0F, 1.75F / 16.0F);
            poseStack.rotateDegrees(Axis.YP, -90.0F);
            poseStack.scale(0.7F, 0.7F, 0.7F);
            poseStack.translate(0.0F, 1.51F, 0.0F);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            collector.order(1).submitModel(this.staff, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(STAFF), light, LivingEntityRenderer.getOverlayCoords(state, 0.0F), -1, null, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** O cajado ou a manopla na mão de alguém; a manopla tem os dedos soltos, e abre a mão enquanto trabalha a terra. */
    record EarthItem(Model<Unit> model, Identifier texture) implements NoDataSpecialModelRenderer {
        /** Os três dedos da manopla: balançam soltos, ou se abrem de vez. */
        private static final class Glove extends Model<Unit> {
            private final ModelPart pinky, index, thumb;
            private final float side;
            private final boolean open;

            Glove(String name, boolean left, boolean open) {
                super(JsonModels.bake(name), RenderTypes::entityCutout);
                Map<String, ModelPart> parts = JsonModels.parts(this.root(), name);
                String end = left ? "Flipped" : "";
                this.pinky = parts.get("pinky" + end);
                this.index = parts.get("index" + end);
                this.thumb = parts.get("thumb" + end);
                this.side = left ? -1.0F : 1.0F;
                this.open = open;
            }

            @Override
            public void setupAnim(Unit unit) {
                super.setupAnim(unit);
                float sway = 7.0F * Mth.cos(Util.getMillis() % 60000L / 1000.0F * 102.0F * Mth.DEG_TO_RAD), turn = this.side * Mth.DEG_TO_RAD;
                this.pinky.zRot = turn * (this.open ? 72.5F : sway);
                this.index.zRot = turn * (this.open ? 60.0F : sway);
                this.thumb.zRot = -turn * (this.open ? 55.0F : sway);
            }
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
            poseStack.pushPose();
            stand(poseStack);
            collector.submitModel(this.model, Unit.INSTANCE, poseStack, RenderTypes.entityCutout(this.texture), light, overlay, -1, null, outline);
            poseStack.popPose();
        }

        private static void stand(PoseStack poseStack) {
            poseStack.translate(0.5F, 2.01F, 0.5F);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            PoseStack poseStack = new PoseStack();
            stand(poseStack);
            this.model.root().getExtentsForGui(poseStack, output);
        }

        record Unbaked(String shape, boolean left, boolean open) implements NoDataSpecialModelRenderer.Unbaked {
            static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.fieldOf("shape").forGetter(Unbaked::shape), Codec.BOOL.optionalFieldOf("left", false).forGetter(Unbaked::left),
                    Codec.BOOL.optionalFieldOf("open", false).forGetter(Unbaked::open)).apply(i, Unbaked::new));

            @Override
            public MapCodec<Unbaked> type() {
                return MAP_CODEC;
            }

            @Override
            public EarthItem bake(SpecialModelRenderer.BakingContext context) {
                if (this.shape.equals("staff")) return new EarthItem(still(JsonModels.bake("mowz_sculptor_staff")), STAFF);
                return new EarthItem(new Glove(this.left ? "mowz_gauntlet_left" : "mowz_gauntlet", this.left, this.open), GAUNTLET);
            }
        }
    }

    // ---------------------------------------------------------------- o gongo

    static final class GongRenderer implements BlockEntityRenderer<MonasteryBlocks.GongEntity, GongRenderer.State> {
        static final class State extends BlockEntityRenderState {
            boolean turned;
            float swing;
        }

        private static final Identifier TEXTURE = MysticalCreatures.id("textures/block/gong.png");
        private final Model<State> model = new Hanging(frame());

        GongRenderer(BlockEntityRendererProvider.Context context) {}

        private static final class Hanging extends Model<State> {
            private final ModelPart chain;

            Hanging(ModelPart root) {
                super(root, RenderTypes::entityCutout);
                this.chain = root.getChild("root").getChild("chain");
            }

            @Override
            public void setupAnim(State state) {
                super.setupAnim(state);
                this.chain.xRot = state.swing;
            }
        }

        /** A trave sobre os dois postes e, pendurado nela, o gongo. */
        private static ModelPart frame() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create().texOffs(88, 46).addBox(-35.75F, -23.25F, 5.0F, 8.0F, 8.0F, 8.0F).texOffs(112, 16).addBox(0.25F, -57.25F, 7.0F, 4.0F, 34.0F, 4.0F)
                    .texOffs(48, 32).addBox(-1.75F, -59.25F, 5.0F, 8.0F, 2.0F, 8.0F).texOffs(88, 46).addBox(-1.75F, -23.25F, 5.0F, 8.0F, 8.0F, 8.0F).texOffs(112, 16).addBox(-33.75F, -57.25F, 7.0F, 4.0F, 34.0F, 4.0F)
                    .texOffs(48, 32).addBox(-35.75F, -59.25F, 5.0F, 8.0F, 2.0F, 8.0F).texOffs(0, 16).addBox(-37.75F, -56.25F, 7.5F, 46.0F, 2.0F, 3.0F).texOffs(0, 0).addBox(-38.75F, -63.25F, 3.0F, 48.0F, 4.0F, 12.0F)
                    .texOffs(48, 21).addBox(-27.75F, -59.25F, 8.5F, 26.0F, 3.0F, 0.0F), PartPose.offset(14.75F, 39.25F, -8.5F));
            root.addOrReplaceChild("chain", CubeListBuilder.create().texOffs(48, 24).addBox(-11.0F, 0.0F, 0.0F, 22.0F, 8.0F, 0.0F), PartPose.offset(-14.75F, -54.25F, 8.5F))
                    .addOrReplaceChild("gong", CubeListBuilder.create().texOffs(0, 21).addBox(-11.75F, -11.75F, -1.0F, 22.0F, 22.0F, 2.0F).texOffs(108, 4).addBox(-3.75F, -3.75F, -1.0F, 6.0F, 6.0F, 2.0F)
                            .texOffs(48, 42).addBox(-9.75F, -9.75F, -1.0F, 18.0F, 18.0F, 2.0F).texOffs(0, 45).addBox(-9.75F, -9.75F, -0.5F, 18.0F, 18.0F, 1.0F), PartPose.offset(0.75F, 19.75F, 0.0F));
            return mesh.getRoot().bake(128, 64);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        /** Ele passa do bloco onde mora. */
        @Override
        public boolean shouldRenderOffScreen() {
            return true;
        }

        @Override
        public void extractRenderState(MonasteryBlocks.GongEntity gong, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
            BlockEntityRenderer.super.extractRenderState(gong, state, partialTick, camera, breaking);
            state.turned = gong.getBlockState().getValue(MonasteryBlocks.Gong.FACING).getAxis() == Direction.Axis.X;
            state.swing = gong.swing(partialTick);
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 1.485F, 0.5F);
            poseStack.rotateDegrees(Axis.ZP, 180.0F);
            if (state.turned) poseStack.rotateDegrees(Axis.YP, 90.0F);
            collector.submitModel(this.model, state, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            if (state.breakProgress != null) collector.order(1).submitCrumblingOverlay(this.model, state, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, -1, state.breakProgress);
            poseStack.popPose();
        }
    }
}
