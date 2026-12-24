package net.mysticalcreatures.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Para dar uma presa nova, ou um medo novo, a um bicho do jogo. */
@Mixin(Mob.class)
public interface MobAccessor {
    @Accessor("targetSelector")
    GoalSelector mysticalcreatures$targetSelector();

    @Accessor("goalSelector")
    GoalSelector mysticalcreatures$goalSelector();
}
