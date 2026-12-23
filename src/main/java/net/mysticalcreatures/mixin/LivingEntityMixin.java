package net.mysticalcreatures.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.entity.fangs.FangEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** O ácido gasta a armadura em dobro. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyVariable(method = "doHurtEquipment", at = @At("STORE"), ordinal = 0)
    private int mysticalcreatures$acidWear(int wear) {
        return ((LivingEntity) (Object) this).hasEffect(FangEffects.ACID) ? wear * 2 : wear;
    }
}
