package net.mysticalcreatures.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.feature.MonsterRoomFeature;
import net.minecraft.world.level.storage.loot.LootTable;
import net.mysticalcreatures.entity.fangs.Mimic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Um em cada vinte baús das masmorras é um mímico. */
@Mixin(MonsterRoomFeature.class)
abstract class MonsterRoomMixin {
    @WrapOperation(method = "*", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/RandomizableContainer;setBlockEntityLootTable(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Lnet/minecraft/resources/ResourceKey;)V"))
    private void mysticalcreatures$mimic(BlockGetter level, RandomSource random, BlockPos pos, ResourceKey<LootTable> table, Operation<Void> original) {
        original.call(level, random, pos, table);
        if (level instanceof ServerLevelAccessor world) Mimic.maybeSwallow(world, pos);
    }
}
