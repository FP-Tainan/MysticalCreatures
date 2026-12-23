package net.mysticalcreatures.test;

import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.world.DwarfVillageStructure;

/**
 * As vilas subterrâneas nascidas de verdade: um mundo comum de semente fixa, a vila e a abandonada mais próximas, o
 * jogador levado até a praça de cada uma, e os moradores contados. Fotos em
 * {@code build/run/clientGameTest/screenshots}.
 */
public class DwarfVillagesClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creator -> {
            creator.setSeed("14");
            creator.setGameMode(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            TestServerContext server = singleplayer.getServer();
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode spectator @a");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            context.runOnClient(minecraft -> { if (!minecraft.gui.hud.isHidden()) minecraft.gui.hud.toggle(); });
            for (String id : new String[] {"dwarf_village", "abandoned_dwarf_village"}) {
                BlockPos center = server.computeOnServer(s -> {
                    ServerLevel level = s.overworld();
                    var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, MysticalCreatures.id(id)));
                    var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure), BlockPos.ZERO, 60, false);
                    if (found == null) throw new AssertionError("nenhuma " + id + " por perto");
                    BlockPos at = found.getFirst();
                    StructureStart start = level.structureManager().startsForStructure(at.getX() >> 4, at.getZ() >> 4, s2 -> s2 == structure.value()).getFirst();
                    if (!(start.getStructure() instanceof DwarfVillageStructure)) throw new AssertionError("achou " + start.getStructure());
                    // a segunda peça é a planta: o meio dela é a praça
                    return start.getPieces().get(1).getBoundingBox().getCenter();
                });
                this.photo(context, singleplayer, center.getX() + 0.5, center.getY() + 14.0, center.getZ() - 26.0, 0, 30, id + "_praca");
                this.photo(context, singleplayer, center.getX() + 26.0, center.getY() + 8.0, center.getZ() + 0.5, 90, 20, id + "_lado");
                this.photo(context, singleplayer, center.getX() + 0.5, center.getY() + 4.0, center.getZ() + 12.0, 160, 10, id + "_perto");
                TreeMap<String, Integer> people = server.computeOnServer(s -> {
                    TreeMap<String, Integer> found = new TreeMap<>();
                    for (Entity entity : s.overworld().getAllEntities()) {
                        if (entity instanceof Creature creature && creature.distanceToSqr(center.getX(), center.getY(), center.getZ()) < 90 * 90) found.merge(creature.kind().id, 1, Integer::sum);
                    }
                    return found;
                });
                com.mojang.logging.LogUtils.getLogger().info("moradores de {} em {}: {}", id, center, people);
                String bone = id.startsWith("abandoned") ? "skeleton_" : "";
                for (String who : new String[] {"dwarf_king", "dwarf_guard", "dwarf_villager"}) {
                    if (!people.containsKey(bone + who)) throw new AssertionError(id + " sem " + bone + who + ": " + people);
                }
            }
        }
    }

    private void photo(ClientGameTestContext context, TestSingleplayerContext singleplayer, double x, double y, double z, int yaw, int pitch, String name) {
        singleplayer.getServer().runCommand("tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        context.waitTicks(20);
        singleplayer.getConnection().waitForChunksRender();
        context.takeScreenshot("vilas_" + name);
    }
}
