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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;

/** As moradas nascidas de verdade num mundo comum de semente fixa: a mais próxima de cada uma, com quem mora nela. */
public class HomeClientTest implements FabricClientGameTest {
    /** A morada, quem mora nela, e de onde se tira a foto de fora: a distância e a altura. */
    protected record Home(String id, String owner, double far, double high) {}

    private static final List<Home> HOMES = List.of(new Home("cyclops_cave", "cyclops", 28.0, 14.0), new Home("hydra_cave", "hydra", 20.0, 10.0), new Home("pixie_village", "pixie", 24.0, 20.0),
            new Home("siren_island", "siren", 22.0, 12.0), new Home("gorgon_temple", "gorgon", 24.0, 14.0), new Home("graveyard", "", 17.0, 11.0));

    protected List<Home> homes() {
        return HOMES;
    }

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
            for (Home home : this.homes()) this.visit(context, server, home, wrong);
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(far));
            if (!wrong.isEmpty()) throw new AssertionError(wrong.toString());
        }
    }

    private void visit(ClientGameTestContext context, TestServerContext server, Home home, StringBuilder wrong) {
        BlockPos at = server.computeOnServer(s -> {
            ServerLevel level = s.overworld();
            var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, MysticalCreatures.id(home.id)));
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure), BlockPos.ZERO, 16, false);
            return found == null ? null : found.getFirst();
        });
        if (at == null) {
            wrong.append("nenhuma ").append(home.id).append(" por perto; ");
            return;
        }
        double x = at.getX() + 8.5, z = at.getZ() + 8.5;
        server.runCommand("tp @a " + x + " 120 " + z + " 0 60");
        Vec3 owner = null;
        double floor = Double.NaN;
        for (int i = 0; i < 40 && (Double.isNaN(floor) || owner == null && !home.owner.isEmpty()); i++) {
            context.waitTicks(20);
            owner = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(Mob.class, new AABB(at).inflate(40.0, 400.0, 40.0), mob -> !home.owner.isEmpty() && mob.getType() == Kind.byId(home.owner).type()).stream().map(mob -> {
                mob.setNoAi(true);
                return mob.position();
            }).findFirst().orElse(null));
            floor = server.computeOnServer(s -> {
                var structure = s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, MysticalCreatures.id(home.id))).value();
                var start = s.overworld().structureManager().getStartForStructure(structure, s.overworld().getChunk(at));
                return start == null ? Double.NaN : start.getBoundingBox().maxY() - 16.0;
            });
        }
        com.mojang.logging.LogUtils.getLogger().info("{} em {}, chão {}, dono {}", home.id, at, floor, owner);
        if (Double.isNaN(floor) || owner == null && !home.owner.isEmpty()) {
            wrong.append(home.id).append(" sem dono em ").append(at).append(", chão ").append(floor).append("; ");
            return;
        }
        this.photo(context, server, new Vec3(x - home.far * 0.7, floor + home.high, z - home.far * 0.7), 315, 28, home.id + "_1");
        this.photo(context, server, new Vec3(x, floor + home.high * 2.2, z), 0, 90, home.id + "_2");
        if (owner != null) this.photo(context, server, owner.add(-3.5, 2.5, -3.5), 315, 20, home.id + "_3");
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
        context.takeScreenshot("morada_" + name);
    }
}
