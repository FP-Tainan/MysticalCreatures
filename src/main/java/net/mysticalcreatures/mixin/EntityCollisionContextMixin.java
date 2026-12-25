package net.mysticalcreatures.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.entity.alex.RockyRoller;
import net.mysticalcreatures.entity.ice.DeathWorm;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A areia não segura o verme da morte, que anda por dentro dela, nem as estalagmites seguram o rocky roller. */
@Mixin(EntityCollisionContext.class)
public abstract class EntityCollisionContextMixin {
    @Shadow
    @Final
    private @Nullable Entity entity;

    @Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
    private void mysticalcreatures$slipThroughSand(BlockState state, CollisionGetter level, BlockPos pos, CallbackInfoReturnable<VoxelShape> callback) {
        if (this.entity instanceof DeathWorm worm && worm.slips(state) || this.entity instanceof RockyRoller roller && roller.slips(state)) callback.setReturnValue(Shapes.empty());
    }
}
