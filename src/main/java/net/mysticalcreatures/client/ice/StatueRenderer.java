package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.StoneStatue;
import net.mysticalcreatures.entity.ice.Hydra;
import net.mysticalcreatures.entity.ice.Troll;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** A estátua: a própria criatura, parada, com o corpo pintado de pedra e as rachaduras da picareta por cima. */
final class StatueRenderer extends EntityRenderer<StoneStatue, StatueRenderer.State> {
    private static final Identifier STONE = Identifier.withDefaultNamespace("textures/block/stone.png");
    private static final Set<Identifier> CARVED = new HashSet<>();
    private final EntityRenderDispatcher dispatcher;

    StatueRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.dispatcher = context.getEntityRenderDispatcher();
    }

    static final class State extends EntityRenderState {
        @Nullable LivingEntityRenderState captive;
        @Nullable Identifier stone;
        int cracks;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(StoneStatue statue, float partialTick) {
        return super.getBoundingBoxForCulling(statue, partialTick).inflate(2.0);
    }

    @Override
    public void extractRenderState(StoneStatue statue, State state, float partialTick) {
        super.extractRenderState(statue, state, partialTick);
        state.cracks = statue.cracks();
        state.captive = null;
        Entity captive = statue.captive();
        if (captive == null || !(this.dispatcher.extractEntity(captive, 1.0F) instanceof LivingEntityRenderState body)) return;
        body.lightCoords = state.lightCoords;
        body.nameTag = null;
        body.isInvisible = false;
        body.hasRedOverlay = false;
        state.captive = body;
        // o troll e a hidra têm a textura deles de pedra
        state.stone = captive instanceof Hydra ? IceRenderers.texture("hydra_stone") : captive instanceof Troll troll ? IceRenderers.texture("troll_" + Troll.BREEDS.get(Math.floorMod(troll.getVariant(), Troll.BREEDS.size())) + "_stone") : null;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.captive != null && this.dispatcher.getRenderer(state.captive) instanceof LivingEntityRenderer renderer) {
            Identifier stone = state.stone != null ? state.stone : carved(renderer.getTextureLocation(state.captive));
            renderer.submit(state.captive, poseStack, new Mason(collector, RenderTypes.entityCutout(stone), state.cracks), camera);
        }
        super.submit(state, poseStack, collector, camera);
    }

    /** A textura dela em pedra: os mesmos recortes, com o bloco de pedra no lugar das cores. */
    private static Identifier carved(Identifier texture) {
        Identifier id = MysticalCreatures.id("stone/" + texture.getNamespace() + "/" + texture.getPath());
        if (CARVED.add(id)) Minecraft.getInstance().getTextureManager().registerProvider(id, new Carver(texture));
        return id;
    }

    private static final class Carver extends TextureProvider2d {
        private final Identifier texture;

        Carver(Identifier texture) {
            this.texture = texture;
        }

        @Override
        public TextureContents prepareState(ResourceManager resources, Identifier id) throws IOException {
            NativeImage body;
            try {
                body = TextureContents.load(resources, this.texture).image();
            } catch (IOException missing) {
                // a pele de um jogador vem da rede, e não dos recursos
                body = new NativeImage(64, 64, true);
                body.fillRect(0, 0, 64, 64, -1);
            }
            try (NativeImage stone = TextureContents.load(resources, STONE).image()) {
                for (int x = 0; x < body.getWidth(); x++) {
                    for (int y = 0; y < body.getHeight(); y++) {
                        if (ARGB.alpha(body.getPixel(x, y)) > 25) body.setPixel(x, y, ARGB.opaque(stone.getPixel(x % stone.getWidth(), y % stone.getHeight())));
                        else body.setPixel(x, y, 0);
                    }
                }
            }
            return new TextureContents(body, null);
        }
    }

    /** Fica só com o corpo, o primeiro modelo que a criatura desenha (e as cabeças da hidra), e troca a tinta dele; roupas, itens e brilhos não viram pedra. */
    private static final class Mason implements SubmitNodeCollector {
        private final SubmitNodeCollector real;
        private final RenderType stone;
        private final int cracks;
        @Nullable
        private Model<?> last;

        Mason(SubmitNodeCollector real, RenderType stone, int cracks) {
            this.real = real;
            this.stone = stone;
            this.cracks = cracks;
        }

        @Override
        public OrderedSubmitNodeCollector order(int order) {
            return this;
        }

        @Override
        public <S> void submitModel(Model<? super S> model, S state, PoseStack poseStack, RenderType type, int light, int overlay, int tint, @Nullable UvMapping uv, int outline) {
            // o brilho dos olhos vem com a mesma cabeça outra vez
            if (this.last != null && (model == this.last || !(model instanceof HydraHeadModel))) return;
            this.last = model;
            this.real.submitModel(model, state, poseStack, this.stone, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, -1, null, outline);
            if (this.cracks > 0) this.real.order(1).submitCrumblingOverlay(model, state, poseStack, this.stone, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, -1,
                    new ModelFeatureRenderer.CrumblingOverlay(Math.min(this.cracks, 10) - 1, poseStack.last().copy()));
        }

        @Override
        public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {}

        @Override
        public void submitNameTag(PoseStack poseStack, @Nullable Vec3 at, int offset, Component name, boolean seeThrough, int light, CameraRenderState camera) {}

        @Override
        public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline) {}

        @Override
        public void submitTextBackground(PoseStack poseStack, float x0, float y0, float x1, float y1, int color, Font.DisplayMode mode, int light) {}

        @Override
        public void submitFlame(PoseStack poseStack, EntityRenderState state, Quaternionf rotation) {}

        @Override
        public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leash) {}

        @Override
        public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack poseStack, RenderType type, int light, int overlay, int tint, ModelFeatureRenderer.CrumblingOverlay crumbling) {}

        @Override
        public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState block, int outline) {}

        @Override
        public void submitBlockModel(PoseStack poseStack, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) {}

        @Override
        public void submitBreakingBlockModel(PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean translucent) {}

        @Override
        public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType type, int color, float width, boolean afterTerrain) {}

        @Override
        public void submitItem(PoseStack poseStack, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, ItemQuads quads, ItemStackRenderState.FoilType foil) {}

        @Override
        public void submitCustomGeometry(PoseStack poseStack, RenderType type, CustomGeometryRenderer geometry) {}

        @Override
        public void submitQuadParticleGroup(QuadParticleRenderState particles) {}

        @Override
        public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {}
    }
}
