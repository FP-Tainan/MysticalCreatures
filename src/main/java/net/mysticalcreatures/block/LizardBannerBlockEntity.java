package net.mysticalcreatures.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Vazia: existe só para o cliente desenhar o estandarte de 3 blocos (o baú de 9 espaços do original não tinha uso). */
public class LizardBannerBlockEntity extends BlockEntity {
    public LizardBannerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LIZARD_BANNER_ENTITY, pos, state);
    }
}
