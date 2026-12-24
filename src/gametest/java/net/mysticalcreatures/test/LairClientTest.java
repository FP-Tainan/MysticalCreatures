package net.mysticalcreatures.test;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.Element;

/** Os covis nascidos de verdade num mundo comum de semente fixa: o mais próximo de cada um, com o dono em casa. */
public class LairClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creator -> {
            creator.setSeed("14");
            creator.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            TestServerContext server = singleplayer.getServer();
            for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false", "mob_griefing false")) server.runCommand("gamerule " + rule);
            server.runCommand("weather clear");
            server.runCommand("time set 3000");
            server.runCommand("gamemode spectator @a");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            int far = context.computeOnClient(minecraft -> {
                if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle();
                int old = minecraft.options.renderDistance().get();
                minecraft.options.renderDistance().set(6);
                return old;
            });
            StringBuilder wrong = new StringBuilder();
            for (String shape : new String[] {"roost", "cave"}) for (Element element : Element.values()) this.visit(context, server, element, shape, wrong);
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(far));
            if (!wrong.isEmpty()) throw new AssertionError(wrong.toString());
        }
    }

    private void visit(ClientGameTestContext context, TestServerContext server, Element element, String shape, StringBuilder wrong) {
        String id = element.id + "_dragon_" + shape;
        BlockPos at = server.computeOnServer(s -> {
            ServerLevel level = s.overworld();
            var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, MysticalCreatures.id(id)));
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure), BlockPos.ZERO, 12, false);
            return found == null ? null : found.getFirst();
        });
        if (at == null) {
            wrong.append("nenhum ").append(id).append(" por perto; ");
            return;
        }
        server.runCommand("tp @a " + (at.getX() + 8) + " 120 " + (at.getZ() + 8) + " 0 60");
        Vec3 home = null;
        for (int i = 0; i < 60 && home == null; i++) {
            context.waitTicks(20);
            home = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(Dragon.class, new AABB(at).inflate(24.0, 400.0, 24.0), Dragon::isAgeless).stream().map(dragon -> {
                dragon.setNoAi(true);
                return dragon.home();
            }).findFirst().orElse(null));
        }
        com.mojang.logging.LogUtils.getLogger().info("{} em {}, dono {}", id, at, home);
        if (home == null) {
            wrong.append(id).append(" sem dono em ").append(at).append("; ");
            return;
        }
        if (shape.equals("cave")) {
            this.photo(context, server, home.add(-9.0, 4.0, -9.0), 315, 20, id + "_1");
            this.photo(context, server, home.add(8.0, 3.0, 8.0), 135, 20, id + "_2");
        } else {
            this.photo(context, server, home.add(-24.0, 16.0, -24.0), 315, 28, id + "_1");
            this.photo(context, server, home.add(0.0, 45.0, 0.0), 0, 90, id + "_2");
        }
    }

    private void photo(ClientGameTestContext context, TestServerContext server, Vec3 from, int yaw, int pitch, String name) {
        server.runCommand("tp @a " + from.x + " " + from.y + " " + from.z + " " + yaw + " " + pitch);
        context.waitTicks(10);
        int loaded = -1, still = 0;
        for (int i = 0; i < 60 && still < 2; i++) {
            context.waitTicks(20);
            int now = context.computeOnClient(minecraft -> minecraft.level.getChunkSource().getLoadedChunksCount());
            still = now == loaded ? still + 1 : 0;
            loaded = now;
        }
        context.takeScreenshot("covil_" + name);
    }
}
