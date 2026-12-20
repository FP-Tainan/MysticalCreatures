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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/**
 * Os bichos da fatia 7 no cliente: o fantasma translúcido sentado, segurando tocha, com cogumelo e abóbora na cabeça e
 * desencantando; o fantasminha com muda e o da planta enterrado; os kodamas chocalhando e trocando ametista; os gnomos,
 * o arqueiro mirando com o arco; e, de noite, o creepling que só brilha domado. Fotos em
 * {@code build/run/clientGameTest/screenshots}.
 */
public class PetsClientTest implements FabricClientGameTest {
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

            // fantasmas: sentado com tocha e cogumelo, desencantando a espada, de abóbora, e o fantasminha com muda
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "ghost", -2.4, 0.6, ghost -> {
                    ghost.setInSittingPose(true);
                    ghost.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TORCH));
                    ghost.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.RED_MUSHROOM));
                });
                place(level, "ghost", -0.8, 0.6, ghost -> {
                    ghost.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
                    ghost.setAction(Creature.Action.UNENCHANT);
                });
                place(level, "ghost", 0.8, 0.6, ghost -> ghost.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN)));
                place(level, "small_ghost", 2.2, 0.6, ghost -> {
                    ghost.setVariant(0);
                    ghost.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.OAK_SAPLING));
                });
                place(level, "small_ghost", 3.4, 0.0, ghost -> {
                    ghost.setVariant(1);
                    ghost.setInSittingPose(true);
                });
            });
            server.runCommand("tp @a 0.5 " + (Y + 1.8) + " -3.5 0 15");
            context.waitTicks(25);
            int sitting = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof Creature creature && creature.isInSittingPose()) count++;
                return count;
            });
            if (sitting != 2) throw new AssertionError("o cliente vê " + sitting + " sentados em vez de 2 (o fantasma e o fantasminha enterrado)");
            context.takeScreenshot("pets7_fantasmas");
            clear(server);

            // kodamas: as 5 variantes, uma chocalhando e uma trocando ametista
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int i = 0; i < 5; i++) {
                    int variant = i;
                    place(level, "kodama", -3.2 + i * 1.6, 0.0, kodama -> {
                        kodama.setVariant(variant);
                        if (variant == 2) kodama.setAction(Creature.Action.RATTLE);
                        if (variant == 3) {
                            kodama.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD));
                            kodama.setAction(Creature.Action.BARTER);
                        }
                    });
                }
            });
            server.runCommand("tp @a 0.0 " + (Y + 2.0) + " -4.5 0 15");
            context.waitTicks(20);
            context.takeScreenshot("pets7_kodamas");
            clear(server);

            // gnomos (o arqueiro mirando) e os dois creeplings
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "warrior_gnome", -2.4, 0.0, gnome -> { });
                place(level, "archer_gnome", -0.8, 0.0, gnome -> gnome.setAggressive(true));
                place(level, "healing_gnome", 0.8, 0.0, gnome -> { });
                place(level, "creepling", 2.4, 0.0, creepling -> creepling.tame(level.getServer().getPlayerList().getPlayers().getFirst()));
                place(level, "creepling", 3.8, 0.0, creepling -> { });
            });
            server.runCommand("tp @a 0.5 " + (Y + 2.0) + " -4.5 0 15");
            context.waitTicks(20);
            boolean aiming = context.computeOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.kind().id.equals("archer_gnome")) return creature.isAggressive();
                }
                return false;
            });
            if (!aiming) throw new AssertionError("o cliente não vê o arqueiro mirando");
            context.takeScreenshot("pets7_gnomos_creeplings");
            // de lado, para ver os braços do arqueiro à frente com o arco
            server.runCommand("tp @a -3.5 " + (Y + 1.2) + " -0.3 -47 10");
            context.waitTicks(10);
            context.takeScreenshot("pets7_gnomos_perfil");
            server.runCommand("tp @a 0.5 " + (Y + 2.0) + " -4.5 0 15");
            server.runCommand("time set midnight");
            context.waitTicks(10);
            context.takeScreenshot("pets7_gnomos_creeplings_noite");
            clear(server);
        }
    }

    private static void place(ServerLevel level, String id, double x, double y, Consumer<Creature> setup) {
        Creature creature = Kind.byId(id).type().create(level, EntitySpawnReason.COMMAND);
        creature.snapTo(x, Y + y, 2.0, 180.0F, 0.0F);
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
