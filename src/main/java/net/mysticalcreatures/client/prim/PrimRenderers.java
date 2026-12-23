package net.mysticalcreatures.client.prim;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.FallingBlockRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.JsonModels;
import net.mysticalcreatures.client.MysticalCreaturesClient;
import net.mysticalcreatures.entity.prim.GroveSprite;
import net.mysticalcreatures.entity.prim.PrimCreature;
import net.mysticalcreatures.entity.prim.PrimEntities;
import net.mysticalcreatures.entity.prim.PrimLook;
import net.mysticalcreatures.entity.prim.SmallTnt;
import net.mysticalcreatures.entity.prim.ThrownGround;
import net.mysticalcreatures.entity.prim.TreasureSlime;
import net.mysticalcreatures.item.PrimItems;
import org.jspecify.annotations.Nullable;

/** O desenho das criaturas do Primitive Mobs, do que elas lançam e as cores que saem das texturas das árvores e dos itens. */
public final class PrimRenderers {
    private PrimRenderers() {}

    public static void register(MysticalCreaturesClient.Registrar r) {
        for (String name : new String[] {"troll", "juggernaut", "goblin", "tome", "filch_lizard", "harpy", "lily_lurker", "mimic", "merchant", "void_eye", "sheepman", "slime", "spewer", "spewer_lava", "grove", "grove_leaves", "miner",
                "creeper", "creeper_charge", "spider", "skeleton", "skeleton_armor", "skeleton_leggings", "empty"}) {
            r.layer(JsonModels.location("prim_" + name), () -> JsonModels.layer("prim_" + name));
        }
        // as sombras são as dos originais
        kind(r, "trollager", 2.35F, "troll", PrimModels.Troll::new);
        kind(r, "primitive_goblin", 0.5F, "goblin", PrimModels.Goblin::new);
        kind(r, "harpy", 0.5F, "harpy", PrimModels.Harpy::new);
        kind(r, "brain_slime", 0.25F, "slime", root -> new PrimModels.Slime(root, false, true));
        kind(r, "treasure_slime", 0.25F, "slime", root -> new PrimModels.Slime(root, false, false));
        kind(r, "flame_spewer", 0.5F, "spewer", root -> new PrimModels.Spewer(root, true));
        kind(r, "haunted_tool", 0.2F, "empty", PrimModels.Empty::new);
        kind(r, "bewitched_tome", 0.4F, "tome", PrimModels.Tome::new);
        kind(r, "lily_lurker", 0.5F, "lily_lurker", PrimModels.Lurker::new);
        kind(r, "primitive_mimic", 0.45F, "mimic", PrimModels.Mimic::new);
        kind(r, "blazing_juggernaut", 0.5F, "juggernaut", PrimModels.Juggernaut::new);
        kind(r, "void_eye", 0.5F, "void_eye", root -> new PrimModels.VoidEye(root, false));
        kind(r, "mother_spider", 0.3F, "spider", PrimModels.Spider::new);
        kind(r, "baby_spider", 0.3F, "spider", PrimModels.Spider::new);
        for (String creeper : new String[] {"rocket_creeper", "festive_creeper", "support_creeper"}) kind(r, creeper, 0.5F, "creeper", PrimModels.Creeper::new);
        kind(r, "skeleton_warrior", 0.5F, "skeleton", PrimModels.Skeleton::new);
        kind(r, "lost_miner", 0.5F, "miner", PrimModels.Miner::new);
        kind(r, "traveling_merchant", 0.5F, "merchant", PrimModels.Merchant::new);
        kind(r, "sheepman", 0.5F, "sheepman", root -> new PrimModels.Sheepman(root, false));
        kind(r, "filch_lizard", 0.4F, "filch_lizard", PrimModels.Lizard::new);
        kind(r, "grovesprite", 0.3F, "grove", PrimModels.Sprite::new);

        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PrimEntities.THROWN_GROUND, GroundRenderer::new);
        // o cuspe é só fogo: o original também não desenha a bola
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PrimEntities.FLAME_SPIT, NoopRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PrimEntities.SMALL_TNT, SmallTntRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, PrimEntities.PET_EGG, ThrownItemRenderer::new);

        GroveSprite.colors = new Colors();
        TreasureSlime.itemColor = PrimRenderers::itemColor;
        Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE, MysticalCreatures.id("wonder_sap"), SapTint.CODEC);
    }

    private static void kind(MysticalCreaturesClient.Registrar r, String id, float shadow, String model, Function<ModelPart, ? extends EntityModel<CreatureRenderState>> factory) {
        r.kind(id, shadow, JsonModels.location("prim_" + model), factory);
    }

    // ---------------------------------------------------------------- o corpo

    /** Preenche o que a criatura conta ao desenho: a textura, os itens e o bloco que ela segura. */
    public static void extract(PrimCreature entity, CreatureRenderState state, ItemModelResolver items, float partialTick) {
        PrimLook look = state.prim;
        entity.look(look, partialTick);
        Kind.Prim prim = entity.kind().prim;
        if (prim == Kind.Prim.MIMIC) state.texture = chest();
        look.sitting = entity.isPassenger();
        if (look.bright) state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        for (ItemStackRenderState item : state.boneItems.values()) item.clear();
        if (look.block != null && (prim != Kind.Prim.LILY_LURKER || look.disguised)) look.items.put("block", new ItemStack(look.block.getBlock()));
        look.items.forEach((place, stack) -> items.updateForLiving(state.boneItems.computeIfAbsent(place, key -> new ItemStackRenderState()), stack, PrimLayer.context(prim, place), entity));
    }

    /** O mímico se passa pelo baú do jogo, e pelo de presente na semana do Natal. */
    private static Identifier chest() {
        LocalDate today = LocalDate.now();
        boolean christmas = today.getMonthValue() == 12 && today.getDayOfMonth() >= 24 && today.getDayOfMonth() <= 26;
        return Identifier.withDefaultNamespace(christmas ? "textures/entity/chest/christmas.png" : "textures/entity/chest/normal.png");
    }

    public static void scale(Kind.Prim prim, CreatureRenderState state, PoseStack pose) {
        PrimLook look = state.prim;
        switch (prim) {
            case TROLLAGER -> pose.scale(2.0F, 2.0F, 2.0F);
            case LOST_MINER, MERCHANT, SHEEPMAN -> pose.scale(0.9375F, 0.9375F, 0.9375F);
            case GROVE_SPRITE -> pose.translate(0.0F, 0.9F, 0.0F);
            case LILY_LURKER -> {
                if (look.disguised) pose.translate(0.0F, -0.24F, 0.0F);
            }
            case TOME -> {
                pose.translate(0.0F, (Mth.sin(state.ageInTicks * 0.18F) + 0.5F) * 0.3F - 0.8F, 0.0F);
                pose.rotateDegrees(Axis.XP, -30.0F);
            }
            default -> {
                if (look.pitch != 0.0F) pose.rotateDegrees(Axis.XP, -look.pitch);
                if (look.width != 1.0F || look.tall != 1.0F) pose.scale(look.width, look.tall, look.width);
            }
        }
    }

    /** O branco com que o creeper pisca antes de explodir. */
    public static float flash(PrimLook look) {
        return (int) (look.swelling * 10.0F) % 2 == 0 ? 0.0F : Math.clamp(look.swelling, 0.5F, 1.0F);
    }

    /** O raio do olho do vazio: o do guardião, na textura dele, fraco enquanto ele não vê a presa. */
    public static void beam(CreatureRenderState state, PoseStack pose, SubmitNodeCollector collector) {
        PrimLook look = state.prim;
        if (look.beam == null) return;
        float length = (float) look.beam.length() + 1.0F, time = state.ageInTicks, heat = look.charge * look.charge;
        Vec3 way = look.beam.normalize();
        int color = ARGB.color(255, 64 + (int) (heat * 191.0F), 32 + (int) (heat * 191.0F), 128 - (int) (heat * 64.0F));
        float turn = time * -0.075F, low = -1.0F + time * 0.5F % 1.0F, high = low + length * 2.5F, cap = Mth.floor(time) % 2 == 0 ? 0.5F : 0.0F;
        pose.pushPose();
        pose.translate(0.0F, state.eyeHeight, 0.0F);
        pose.rotateDegrees(Axis.YP, 90.0F - (float) Math.toDegrees(Math.atan2(way.z, way.x)));
        pose.rotateDegrees(Axis.XP, (float) Math.toDegrees(Math.acos(way.y)));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(MysticalCreatures.id("textures/entity/prim/void_eye_beam" + (look.sees ? "" : "_weak") + ".png")), (at, buffer) -> {
            for (int side = 0; side < 2; side++) {
                float x = Mth.cos(turn + side * Mth.HALF_PI) * 0.2F, z = Mth.sin(turn + side * Mth.HALF_PI) * 0.2F;
                vertex(buffer, at, -x, length, -z, color, 0.4999F, high);
                vertex(buffer, at, -x, 0.0F, -z, color, 0.4999F, low);
                vertex(buffer, at, x, 0.0F, z, color, 0.0F, low);
                vertex(buffer, at, x, length, z, color, 0.0F, high);
            }
            float[][] corners = {{0.75F, 0.5F, 0.5F}, {0.25F, 1.0F, 0.5F}, {1.75F, 1.0F, 0.0F}, {1.25F, 0.5F, 0.0F}};
            for (float[] corner : corners) vertex(buffer, at, Mth.cos(turn + corner[0] * Mth.PI) * 0.282F, length, Mth.sin(turn + corner[0] * Mth.PI) * 0.282F, color, corner[1], cap + corner[2]);
        });
        pose.popPose();
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, int color, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    // ---------------------------------------------------------------- o que elas lançam

    /** O chão que o troll arrancou, no ar. */
    static final class GroundRenderer extends EntityRenderer<ThrownGround, FallingBlockRenderState> {
        GroundRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.25F;
        }

        @Override
        public FallingBlockRenderState createRenderState() {
            return new FallingBlockRenderState();
        }

        @Override
        public void extractRenderState(ThrownGround entity, FallingBlockRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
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
        public void submit(FallingBlockRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (state.movingBlockRenderState.blockState.getRenderShape() == RenderShape.MODEL) {
                poseStack.pushPose();
                poseStack.translate(-0.5F, 0.0F, -0.5F);
                collector.submitMovingBlock(poseStack, state.movingBlockRenderState, state.outlineColor);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    /** A dinamite do creeper festeiro, com metade do tamanho. */
    static final class SmallTntRenderer extends EntityRenderer<SmallTnt, SmallTntRenderer.State> {
        static final class State extends EntityRenderState {
            final BlockModelRenderState block = new BlockModelRenderState();
            float fuse;
        }

        private final BlockModelResolver resolver;

        SmallTntRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.25F;
            this.resolver = context.getBlockModelResolver();
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(SmallTnt entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            state.fuse = entity.fuse() - partialTick + 1.0F;
            this.resolver.update(state.block, Blocks.TNT.defaultBlockState(), TntRenderer.BLOCK_DISPLAY_CONTEXT);
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            float size = 0.5F * (state.fuse < 10.0F ? 1.0F + TntRenderer.getSwellAmount(state.fuse) : 1.0F);
            poseStack.pushPose();
            poseStack.scale(size, size, size);
            poseStack.translate(-0.5F, 0.0F, -0.5F);
            if (!state.block.isEmpty()) TntMinecartRenderer.submitWhiteSolidBlock(state.block, poseStack, collector, state.lightCoords, TntRenderer.isLit(state.fuse), state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    // ---------------------------------------------------------------- as cores que saem das texturas

    private static final Map<Identifier, Integer> AVERAGES = new HashMap<>();

    /** A cor média de uma textura, sem contar o que é transparente; -1 se não der para ler. */
    private static int average(TextureAtlasSprite sprite) {
        return AVERAGES.computeIfAbsent(sprite.contents().name(), name -> {
            Identifier file = name.withPath(path -> "textures/" + path + ".png");
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(file); NativeImage image = NativeImage.read(in)) {
                long red = 0, green = 0, blue = 0, count = 0;
                for (int pixel : image.getPixels()) {
                    if (ARGB.alpha(pixel) < 128) continue;
                    red += ARGB.red(pixel);
                    green += ARGB.green(pixel);
                    blue += ARGB.blue(pixel);
                    count++;
                }
                return count == 0 ? -1 : ARGB.color((int) (red / count), (int) (green / count), (int) (blue / count));
            } catch (IOException e) {
                return -1;
            }
        });
    }

    private static int itemColor(ItemStack stack) {
        ItemStackRenderState state = new ItemStackRenderState();
        Minecraft game = Minecraft.getInstance();
        game.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GROUND, game.level, null, 0);
        net.minecraft.client.resources.model.sprite.Material.Baked material = state.pickParticleMaterial(RandomSource.create(0L));
        return material == null ? 0xFFFFFF : average(material.sprite()) & 0xFFFFFF;
    }

    private static final class Colors implements GroveSprite.TreeColors {
        private static BlockStateModel model(BlockState state) {
            return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        }

        @Override
        public int bark(BlockState log) {
            int color = average(model(log).particleMaterial().sprite());
            return color == -1 ? 0xFF463B2E : color;
        }

        @Override
        public int core(BlockState log) {
            List<BlockStateModelPart> parts = new ArrayList<>();
            model(log).collectParts(RandomSource.create(0L), parts);
            for (BlockStateModelPart part : parts) {
                for (net.minecraft.client.resources.model.geometry.BakedQuad quad : part.getQuads(Direction.UP)) {
                    int color = average(quad.materialInfo().sprite());
                    if (color != -1) return color;
                }
            }
            return 0xFF987E62;
        }

        @Override
        public int leaves(BlockState leaves, Level level, BlockPos pos) {
            int color = average(model(leaves).particleMaterial().sprite());
            if (color == -1) return 0xFF4F9226;
            BlockTintSource tint = Minecraft.getInstance().getBlockColors().getTintSource(leaves, 0);
            if (tint == null) return color;
            return ARGB.multiply(color, ARGB.opaque(level instanceof ClientLevel client ? tint.colorInWorld(leaves, client, pos) : tint.color(leaves)));
        }
    }

    /** A seiva tem a cor do cerne da árvore de onde saiu. */
    record SapTint() implements ItemTintSource {
        static final MapCodec<SapTint> CODEC = MapCodec.unit(new SapTint());

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
            Block log = stack.get(PrimItems.SAP_LOG);
            return log == null || GroveSprite.colors == null ? 0xFF987E62 : GroveSprite.colors.core(log.defaultBlockState());
        }

        @Override
        public MapCodec<SapTint> type() {
            return CODEC;
        }
    }
}
