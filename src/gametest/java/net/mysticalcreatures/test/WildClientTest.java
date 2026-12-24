package net.mysticalcreatures.test;

import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.mysticalcreatures.entity.mowz.FoliaathBaby;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzEntities;
import net.mysticalcreatures.entity.mowz.MowzieCreature;
import net.mysticalcreatures.item.WildItems;

/** Fotos dos bichos soltos do Mowzie's Mobs: a Foliata e o broto dela, o Grutáceo, a Naga e o Lanterno. */
public class WildClientTest extends MowzClientTest {
    @Override
    protected void photos(ClientGameTestContext context, TestServerContext server) {
        BiConsumer<MowzieCreature, ServerLevel> up = (mob, level) -> call(mob, "mark", 1, true), open = up.andThen((mob, level) -> call(mob, "mark", 4, true)), slate = (mob, level) -> mob.setVariant(1);
        String plant = "foliaath", crab = "grottol", light = "lantern";
        context.waitTicks(40);
        this.row(context, server, "foliata", 2.2, 6.0, List.of(new Pose(plant, MowzAnim.NONE, 0, 180), new Pose(plant, MowzAnim.NONE, 50, 180, up), new Pose(plant, MowzAnim.NONE, 50, 180, open), new Pose(plant, MowzAnim.FOLIAATH_ATTACK, 4, 180, up), new Pose(plant, MowzAnim.FOLIAATH_DIE, 30, 180, up)));
        this.row(context, server, "grutaceo", 1.8, 5.0, List.of(new Pose(crab, MowzAnim.NONE, 0, 180), new Pose(crab, MowzAnim.NONE, 0, 225, slate), new Pose(crab, MowzAnim.GROTTOL_IDLE, 28, 180), new Pose(crab, MowzAnim.GROTTOL_BURROW, 12, 180), new Pose(crab, MowzAnim.GROTTOL_DIE, 45, 180)));
        this.effect(context, server, "broto", 2.6, 0.6, 12, level -> {
            for (int i = 0; i < 3; i++) {
                FoliaathBaby baby = MowzEntities.BABY_FOLIAATH.create(level, EntitySpawnReason.COMMAND);
                baby.snapTo(1.0 - i, Y, 1.0, 180.0F, 0.0F);
                turn(baby, 180.0F);
                baby.setGrowth(i == 0 ? 10 : 700);
                level.addFreshEntity(baby);
            }
        });
        this.nagas(context, server);
        this.row(context, server, "rochedo", 2.2, 6.0, List.of(new Pose("bluff", MowzAnim.NONE, 45, 180), new Pose("bluff", MowzAnim.BLUFF_ATTACK_START, 10, 180), new Pose("bluff", MowzAnim.BLUFF_ATTACK_END, 6, 180), new Pose("bluff", MowzAnim.BLUFF_DIE, 30, 180)));
        this.row(context, server, "fenda", 8.0, 9.0, List.of(new Pose("bluff", MowzAnim.NONE, 74, 235, (mob, level) -> call(mob, "slam", level))));
        this.row(context, server, "lanterno", 1.9, 5.0, List.of(new Pose(light, MowzAnim.NONE, 0, 180), new Pose(light, MowzAnim.LANTERN_PUFF, 7, 180), new Pose(light, MowzAnim.LANTERN_PUFF, 14, 180), new Pose(light, MowzAnim.NONE, 72, 215)));
        this.fly(server, false);
        server.runCommand("tp @a 0 " + Y + " 0 0 5");
        this.held(context, server, "adaga", WildItems.NAGA_FANG_DAGGER, null, player -> {});
        this.held(context, server, "zarabatana", WildItems.UMVUTHANA_BLOWGUN, null, player -> player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND));
    }

    private void nagas(ClientGameTestContext context, TestServerContext server) {
        String naga = "naga";
        BiConsumer<MowzieCreature, ServerLevel> high = (mob, level) -> mob.setPos(mob.getX(), Y + 2.0, mob.getZ()), hover = high.andThen((mob, level) -> call(mob, "mark", 1, true)),
                falling = high.andThen((mob, level) -> call(mob, "mark", 4, true)), down = (mob, level) -> call(mob, "mark", 2, true);
        this.row(context, server, "naga_voo", 13.0, 15.0, List.of(new Pose(naga, MowzAnim.NONE, 40, 215, high), new Pose(naga, MowzAnim.NONE, 40, 180, hover)));
        this.row(context, server, "naga_golpes", 13.0, 15.0, List.of(new Pose(naga, MowzAnim.NAGA_SPIT, 14, 200, hover), new Pose(naga, MowzAnim.NAGA_SWOOP, 28, 215, hover)));
        this.row(context, server, "naga_queda", 13.0, 15.0, List.of(new Pose(naga, MowzAnim.NONE, 40, 200, falling), new Pose(naga, MowzAnim.NONE, 40, 200, down)));
        this.row(context, server, "naga_morte", 13.0, 15.0, List.of(new Pose(naga, MowzAnim.NAGA_DIE_AIR, 50, 200, high), new Pose(naga, MowzAnim.NAGA_DIE_GROUND, 50, 200, down)));
    }
}
