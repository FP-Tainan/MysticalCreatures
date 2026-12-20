package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.mysticalcreatures.block.GnomeStatueBlock;
import net.mysticalcreatures.block.LizardBannerBlock;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/**
 * As estruturas da fatia 11 no cliente: as três estátuas de gnomo numa plantação (o modelo do bloco e a transparência)
 * e os acampamentos vistos do alto: o orc, com os orcs e o aldeão na jaula, e as torres dos lagartos; e o estandarte
 * dos lagartos de perto, no bloco e nas costas do porta-estandarte. Fotos em
 * {@code build/run/clientGameTest/screenshots}.
 */
public class StructuresClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });

            // as três estátuas no meio do trigo, viradas para quem olha
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int x = -6; x <= 6; x++) {
                    for (int z = -2; z <= 6; z++) {
                        level.setBlock(new BlockPos(x, Y - 2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(x, Y - 1, z), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(x, Y, z), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 5), Block.UPDATE_CLIENTS);
                    }
                }
                int x = -2;
                for (Block statue : ModBlocks.GNOME_STATUES.values()) {
                    level.setBlock(new BlockPos(x, Y, 1), statue.defaultBlockState().setValue(GnomeStatueBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
                    x += 2;
                }
            });
            server.runCommand("tp @a 0.5 " + (Y + 1.6) + " -2.5 0 25");
            context.waitTicks(20);
            int statues = context.computeOnClient(minecraft -> {
                int count = 0;
                for (int x = -2; x <= 2; x += 2) if (minecraft.level.getBlockState(new BlockPos(x, Y, 1)).getBlock() instanceof GnomeStatueBlock) count++;
                return count;
            });
            if (statues != 3) throw new AssertionError("o cliente vê " + statues + " estátuas em vez de 3");
            context.takeScreenshot("estruturas_estatuas");

            // o acampamento orc inteiro, posto pelo comando, visto de cima e de longe
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int x = 20; x <= 60; x++) {
                    for (int z = -4; z <= 36; z++) {
                        level.setBlock(new BlockPos(x, Y - 2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            });
            server.runCommand("place template mysticalcreatures:orc_camp 24 " + (Y - 1) + " 0");
            server.runCommand("tp @a 40.0 " + (Y + 26) + " -14.0 0 45");
            context.waitTicks(40);
            singleplayer.getConnection().waitForChunksRender();
            int orcs = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.kind().id.startsWith("orc_")) count++;
                }
                return count;
            });
            if (orcs != 6) throw new AssertionError("o cliente vê " + orcs + " orcs no acampamento em vez de 6");
            context.takeScreenshot("estruturas_acampamento_orc");
            server.runOnServer(s -> {
                List<Entity> all = new ArrayList<>();
                for (Entity entity : s.overworld().getAllEntities()) if (!(entity instanceof Player)) all.add(entity);
                all.forEach(Entity::discard);
            });

            // as torres do acampamento dos lagartos, postas pelo comando, com os 6 lagartos
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int x = 70; x <= 112; x++) {
                    for (int z = -4; z <= 36; z++) {
                        level.setBlock(new BlockPos(x, Y - 2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            });
            server.runCommand("place template mysticalcreatures:lizard_camp/build 76 " + (Y - 1) + " 0");
            server.runCommand("tp @a 91.5 " + (Y + 28) + " -16.0 0 42");
            context.waitTicks(40);
            singleplayer.getConnection().waitForChunksRender();
            int lizards = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.kind().id.startsWith("lizard")) count++;
                }
                return count;
            });
            if (lizards != 6) throw new AssertionError("o cliente vê " + lizards + " lagartos no acampamento em vez de 6");
            context.takeScreenshot("estruturas_acampamento_lagarto");
            server.runOnServer(s -> {
                List<Entity> all = new ArrayList<>();
                for (Entity entity : s.overworld().getAllEntities()) if (!(entity instanceof Player)) all.add(entity);
                all.forEach(Entity::discard);
            });

            // de perto: o estandarte de pé no bloco e o porta-estandarte com ele nas costas
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int x = 124; x <= 140; x++) {
                    for (int z = -8; z <= 12; z++) {
                        level.setBlock(new BlockPos(x, Y - 2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                level.setBlock(new BlockPos(129, Y, 4), ModBlocks.LIZARD_BANNER.defaultBlockState().setValue(LizardBannerBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
                Creature bearer = (Creature) Kind.byId("lizard_warrior").type().create(level, EntitySpawnReason.COMMAND);
                bearer.snapTo(133.5, Y, 4.5, 35.0F, 0.0F);
                bearer.setYHeadRot(35.0F);
                bearer.setYBodyRot(35.0F);
                bearer.setNoAi(true);
                bearer.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(ModBlocks.LIZARD_BANNER));
                level.addFreshEntity(bearer);
            });
            server.runCommand("tp @a 131.0 " + (Y + 2.2) + " -4.0 0 12");
            context.waitTicks(20);
            singleplayer.getConnection().waitForChunksRender();
            boolean carried = context.computeOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.getItemBySlot(EquipmentSlot.SADDLE).is(ModBlocks.LIZARD_BANNER.asItem())) return true;
                }
                return false;
            });
            if (!carried) throw new AssertionError("o cliente não sabe que o porta-estandarte leva o estandarte");
            context.takeScreenshot("estruturas_estandarte");
            server.runOnServer(s -> {
                List<Entity> all = new ArrayList<>();
                for (Entity entity : s.overworld().getAllEntities()) if (!(entity instanceof Player)) all.add(entity);
                all.forEach(Entity::discard);
            });
        }
    }
}
