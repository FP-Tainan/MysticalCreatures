package net.mysticalcreatures.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.mysticalcreatures.entity.Creature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** O jogo não deixa ninguém subir num jogador, porque o jogador não é gravado com o mundo; as criaturas daqui que vivem disso podem: ao sair, ele as deixa no chão. */
@Mixin(Entity.class)
abstract class EntityMixin {
    @ModifyExpressionValue(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
    private boolean mysticalcreatures$ridePlayers(boolean original, @Local(argsOnly = true) Entity mount) {
        return original || (Object) this instanceof Creature && mount instanceof Player;
    }
}
