package net.mysticalcreatures.test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.entity.saint.Roles;
import net.mysticalcreatures.entity.sea.Colossoteus;
import net.mysticalcreatures.entity.sea.MakaMaka;
import net.mysticalcreatures.entity.sea.Mermorph;
import net.mysticalcreatures.entity.sea.SeaCreature;
import net.mysticalcreatures.entity.sea.SeaEffects;
import net.mysticalcreatures.entity.sea.SeaEntities;
import net.mysticalcreatures.entity.sea.Sonar;

/** As criaturas do mar em fotos: a pose parada, o nado, os golpes, o salto do Colossoteus, o sonar, os itens e todas debaixo d'água. */
public class SeaClientTest extends BeastClientTest {
    private static final MowzAnim NONE = MowzAnim.NONE;

    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        floor(server, 60);
        context.waitTicks(20);
        this.role(context, server, "mar_grandes_1", 22.0, 38.0, 4.0, List.of(pose("colossoteus", NONE, 0, 235, high(4.0)), pose("alpha_reaverfish", NONE, 0, 235, high(4.0)), pose("gran_maja", NONE, 0, 235, high(4.0))), "swim");
        this.role(context, server, "mar_grandes_2", 22.0, 38.0, 4.0, List.of(pose("colossoteus", NONE, 0, 180, high(4.0)), pose("alpha_reaverfish", NONE, 0, 270, high(4.0)), pose("gran_maja", NONE, 0, 180, high(4.0))), "idle");
        this.row(context, server, "mar_grandes_3", 20.0, 36.0, List.of(pose("colossoteus", MowzAnim.COLOSSOTEUS_ATTACK, 7, 235, high(4.0)), pose("alpha_reaverfish", MowzAnim.ALPHA_ATTACK, 4, 235, high(4.0)), pose("gran_maja", MowzAnim.MAJA_ATTACK, 7, 235, high(4.0))));
        this.row(context, server, "mar_grandes_4", 20.0, 36.0, List.of(pose("colossoteus", MowzAnim.COLOSSOTEUS_ROAR, 30, 235, high(4.0)), pose("alpha_reaverfish", MowzAnim.ALPHA_ROAR, 30, 235, high(4.0)), pose("colossoteus", MowzAnim.COLOSSOTEUS_SONAR, 10, 235, high(4.0))));
        this.row(context, server, "mar_salto", 34.0, 52.0, List.of(pose("colossoteus", MowzAnim.COLOSSOTEUS_BREACH, 12, 225, high(0.0)), pose("colossoteus", MowzAnim.COLOSSOTEUS_BREACH, 30, 225, high(0.0)), pose("colossoteus", MowzAnim.COLOSSOTEUS_BREACH, 48, 225, high(0.0))));
        for (String role : new String[] {"idle", "swim"}) {
            this.role(context, server, "mar_pequenos_1_" + role, 2.6, 8.0, 1.6, List.of(pose("reaverfish", NONE, 0, 225, high(0.8)), pose("reaverfish", NONE, 0, 125, color(1).andThen(high(0.8))), pose("cnidaria", NONE, 0, 180, high(0.6)), pose("cnidaria", NONE, 0, 180, color(1).andThen(high(0.6))), pose("colossoteus", NONE, 0, 225, baby().andThen(high(1.0)))), role);
            this.role(context, server, "mar_pequenos_2_" + role, 1.6, 6.0, 1.4, List.of(pose("octus", NONE, 0, 200, high(0.6)), pose("vertebrat", NONE, 0, 225, high(0.6)), pose("vertebrat", NONE, 0, 225, color(1).andThen(high(0.6))), pose("vertebrat", NONE, 0, 135, color(2).andThen(high(0.6))), pose("zapfin", NONE, 0, 225, high(0.6)), pose("zapfin", NONE, 0, 225, color(3).andThen(high(0.6)))), role);
            this.role(context, server, "mar_fundos_" + role, 11.0, 22.0, 6.0, List.of(pose("riffhead", NONE, 0, 225, high(8.0)), pose("sea_phantom", NONE, 0, 180, high(11.0)), pose("riffhead", NONE, 0, 135, high(8.0))), role);
            this.role(context, server, "mar_dragao_" + role, 6.5, 14.0, 2.5, List.of(pose("ocean_dragon", NONE, 0, 225, high(1.0)), pose("ocean_dragon", NONE, 0, 180, high(1.0)), pose("ocean_dragon", NONE, 0, 270, high(1.0))), role);
            this.role(context, server, "mar_povo_" + role, 1.9, 6.5, 1.6, List.of(folk(0, 0), folk(0, 1), folk(1, 2), folk(1, 3), folk(2, 4), folk(2, 5)), role);
        }
        this.row(context, server, "mar_chao_1", 2.4, 6.5, List.of(pose("bathotrap", NONE, 0, 215, color(0)), pose("bathotrap", MowzAnim.BATHOTRAP_ATTACK, 5, 180, color(0)), pose("megastar", NONE, 0, 200, color(0)), pose("megastar", MowzAnim.MEGASTAR_ATTACK, 8, 200, color(3)), pose("megastar", NONE, 0, 200, color(5))));
        this.row(context, server, "mar_chao_2", 1.8, 5.5, List.of(pose("sea_sludge", NONE, 0, 225, color(0)), pose("sea_sludge", NONE, 0, 225, color(1)), pose("sea_sludge", NONE, 0, 135, color(2)), pose("sea_sludge", NONE, 0, 225, color(3)), pose("sea_sludge", NONE, 0, 135, color(4))));
        this.row(context, server, "mar_maka", 2.4, 6.5, List.of(pose("maka_maka", NONE, 0, 215, shape(MakaMaka.Shape.BURIED)), pose("maka_maka", NONE, 0, 215, shape(MakaMaka.Shape.STANDING)), pose("maka_maka", MowzAnim.MAKA_ATTACK, 6, 215, shape(MakaMaka.Shape.STANDING)), pose("maka_maka", MowzAnim.MAKA_SPAWN, 8, 215, shape(MakaMaka.Shape.STANDING)),
                pose("maka_maka", NONE, 0, 225, shape(MakaMaka.Shape.SWIMMING).andThen(high(0.8)))));
        this.row(context, server, "mar_dragao_terra", 6.5, 14.0, List.of(pose("ocean_dragon", NONE, 0, 225, color(0)), pose("ocean_dragon", MowzAnim.OCEANDRAGON_ATTACK, 9, 225, high(0.5)), pose("ocean_dragon", MowzAnim.OCEANDRAGON_HAPPY, 12, 200, high(0.5))));
        this.row(context, server, "mar_dragao_gestos", 6.5, 14.0, List.of(pose("ocean_dragon", MowzAnim.OCEANDRAGON_YES, 8, 180, high(0.5)), pose("ocean_dragon", MowzAnim.OCEANDRAGON_NO, 8, 180, high(0.5)), pose("ocean_dragon", MowzAnim.OCEANDRAGON_EAT, 12, 200, high(0.5))));
        this.row(context, server, "mar_povo_terra", 2.2, 6.5, List.of(pose("mermorph", NONE, 0, 215, color(0)), pose("mermorph", NONE, 0, 145, color(7)), pose("mermorph", NONE, 0, 180, color(14))));
        int first = net.mysticalcreatures.item.IceItems.ALL.indexOf(net.mysticalcreatures.item.SeaItems.SEA_PEARL) - 14;
        this.chest(context, server, first, "mowz_mar_itens_1");
        this.chest(context, server, net.mysticalcreatures.item.IceItems.ALL.size() + 27, "mowz_mar_itens_2");
        this.deep(context, server);
    }

    private static void floor(TestServerContext server, int reach) {
        server.runOnServer(s -> {
            for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) s.overworld().setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
    }

    private static BiConsumer<MowzieCreature, ServerLevel> high(double high) {
        return (mob, level) -> {
            mob.setNoGravity(true);
            mob.setPos(mob.getX(), mob.getY() + high, mob.getZ());
        };
    }

    private static BiConsumer<MowzieCreature, ServerLevel> baby() {
        return (mob, level) -> mob.setBaby(true);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> shape(MakaMaka.Shape shape) {
        return (mob, level) -> call(mob, "become", shape);
    }

    private static Pose folk(int water, int job) {
        return pose("mermorph", NONE, 0, job % 2 == 0 ? 210 : 150, ((BiConsumer<MowzieCreature, ServerLevel>) (mob, level) -> ((Mermorph) mob).settle(Mermorph.Water.values()[water], Mermorph.Job.values()[job])).andThen(high(0.3)));
    }

    /** Uma fila com a pose posta à mão no desenho: nas fotos ninguém nada nem está na água. */
    private void role(ClientGameTestContext context, TestServerContext server, String name, double spacing, double distance, double high, List<Pose> poses, String role) {
        server.runCommand("tp @a 0 " + (Y + high) + " " + (1.0 - distance) + " 0 3");
        server.runOnServer(s -> {
            for (int i = 0; i < poses.size(); i++) {
                Pose pose = poses.get(i);
                MowzieCreature mob = spawn(s.overworld(), net.mysticalcreatures.Kind.byId(pose.id()).type(), (poses.size() - 1) * spacing / 2.0 - i * spacing, pose.yaw());
                pose.setup().accept(mob, s.overworld());
            }
        });
        context.waitTicks(12);
        context.runOnClient(minecraft -> {
            List<SeaCreature> all = new ArrayList<>();
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof SeaCreature creature) all.add(creature);
            all.sort(Comparator.comparingDouble(one -> -one.getX()));
            check(all.size() == poses.size(), name + ": " + all.size() + " criaturas");
            for (SeaCreature one : all) {
                try {
                    Field roles = SeaCreature.class.getDeclaredField("roles"), now = Roles.class.getDeclaredField("now"), before = Roles.class.getDeclaredField("before");
                    for (Field field : List.of(roles, now, before)) field.setAccessible(true);
                    now.set(roles.get(one), role);
                    before.set(roles.get(one), role);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            }
        });
        context.takeScreenshot("mowz_" + name);
        this.clear(context, server);
    }

    private static void fill(TestServerContext server, BlockState state, BlockState wall) {
        server.runOnServer(s -> {
            for (int x = -25; x <= 25; x++) for (int z = -25; z <= 25; z++) for (int y = 0; y <= 20; y++) s.overworld().setBlock(new BlockPos(x, Y + y, z), Math.max(Math.abs(x), Math.abs(z)) == 25 ? wall : state, Block.UPDATE_CLIENTS);
        });
    }

    /** Um tanque com várias delas vivas, vistas de dentro da água. */
    private void deep(ClientGameTestContext context, TestServerContext server) {
        fill(server, Blocks.WATER.defaultBlockState(), Blocks.SMOOTH_STONE.defaultBlockState());
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        server.runCommand("effect give @a minecraft:water_breathing infinite 0 true");
        server.runCommand("effect give @a minecraft:conduit_power infinite 0 true");
        // sem isto a câmera afunda
        server.runCommand("gamemode spectator @a");
        server.runCommand("tp @a 0 " + (Y + 5) + " -18 0 0");
        context.waitTicks(100);
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            String[] ids = {"reaverfish", "vertebrat", "zapfin", "octus", "cnidaria", "mermorph", "ocean_dragon", "sea_phantom", "colossoteus"};
            double[][] at = {{6, 4, -8}, {3, 6, -11}, {-3, 6, -11}, {0, 3, -12}, {-7, 5, -8}, {-4, 3, -10}, {6, 7, 0}, {-8, 13, 2}, {-2, 9, 12}};
            for (int i = 0; i < ids.length; i++) {
                LivingEntity one = spawn(level, net.mysticalcreatures.Kind.byId(ids[i]).type(), at[i][0], i % 2 == 0 ? 250.0F : 110.0F);
                one.setPos(at[i][0], Y + at[i][1], at[i][2]);
            }
            for (String id : new String[] {"megastar", "bathotrap", "sea_sludge"}) {
                LivingEntity one = spawn(level, net.mysticalcreatures.Kind.byId(id).type(), 0.0, 180.0F);
                one.setPos(id.equals("megastar") ? 3.0 : id.equals("bathotrap") ? 0.0 : -3.0, Y, -9.0);
            }
        });
        context.waitTicks(20);
        context.takeScreenshot("mowz_mar_tanque");
        this.clear(context, server);
        // os gestos do povo do mar, que fora d'água se arrasta
        server.runOnServer(s -> {
            MowzAnim[] anims = {MowzAnim.MERMORPH_ATTACK, MowzAnim.MERMORPH_NO, MowzAnim.MERMORPH_TRADE, NONE};
            for (int i = 0; i < anims.length; i++) {
                Mermorph one = spawn(s.overworld(), net.mysticalcreatures.Kind.byId("mermorph").type(), 3.0 - i * 2.0, 200.0F);
                one.setVariant(i * 5);
                one.setPos(3.0 - i * 2.0, Y + 5.0, -12.0);
                one.animate(anims[i]);
            }
        });
        for (int i = 0; i < 3; i++) {
            context.waitTicks(i == 0 ? 6 : 8);
            context.takeScreenshot("mowz_mar_gestos_" + (i + 1));
        }
        this.clear(context, server);
        // e o choque em quem foi pego, com os pulsos do sonar ao lado
        server.runOnServer(s -> {
            LivingEntity cow = spawn(s.overworld(), EntityTypes.COW, 0.0, 200.0F);
            cow.setPos(3.0, Y + 5.5, -13.0);
            cow.setNoGravity(true);
            cow.addEffect(new net.minecraft.world.effect.MobEffectInstance(SeaEffects.ELECTRIC_SHOCK, 200));
            for (int i = 0; i < 3; i++) {
                Sonar sonar = new Sonar(SeaEntities.SONAR, s.overworld());
                sonar.setPos(-1.0 - i * 3.0, Y + 6.0, -12.0);
                sonar.setDeltaMovement(new Vec3(i == 0 ? 0.004 : i == 1 ? 0.003 : 0.0, 0.0, i == 0 ? 0.0 : -0.004));
                s.overworld().addFreshEntity(sonar);
            }
        });
        context.waitTicks(20);
        context.takeScreenshot("mowz_mar_choque");
        this.clear(context, server);
        fill(server, Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState());
    }
}
