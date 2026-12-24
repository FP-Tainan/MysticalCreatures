package net.mysticalcreatures.client.mowz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.FallingBlockRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.RenderShape;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.ModelArmorRenderer;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.client.fangs.FangModel;
import net.mysticalcreatures.entity.mowz.AxeAttack;
import net.mysticalcreatures.entity.mowz.FoliaathBaby;
import net.mysticalcreatures.entity.mowz.IceBall;
import net.mysticalcreatures.entity.mowz.MowzEntities;
import net.mysticalcreatures.entity.mowz.MowzLook;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.entity.mowz.NagaDart;
import net.mysticalcreatures.entity.mowz.PoisonBall;
import net.mysticalcreatures.entity.mowz.PopBlock;
import net.mysticalcreatures.entity.mowz.Umvuthana;
import net.mysticalcreatures.item.MowzItems;
import net.mysticalcreatures.item.TribeItems;

/** O desenho das criaturas do Mowzie's Mobs e do que elas põem no mundo. */
public final class MowzRenderers {
    private record Drawing(String model, Function<ModelPart, MowzModel> factory, List<MowzLayer.Extra> extras) {}

    private static final Map<Kind.Mowz, Drawing> DRAWINGS = new HashMap<>();

    private MowzRenderers() {}

    public static void register(MysticalCreaturesClient.Registrar r) {
        MowzParticle.register();
        RubbleParticle.register();
        BossFeel.register();
        ModelArmorRenderer.register("wrought_helmet", "wrought_helmet", 32, MowzRenderers::wroughtHelm, MowzItems.WROUGHT_HELMET);
        for (String name : new String[] {"wroughtnaut", "frostmaw", "ice_ball", "axe", "foliaath", "foliaath_baby", "grottol", "lantern", "naga", "poison_ball"}) r.layer(JsonModels.location("mowz_" + name), () -> JsonModels.layer("mowz_" + name));
        coded(r, "ferrous_wroughtnaut", 1.0F, "mowz_wroughtnaut", WroughtnautModel::new, new MowzLayer.Extra(Set.of("eyeLeft", "eyeRight"), 1.0F, true));
        coded(r, "frostmaw", 3.5F, "mowz_frostmaw", FrostmawModel::new);
        coded(r, "foliaath", 0.0F, "mowz_foliaath", FoliaathModel::new);
        coded(r, "naga", 0.0F, "mowz_naga", NagaModel::new);
        coded(r, "grottol", 0.6F, "mowz_grottol", GrottolModel::new);
        coded(r, "lantern", 0.6F, "mowz_lantern", LanternModel::new, new MowzLayer.Extra(Set.of("center"), 0.5F, false),
                new MowzLayer.Extra(Set.of("bottomBit1", "bottomBit2", "bottomBit3", "bottomBit4"), 0.7F, false), new MowzLayer.Extra(Set.of("body_box"), 0.6F, false));
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.BABY_FOLIAATH, SproutRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.NAGA_DART, DartRenderer::new);
        SunKeys.register();
        gecko("umvuthana", 0.6F, TribeModel::new);
        gecko("umvuthana_raptor", 0.6F, TribeModel::new);
        gecko("umvuthana_crane", 0.6F, TribeModel::new);
        gecko("umvuthi", 1.0F, ChiefModel::new);
        gecko("bluff", 0.5F, BluffModel::new);
        gecko("elokosa_howler", 0.9F, ElokosaModel::new);
        gecko("elokosa", 0.9F, ElokosaModel::new);
        gecko("sculptor", 0.7F, SculptorModel::new);
        EarthRenderers.register();
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.FISSURE, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.CRACK, StoneRenderers.CrackRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.EARTH_SPIKE, StoneRenderers.SpikeRenderer::new);
        // no rosto de gente elas são menores e ficam um dedo mais à frente
        for (Umvuthana.Mask mask : Umvuthana.Mask.values()) {
            String name = "umvuthana_mask_" + mask.id();
            ModelArmorRenderer.registerGeo("armor_" + name, "equipment/" + name, EquipmentSlot.HEAD, root -> SunLayer.sized(root, 0.75F, -1.0F), TribeItems.mask(mask));
        }
        ModelArmorRenderer.registerGeo("armor_sol_visage", "mowz/umvuthi", EquipmentSlot.HEAD, root -> SunLayer.sized(root, 0.9F, 0.0F), TribeItems.SOL_VISAGE);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.SUNSTRIKE, SunRenderers.StrikeRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.SOLAR_BEAM, SunRenderers.BeamRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.SUPER_NOVA, SunRenderers.NovaRenderer::new);

        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.POP_BLOCK, PopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.BLOCK_SWAP, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.ICE_BREATH, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.ICE_BALL, IceBallRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.POISON_BALL, PoisonBallRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, MowzEntities.AXE_ATTACK, AxeRenderer::new);
    }

    /** O capacete do Forjonauta: a caixa, as duas presas e os dois chifres dobrados para cima. */
    private static void wroughtHelm(PartDefinition head) {
        head.addOrReplaceChild("box", CubeListBuilder.create().texOffs(0, 12).addBox(-5.0F, -10.0F, -5.0F, 10.0F, 10.0F, 10.0F), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2) {
            head.addOrReplaceChild("tusk" + side, CubeListBuilder.create().texOffs(40, 24).addBox(-1.5F, -1.5F, -5.0F, 3.0F, 3.0F, 5.0F), PartPose.offsetAndRotation(2.5F * side, -1.5F, -2.5F, 0.4363F, -0.7854F * side, 0.0F))
                    .addOrReplaceChild("tip", CubeListBuilder.create().texOffs(34, 4).addBox(-2.0F, -2.0F, -5.0F, 2.0F, 2.0F, 5.0F), PartPose.offsetAndRotation(1.0F, 1.5F, -5.0F, -0.8727F, 0.0F, 0.0F));
            // um chifre é mais comprido que o outro
            float length = side > 0 ? 6.0F : 8.0F;
            head.addOrReplaceChild("horn" + side, CubeListBuilder.create().texOffs(8, 3).mirror().addBox(-1.5F, -1.5F, -6.0F, 3.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(3.0F * side, -8.0F, -3.0F, -0.3491F, -0.7854F * side, 0.0F))
                    .addOrReplaceChild("tip", CubeListBuilder.create().texOffs(side > 0 ? 43 : 30, 12).mirror().addBox(0.0F, -2.0F, -length, 2.0F, 2.0F, length), PartPose.offsetAndRotation(-1.0F, 1.5F, -6.0F, -1.2217F, 0.0F, 0.0F));
        }
    }

    private static void coded(MysticalCreaturesClient.Registrar r, String id, float shadow, String model, Function<ModelPart, MowzModel> factory, MowzLayer.Extra... extras) {
        DRAWINGS.put(Kind.byId(id).mowz, new Drawing(model, factory, List.of(extras)));
        Set<String> apart = new java.util.HashSet<>();
        for (MowzLayer.Extra extra : extras) if (!extra.glowing()) apart.addAll(extra.parts());
        r.kind(id, shadow, JsonModels.location(model), root -> factory.apply(root).drawing(apart, false));
    }

    /** Os que vieram do GeckoLib trazem as animações no arquivo do modelo. */
    private static void gecko(String id, float shadow, Supplier<? extends FangModel> factory) {
        Kind kind = Kind.byId(id);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, kind.type(), context -> new CreatureRenderer(context, kind, List.of(factory.get()), shadow));
    }

    /** As camadas por cima do corpo; os modelos do GeckoLib têm as deles. */
    public static void layers(CreatureRenderer renderer, EntityRendererProvider.Context context, Kind.Mowz species) {
        switch (species) {
            case UMVUTHANA, RAPTOR, CRANE, UMVUTHI -> renderer.addMowzLayer(new SunLayer(renderer));
            case ELOKOSA -> renderer.addMowzLayer(new ElokosaLayer(renderer));
            case SCULPTOR -> renderer.addMowzLayer(new EarthRenderers.StaffLayer(renderer));
            default -> { }
        }
        Drawing drawing = DRAWINGS.get(species);
        if (drawing != null) renderer.addMowzLayer(new MowzLayer(renderer, context, drawing.model, drawing.factory, drawing.extras));
    }

    static Identifier texture(String name) {
        return MysticalCreatures.id("textures/entity/mowz/" + name + ".png");
    }

    // ---------------------------------------------------------------- o corpo

    /** Preenche o que a criatura conta ao desenho e os itens presos nas peças. */
    public static void extract(MowzieCreature entity, CreatureRenderState state, ItemModelResolver items, float partialTick) {
        MowzLook look = state.mowz;
        entity.look(look, partialTick);
        // a morte é a animação dela, e não o tombo do jogo
        if (entity.kind().deathTicks > 0) state.deathTime = 0.0F;
        for (ItemStackRenderState item : state.boneItems.values()) item.clear();
        state.fangs.reset();
        state.fangs.pose = look.pose;
        state.fangs.loops.addAll(look.loops);
        switch (entity.kind().mowz) {
            case NAUT -> item(state, items, entity, "sword", new ItemStack(Items.DIAMOND_SWORD));
            case FROSTMAW -> {
                item(state, items, entity, "iceCrystal", new ItemStack(MowzItems.ICE_CRYSTAL));
                item(state, items, entity, "iceCrystalHand", new ItemStack(MowzItems.ICE_CRYSTAL));
            }
            default -> { }
        }
    }

    /** O golpe de agora, para os modelos do GeckoLib: a animação com o nome dele, no instante em que ele está. */
    public static void act(CreatureRenderState state) {
        MowzLook look = state.mowz;
        if (look.pose.isEmpty()) return;
        String clip = look.clip.isEmpty() ? look.anim.clip() : look.clip;
        state.actionRole = clip.equals("die") ? "death" : clip;
        state.actionSeconds = (look.tick + look.partial) / 20.0F;
    }

    private static void item(CreatureRenderState state, ItemModelResolver items, LivingEntity entity, String part, ItemStack stack) {
        items.updateForLiving(state.boneItems.computeIfAbsent(part, key -> new ItemStackRenderState()), stack, ItemDisplayContext.GROUND, entity);
    }

    /** O broto da Foliata: um bicho à parte, com o modelo dele. */
    static final class SproutRenderer extends MobRenderer<FoliaathBaby, CreatureRenderState, FoliaathBabyModel> {
        private static final Identifier TEXTURE = texture("foliaath_baby");

        SproutRenderer(EntityRendererProvider.Context context) {
            super(context, new FoliaathBabyModel(context.bakeLayer(JsonModels.location("mowz_foliaath_baby"))), 0.0F);
        }

        @Override
        public CreatureRenderState createRenderState() {
            return new CreatureRenderState();
        }

        @Override
        public void extractRenderState(FoliaathBaby entity, CreatureRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            entity.look(state.mowz, partialTick);
        }

        @Override
        public Identifier getTextureLocation(CreatureRenderState state) {
            return TEXTURE;
        }
    }

    static final class DartRenderer extends ArrowRenderer<NagaDart, ArrowRenderState> {
        private static final Identifier TEXTURE = texture("naga_dart");

        DartRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected Identifier getTextureLocation(ArrowRenderState state) {
            return TEXTURE;
        }

        @Override
        public ArrowRenderState createRenderState() {
            return new ArrowRenderState();
        }
    }

    // ---------------------------------------------------------------- o que elas põem no mundo

    /** O pedaço de chão que salta ou voa rolando. */
    static final class PopRenderer extends EntityRenderer<PopBlock, PopRenderer.State> {
        static final class State extends FallingBlockRenderState {
            boolean hops;
            float rise, roll;
        }

        PopRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(PopBlock entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.hops = entity.hops();
            state.rise = entity.rise(partialTick);
            state.roll = entity.getXRot(partialTick);
            BlockPos pos = BlockPos.containing(entity.getX(), entity.getBoundingBox().maxY, entity.getZ());
            state.movingBlockRenderState.randomSeedPos = BlockPos.ZERO;
            state.movingBlockRenderState.blockPos = pos;
            state.movingBlockRenderState.blockState = entity.blockState();
            if (entity.level() instanceof ClientLevel level) {
                state.movingBlockRenderState.biome = level.getBiome(pos);
                state.movingBlockRenderState.cardinalLighting = level.cardinalLighting();
                state.movingBlockRenderState.lightEngine = level.getLightEngine();
            }
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.movingBlockRenderState.blockState.getRenderShape() == RenderShape.MODEL) {
                poseStack.pushPose();
                if (state.hops) {
                    poseStack.translate(-0.5F, state.rise - 1.0F, -0.5F);
                } else {
                    poseStack.translate(0.0F, 0.5F, 0.0F);
                    poseStack.rotateDegrees(Axis.XP, state.roll);
                    poseStack.translate(-0.5F, -0.5F, -0.5F);
                }
                collector.submitMovingBlock(poseStack, state.movingBlockRenderState, state.outlineColor);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    /** O estado de um efeito com modelo: a idade, para onde ele vai e o que mais o modelo pedir. */
    static class EffectState extends EntityRenderState {
        float yaw, pitch, hand = 1.0F;
        boolean vertical;
        /** Visto pelos olhos de quem o soltou. */
        boolean own;
    }

    /** Um modelo de poucas peças que se mexe pela idade. */
    abstract static class EffectModel extends Model<EffectState> {
        private final String name;

        EffectModel(EntityRendererProvider.Context context, String name, Function<Identifier, RenderType> type) {
            super(context.bakeLayer(JsonModels.location(name)), type);
            this.name = name;
        }

        final ModelPart part(String part) {
            return JsonModels.parts(this.root(), this.name).get(part);
        }

        /** Só estas peças aparecem nesta passada. */
        final EffectModel only(String... names) {
            Set<String> chosen = Set.of(names);
            JsonModels.parts(this.root(), this.name).forEach((part, model) -> model.skipDraw = !chosen.contains(part));
            return this;
        }
    }

    abstract static class EffectRenderer<T extends Entity> extends EntityRenderer<T, EffectState> {
        EffectRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public EffectState createRenderState() {
            return new EffectState();
        }

        @Override
        public void extractRenderState(T entity, EffectState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.yaw = entity.getYRot(partialTick);
            state.pitch = entity.getXRot(partialTick);
        }

        static void draw(EffectModel model, EffectState state, PoseStack poseStack, SubmitNodeCollector collector, RenderType type, float alpha) {
            collector.submitModel(model, state, poseStack, type, state.lightCoords, OverlayTexture.NO_OVERLAY, ARGB.white(alpha), null, state.outlineColor);
        }
    }

    /** A bola de gelo: o miolo firme e duas cascas translúcidas girando ao contrário. */
    /** Um cubo de veneno dentro de outro, virados para onde a bola vai. */
    static final class PoisonBallRenderer extends EffectRenderer<PoisonBall> {
        private static final Identifier TEXTURE = texture("poison_ball");

        private static final class Ball extends EffectModel {
            private final ModelPart inner = this.part("inner"), outer = this.part("outer");

            Ball(EntityRendererProvider.Context context) {
                super(context, "mowz_poison_ball", RenderTypes::entityTranslucent);
            }

            @Override
            public void setupAnim(EffectState state) {
                super.setupAnim(state);
                this.inner.xRot = this.outer.xRot = state.pitch + Mth.HALF_PI;
            }
        }

        private final EffectModel inner, outer;

        PoisonBallRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.inner = new Ball(context).only("inner");
            this.outer = new Ball(context).only("outer");
        }

        @Override
        public void extractRenderState(PoisonBall entity, EffectState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.pitch = entity.slope(partialTick);
        }

        @Override
        public void submit(EffectState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, -state.yaw);
            draw(this.inner, state, poseStack, collector, RenderTypes.entityTranslucent(TEXTURE), 1.0F);
            draw(this.outer, state, poseStack, collector, RenderTypes.entityTranslucent(TEXTURE), 0.6F);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    static final class IceBallRenderer extends EffectRenderer<IceBall> {
        private static final Identifier TEXTURE = texture("ice_ball");

        private static final class Ball extends EffectModel {
            private final ModelPart core = this.part("core"), body1 = this.part("body1"), body2 = this.part("body2");

            Ball(EntityRendererProvider.Context context) {
                super(context, "mowz_ice_ball", RenderTypes::entityTranslucent);
            }

            @Override
            public void setupAnim(EffectState state) {
                super.setupAnim(state);
                float turn = state.ageInTicks * 0.4F;
                this.body1.setRotation(0.0F, 0.0F, -turn);
                this.body2.setRotation(0.7854F, 0.7854F + turn, 0.7854F + turn);
                this.core.zRot = turn;
            }
        }

        private final EffectModel core, shell;

        IceBallRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.core = new Ball(context).only("core");
            this.shell = new Ball(context).only("body1", "body2");
        }

        @Override
        public void submit(EffectState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, -state.yaw);
            poseStack.translate(0.0F, -0.5F, 0.0F);
            draw(this.core, state, poseStack, collector, RenderTypes.entityTranslucent(TEXTURE), 1.0F);
            draw(this.shell, state, poseStack, collector, RenderTypes.entityTranslucent(TEXTURE), 0.65F);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    /** O machado do Wroughtnaut varrendo na frente de quem o usa. */
    static final class AxeRenderer extends EffectRenderer<AxeAttack> {
        private static final class Axe extends EffectModel {
            private final ModelPart base = this.part("axeBase"), handle = this.part("axeHandle");

            Axe(EntityRendererProvider.Context context) {
                super(context, "mowz_axe", RenderTypes::entityCutout);
            }

            @Override
            public void setupAnim(EffectState state) {
                super.setupAnim(state);
                float time = state.ageInTicks, span = state.vertical ? AxeAttack.SLAM : AxeAttack.SWING;
                // aparece no primeiro quinto do golpe e some no último
                float size = Math.max(1.0E-4F, (float) (1.0 / (1.0 + Math.exp(2.0F * (-time + span / 5.0F))) - 1.0 / (1.0 + Math.exp(2.0F * (-time + 4.0F * span / 5.0F)))));
                if (state.vertical) {
                    this.handle.yRot -= Mth.HALF_PI;
                    this.base.xRot += -2.0F + 2.0F * (float) Math.min(1.0, Math.pow(0.06 * time, 5.0));
                } else {
                    this.base.yRot += state.hand * (1.0F - 2.0F / (float) (1.0 + Math.exp(1.3F * (-time + span / 2.0F))));
                }
                this.base.xScale = this.base.yScale = this.base.zScale = size;
            }
        }

        private final Axe model;

        AxeRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.model = new Axe(context);
        }

        @Override
        public void extractRenderState(AxeAttack entity, EffectState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.vertical = entity.isVertical();
            LivingEntity caster = entity.caster();
            state.hand = caster instanceof Player player && player.getMainArm() == HumanoidArm.LEFT ? -1.0F : 1.0F;
            state.own = caster != null && caster == Minecraft.getInstance().getCameraEntity();
            if (caster != null) state.yaw = caster.getViewYRot(partialTick);
        }

        @Override
        public void submit(EffectState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, -state.yaw);
            draw(this.model, state, poseStack, collector, RenderTypes.entityCutout(texture("wroughtnaut")), 1.0F);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }
}
