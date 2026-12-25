package net.mysticalcreatures.test;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.FangItems;

/** Fotos da garra de captura: na mão, com o gancho cravado num hobgoblin e vista de fora. */
public class ClawClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();
            server.runCommand("time set 12600");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule spawn_mobs false");
            server.runOnServer(s -> {
                for (int x = -14; x <= 14; x++) for (int z = -16; z <= 16; z++) s.overworld().setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            });
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0 " + Y + " -4 0 0");
            context.waitTicks(20);
            for (Item claw : List.of(FangItems.CATCHING_CLAW, FangItems.NETHERITE_CATCHING_CLAW)) this.cast(context, server, claw, claw == FangItems.CATCHING_CLAW ? "garra" : "garra_netherita");
        }
    }

    private void cast(ClientGameTestContext context, TestServerContext server, Item claw, String name) {
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(FangItems.HEAVY_CLAW, 3));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(claw));
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            Creature ogre = Kind.byId("hobgoblin").type().create(s.overworld(), EntitySpawnReason.COMMAND);
            ogre.snapTo(0.0, Y, 2.5, 180.0F, 0.0F);
            ogre.yBodyRot = ogre.yHeadRot = 180.0F;
            ogre.setNoAi(true);
            s.overworld().addFreshEntity(ogre);
        });
        context.waitTicks(15);
        context.takeScreenshot(name + "_guardada");
        this.click(context);
        context.waitTicks(20);
        context.takeScreenshot(name + "_dentro");
        server.runCommand("tp @a -3.5 " + Y + " 0.5 180 0");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(8);
        context.takeScreenshot(name + "_fora");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        // o puxão, mirando para o lado e para cima
        server.runOnServer(s -> s.overworld().getEntitiesOfClass(Creature.class, new net.minecraft.world.phys.AABB(new BlockPos(0, Y, 2)).inflate(4.0)).forEach(mob -> mob.setNoAi(false)));
        server.runCommand("tp @a 0 " + Y + " -4 -20 -20");
        context.waitTicks(4);
        this.click(context);
        context.waitTicks(5);
        context.takeScreenshot(name + "_puxao");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("tp @a 0 " + Y + " -4 0 0");
        context.waitTicks(25);
    }

    private void click(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(true));
        context.waitTicks(1);
        context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(false));
    }
}
