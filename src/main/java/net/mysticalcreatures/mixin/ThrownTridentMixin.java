package net.mysticalcreatures.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.mysticalcreatures.entity.fangs.ThrownPitchfork;
import net.mysticalcreatures.entity.small.CactemSpear;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** O forcado e a lança do cactem arremessados ferem menos que o tridente. */
@Mixin(ThrownTrident.class)
abstract class ThrownTridentMixin {
    @ModifyExpressionValue(method = "onHitEntity", at = @At(value = "CONSTANT", args = "floatValue=8.0"))
    private float mysticalcreatures$pitchforkDamage(float damage) {
        if ((Object) this instanceof CactemSpear) return CactemSpear.DAMAGE;
        return (Object) this instanceof ThrownPitchfork pitchfork ? pitchfork.baseDamage() : damage;
    }
}
