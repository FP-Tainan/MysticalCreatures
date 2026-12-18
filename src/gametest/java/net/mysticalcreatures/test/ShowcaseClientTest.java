package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/**
 * Num gramado no céu (y 200): fotografa cada criatura parada (cada variante de textura lado a lado) e depois confere o
 * comportamento básico: a hostil vai para cima do jogador, a neutra só revida. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class ShowcaseClientTest implements FabricClientGameTest {
    private static final int Y = 200;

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
                ServerPlayer player = player(s);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            server.runCommand("tp @a 1 " + (Y + 1.6) + " -3.5 0 5");
            context.waitTicks(20);

            // ---- retratos: até três variantes lado a lado, mais longe quanto maior a criatura
            for (Kind kind : Kind.all()) {
                double back = 1.8 + Math.max(kind.width, kind.height) * 1.25;
                int shown = Math.min(3, kind.variants.size());
                for (int i = 0; i < shown; i++) {
                    double x = 1.0 + (i - (shown - 1) / 2.0) * (kind.width + 1.2);
                    server.runCommand("summon " + MysticalCreatures.MODID + ":" + kind.id + " " + x + " " + Y + " " + back + " {NoAI:1b,Variant:" + i + ",Rotation:[160f,0f],Tags:[\"vitrine\"]}");
                }
                context.waitTicks(12);
                context.takeScreenshot(kind.id);
                server.runOnServer(s -> {
                    List<Creature> all = new ArrayList<>();
                    for (var e : s.overworld().getAllEntities()) if (e instanceof Creature creature) all.add(creature);
                    all.forEach(Creature::discard);
                });
                context.waitTicks(4);
                // toda criatura tem tabela de drops
                check(server.computeOnServer(s -> s.reloadableRegistries().lookup().lookup(Registries.LOOT_TABLE)
                        .flatMap(r -> r.get(ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/" + kind.id)))).isPresent() ? null : "sem drops: " + kind.id));
            }

            // ---- comportamento
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 " + Y + " 0.5 0 0");
            server.runCommand("effect give @a minecraft:resistance infinite 4 true");
            Kind hostile = first(Kind.Temper.HOSTILE), neutral = first(Kind.Temper.NEUTRAL);
            if (hostile != null) {
                server.runOnServer(s -> spawn(s, hostile, 0.5, 8.5));
                context.waitTicks(60);
                check(server.computeOnServer(s -> find(s, hostile).getTarget() instanceof ServerPlayer ? null : hostile.id + " não foi para cima do jogador"));
                server.runOnServer(s -> find(s, hostile).discard());
            }
            if (neutral != null) {
                server.runOnServer(s -> spawn(s, neutral, 0.5, 8.5));
                context.waitTicks(60);
                check(server.computeOnServer(s -> find(s, neutral).getTarget() == null ? null : neutral.id + " atacou sem ser provocado"));
                server.runOnServer(s -> find(s, neutral).hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1.0F));
                context.waitTicks(20);
                check(server.computeOnServer(s -> find(s, neutral).getTarget() instanceof ServerPlayer ? null : neutral.id + " não revidou"));
                server.runOnServer(s -> find(s, neutral).discard());
            }
        }
    }

    private static Kind first(Kind.Temper temper) {
        for (Kind kind : Kind.all()) if (kind.temper == temper) return kind;
        return null;
    }

    private static void check(String problem) {
        if (problem != null) throw new AssertionError(problem);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static Creature spawn(MinecraftServer server, Kind kind, double x, double z) {
        ServerLevel level = server.overworld();
        Creature creature = kind.type().create(level, EntitySpawnReason.COMMAND);
        creature.snapTo(x, Y, z, 180.0F, 0.0F);
        level.addFreshEntity(creature);
        return creature;
    }

    private static Creature find(MinecraftServer server, Kind kind) {
        for (var entity : server.overworld().getAllEntities()) {
            if (entity instanceof Creature creature && creature.kind() == kind && creature.isAlive()) return creature;
        }
        throw new AssertionError("não achei " + kind.id);
    }
}
