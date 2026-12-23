package net.mysticalcreatures.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O ovo de anão (Dwarfs Tyranny, fatia 14), um por ofício: quebrado, cai; deixado no lugar, a cada tick aleatório tem 30%
 * de chance de chocar o anão. Não pede luz nem calor.
 */
public class DwarfEggBlock extends EggBlock {
    public static final float HATCH_CHANCE = 0.3F;
    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 10.0, 12.0);

    public DwarfEggBlock(String dwarf, Properties properties) {
        super(dwarf, properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() < HATCH_CHANCE) this.hatch(level, pos);
    }

    /** O anão sai do ovo, virado para um lado qualquer. */
    public @Nullable Creature hatch(ServerLevel level, BlockPos pos) {
        level.destroyBlock(pos, false);
        Creature dwarf = Kind.byId(this.creature()).type().spawn(level, pos, EntitySpawnReason.MOB_SUMMONED);
        if (dwarf != null) dwarf.setYRot(level.getRandom().nextFloat() * 360.0F);
        return dwarf;
    }

    /** Quebrado pelo jogador, só solta o ovo (o das feras é que choca na hora). */
    @Override
    public @Nullable Creature hatchOrKeep(ServerLevel level, BlockPos pos, net.minecraft.world.item.ItemStack tool) {
        return null;
    }
}
