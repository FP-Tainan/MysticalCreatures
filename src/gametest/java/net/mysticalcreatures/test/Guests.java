package net.mysticalcreatures.test;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerPlayer;

/** O jogador de verdade que algumas provas põem no mundo. */
final class Guests {
    private Guests() {}

    /**
     * Endireita a cabeça dele, que nasce virada ao acaso, e o tira do mundo se a prova falhar: com um jogador
     * longe, o jogo some com todo monstro que nasce nas outras arenas.
     */
    static void welcome(GameTestHelper helper, ServerPlayer player) {
        player.setYHeadRot(player.getYRot());
        GameTestInfo info;
        try {
            var field = GameTestHelper.class.getDeclaredField("testInfo");
            field.setAccessible(true);
            info = (GameTestInfo) field.get(helper);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("testInfo", e);
        }
        info.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {}

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {}

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                if (!player.isRemoved()) player.level().getServer().getPlayerList().remove(player);
            }

            @Override
            public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {}
        });
    }
}
