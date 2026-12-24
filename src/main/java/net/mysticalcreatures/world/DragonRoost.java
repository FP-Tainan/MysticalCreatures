package net.mysticalcreatures.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.entity.ice.DragonBreath;
import net.mysticalcreatures.entity.ice.Element;

/**
 * O ninho a céu aberto: uma bacia rasa de terra estragada e, em volta dela, o chão do lugar mudando aos poucos, com
 * montes de moedas, baús, pedras, arcos e o que é de cada elemento: cinza, gelo de dragão ou espigões rachados.
 */
public final class DragonRoost extends StructurePiece {
    static StructurePieceType TYPE;
    /** Quanto a terra estragada passa da bacia, e o quanto os enfeites podem se afastar do ponto em que nascem. */
    private static final int AROUND = 13, SPILL = 12;
    private static final int RISE = 1, SOIL = 2, SPOIL = 3, PILE = 10, SPIRE = 11, SPIKE = 12, BOULDER = 13, COINS = 14, CHEST = 15, ARCH = 16;

    private final Element element;
    private final BlockPos origin;
    private final int radius;
    private final boolean male;
    private final long seed;

    public DragonRoost(Element element, BlockPos origin, int radius, boolean male, long seed) {
        super(TYPE, 0, new BoundingBox(origin).inflatedBy(radius + AROUND + SPILL));
        this.element = element;
        this.origin = origin;
        this.radius = radius;
        this.male = male;
        this.seed = seed;
    }

    public DragonRoost(CompoundTag tag) {
        super(TYPE, tag);
        this.element = tag.read("Element", Element.CODEC).orElse(Element.FIRE);
        this.origin = tag.read("Origin", BlockPos.CODEC).orElse(BlockPos.ZERO);
        this.radius = tag.getIntOr("Radius", 12);
        this.male = tag.getBooleanOr("Male", false);
        this.seed = tag.getLongOr("Seed", 0L);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.store("Element", Element.CODEC, this.element);
        tag.store("Origin", BlockPos.CODEC, this.origin);
        tag.putInt("Radius", this.radius);
        tag.putBoolean("Male", this.male);
        tag.putLong("Seed", this.seed);
    }

    /** O quadrado do raio de verdade para um raio e uma altura pedidos, na conta do original. */
    private static double area(int radius, int height) {
        double wide = (radius + height + radius) * 0.333F + 0.5F;
        return Mth.floor(wide * wide);
    }

    /** O bloco no jeito deste dragão, para sempre: o do covil não volta ao que era. */
    private BlockState spoil(BlockState state) {
        if (state.is(Blocks.WATER) || state.is(Blocks.SNOW)) return state;
        BlockState spoiled = DragonBreath.spoiled(this.element, state);
        return spoiled != state && spoiled.hasProperty(IceBlocks.REVERTS) ? spoiled.setValue(IceBlocks.REVERTS, false) : spoiled;
    }

    /** Se o chão desta posição mudou: quase sempre no meio, metade das vezes na borda. */
    private boolean changes(int x, int y, int z, double share) {
        return share <= 1.0 && DragonLair.roll(this.seed, x, y, z, SPOIL) > share * 0.5;
    }

    private double share(int x, int y, int z) {
        int reach = this.radius + AROUND;
        if (Math.abs(y - this.origin.getY()) > reach / 5) return 2.0;
        return far(x, y, z) / area(reach, reach / 5);
    }

    private double far(int x, int y, int z) {
        int dx = x - this.origin.getX(), dy = y - this.origin.getY(), dz = z - this.origin.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        int reach = this.radius + AROUND, height = reach / 5, ox = this.origin.getX(), oy = this.origin.getY(), oz = this.origin.getZ();
        for (int x = Math.max(ox - reach, chunk.minX()); x <= Math.min(ox + reach, chunk.maxX()); x++) {
            for (int z = Math.max(oz - reach, chunk.minZ()); z <= Math.min(oz + reach, chunk.maxZ()); z++) this.ground(level, x, z, height);
        }
        // os enfeites de perto da borda deste pedaço passam para dentro dele
        for (int z = Math.max(oz - reach, chunk.minZ() - SPILL); z <= Math.min(oz + reach, chunk.maxZ() + SPILL); z++) {
            for (int y = oy - height; y <= oy + height; y++) {
                for (int x = Math.max(ox - reach, chunk.minX() - SPILL); x <= Math.min(ox + reach, chunk.maxX() + SPILL); x++) {
                    double share = this.share(x, y, z);
                    if (share <= 1.0) this.decorate(level, chunk, x, y, z, share);
                }
            }
        }
        if (chunk.isInside(this.origin)) DragonLair.settle(level, this.element, Vec3.atBottomCenterOf(this.origin).add(0.0, 1.5, 0.0), this.origin, this.male, 40 + this.radius, false, this.seed);
    }

    /** Uma coluna do chão: o monte que a nivela, a terra da bacia, o vão por cima dela e a mudança em volta. */
    private void ground(WorldGenLevel level, int x, int z, int height) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int oy = this.origin.getY();
        for (int up = 0; up <= 2; up++) {
            pos.set(x, oy + up, z);
            if (this.far(x, oy + up, z) > area(this.radius, 2) || up == 2 && DragonLair.roll(this.seed, x, up, z, RISE) < 0.5F || level.isEmptyBlock(pos.below())) continue;
            level.setBlock(pos, this.spoil((level.isEmptyBlock(pos.above()) ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState()), 2);
        }
        int deep = this.radius / 5;
        double bowl = area(this.radius, deep);
        for (int up = -deep; up <= 1; up++) {
            double far = this.far(x, oy + up, z);
            if (far > bowl) continue;
            Block soil = far == bowl ? Blocks.COBBLESTONE : DragonLair.roll(this.seed, x, up, z, SOIL) < 0.5F ? Blocks.GRAVEL : Blocks.DIRT;
            level.setBlock(pos.set(x, oy + up, z), this.spoil(soil.defaultBlockState()), 2);
        }
        for (int up = 1; up <= 3; up++) {
            if (this.far(x, oy + up, z) <= area(this.radius - 2, 2)) level.setBlock(pos.set(x, oy + up, z), Blocks.AIR.defaultBlockState(), 2);
        }
        for (int y = oy - height; y <= oy + height; y++) {
            if (!this.changes(x, y, z, this.share(x, y, z))) continue;
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0.0F) continue;
            BlockState spoiled = this.spoil(state);
            if (spoiled != state) level.setBlock(pos, spoiled, 2);
        }
    }

    private void decorate(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, double share) {
        IceBlocks.Ground ground = IceBlocks.GROUND.get(this.element);
        if (this.element == Element.LIGHTNING) {
            if (share > 0.05 && this.once(x, y, z, SPIRE, 800)) this.spire(level, chunk, x, z, this.random(x, y, z, SPIRE));
            if (share > 0.05 && this.once(x, y, z, SPIKE, 1000)) this.spike(level, chunk, x, z, this.random(x, y, z, SPIKE));
        } else if (this.once(x, y, z, PILE, 1000)) {
            this.heap(level, chunk, x, z, this.element == Element.FIRE ? IceBlocks.ASH : IceBlocks.DRAGON_ICE, this.random(x, y, z, PILE));
        }
        if (share > 0.5 && this.once(x, y, z, BOULDER, 1000)) this.boulder(level, chunk, x, z, ground.cobblestone(), this.random(x, y, z, BOULDER));
        if (share < 0.3 && this.once(x, y, z, COINS, this.male ? 200 : 300)) this.coins(level, chunk, new BlockPos(x, y, z), this.random(x, y, z, COINS));
        if (share < 0.3 && this.once(x, y, z, CHEST, this.male ? 500 : 700) && inside(chunk, x, z)) {
            BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
            if (level.isEmptyBlock(top)) DragonLair.chest(level, top, this.element, "roost", this.random(x, y, z, CHEST));
        }
        if (this.once(x, y, z, ARCH, 5000)) this.arch(level, chunk, x, z, ground.cobblestone(), this.random(x, y, z, ARCH));
    }

    private boolean once(int x, int y, int z, int salt, int chance) {
        return DragonLair.once(this.seed, x, y, z, salt, chance);
    }

    private RandomSource random(int x, int y, int z, int salt) {
        return DragonLair.random(this.seed, x, y, z, salt + 100);
    }

    private static boolean inside(BoundingBox chunk, int x, int z) {
        return x >= chunk.minX() && x <= chunk.maxX() && z >= chunk.minZ() && z <= chunk.maxZ();
    }

    private static void set(WorldGenLevel level, BoundingBox chunk, BlockPos pos, Block block) {
        if (inside(chunk, pos.getX(), pos.getZ()) && !level.getBlockState(pos).hasBlockEntity()) level.setBlock(pos, block.defaultBlockState(), 2);
    }

    /** O terreno como era antes do ninho, que é igual visto de qualquer pedaço do mapa. */
    private static BlockPos surface(WorldGenLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z);
    }

    /** Um monte redondo de cinza ou de gelo de dragão. */
    private void heap(WorldGenLevel level, BoundingBox chunk, int x, int z, Block block, RandomSource random) {
        int size = random.nextInt(4);
        BlockPos base = surface(level, x, z);
        for (int up = 0; up < size; up++) {
            int wide = size - up;
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-wide, up, -wide), base.offset(wide, up, wide))) if (pos.distSqr(base) <= area(size, 0)) set(level, chunk, pos, block);
        }
    }

    /** Até três bolas de pedregulho emendadas, meio enterradas. */
    private void boulder(WorldGenLevel level, BoundingBox chunk, int x, int z, Block block, RandomSource random) {
        int start = random.nextInt(3);
        BlockPos at = surface(level, x, z).below();
        // só assenta no chão que não mudou
        for (int i = 0; i < 3 && this.changes(x, at.getY() - 1, z, this.share(x, at.getY() - 1, z)); i++) at = at.below();
        for (int i = 0; i < 3; i++) {
            int wide = start + random.nextInt(2), high = start + random.nextInt(2), deep = start + random.nextInt(2);
            float size = (wide + high + deep) * 0.333F + 0.5F;
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-wide, -high, -deep), at.offset(wide, high, deep))) if (pos.distSqr(at) <= size * size) set(level, chunk, pos, block);
            at = at.offset(random.nextInt(2 + start * 2) - start - 1, -random.nextInt(2), random.nextInt(2 + start * 2) - start - 1);
        }
    }

    private void arch(WorldGenLevel level, BoundingBox chunk, int x, int z, Block block, RandomSource random) {
        BlockPos base = surface(level, x, z), at = base;
        int high = 3 + random.nextInt(3), wide = Math.min(3, high - 2);
        Direction way = new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH}[random.nextInt(3)];
        boolean diagonal = random.nextBoolean();
        for (int up = 0; up < high; up++) set(level, chunk, base.above(up), block);
        for (int i = 0; i < wide; i++) {
            at = base.above(high).relative(way, i);
            if (diagonal) at = at.relative(way.getClockWise(), i);
            if (i < wide - 1 || random.nextBoolean()) set(level, chunk, at, block);
        }
        int floor = surface(level, at.getX(), at.getZ()).getY();
        for (at = at.below(); at.getY() >= floor; at = at.below()) set(level, chunk, at, block);
    }

    private void spire(WorldGenLevel level, BoundingBox chunk, int x, int z, RandomSource random) {
        IceBlocks.Ground ground = IceBlocks.GROUND.get(Element.LIGHTNING);
        BlockPos base = surface(level, x, z);
        int high = 5 + random.nextInt(5);
        Direction bump = Direction.NORTH;
        for (int up = 0; up < high; up++) {
            BlockPos at = base.above(up);
            set(level, chunk, at, ground.stone());
            if (random.nextBoolean()) bump = bump.getClockWise();
            if (up < 4) for (Direction side : Direction.Plane.HORIZONTAL) set(level, chunk, at.relative(side), ground.gravel());
            if (up < high - 2) set(level, chunk, at.relative(bump, up < 4 ? 2 : 1), ground.cobblestone());
        }
    }

    /** Uma lasca deitada de pedra, fina na ponta. */
    private void spike(WorldGenLevel level, BoundingBox chunk, int x, int z, RandomSource random) {
        Direction way = new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH}[random.nextInt(3)];
        boolean along = way.getAxis() == Direction.Axis.Z;
        BlockPos base = surface(level, x, z);
        Block stone = IceBlocks.GROUND.get(Element.LIGHTNING).stone();
        for (int i = 0; i < 5; i++) {
            int wide = along ? Math.max(0, 5 - (int) (i * 1.75F)) : 0, deep = along ? 0 : Math.max(0, 5 - (int) (i * 1.5F)), high = 5 - i;
            float size = (Math.max(0, 5 - (int) (i * 1.75F)) + high) * 0.333F + 0.5F;
            BlockPos middle = base.above().relative(way, i);
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-wide, -high, -deep), middle.offset(wide, high, deep))) {
                if (pos.distSqr(base) <= size * size && (i > 0 || random.nextFloat() < Math.max(pos.getY() - middle.getY(), 0) * 0.3F)) set(level, chunk, pos, stone);
            }
        }
    }

    /** Um montinho de moedas por cima do que houver. */
    private void coins(WorldGenLevel level, BoundingBox chunk, BlockPos middle, RandomSource random) {
        BlockState pile = IceBlocks.PILES.get(this.element).defaultBlockState();
        int layers = random.nextInt(3);
        for (int i = 0; i < layers; i++) {
            int wide = layers - i;
            for (BlockPos near : BlockPos.betweenClosed(middle.offset(-wide, i, -wide), middle.offset(wide, i, wide))) {
                int thick = 1 + random.nextInt(7);
                if (near.distSqr(middle) > area(wide, 0) || !inside(chunk, near.getX(), near.getZ())) continue;
                BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, near), below = top.below();
                BlockState under = level.getBlockState(below);
                if (under.getBlock() instanceof SnowLayerBlock) {
                    level.setBlock(below, pile.setValue(IceBlocks.Pile.LAYERS, under.getValue(SnowLayerBlock.LAYERS)), 2);
                    continue;
                }
                if (!level.isEmptyBlock(top)) continue;
                if (under.is(pile.getBlock())) level.setBlock(below, pile.setValue(IceBlocks.Pile.LAYERS, 8), 2);
                BlockState coins = pile.setValue(IceBlocks.Pile.LAYERS, thick);
                if (coins.canSurvive(level, top)) level.setBlock(top, coins, 2);
            }
        }
    }
}
