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
import net.mysticalcreatures.Legendary;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.WispPurse;

/**
 * As criaturas do Legendary Creatures no cliente: o nascimento saindo da terra, o golpe, a investida e a mordida de
 * raiz do cão, o Doom Fire, as três bolsas de XP com o brilho e o fogo-fátuo fugindo de um jogador de verdade (no
 * modo sobrevivência, que o criativo não assusta). Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class LegendaryClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    private record Pose(String id, Creature.Action action, int ticks) {}

    private static final List<Pose> POSES = List.of(
            new Pose("corpse_eater", Creature.Action.SPAWN, 12),
            new Pose("forest_mojo", Creature.Action.SPAWN, 8),
            new Pose("desert_mojo", Creature.Action.ATTACK, 6),
            new Pose("corpse_eater", Creature.Action.ATTACK, 7),
            new Pose("hound", Creature.Action.CHARGE, 8),
            new Pose("hound", Creature.Action.ROOT, 12));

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
                context.takeScreenshot("legendary_" + pose.id + "_" + pose.action.name().toLowerCase(java.util.Locale.ROOT));
                server.runOnServer(s -> creatures(s.overworld()).forEach(Creature::discard));
                context.waitTicks(3);
            }

            // o Doom Fire numa fileira e as três bolsas, uma ainda caindo, de dia e de noite
            server.runOnServer(s -> {
                for (int x = -2; x <= 3; x++) Legendary.placeDoomFire(s.overworld(), new BlockPos(x, Y, 5));
            });
            server.runCommand("summon " + MysticalCreatures.MODID + ":wisp_purse 0 " + Y + " 2 {Variant:0}");
            server.runCommand("summon " + MysticalCreatures.MODID + ":wisp_purse 1 " + Y + " 2 {Variant:1}");
            server.runCommand("summon " + MysticalCreatures.MODID + ":wisp_purse 2 " + (Y + 1.5) + " 2 {Variant:2}");
            context.waitTicks(15);
            long purses = context.computeOnClient(minecraft -> {
                long count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof WispPurse) count++;
                return count;
            });
            if (purses != 3) throw new AssertionError("o cliente vê " + purses + " bolsas, não 3");
            context.takeScreenshot("legendary_doom_fire_e_bolsas");
            server.runCommand("time set midnight");
            context.waitTicks(10);
            context.takeScreenshot("legendary_bolsas_de_noite");
            server.runCommand("time set noon");
            server.runCommand("kill @e[type=" + MysticalCreatures.MODID + ":wisp_purse]");
            server.runCommand("fill -2 " + Y + " 5 3 " + Y + " 5 air");

            // o fogo-fátuo foge de quem está no modo sobrevivência
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 1 " + Y + " -3.5 0 5");
            server.runCommand("summon " + MysticalCreatures.MODID + ":wisp 1 " + (Y + 1) + " 0.5");
            context.waitTicks(5);
            double before = server.computeOnServer(s -> distanceToWisp(s.overworld(), s.getPlayerList().getPlayers().getFirst()));
            context.waitTicks(100);
            double after = server.computeOnServer(s -> distanceToWisp(s.overworld(), s.getPlayerList().getPlayers().getFirst()));
            if (after < before + 3.0) throw new AssertionError("o fogo-fátuo não fugiu: estava a " + before + " e ficou a " + after);
            server.runCommand("gamemode creative @a");
        }
    }

    private static double distanceToWisp(ServerLevel level, ServerPlayer player) {
        for (Creature creature : creatures(level)) {
            if (creature.kind().id.equals("wisp")) return Math.sqrt(creature.distanceToSqr(player));
        }
        return -1.0;
    }

    private static List<Creature> creatures(ServerLevel level) {
        List<Creature> all = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
        return all;
    }
}
