package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.block.MonasteryBlocks;
import net.mysticalcreatures.entity.mowz.Boulder;
import net.mysticalcreatures.entity.mowz.Geomancy;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.EarthItems;

/** Fotos do Escultor, das rochas, da armadura geomante e dos blocos do mosteiro. */
public class SculptorClientTest extends MowzClientTest {
    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        String one = "sculptor";
        BiConsumer<MowzieCreature, ServerLevel> none = (mob, level) -> {};
        context.waitTicks(40);
        this.row(context, server, "escultor", 2.4, 6.0, List.of(new Pose(one, MowzAnim.NONE, 0, 180), new Pose(one, MowzAnim.NONE, 0, 225), new Pose(one, MowzAnim.NONE, 0, 0), new Pose(one, MowzAnim.SCULPTOR_TEST_START, 20, 180)));
        this.row(context, server, "escultor_gestos", 2.4, 6.0, List.of(new Pose(one, MowzAnim.SCULPTOR_TEST_PASS_END, 60, 180), new Pose(one, MowzAnim.SCULPTOR_TEST_PASS_END, 105, 180), new Pose(one, MowzAnim.SCULPTOR_TEST_FAIL_START, 40, 180), new Pose(one, MowzAnim.SCULPTOR_LAUGH, 20, 180)));
        this.row(context, server, "escultor_luta", 2.4, 6.0, List.of(new Pose(one, MowzAnim.SCULPTOR_ATTACK_LEFT, 6, 200), new Pose(one, MowzAnim.SCULPTOR_GUARD, 8, 200), new Pose(one, MowzAnim.SCULPTOR_DEATH_END, 60, 200), new Pose(one, MowzAnim.SCULPTOR_DISAPPEAR, 30, 180)));
        this.effect(context, server, "rochas", 9.0, 4.0, 110, level -> {
            Geomancy.Tier[] tiers = {Geomancy.Tier.SMALL, Geomancy.Tier.MEDIUM, Geomancy.Tier.LARGE, Geomancy.Tier.HUGE};
            BlockState[] blocks = {Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.STONE.defaultBlockState()};
            double[] at = {6.0, 3.5, 0.0, -5.0};
            ArmorStand owner = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            owner.snapTo(8.0, Y, 4.0, 180.0F, 0.0F);
            level.addFreshEntity(owner);
            for (int i = 0; i < tiers.length; i++) level.addFreshEntity(Boulder.of(owner, blocks[i], tiers[i], new net.minecraft.world.phys.Vec3(at[i], Y + 1.0, 2.0)));
        });
        this.column(context, server);
        this.effect(context, server, "geomante", 3.2, 1.2, 10, level -> {
            ItemStack[] hands = {ItemStack.EMPTY, new ItemStack(EarthItems.GAUNTLET), new ItemStack(EarthItems.STAFF), new ItemStack(EarthItems.SAND_RAKE)};
            for (int i = 0; i < 4; i++) {
                Mannequin man = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
                float yaw = i == 3 ? 0.0F : 180.0F;
                man.snapTo(2.25 - i * 1.5, Y, 1.0, yaw, 0.0F);
                man.setYBodyRot(yaw);
                man.setYHeadRot(yaw);
                man.setItemSlot(EquipmentSlot.HEAD, new ItemStack(EarthItems.BEADS));
                man.setItemSlot(EquipmentSlot.CHEST, new ItemStack(EarthItems.ROBE));
                man.setItemSlot(EquipmentSlot.LEGS, new ItemStack(EarthItems.BELT));
                man.setItemSlot(EquipmentSlot.FEET, new ItemStack(EarthItems.SANDALS));
                man.setItemInHand(InteractionHand.MAIN_HAND, hands[i]);
                if (i == 1) man.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(EarthItems.GAUNTLET));
                level.addFreshEntity(man);
            }
        });
        this.effect(context, server, "mosteiro", 5.0, 3.0, 10, level -> {
            BlockPos at = BlockPos.containing(2.0, Y, 3.0);
            level.setBlockAndUpdate(at, MonasteryBlocks.GONG.defaultBlockState().setValue(MonasteryBlocks.Gong.FACING, Direction.NORTH));
            call(MonasteryBlocks.GONG, "build", level, at, Direction.NORTH);
            level.setBlockAndUpdate(at.offset(-4, 0, 0), MonasteryBlocks.GONG.defaultBlockState().setValue(MonasteryBlocks.Gong.FACING, Direction.EAST));
            BlockPos sand = BlockPos.containing(-1.0, Y - 1.0, 0.0);
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) level.setBlock(sand.offset(x, 0, z), Blocks.SAND.defaultBlockState(), 2);
            for (BlockPos pos : List.of(sand, sand.offset(1, 0, 0), sand.offset(2, 0, 0), sand.offset(2, 0, 1), sand.offset(2, 0, 2), sand.offset(1, 0, 2), sand.offset(0, 0, 2), sand.offset(0, 0, 1))) level.setBlockAndUpdate(pos, MonasteryBlocks.RAKED_SAND.defaultBlockState());
        });
        server.runCommand("fill -8 " + Y + " -4 8 " + (Y + 6) + " 6 minecraft:air");
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "manopla", EarthItems.GAUNTLET, null, player -> {});
        this.held(context, server, "cajado_geomante", EarthItems.STAFF, null, player -> {});
    }

    /** A coluna subindo, com as pedras do percurso em volta. */
    private void column(ClientGameTestContext context, TestServerContext server) {
        this.fly(server, true);
        server.runCommand("tp @a 0 " + (Y + 9) + " -14 0 0");
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            MowzieCreature master = (MowzieCreature) Kind.byId("sculptor").type().create(level, EntitySpawnReason.COMMAND);
            master.snapTo(0.5, Y, 6.5, 180.0F, 0.0F);
            level.addFreshEntity(master);
            // só lutando ou testando alguém ele segura a coluna
            net.minecraft.world.entity.Mob bear = EntityTypes.POLAR_BEAR.create(level, EntitySpawnReason.COMMAND);
            bear.snapTo(9.5, Y, 6.5, 90.0F, 0.0F);
            bear.setNoAi(true);
            bear.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 1000, 4));
            level.addFreshEntity(bear);
        });
        context.waitTicks(5);
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            net.minecraft.world.phys.AABB all = new net.minecraft.world.phys.AABB(0, Y, 6, 10, Y + 4, 7);
            var bear = level.getEntitiesOfClass(net.minecraft.world.entity.animal.polarbear.PolarBear.class, all).getFirst();
            level.getEntitiesOfClass(MowzieCreature.class, all).getFirst().hurtServer(level, level.damageSources().mobAttack(bear), 40.0F);
        });
        context.waitTicks(75);
        context.takeScreenshot("mowz_coluna_1");
        context.waitTicks(70);
        server.runCommand("tp @a 0 " + (Y + 20) + " -24 0 8");
        context.waitTicks(30);
        context.takeScreenshot("mowz_coluna_2");
        this.clear(context, server);
    }
}
