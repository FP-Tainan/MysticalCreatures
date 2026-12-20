package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/**
 * Animações de ação que vieram do The Orcs: o rugido, o tiro leve e o pesado do batedor e o arremesso do xamã, cada
 * uma tocada pelo tempo dela. Confere que a ação chega ao cliente e fotografa cada orc no meio dela, mais o lacaio
 * dos lordes com o brilho do original. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class ActionsClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    private record Pose(String id, Creature.Action action, int ticks) {}

    private static final List<Pose> POSES = List.of(
            new Pose("orc_grunt", Creature.Action.ROAR, 25),
            new Pose("orc_warlord", Creature.Action.ROAR, 30),
            new Pose("orc_ranger", Creature.Action.SHOOT, 14),
            new Pose("orc_ranger", Creature.Action.HEAVY_SHOOT, 40),
            new Pose("orc_shaman", Creature.Action.THROW, 36),
            new Pose("orc_grunt", Creature.Action.ATTACK, 8));

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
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

            for (Pose pose : POSES) {
                server.runCommand("summon " + MysticalCreatures.MODID + ":" + pose.id + " 1 " + Y + " 2.5 {NoAI:1b,Rotation:[160f,0f]}");
                context.waitTicks(4);
                server.runOnServer(s -> creatures(s.overworld()).forEach(c -> c.setAction(pose.action)));
                context.waitTicks(pose.ticks);
                String seen = context.computeOnClient(minecraft -> {
                    for (Entity entity : minecraft.level.entitiesForRendering()) {
                        if (entity instanceof Creature creature) return creature.action().name();
                    }
                    return "nenhuma criatura";
                });
                if (!seen.equals(pose.action.name())) throw new AssertionError(pose.id + ": o cliente viu " + seen + " em vez de " + pose.action);
                context.takeScreenshot("acao_" + pose.id + "_" + pose.action.name().toLowerCase(java.util.Locale.ROOT));
                server.runOnServer(s -> creatures(s.overworld()).forEach(Creature::discard));
                context.waitTicks(3);
            }

            // o lacaio dos lordes, com o brilho do demônio, ao lado do demônio
            server.runCommand("summon " + MysticalCreatures.MODID + ":demon 0 " + Y + " 2.5 {NoAI:1b,Rotation:[160f,0f]}");
            server.runCommand("summon " + MysticalCreatures.MODID + ":demon_minion 2 " + Y + " 2.5 {NoAI:1b,Rotation:[160f,0f]}");
            server.runCommand("time set midnight");
            context.waitTicks(10);
            context.takeScreenshot("lacaio_com_brilho");
        }
    }

    private static List<Creature> creatures(ServerLevel level) {
        List<Creature> all = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
        return all;
    }
}
