package net.mysticalcreatures.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.mowz.Sculptor;

/** O mosteiro nascido de verdade no alto de uma montanha: um mundo comum de semente fixa, o mais próximo, por fora e por dentro. */
public class MonasteryClientTest implements FabricClientGameTest {
    /** A caixa do mosteiro, o meio do pátio e uma sala mobiliada. */
    private record Place(BoundingBox all, BlockPos court, BlockPos room) {}

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creator -> {
            creator.setSeed("14");
            creator.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            TestServerContext server = singleplayer.getServer();
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("weather clear");
            server.runCommand("time set 3000");
            server.runCommand("gamemode spectator @a");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            int far = context.computeOnClient(minecraft -> {
                if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle();
                int old = minecraft.options.renderDistance().get();
                minecraft.options.renderDistance().set(8);
                return old;
            });
            Place place = server.computeOnServer(s -> {
                ServerLevel level = s.overworld();
                var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, MysticalCreatures.id("monastery")));
                var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure), BlockPos.ZERO, 40, false);
                if (found == null) throw new AssertionError("nenhum mosteiro por perto");
                BlockPos at = found.getFirst();
                StructureStart start = level.structureManager().startsForStructure(at.getX() >> 4, at.getZ() >> 4, one -> one == structure.value()).getFirst();
                return new Place(start.getBoundingBox(), middle(start, "monastery/center]"), middle(start, "monastery/interior/(desk|bookshelf|barrels|shelf|dojo|dummies)"));
            });
            com.mojang.logging.LogUtils.getLogger().info("mosteiro em {}", place);
            double x = place.court.getX() + 0.5, y = place.court.getY(), z = place.court.getZ() + 0.5;
            this.photo(context, singleplayer, x, y + 45, z - 75, 0, 30, "norte");
            this.photo(context, singleplayer, x + 75, y + 45, z, 90, 30, "leste");
            this.photo(context, singleplayer, x, y + 45, z + 75, 180, 30, "sul");
            this.photo(context, singleplayer, x - 75, y + 45, z, 270, 30, "oeste");
            this.photo(context, singleplayer, x + 6, y + 8, z + 6, 135, 40, "patio");
            this.photo(context, singleplayer, x, y + 85, z, 0, 90, "de_cima");
            this.photo(context, singleplayer, place.room.getX() + 1.5, place.room.getY() + 1, place.room.getZ() + 1.5, 135, 15, "sala");
            this.photo(context, singleplayer, place.room.getX() - 1.5, place.room.getY() + 1, place.room.getZ() - 1.5, 315, 15, "sala_2");
            int masters = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(Sculptor.class, AABB.of(place.all)).size());
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(far));
            if (masters != 1) throw new AssertionError(masters + " escultores no mosteiro em " + place.court);
        }
    }

    private static BlockPos middle(StructureStart start, String name) {
        return start.getPieces().stream().filter(piece -> piece instanceof PoolElementStructurePiece one && java.util.regex.Pattern.compile(name).matcher(one.getElement().toString()).find())
                .findFirst().orElseThrow(() -> new AssertionError("sem " + name)).getBoundingBox().getCenter();
    }

    private void photo(ClientGameTestContext context, TestSingleplayerContext singleplayer, double x, double y, double z, int yaw, int pitch, String name) {
        singleplayer.getServer().runCommand("tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        context.waitTicks(10);
        // a visão longa chega redonda, e a espera do Fabric quer o quadrado inteiro: aqui se espera parar de chegar
        int loaded = -1, still = 0;
        for (int i = 0; i < 100 && still < 3; i++) {
            context.waitTicks(20);
            int now = context.computeOnClient(minecraft -> minecraft.level.getChunkSource().getLoadedChunksCount());
            still = now == loaded ? still + 1 : 0;
            loaded = now;
        }
        com.mojang.logging.LogUtils.getLogger().info("foto {} com {} chunks", name, loaded);
        context.takeScreenshot("mosteiro_" + name);
    }
}
