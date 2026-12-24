package net.mysticalcreatures.test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.gamerules.GameRules;

/** A luz do céu nas provas. */
final class Skylight {
    private static final long PATIENCE = 2_000_000_000L;

    private Skylight() {}

    /** O que o céu diz agora, para as mensagens de erro. */
    static String describe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        return "céu " + level.getSkyDarken() + ", relógio " + level.getOverworldClockTime() + ", luz " + level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL)
                + ", chuva " + level.getRainLevel(1.0F) + ", trovão " + level.getThunderLevel(1.0F) + ", o tempo corre: " + level.getGameRules().get(GameRules.ADVANCE_TIME);
    }

    /**
     * Espera o jogo terminar a conta da luz da arena. Ela corre em outra linha de execução, no tempo do relógio, e as
     * provas passam mil tiques por segundo: com a máquina ocupada, a prova acabava antes de o sol chegar ao chão.
     */
    static void settle(GameTestHelper helper) {
        ThreadedLevelLightEngine engine = helper.getLevel().getChunkSource().getLightEngine();
        BlockPos middle = helper.absolutePos(new BlockPos(3, 1, 3));
        long limit = System.nanoTime() + PATIENCE;
        CompletableFuture<?> done = engine.waitForPendingTasks(SectionPos.blockToSectionCoord(middle.getX()), SectionPos.blockToSectionCoord(middle.getZ()));
        while (!done.isDone() && System.nanoTime() < limit) {
            engine.tryScheduleUpdate();
            LockSupport.parkNanos(200_000L);
        }
    }
}
