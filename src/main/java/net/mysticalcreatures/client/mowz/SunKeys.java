package net.mysticalcreatures.client.mowz;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.mysticalcreatures.entity.mowz.SunPower;

/**
 * Os cliques de mão vazia de quem tem o Poder do Sol, que o jogo não manda ao servidor: o direito chama o raio do céu; agachado, o direito solta
 * o raio solar, o esquerdo o clarão, e os dois juntos a supernova.
 */
final class SunKeys {
    private static boolean use, attack;

    private SunKeys() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SunKeys::tick);
    }

    private static void tick(Minecraft game) {
        boolean useNow = game.options.keyUse.isDown(), attackNow = game.options.keyAttack.isDown(), used = useNow && !use, attacked = attackNow && !attack;
        use = useNow;
        attack = attackNow;
        if (!used && !attacked || game.player == null || game.gui.screen() != null || !SunPower.ready(game.player) || !ClientPlayNetworking.canSend(SunPower.Ask.TYPE)) return;
        SunPower.Move move;
        if (game.player.isShiftKeyDown()) move = useNow && attackNow ? SunPower.Move.NOVA : used ? SunPower.Move.BEAM : SunPower.Move.FLARE;
        else if (used && free(game)) move = SunPower.Move.STRIKE;
        else return;
        ClientPlayNetworking.send(new SunPower.Ask(move));
    }

    /** O clique não é para abrir nada nem falar com ninguém. */
    private static boolean free(Minecraft game) {
        if (game.hitResult == null || game.hitResult.getType() == HitResult.Type.MISS) return true;
        return game.hitResult instanceof BlockHitResult hit && game.level.getBlockState(hit.getBlockPos()).getMenuProvider(game.level, hit.getBlockPos()) == null;
    }
}
