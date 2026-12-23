package net.mysticalcreatures.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.mysticalcreatures.entity.fangs.AcidCloud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A poção de ácido arremessada, além do efeito, deixa uma poça. */
@Mixin(ThrownSplashPotion.class)
abstract class SplashPotionMixin {
    @Inject(method = "onHitAsPotion", at = @At("TAIL"))
    private void mysticalcreatures$puddle(ServerLevel level, ItemStack potion, HitResult hit, CallbackInfo info) {
        if (AcidCloud.isAcid(potion)) AcidCloud.puddle(level, hit.getLocation(), 1.0F);
    }
}
