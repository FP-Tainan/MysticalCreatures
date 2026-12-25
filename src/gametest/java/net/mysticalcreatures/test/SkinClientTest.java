package net.mysticalcreatures.test;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderState;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.entity.Creature;

/**
 * A textura de cada criatura serve no modelo dela. O ent dourado vestia a textura do troféu, de 64x64, num modelo de
 * 128x128: o desenho caía nos lugares errados e ele parecia quebrado. Aqui cada variante passa pelo desenhista de
 * verdade, e as faces do modelo são medidas contra o tamanho da textura: um ponto do modelo tem de valer ao menos um
 * ponto da textura, e o mesmo tanto na largura e na altura. Depois, a foto dos três ents e das feras que brilham no escuro.
 */
public class SkinClientTest implements FabricClientGameTest {
    private static final int Y = 200;
    private static final List<String> ENTS = List.of("tree_ent", "gilded_ent", "cherry_tree_ent");
    private static final List<List<String>> GLOWING = List.of(ENTS, List.of("yeti", "arid_yeti", "mummy", "red_mummy"),
            List.of("bone_stalker", "bogged_bone_stalker"), List.of("bogged_shadow", "vile_gator", "frigid_gator"));

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();

            List<String> wrong = context.computeOnClient(SkinClientTest::misfits);
            wrong.forEach(line -> System.out.println("TEXTURA " + line));
            if (!wrong.isEmpty()) throw new AssertionError(wrong.size() + " texturas não servem no modelo: " + String.join("; ", wrong));

            server.runCommand("time set noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule advance_time false");
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int x = -24; x <= 24; x++) {
                    for (int z = -24; z <= 24; z++) level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            });
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            server.runCommand("tp @a 0 " + (Y + 2) + " -6 0 5");
            context.waitTicks(20);

            row(context, server, ENTS);
            context.takeScreenshot("skin_ents_dia");
            clear(server);

            server.runCommand("time set midnight");
            context.waitTicks(10);
            for (int i = 0; i < GLOWING.size(); i++) {
                row(context, server, GLOWING.get(i));
                context.takeScreenshot("skin_brilho_" + (i + 1));
                clear(server);
            }
        }
    }

    private static void row(ClientGameTestContext context, TestServerContext server, List<String> ids) {
        for (int i = 0; i < ids.size(); i++) {
            double x = (i - (ids.size() - 1) / 2.0) * 3.5;
            server.runCommand("summon " + MysticalCreatures.MODID + ":" + ids.get(i) + " " + x + " " + Y + " 2.5 {NoAI:1b,Rotation:[180f,0f]}");
        }
        context.waitTicks(10);
    }

    private static void clear(TestServerContext server) {
        server.runOnServer(s -> {
            List<Entity> all = new ArrayList<>();
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof Creature) all.add(entity);
            all.forEach(Entity::discard);
        });
    }

    /** As texturas que não servem no modelo com que são desenhadas, e os brilhos que faltam ou têm outra forma. */
    private static List<String> misfits(Minecraft minecraft) {
        TreeSet<String> wrong = new TreeSet<>();
        Map<Identifier, int[]> sizes = new HashMap<>();
        int seen = 0, ids = 0;
        for (Kind kind : Kind.all()) {
            if (!(kind.type().create(minecraft.level, EntitySpawnReason.LOAD) instanceof Creature creature)) continue;
            // fora do mundo ela nasce sem número, e o desenhista pergunta por ele
            creature.setId(1_000_000 + ids++);
            if (!(minecraft.getEntityRenderDispatcher().getRenderer(creature) instanceof CreatureRenderer renderer)) continue;
            for (int variant = 0; variant < kind.variants.size(); variant++) {
                creature.setVariant(variant);
                CreatureRenderState state = renderer.createRenderState();
                renderer.extractRenderState(creature, state, 0.0F);
                float[] texels = texels(renderer.modelOf(state));
                if (texels == null) continue;
                Identifier texture = renderer.getTextureLocation(state);
                String who = kind.id + " (" + texture.getPath().replace("textures/entity/", "") + ")";
                int[] size = sizes.computeIfAbsent(texture, id -> size(minecraft, id));
                if (size == null) {
                    wrong.add(who + ": a textura não existe");
                    continue;
                }
                seen++;
                float wide = size[0] * texels[0], tall = size[1] * texels[1];
                if (wide < 0.9F || tall < 0.9F || Math.abs(wide / tall - 1.0F) > 0.1F) {
                    wrong.add(String.format(Locale.ROOT, "%s: %dx%d dá %.2f por %.2f pontos de textura a cada ponto do modelo", who, size[0], size[1], wide, tall));
                }
                if (state.glow == null) continue;
                int[] glow = sizes.computeIfAbsent(state.glow, id -> size(minecraft, id));
                if (glow == null) wrong.add(who + ": o brilho não existe");
                else if (glow[0] * size[1] != glow[1] * size[0]) wrong.add(who + ": o brilho é " + glow[0] + "x" + glow[1] + ", a textura " + size[0] + "x" + size[1]);
            }
        }
        System.out.println("TEXTURAS conferidas: " + seen);
        if (seen < 400) wrong.add("só " + seen + " texturas conferidas");
        return List.copyOf(wrong);
    }

    /** Quanto da largura e da altura da textura cabe em um ponto do modelo (o do meio entre todas as faces); nulo = modelo sem faces. */
    private static float[] texels(EntityModel<?> model) {
        List<Float> wide = new ArrayList<>(), tall = new ArrayList<>();
        model.root().visit(new PoseStack(), (pose, path, index, cube) -> {
            for (ModelPart.Polygon polygon : cube.polygons) {
                ModelPart.Vertex[] corners = polygon.vertices();
                for (int i = 0; i < corners.length; i++) {
                    ModelPart.Vertex a = corners[i], b = corners[(i + 1) % corners.length];
                    float length = (float) Math.sqrt((a.x() - b.x()) * (a.x() - b.x()) + (a.y() - b.y()) * (a.y() - b.y()) + (a.z() - b.z()) * (a.z() - b.z()));
                    // as arestas curtas e as de cubos inchados mentem sobre a medida
                    if (length < 1.99F) continue;
                    float du = Math.abs(a.u() - b.u()), dv = Math.abs(a.v() - b.v());
                    if (du > 1.0E-5F && dv < 1.0E-5F) wide.add(du / length);
                    else if (dv > 1.0E-5F && du < 1.0E-5F) tall.add(dv / length);
                }
            }
        });
        if (wide.isEmpty() || tall.isEmpty()) return null;
        wide.sort(null);
        tall.sort(null);
        return new float[] {wide.get(wide.size() / 2), tall.get(tall.size() / 2)};
    }

    private static int[] size(Minecraft minecraft, Identifier texture) {
        try (InputStream in = minecraft.getResourceManager().open(texture); NativeImage image = NativeImage.read(in)) {
            return new int[] {image.getWidth(), image.getHeight()};
        } catch (IOException e) {
            return null;
        }
    }
}
