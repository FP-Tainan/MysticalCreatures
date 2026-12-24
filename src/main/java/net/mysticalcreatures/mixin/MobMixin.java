package net.mysticalcreatures.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.mysticalcreatures.entity.ice.Alarm;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quem escolhe uma galinha ou um aldeão como alvo chama os guardas deles. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @Unique
    private boolean mysticalcreatures$calling;

    @Inject(method = "setTarget", at = @At("TAIL"))
    private void mysticalcreatures$alarm(@Nullable LivingEntity target, CallbackInfo info) {
        if (target == null || this.mysticalcreatures$calling) return;
        this.mysticalcreatures$calling = true;
        Alarm.raise(target, (Mob) (Object) this);
        this.mysticalcreatures$calling = false;
    }
}
