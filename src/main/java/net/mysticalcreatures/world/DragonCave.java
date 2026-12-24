package net.mysticalcreatures.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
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
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.entity.ice.Element;

/**
 * A caverna do dragão adulto: um salão achatado e três ou quatro bolsões colados nele, com a casca de pedra estragada
 * pelo sopro e minérios nela, estalactites, moedas e baús pelo chão e o dono dormindo no meio.
 */
public final class DragonCave extends StructurePiece {
    static StructurePieceType TYPE;
    private static final TagKey<Block> SPOILED = tag("dragon_environment_blocks"), COMMON = tag("dragon_cave_common_ores"), UNCOMMON = tag("dragon_cave_uncommon_ores"), RARE = tag("dragon_cave_rare_ores");
    private static final int STONE = 1, ORE = 3, FLOOR = 4, HOLLOW = 10, CEILING = 30;

    /** O salão e os bolsões; a casca do salão é cortada na metade da altura, a dos bolsões é uma bola inteira. */
    private record Sphere(BlockPos at, int radius) {}

    private final Element element;
    private final BlockPos center;
    private final boolean male;
    private final int days;
    private final long seed;
    private final List<Sphere> spheres;

    private DragonCave(Element element, BlockPos center, boolean male, int days, long seed, List<Sphere> spheres) {
        super(TYPE, 0, box(spheres));
        this.element = element;
        this.center = center;
        this.male = male;
        this.days = days;
        this.seed = seed;
        this.spheres = spheres;
    }

    public DragonCave(CompoundTag tag) {
        super(TYPE, tag);
        this.element = tag.read("Element", Element.CODEC).orElse(Element.FIRE);
        this.center = tag.read("Center", BlockPos.CODEC).orElse(BlockPos.ZERO);
        this.male = tag.getBooleanOr("Male", false);
        this.days = tag.getIntOr("Days", 75);
        this.seed = tag.getLongOr("Seed", 0L);
        List<BlockPos> centers = tag.read("Centers", BlockPos.CODEC.listOf()).orElse(List.of());
        int[] sizes = tag.getIntArray("Radii").orElse(new int[0]);
        this.spheres = new ArrayList<>();
        for (int i = 0; i < Math.min(centers.size(), sizes.length); i++) this.spheres.add(new Sphere(centers.get(i), sizes[i]));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.store("Element", Element.CODEC, this.element);
        tag.store("Center", BlockPos.CODEC, this.center);
        tag.putBoolean("Male", this.male);
        tag.putInt("Days", this.days);
        tag.putLong("Seed", this.seed);
        tag.store("Centers", BlockPos.CODEC.listOf(), this.spheres.stream().map(Sphere::at).toList());
        tag.putIntArray("Radii", this.spheres.stream().mapToInt(Sphere::radius).toArray());
    }

    private static TagKey<Block> tag(String id) {
        return TagKey.create(Registries.BLOCK, MysticalCreatures.id(id));
    }

    private static BoundingBox box(List<Sphere> spheres) {
        return BoundingBox.encapsulatingBoxes(spheres.stream().map(sphere -> new BoundingBox(sphere.at).inflatedBy(sphere.radius)).toList()).orElseThrow();
    }

    /** Sorteia o dono e, pelo tamanho dele, a caverna. */
    public static DragonCave around(Element element, BlockPos center, RandomSource random) {
        boolean male = random.nextBoolean();
        int days = 75 + random.nextInt(50), radius = (int) (days * 0.2F) + random.nextInt(4);
        List<Sphere> spheres = new ArrayList<>();
        spheres.add(new Sphere(center, radius));
        Direction[] ways = {Direction.NORTH, Direction.EAST, Direction.SOUTH};
        for (int i = 0; i < 3 + random.nextInt(2); i++) {
            Direction way = ways[random.nextInt(3)];
            int size = 2 * (int) (radius / 3.0F) + random.nextInt(8);
            spheres.add(new Sphere(center.relative(way, radius - 2), size));
        }
        return new DragonCave(element, center, male, days, random.nextLong(), spheres);
    }

    private boolean inShell(int x, int y, int z) {
        for (int i = 0; i < this.spheres.size(); i++) {
            Sphere sphere = this.spheres.get(i);
            int high = Math.abs(y - sphere.at.getY());
            if (high <= (i == 0 ? sphere.radius / 2 : sphere.radius) && far(sphere, x, y, z) <= sphere.radius * sphere.radius) return true;
        }
        return false;
    }

    /** O vão: liso até três quartos do raio e, daí até a borda, cada vez mais falho. */
    private boolean isHollow(int x, int y, int z) {
        for (int i = 0; i < this.spheres.size(); i++) {
            Sphere sphere = this.spheres.get(i);
            int radius = sphere.radius - 2, far = far(sphere, x, y, z);
            if (Math.abs(y - sphere.at.getY()) > radius / 2 || far > radius * radius) continue;
            int smooth = (int) (radius * 0.75);
            if (far <= smooth * smooth || far <= radius * radius * Math.max(DragonLair.roll(this.seed, x, y, z, HOLLOW + i), (float) smooth / radius)) return true;
        }
        return false;
    }

    private static int far(Sphere sphere, int x, int y, int z) {
        int dx = x - sphere.at.getX(), dy = y - sphere.at.getY(), dz = z - sphere.at.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        int minX = Math.max(this.boundingBox.minX(), chunk.minX()), maxX = Math.min(this.boundingBox.maxX(), chunk.maxX());
        int minZ = Math.max(this.boundingBox.minZ(), chunk.minZ()), maxZ = Math.min(this.boundingBox.maxZ(), chunk.maxZ());
        int minY = Math.max(this.boundingBox.minY(), level.getMinY() + 1), maxY = this.boundingBox.maxY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) for (int y = minY; y <= maxY; y++) {
            if (!this.inShell(x, y, z)) continue;
            BlockState old = level.getBlockState(pos.set(x, y, z));
            if (old.hasBlockEntity()) continue;
            if (this.isHollow(x, y, z)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            else if (old.getDestroySpeed(level, pos) >= 0.0F) level.setBlock(pos, this.wall(x, y, z), 2);
        }
        this.ceiling(level, chunk);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) for (int y = minY; y < this.center.getY(); y++) {
            if (!this.isHollow(x, y, z) || !level.isEmptyBlock(pos.set(x, y, z))) continue;
            BlockState below = level.getBlockState(pos.below());
            if (below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(SPOILED)) this.treasure(level, pos.immutable());
        }
        if (chunk.isInside(this.center)) DragonLair.settle(level, this.element, Vec3.atCenterOf(this.center), this.center, this.male, this.days, true, this.seed);
    }

    /** Pedra e pedregulho do elemento, com um minério a cada 46 blocos: metade do elemento, metade comuns, incomuns e raros. */
    private BlockState wall(int x, int y, int z) {
        IceBlocks.Ground ground = IceBlocks.GROUND.get(this.element);
        if (DragonLair.once(this.seed, x, y, z, ORE, 46)) {
            RandomSource random = DragonLair.random(this.seed, x, y, z, ORE + 100);
            TagKey<Block> ores;
            if (random.nextBoolean()) {
                ores = tag(this.element.id + "_dragon_cave_ores");
            } else {
                double chance = random.nextDouble();
                ores = chance <= 0.15 ? RARE : chance <= 0.45 ? UNCOMMON : COMMON;
            }
            var ore = BuiltInRegistries.BLOCK.getRandomElementOf(ores, random);
            if (ore.isPresent()) return ore.get().value().defaultBlockState();
        }
        return (DragonLair.roll(this.seed, x, y, z, STONE) < 0.5F ? ground.stone() : ground.cobblestone()).defaultBlockState();
    }

    /** De quinze a vinte e quatro estalactites por salão, mais compridas nas de raio. */
    private void ceiling(WorldGenLevel level, BoundingBox chunk) {
        BlockState stone = IceBlocks.GROUND.get(this.element).stone().defaultBlockState();
        for (int i = 0; i < this.spheres.size(); i++) {
            Sphere sphere = this.spheres.get(i);
            RandomSource random = DragonLair.random(this.seed, i, 0, 0, CEILING);
            for (int n = 0; n < 15 + random.nextInt(10); n++) {
                BlockPos top = sphere.at.offset(random.nextInt(sphere.radius) - sphere.radius / 2, sphere.radius / 2 - 1, random.nextInt(sphere.radius) - sphere.radius / 2);
                int length = (this.element == Element.LIGHTNING ? 6 : 3) + random.nextInt(3);
                for (int down = 0; down < length; down++) {
                    BlockPos at = top.below(down);
                    set(level, chunk, at, stone);
                    if (down < length / 2) for (Direction side : Direction.Plane.HORIZONTAL) set(level, chunk, at.relative(side), stone);
                }
            }
        }
    }

    private static void set(WorldGenLevel level, BoundingBox chunk, BlockPos pos, BlockState state) {
        if (chunk.isInside(pos) && !level.getBlockState(pos).hasBlockEntity()) level.setBlock(pos, state, 2);
    }

    /** O chão: moedas aqui e ali, o dobro na do macho, e um baú a cada cem blocos. */
    private void treasure(WorldGenLevel level, BlockPos pos) {
        RandomSource random = DragonLair.random(this.seed, pos.getX(), pos.getY(), pos.getZ(), FLOOR);
        int chance = random.nextInt(99) + 1;
        if (chance < 60) {
            if (random.nextInt(this.male ? 4 : 8) == 0) level.setBlock(pos, IceBlocks.PILES.get(this.element).defaultBlockState().setValue(IceBlocks.Pile.LAYERS, 1 + random.nextInt(7)), 2);
        } else if (chance == 61) {
            DragonLair.chest(level, pos, this.element, this.male ? "male_cave" : "female_cave", random);
        }
    }
}
