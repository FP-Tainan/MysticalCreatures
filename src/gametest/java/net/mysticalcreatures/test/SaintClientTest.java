package net.mysticalcreatures.test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.SaintEggs;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.entity.saint.Breed;
import net.mysticalcreatures.entity.saint.SaintDragon;
import net.mysticalcreatures.entity.saint.SaintEntities;
import net.mysticalcreatures.entity.saint.SaintPose;
import net.mysticalcreatures.entity.saint.SaintSpike;

/** Os dragões do Saint's Dragons em fotos: as poses, as cores, quem monta, os golpes, os ovos, e a Ivy, o moop e o Mossback. */
public class SaintClientTest extends BeastClientTest {
    /** As marcas do SaintDragon e do IceMount, na ordem dos bits. */
    private static final int SADDLED = 16, CHESTED = 32, FLYING = 128, FEMALE = 2048, STUNNED = 16 << 10, ASLEEP = 16 << 12, SECOND = 16 << 13, GLOWING = 16 << 14, HIDDEN = 16 << 15;
    private static final MowzAnim NONE = MowzAnim.NONE;

    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("time set 6000");
        // os grandes não cabem no chão das outras fotos
        server.runOnServer(s -> {
            for (int x = -46; x <= 46; x++) for (int z = -46; z <= 46; z++) s.overworld().setBlock(new BlockPos(x, Y - 1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        context.waitTicks(20);
        for (Breed breed : Breed.values()) {
            double wide = Math.max(3.0, Kind.byId(breed.id).width * 1.7), far = wide * 2.6 + 2.0;
            this.row(context, server, "santo_" + breed.id + "_1", wide, far, List.of(pose(breed.id, NONE, 0, 225, marks(0)), pose(breed.id, NONE, 0, 135, marks(FEMALE | GLOWING | (breed.gear ? SADDLED | CHESTED : 0)).andThen(color(1))),
                    pose(breed.id, NONE, 0, 225, seated()), pose(breed.id, NONE, 0, 225, marks(ASLEEP)), pose(breed.id, NONE, 0, 200, young())));
            List<SaintPose> moves = new ArrayList<>(List.of(SaintPose.RUN));
            if (breed.flies()) moves.addAll(List.of(SaintPose.HOVER, SaintPose.FLAP, SaintPose.GLIDE));
            if (breed.swims() || breed == Breed.ATROXIIA) moves.add(SaintPose.SWIM);
            if (breed == Breed.IGNIVORUS || breed == Breed.VARASUCHUS) moves.addAll(List.of(SaintPose.IDLE_SECOND, SaintPose.RUN_SECOND));
            if (breed == Breed.VOLITANS) moves.add(SaintPose.BURROWING);
            this.moving(context, server, "santo_" + breed.id + "_2", breed.id, wide * 1.15, far, moves);
            this.effect(context, server, "santo_" + breed.id + "_3", far * 0.85, 2.0 + far * 0.25, 14, level -> {
                for (int i = 0; i < 2; i++) mounted(level, breed.id, wide * (0.9 - i * 2.2), 270.0F, i == 1 && breed.flies() ? FLYING : 0);
            });
        }
        this.strikes(context, server);
        this.effect(context, server, "santo_pilares", 7.0, 2.2, 8, level -> {
            for (int i = 0; i < 6; i++) sprout(level, i < 2 ? SaintEntities.MAGMA_PILLAR : i < 4 ? SaintEntities.AMETHYST_PILLAR : SaintEntities.VENOM_SPINE, 5.0 - i * 2.0);
        });
        this.effect(context, server, "santo_tiros", 4.0, 1.4, 4, level -> {
            List<net.minecraft.world.entity.EntityType<net.mysticalcreatures.entity.saint.SaintShot>> all = List.of(SaintEntities.MAGMA, SaintEntities.FIREBALL, SaintEntities.VENOM, SaintEntities.ROCK);
            for (int i = 0; i < all.size(); i++) {
                Entity shot = all.get(i).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                shot.setPos(3.0 - i * 2.0, Y + 0.8, 1.0);
                shot.setNoGravity(true);
                level.addFreshEntity(shot);
            }
        });
        this.blocks(context, server, "santo_ovos", 5.0, 1.6, level -> {
            int i = 0;
            for (Block egg : SaintEggs.EGGS.values()) {
                level.setBlock(new BlockPos(3 - i, Y, 1), egg.defaultBlockState().setValue(SaintEggs.Egg.HATCH, i % 3), Block.UPDATE_CLIENTS);
                i++;
            }
        });
        this.small(context, server);
        this.chest(context, server, 108, "mowz_santo_itens");
    }

    private void strikes(ClientGameTestContext context, TestServerContext server) {
        this.row(context, server, "santo_golpes_1", 8.0, 18.0, List.of(pose("raevyx", MowzAnim.RAEVYX_LIGHTNING_BITE, 7, 235, marks(0)), pose("raevyx", MowzAnim.RAEVYX_LIGHTNING_BEAMING, 6, 235, marks(0)), pose("raevyx", MowzAnim.RAEVYX_ROAR, 16, 235, marks(GLOWING)),
                pose("raevyx", MowzAnim.RAEVYX_SUMMON_STORM, 60, 200, marks(0))));
        this.row(context, server, "santo_golpes_2", 13.0, 30.0, List.of(pose("ignivorus", MowzAnim.IGNIVORUS_BITE, 11, 235, marks(0)), pose("ignivorus", MowzAnim.IGNIVORUS_BREATHING, 12, 235, marks(0)), pose("ignivorus", MowzAnim.IGNIVORUS_WING_SWIPE_LEFT, 15, 200, marks(0)),
                pose("ignivorus", MowzAnim.IGNIVORUS_STOMP_LEFT, 14, 215, marks(SECOND))));
        this.row(context, server, "santo_golpes_3", 7.5, 18.0, List.of(pose("atroxiia", MowzAnim.ATROXIIA_GUNGNIR_STAB, 17, 235, marks(0)), pose("atroxiia", MowzAnim.ATROXIIA_SLITHER, 30, 235, marks(0)), pose("atroxiia", MowzAnim.ATROXIIA_HELHEIM_QUAKE1, 16, 200, marks(0)),
                pose("stegonaut", MowzAnim.STEGONAUT_GROUND_SLAM2, 14, 235, marks(0)), pose("stegonaut", MowzAnim.STEGONAUT_GROUND_EATING, 16, 235, marks(0))));
        this.row(context, server, "santo_golpes_4", 7.5, 18.0, List.of(pose("varasuchus", MowzAnim.VARASUCHUS_TAILGUARD, 9, 235, marks(0)), pose("varasuchus", MowzAnim.VARASUCHUS_TAIL_ATTACK_LEFT, 14, 235, marks(0)), pose("varasuchus", MowzAnim.VARASUCHUS_CLAW_LEFT, 5, 215, marks(SECOND)),
                pose("volitans", MowzAnim.VOLITANS_BREATHING, 10, 235, marks(0)), pose("volitans", MowzAnim.VOLITANS_BURROW_EXIT, 8, 200, marks(0))));
        this.row(context, server, "santo_golpes_5", 5.0, 13.0, List.of(pose("cindervane", MowzAnim.CINDERVANE_MAGMA_VOLLEY, 12, 235, marks(0)), pose("cindervane", MowzAnim.CINDERVANE_FLEX, 20, 200, marks(GLOWING)), pose("nulljaw", MowzAnim.NULLJAW_BITE, 8, 235, marks(0)),
                pose("cindervane", MowzAnim.CINDERVANE_DIE, 48, 235, marks(0)), pose("nulljaw", MowzAnim.NULLJAW_DIE, 44, 235, marks(0))));
    }

    private void small(ClientGameTestContext context, TestServerContext server) {
        BiConsumer<MowzieCreature, ServerLevel> fights = marks(16), blade = fights.andThen((mob, level) -> mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)));
        this.row(context, server, "santo_ivy_1", 1.5, 4.6, List.of(pose("ivy", NONE, 0, 180, marks(0)), pose("ivy", MowzAnim.IVY_GREET, 24, 180, marks(0)), pose("ivy", NONE, 0, 180, marks(32)), pose("ivy", MowzAnim.IVY_EGG, 30, 180, marks(0)),
                pose("ivy", NONE, 0, 180, (mob, level) -> mob.setInSittingPose(true))));
        this.row(context, server, "santo_ivy_2", 1.7, 5.0, List.of(pose("ivy", NONE, 0, 215, fights), pose("ivy", MowzAnim.IVY_HOOK, 5, 215, fights), pose("ivy", NONE, 0, 215, blade), pose("ivy", MowzAnim.IVY_SLASH, 6, 215, blade), pose("ivy", MowzAnim.IVY_DOWN, 50, 215, marks(64))));
        this.row(context, server, "santo_pequenos", 1.2, 3.6, List.of(pose("mossback", NONE, 0, 215, marks(0)), pose("mossback", NONE, 0, 180, marks(16 << 10)), pose("mossback", NONE, 0, 215, young()), pose("moop", NONE, 0, 215, marks(0)), pose("moop", NONE, 0, 125, marks(0))));
    }

    private static BiConsumer<MowzieCreature, ServerLevel> marks(int marks) {
        return (mob, level) -> call(mob, "mark", marks, true);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> seated() {
        return (mob, level) -> mob.setInSittingPose(true);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> young() {
        return (mob, level) -> ((IceMount) mob).setAge(-20000);
    }

    private static void sprout(ServerLevel level, net.minecraft.world.entity.EntityType<SaintSpike> type, double x) {
        SaintSpike spike = (SaintSpike) type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        spike.setPos(x, Y, 1.0);
        level.addFreshEntity(spike);
    }

    /** Com alguém na sela, e um slime onde a conta diz que fica a boca. */
    private static void mounted(ServerLevel level, String id, double x, float yaw, int marks) {
        SaintDragon dragon = spawn(level, Kind.byId(id).type(), x, yaw);
        call(dragon, "mark", marks, true);
        LivingEntity rider = spawn(level, EntityTypes.VILLAGER, x, yaw);
        rider.startRiding(dragon, true, true);
        for (int i = 0; i < 8; i++) call(dragon, "tickBody");
        Slime slime = spawn(level, EntityTypes.SLIME, x, yaw);
        slime.setSize(1, true);
        Vec3 mouth = mouth(dragon);
        slime.setPos(mouth.x, mouth.y - 0.25, mouth.z);
        slime.setNoGravity(true);
    }

    private static Vec3 mouth(SaintDragon dragon) {
        try {
            java.lang.reflect.Method method = SaintDragon.class.getDeclaredMethod("mouth");
            method.setAccessible(true);
            return (Vec3) method.invoke(dragon);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** As poses de quem se move, postas à mão no desenho: nas fotos ninguém sai do lugar. */
    private void moving(ClientGameTestContext context, TestServerContext server, String name, String id, double spacing, double distance, List<SaintPose> moves) {
        server.runCommand("tp @a 0 " + (Y + 1.0 + distance * 0.12) + " " + (1.0 - distance) + " 0 6");
        server.runOnServer(s -> {
            for (int i = 0; i < moves.size(); i++) spawn(s.overworld(), Kind.byId(id).type(), (moves.size() - 1) * spacing / 2.0 - i * spacing, 235.0F);
        });
        context.waitTicks(10);
        context.runOnClient(minecraft -> {
            List<SaintDragon> all = new ArrayList<>();
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof SaintDragon dragon) all.add(dragon);
            all.sort(Comparator.comparingDouble(dragon -> -dragon.getX()));
            if (all.size() != moves.size()) throw new AssertionError(name + ": " + all.size() + " dragões");
            for (int i = 0; i < all.size(); i++) for (String field : new String[] {"poses", "posesO"}) {
                float[] poses = (float[]) read(all.get(i), field);
                Arrays.fill(poses, 0.0F);
                poses[moves.get(i).ordinal()] = 1.0F;
            }
        });
        context.takeScreenshot("mowz_" + name);
        server.runCommand("kill @e[type=!player]");
        this.clear(context, server);
    }

    private static Object read(Object owner, String name) {
        try {
            Field field = SaintDragon.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
