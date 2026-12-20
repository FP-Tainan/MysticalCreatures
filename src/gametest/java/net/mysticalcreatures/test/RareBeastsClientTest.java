package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.LegendaryItems;

/**
 * As criaturas da fatia 12 no cliente: as fênix e os filhotes atirando, a serpente se debatendo, os reis cogumelo
 * cuspindo (com a textura do cuspe), a Sombra domada, o espantalho saindo da terra com os corvos e golpeando, o chapéu
 * de palha vestido, os quatro ovos e um ninho de fênix. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class RareBeastsClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    private record Pose(String id, Creature.Action action, int skin, int ticks) {}

    private static final List<Pose> POSES = List.of(
            new Pose("phoenix", Creature.Action.ATTACK, -1, 8),
            new Pose("baby_phoenix", Creature.Action.NONE, -1, 8),
            new Pose("wind_phoenix", Creature.Action.ATTACK, -1, 8),
            new Pose("baby_wind_phoenix", Creature.Action.ATTACK, -1, 8),
            new Pose("sea_viper", Creature.Action.THRASH, -1, 10),
            new Pose("coral_sea_viper", Creature.Action.ATTACK, -1, 6),
            new Pose("crimson_mushlin_king", Creature.Action.ATTACK, 1, 8),
            new Pose("warped_mushlin_king", Creature.Action.NONE, 2, 8),
            new Pose("tamed_shadow", Creature.Action.ATTACK, -1, 6),
            new Pose("field_scarecrow", Creature.Action.SPAWN, -1, 10),
            new Pose("field_scarecrow", Creature.Action.ATTACK, -1, 5));

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int x = -24; x <= 24; x++) {
                    for (int z = -24; z <= 24; z++) level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            });
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            server.runCommand("tp @a 1 " + (Y + 2.5) + " -5.5 0 15");
            context.waitTicks(20);

            for (Pose pose : POSES) {
                server.runCommand("summon " + MysticalCreatures.MODID + ":" + pose.id + " 1 " + Y + " 2.5 {NoAI:1b,Rotation:[160f,0f]}");
                context.waitTicks(4);
                server.runOnServer(s -> creatures(s.overworld()).forEach(c -> {
                    c.setAction(pose.action);
                    c.setSkin(pose.skin);
                }));
                context.waitTicks(pose.ticks);
                String seen = context.computeOnClient(minecraft -> {
                    for (Entity entity : minecraft.level.entitiesForRendering()) {
                        if (entity instanceof Creature creature) return creature.kind().id + " " + creature.action().name() + " " + creature.getSkin();
                    }
                    return "nenhuma criatura";
                });
                String expected = pose.id + " " + pose.action.name() + " " + pose.skin;
                if (!seen.equals(expected)) throw new AssertionError("o cliente viu " + seen + " em vez de " + expected);
                context.takeScreenshot("raras_" + pose.id + "_" + pose.action.name().toLowerCase(java.util.Locale.ROOT));
                server.runOnServer(s -> creatures(s.overworld()).forEach(Creature::discard));
                context.waitTicks(3);
            }

            // o chapéu de palha num suporte, os quatro ovos e a palha, e um ninho de fênix inteiro
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                ArmorStand stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
                stand.snapTo(-2.5, Y, 2.5, 200.0F, 0.0F);
                stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(LegendaryItems.STRAW_HAT));
                level.addFreshEntity(stand);
                int x = -1;
                for (Block egg : ModBlocks.EGGS.values()) level.setBlock(new BlockPos(x++, Y, 1), egg.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x, Y, 1), ModBlocks.NEST_STRAW.defaultBlockState(), Block.UPDATE_CLIENTS);
                // o molde do ninho, posto como o NestFeature põe, mas avisando o cliente (na geração do mundo não precisa)
                BlockPos nest = new BlockPos(-2, Y - 1, 5);
                s.getStructureTemplateManager().getOrEmpty(MysticalCreatures.id("nest/phoenix_nest")).placeInWorld(level, nest, nest,
                        new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
                                .addProcessor(new net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor(List.of(Blocks.AIR))),
                        level.getRandom(), Block.UPDATE_ALL);
            });
            context.waitTicks(10);
            context.takeScreenshot("raras_chapeu_ovos_e_ninho");
        }
    }

    private static List<Creature> creatures(ServerLevel level) {
        List<Creature> all = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
        return all;
    }
}
