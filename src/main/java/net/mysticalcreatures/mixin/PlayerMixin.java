package net.mysticalcreatures.mixin;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.mysticalcreatures.item.RockRoll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rolando com o peitoral rochoso, o jogador ocupa um bloco só, como quem nada. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "getDesiredPose", at = @At("HEAD"), cancellable = true)
    private void mysticalcreatures$curlsUp(CallbackInfoReturnable<Pose> result) {
        if (RockRoll.isRolling((Player) (Object) this)) result.setReturnValue(Pose.SWIMMING);
    }
}
