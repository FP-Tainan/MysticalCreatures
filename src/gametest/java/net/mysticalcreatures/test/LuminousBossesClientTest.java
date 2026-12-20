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
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/**
 * As feras da fatia 6 no cliente: o pisão e a invocação da fornalha, o machado e a pancada lenta do headsman, do
 * espantalho e dos executores, a concha e a volta do hermit king, o feitiço e o capuz do feiticeiro, e os brilhos.
 * Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class LuminousBossesClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    private record Pose(String id, Creature.Action action, int ticks) {}

    private static final List<Pose> POSES = List.of(
            new Pose("the_furnace", Creature.Action.ATTACK, 30),
            new Pose("soul_furnace", Creature.Action.SPAWN, 20),
            new Pose("horseless_headsman", Creature.Action.ATTACK, 18),
            new Pose("scarecrow", Creature.Action.SLAM, 25),
            new Pose("piglin_executioner", Creature.Action.SLAM, 25),
            new Pose("basalt_executioner", Creature.Action.ATTACK, 18),
            new Pose("hermit_king", Creature.Action.HIDE, 18),
            new Pose("golden_hermit_king", Creature.Action.REVEAL, 6),
            new Pose("witch_doctor", Creature.Action.HOOD, 10),
            new Pose("woodland_witch_doctor", Creature.Action.CAST, 4));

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
            server.runCommand("tp @a 1 " + (Y + 2.5) + " -5.5 0 15");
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
                context.takeScreenshot("luminous6_" + pose.id + "_" + pose.action.name().toLowerCase(java.util.Locale.ROOT));
                server.runOnServer(s -> creatures(s.overworld()).forEach(Creature::discard));
                context.waitTicks(3);
            }

            // de noite, para ver os brilhos: fornalha acesa e apagada, embers, headsman, espantalho, lacaios, feiticeiros e o executor de basalto
            server.runCommand("time set midnight");
            String[][] row = {{"the_furnace", "0"}, {"the_furnace", "1"}, {"soul_furnace", "0"}, {"ember", "0"}, {"soul_ember", "0"}, {"horseless_headsman", "0"},
                    {"scarecrow", "0"}, {"pumpkin_minion", "0"}, {"scarecrow_minion", "0"}, {"witch_doctor", "0"}, {"woodland_witch_doctor", "0"}, {"basalt_executioner", "0"}};
            for (int i = 0; i < row.length; i++) {
                String skin = row[i][1];
                double x = -8.5 + i * 1.6;
                server.runCommand("summon " + MysticalCreatures.MODID + ":" + row[i][0] + " " + x + " " + Y + " 4 {NoAI:1b,Rotation:[180f,0f]}");
                if (!skin.equals("0")) {
                    context.waitTicks(2);
                    server.runOnServer(s -> creatures(s.overworld()).forEach(c -> {
                        if (c.kind().id.equals("the_furnace") && Math.abs(c.getX() - x) < 0.1) c.setSkin(Integer.parseInt(skin));
                    }));
                }
            }
            server.runCommand("tp @a 1 " + (Y + 3.5) + " -7.5 0 15");
            context.waitTicks(20);
            int out = context.computeOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.getSkin() == 1) return 1;
                }
                return 0;
            });
            if (out != 1) throw new AssertionError("o cliente não vê a fornalha apagada");
            context.takeScreenshot("luminous6_brilhos_de_noite");
            server.runCommand("time set noon");
            context.waitTicks(5);
            context.takeScreenshot("luminous6_brilhos_de_dia");
            server.runOnServer(s -> creatures(s.overworld()).forEach(Creature::discard));

            // os dois feitiços parados no ar
            server.runCommand("tp @a 1 " + (Y + 2.5) + " -5.5 0 15");
            String[][] spells = {{"SPELL", "popped_chorus_fruit"}, {"GREEN_SPELL", "slime_ball"}};
            for (int i = 0; i < spells.length; i++) {
                server.runCommand("summon " + MysticalCreatures.MODID + ":beast_ball " + (i + 0.5) + " " + (Y + 1.5) + " 1 {NoGravity:1b,BallType:\"" + spells[i][0]
                        + "\",Item:{id:\"minecraft:" + spells[i][1] + "\",count:1}}");
            }
            context.waitTicks(5);
            context.takeScreenshot("luminous6_feiticos");
        }
    }

    private static List<Creature> creatures(ServerLevel level) {
        List<Creature> all = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
        return all;
    }
}
