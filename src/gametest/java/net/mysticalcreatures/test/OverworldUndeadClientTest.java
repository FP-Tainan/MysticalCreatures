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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;

/**
 * Os 16 mortos-vivos do Luminous Overworld no cliente (fatia 13), em fileiras de quatro: os esqueletos calmos e mirando
 * (cada textura mostra um par de braços só) e os zumbis. Fotos em {@code build/run/clientGameTest/screenshots}.
 */
public class OverworldUndeadClientTest implements FabricClientGameTest {
    private static final int Y = 200;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            singleplayer.getConnection().waitForChunksRender();
            // ao entardecer: ainda claro para a foto, e o sol já não os queima
            server.runCommand("time set 12600");
            server.runCommand("gamerule spawn_mobs false");
            server.runOnServer(s -> {
                ServerLevel level = s.overworld();
                for (int x = -24; x <= 24; x++) {
                    for (int z = -24; z <= 24; z++) level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getAbilities().mayfly = true;
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            server.runCommand("gamemode creative @a");
            server.runOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            server.runCommand("tp @a 0 " + (Y + 1.2) + " -3.2 0 8");
            context.waitTicks(20);

            List<String> skeletons = Kind.all().stream().filter(k -> k.undead == Kind.Undead.SKELETON).map(k -> k.id).toList();
            List<String> zombies = Kind.all().stream().filter(k -> k.undead == Kind.Undead.ZOMBIE).map(k -> k.id).toList();
            for (int from = 0; from < skeletons.size(); from += 4) {
                List<String> row = skeletons.subList(from, Math.min(from + 4, skeletons.size()));
                this.row(context, server, row, 0, false, "esqueletos_" + from / 4 + "_calmos");
                this.row(context, server, row, 0, true, "esqueletos_" + from / 4 + "_mirando");
            }
            this.row(context, server, List.of("sunken_skeleton", "sunken_skeleton"), 1, false, "submersos_calmos");
            this.row(context, server, List.of("sunken_skeleton", "sunken_skeleton"), 1, true, "submersos_mirando");
            for (int from = 0; from < zombies.size(); from += 4) {
                this.row(context, server, zombies.subList(from, Math.min(from + 4, zombies.size())), 0, false, "zumbis_" + from / 4);
            }
        }
    }

    /** Uma fileira de frente para a câmera; com {@code firstVariant}, cada um da fila leva a variante seguinte. */
    private void row(ClientGameTestContext context, TestServerContext server, List<String> ids, int firstVariant, boolean aiming, String name) {
        for (int i = 0; i < ids.size(); i++) {
            double x = (ids.size() - 1) * 0.75 - i * 1.5;
            int variant = firstVariant > 0 ? firstVariant + i : 0;
            server.runCommand("summon " + MysticalCreatures.MODID + ":" + ids.get(i) + " " + x + " " + Y + " 1.5 {NoAI:1b,Variant:" + variant
                    + (aiming ? ",Aiming:1b" : "") + ",Rotation:[180f,0f]}");
        }
        context.waitTicks(8);
        int seen = context.computeOnClient(minecraft -> {
            int count = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (!(entity instanceof Creature creature) || creature.kind().undead == Kind.Undead.NONE) continue;
                if (creature.getSkin() >= 0 != aiming) throw new AssertionError(creature.kind().id + " com a textura " + creature.getSkin() + (aiming ? " mirando" : " calmo"));
                count++;
            }
            return count;
        });
        if (seen != ids.size()) throw new AssertionError("o cliente viu " + seen + " mortos-vivos em vez de " + ids.size());
        context.takeScreenshot("mortos_vivos_" + name);
        server.runOnServer(s -> {
            List<Creature> all = new ArrayList<>();
            for (Entity entity : s.overworld().getAllEntities()) if (entity instanceof Creature creature) all.add(creature);
            all.forEach(Creature::discard);
        });
        context.waitTicks(3);
    }
}
