package net.mysticalcreatures.world;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A caverna em volta da vila dos anões. O salão acompanha as casas: o chão é plano entre elas e sobe em barranco até a
 * parede, o teto desce para as bordas, e colunas e estalactites quebram o vazio. Uma casca de rocha fecha o que era água,
 * lava ou caverna em volta. Tudo sai da semente e da posição, para os chunks se encaixarem.
 */
public final class DwarfCavern extends StructurePiece {
    public static StructurePieceType TYPE;
    /** Espessura da casca que veda a caverna, em blocos. */
    private static final int SHELL = 4;
    /** Quanto o teto e o chão podem variar além da altura pedida. */
    private static final int ROUGH = 6;
    private static final int COLUMN_CELL = 15, STALACTITE_CELL = 7;

    private final List<BoundingBox> houses;
    private final int margin, height, floor;
    private final long seed;

    private DwarfCavern(BoundingBox box, List<BoundingBox> houses, int margin, int height, int floor, long seed) {
        super(TYPE, 0, box);
        this.houses = houses;
        this.margin = margin;
        this.height = height;
        this.floor = floor;
        this.seed = seed;
    }

    public DwarfCavern(CompoundTag tag) {
        super(TYPE, tag);
        this.houses = tag.read("Houses", BoundingBox.CODEC.listOf()).orElse(List.of());
        this.margin = tag.getIntOr("Margin", 32);
        this.height = tag.getIntOr("Height", 24);
        this.floor = tag.getIntOr("Floor", 0);
        this.seed = tag.getLongOr("Seed", 0L);
    }

    /** A caverna que cabe estas casas: o chão dela é o da peça mais baixa. */
    static DwarfCavern around(List<BoundingBox> houses, int margin, int height, long seed) {
        BoundingBox all = BoundingBox.encapsulatingBoxes(houses).orElseThrow();
        int side = margin + SHELL, floor = all.minY();
        BoundingBox box = new BoundingBox(all.minX() - side, floor - SHELL - 1, all.minZ() - side, all.maxX() + side, floor + height + ROUGH + SHELL, all.maxZ() + side);
        return new DwarfCavern(box, List.copyOf(houses), margin, height, floor, seed);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.store("Houses", BoundingBox.CODEC.listOf(), this.houses);
        tag.putInt("Margin", this.margin);
        tag.putInt("Height", this.height);
        tag.putInt("Floor", this.floor);
        tag.putLong("Seed", this.seed);
    }

    /** O vão de uma coluna: do primeiro ao último bloco de ar; vazio quando o de baixo passa do de cima. */
    private record Gap(int low, int high) {
        static final Gap NONE = new Gap(0, -1);

        boolean open() {
            return this.low <= this.high;
        }
    }

    private Gap gap(int x, int z) {
        double distance = this.distanceToHouses(x, z);
        // a parede fica entre 55% e 100% da margem, em curvas largas com recortes miúdos
        double reach = this.margin * (0.78 + 0.17 * this.noise(x, z, 26.0, 1) + 0.05 * this.noise(x, z, 7.0, 2));
        double edge = distance / reach;
        if (edge >= 1.0) return Gap.NONE;
        double bank = smooth((edge - 0.25) / 0.75) * (this.height * 0.38 + 2.0 * this.noise(x, z, 9.0, 3));
        double ripple = distance <= 2.0 ? 0.0 : Math.max(0.0, this.noise(x, z, 12.0, 4)) * 1.6;
        double vault = this.height * Math.sqrt(1.0 - edge * edge * 0.9) + ROUGH * (0.7 * this.noise(x, z, 17.0, 5) + 0.3 * this.noise(x, z, 5.0, 6));
        int low = this.floor + 1 + Mth.floor(bank + ripple);
        int high = this.floor + Mth.floor(vault);
        // por cima das casas o teto nunca encosta nelas
        for (BoundingBox house : this.houses) {
            if (outside(x, z, house) <= 3.0) high = Math.max(high, Math.min(house.maxY() + 3, this.floor + this.height + ROUGH));
        }
        return low <= high ? new Gap(low, Math.min(high, this.floor + this.height + ROUGH)) : Gap.NONE;
    }

    private static double outside(int x, int z, BoundingBox box) {
        double dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX())), dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
        return Math.sqrt(dx * dx + dz * dz);
    }

    private double distanceToHouses(int x, int z) {
        double nearest = Double.MAX_VALUE;
        for (BoundingBox house : this.houses) nearest = Math.min(nearest, outside(x, z, house));
        return nearest;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        int minX = Math.max(this.boundingBox.minX(), chunk.minX()), maxX = Math.min(this.boundingBox.maxX(), chunk.maxX());
        int minZ = Math.max(this.boundingBox.minZ(), chunk.minZ()), maxZ = Math.min(this.boundingBox.maxZ(), chunk.maxZ());
        if (minX > maxX || minZ > maxZ) return;
        // os vãos deste pedaço e da borda, que decide a casca
        int depth = maxZ - minZ + 1 + 2 * SHELL;
        Gap[] gaps = new Gap[(maxX - minX + 1 + 2 * SHELL) * depth];
        for (int i = 0; i < gaps.length; i++) gaps[i] = this.gap(minX - SHELL + i / depth, minZ - SHELL + i % depth);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                Gap own = gaps[(x - minX + SHELL) * depth + z - minZ + SHELL];
                int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
                for (int dx = -SHELL; dx <= SHELL; dx++) {
                    for (int dz = -SHELL; dz <= SHELL; dz++) {
                        Gap near = gaps[(x + dx - minX + SHELL) * depth + z + dz - minZ + SHELL];
                        if (!near.open() || dx * dx + dz * dz > SHELL * SHELL) continue;
                        low = Math.min(low, near.low());
                        high = Math.max(high, near.high());
                    }
                }
                if (low > high) continue;
                for (int y = Math.max(low - SHELL, this.boundingBox.minY()); y <= Math.min(high + SHELL, this.boundingBox.maxY()); y++) {
                    BlockState old = level.getBlockState(pos.set(x, y, z));
                    if (old.is(Blocks.BEDROCK)) continue;
                    if (own.open() && y >= own.low() && y <= own.high()) level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    else if (!old.isSolidRender()) level.setBlock(pos, this.rock(x, y, z), Block.UPDATE_CLIENTS);
                }
            }
        }
        this.columns(level, minX, maxX, minZ, maxZ);
        this.stalactites(level, minX, maxX, minZ, maxZ);
    }

    /** Uma coluna do chão ao teto por célula de 15 blocos, em metade delas, longe das casas, mais larga nas pontas. */
    private void columns(WorldGenLevel level, int minX, int maxX, int minZ, int maxZ) {
        this.eachCell(COLUMN_CELL, 4, minX, maxX, minZ, maxZ, 11, (x, z, roll) -> {
            Gap gap = this.gap(x, z);
            if (roll > 0.5 || this.distanceToHouses(x, z) < 12.0 || gap.high() - gap.low() < 9) return;
            double radius = 1.3 + 3.0 * roll;
            for (int y = gap.low() - 2; y <= gap.high() + 2; y++) {
                double middle = Math.abs(2.0 * (y - gap.low()) / (gap.high() - gap.low()) - 1.0);
                this.disc(level, x, y, z, radius * (0.75 + 0.45 * middle * middle), minX, maxX, minZ, maxZ);
            }
        });
    }

    /** Estalactites do teto, uma por célula de 7 blocos em um terço delas, sem descer até as casas. */
    private void stalactites(WorldGenLevel level, int minX, int maxX, int minZ, int maxZ) {
        this.eachCell(STALACTITE_CELL, 3, minX, maxX, minZ, maxZ, 12, (x, z, roll) -> {
            Gap gap = this.gap(x, z);
            if (roll > 0.34 || !gap.open()) return;
            int free = gap.high() - Math.max(gap.low() + 5, this.distanceToHouses(x, z) < 4.0 ? this.floor + 15 : 0);
            int length = Math.min(free, 2 + (int) (roll * 40.0));
            double radius = 0.7 + length * 0.14;
            for (int step = -1; step < length; step++) {
                this.disc(level, x, gap.high() - step, z, radius * (1.0 - (double) Math.max(step, 0) / length), minX, maxX, minZ, maxZ);
            }
        });
    }

    @FunctionalInterface
    private interface Spot {
        void at(int x, int z, double roll);
    }

    /** O ponto sorteado de cada célula que pode tocar neste pedaço de chunk. */
    private void eachCell(int size, int reach, int minX, int maxX, int minZ, int maxZ, int salt, Spot spot) {
        for (int cellX = Math.floorDiv(minX - reach, size); cellX <= Math.floorDiv(maxX + reach, size); cellX++) {
            for (int cellZ = Math.floorDiv(minZ - reach, size); cellZ <= Math.floorDiv(maxZ + reach, size); cellZ++) {
                spot.at(cellX * size + (int) (this.random(cellX, cellZ, salt) * size), cellZ * size + (int) (this.random(cellX, cellZ, salt + 100) * size),
                        this.random(cellX, cellZ, salt + 200));
            }
        }
    }

    private void disc(WorldGenLevel level, int x, int y, int z, double radius, int minX, int maxX, int minZ, int maxZ) {
        int reach = Mth.ceil(radius);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int px = x + dx, pz = z + dz;
                if (px < minX || px > maxX || pz < minZ || pz > maxZ) continue;
                if (dx * dx + dz * dz > radius * radius * (1.0 + 0.35 * this.random(px, pz, y))) continue;
                if (level.getBlockState(pos.set(px, y, pz)).isAir()) level.setBlock(pos, this.rock(px, y, pz), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Ardósia embaixo e pedra em cima, trocando aos poucos entre Y -8 e Y 8, como no resto do mundo. */
    private BlockState rock(int x, int y, int z) {
        double stone = (y + 8) / 16.0;
        return (stone >= 1.0 || stone > 0.0 && this.random(x * 31 + y, z * 17 - y, 13) < stone ? Blocks.STONE : Blocks.DEEPSLATE).defaultBlockState();
    }

    private static double smooth(double value) {
        double t = Math.clamp(value, 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    /** Ruído suave de -1 a 1, com ondas de {@code scale} blocos. */
    private double noise(int x, int z, double scale, int salt) {
        double u = x / scale, v = z / scale;
        int cellX = Mth.floor(u), cellZ = Mth.floor(v);
        double tx = smooth(u - cellX), tz = smooth(v - cellZ);
        double near = Mth.lerp(tx, this.random(cellX, cellZ, salt), this.random(cellX + 1, cellZ, salt));
        double far = Mth.lerp(tx, this.random(cellX, cellZ + 1, salt), this.random(cellX + 1, cellZ + 1, salt));
        return Mth.lerp(tz, near, far) * 2.0 - 1.0;
    }

    /** Um número de 0 a 1 fixo para cada posição. */
    private double random(int x, int z, int salt) {
        return (Mth.murmurHash3Mixer((int) (this.seed ^ this.seed >>> 32) ^ x * 374761393 ^ z * 668265263 ^ salt * 1274126177) >>> 1) / (double) Integer.MAX_VALUE;
    }
}
