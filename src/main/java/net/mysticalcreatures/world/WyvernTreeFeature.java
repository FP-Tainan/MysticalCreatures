package net.mysticalcreatures.world;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.mysticalcreatures.block.WyvernLairBlocks;

/**
 * A árvore gigante do Covil das Serpes (o MoCWorldGenBigTree): 20 blocos de altura, tronco de 2 por 2 e uns quinze galhos
 * com colunas de folhas de 10 blocos. As folhas não caem sozinhas.
 */
public record WyvernTreeFeature() implements Feature {
    public static final MapCodec<WyvernTreeFeature> CODEC = MapCodec.unit(new WyvernTreeFeature());
    private static final int HEIGHT = 20, LEAVES = 10;
    private static final double TRUNK = 0.618, SLOPE = 0.381;

    /** Um galho: onde começa a coluna de folhas e em que altura ele sai do tronco. */
    private record Branch(BlockPos leaves, int base) {}

    @Override
    public MapCodec<WyvernTreeFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        BlockState ground = level.getBlockState(origin.below());
        if (!ground.is(WyvernLairBlocks.GRASS) && !ground.is(WyvernLairBlocks.DIRT)) return false;
        int free = clear(level, origin, origin.above(HEIGHT - 1));
        if (free >= 0 && free < 6) return false;
        int height = free < 0 ? HEIGHT : free, trunk = Math.min((int) (height * TRUNK), height - 1);
        List<Branch> branches = this.branches(level, random, origin, height, trunk);
        BlockState leaf = WyvernLairBlocks.LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (Branch branch : branches) {
            for (int up = 0; up < LEAVES; up++) disc(level, branch.leaves().above(up), up == 0 || up == LEAVES - 1 ? 2.0F : 3.0F, leaf);
        }
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) log(level, origin.offset(x, 0, z), origin.offset(x, trunk, z));
        for (Branch branch : branches) {
            if (branch.base() - origin.getY() >= height * 0.2) log(level, origin.atY(branch.base()), branch.leaves());
        }
        return true;
    }

    private List<Branch> branches(WorldGenLevel level, RandomSource random, BlockPos origin, int height, int trunk) {
        int perLayer = Math.max(1, (int) (1.382 + Math.pow(height / 13.0, 2.0))), top = origin.getY() + trunk;
        List<Branch> branches = new ArrayList<>();
        branches.add(new Branch(origin.above(height - LEAVES), top));
        for (int layer = height - LEAVES; layer >= 0; layer--) {
            float size = layerSize(layer, height);
            if (size < 0.0F) continue;
            for (int i = 0; i < perLayer; i++) {
                double reach = size * (random.nextFloat() + 0.328), angle = random.nextFloat() * 2.0 * Math.PI;
                int y = origin.getY() + layer - (layer == height - LEAVES ? 1 : 0);
                BlockPos leaves = new BlockPos(Mth.floor(reach * Math.sin(angle) + origin.getX() + 0.5), y, Mth.floor(reach * Math.cos(angle) + origin.getZ() + 0.5));
                if (clear(level, leaves, leaves.above(LEAVES)) >= 0) continue;
                double drop = Math.sqrt(leaves.distSqr(origin.atY(y))) * SLOPE;
                int base = leaves.getY() - drop > top ? top : (int) (leaves.getY() - drop);
                if (clear(level, origin.atY(base), leaves) < 0) branches.add(new Branch(leaves, base));
            }
        }
        return branches;
    }

    /** O raio da copa em cada camada: nada no terço de baixo, um semicírculo dali para cima. */
    private static float layerSize(int layer, int height) {
        if (layer < height * 0.3) return -1.0F;
        float half = height / 2.0F, off = half - layer;
        return Math.abs(off) >= half ? 0.0F : (float) Math.sqrt(half * half - off * off) * 0.5F;
    }

    private static void disc(WorldGenLevel level, BlockPos center, float radius, BlockState leaf) {
        int reach = (int) (radius + 0.618F);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                BlockPos pos = center.offset(x, 0, z);
                if (Mth.square(Math.abs(x) + 0.5) + Mth.square(Math.abs(z) + 0.5) <= radius * radius && level.isEmptyBlock(pos)) level.setBlock(pos, leaf, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void log(WorldGenLevel level, BlockPos from, BlockPos to) {
        BlockPos way = to.subtract(from);
        int steps = Math.max(Math.abs(way.getY()), Math.max(Math.abs(way.getX()), Math.abs(way.getZ())));
        Direction.Axis axis = Math.abs(way.getY()) >= steps ? Direction.Axis.Y : Math.abs(way.getX()) >= steps ? Direction.Axis.X : Direction.Axis.Z;
        BlockState log = WyvernLairBlocks.LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        for (int i = 0; i <= steps; i++) level.setBlock(step(from, way, i, steps), log, Block.UPDATE_CLIENTS);
    }

    /** Quantos blocos livres há na linha até o primeiro que atrapalha; -1 se ela toda estiver livre. */
    private static int clear(WorldGenLevel level, BlockPos from, BlockPos to) {
        BlockPos way = to.subtract(from);
        int steps = Math.max(Math.abs(way.getY()), Math.max(Math.abs(way.getX()), Math.abs(way.getZ())));
        for (int i = 0; i <= steps; i++) {
            BlockState state = level.getBlockState(step(from, way, i, steps));
            if (!state.isAir() && !state.is(BlockTags.REPLACEABLE_BY_TREES) && !state.is(BlockTags.LEAVES) && !state.is(WyvernLairBlocks.LOG)) return i;
        }
        return -1;
    }

    private static BlockPos step(BlockPos from, BlockPos way, int i, int steps) {
        double part = steps == 0 ? 0.0 : (double) i / steps;
        return from.offset(Mth.floor(way.getX() * part + 0.5), Mth.floor(way.getY() * part + 0.5), Mth.floor(way.getZ() * part + 0.5));
    }
}
