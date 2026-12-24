package net.mysticalcreatures.mixin;

import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import net.mysticalcreatures.entity.ice.Cyclops;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quem está na mão do ciclope fica de pé, em vez de sentado como numa montaria. */
@Mixin(HumanoidMobRenderer.class)
public abstract class HumanoidMobRendererMixin {
    @Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
    private static void mysticalcreatures$standWhenHeld(LivingEntity entity, HumanoidRenderState state, float partialTicks, ItemModelResolver models, CallbackInfo callback) {
        if (entity.getVehicle() instanceof Cyclops) state.isPassenger = false;
    }
}
