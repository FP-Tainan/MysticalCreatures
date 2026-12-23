package net.mysticalcreatures.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.mysticalcreatures.entity.fangs.ThrownPitchfork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** O forcado arremessado fere menos que o tridente. */
@Mixin(ThrownTrident.class)
abstract class ThrownTridentMixin {
    @ModifyExpressionValue(method = "onHitEntity", at = @At(value = "CONSTANT", args = "floatValue=8.0"))
    private float mysticalcreatures$pitchforkDamage(float damage) {
        return (Object) this instanceof ThrownPitchfork pitchfork ? pitchfork.baseDamage() : damage;
    }
}
