package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.MyrmexBlocks;
import net.mysticalcreatures.entity.ice.Myrmex;
import net.mysticalcreatures.entity.ice.MyrmexEgg;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.IceItems;

/** Fotos dos myrmex: as castas das duas raças, os golpes, a infância, os ovos, os blocos e os itens. */
public class MyrmexClientTest extends BeastClientTest {
    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        String worker = "myrmex_worker", soldier = "myrmex_soldier", sentinel = "myrmex_sentinel", royal = "myrmex_royal", queen = "myrmex_queen", swarmer = "myrmex_swarmer";
        MowzAnim none = MowzAnim.NONE;
        this.row(context, server, "myrmex_operaria", 1.8, 5.0, List.of(pose(worker, none, 0, 215, color(0)), pose(worker, none, 0, 145, color(1)), pose(worker, none, 0, 235, carrying(0, Items.PUMPKIN)), pose(worker, MowzAnim.MYRMEX_BITE, 5, 215, color(0)),
                pose(worker, MowzAnim.MYRMEX_STING, 5, 250, color(1))));
        this.row(context, server, "myrmex_soldado", 2.4, 6.0, List.of(pose(soldier, none, 0, 215, color(0)), pose(soldier, none, 0, 145, color(1)), pose(soldier, MowzAnim.MYRMEX_BITE, 5, 215, color(0)), pose(soldier, MowzAnim.MYRMEX_STING, 5, 250, color(1))));
        this.row(context, server, "myrmex_sentinela_1", 3.2, 8.0, List.of(pose(sentinel, none, 0, 215, color(0)), pose(sentinel, none, 0, 145, color(1)), pose(sentinel, none, 0, 215, hiding(0)), pose(sentinel, none, 0, 145, hiding(1))));
        this.row(context, server, "myrmex_sentinela_2", 3.2, 8.0, List.of(pose(sentinel, MowzAnim.MYRMEX_GRAB, 6, 215, color(0)), pose(sentinel, MowzAnim.MYRMEX_STAB, 6, 250, color(1)), pose(sentinel, MowzAnim.MYRMEX_SLASH, 5, 215, color(0)), pose(sentinel, MowzAnim.MYRMEX_SLASH, 10, 145, color(1))));
        this.row(context, server, "myrmex_princesa", 4.4, 10.0, List.of(pose(royal, none, 0, 215, color(0)), pose(royal, none, 0, 145, flying(1)), pose(royal, MowzAnim.MYRMEX_STING, 5, 250, color(1))));
        this.row(context, server, "myrmex_rainha_1", 6.0, 13.0, List.of(pose(queen, none, 0, 215, color(0)), pose(queen, none, 0, 145, color(1)), pose(queen, MowzAnim.MYRMEX_EGG, 10, 250, color(0))));
        this.row(context, server, "myrmex_rainha_2", 6.0, 13.0, List.of(pose(queen, MowzAnim.MYRMEX_BITE, 5, 215, color(0)), pose(queen, MowzAnim.MYRMEX_STING, 5, 250, color(1)), pose(queen, MowzAnim.MYRMEX_DIGNEST, 25, 215, color(1))));
        this.row(context, server, "myrmex_infancia", 1.8, 5.0, List.of(pose(worker, none, 0, 215, young(0, Myrmex.Stage.LARVA)), pose(worker, none, 0, 145, young(1, Myrmex.Stage.PUPA)), pose(sentinel, MowzAnim.MYRMEX_PUPA_WIGGLE, 5, 215, young(0, Myrmex.Stage.LARVA)),
                pose(royal, none, 0, 145, young(1, Myrmex.Stage.LARVA)), pose(royal, none, 0, 215, young(0, Myrmex.Stage.PUPA))));
        this.row(context, server, "myrmex_enxame", 1.0, 3.0, List.of(pose(swarmer, none, 0, 215, flying(0)), pose(swarmer, none, 0, 145, flying(1)), pose(swarmer, MowzAnim.MYRMEX_STING, 5, 250, flying(0))));
        this.effect(context, server, "myrmex_blocos", 5.0, 1.2, 10, level -> {
            for (int breed = 0; breed < 2; breed++) {
                int side = breed * 2 - 1;
                put(level, side, 0, 2, MyrmexBlocks.RESIN.get(breed));
                put(level, side * 2, 0, 2, MyrmexBlocks.STICKY_RESIN.get(breed));
                put(level, side * 3, 0, 2, MyrmexBlocks.COCOON.get(breed));
                put(level, side, 3, 2, MyrmexBlocks.RESIN.get(breed));
                put(level, side, 2, 2, MyrmexBlocks.BIOLIGHT.get(breed));
                put(level, side, 1, 2, MyrmexBlocks.BIOLIGHT.get(breed));
                MyrmexEgg.lay(level, new Vec3(side * 0.6 + 0.5, Y, 1.0), MyrmexEgg.Caste.WORKER, breed == 1, null, null);
            }
        });
        server.runOnServer(s -> {
            for (BlockPos pos : BlockPos.betweenClosed(-4, Y, 2, 4, Y + 3, 2)) s.overworld().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        });
        this.chest(context, server, IceItems.ALL.size() - 11, "mowz_myrmex_itens");
    }

    private static void put(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlockAndUpdate(new BlockPos(x, Y + y, z), block.defaultBlockState());
    }

    private static BiConsumer<MowzieCreature, ServerLevel> carrying(int breed, Item item) {
        return color(breed).andThen((mob, level) -> mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item)));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> young(int breed, Myrmex.Stage stage) {
        return color(breed).andThen((mob, level) -> ((Myrmex) mob).setStage(stage));
    }

    /** A marca de cada casta: enterrada, na sentinela; no ar, na princesa e na voadora. */
    private static BiConsumer<MowzieCreature, ServerLevel> hiding(int breed) {
        return color(breed).andThen((mob, level) -> call(mob, "mark", 128, true));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> flying(int breed) {
        return color(breed).andThen((mob, level) -> call(mob, "setFlying", true));
    }
}
