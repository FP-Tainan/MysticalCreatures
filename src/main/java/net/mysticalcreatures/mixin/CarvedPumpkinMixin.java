package net.mysticalcreatures.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.entity.GolemMole;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A abóbora esculpida em cima de um bloco de diamante monta o golem toupeira. */
@Mixin(CarvedPumpkinBlock.class)
abstract class CarvedPumpkinMixin {
    @Inject(method = "onPlace", at = @At("TAIL"))
    private void mysticalcreatures$buildGolemMole(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston, CallbackInfo info) {
        if (!oldState.is(state.getBlock())) GolemMole.tryBuild(level, pos);
    }
}
