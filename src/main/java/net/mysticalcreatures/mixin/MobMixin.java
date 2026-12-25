package net.mysticalcreatures.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.mysticalcreatures.entity.ice.Alarm;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Quem escolhe uma galinha ou um aldeão como alvo chama os guardas deles; e os mortos-vivos estranham o quimono do murmur. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @Unique
    private boolean mysticalcreatures$calling;

    @Inject(method = "canAttack", at = @At("HEAD"), cancellable = true)
    private void mysticalcreatures$unsettled(LivingEntity target, CallbackInfoReturnable<Boolean> info) {
        if (AlexItems.unsettles((Mob) (Object) this, target)) info.setReturnValue(false);
    }

    @Inject(method = "setTarget", at = @At("TAIL"))
    private void mysticalcreatures$alarm(@Nullable LivingEntity target, CallbackInfo info) {
        if (target == null || this.mysticalcreatures$calling) return;
        this.mysticalcreatures$calling = true;
        Alarm.raise(target, (Mob) (Object) this);
        this.mysticalcreatures$calling = false;
    }
}
