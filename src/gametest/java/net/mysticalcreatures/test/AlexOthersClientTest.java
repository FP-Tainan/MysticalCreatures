package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.alex.Cosmaw;
import net.mysticalcreatures.entity.alex.CosmicCod;
import net.mysticalcreatures.entity.alex.CrimsonMosquito;
import net.mysticalcreatures.entity.alex.Endergrade;
import net.mysticalcreatures.entity.alex.Enderiophage;
import net.mysticalcreatures.entity.alex.Mungus;
import net.mysticalcreatures.entity.alex.Murmur;
import net.mysticalcreatures.entity.alex.Skreecher;
import net.mysticalcreatures.entity.alex.Spectre;
import net.mysticalcreatures.entity.alex.Underminer;
import net.mysticalcreatures.entity.alex.WarpedToad;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.AlexItems;
import net.mysticalcreatures.item.IceItems;

/** As outras criaturas do Alex's Mobs em fotos: as do End, as dos fundos e as dos cogumelos, paradas e em ação. */
public class AlexOthersClientTest extends AlexClientTest {
    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        fill(server, 40, -1, -1, Blocks.END_STONE.defaultBlockState());
        context.waitTicks(20);
        this.rows(context, server);
        this.scenes(context, server);
        this.items(context, server);
    }

    private void rows(ClientGameTestContext context, TestServerContext server) {
        String phage = "enderiophage", grade = "endergrade", cosmaw = "cosmaw", cod = "cosmic_cod", cube = "mimicube", toad = "warped_toad", miner = "underminer", mungus = "mungus";
        this.row(context, server, "alex_end_1", 2.2, 7.0, List.of(pose(phage, NONE, 0, 215, color(0)), pose(phage, NONE, 0, 215, color(1).andThen(high(0.7)).andThen(marks(1))), pose(phage, NONE, 0, 270, color(2).andThen((mob, level) -> ((Enderiophage) mob).loseEye(true))), pose(grade, NONE, 0, 215, high(0.5)), pose(grade, NONE, 0, 270, high(0.5).andThen((mob, level) -> ((Endergrade) mob).saddle(true)))));
        this.row(context, server, "alex_end_2", 2.8, 8.5, List.of(pose(cosmaw, NONE, 0, 215, high(0.8)), pose(cosmaw, NONE, 0, 270, high(0.8).andThen((mob, level) -> mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(AlexItems.COSMIC_COD)))), pose(cod, NONE, 0, 215, high(1.0)), pose(cod, NONE, 0, 270, high(1.0))));
        this.row(context, server, "alex_mimicubos", 1.9, 6.0, List.of(pose(cube, NONE, 0, 215), pose(cube, NONE, 0, 215, wearing(Items.IRON_HELMET, Items.DIAMOND_SWORD, Items.SHIELD)), pose(cube, NONE, 0, 250, wearing(Items.CARVED_PUMPKIN, Items.BOW, Items.BREAD)), pose(toad, NONE, 0, 215), pose(toad, NONE, 0, 270)));
        this.row(context, server, "alex_espectros", 5.0, 11.0, List.of(pose("spectre", NONE, 0, 215, high(1.6)), pose("spectre", NONE, 0, 180, high(1.6)), pose("spectre", NONE, 0, 270, high(1.6))));
        this.row(context, server, "alex_fundos", 2.2, 7.0, List.of(pose("murmur", NONE, 0, 215), pose("murmur", NONE, 0, 270), pose("skreecher", NONE, 0, 215), pose("skreecher", NONE, 0, 215, high(0.3).andThen(marks(1 | 4)).andThen(store(200))), pose("skreecher", NONE, 0, 270, high(0.3).andThen(marks(1)).andThen(store(120)))));
        this.row(context, server, "alex_submineradores", 1.8, 5.0, List.of(pose(miner, NONE, 0, 215, color(0)), pose(miner, NONE, 0, 215, color(1)), pose(miner, NONE, 0, 180, color(2)), pose(miner, NONE, 0, 270, color(1).andThen(marks(4)))));
        this.row(context, server, "alex_mungos", 1.9, 6.0, List.of(pose(mungus, NONE, 0, 215, carrying(Mungus.Shroom.RED, 1)), pose(mungus, NONE, 0, 215, carrying(Mungus.Shroom.BROWN, 3)), pose(mungus, NONE, 0, 270, carrying(Mungus.Shroom.CRIMSON, 5)), pose(mungus, NONE, 0, 180, carrying(Mungus.Shroom.WARPED, 5)), pose(mungus, NONE, 0, 215, carrying(Mungus.Shroom.WARPED, 0).andThen((mob, level) -> mob.setBaby(true)))));
    }

    /** Todas com a cabeça ligada, fazendo o que fazem. */
    private void scenes(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("gamemode spectator @a");
        // o murmur manda a cabeça e o cosmaw leva um aldeão
        server.runCommand("tp @a 0 " + (Y + 3) + " -11 0 8");
        Mob[] hunter = new Mob[2], prey = new Mob[2];
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            hunter[0] = live(level, "murmur", 7.0, 0.0, 2.0, 90.0F);
            prey[0] = target(level, -2.0, 0.0, 3.0);
        });
        for (int i = 1; i <= 24; i++) {
            server.runOnServer(s -> hunter[0].setTarget(prey[0]));
            context.waitTicks(4);
            if (i % 4 == 0) context.takeScreenshot("mowz_alex_murmur_" + i / 4);
        }
        this.clear(context, server);
        // o sapo e o mosquito, o enderiófago e a vaca, o mungo e o cogumelo
        fill(server, 24, -1, -1, Blocks.MYCELIUM.defaultBlockState());
        server.runCommand("tp @a 0 " + (Y + 2) + " -7 0 10");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            hunter[0] = live(level, "warped_toad", 5.0, 0.0, 1.0, 90.0F);
            prey[0] = spawn(level, Kind.byId("crimson_mosquito").type(), 0.5, 270.0F);
            prey[0].setPos(0.5, Y + 0.6, 1.0);
            strong(prey[0]);
            hunter[1] = live(level, "enderiophage", -3.0, 1.0, 2.0, 0.0F);
            prey[1] = spawn(level, Kind.byId("endergrade").type(), -4.0, 215.0F);
            strong(prey[1]);
        });
        for (int i = 1; i <= 18; i++) {
            server.runOnServer(s -> {
                hunter[0].setTarget(prey[0]);
                if (free(hunter[1])) hunter[1].setTarget(prey[1]);
            });
            context.waitTicks(3);
            if (i % 2 == 0) context.takeScreenshot("mowz_alex_cacam_" + i / 2);
        }
        this.clear(context, server);
        server.runCommand("tp @a 0 " + (Y + 2) + " -8 0 5");
        Mungus[] beamer = new Mungus[1];
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            beamer[0] = live(level, "mungus", 4.0, 0.0, 1.0, 90.0F);
            beamer[0].carry(Mungus.Shroom.RED, 4);
            level.setBlock(new BlockPos(-3, Y, 2), Blocks.RED_MUSHROOM.defaultBlockState(), Block.UPDATE_CLIENTS);
            Cosmaw whale = live(level, "cosmaw", -6.0, 3.0, 6.0, 215.0F);
            LivingEntity cargo = spawn(level, EntityTypes.VILLAGER, -6.0, 215.0F);
            cargo.startRiding(whale, true, false);
            whale.setNoAi(true);
        });
        for (int i = 1; i <= 14; i++) {
            server.runOnServer(s -> {
                if (beamer[0].beam() == null) beamer[0].refresh();
            });
            context.waitTicks(20);
            if (i % 3 == 2) context.takeScreenshot("mowz_alex_mungo_" + (i + 1) / 3);
        }
        this.clear(context, server);
        fill(server, 24, -1, 12, Blocks.AIR.defaultBlockState());
        fill(server, 24, -1, -1, Blocks.DEEPSLATE.defaultBlockState());
        // o subminerador numa parede de pedra com ferro dentro, o skreecher no teto e o espectro na guia
        server.runCommand("tp @a 0 " + (Y + 2) + " -8 0 5");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            for (int x = 1; x <= 9; x++) for (int y = 0; y <= 5; y++) for (int z = 3; z <= 6; z++) level.setBlock(new BlockPos(x, Y + y, z), (y == 1 && z == 4 && x % 3 == 0 ? Blocks.IRON_ORE : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int x = -9; x <= 0; x++) for (int z = -3; z <= 9; z++) level.setBlock(new BlockPos(x, Y + 5, z), Blocks.SCULK.defaultBlockState(), Block.UPDATE_CLIENTS);
            Underminer miner = live(level, "underminer", 4.0, 0.0, 0.0, 0.0F);
            miner.setVariant(0);
            hunter[0] = live(level, "skreecher", -4.0, 2.0, 1.0, 215.0F);
            prey[0] = target(level, -4.0, 0.0, 3.0);
        });
        for (int i = 1; i <= 16; i++) {
            server.runOnServer(s -> hunter[0].setTarget(prey[0]));
            context.waitTicks(10);
            if (i % 4 == 0) context.takeScreenshot("mowz_alex_mina_" + i / 4);
        }
        this.clear(context, server);
        fill(server, 24, 0, 12, Blocks.AIR.defaultBlockState());
        server.runCommand("tp @a 0 " + (Y + 3) + " -12 0 0");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            LivingEntity holder = spawn(level, EntityTypes.VILLAGER, 3.0, 215.0F);
            Spectre ray = live(level, "spectre", -2.0, 5.0, 2.0, 90.0F);
            ray.setNoAi(true);
            ray.setLeashedTo(holder, true);
            for (int i = 0; i < 7; i++) live(level, "cosmic_cod", 6.0 - i * 0.7, 2.0 + i % 3, 5.0 - i % 2, 90.0F);
        });
        context.waitTicks(30);
        context.takeScreenshot("mowz_alex_guia_1");
        context.waitTicks(20);
        context.takeScreenshot("mowz_alex_guia_2");
        this.clear(context, server);
        server.runCommand("gamemode creative @a");
    }

    private static boolean free(Mob phage) {
        return phage.isAlive() && ((Enderiophage) phage).held() == null && !((Enderiophage) phage).isEyeless();
    }

    private void items(ClientGameTestContext context, TestServerContext server) {
        this.chest(context, server, IceItems.ALL.indexOf(AlexItems.CAPSID), "mowz_alex_itens_2");
        server.runCommand("tp @a 0 " + (Y + 0.6) + " -3 0 5");
        server.runOnServer(s -> {
            for (int i = 0; i < 3; i++) {
                var stand = EntityTypes.ARMOR_STAND.create(s.overworld(), EntitySpawnReason.COMMAND);
                stand.snapTo(1.5 - i * 1.5, Y, 0.5, new float[] {180.0F, 250.0F, 0.0F}[i], 0.0F);
                stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(AlexItems.UNSETTLING_KIMONO));
                stand.setShowArms(true);
                s.overworld().addFreshEntity(stand);
            }
        });
        context.waitTicks(8);
        context.takeScreenshot("mowz_alex_quimono");
        this.clear(context, server);
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "alex_picareta", AlexItems.GHOSTLY_PICKAXE, null, player -> {});
        this.held(context, server, "alex_vara", AlexItems.CHORUS_ON_A_STICK, null, player -> {});
        this.fly(server, true);
        // montado no endergrade, visto de fora
        server.runOnServer(s -> {
            Endergrade ridden = live(s.overworld(), "endergrade", 0.0, 1.0, 0.0, 0.0F);
            ridden.saddle(true);
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.startRiding(ridden, true, true);
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(10);
        context.takeScreenshot("mowz_alex_montado");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().stopRiding());
        this.clear(context, server);
    }

    @SuppressWarnings("unchecked")
    private static <T extends MowzieCreature> T live(ServerLevel level, String id, double x, double y, double z, float yaw) {
        T mob = (T) spawn(level, Kind.byId(id).type(), x, yaw);
        mob.setNoAi(false);
        mob.setPos(x, Y + y, z);
        return mob;
    }

    private static void strong(LivingEntity mob) {
        mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);
        mob.setHealth(1000.0F);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> marks(int bits) {
        return (mob, level) -> call(mob, "mark", bits, true);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> carrying(Mungus.Shroom shroom, int count) {
        return (mob, level) -> ((Mungus) mob).carry(shroom, count);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> wearing(Item head, Item main, Item off) {
        return (mob, level) -> {
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(head));
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(main));
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(off));
        };
    }
}
