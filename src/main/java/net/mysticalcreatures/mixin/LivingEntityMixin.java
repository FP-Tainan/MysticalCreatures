package net.mysticalcreatures.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.entity.alex.AlexEffects;
import net.mysticalcreatures.entity.brood.BroodEffects;
import net.mysticalcreatures.entity.fangs.FangEffects;
import net.mysticalcreatures.entity.mowz.EarthPower;
import net.mysticalcreatures.entity.mowz.MowzEffects;
import net.mysticalcreatures.item.AlexItems;
import net.mysticalcreatures.item.EarthItems;
import net.mysticalcreatures.item.RiftItems;
import net.mysticalcreatures.item.RockRoll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** O ácido gasta a armadura em dobro, e os efeitos do Mowzie's Mobs mexem no dano que chega e barram o que não pode pegar. */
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

    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    private void mysticalcreatures$refuses(MobEffectInstance effect, CallbackInfoReturnable<Boolean> result) {
        if (MowzEffects.refuses((LivingEntity) (Object) this, effect)) result.setReturnValue(false);
    }

    @Inject(method = "causeFallDamage", at = @At("HEAD"))
    private void mysticalcreatures$sandals(double distance, float multiplier, DamageSource source, CallbackInfoReturnable<Boolean> result) {
        EarthItems.landed((LivingEntity) (Object) this, distance);
    }

    /** Preso na teia, ninguém pula. */
    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void mysticalcreatures$webbed(CallbackInfo info) {
        if (BroodEffects.isStuck((LivingEntity) (Object) this)) info.cancel();
    }

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z", at = @At("HEAD"))
    private void mysticalcreatures$struggle(CallbackInfoReturnable<Boolean> result) {
        BroodEffects.swung((LivingEntity) (Object) this);
    }

    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void mysticalcreatures$pillar(CallbackInfo info) {
        EarthPower.jumped((LivingEntity) (Object) this);
    }

    @Inject(method = "tickEffects", at = @At("HEAD"))
    private void mysticalcreatures$eclipse(CallbackInfo info) {
        MowzEffects.eclipse((LivingEntity) (Object) this);
        BroodEffects.tick((LivingEntity) (Object) this);
        AlexEffects.tick((LivingEntity) (Object) this);
        RockRoll.tick((LivingEntity) (Object) this);
    }

    /** O escudo corrompido atira longe quem ele apara. */
    @Inject(method = "blockUsingItem", at = @At("TAIL"))
    private void mysticalcreatures$parried(ServerLevel level, LivingEntity attacker, DamageSource source, float damage, boolean fullyBlocked, CallbackInfo info) {
        RiftItems.parried(level, (LivingEntity) (Object) this, attacker);
    }

    /** As calças de centopeia sobem qualquer parede. */
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void mysticalcreatures$crawls(CallbackInfoReturnable<Boolean> result) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.horizontalCollision && !self.isSpectator() && !self.isInWater() && self.getItemBySlot(EquipmentSlot.LEGS).is(AlexItems.CENTIPEDE_LEGGINGS)) result.setReturnValue(true);
    }
}
