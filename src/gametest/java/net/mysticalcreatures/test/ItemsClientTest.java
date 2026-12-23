package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.block.TrophyBlock;
import net.mysticalcreatures.item.ExtraItems;
import net.mysticalcreatures.item.GoblinItems;
import net.mysticalcreatures.item.LuminousItems;
import net.mysticalcreatures.item.ModItems;

/**
 * Os itens da fatia 10 no cliente: os 21 troféus na parede; os capacetes e as tangas vestidos (as orelhas e as tangas
 * em 3D, pelo desenho próprio), com espada e escudo goblin na mão; as penas, as pilhas de moedas, os couros e o crânio
 * no chão; e os itens em molduras. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class ItemsClientTest implements FabricClientGameTest {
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

            // os 27 troféus numa parede de pedra, 9 por fileira
            List<BlockPos> trophies = new ArrayList<>();
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                wall(level, -14, 14, Y, Y + 6, 5);
                int i = 0;
                for (Map.Entry<String, Block> trophy : ModBlocks.TROPHIES.entrySet()) {
                    BlockPos pos = new BlockPos(-12 + (i % 9) * 3, Y + 4 - (i / 9) * 2, 4);
                    level.setBlock(pos, trophy.getValue().defaultBlockState().setValue(TrophyBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
                    trophies.add(pos);
                    i++;
                }
            });
            server.runCommand("tp @a 0.0 " + (Y + 3.0) + " -10.0 0 5");
            context.waitTicks(20);
            int seen = context.computeOnClient(minecraft -> {
                int count = 0;
                for (BlockPos pos : trophies) if (minecraft.level.getBlockState(pos).getBlock() instanceof TrophyBlock) count++;
                return count;
            });
            if (seen != 27) throw new AssertionError("o cliente vê " + seen + " troféus em vez de 27");
            context.takeScreenshot("itens10_trofeus");
            server.runOnServer(s -> wall(s.overworld(), -11, 11, Y, Y + 6, 4, Blocks.AIR));
            server.runOnServer(s -> wall(s.overworld(), -11, 11, Y, Y + 6, 5, Blocks.AIR));

            // vestidos: os 4 capacetes do Luminous, as orelhas e as 3 tangas; espada, machado e escudo goblin nas mãos
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                stand(level, -7.0, LuminousItems.PUMPKIN_HELMET, null, GoblinItems.GOBLIN_SWORD, null);
                stand(level, -5.0, LuminousItems.EXECUTIONER_COWL, null, null, null);
                stand(level, -3.0, LuminousItems.SHELLMET, null, null, LuminousItems.YETI_HORN);
                stand(level, -1.0, LuminousItems.MUMMY_WRAPS, null, null, null);
                stand(level, 1.0, GoblinItems.FAKE_GOBLIN_EARS, GoblinItems.PURPLE_LOINCLOTH, GoblinItems.GOBLIN_AXE, GoblinItems.GOBLIN_SHIELD);
                stand(level, 3.0, null, GoblinItems.BLUE_LOINCLOTH, GoblinItems.GOBLIN_SPEAR, null);
                stand(level, 5.0, null, GoblinItems.RED_LOINCLOTH, GoblinItems.UPGRADED_GOBLIN_HAMMER, null);
                stand(level, 7.0, GoblinItems.FAKE_GOBLIN_EARS, null, ExtraItems.SUMMONING_STAFF, null);
            });
            server.runCommand("tp @a 0.0 " + (Y + 1.6) + " -4.5 0 8");
            context.waitTicks(20);
            int dressed = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof ArmorStand stand && (!stand.getItemBySlot(EquipmentSlot.HEAD).isEmpty() || !stand.getItemBySlot(EquipmentSlot.CHEST).isEmpty())) count++;
                }
                return count;
            });
            if (dressed != 8) throw new AssertionError("o cliente vê " + dressed + " suportes vestidos em vez de 8");
            context.takeScreenshot("itens10_vestidos");
            server.runCommand("tp @a 5.0 " + (Y + 1.9) + " -0.6 0 15");
            context.waitTicks(5);
            context.takeScreenshot("itens10_orelhas");
            clear(server);

            // no chão: as 4 penas, as 6 pilhas de moedas, os 4 couros e o crânio do xamã
            List<BlockPos> floor = new ArrayList<>();
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                int x = -7;
                for (Block feather : ExtraItems.FEATHERS) floor.add(put(level, x++, feather.defaultBlockState()));
                x++;
                for (Block pile : GoblinItems.COIN_PILES) floor.add(put(level, x++, pile.defaultBlockState()));
                x++;
                for (Block hide : List.of(GoblinItems.GOAT_HIDE, GoblinItems.COW_HIDE, GoblinItems.WOLF_HIDE, GoblinItems.BEAR_HIDE, GoblinItems.SHAMAN_SKULL)) {
                    floor.add(put(level, x++, hide.defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                            .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH)));
                }
            });
            server.runCommand("tp @a 0.0 " + (Y + 3.0) + " -3.5 0 40");
            context.waitTicks(20);
            int blocks = context.computeOnClient(minecraft -> {
                int count = 0;
                for (BlockPos pos : floor) if (!minecraft.level.getBlockState(pos).isAir()) count++;
                return count;
            });
            if (blocks != floor.size()) throw new AssertionError("o cliente vê " + blocks + " dos " + floor.size() + " blocos no chão");
            context.takeScreenshot("itens10_chao");
            server.runOnServer(s -> {
                for (BlockPos pos : floor) s.overworld().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            });

            // em molduras: armas, martelos, bombas, o cajado, o broto, os itens-assinatura, os discos e a bola de terra
            List<Item> framed = List.of(GoblinItems.GOBLIN_SWORD, GoblinItems.GOBLIN_AXE, GoblinItems.GOBLIN_SPEAR, GoblinItems.GOBLIN_SHIELD, GoblinItems.GOBLIN_HAMMER,
                    GoblinItems.UPGRADED_GOBLIN_HAMMER, GoblinItems.BOMB, GoblinItems.FIRE_BOMB, GoblinItems.GAS_BOMB, GoblinItems.BOMB_BAG, GoblinItems.GOBLIN_COIN,
                    GoblinItems.GOBLIN_MEAT, GoblinItems.GOBLIN_INGOT, GoblinItems.ENGINEER_SCRAP, GoblinItems.GLITTERON_ARMOR, ExtraItems.SUMMONING_STAFF,
                    ExtraItems.CREEPING_SPROUT, LuminousItems.YETI_HORN, LuminousItems.TREE_ENT_ROOT, LuminousItems.BONE_RATTLE, LuminousItems.MOLTEN_COAL,
                    LuminousItems.GATOR_TOOTH, LuminousItems.JUNGLE_PENDANT, LuminousItems.DIRT_BALL, ModItems.MUSIC_DISC_AERIE, ModItems.MUSIC_DISC_FIREBUGS,
                    ModItems.MUSIC_DISC_OS_PIANO, ModItems.MUSIC_DISC_LEFT_TO_BLOOM);
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                wall(level, -8, 8, Y, Y + 4, 4);
                for (int i = 0; i < framed.size(); i++) {
                    ItemFrame frame = new ItemFrame(level, new BlockPos(-6 + (i % 14), Y + 3 - (i / 14) * 2, 3), Direction.NORTH);
                    frame.setItem(new ItemStack(framed.get(i)));
                    level.addFreshEntity(frame);
                }
            });
            server.runCommand("tp @a 0.5 " + (Y + 2.0) + " -3.5 0 5");
            context.waitTicks(20);
            int frames = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof ItemFrame frame && !frame.getItem().isEmpty()) count++;
                return count;
            });
            if (frames != framed.size()) throw new AssertionError("o cliente vê " + frames + " molduras cheias em vez de " + framed.size());
            context.takeScreenshot("itens10_molduras");
            clear(server);
        }
    }

    private static void wall(ServerLevel level, int x0, int x1, int y0, int y1, int z) {
        wall(level, x0, x1, y0, y1, z, Blocks.STONE);
    }

    private static void wall(ServerLevel level, int x0, int x1, int y0, int y1, int z, Block block) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static BlockPos put(ServerLevel level, int x, net.minecraft.world.level.block.state.BlockState state) {
        BlockPos pos = new BlockPos(x, Y, 1);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return pos;
    }

    /** Um suporte de frente para a câmera, com braços, vestindo e segurando o que for dado (null = nada). */
    private static void stand(ServerLevel level, double x, Item head, Item chest, Item main, Item off) {
        ArmorStand stand = new ArmorStand(level, x, Y, 1.0);
        stand.setYRot(180.0F);
        stand.setYBodyRot(180.0F);
        stand.setYHeadRot(180.0F);
        stand.setShowArms(true);
        if (head != null) stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(head));
        if (chest != null) stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest));
        if (main != null) stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(main));
        if (off != null) stand.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(off));
        level.addFreshEntity(stand);
    }

    private static void clear(TestServerContext server) {
        server.runOnServer(s -> {
            List<Entity> all = new ArrayList<>();
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof ArmorStand || entity instanceof ItemFrame) all.add(entity);
            all.forEach(Entity::discard);
        });
    }
}
