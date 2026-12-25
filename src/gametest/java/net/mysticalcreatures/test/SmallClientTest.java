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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.SmallBlocks;
import net.mysticalcreatures.client.small.Band;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.entity.small.*;
import net.mysticalcreatures.item.IceItems;
import net.mysticalcreatures.item.SmallItems;

/** As criaturas da fatia 29 em fotos: paradas, de lado, filhotes, golpes e ofícios; os blocos, os itens, a mochila com o sporeling e a banda tocando. */
public class SmallClientTest extends AlexClientTest {
    private static final BiConsumer<MowzieCreature, ServerLevel> PLAIN = (mob, level) -> grown(mob), BABY = (mob, level) -> ((SmallCreature) mob).setBaby(true);

    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        fill(server, 40, -1, -1, Blocks.GRASS_BLOCK.defaultBlockState());
        context.waitTicks(20);
        this.rows(context, server);
        this.folk(context, server);
        this.blocks(context, server);
        this.items(context, server);
        this.riders(context, server);
        this.band(context, server);
    }

    private static void grown(MowzieCreature mob) {
        ((SmallCreature) mob).setBaby(false);
        if (mob instanceof Cactem cactem) cactem.setElder(false);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> skin(int variant) {
        return PLAIN.andThen((mob, level) -> mob.setVariant(variant));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> holding(net.minecraft.world.item.Item item) {
        return (mob, level) -> mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> mark(String field) {
        return (mob, level) -> {
            try {
                var bits = mob.getClass().getDeclaredField(field);
                bits.setAccessible(true);
                call(mob, "mark", bits.getInt(null), true);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(field, e);
            }
        };
    }

    private void rows(ClientGameTestContext context, TestServerContext server) {
        String whale = "end_whale", cactem = "cactem", shell = "cindershell", yeti = "glacier_yeti", spore = "sporeling", fluffy = "snuffle";
        this.row(context, server, "small_baleia", 5.0, 9.0, List.of(pose(whale, NONE, 0, 215, high(1.0)), pose(whale, NONE, 0, 250, high(1.0)), pose(whale, NONE, 0, 250, high(0.4).andThen((mob, level) -> ((EndWhale) mob).saddle(true)))));
        this.row(context, server, "small_cactem_1", 1.4, 5.0, List.of(pose(cactem, NONE, 0, 215, PLAIN), pose(cactem, NONE, 0, 270, PLAIN), pose(cactem, NONE, 0, 215, PLAIN.andThen(mark("ARMED"))), pose(cactem, NONE, 0, 215, BABY),
                pose(cactem, NONE, 0, 215, PLAIN.andThen((mob, level) -> ((Cactem) mob).setElder(true)))));
        this.row(context, server, "small_cactem_2", 1.4, 5.0, List.of(pose(cactem, MowzAnim.CACTEM_THROW, 4, 235, PLAIN), pose(cactem, MowzAnim.CACTEM_THROW, 8, 235, PLAIN), pose(cactem, MowzAnim.CACTEM_HEAL, 20, 180, PLAIN.andThen((mob, level) -> ((Cactem) mob).setElder(true))),
                pose(cactem, NONE, 0, 200, PLAIN.andThen((mob, level) -> ((Cactem) mob).setElder(true)).andThen(mark("DEALING")))));
        this.row(context, server, "small_casco_1", 2.4, 7.0, List.of(pose(shell, NONE, 0, 215, PLAIN), pose(shell, NONE, 0, 270, PLAIN), pose(shell, NONE, 0, 215, PLAIN.andThen((mob, level) -> ((Cindershell) mob).setFurnace(true))), pose(shell, NONE, 0, 215, BABY)));
        this.row(context, server, "small_casco_2", 2.4, 7.0, List.of(pose(shell, MowzAnim.CINDERSHELL_EAT, 16, 215, PLAIN.andThen(holding(Items.WARPED_FUNGUS))), pose(shell, MowzAnim.CINDERSHELL_EAT, 16, 215, BABY.andThen(holding(Items.CRIMSON_FUNGUS))), pose(shell, MowzAnim.CINDERSHELL_DIE, 14, 215, PLAIN)));
        this.row(context, server, "small_lilytad", 1.5, 5.0, List.of(pose("lilytad", NONE, 0, 215, skin(0)), pose("lilytad", NONE, 0, 270, skin(1)), pose("lilytad", NONE, 0, 215, skin(2)), pose("lilytad", NONE, 0, 215, (mob, level) -> ((Lilytad) mob).shear(9000))));
        this.row(context, server, "small_minipad", 1.2, 4.0, List.of(pose("minipad", NONE, 0, 215, skin(0)), pose("minipad", NONE, 0, 270, skin(1)), pose("minipad", NONE, 0, 215, skin(2)), pose("minipad", NONE, 0, 215, (mob, level) -> ((Minipad) mob).shear(9000)), pose("minipad", NONE, 0, 215, skin(0).andThen(mark("GLOWING")))));
        this.row(context, server, "small_sporeling_1", 1.0, 4.0, List.of(pose(spore, NONE, 0, 215, skin(0)), pose(spore, NONE, 0, 270, skin(1)), pose(spore, NONE, 0, 215, skin(2)), pose(spore, NONE, 0, 215, skin(3)), pose(spore, NONE, 0, 215, skin(4)), pose(spore, NONE, 0, 215, skin(5))));
        this.row(context, server, "small_sporeling_2", 1.1, 4.0, List.of(pose(spore, MowzAnim.SPORELING_WAVE, 16, 200, skin(0)), pose(spore, MowzAnim.SPORELING_BITE, 4, 215, skin(2)), pose(spore, MowzAnim.SPORELING_CONVERT, 20, 200, skin(1).andThen(holding(Items.IRON_HELMET))),
                pose(spore, NONE, 0, 200, skin(1).andThen((mob, level) -> mob.setInSittingPose(true)))));
        this.row(context, server, "small_yeti_1", 2.6, 8.0, List.of(pose(yeti, NONE, 0, 215, PLAIN), pose(yeti, NONE, 0, 270, PLAIN), pose(yeti, NONE, 0, 215, BABY), pose(yeti, MowzAnim.GLACIER_ATTACK, 8, 215, PLAIN)));
        this.row(context, server, "small_yeti_2", 2.6, 8.0, List.of(pose(yeti, MowzAnim.GLACIER_ATTACK, 14, 215, PLAIN), pose(yeti, MowzAnim.GLACIER_EAT, 12, 200, PLAIN.andThen(holding(Items.MELON_SLICE))), pose(yeti, MowzAnim.GLACIERBABY_EAT, 10, 200, BABY.andThen(holding(Items.SWEET_BERRIES)))));
        List<Pose> hair = new ArrayList<>(), ice = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            hair.add(pose(fluffy, NONE, 0, i == 1 ? 270 : 215, PLAIN.andThen(store(i)).andThen((mob, level) -> ((Snuffle) mob).setFrosty(false))));
            ice.add(pose(fluffy, NONE, 0, i == 1 ? 180 : 215, PLAIN.andThen(store(i)).andThen((mob, level) -> ((Snuffle) mob).setFrosty(true))));
        }
        this.row(context, server, "small_snuffle_1", 2.1, 6.0, hair);
        this.row(context, server, "small_snuffle_2", 2.1, 6.0, ice);
        this.row(context, server, "small_snuffle_3", 2.1, 6.0, List.of(pose(fluffy, NONE, 0, 215, PLAIN.andThen((mob, level) -> ((Snuffle) mob).shear(9000))), pose(fluffy, NONE, 0, 215, BABY), pose(fluffy, NONE, 0, 200, PLAIN.andThen(mark("LICKING"))), pose(fluffy, MowzAnim.SNUFFLE_SHAKE, 14, 180, PLAIN)));
        this.row(context, server, "small_fada", 1.0, 3.4, List.of(pose("meadow_pixie", NONE, 0, 215, skin(0).andThen(high(0.6))), pose("meadow_pixie", NONE, 0, 270, skin(1).andThen(high(0.6))), pose("meadow_pixie", NONE, 0, 215, skin(2).andThen(high(0.6)))));
        this.row(context, server, "small_guarda", 1.2, 3.4, List.of(pose("bee_guard", NONE, 0, 215, high(0.5)), pose("bee_guard", NONE, 0, 270, high(0.5)), pose("bee_guard", MowzAnim.BEEGUARD_STING, 6, 250, high(0.5))));
        this.row(context, server, "small_abelha", 1.1, 3.8, List.of(pose("tamed_bee", NONE, 0, 215, high(0.5)), pose("tamed_bee", NONE, 0, 270, high(0.5)), pose("tamed_bee", NONE, 0, 215, high(0.5).andThen(holding(Items.POPPY)).andThen((mob, level) -> {
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        })), pose("tamed_bee", NONE, 0, 215, (mob, level) -> {
            ((TamedBee) mob).tame(level.players().getFirst());
            call(mob, "command", 1);
        }), pose("tamed_bee", MowzAnim.TAMEDBEE_STING, 5, 250, high(0.5))));
    }

    /** Os ribbits, um ofício por vez, os instrumentos e os guarda-chuvas. */
    private void folk(ClientGameTestContext context, TestServerContext server) {
        String frog = "ribbit";
        List<Pose> crafts = new ArrayList<>(), music = new ArrayList<>(), rain = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            crafts.add(pose(frog, NONE, 0, i == 1 ? 270 : 215, skin(i)));
            rain.add(pose(frog, NONE, 0, 200, skin(i).andThen(mark("SHELTERED"))));
            if (i < 4) music.add(pose(frog, NONE, 0, 200, skin(0).andThen(store(i + 1))));
        }
        this.row(context, server, "small_ribbit_1", 1.0, 3.6, crafts);
        this.row(context, server, "small_ribbit_2", 1.2, 3.8, music);
        this.row(context, server, "small_ribbit_3", 1.3, 4.6, rain);
        this.row(context, server, "small_ribbit_4", 1.4, 4.2, List.of(pose(frog, MowzAnim.RIBBIT_WATER, 18, 235, skin(1)), pose(frog, MowzAnim.RIBBIT_SPELL, 12, 200, skin(4)), pose(frog, NONE, 0, 235, skin(2).andThen(mark("FISHING"))), pose(frog, NONE, 0, 200, skin(3).andThen(mark("FALLING")))));
    }

    private void blocks(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 2) + " -4.6 0 22");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            for (int i = 0; i < 3; i++) {
                level.setBlock(new BlockPos(4 - i, Y - 1, -1), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(4 - i, Y, -1), SmallBlocks.WATERLILIES.get(i).defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(-i, Y, -1), SmallBlocks.POTTED.get(i).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            List<BlockState> row = List.of(SmallBlocks.CINDER_FURNACE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), SmallBlocks.SNUFFLE_FLUFF.defaultBlockState(), SmallBlocks.FROSTY_FLUFF.defaultBlockState(), SmallBlocks.SNUFFLE_CARPET.defaultBlockState(),
                    SmallBlocks.FROSTY_CARPET.defaultBlockState(), SmallBlocks.MOSSY_OAK_PLANKS.defaultBlockState(), SmallBlocks.SWAMP_LANTERN.defaultBlockState(), SmallBlocks.BROWN_TOADSTOOL.defaultBlockState(), SmallBlocks.RED_TOADSTOOL.defaultBlockState(), SmallBlocks.TOADSTOOL_STEM.defaultBlockState());
            for (int i = 0; i < row.size(); i++) level.setBlock(new BlockPos(5 - i, Y, 1), row.get(i), Block.UPDATE_CLIENTS);
            for (int y = 1; y < 3; y++) level.setBlock(new BlockPos(-1, Y + y, 1), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(-2, Y + 2, 1), SmallBlocks.RED_TOADSTOOL.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(-3, Y + 2, 1), SmallBlocks.RED_TOADSTOOL.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(-2, Y + 1, 1), SmallBlocks.SWAMP_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_CLIENTS);
        });
        context.waitTicks(12);
        context.takeScreenshot("mowz_small_blocos");
        fill(server, 8, 0, 4, Blocks.AIR.defaultBlockState());
        fill(server, 8, -1, -1, Blocks.GRASS_BLOCK.defaultBlockState());
        this.clear(context, server);
    }

    private void items(ClientGameTestContext context, TestServerContext server) {
        this.chest(context, server, IceItems.ALL.indexOf(SmallItems.CACTEM_SPEAR), "mowz_small_itens");
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "small_lanca", SmallItems.CACTEM_SPEAR, SmallItems.FLOWER_CROWN, player -> player.startUsingItem(InteractionHand.MAIN_HAND));
        this.held(context, server, "small_maraca", SmallItems.MARACA, SmallItems.GLOWING_FLOWER_CROWN, player -> player.startUsingItem(InteractionHand.MAIN_HAND));
        this.held(context, server, "small_espada", SmallItems.CINDER_SWORD, null, player -> SmallItems.CinderSword.ignite(player.getMainHandItem(), player.level()));
        // a lança voando
        this.fly(server, true);
        server.runCommand("tp @a 0 " + (Y + 0.4) + " -3.5 0 0");
        server.runOnServer(s -> {
            for (int i = 0; i < 2; i++) {
                CactemSpear spear = new CactemSpear(s.overworld(), 1.0 - i * 2.0, Y + 2.0, 0.0, new ItemStack(SmallItems.CACTEM_SPEAR));
                spear.shoot(i == 0 ? 1.0 : 0.4, 0.0, i == 0 ? 0.1 : 1.0, 0.001F, 0.0F);
                spear.setNoGravity(true);
                s.overworld().addFreshEntity(spear);
            }
        });
        context.waitTicks(4);
        context.takeScreenshot("mowz_small_lancas");
        this.clear(context, server);
    }

    /** O sporeling na mochila, em pé e agachado, e a baleia levando o dono. */
    private void riders(ClientGameTestContext context, TestServerContext server) {
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SmallItems.SPORELING_BACKPACK));
        });
        context.waitTicks(10);
        context.takeScreenshot("mowz_small_mochila_1");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            Sporeling sporeling = spawn(s.overworld(), Kind.byId("sporeling").type(), 0.0, 0.0F);
            sporeling.setNoAi(false);
            sporeling.setSkin(Sporeling.Skin.RED);
            sporeling.tame(player);
            sporeling.climb(player);
        });
        context.waitTicks(16);
        boolean carried = context.computeOnClient(minecraft -> minecraft.player.getFirstPassenger() instanceof Sporeling);
        context.takeScreenshot("mowz_small_mochila_2");
        context.runOnClient(minecraft -> minecraft.options.keyShift.setDown(true));
        context.waitTicks(10);
        context.takeScreenshot("mowz_small_mochila_3");
        context.runOnClient(minecraft -> minecraft.options.keyShift.setDown(false));
        if (!carried) throw new AssertionError("o cliente não vê o sporeling nas costas");
        this.clear(context, server);
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            EndWhale whale = spawn(s.overworld(), Kind.byId("end_whale").type(), 0.0, player.getYRot());
            whale.setPos(0.0, Y + 3.0, 0.0);
            whale.setNoAi(false);
            whale.tame(player);
            whale.saddle(true);
            player.startRiding(whale, true, true);
        });
        context.waitTicks(10);
        context.runOnClient(minecraft -> {
            minecraft.options.keyUp.setDown(true);
            minecraft.player.setYRot(minecraft.player.getYRot() + 40.0F);
        });
        context.waitTicks(8);
        context.takeScreenshot("mowz_small_montado");
        context.runOnClient(minecraft -> {
            minecraft.options.keyUp.setDown(false);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        });
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().stopRiding());
        this.clear(context, server);
        this.fly(server, true);
    }

    /** Quatro ribbits de verdade se juntam e tocam: as cinco faixas correm juntas, e só se ouvem as dos instrumentos presentes. */
    private void band(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 1.2) + " -5 0 12");
        server.runOnServer(s -> {
            for (int i = 0; i < 4; i++) {
                Ribbit ribbit = (Ribbit) Kind.byId("ribbit").type().create(s.overworld(), EntitySpawnReason.COMMAND);
                ribbit.snapTo(3.0 - i * 2.0, Y, 1.0 + i % 2, 180.0F, 0.0F);
                ribbit.setCraft(Ribbit.Craft.NITWIT);
                s.overworld().addFreshEntity(ribbit);
            }
            // a armadura do suporte mostra a coroa e a mochila de costas
            var stand = EntityTypes.ARMOR_STAND.create(s.overworld(), EntitySpawnReason.COMMAND);
            stand.snapTo(-4.0, Y, 0.0, 0.0F, 0.0F);
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SmallItems.FLOWER_CROWN));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SmallItems.SPORELING_BACKPACK));
            s.overworld().addFreshEntity(stand);
            s.getPlayerList().getPlayers().getFirst().addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 200));
        });
        int heard = 0;
        for (int i = 0; i < 60 && heard < 4; i++) {
            context.waitTicks(20);
            heard = context.computeOnClient(minecraft -> Band.playing(true));
        }
        context.takeScreenshot("mowz_small_banda");
        int all = context.computeOnClient(minecraft -> Band.playing(false));
        if (heard != 4 || all != 5) throw new AssertionError("a banda toca " + all + " faixas, " + heard + " com alguém");
        this.clear(context, server);
        context.waitTicks(60);
        int left = context.computeOnClient(minecraft -> Band.playing(false));
        if (left != 0) throw new AssertionError("sem ninguém, ainda tocam " + left);
    }
}
