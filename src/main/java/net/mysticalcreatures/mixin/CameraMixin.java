package net.mysticalcreatures.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.mysticalcreatures.client.mowz.BossFeel;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A câmera treme com os passos e as pancadas dos chefes do Mowzie's Mobs. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    private Entity entity;
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    @Final
    private Quaternionf rotation;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void mysticalcreatures$tremble(float partialTicks, CallbackInfo info) {
        float[] way = BossFeel.tremble(this.entity, partialTicks);
        if (way == null) return;
        this.setRotation(this.yRot + way[1], this.xRot + way[0]);
        this.rotation.rotateZ((float) Math.toRadians(way[2]));
    }
}
