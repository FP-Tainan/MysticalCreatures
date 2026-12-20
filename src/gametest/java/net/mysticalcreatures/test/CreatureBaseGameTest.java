package net.mysticalcreatures.test;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.GameType;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/**
 * Todas as criaturas são da mesma classe-mãe, {@code Monster}, mas só as hostis podem agir como monstro: sumir no
 * pacífico e impedir o sono. Os goblins, que no original não eram monstros, também não. Sumir longe do jogador é de quem nasce na cota de monstros ou de ambiente. Um kodama ou uma ave mensageira se portam como animais.
 */
public class CreatureBaseGameTest {
    @GameTest
    public void onlyHostilesActLikeMonsters(GameTestHelper helper) {
        ServerPlayer jogador = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        List<String> erros = new ArrayList<>();
        for (Kind kind : Kind.all()) {
            boolean hostil = kind.temper == Kind.Temper.HOSTILE && kind.brain != Kind.Brain.GOBLIN;
            if (kind.type().isAllowedInPeaceful() == hostil) erros.add(kind.id + (hostil ? " fica no pacífico" : " some no pacífico"));
            Creature bicho = helper.spawnWithNoFreeWill(kind.type(), new BlockPos(1, 2, 1));
            // as montarias do Mythic Mounts são cavalos no original: deixam dormir e não somem, mesmo as bravas
            boolean montaria = kind.mount != null;
            if (bicho.isPreventingPlayerRest(helper.getLevel(), jogador) != (hostil && !montaria)) erros.add(kind.id + (hostil && !montaria ? " deixa dormir" : " impede o sono"));
            // some longe quem entra na cota de monstros ou de ambiente (o goblin das cavernas, como o morcego); as Sombras
            // e os embers invocados e o lacaio espantalho ficam, como no original
            boolean some = kind.category() != MobCategory.CREATURE && !kind.persistent && !montaria;
            if (bicho.removeWhenFarAway(10000.0) != some) erros.add(kind.id + (some ? " não some longe" : " some longe"));
            bicho.discard();
        }
        if (!erros.isEmpty()) helper.fail(String.join("; ", erros));
        helper.succeed();
    }
}
