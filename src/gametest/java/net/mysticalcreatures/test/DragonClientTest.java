package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.DragonEgg;
import net.mysticalcreatures.entity.ice.Element;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.ice.Trophy;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;

/** Os três dragões do Ice and Fire em fotos: idades, cores, golpes, sono, voo, armadura, morte, e as peças deles. */
public class DragonClientTest extends IceClientTest {
    private static final String[] ALL = {"fire_dragon", "ice_dragon", "lightning_dragon"};

    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        MowzAnim none = MowzAnim.NONE;
        for (String id : ALL) {
            String name = "dragao_" + id.substring(0, id.indexOf('_'));
            this.row(context, server, name + "_1", 4.5, 11.0, List.of(pose(id, none, 0, 215, aged(0, true, 5)), pose(id, none, 0, 215, aged(1, false, 30)), pose(id, none, 0, 145, aged(2, false, 45))));
            this.row(context, server, name + "_2", 12.0, 20.0, List.of(pose(id, none, 0, 215, aged(3, false, 80)), pose(id, none, 0, 215, aged(0, true, 110))));
            this.row(context, server, name + "_3", 9.0, 18.0, List.of(pose(id, MowzAnim.DRAGON_BITE, 15, 215, aged(1, true, 60)), pose(id, MowzAnim.DRAGON_WING_BLAST, 24, 215, aged(2, false, 60)), pose(id, MowzAnim.DRAGON_ROAR, 20, 145, aged(3, true, 60))));
            this.row(context, server, name + "_4", 9.0, 18.0, List.of(pose(id, none, 0, 215, asleep(0)), pose(id, none, 0, 215, aged(1, true, 60).andThen((mob, level) -> mob.setInSittingPose(true))), pose(id, none, 0, 145, flying(2))));
            this.row(context, server, name + "_5", 9.0, 18.0, List.of(pose(id, none, 0, 215, armored(0, 1)), pose(id, none, 0, 145, armored(1, 3)), pose(id, MowzAnim.DRAGON_TAIL_WHACK, 20, 215, armored(2, 2))));
            this.row(context, server, name + "_6", 9.0, 18.0, List.of(pose(id, none, 0, 215, dead(0, 0)), pose(id, none, 0, 145, dead(1, 8))));
        }
        this.pieces(context, server);
        this.breaths(context, server);
        this.chest(context, server);
        this.chest(context, server, 54, "mowz_dragao_itens");
        this.blocks(context, server);
        this.company(context, server);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> aged(int variant, boolean female, int days) {
        return (mob, level) -> ((Dragon) mob).born(variant, female, days);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> asleep(int variant) {
        return aged(variant, false, 60).andThen((mob, level) -> ((Dragon) mob).setAsleep(true));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> flying(int variant) {
        return aged(variant, false, 60).andThen((mob, level) -> {
            mob.setNoGravity(true);
            mob.setPos(mob.getX(), mob.getY() + 3.0, mob.getZ());
            call(mob, "setFlying", true);
        });
    }

    private static BiConsumer<MowzieCreature, ServerLevel> armored(int variant, int set) {
        return aged(variant, true, 60).andThen((mob, level) -> {
            IceMount mount = (IceMount) mob;
            String metal = new String[] {"iron", "golden", "diamond", "copper"}[set - 1];
            String[] pieces = {"head", "neck", "body", "tail"};
            for (int i = 0; i < 4; i++) mount.pack().setItem(i + 1, new ItemStack(BuiltInRegistries.ITEM.getValue(MysticalCreatures.id(metal + "_dragon_armor_" + pieces[i]))));
            if (set == 1) mount.pack().setItem(0, new ItemStack(Items.BANNER.pick(net.minecraft.world.item.DyeColor.LIME)));
        });
    }

    private static BiConsumer<MowzieCreature, ServerLevel> dead(int variant, int decay) {
        return aged(variant, false, 60).andThen((mob, level) -> ((Dragon) mob).layDead(decay));
    }

    /** Os ovos de cada cor, os crânios no chão e na parede e as bolas do sopro. */
    private void pieces(ClientGameTestContext context, TestServerContext server) {
        this.effect(context, server, "dragao_ovos", 4.0, 0.6, 12, level -> {
            for (int i = 0; i < 12; i++) DragonEgg.lay(level, new Vec3(2.5 - i % 6, Y, 1.0 + i / 6 * 1.4), i, null);
        });
        this.effect(context, server, "dragao_cranios_1", 6.0, 1.0, 12, level -> {
            Trophy.Head[] heads = Trophy.Head.values();
            for (int i = 0; i < heads.length; i++) skull(level, heads[i], 4.8 - i * 2.4, false);
        });
        server.runOnServer(s -> { for (int x = -7; x <= 7; x++) for (int y = 0; y <= 4; y++) s.overworld().setBlock(new BlockPos(x, Y + y, 2), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS); });
        this.effect(context, server, "dragao_cranios_2", 6.0, 1.6, 12, level -> {
            Trophy.Head[] heads = Trophy.Head.values();
            for (int i = 0; i < heads.length; i++) skull(level, heads[i], 4.8 - i * 2.4, true);
        });
        server.runOnServer(s -> { for (int x = -7; x <= 7; x++) for (int y = 0; y <= 4; y++) s.overworld().setBlock(new BlockPos(x, Y + y, 2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); });
        this.effect(context, server, "dragao_bolas", 6.0, 1.0, 3, level -> {
            for (Element element : Element.values()) {
                String at = (2.6 - element.ordinal() * 2.6) + " " + (Y + 1.2) + " 1.0";
                level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(), "summon mysticalcreatures:dragon_charge " + at + " {Element:" + element.ordinal() + "}");
            }
        });
    }

    private static void skull(ServerLevel level, Trophy.Head head, double x, boolean wall) {
        Trophy.place(level, BlockPos.containing(x, wall ? Y + 1.0 : Y, 1.0), head, 80, 0.0F);
    }

    /** Cada um soprando num alvo ao longe, visto de lado. */
    private void breaths(ClientGameTestContext context, TestServerContext server) {
        for (String id : ALL) {
            server.runCommand("tp @a 0 " + (Y + 3.0) + " -17 0 6");
            Dragon[] own = new Dragon[1];
            server.runOnServer(s -> {
                Dragon dragon = (Dragon) Kind.byId(id).type().create(s.overworld(), EntitySpawnReason.COMMAND);
                dragon.snapTo(7.0, Y, 1.0, 90.0F, 0.0F);
                turn(dragon, 90.0F);
                dragon.setNoAi(true);
                dragon.born(0, true, 60);
                s.overworld().addFreshEntity(dragon);
                own[0] = dragon;
            });
            context.waitTicks(20);
            for (int i = 0; i < 65; i++) {
                server.runOnServer(s -> call(own[0], "blow", s.overworld(), new Vec3(-9.0, Y + 0.5, 1.0)));
                context.waitTick();
            }
            context.takeScreenshot("mowz_dragao_sopro_" + id.substring(0, id.indexOf('_')));
            this.clear(context, server);
        }
    }

    /** Os blocos dos três elementos, os montes de moedas, os lírios, o ninho e o ovo no gelo. */
    private void blocks(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            int i = 0;
            for (String ground : new String[] {"charred", "frozen", "crackled"}) for (String kind : new String[] {"dirt", "grass", "stone", "cobblestone", "gravel", "dirt_path"}) put(level, i++, ground + "_" + kind);
            for (String id : new String[] {"ash", "frozen_splinters", "dragon_ice", "dragon_ice_spikes", "gold_pile", "silver_pile", "copper_pile", "dragon_nest", "fire_lily", "frost_lily", "lightning_lily", "egg_in_ice"}) put(level, i++, id);
            level.setBlock(new BlockPos(1, Y, 8), IceBlocks.PILES.get(Element.FIRE).defaultBlockState().setValue(IceBlocks.Pile.LAYERS, 4), 2);
        });
        this.fly(server, true);
        server.runCommand("tp @a 0 " + (Y + 8) + " -5 0 52");
        context.waitTicks(15);
        context.takeScreenshot("mowz_dragao_blocos");
        server.runOnServer(s -> { for (int x = -9; x <= 9; x++) for (int z = 0; z <= 9; z++) s.overworld().setBlock(new BlockPos(x, Y, z), Blocks.AIR.defaultBlockState(), 2); });
        context.waitTicks(3);
    }

    private static void put(ServerLevel level, int index, String id) {
        level.setBlock(new BlockPos(7 - index % 8 * 2, Y, index / 8 * 2), BuiltInRegistries.BLOCK.getValue(MysticalCreatures.id(id)).defaultBlockState(), 2);
    }

    /** O dono com a tela do dragão, montado nele, voando, e com o filhote no ombro. */
    private void company(ClientGameTestContext context, TestServerContext server) {
        this.fly(server, false);
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        server.runCommand("tp @a 0 " + Y + " -8 0 5");
        Dragon[] own = new Dragon[2];
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            Dragon dragon = (Dragon) Kind.byId("fire_dragon").type().create(s.overworld(), EntitySpawnReason.COMMAND);
            dragon.snapTo(0.0, Y, 0.0, 0.0F, 0.0F);
            dragon.born(0, false, 60);
            s.overworld().addFreshEntity(dragon);
            dragon.tame(player);
            armored(0, 1).accept(dragon, s.overworld());
            dragon.setInSittingPose(true);
            own[0] = dragon;
            call(dragon, "openPack", player);
        });
        context.waitTicks(15);
        context.takeScreenshot("mowz_dragao_tela");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.closeContainer();
            player.startRiding(own[0]);
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(25);
        context.takeScreenshot("mowz_dragao_montado_1");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(3);
        context.takeScreenshot("mowz_dragao_montado_2");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.getInput().holdKey(options -> options.keyJump);
        context.waitTicks(50);
        double high = server.computeOnServer(s -> own[0].getY());
        context.getInput().releaseKey(options -> options.keyJump);
        check(high > Y + 3.0, "não subiu com o pulo: " + (high - Y));
        double from = server.computeOnServer(s -> own[0].getZ());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(20);
        context.takeScreenshot("mowz_dragao_montado_3");
        context.getInput().releaseKey(options -> options.keyUp);
        double far = server.computeOnServer(s -> own[0].getZ());
        check(far > from + 3.0, "não voou para a frente: " + (far - from));
        server.runOnServer(s -> { s.getPlayerList().getPlayers().getFirst().stopRiding(); });
        this.clear(context, server);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        server.runOnServer(s -> {
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            for (int i = 0; i < 2; i++) {
                Dragon dragon = (Dragon) Kind.byId(ALL[i]).type().create(s.overworld(), EntitySpawnReason.COMMAND);
                dragon.snapTo(0.0, Y, 0.0, 0.0F, 0.0F);
                dragon.born(i, true, 2);
                s.overworld().addFreshEntity(dragon);
                dragon.tame(player);
                call(dragon, "setPerch", i + 1);
            }
        });
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(25);
        context.takeScreenshot("mowz_dragao_ombro");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().ejectPassengers());
        server.runCommand("gamemode creative @a");
        this.clear(context, server);
        this.fly(server, true);
    }
}
