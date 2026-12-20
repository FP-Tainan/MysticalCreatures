package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.TavernItems;

/**
 * Os goblins da taverna e da caravana no cliente (fatia 12): o droblin atirando, o bardo na onda, o taverneiro acenando,
 * o mercador, os três gobs bêbados (bebendo e um dormindo), o chapéu de cogumelo vestido e os blocos novos (canecas,
 * pratos, barris e o cogumelo-trampolim). Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class TavernClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    private record Pose(String id, Creature.Action action, int skin, boolean asleep, int ticks) {}

    private static final List<Pose> POSES = List.of(
            new Pose("droblin", Creature.Action.SHOOT, -1, false, 10),
            new Pose("goblin_bard", Creature.Action.SHOCKWAVE, -1, false, 8),
            new Pose("goblin_bartender", Creature.Action.HELLO, -1, false, 10),
            new Pose("goblin_merchant", Creature.Action.NONE, -1, false, 8),
            new Pose("drunk_goblin_runt", Creature.Action.DRINK, 0, false, 10),
            new Pose("drunk_goblin_runt", Creature.Action.NONE, 1, true, 8),
            new Pose("drunk_goblin_runt", Creature.Action.DRINK, 2, false, 10));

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
                server.runOnServer(s -> creatures(s.overworld()).forEach(c -> {
                    c.setAction(pose.action);
                    c.setSkin(pose.skin);
                    c.setShiftKeyDown(pose.asleep);
                }));
                context.waitTicks(pose.ticks);
                String seen = context.computeOnClient(minecraft -> {
                    for (Entity entity : minecraft.level.entitiesForRendering()) {
                        if (entity instanceof Creature creature) {
                            return creature.kind().id + " " + creature.action().name() + " " + creature.getSkin() + " " + creature.isShiftKeyDown();
                        }
                    }
                    return "nenhuma criatura";
                });
                String expected = pose.id + " " + pose.action.name() + " " + pose.skin + " " + pose.asleep;
                if (!seen.equals(expected)) throw new AssertionError("o cliente viu " + seen + " em vez de " + expected);
                context.takeScreenshot("taverna_" + pose.id + "_" + pose.action.name().toLowerCase(java.util.Locale.ROOT) + (pose.skin >= 0 ? "_" + pose.skin : "")
                        + (pose.asleep ? "_dormindo" : ""));
                server.runOnServer(s -> creatures(s.overworld()).forEach(Creature::discard));
                context.waitTicks(3);
            }

            // o chapéu num suporte e os blocos da taverna numa fileira
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                ArmorStand stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
                stand.snapTo(-2.5, Y, 2.5, 200.0F, 0.0F);
                stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(TavernItems.MUSHROOM_HAT));
                level.addFreshEntity(stand);
                int x = -1;
                for (String id : List.of("mugs_3", "mugs_4", "plates_4", "blazing_barrel", "deadly_barrel", "mushroom_pad")) {
                    Block block = BuiltInRegistries.BLOCK.getValue(MysticalCreatures.id(id));
                    level.setBlock(new BlockPos(x++, Y, 1), block.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            });
            context.waitTicks(10);
            context.takeScreenshot("taverna_chapeu_e_blocos");
        }
    }

    private static List<Creature> creatures(ServerLevel level) {
        List<Creature> all = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
        return all;
    }
}
