package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.alex.AlexCreature;
import net.mysticalcreatures.entity.alex.AlexShot;
import net.mysticalcreatures.entity.alex.BoneSerpent;
import net.mysticalcreatures.entity.alex.CrimsonMosquito;
import net.mysticalcreatures.entity.alex.Farseer;
import net.mysticalcreatures.entity.alex.Laviathan;
import net.mysticalcreatures.entity.alex.VoidPortal;
import net.mysticalcreatures.entity.alex.VoidWorm;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.AlexItems;
import net.mysticalcreatures.item.IceItems;

/** As criaturas do Alex's Mobs em fotos: a pose parada, os golpes, o lago de lava, o rasgo do vidente, o verme inteiro, os tiros e os itens. */
public class AlexClientTest extends BeastClientTest {
    private static final MowzAnim NONE = MowzAnim.NONE;

    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        fill(server, 40, -1, -1, Blocks.BASALT.defaultBlockState());
        context.waitTicks(20);
        String mosco = "warped_mosco", mosquito = "crimson_mosquito", vulture = "soul_vulture", laviathan = "laviathan";
        this.row(context, server, "alex_grandes", 5.5, 13.0, List.of(pose("farseer", NONE, 0, 215, high(0.4)), pose(mosco, NONE, 0, 215), pose("straddler", NONE, 0, 215), pose(laviathan, NONE, 0, 235)));
        this.row(context, server, "alex_grandes_lado", 5.5, 13.0, List.of(pose("farseer", NONE, 0, 270, high(0.4)), pose(mosco, NONE, 0, 90), pose("straddler", NONE, 0, 270), pose(laviathan, NONE, 0, 270)));
        this.row(context, server, "alex_pequenas", 2.0, 6.0, List.of(pose(mosquito, NONE, 0, 215), pose(mosquito, NONE, 0, 235, color(1).andThen(store(4)).andThen(high(0.6))), pose(vulture, NONE, 0, 215), pose(vulture, NONE, 0, 235, store(5).andThen(high(0.6))), pose("stradpole", NONE, 0, 235, high(0.3))));
        this.row(context, server, "alex_pequenas_lado", 2.0, 6.0, List.of(pose(mosquito, NONE, 0, 270, store(2)), pose(mosquito, NONE, 0, 180, (mob, level) -> ((CrimsonMosquito) mob).sicken()), pose(vulture, NONE, 0, 270), pose(vulture, NONE, 0, 180, high(0.6)), pose("stradpole", NONE, 0, 180, high(0.3))));
        this.row(context, server, "alex_mosco_1", 5.0, 13.0, List.of(pose(mosco, MowzAnim.WARPED_MOSCO_PUNCH_R, 13, 215), pose(mosco, MowzAnim.WARPED_MOSCO_PUNCH_L, 13, 145), pose(mosco, MowzAnim.WARPED_MOSCO_SLAM, 12, 215), pose(mosco, MowzAnim.WARPED_MOSCO_SLAM, 19, 215)));
        this.row(context, server, "alex_mosco_2", 5.0, 13.0, List.of(pose(mosco, MowzAnim.WARPED_MOSCO_SUCK, 30, 215), pose(mosco, MowzAnim.WARPED_MOSCO_SPIT, 20, 215), pose(mosco, NONE, 0, 215, high(1.5).andThen((mob, level) -> call(mob, "takeOff")))));
        this.row(context, server, "alex_atiradeira", 3.5, 9.0, List.of(pose("straddler", MowzAnim.STRADDLER_LAUNCH, 10, 215), pose("straddler", MowzAnim.STRADDLER_LAUNCH, 18, 250), pose("straddler", MowzAnim.STRADDLER_LAUNCH, 14, 180)));
        this.row(context, server, "alex_laviata", 6.0, 14.0, List.of(pose(laviathan, NONE, 0, 235, (mob, level) -> ((Laviathan) mob).quench()), pose(laviathan, NONE, 0, 180, (mob, level) -> {
            ((Laviathan) mob).saddle(true);
            ((Laviathan) mob).bridle(true);
        }), pose(laviathan, NONE, 0, 235, (mob, level) -> mob.setBaby(true))));
        this.farseer(context, server);
        this.lava(context, server);
        this.worm(context, server);
        this.shots(context, server);
        this.chest(context, server, IceItems.ALL.indexOf(AlexItems.BONE_SERPENT_TOOTH), "mowz_alex_itens_1");
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "alex_borrifador", AlexItems.BLOOD_SPRAYER, null, player -> {});
        this.held(context, server, "alex_canhao", AlexItems.HEMOLYMPH_BLASTER, null, player -> {});
        this.held(context, server, "alex_talhador", AlexItems.DIMENSIONAL_CARVER, null, player -> player.startUsingItem(InteractionHand.MAIN_HAND));
        this.fly(server, true);
    }

    private static Pose pose(String id, MowzAnim anim, int tick, float yaw) {
        return pose(id, anim, tick, yaw, (mob, level) -> {});
    }

    private static BiConsumer<MowzieCreature, ServerLevel> high(double high) {
        return (mob, level) -> {
            mob.setNoGravity(true);
            mob.setPos(mob.getX(), mob.getY() + high, mob.getZ());
        };
    }

    private static BiConsumer<MowzieCreature, ServerLevel> store(int store) {
        return (mob, level) -> ((AlexCreature) mob).setStore(store);
    }

    private static void fill(TestServerContext server, int reach, int low, int top, BlockState state) {
        server.runOnServer(s -> {
            for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) for (int y = low; y <= top; y++) s.overworld().setBlock(new BlockPos(x, Y + y, z), state, Block.UPDATE_CLIENTS);
        });
    }

    /** Um alvo que aguenta tudo, para quem precisa de um. */
    private static Mob target(ServerLevel level, double x, double y, double z) {
        LivingEntity golem = spawn(level, EntityTypes.IRON_GOLEM, x, 180.0F);
        golem.setPos(x, Y + y, z);
        golem.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);
        golem.setHealth(1000.0F);
        return (Mob) golem;
    }

    /** O rasgo de onde ele sai, visto abrindo, e o raio, carregando e atirado. */
    private void farseer(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 1.6) + " -8 0 0");
        server.runOnServer(s -> {
            for (int i = 0; i < 3; i++) {
                Farseer one = spawn(s.overworld(), Kind.byId("farseer").type(), 3.5 - i * 3.5, i == 0 ? 215.0F : 180.0F);
                one.setPos(one.getX(), Y + 0.8, 0.0);
                one.animate(MowzAnim.FARSEER_EMERGE);
            }
        });
        for (int i = 1; i <= 4; i++) {
            context.waitTicks(i == 1 ? 10 : 11);
            context.takeScreenshot("mowz_alex_vidente_" + i);
        }
        this.clear(context, server);
        server.runCommand("tp @a 0 " + (Y + 3) + " -12 0 5");
        server.runCommand("gamemode creative @a");
        Farseer[] all = new Farseer[1];
        Mob[] prey = new Mob[1];
        server.runOnServer(s -> {
            all[0] = spawn(s.overworld(), Kind.byId("farseer").type(), 6.0, 90.0F);
            all[0].setNoAi(false);
            all[0].comeOut();
            prey[0] = target(s.overworld(), -7.0, 0.0, 1.0);
        });
        for (int i = 1; i <= 36; i++) {
            server.runOnServer(s -> all[0].setTarget(prey[0]));
            context.waitTicks(2);
            if (i % 4 == 0 && i >= 8) context.takeScreenshot("mowz_alex_raio_" + (i / 4));
        }
        this.clear(context, server);
    }

    /** O lago: o laviatã com quatro na carapaça, a serpente nadando e saltando, o Straddler por cima e o filhote dentro. */
    private void lava(ClientGameTestContext context, TestServerContext server) {
        fill(server, 24, -4, -1, Blocks.LAVA.defaultBlockState());
        server.runCommand("gamemode spectator @a");
        server.runCommand("tp @a 0 " + (Y + 4) + " -13 0 18");
        BoneSerpent[] serpent = new BoneSerpent[2];
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            Laviathan ridden = spawn(level, Kind.byId("laviathan").type(), 7.0, 215.0F);
            ridden.setNoAi(false);
            ridden.setPos(7.0, Y - 1.3, 4.0);
            ridden.saddle(true);
            ridden.bridle(true);
            ridden.chill(400);
            for (int i = 0; i < 3; i++) {
                LivingEntity rider = spawn(level, i == 1 ? EntityTypes.PIG : EntityTypes.VILLAGER, 7.0, 215.0F);
                rider.startRiding(ridden, true, false);
            }
            for (int i = 0; i < 2; i++) {
                serpent[i] = spawn(level, Kind.byId("bone_serpent").type(), -4.0, 90.0F);
                serpent[i].setNoAi(false);
                serpent[i].setPos(-6.0 + i * 6.0, Y - 1.0, 8.0 - i * 6.0);
            }
            Mob walker = spawn(level, Kind.byId("straddler").type(), 0.0, 180.0F);
            walker.setNoAi(false);
            walker.setPos(-7.0, Y, 0.0);
        });
        for (int i = 1; i <= 8; i++) {
            int now = i;
            context.waitTicks(12);
            server.runOnServer(s -> {
                // um impulso à mão, para a foto pegar o corpo fora da lava
                if (now % 3 == 1) for (BoneSerpent one : serpent) {
                    Vec3 way = Vec3.directionFromRotation(0.0F, one.getYRot()).scale(0.4);
                    one.setDeltaMovement(way.x, 0.9, way.z);
                    one.needsSync = true;
                }
            });
            if (i > 2) context.takeScreenshot("mowz_alex_lago_" + (i - 2));
        }
        this.clear(context, server);
        // quem guia o laviatã vê as rédeas
        server.runCommand("gamemode creative @a");
        server.runOnServer(s -> {
            Laviathan ridden = spawn(s.overworld(), Kind.byId("laviathan").type(), 0.0, 0.0F);
            ridden.setNoAi(false);
            ridden.setPos(0.0, Y - 1.3, 0.0);
            ridden.saddle(true);
            ridden.bridle(true);
            ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
            player.startRiding(ridden, true, true);
        });
        context.waitTicks(20);
        context.takeScreenshot("mowz_alex_redeas_dentro");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        context.waitTicks(4);
        context.takeScreenshot("mowz_alex_redeas_fora");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().stopRiding());
        this.clear(context, server);
        fill(server, 24, -4, -1, Blocks.BASALT.defaultBlockState());
        this.fly(server, true);
    }

    /** O verme inteiro no ar, sem um pedaço e atravessando um rasgo. */
    private void worm(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 6) + " -34 0 -12");
        VoidWorm[] worm = new VoidWorm[1];
        server.runOnServer(s -> {
            worm[0] = VoidWorm.summon(s.overworld(), new Vec3(-14.0, Y + 12.0, 4.0));
            worm[0].setPersistenceRequired();
            worm[0].setStore(32);
        });
        Mob[] prey = new Mob[1];
        server.runOnServer(s -> prey[0] = target(s.overworld(), 0.0, 6.0, 2.0));
        for (int i = 1; i <= 6; i++) {
            for (int j = 0; j < 5; j++) {
                server.runOnServer(s -> worm[0].setTarget(prey[0]));
                context.waitTicks(4);
            }
            int now = i;
            if (i == 3) server.runOnServer(s -> {
                worm[0].hurtPart(s.overworld(), s.overworld().damageSources().generic(), 20.0F, 6);
                worm[0].hurtPart(s.overworld(), s.overworld().damageSources().generic(), 20.0F, 9);
            });
            context.takeScreenshot("mowz_alex_verme_" + now);
        }
        server.runOnServer(s -> worm[0].openWay(s.overworld(), new Vec3(10.0, Y + 14.0, 2.0)));
        for (int i = 7; i <= 10; i++) {
            context.waitTicks(i == 7 ? 20 : 10);
            context.takeScreenshot("mowz_alex_verme_" + i);
        }
        this.clear(context, server);
        // a cabeça de perto e um rasgo de cada lado
        server.runCommand("tp @a 0 " + (Y + 2) + " -14 0 0");
        server.runOnServer(s -> {
            VoidWorm one = spawn(s.overworld(), Kind.byId("void_worm").type(), 6.0, 215.0F);
            one.setStore(12);
            VoidWorm other = spawn(s.overworld(), Kind.byId("void_worm").type(), -6.0, 145.0F);
            other.setStore(12);
            call(other, "mark", 1, true);
            VoidPortal in = VoidPortal.open(s.overworld(), new Vec3(1.5, Y + 2.5, 0.0), Direction.NORTH, 400), out = VoidPortal.open(s.overworld(), new Vec3(-1.5, Y + 5.5, 0.0), Direction.DOWN, 400);
            VoidPortal.pair(in, out);
        });
        for (int i = 1; i <= 3; i++) {
            context.waitTicks(10);
            context.takeScreenshot("mowz_alex_rasgo_" + i);
        }
        this.clear(context, server);
    }

    private void shots(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("tp @a 0 " + (Y + 1) + " -4 0 5");
        server.runOnServer(s -> {
            LivingEntity owner = spawn(s.overworld(), EntityTypes.PIG, 0.0, 180.0F);
            owner.setPos(0.0, Y, 30.0);
            AlexShot.Flavor[] all = AlexShot.Flavor.values();
            for (int i = 0; i < all.length; i++) AlexShot.shoot(s.overworld(), all[i], owner, new Vec3(1.8 - i * 1.8, Y + 2.0, 1.0), new Vec3(-1.0, i == 0 ? 0.0 : 6.0, 0.0), i == 0 ? 0.01 : 0.12, null);
        });
        context.waitTicks(6);
        context.takeScreenshot("mowz_alex_tiros");
        this.clear(context, server);
    }
}
