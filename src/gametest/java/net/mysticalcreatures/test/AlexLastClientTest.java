package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.AlexBlocks;
import net.mysticalcreatures.entity.alex.*;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.AlexItems;
import net.mysticalcreatures.item.IceItems;

/** As onze últimas do Alex's Mobs em fotos: paradas, de lado, filhotes, golpes e em ação; os tiros, os itens e os círculos na areia. */
public class AlexLastClientTest extends AlexClientTest {
    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        fill(server, 40, -1, -1, Blocks.SNOW_BLOCK.defaultBlockState());
        context.waitTicks(20);
        this.rows(context, server);
        this.young(context, server);
        this.blows(context, server);
        this.scenes(context, server);
        this.shots(context, server);
        this.items(context, server);
    }

    private static final BiConsumer<MowzieCreature, ServerLevel> BABY = (mob, level) -> mob.setBaby(true);

    private void rows(ClientGameTestContext context, TestServerContext server) {
        String bun = "bunfungus", drop = "dropbear", flutter = "flutter", frost = "froststalker", guster = "guster", roller = "rocky_roller", tusk = "tusklin", bones = "skelewag", bird = "sunbird";
        this.row(context, server, "alex_bunfungo", 2.8, 8.0, List.of(pose(bun, NONE, 0, 215), pose(bun, NONE, 0, 270), pose(bun, NONE, 0, 215, marks(1)), pose(bun, NONE, 0, 215, (mob, level) -> mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CARROT)))));
        this.row(context, server, "alex_dropbear", 2.8, 8.0, List.of(pose(drop, NONE, 0, 215), pose(drop, NONE, 0, 270), pose(drop, NONE, 0, 215, high(1.5).andThen((mob, level) -> ((DropBear) mob).hang(true)))));
        this.row(context, server, "alex_flutter", 1.1, 3.4, List.of(pose(flutter, NONE, 0, 215), pose(flutter, NONE, 0, 270), pose(flutter, NONE, 0, 215, (mob, level) -> ((Flutter) mob).pot(true)), pose(flutter, NONE, 0, 215, high(0.4).andThen((mob, level) -> call(mob, "setFlying", true))), pose(flutter, NONE, 0, 215, BABY)));
        this.row(context, server, "alex_espreitador", 1.9, 6.0, List.of(pose(frost, NONE, 0, 215, spiked(true)), pose(frost, NONE, 0, 270, spiked(true)), pose(frost, NONE, 0, 215, spiked(false)), pose(frost, NONE, 0, 215, spiked(true).andThen(marks(2))), pose(frost, NONE, 0, 215, BABY)));
        this.row(context, server, "alex_guster", 2.2, 7.0, List.of(pose(guster, NONE, 0, 180, color(0)), pose(guster, NONE, 0, 215, color(1)), pose(guster, NONE, 0, 180, color(2))));
        this.row(context, server, "alex_rolador", 2.1, 6.0, List.of(pose(roller, NONE, 0, 215), pose(roller, NONE, 0, 270), pose(roller, NONE, 0, 215, marks(2)), pose(roller, NONE, 0, 215, marks(1))));
        this.row(context, server, "alex_tusklin", 3.2, 9.0, List.of(pose(tusk, NONE, 0, 215), pose(tusk, NONE, 0, 270, (mob, level) -> ((Tusklin) mob).saddle(true)), pose(tusk, NONE, 0, 215, (mob, level) -> {
            ((Tusklin) mob).saddle(true);
            ((Tusklin) mob).shoe(true);
        }), pose(tusk, NONE, 0, 215, BABY)));
        this.row(context, server, "alex_mar", 4.0, 9.0, List.of(pose("sea_bear", NONE, 0, 215), pose(bones, NONE, 0, 235, color(0).andThen(high(0.5))), pose(bones, NONE, 0, 270, color(1).andThen(high(0.5)))));
        this.row(context, server, "alex_passaro", 4.6, 9.0, List.of(pose(bird, NONE, 0, 215, high(1.0)), pose(bird, NONE, 0, 180, high(1.0)), pose(bird, NONE, 0, 270, high(1.0))));
    }

    /** Os filhotes das fatias de antes, que agora encolhem. */
    private void young(ClientGameTestContext context, TestServerContext server) {
        this.row(context, server, "alex_filhotes", 3.4, 10.0, List.of(pose("laviathan", NONE, 0, 235, BABY), pose("endergrade", NONE, 0, 215, BABY.andThen(high(0.6))), pose("cosmaw", NONE, 0, 215, BABY.andThen(high(0.6))), pose("mungus", NONE, 0, 215, BABY), pose("warped_toad", NONE, 0, 215, BABY)));
    }

    private void blows(ClientGameTestContext context, TestServerContext server) {
        this.row(context, server, "alex_golpes_1", 2.8, 9.0, List.of(pose("bunfungus", MowzAnim.BUNFUNGUS_SLAM, 6, 215), pose("bunfungus", MowzAnim.BUNFUNGUS_BELLY, 6, 250), pose("dropbear", MowzAnim.DROPBEAR_BITE, 6, 215), pose("dropbear", MowzAnim.DROPBEAR_SWIPE_L, 8, 215), pose("dropbear", MowzAnim.DROPBEAR_JUMPUP, 8, 215)));
        this.row(context, server, "alex_golpes_2", 2.8, 9.0, List.of(pose("froststalker", MowzAnim.FROSTSTALKER_BITE, 5, 215, spiked(true)), pose("froststalker", MowzAnim.FROSTSTALKER_SHOVE, 8, 215, spiked(true)), pose("froststalker", MowzAnim.FROSTSTALKER_SLASH_L, 7, 215, spiked(true).andThen(marks(2))), pose("skelewag", MowzAnim.SKELEWAG_STAB, 6, 250, high(0.5)), pose("skelewag", MowzAnim.SKELEWAG_SLASH, 8, 250, high(0.5))));
        this.row(context, server, "alex_golpes_3", 3.4, 10.0, List.of(pose("tusklin", MowzAnim.TUSKLIN_FLING, 6, 215), pose("tusklin", MowzAnim.TUSKLIN_BUCK, 6, 250), pose("tusklin", MowzAnim.TUSKLIN_RUT, 14, 250), pose("sea_bear", MowzAnim.SEABEAR_POINT, 20, 215)));
    }

    /** Vivas: a centopeia na curva, o rolador rolando, o guster girando a vaca, o sunbird brilhando e o urso no fundo da água. */
    private void scenes(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("gamemode spectator @a");
        fill(server, 24, -1, -1, Blocks.STONE.defaultBlockState());
        server.runCommand("tp @a 0 " + (Y + 3) + " -7 0 25");
        Mob[] actors = new Mob[3], prey = new Mob[1];
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            actors[0] = live(level, "centipede", 7.0, 0.0, 5.0, 90.0F);
            prey[0] = target(level, -4.0, 0.0, 0.0);
        });
        for (int i = 1; i <= 12; i++) {
            server.runOnServer(s -> actors[0].setTarget(prey[0]));
            context.waitTicks(4);
            if (i % 3 == 0) context.takeScreenshot("mowz_alex_centopeia_" + i / 3);
        }
        this.clear(context, server);
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            actors[0] = live(level, "rocky_roller", 5.0, 0.0, 2.0, 90.0F);
            actors[1] = live(level, "guster", -3.0, 0.0, 2.0, 180.0F);
            prey[0] = spawn(level, EntityTypes.COW, -4.5, 0.0F) instanceof Mob cow ? cow : null;
            prey[0].setNoAi(false);
            prey[0].setPos(-4.5, Y, 2.0);
            for (int x = 0; x <= 2; x++) level.setBlock(new BlockPos(0, Y + x, 2), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        context.waitTicks(10);
        for (int i = 1; i <= 12; i++) {
            server.runOnServer(s -> {
                actors[1].setTarget(prey[0]);
                if (!((RockyRoller) actors[0]).isRolling()) {
                    turn(actors[0], 90.0F);
                    ((RockyRoller) actors[0]).roll(40);
                }
            });
            context.waitTicks(3);
            if (i % 2 == 0) context.takeScreenshot("mowz_alex_rolam_" + i / 2);
        }
        this.clear(context, server);
        fill(server, 24, 0, 4, Blocks.AIR.defaultBlockState());
        server.runCommand("tp @a 0 " + (Y + 3) + " -12 0 -5");
        server.runOnServer(s -> {
            actors[0] = live(s.overworld(), "sunbird", 0.0, 5.0, 3.0, 215.0F);
            actors[0].setNoAi(true);
            call(actors[0], "mark", 1, true);
        });
        context.waitTicks(12);
        context.takeScreenshot("mowz_alex_brilho_1");
        context.waitTicks(14);
        context.takeScreenshot("mowz_alex_brilho_2");
        this.clear(context, server);
        // o fundo do mar: o urso, o skelewag com o afogado e o círculo
        fill(server, 20, -1, -1, Blocks.SAND.defaultBlockState());
        fill(server, 20, -2, -2, Blocks.STONE.defaultBlockState());
        fill(server, 20, 0, 6, Blocks.WATER.defaultBlockState());
        server.runCommand("tp @a 0 " + (Y + 2) + " -7 0 10");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            level.setBlock(new BlockPos(1, Y - 1, -1), AlexBlocks.SAND_CIRCLE.defaultBlockState(), Block.UPDATE_CLIENTS);
            actors[0] = live(level, "sea_bear", 4.0, 1.0, 3.0, 145.0F);
            actors[0].setNoAi(true);
            actors[1] = live(level, "skelewag", -4.0, 1.5, 3.0, 235.0F);
            actors[1].setNoAi(true);
            LivingEntity rider = spawn(level, EntityTypes.DROWNED, -4.0, 235.0F);
            rider.startRiding(actors[1], true, false);
        });
        context.waitTicks(20);
        context.takeScreenshot("mowz_alex_fundo_do_mar");
        this.clear(context, server);
        fill(server, 20, 0, 6, Blocks.AIR.defaultBlockState());
        server.runCommand("gamemode creative @a");
    }

    private void shots(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 0.4) + " -3.5 0 0");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            AlexShot.Flavor[] flavors = {AlexShot.Flavor.SAND, AlexShot.Flavor.ICE, AlexShot.Flavor.POLLEN};
            for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) {
                AlexShot shot = AlexShot.shoot(level, flavors[i], null, new Vec3(1.5 - i * 1.5, Y + 1.6 + j * 0.8, 0.0), new Vec3(j == 0 ? 1.0 : 0.3, 0.0, 0.3), 0.001, null);
                shot.setNoGravity(true);
            }
        });
        context.waitTicks(3);
        context.takeScreenshot("mowz_alex_tiros_2");
        server.runOnServer(s -> s.overworld().getEntitiesOfClass(AlexShot.class, new AABB(-16.0, Y - 4.0, -16.0, 16.0, Y + 16.0, 16.0)).forEach(AlexShot::discard));
        context.waitTicks(2);
    }

    private void items(ClientGameTestContext context, TestServerContext server) {
        this.chest(context, server, IceItems.ALL.indexOf(AlexItems.CENTIPEDE_LEG), "mowz_alex_itens_3");
        fill(server, 6, -1, -1, Blocks.SAND.defaultBlockState());
        server.runCommand("tp @a 0 " + (Y + 0.8) + " -3.4 0 10");
        server.runOnServer(s -> {
            s.overworld().setBlock(new BlockPos(1, Y - 1, -1), AlexBlocks.SAND_CIRCLE.defaultBlockState(), Block.UPDATE_CLIENTS);
            s.overworld().setBlock(new BlockPos(-2, Y - 1, -1), AlexBlocks.RED_SAND_CIRCLE.defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int i = 0; i < 4; i++) {
                var stand = EntityTypes.ARMOR_STAND.create(s.overworld(), EntitySpawnReason.COMMAND);
                stand.snapTo(2.1 - i * 1.4, Y, 1.0, new float[] {180.0F, 230.0F, 0.0F, 180.0F}[i], 0.0F);
                stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(i == 0 || i == 2 ? AlexItems.SOMBRERO : AlexItems.FROSTSTALKER_HELMET));
                if (i != 0) stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(AlexItems.ROCKY_CHESTPLATE));
                stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(AlexItems.CENTIPEDE_LEGGINGS));
                stand.setShowArms(true);
                s.overworld().addFreshEntity(stand);
            }
        });
        context.waitTicks(8);
        context.takeScreenshot("mowz_alex_armaduras");
        this.clear(context, server);
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "alex_espada", AlexItems.SKELEWAG_SWORD, null, player -> player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND));
        this.held(context, server, "alex_vaso", AlexItems.POTTED_FLUTTER, null, player -> {});
        // rolando dentro do peitoral, visto de fora, e montado no tusklin
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(AlexItems.ROCKY_CHESTPLATE));
            player.setSprinting(true);
        });
        context.waitTicks(4);
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setSprinting(true));
        context.waitTicks(6);
        context.takeScreenshot("mowz_alex_rola_jogador");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.addEffect(new MobEffectInstance(AlexEffects.SUNBIRD_BLESSING, 200));
            player.addEffect(new MobEffectInstance(AlexEffects.EARTHQUAKE, 200));
            player.addEffect(new MobEffectInstance(AlexEffects.SUNBIRD_CURSE, 200));
            Tusklin pig = live(s.overworld(), "tusklin", player.getX(), 0.0, player.getZ(), player.getYRot());
            pig.saddle(true);
            player.startRiding(pig, true, true);
        });
        context.waitTicks(10);
        context.takeScreenshot("mowz_alex_montado_2");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().stopRiding());
        this.clear(context, server);
        this.fly(server, true);
    }

    @SuppressWarnings("unchecked")
    private static <T extends MowzieCreature> T live(ServerLevel level, String id, double x, double y, double z, float yaw) {
        T mob = (T) spawn(level, Kind.byId(id).type(), x, yaw);
        mob.setNoAi(false);
        mob.setPos(x, Y + y, z);
        return mob;
    }

    private static BiConsumer<MowzieCreature, ServerLevel> marks(int bits) {
        return (mob, level) -> call(mob, "mark", bits, true);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> spiked(boolean spikes) {
        return (mob, level) -> ((Froststalker) mob).grow(spikes);
    }
}
