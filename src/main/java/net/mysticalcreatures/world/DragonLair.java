package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.ice.Dragon;
import net.mysticalcreatures.entity.ice.Element;

/**
 * Onde vivem os dragões do Ice and Fire: a caverna funda em que um adulto dorme sobre o tesouro ({@link DragonCave}) e o
 * ninho a céu aberto de um jovem, com a terra em volta já estragada por ele ({@link DragonRoost}). As duas são contas
 * sobre a semente e a posição, para os pedaços do mapa se encaixarem.
 */
public final class DragonLair extends Structure {
    public enum Shape implements StringRepresentable {
        CAVE, ROOST;

        public static final Codec<Shape> CODEC = StringRepresentable.fromEnum(Shape::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final MapCodec<DragonLair> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Shape.CODEC.fieldOf("shape").forGetter(lair -> lair.shape),
            Element.CODEC.fieldOf("element").forGetter(lair -> lair.element)
    ).apply(i, DragonLair::new));
    public static StructureType<DragonLair> TYPE;

    /** Nenhum covil fica a menos disto do centro do mundo, onde o jogador nasce. */
    private static final int CALM = 1000;
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH};
    /** O que há de fundo e grande demais para uma caverna de dragão cortar. */
    private static final List<ResourceKey<StructureSet>> AVOIDED = List.of(BuiltinStructureSets.ANCIENT_CITIES, BuiltinStructureSets.TRIAL_CHAMBERS, ResourceKey.create(Registries.STRUCTURE_SET, MysticalCreatures.id("dwarf_village")));
    private final Shape shape;
    private final Element element;

    public DragonLair(StructureSettings settings, Shape shape, Element element) {
        super(settings);
        this.shape = shape;
        this.element = element;
    }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, MysticalCreatures.id("dragon_lair"), () -> CODEC);
        DragonCave.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("dragon_cave"), (StructurePieceType.ContextlessType) DragonCave::new);
        DragonRoost.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("dragon_roost"), (StructurePieceType.ContextlessType) DragonRoost::new);
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX() + 8, z = context.chunkPos().getMinBlockZ() + 8;
        if ((long) x * x + (long) z * z < (long) CALM * CALM) return Optional.empty();
        RandomSource random = context.random();
        int surface = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
        // o bioma que vale é o da superfície, mesmo para a caverna
        BlockPos top = new BlockPos(x, surface, z);
        if (this.shape == Shape.ROOST) {
            if (surface > height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) return Optional.empty();
            return Optional.of(new GenerationStub(top, builder -> builder.addPiece(new DragonRoost(this.element, top, 12 + random.nextInt(8), random.nextBoolean(), random.nextLong()))));
        }
        int floor = 40;
        for (int dx = 0; dx < 20; dx += 4) {
            for (int dz = 0; dz < 20; dz += 4) floor = Math.min(floor, height(context, x - 8 + dx, z - 8 + dz, Heightmap.Types.OCEAN_FLOOR_WG));
        }
        int y = floor - 20 - random.nextInt(30);
        if (y < context.heightAccessor().getMinY() + 20) return Optional.empty();
        DragonCave cave = DragonCave.around(this.element, new BlockPos(x, y, z), random);
        if (DwarfVillageStructure.overlaps(context, cave.getBoundingBox(), AVOIDED)) return Optional.empty();
        return Optional.of(new GenerationStub(top, builder -> builder.addPiece(cave)));
    }

    private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getFirstFreeHeight(x, z, type, context.heightAccessor(), context.randomState());
    }

    // ---------------------------------------------------------------- o que os dois covis dividem

    private static long mix(long seed, int x, int y, int z, int salt) {
        return RandomSupport.mixStafford13(seed + x * 0x9E3779B97F4A7C15L ^ RandomSupport.mixStafford13(z * 0xC2B2AE3D27D4EB4FL + y * 0x165667B19E3779F9L + salt));
    }

    /** Um número de 0 a 1 fixo para cada posição e assunto. */
    static float roll(long seed, int x, int y, int z, int salt) {
        return (mix(seed, x, y, z, salt) >>> 40) / (float) (1 << 24);
    }

    /** Se nesta posição saiu o que sai uma vez em {@code chance}. */
    static boolean once(long seed, int x, int y, int z, int salt, int chance) {
        return roll(seed, x, y, z, salt) * chance < 1.0F;
    }

    static RandomSource random(long seed, int x, int y, int z, int salt) {
        return RandomSource.create(mix(seed, x, y, z, salt));
    }

    static void chest(WorldGenLevel level, BlockPos pos, Element element, String table, RandomSource random) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, FACINGS[random.nextInt(3)]), 2);
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/" + element.id + "_dragon_" + table)));
    }

    /** O dono do covil: não envelhece mais e tem a casa aqui. */
    static void settle(WorldGenLevel level, Element element, Vec3 at, BlockPos home, boolean male, int days, boolean asleep, long seed) {
        if (!(element.dragon().type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Dragon dragon)) return;
        RandomSource random = random(seed, home.getX(), home.getY(), home.getZ(), 99);
        dragon.snapTo(at.x, at.y, at.z, random.nextFloat() * 360.0F, 0.0F);
        dragon.yBodyRot = dragon.yHeadRot = dragon.getYRot();
        dragon.born(random.nextInt(4), !male, days);
        dragon.setAgeless(true);
        dragon.setHome(Vec3.atBottomCenterOf(home));
        if (asleep) dragon.setAsleep(true);
        level.addFreshEntity(dragon);
    }
}
