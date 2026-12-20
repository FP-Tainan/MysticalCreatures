package net.mysticalcreatures.mixin;

import net.mysticalcreatures.entity.Golems;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.golem.IronGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/** O golem de ferro não caça as criaturas que não eram monstros no original nem as domadas. */
@Mixin(IronGolem.class)
abstract class IronGolemMixin {
    @ModifyArg(method = "registerGoals", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/target/NearestAttackableTargetGoal;<init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;IZZLnet/minecraft/world/entity/ai/targeting/TargetingConditions$Selector;)V"),
            index = 5)
    private TargetingConditions.Selector mysticalcreatures$spare(TargetingConditions.Selector selector) {
        return Golems.spare(selector);
    }

    /** O empurrão também não vira briga com elas. */
    @Redirect(method = "doPush", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/golem/IronGolem;setTarget(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void mysticalcreatures$pushTarget(IronGolem golem, LivingEntity target) {
        if (!Golems.spares(target)) golem.setTarget(target);
    }
}
