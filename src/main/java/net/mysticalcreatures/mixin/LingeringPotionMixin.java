package net.mysticalcreatures.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.mysticalcreatures.entity.fangs.AcidCloud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A poção persistente de ácido vira a névoa do verme roxo no lugar da nuvem de sempre. */
@Mixin(ThrownLingeringPotion.class)
abstract class LingeringPotionMixin {
    @Inject(method = "onHitAsPotion", at = @At("HEAD"), cancellable = true)
    private void mysticalcreatures$fog(ServerLevel level, ItemStack potion, HitResult hit, CallbackInfo info) {
        if (!AcidCloud.isAcid(potion)) return;
        level.addFreshEntity(AcidCloud.fog(level, hit.getLocation(), 6.0F, 2.0F));
        info.cancel();
    }
}
