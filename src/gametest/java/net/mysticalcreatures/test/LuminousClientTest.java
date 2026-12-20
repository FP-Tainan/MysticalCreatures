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
import net.mysticalcreatures.entity.BeastBall;
import net.mysticalcreatures.entity.Creature;

/**
 * As feras do Luminous Beasts no cliente: os golpes sorteados e a pancada do yeti, a troca da múmia, os golpes do
 * stalker (o do pântano com o modelo próprio), do crocodilo e da Sombra, a cara de fôlego do yeti, as quatro maldições
 * da múmia, a morte segurada no lugar da queda de lado e as três bolas. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class LuminousClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    private record Pose(String id, Creature.Action action, int ticks) {}

    private static final List<Pose> POSES = List.of(
            new Pose("yeti", Creature.Action.ATTACK2, 10),
            new Pose("arid_yeti", Creature.Action.ATTACK, 14),
            new Pose("tree_ent", Creature.Action.ATTACK3, 8),
            new Pose("cherry_tree_ent", Creature.Action.ATTACK2, 8),
            new Pose("gilded_ent", Creature.Action.ATTACK3, 8),
            new Pose("mummy", Creature.Action.CHANGE, 20),
            new Pose("bone_stalker", Creature.Action.ATTACK, 10),
            new Pose("bogged_bone_stalker", Creature.Action.ATTACK, 10),
            new Pose("vile_gator", Creature.Action.ATTACK, 8),
            new Pose("shadow", Creature.Action.ATTACK, 10));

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
                context.takeScreenshot("luminous_" + pose.id + "_" + pose.action.name().toLowerCase(java.util.Locale.ROOT));
                server.runOnServer(s -> creatures(s.overworld()).forEach(Creature::discard));
                context.waitTicks(3);
            }

            // a cara de fôlego do yeti e as quatro maldições da múmia (confusão, veneno, fogo e cura)
            server.runCommand("summon " + MysticalCreatures.MODID + ":yeti -2 " + Y + " 3 {NoAI:1b,Rotation:[180f,0f]}");
            for (int curse = 0; curse < 4; curse++) {
                server.runCommand("summon " + MysticalCreatures.MODID + ":mummy " + (curse + 0.5) + " " + Y + " 2 {NoAI:1b,Rotation:[180f,0f],Variant:" + curse + "}");
            }
            context.waitTicks(4);
            server.runOnServer(s -> creatures(s.overworld()).forEach(c -> {
                if (c.kind().id.equals("yeti")) c.setSkin(1);
            }));
            context.waitTicks(4);
            int breath = context.computeOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.kind().id.equals("yeti")) return creature.getSkin();
                }
                return -2;
            });
            if (breath != 1) throw new AssertionError("o cliente vê o yeti com a cara " + breath + ", não a de fôlego");
            context.takeScreenshot("luminous_yeti_folego_e_mumias");
            server.runOnServer(s -> creatures(s.overworld()).forEach(Creature::discard));

            // a morte segura a animação do ent no lugar da queda de lado
            server.runCommand("summon " + MysticalCreatures.MODID + ":tree_ent 1 " + Y + " 2.5 {NoAI:1b,Rotation:[160f,0f]}");
            context.waitTicks(4);
            server.runOnServer(s -> creatures(s.overworld()).forEach(c -> c.kill(s.overworld())));
            context.waitTicks(22);
            int dying = context.computeOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature) return creature.deathTime;
                }
                return -1;
            });
            if (dying < 15) throw new AssertionError("o ent morto sumiu ou não está morrendo no cliente (" + dying + ")");
            context.takeScreenshot("luminous_tree_ent_morte");
            context.waitTicks(20);

            // as três bolas paradas no ar
            String[][] balls = {{"SNOW", "snowball"}, {"DIRT", "dirt"}, {"HAUNT", "wither_skeleton_skull"}};
            for (int i = 0; i < balls.length; i++) {
                server.runCommand("summon " + MysticalCreatures.MODID + ":beast_ball " + (i - 0.5) + " " + (Y + 1.5) + " 1 {NoGravity:1b,BallType:\"" + balls[i][0]
                        + "\",Item:{id:\"minecraft:" + balls[i][1] + "\",count:1}}");
            }
            context.waitTicks(5);
            long seenBalls = context.computeOnClient(minecraft -> {
                long count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof BeastBall) count++;
                return count;
            });
            if (seenBalls != 3) throw new AssertionError("o cliente vê " + seenBalls + " bolas, não 3");
            context.takeScreenshot("luminous_bolas");
        }
    }

    private static List<Creature> creatures(ServerLevel level) {
        List<Creature> all = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
        return all;
    }
}
