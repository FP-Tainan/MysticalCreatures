package net.mysticalcreatures.mixin;

import net.mysticalcreatures.entity.Golems;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** O golem de neve não atira nas criaturas que não eram monstros no original nem nas domadas. */
@Mixin(SnowGolem.class)
abstract class SnowGolemMixin {
    @ModifyArg(method = "registerGoals", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/target/NearestAttackableTargetGoal;<init>(Lnet/minecraft/world/entity/Mob;Ljava/lang/Class;IZZLnet/minecraft/world/entity/ai/targeting/TargetingConditions$Selector;)V"),
            index = 5)
    private TargetingConditions.Selector mysticalcreatures$spare(TargetingConditions.Selector selector) {
        return Golems.spare(selector);
    }
}
