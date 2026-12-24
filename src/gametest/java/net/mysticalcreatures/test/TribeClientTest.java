package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.mowz.*;
import net.mysticalcreatures.item.TribeItems;
import net.mysticalcreatures.world.UmvuthanaGrove;

/** O povo do sol no cliente: a tribo, as máscaras, o Umvuthi, os poderes e o bosque deles. */
public class TribeClientTest extends MowzClientTest {
    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        String one = "umvuthana", raptor = "umvuthana_raptor", crane = "umvuthana_crane", chief = "umvuthi";
        BiConsumer<MowzieCreature, ServerLevel> awake = (mob, level) -> call(mob, "mark", 1, true);
        context.waitTicks(40);
        this.row(context, server, "tribo_1", 1.6, 5.0, List.of(new Pose(one, MowzAnim.NONE, 0, 180, mask(Umvuthana.Mask.FEAR)), new Pose(one, MowzAnim.NONE, 0, 180, mask(Umvuthana.Mask.RAGE)), new Pose(one, MowzAnim.NONE, 0, 180, mask(Umvuthana.Mask.BLISS)),
                new Pose(one, MowzAnim.NONE, 0, 180, mask(Umvuthana.Mask.MISERY)), new Pose(raptor, MowzAnim.NONE, 0, 180, awake), new Pose(crane, MowzAnim.NONE, 0, 180, awake)));
        this.row(context, server, "tribo_2", 1.8, 5.0, List.of(new Pose(one, MowzAnim.NONE, 0, 270, awake), new Pose(raptor, MowzAnim.NONE, 0, 270, awake), new Pose(crane, MowzAnim.NONE, 0, 0, awake), new Pose(one, MowzAnim.NONE, 0, 180), new Pose(one, MowzAnim.TRIBE_EMERGE, 8, 180)));
        this.row(context, server, "tribo_3", 1.8, 5.0, List.of(new Pose(one, MowzAnim.TRIBE_ATTACK, 12, 180, awake), new Pose(raptor, MowzAnim.TRIBE_BLOCK, 5, 180, awake), new Pose(crane, MowzAnim.TRIBE_HEAL_LOOP, 20, 180, awake), new Pose(crane, MowzAnim.TRIBE_TELEPORT_START, 4, 180, awake),
                new Pose(one, MowzAnim.TRIBE_DIE, 40, 180, awake)));
        this.row(context, server, "umvuthi_1", 4.0, 9.0, List.of(new Pose(chief, MowzAnim.NONE, 0, 180, throne(180)), new Pose(chief, MowzAnim.CHIEF_BELLY_DRUM, 9, 180, throne(180)), new Pose(chief, MowzAnim.CHIEF_FLARE, 15, 180, throne(180)), new Pose(chief, MowzAnim.CHIEF_ROAR, 30, 180, throne(180))));
        this.row(context, server, "umvuthi_2", 4.0, 9.0, List.of(new Pose(chief, MowzAnim.NONE, 0, 270, throne(270)), new Pose(chief, MowzAnim.CHIEF_BLESS, 30, 180, throne(180)), new Pose(chief, MowzAnim.CHIEF_SUN_STRIKE, 9, 180, throne(180)), new Pose(chief, MowzAnim.CHIEF_DIE, 70, 180, throne(180))));
        this.row(context, server, "umvuthi_3", 6.0, 9.0, List.of(new Pose(chief, MowzAnim.CHIEF_SOLAR_BEAM, 40, 270, throne(270)), new Pose(chief, MowzAnim.CHIEF_SUPERNOVA, 56, 180, throne(180))));
        this.effect(context, server, "raio_antes", 9.0, 2.5, 26, level -> Sunstrike.call(level, caster(level), new BlockPos(0, Y - 1, 1)));
        this.effect(context, server, "raio_depois", 9.0, 2.5, 39, level -> Sunstrike.call(level, caster(level), new BlockPos(0, Y - 1, 1)));
        this.effect(context, server, "raio_marca", 5.0, 3.0, 60, level -> Sunstrike.call(level, caster(level), new BlockPos(0, Y - 1, 1)));
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "mascara_furia", TribeItems.mask(Umvuthana.Mask.FURY), TribeItems.mask(Umvuthana.Mask.FURY), player -> {});
        this.held(context, server, "mascara_sol", TribeItems.mask(Umvuthana.Mask.FAITH), TribeItems.SOL_VISAGE, player -> {});
        this.fly(server, true);
        this.grove(context, server);
    }

    private static BiConsumer<MowzieCreature, ServerLevel> mask(Umvuthana.Mask mask) {
        return (mob, level) -> {
            call(mob, "mark", 1, true);
            ((Umvuthana) mob).setMask(mask);
        };
    }

    /** O Umvuthi virado para este lado, que ele guarda como quarto de volta. */
    private static BiConsumer<MowzieCreature, ServerLevel> throne(float yaw) {
        return (mob, level) -> ((Umvuthi) mob).setDirection(Math.round(yaw / 90.0F) + 1);
    }

    /** Alguém longe da foto para ser o dono do golpe. */
    private static Umvuthi caster(ServerLevel level) {
        Umvuthi chief = (Umvuthi) Kind.byId("umvuthi").type().create(level, EntitySpawnReason.COMMAND);
        chief.snapTo(15.0, Y, -15.0);
        chief.setNoAi(true);
        level.addFreshEntity(chief);
        return chief;
    }

    /** Um bosque inteiro no chão do mundo plano, com todos parados. */
    private void grove(ClientGameTestContext context, TestServerContext server) {
        int[] at = new int[3];
        server.runOnServer(s -> {
            ServerLevel level = s.overworld();
            var generator = level.getChunkSource().getGenerator();
            var noise = level.getChunkSource().randomState();
            UmvuthanaGrove grove = new UmvuthanaGrove(new Structure.StructureSettings(HolderSet.empty()), -64, 320);
            StructureStart start = grove.generate(Holder.direct(grove), level.dimension(), level.registryAccess(), generator, generator.getBiomeSource(), noise.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED), noise,
                    level.getStructureTemplateManager(), 77L, new ChunkPos(2, 2), level, biome -> true);
            BoundingBox box = start.getBoundingBox();
            ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4)).forEach(chunk -> {
                level.getChunk(chunk.x(), chunk.z());
                start.placeInChunk(level, level.structureManager(), generator, level.getRandom(), new BoundingBox(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY() + 1, chunk.getMaxBlockZ()), chunk);
            });
            for (var mob : level.getEntitiesOfClass(MowzieCreature.class, new net.minecraft.world.phys.AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).inflate(8.0))) {
                mob.setNoAi(true);
                if (mob instanceof Umvuthana) call(mob, "mark", 1, true);
                else at[0] = Math.round(mob.getYRot());
            }
            at[1] = box.minY();
        });
        // de cima, e da fogueira olhando para o trono
        server.runCommand("tp @a 39 " + (at[1] + 40) + " 5 0 48");
        context.waitTicks(80);
        context.takeScreenshot("mowz_bosque_cima");
        double yaw = Math.toRadians(at[0]);
        server.runCommand("tp @a " + (39 - Math.sin(yaw) * 4) + " " + (at[1] + 6) + " " + (39 + Math.cos(yaw) * 4) + " " + (at[0] + 180) + " -5");
        context.waitTicks(30);
        context.takeScreenshot("mowz_bosque_trono");
        this.clear(context, server);
    }
}
