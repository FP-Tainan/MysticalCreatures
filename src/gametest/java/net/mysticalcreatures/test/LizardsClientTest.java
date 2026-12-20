package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.LizardBolt;
import net.mysticalcreatures.entity.Lizards;
import net.mysticalcreatures.entity.WoodElf;
import net.mysticalcreatures.item.ElfItems;
import net.mysticalcreatures.item.LizardItems;

/**
 * Os extras no cliente: os homens-lagarto do tral (o comum, o guerreiro, o engenheiro com o clarão do cano e a
 * mulher-lagarto), o bruto de elmo e o sem elmo golpeando, os seis elfos da floresta (um mirando com o arco) e um
 * suporte com a cabeça de lagarto, a espada envenenada e o Arco Élfico, ao lado do projétil da escopeta. Fotos em
 * {@code build/run/clientGameTest/screenshots}.
 */
public class LizardsClientTest implements FabricClientGameTest {
    private static final int Y = 200;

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
                    for (int z = -24; z <= 24; z++) {
                        level.setBlock(new BlockPos(x, Y - 2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            });
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });

            // os lagartos: comum, guerreiro (as duas pinturas), engenheiro atirando e a mulher-lagarto
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "lizard", -4.5, 2.0, lizard -> lizard.setAggressive(true));
                place(level, "lizard_warrior", -2.3, 2.0, lizard -> { });
                place(level, "lizard_warrior", -0.1, 2.0, lizard -> lizard.setVariant(1));
                place(level, "lizard_engineer", 2.1, 2.0, lizard -> lizard.setAction(Creature.Action.SHOOT));
                place(level, "lizard_woman", 4.3, 2.0, lizard -> lizard.setVariant(1));
            });
            server.runCommand("tp @a 0.0 " + (Y + 2.5) + " -6.5 0 12");
            context.waitTicks(20);
            boolean shooting = context.computeOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.kind().id.equals("lizard_engineer")) return creature.action() == Creature.Action.SHOOT;
                }
                return false;
            });
            if (!shooting) throw new AssertionError("o cliente não vê o engenheiro atirando");
            context.takeScreenshot("extras_lagartos");
            clear(server);

            // os brutos: de elmo, parado; sem elmo (metade da vida), golpeando com a maça
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                place(level, "lizard_brute", -2.6, 3.0, brute -> { });
                place(level, "lizard_brute", 2.6, 3.0, brute -> {
                    brute.setVariant(1);
                    brute.setHealth(brute.getMaxHealth() / 2.0F);
                    brute.setAction(Creature.Action.ATTACK2);
                });
            });
            server.runCommand("tp @a 0.0 " + (Y + 4.0) + " -9.0 0 12");
            context.waitTicks(20);
            int bare = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof Creature creature && creature.kind().id.equals("lizard_brute") && creature.getHealth() <= creature.getMaxHealth() / 2.0F) count++;
                }
                return count;
            });
            if (bare != 1) throw new AssertionError("o cliente vê " + bare + " brutos sem elmo em vez de 1");
            context.takeScreenshot("extras_brutos");
            clear(server);

            // os seis elfos, o primeiro mirando com o Arco Élfico
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int i = 0; i < 6; i++) {
                    int skin = i;
                    place(level, "wood_elf", -4.0 + i * 1.6, 2.0, elf -> {
                        elf.setVariant(skin);
                        elf.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ElfItems.ELVEN_BOW));
                        if (skin == 0) elf.setAggressive(true);
                    });
                }
            });
            server.runCommand("tp @a 0.0 " + (Y + 1.8) + " -5.0 0 8");
            context.waitTicks(20);
            int elves = context.computeOnClient(minecraft -> {
                int count = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) if (entity instanceof WoodElf) count++;
                return count;
            });
            if (elves != 6) throw new AssertionError("o cliente vê " + elves + " elfos em vez de 6");
            context.takeScreenshot("extras_elfos");
            clear(server);

            // a cabeça, a espada e o arco num suporte; o projétil parado no ar ao lado
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                ArmorStand stand = new ArmorStand(level, -0.8, Y, 1.0);
                stand.setYRot(180.0F);
                stand.setYBodyRot(180.0F);
                stand.setYHeadRot(180.0F);
                stand.setShowArms(true);
                stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(LizardItems.LIZARD_HEAD));
                stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(LizardItems.POISONOUS_SWORD));
                stand.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ElfItems.ELVEN_BOW));
                level.addFreshEntity(stand);
                LizardBolt bolt = new LizardBolt(Lizards.LIZARD_BOLT, level);
                bolt.snapTo(1.2, Y + 1.2, 1.0, 90.0F, 0.0F);
                bolt.setNoGravity(true);
                level.addFreshEntity(bolt);
            });
            server.runCommand("tp @a 0.0 " + (Y + 1.6) + " -2.2 0 10");
            context.waitTicks(20);
            context.takeScreenshot("extras_itens");
            server.runOnServer(s -> {
                List<Entity> all = new ArrayList<>();
                for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof ArmorStand || entity instanceof LizardBolt) all.add(entity);
                all.forEach(Entity::discard);
            });
        }
    }

    private static void place(ServerLevel level, String id, double x, double z, Consumer<Creature> setup) {
        Creature creature = Kind.byId(id).type().create(level, EntitySpawnReason.COMMAND);
        creature.snapTo(x, Y, z, 180.0F, 0.0F);
        creature.setYHeadRot(180.0F);
        creature.setYBodyRot(180.0F);
        creature.setNoAi(true);
        creature.setPersistenceRequired();
        setup.accept(creature);
        level.addFreshEntity(creature);
    }

    private static void clear(TestServerContext server) {
        server.runOnServer(s -> {
            List<Creature> all = new ArrayList<>();
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
            all.forEach(Creature::discard);
        });
    }
}
