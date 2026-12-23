package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.mysticalcreatures.MysticalCreatures;

/** Onde dormem os chefes do Mowzie's Mobs que não vêm de jigsaw: a toca da Congedíbula e a câmara do Forjonauta. */
public final class MowzLair extends Structure {
    public enum Shape implements StringRepresentable {
        /** Um chefe dormindo no chão, à vista. */
        OPEN,
        /** Uma sala de pedra cavada na parede de uma caverna, com a porta para o vão. */
        CHAMBER;

        public static final Codec<Shape> CODEC = StringRepresentable.fromEnum(Shape::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final MapCodec<MowzLair> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Shape.CODEC.fieldOf("shape").forGetter(lair -> lair.shape),
            Identifier.CODEC.fieldOf("template").forGetter(lair -> lair.template),
            Codec.INT.fieldOf("min_y").forGetter(lair -> lair.minY),
            Codec.INT.fieldOf("max_y").forGetter(lair -> lair.maxY)
    ).apply(i, MowzLair::new));
    public static StructureType<MowzLair> TYPE;

    /** Até onde a câmara procura um vão de caverna e, dele, uma parede de quatro blocos. */
    private static final int REACH = 8, WALL = 4;
    private final Shape shape;
    private final Identifier template;
    private final int minY, maxY;

    public MowzLair(StructureSettings settings, Shape shape, Identifier template, int minY, int maxY) {
        super(settings);
        this.shape = shape;
        this.template = template;
        this.minY = minY;
        this.maxY = maxY;
    }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, MysticalCreatures.id("mowz_lair"), () -> CODEC);
        Piece.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("mowz_lair"), (StructurePieceType) Piece::new);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return this.shape == Shape.OPEN ? this.open(context) : this.chamber(context);
    }

    private Optional<GenerationStub> open(GenerationContext context) {
        int lowest = getLowestY(context, 16, 16);
        if (lowest < this.minY || lowest > this.maxY || !dry(context)) return Optional.empty();
        int x = context.chunkPos().getMinBlockX(), z = context.chunkPos().getMinBlockZ();
        BlockPos at = new BlockPos(x, context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()) + 1, z);
        Rotation rotation = Rotation.getRandom(context.random());
        return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new Piece(context.structureTemplateManager(), this.template, at, rotation))));
    }

    /** O meio do chunk não tem água por cima. */
    static boolean dry(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX() + 7, z = context.chunkPos().getMinBlockZ() + 7;
        return context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState())
                <= context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
    }

    private Optional<GenerationStub> chamber(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        int top = Math.min(this.maxY, context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()));
        // as mesmas colunas servem para várias paredes
        Map<Long, NoiseColumn> columns = new HashMap<>();
        for (int dx = -REACH; dx < REACH; dx += 2) {
            for (int dz = -REACH; dz < REACH; dz += 2) {
                NoiseColumn column = column(context, columns, x + dx, z + dz);
                int air = top;
                while (air > this.minY && column.isSolid(air)) air--;
                int ground = air;
                while (ground > this.minY && !column.isSolid(ground)) ground--;
                if (air <= this.minY || ground <= this.minY) continue;
                for (Direction way : Direction.Plane.HORIZONTAL) {
                    BlockPos wall = wall(context, columns, new BlockPos(x + dx, ground + 1, z + dz), way);
                    if (wall == null) continue;
                    Rotation rotation = switch (way) {
                        case NORTH -> Rotation.COUNTERCLOCKWISE_90;
                        case EAST -> Rotation.NONE;
                        case WEST -> Rotation.CLOCKWISE_180;
                        default -> Rotation.CLOCKWISE_90;
                    };
                    BlockPos at = wall.offset(new BlockPos(0, 0, -9).rotate(rotation));
                    return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new Piece(context.structureTemplateManager(), this.template, at, rotation))));
                }
            }
        }
        return Optional.empty();
    }

    /** Andando para este lado sobre o chão do vão, a primeira parede de quatro blocos; devolve o pé dela, um bloco abaixo. */
    private static BlockPos wall(GenerationContext context, Map<Long, NoiseColumn> columns, BlockPos from, Direction way) {
        BlockPos.MutableBlockPos at = from.mutable();
        for (int far = 1; far <= REACH; far++) {
            at.move(way);
            NoiseColumn column = column(context, columns, at.getX(), at.getZ());
            int base = at.getY() - 1, high = 1;
            while (column.isSolid(at.getY())) {
                if (high == WALL) return new BlockPos(at.getX(), base, at.getZ());
                at.move(Direction.UP);
                high++;
            }
        }
        return null;
    }

    private static NoiseColumn column(GenerationContext context, Map<Long, NoiseColumn> columns, int x, int z) {
        return columns.computeIfAbsent(BlockPos.asLong(x, 0, z), at -> context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState()));
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    /** O molde inteiro numa peça só. */
    public static final class Piece extends TemplateStructurePiece {
        static StructurePieceType TYPE;

        Piece(StructureTemplateManager templates, Identifier template, BlockPos at, Rotation rotation) {
            super(TYPE, 0, templates, template, template.toString(), settings(rotation), at);
        }

        Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(TYPE, tag, context.structureTemplateManager(), template -> settings(tag.read("Rot", Rotation.LEGACY_CODEC).orElseThrow()));
        }

        static StructurePlaceSettings settings(Rotation rotation) {
            return new StructurePlaceSettings().setRotation(rotation).addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.store("Rot", Rotation.LEGACY_CODEC, this.placeSettings.getRotation());
        }

        @Override
        protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {}
    }
}
