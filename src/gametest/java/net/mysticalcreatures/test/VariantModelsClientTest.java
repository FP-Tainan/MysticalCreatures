package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.client.CreatureRenderer;
import net.mysticalcreatures.entity.Creature;

/**
 * Criaturas com um modelo por variante (kodama e gobs, como no original): cada variante, desenhada sozinha, sai com o
 * próprio modelo. Depois fotografa, lado a lado, todas as variantes delas e as criaturas que entraram na fatia 2.
 * Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class VariantModelsClientTest implements FabricClientGameTest {
    private static final int Y = 200;
    private static final List<String> PER_VARIANT = List.of("kodama", "goblin_runt");
    private static final List<String> PORTRAITS = List.of("kodama", "goblin_runt", "cherry_tree_ent", "shadow", "bogged_shadow", "goblin_engineeress");

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            var server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule spawn_mobs false");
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
            server.runCommand("tp @a 1 " + (Y + 1.6) + " -3.5 0 5");
            context.waitTicks(20);

            // ---- cada variante, sozinha na frente da câmera, é desenhada com o próprio modelo
            for (String id : PER_VARIANT) {
                Kind kind = Kind.byId(id);
                for (int i = 0; i < kind.variants.size(); i++) {
                    summon(server, kind, i, 1.0, 2.0);
                    context.waitTicks(6);
                    int variant = i;
                    check(context.computeOnClient(minecraft -> {
                        Creature creature = clientCreature(minecraft, kind);
                        if (creature == null) return id + ": a criatura não chegou ao cliente";
                        if (creature.getVariant() != variant) return id + ": chegou a variante " + creature.getVariant() + " em vez da " + variant;
                        CreatureRenderer renderer = (CreatureRenderer) minecraft.getEntityRenderDispatcher().getRenderer(creature);
                        return renderer.getModel() == renderer.modelFor(variant) ? null : id + ": a variante " + variant + " não foi desenhada com o próprio modelo";
                    }));
                    clear(server);
                    context.waitTicks(2);
                }
                check(context.computeOnClient(minecraft -> distinctModels(minecraft, kind)));
            }

            // ---- retratos: todas as variantes lado a lado
            for (String id : PORTRAITS) {
                Kind kind = Kind.byId(id);
                double back = 1.8 + Math.max(kind.width, kind.height) * 1.25 + kind.variants.size() * 0.4;
                int shown = kind.variants.size();
                for (int i = 0; i < shown; i++) {
                    double x = 1.0 + (i - (shown - 1) / 2.0) * (kind.width + 0.8);
                    summon(server, kind, i, x, back);
                }
                context.waitTicks(12);
                context.takeScreenshot("variantes_" + id);
                clear(server);
                context.waitTicks(4);
            }
        }
    }

    /** Variantes com modelos diferentes no arquivo têm modelos diferentes no renderizador. */
    private static String distinctModels(Minecraft minecraft, Kind kind) {
        // o renderizador é o do tipo: cria um indivíduo no cliente só para perguntar
        Creature probe = kind.type().create(minecraft.level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (probe == null) return kind.id + ": não deu para criar a criatura no cliente";
        CreatureRenderer renderer = (CreatureRenderer) minecraft.getEntityRenderDispatcher().getRenderer(probe);
        List<Object> seen = new ArrayList<>();
        for (int i = 0; i < kind.variants.size(); i++) {
            Object model = renderer.modelFor(i);
            if (seen.contains(model)) return kind.id + ": a variante " + i + " repete o modelo de outra";
            seen.add(model);
        }
        return null;
    }

    private static void summon(TestServerContext server, Kind kind, int variant, double x, double z) {
        server.runCommand("summon " + MysticalCreatures.MODID + ":" + kind.id + " " + x + " " + Y + " " + z + " {NoAI:1b,NoGravity:1b,Variant:" + variant + ",Rotation:[160f,0f]}");
    }

    private static void clear(TestServerContext server) {
        server.runOnServer(s -> {
            List<Creature> all = new ArrayList<>();
            for (var e : s.overworld().getAllEntities()) if (e instanceof Creature creature) all.add(creature);
            all.forEach(Creature::discard);
        });
    }

    private static Creature clientCreature(Minecraft minecraft, Kind kind) {
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof Creature creature && creature.kind() == kind) return creature;
        }
        return null;
    }

    private static void check(String problem) {
        if (problem != null) throw new AssertionError(problem);
    }
}
