package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.RiftBlocks;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.entity.rift.*;
import net.mysticalcreatures.item.GoblinItems;
import net.mysticalcreatures.item.IceItems;
import net.mysticalcreatures.item.RiftItems;

/** Os endermen das fatias 31 e 32 em fotos: os dezoito, os mascotes, o que sai deles, a raiva, os blocos, os golpes, os brilhos no escuro, os capuzes, o escudo e o clarão. */
public class RiftClientTest extends AlexClientTest {
    private static final BiConsumer<MowzieCreature, ServerLevel> PLAIN = (mob, level) -> {}, ANGRY = (mob, level) -> call(mob, "mark", 1 << 15, true);

    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        fill(server, 40, -1, -1, Blocks.GRASS_BLOCK.defaultBlockState());
        context.waitTicks(20);
        this.rows(context, server);
        this.dark(context, server);
        this.items(context, server);
        this.flash(context, server);
        this.water(context, server);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> carrying(Block block) {
        return (mob, level) -> ((RiftEnderman) mob).setCarried(block.defaultBlockState());
    }

    /** Corre de verdade atrás de um alvo distante. */
    private static BiConsumer<MowzieCreature, ServerLevel> chasing(double x) {
        return (mob, level) -> {
            mob.setNoAi(false);
            mob.setTarget(target(level, x, Y, -28.0));
        };
    }

    private static List<Pose> still(float yaw, BiConsumer<MowzieCreature, ServerLevel> setup, String... ids) {
        List<Pose> poses = new ArrayList<>();
        for (String id : ids) poses.add(pose(id + "_enderman", NONE, 0, yaw, setup));
        return poses;
    }

    private void rows(ClientGameTestContext context, TestServerContext server) {
        this.row(context, server, "rift_1", 2.4, 8.5, still(215, PLAIN, "badlands", "cave", "coral", "crimson_forest", "dark_oak"));
        this.row(context, server, "rift_2", 2.4, 8.5, still(215, PLAIN, "desert", "end", "end_islands", "flower_fields", "ice_spikes"));
        this.row(context, server, "rift_3", 2.4, 8.5, still(215, PLAIN, "mushroom_fields", "nether_wastes", "savanna", "snowy"));
        this.row(context, server, "rift_4", 2.4, 8.5, still(215, PLAIN, "soulsand_valley", "swamp", "warped_forest", "windswept_hills"));
        this.row(context, server, "rift_mascotes", 2.4, 6.0, still(215, PLAIN, "pet", "hammerhead_pet", "axolotl_pet"));
        this.row(context, server, "rift_raiva", 2.2, 8.5, still(200, ANGRY, "crimson_forest", "ice_spikes", "nether_wastes", "swamp", "warped_forest"));
        List<Pose> loads = new ArrayList<>();
        Block[] blocks = {Blocks.GRASS_BLOCK, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.TNT, Blocks.MELON};
        String[] first = {"badlands", "cave", "dark_oak", "mushroom_fields"}, second = {"nether_wastes", "savanna", "snowy"};
        for (int i = 0; i < first.length; i++) loads.add(pose(first[i] + "_enderman", NONE, 0, 215, carrying(blocks[i])));
        this.row(context, server, "rift_bloco_1", 2.4, 7.0, loads);
        loads.clear();
        for (int i = 0; i < second.length; i++) loads.add(pose(second[i] + "_enderman", NONE, 0, i == 0 ? 270 : 180, carrying(blocks[i])));
        this.row(context, server, "rift_bloco_2", 2.4, 6.5, loads);
        this.row(context, server, "rift_golpe", 2.4, 8.0, List.of(pose("badlands_enderman", MowzAnim.RIFT_ATTACK, 3, 235, PLAIN), pose("badlands_enderman", MowzAnim.RIFT_ATTACK, 6, 235, PLAIN), pose("end_enderman", MowzAnim.RIFT_BITE, 4, 235, PLAIN),
                pose("soulsand_valley_enderman", MowzAnim.RIFT_BITE, 7, 235, PLAIN)));
        this.row(context, server, "rift_posse", 3.0, 8.5, List.of(pose("end_islands_enderman", MowzAnim.RIFT_POSSESS, 12, 200, PLAIN), pose("end_islands_enderman", MowzAnim.RIFT_POSSESS, 30, 200, PLAIN), pose("end_islands_enderman", MowzAnim.RIFT_POSSESS, 54, 200, PLAIN)));
        this.row(context, server, "rift_corrida", 2.4, 12.0, List.of(pose("badlands_enderman", NONE, 5, 180, chasing(4.0)), pose("crimson_forest_enderman", NONE, 5, 180, chasing(1.5)), pose("end_enderman", NONE, 5, 180, chasing(-1.0)), pose("desert_enderman", NONE, 5, 180, chasing(-4.0))));
        this.row(context, server, "rift_miudos", 0.9, 2.6, List.of(pose("scarab", NONE, 0, 215, PLAIN), pose("scarab", NONE, 0, 270, PLAIN), pose("spirit", NONE, 0, 215, high(0.6)), pose("spirit", NONE, 0, 180, high(0.9))));
    }

    private void dark(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 18000");
        this.row(context, server, "rift_noite_1", 2.4, 8.5, still(200, PLAIN, "badlands", "cave", "end_islands", "soulsand_valley", "warped_forest"));
        this.row(context, server, "rift_noite_2", 2.4, 8.5, still(200, ANGRY, "ice_spikes", "swamp", "windswept_hills", "dark_oak", "coral"));
        // o projétil brilha sozinho
        this.fly(server, true);
        server.runCommand("tp @a 0 " + (Y + 0.6) + " -2.4 0 0");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            var bear = target(level, 0.0, Y, 30.0);
            for (int i = 0; i < 3; i++) {
                EnderBullet bullet = new EnderBullet(level, bear, bear, Direction.Axis.Y);
                bullet.setPos(1.2 - i * 1.2, Y + 2.0, 0.6);
                bullet.setDeltaMovement(0.0, 0.0, 0.0);
                level.addFreshEntity(bullet);
            }
        });
        context.waitTicks(3);
        context.takeScreenshot("mowz_rift_projetil");
        this.clear(context, server);
        server.runCommand("time set 6000");
    }

    private void items(ClientGameTestContext context, TestServerContext server) {
        this.chest(context, server, IceItems.ALL.indexOf(RiftItems.CORRUPTED_PEARL), "mowz_rift_itens");
        // os crânios em todas as posições, os capuzes em suportes e as pérolas no ar
        server.runCommand("tp @a 0 " + (Y + 1.0) + " -4 0 15");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            for (int i = 0; i < 16; i++) level.setBlock(new BlockPos(3 - i % 8, Y, -1 + i / 8), RiftBlocks.TINY_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, i), Block.UPDATE_CLIENTS);
            int x = 0;
            for (Item hood : List.of(RiftItems.BADLANDS_HOOD, RiftItems.SAVANNA_HOOD, RiftItems.SNOWY_HOOD)) {
                var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
                stand.snapTo(2.0 - x++ * 2.0, Y, 2.0, 200.0F, 0.0F);
                stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(hood));
                level.addFreshEntity(stand);
            }
        });
        context.waitTicks(10);
        context.takeScreenshot("mowz_rift_capuzes");
        fill(server, 6, 0, 2, Blocks.AIR.defaultBlockState());
        this.clear(context, server);
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "rift_lamina", RiftItems.CORRUPTED_BLADE, null, player -> player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RiftItems.SAVANNA_HOOD)));
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY));
        // parado por dentro e por fora, e depois aparando
        this.held(context, server, "rift_escudo", RiftItems.CORRUPTED_SHIELD, null, player -> {});
        this.parry(context, server, "rift", RiftItems.CORRUPTED_SHIELD);
        this.parry(context, server, "goblin", GoblinItems.GOBLIN_SHIELD);
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().clearContent());
        this.clear(context, server);
        this.fly(server, true);
    }

    /** De escudo erguido, visto por dentro e por fora. */
    private void parry(ClientGameTestContext context, TestServerContext server, String name, Item shield) {
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(shield)));
        context.runOnClient(minecraft -> {
            minecraft.gui.hud.toggle();
            minecraft.options.keyUse.setDown(true);
        });
        context.waitTicks(14);
        context.takeScreenshot("mowz_rift_aparando_" + name + "_dentro");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(4);
        context.takeScreenshot("mowz_rift_aparando_" + name + "_fora");
        context.runOnClient(minecraft -> {
            minecraft.options.keyUse.setDown(false);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.gui.hud.toggle();
        });
        context.waitTicks(4);
    }

    /** Quem é atirado longe vê um clarão, que passa logo. */
    private void flash(ClientGameTestContext context, TestServerContext server) {
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
        server.runOnServer(s -> RiftFlash.send(s.getPlayerList().getPlayers().getFirst()));
        context.waitTicks(3);
        context.takeScreenshot("mowz_rift_clarao");
        context.waitTicks(20);
        context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
    }

    /** O dos corais nadando. */
    private void water(ClientGameTestContext context, TestServerContext server) {
        fill(server, 14, 0, 6, Blocks.WATER.defaultBlockState());
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect give @a minecraft:night_vision 60 0 true");
        this.row(context, server, "rift_nadando", 2.4, 5.0, List.of(pose("coral_enderman", NONE, 0, 215, high(1.5)), pose("coral_enderman", NONE, 0, 270, high(1.5)), pose("coral_enderman", NONE, 0, 180, high(1.5))));
        fill(server, 14, 0, 6, Blocks.AIR.defaultBlockState());
        server.runCommand("gamemode creative @a");
    }
}
