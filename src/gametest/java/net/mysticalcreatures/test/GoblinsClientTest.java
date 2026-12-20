package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/**
 * Os goblins da fatia 8 no cliente: os guerreiros (o nanico dormindo agachado, o cavaleiro com o escudo erguido, o
 * campeão golpeando, o caçador mirando), os magos e engenhosos (o xamã com o fogo, a engenheira montando a torre, o
 * andarilho contando ouro) e os glitterons (um sentado, um com armadura e o gordo). Fotos em
 * {@code build/run/clientGameTest/screenshots}.
 */
public class GoblinsClientTest implements FabricClientGameTest {
    private static final int Y = 200;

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
                    for (int z = -24; z <= 24; z++) {
                        level.setBlock(new BlockPos(x, Y - 2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            });
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });

            // guerreiros: caçador mirando, o do ataque, nanico dormindo, cavaleiro com escudo, campeão golpeando, líder
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "goblin", -3.5, goblin -> goblin.setAggressive(true));
                place(level, "goblin_raider", -2.1, goblin -> { });
                place(level, "goblin_runt", -0.8, goblin -> goblin.setShiftKeyDown(true));
                place(level, "goblin_knight", 0.6, goblin -> goblin.setAction(Creature.Action.BLOCK));
                place(level, "goblin_champion", 2.1, goblin -> goblin.setAction(Creature.Action.ATTACK));
                place(level, "goblin_leader", 3.7, goblin -> { });
            });
            server.runCommand("tp @a 0.0 " + (Y + 2.0) + " -4.5 0 15");
            context.waitTicks(20);
            int sleeping = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof Creature creature && creature.isShiftKeyDown()) count++;
                return count;
            });
            if (sleeping != 1) throw new AssertionError("o cliente vê " + sleeping + " goblins dormindo em vez de 1");
            boolean blocking = context.computeOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.kind().id.equals("goblin_knight")) return creature.action() == Creature.Action.BLOCK;
                }
                return false;
            });
            if (!blocking) throw new AssertionError("o cliente não vê o escudo do cavaleiro");
            context.takeScreenshot("goblins8_guerreiros");
            clear(server);

            // magos e engenhosos: xamã com fogo, engenheiro, engenheira com a torre, grobô, ferreiro, andarilho com ouro, o das cavernas
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "goblin_shaman", -4.2, goblin -> goblin.setAction(Creature.Action.FIRE));
                place(level, "goblin_engineer", -2.8, goblin -> { });
                place(level, "goblin_engineeress", -1.4, goblin -> goblin.setAction(Creature.Action.TURRET));
                place(level, "grobot", 0.0, goblin -> { });
                place(level, "goblin_blacksmith", 1.4, goblin -> { });
                place(level, "goblin_wanderer", 2.8, goblin -> goblin.setAction(Creature.Action.GOLD));
                place(level, "cave_goblin", 4.2, goblin -> { });
            });
            server.runCommand("tp @a 0.0 " + (Y + 2.0) + " -5.0 0 15");
            context.waitTicks(20);
            context.takeScreenshot("goblins8_magos_engenhosos");
            clear(server);

            // glitterons: sentado, com armadura e o gordo
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "glitteron", -2.4, glitteron -> glitteron.setShiftKeyDown(true));
                place(level, "glitteron", -0.8, glitteron -> glitteron.setSkin(1));
                place(level, "chubby_glitteron", 1.8, glitteron -> { });
            });
            server.runCommand("tp @a 0.0 " + (Y + 2.2) + " -5.0 0 15");
            context.waitTicks(20);
            int sitting = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof Creature creature && creature.isShiftKeyDown()) count++;
                return count;
            });
            if (sitting != 1) throw new AssertionError("o cliente vê " + sitting + " glitterons sentados em vez de 1");
            context.takeScreenshot("goblins8_glitterons");
            clear(server);
        }
    }

    private static void place(ServerLevel level, String id, double x, Consumer<Creature> setup) {
        Creature creature = Kind.byId(id).type().create(level, EntitySpawnReason.COMMAND);
        creature.snapTo(x, Y, 2.0, 180.0F, 0.0F);
        creature.setYHeadRot(180.0F);
        creature.setYBodyRot(180.0F);
        creature.setNoAi(true);
        creature.setPersistenceRequired();
        setup.accept(creature);
        level.addFreshEntity(creature);
    }

    private static void clear(TestServerContext server) {
        server.runOnServer(s -> {
            List<Creature> all = new ArrayList<>();
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
            all.forEach(Creature::discard);
        });
    }
}
