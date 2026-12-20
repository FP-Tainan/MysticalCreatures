package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.client.MountScreen;
import net.mysticalcreatures.entity.MountCreature;

/**
 * As montarias da fatia 9 no cliente: arreios, baú e as quatro armaduras de cavalo (a de couro tingida); as grandes com
 * as camadas da colelytra, o fogo do pesadelo e as placas da archelon; sentada e dormindo; e o menu do original com o
 * bicho no quadro. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class MountsClientTest implements FabricClientGameTest {
    private static final int Y = 200;
    /** Base: 22 pintas pretas; meio: listra creme; topo: 5 pintas vermelhas (cor + 10 × desenho, por camada). */
    private static final int COLELYTRA = 0 + 10 * 0 + 100 * 1 + 1000 * 7 + 10000 * 2 + 100000 * 3;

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

            // as pequenas e médias arreadas: couro tingido, ferro, ouro, diamante e cobre ("outra")
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                ItemStack leather = new ItemStack(Items.LEATHER_HORSE_ARMOR);
                leather.set(DataComponents.DYED_COLOR, new DyedItemColor(0x3366FF));
                place(level, "courier_bird", -6.0, mount -> harness(mount, leather, true));
                place(level, "dire_wolf", -3.2, mount -> harness(mount, new ItemStack(Items.IRON_HORSE_ARMOR), true));
                place(level, "riding_lizard", -0.6, mount -> harness(mount, new ItemStack(Items.GOLDEN_HORSE_ARMOR), false));
                place(level, "acencia", 2.2, mount -> harness(mount, new ItemStack(Items.DIAMOND_HORSE_ARMOR), true));
                place(level, "firebird", 5.4, mount -> harness(mount, new ItemStack(Items.COPPER_HORSE_ARMOR), true));
            });
            server.runCommand("tp @a 0.0 " + (Y + 2.5) + " -6.5 0 15");
            context.waitTicks(20);
            int harnessed = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof MountCreature mount && mount.isSaddled() && mount.isWearingBodyArmor()) count++;
                }
                return count;
            });
            if (harnessed != 5) throw new AssertionError("o cliente vê " + harnessed + " montarias arreadas em vez de 5");
            context.takeScreenshot("montarias9_arreios");
            clear(server);

            // as grandes: colelytra com três camadas, pesadelo, archelon de armadura, geckotoa com os dois baús, dragão
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "colelytra", -7.0, mount -> {
                    mount.setVariant(DyeColor.YELLOW.getId());
                    mount.setSpecial(COLELYTRA);
                });
                place(level, "nightmare", -2.8, mount -> harness(mount, ItemStack.EMPTY, false));
                place(level, "archelon", 1.4, mount -> harness(mount, new ItemStack(Items.IRON_HORSE_ARMOR), true));
                place(level, "ground_lizard", 6.0, mount -> harness(mount, ItemStack.EMPTY, true));
            });
            server.runCommand("tp @a 0.0 " + (Y + 4.0) + " -10.0 0 20");
            context.waitTicks(20);
            boolean layered = context.computeOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof MountCreature mount && mount.kind().id.equals("colelytra")) return mount.special() == COLELYTRA && mount.getVariant() == DyeColor.YELLOW.getId();
                }
                return false;
            });
            if (!layered) throw new AssertionError("o cliente não vê as cores da colelytra");
            context.takeScreenshot("montarias9_grandes");
            clear(server);

            // sentada e dormindo (dormir ganha de sentar)
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "griffon", -2.0, mount -> mount.setInSittingPose(true));
                place(level, "dire_wolf", 2.0, mount -> mount.setMountSleeping(true));
            });
            server.runCommand("tp @a 0.0 " + (Y + 2.5) + " -5.0 0 15");
            context.waitTicks(20);
            int sleeping = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof MountCreature mount && mount.isMountSleeping()) count++;
                return count;
            });
            if (sleeping != 1) throw new AssertionError("o cliente vê " + sleeping + " montarias dormindo em vez de 1");
            context.takeScreenshot("montarias9_sentada_dormindo");
            clear(server);

            // o menu: o grifo de baú, com o bicho no quadro
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "griffon", 0.0, mount -> {
                    harness(mount, new ItemStack(Items.GOLDEN_HORSE_ARMOR), true);
                    mount.chest().setItem(0, new ItemStack(Items.APPLE, 5));
                });
            });
            server.runCommand("tp @a 0.0 " + (Y + 0.0) + " -1.0 0 15");
            context.waitTicks(10);
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof MountCreature mount) mount.openCustomInventoryScreen(player);
            });
            context.waitTicks(10);
            boolean screen = context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof MountScreen);
            if (!screen) throw new AssertionError("o menu da montaria não abriu no cliente");
            context.takeScreenshot("montarias9_menu");
            context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
            clear(server);
        }
    }

    /** Sela, a armadura dada (vazia = nenhuma) e o baú. */
    private static void harness(MountCreature mount, ItemStack armor, boolean chest) {
        mount.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        if (!armor.isEmpty()) mount.setItemSlot(EquipmentSlot.BODY, armor.copy());
        mount.setChest(chest);
    }

    private static void place(ServerLevel level, String id, double x, Consumer<MountCreature> setup) {
        MountCreature mount = (MountCreature) Kind.byId(id).type().create(level, EntitySpawnReason.COMMAND);
        mount.snapTo(x, Y, 2.0, 180.0F, 0.0F);
        mount.setYHeadRot(180.0F);
        mount.setYBodyRot(180.0F);
        mount.setNoAi(true);
        mount.setPersistenceRequired();
        // arreios só valem na domada, como no cavalo
        mount.tame(level.getServer().getPlayerList().getPlayers().getFirst());
        setup.accept(mount);
        level.addFreshEntity(mount);
    }

    private static void clear(TestServerContext server) {
        server.runOnServer(s -> {
            List<MountCreature> all = new ArrayList<>();
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof MountCreature mount) all.add(mount);
            all.forEach(MountCreature::discard);
        });
    }
}
