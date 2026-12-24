package net.mysticalcreatures.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.entity.fangs.FangEffects;
import net.mysticalcreatures.entity.mowz.MowzEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** O ácido gasta a armadura em dobro, e os efeitos do Mowzie's Mobs mexem no dano que chega. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyVariable(method = "doHurtEquipment", at = @At("STORE"), ordinal = 0)
    private int mysticalcreatures$acidWear(int wear) {
        return ((LivingEntity) (Object) this).hasEffect(FangEffects.ACID) ? wear * 2 : wear;
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float mysticalcreatures$temper(float damage, ServerLevel level, DamageSource source) {
        return MowzEffects.temper((LivingEntity) (Object) this, source, damage);
    }
}
