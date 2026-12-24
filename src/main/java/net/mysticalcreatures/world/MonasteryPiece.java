package net.mysticalcreatures.world;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jspecify.annotations.Nullable;

/**
 * Uma peça do mosteiro: a peça de encaixe do jogo, mais as regras de espaço, de altura, de vizinhança e de assunto
 * que o {@link Monastery} segue ao montar.
 */
public final class MonasteryPiece extends SinglePoolElement {
    /** O espaço que a peça ocupa ({@code min}/{@code max}), o que ela exige livre ({@code check}) e o que abre por dentro ({@code interior}). */
    record Bounds(boolean ignore, boolean place, BlockPos min, BlockPos max, BlockPos offset, BlockPos checkMin, BlockPos checkMax,
                  Optional<BlockPos> interiorMin, Optional<BlockPos> interiorMax, Optional<String> special, Optional<String> needs, Optional<String> forbids) {
        static final Codec<Bounds> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.optionalFieldOf("ignore_bounds", false).forGetter(Bounds::ignore),
                Codec.BOOL.optionalFieldOf("place_bounds", true).forGetter(Bounds::place),
                corner("bounds_min_offset").forGetter(Bounds::min),
                corner("bounds_max_offset").forGetter(Bounds::max),
                corner("offset").forGetter(Bounds::offset),
                corner("check_bounds_min_offset").forGetter(Bounds::checkMin),
                corner("check_bounds_max_offset").forGetter(Bounds::checkMax),
                BlockPos.CODEC.optionalFieldOf("interior_bounds_min_offset").forGetter(Bounds::interiorMin),
                BlockPos.CODEC.optionalFieldOf("interior_bounds_max_offset").forGetter(Bounds::interiorMax),
                Codec.STRING.optionalFieldOf("special_bounds").forGetter(Bounds::special),
                Codec.STRING.optionalFieldOf("needs_overlap_bounds").forGetter(Bounds::needs),
                Codec.STRING.optionalFieldOf("forbidden_overlap_bounds").forGetter(Bounds::forbids)
        ).apply(i, Bounds::new));
        static final Bounds NONE = new Bounds(false, true, BlockPos.ZERO, BlockPos.ZERO, BlockPos.ZERO, BlockPos.ZERO, BlockPos.ZERO, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

        private static MapCodec<BlockPos> corner(String name) {
            return BlockPos.CODEC.optionalFieldOf(name, BlockPos.ZERO);
        }
    }

    /** Quando a peça pode ser escolhida: a que distância do centro, a que altura do chão, com quantos caminhos abertos, longe de quem. */
    record Conditions(int minDepth, int maxDepth, Optional<Integer> minHeight, Optional<Integer> maxHeight, Optional<Integer> minPaths, Optional<Integer> maxPaths,
                      Optional<Integer> paths, List<Identifier> forbiddenParents, int parentsDepth) {
        static final Codec<Conditions> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("min_depth", -1).forGetter(Conditions::minDepth),
                Codec.INT.optionalFieldOf("max_depth", -1).forGetter(Conditions::maxDepth),
                Codec.INT.optionalFieldOf("min_height").forGetter(Conditions::minHeight),
                Codec.INT.optionalFieldOf("max_height").forGetter(Conditions::maxHeight),
                Codec.INT.optionalFieldOf("min_required_paths").forGetter(Conditions::minPaths),
                Codec.INT.optionalFieldOf("max_allowed_paths").forGetter(Conditions::maxPaths),
                Codec.INT.optionalFieldOf("num_paths_override").forGetter(Conditions::paths),
                Identifier.CODEC.listOf().optionalFieldOf("forbidden_parents", List.of()).forGetter(Conditions::forbiddenParents),
                Codec.INT.optionalFieldOf("forbidden_parents_depth", 1).forGetter(Conditions::parentsDepth)
        ).apply(i, Conditions::new));
        static final Conditions NONE = new Conditions(-1, -1, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), List.of(), 1);
    }

    record Tag(String name, int weight) {
        static final Codec<Tag> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("tag").forGetter(Tag::name), Codec.INT.optionalFieldOf("weight", 1).forGetter(Tag::weight)).apply(i, Tag::new));
    }

    /** O assunto da sala (depósito, biblioteca ou dojô): sorteado, herdado da sala de cima ou exigido. */
    record Tags(List<Tag> possible, boolean inherits, Optional<String> needs, int needsDepth) {
        static final Codec<Tags> CODEC = RecordCodecBuilder.create(i -> i.group(
                Tag.CODEC.listOf().optionalFieldOf("possible_tags", List.of()).forGetter(Tags::possible),
                Codec.BOOL.optionalFieldOf("inherits_tag", false).forGetter(Tags::inherits),
                Codec.STRING.optionalFieldOf("needs_tag").forGetter(Tags::needs),
                Codec.INT.optionalFieldOf("needs_tag_depth", 1).forGetter(Tags::needsDepth)
        ).apply(i, Tags::new));
        static final Tags NONE = new Tags(List.of(), false, Optional.empty(), 1);
    }

    public static final MapCodec<MonasteryPiece> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            templateCodec(), processorsCodec(), projectionCodec(),
            Bounds.CODEC.optionalFieldOf("bounds", Bounds.NONE).forGetter(piece -> piece.bounds),
            Conditions.CODEC.optionalFieldOf("conditions", Conditions.NONE).forGetter(piece -> piece.conditions),
            Tags.CODEC.optionalFieldOf("tags", Tags.NONE).forGetter(piece -> piece.tags),
            Codec.BOOL.optionalFieldOf("two_way", false).forGetter(piece -> piece.twoWay),
            Codec.INT.optionalFieldOf("gen_order", 0).forGetter(piece -> piece.order),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(piece -> piece.priority)
    ).apply(i, MonasteryPiece::new));
    static StructurePoolElementType<MonasteryPiece> TYPE;

    final Bounds bounds;
    final Conditions conditions;
    final Tags tags;
    /** Encaixa também pelo lado de quem sai, e não só de frente para quem o chama. */
    final boolean twoWay;
    /** Quem tem número menor é construído antes, e fica por baixo. */
    final int order;
    /** Quem tem número menor é tentado antes. */
    final int priority;

    private MonasteryPiece(Either<Identifier, StructureTemplate> template, Holder<StructureProcessorList> processors, StructureTemplatePool.Projection projection,
                           Bounds bounds, Conditions conditions, Tags tags, boolean twoWay, int order, int priority) {
        super(template, processors, projection, Optional.of(LiquidSettings.IGNORE_WATERLOGGING), Optional.empty());
        this.bounds = bounds;
        this.conditions = conditions;
        this.tags = tags;
        this.twoWay = twoWay;
        this.order = order;
        this.priority = priority;
    }

    @Override
    public StructurePoolElementType<?> getType() {
        return TYPE;
    }

    @Nullable String pickTag(RandomSource random) {
        int total = this.tags.possible.stream().mapToInt(Tag::weight).sum();
        if (total <= 0) return null;
        int pick = random.nextInt(total);
        for (Tag tag : this.tags.possible) if ((pick -= tag.weight) < 0) return tag.name;
        return null;
    }

    @Override
    public BoundingBox getBoundingBox(StructureTemplateManager templates, BlockPos at, Rotation rotation) {
        return this.box(templates, at, rotation, BlockPos.ZERO, BlockPos.ZERO);
    }

    BoundingBox checkBox(StructureTemplateManager templates, BlockPos at, Rotation rotation) {
        return this.box(templates, at, rotation, this.bounds.checkMin, this.bounds.checkMax);
    }

    @Nullable BoundingBox interiorBox(StructureTemplateManager templates, BlockPos at, Rotation rotation) {
        if (this.bounds.interiorMin.isEmpty() && this.bounds.interiorMax.isEmpty()) return null;
        return this.box(templates, at, rotation, this.bounds.interiorMin.orElse(BlockPos.ZERO), this.bounds.interiorMax.orElse(BlockPos.ZERO));
    }

    private BoundingBox box(StructureTemplateManager templates, BlockPos at, Rotation rotation, BlockPos low, BlockPos high) {
        Vec3i size = this.getSize(templates, Rotation.NONE);
        BlockPos from = this.bounds.min.offset(low), to = new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1).offset(this.bounds.max).offset(high);
        return BoundingBox.fromCorners(turn(from, rotation).offset(at), turn(to, rotation).offset(at));
    }

    static BlockPos turn(BlockPos pos, Rotation rotation) {
        return StructureTemplate.transform(pos, Mirror.NONE, rotation, BlockPos.ZERO);
    }

    /** O sorteio que caiu aqui deixa o encaixe para a segunda passada, a dos arremates. */
    static final class Later extends StructurePoolElement {
        static final Later INSTANCE = new Later();
        static final MapCodec<Later> CODEC = MapCodec.unit(INSTANCE);
        static StructurePoolElementType<Later> TYPE;

        private Later() {
            super(StructureTemplatePool.Projection.RIGID, Optional.empty());
        }

        @Override
        public Vec3i getSize(StructureTemplateManager templates, Rotation rotation) {
            return Vec3i.ZERO;
        }

        @Override
        public List<StructureTemplate.JigsawBlockInfo> getShuffledJigsawBlocks(StructureTemplateManager templates, BlockPos at, Rotation rotation, RandomSource random) {
            return List.of();
        }

        @Override
        public BoundingBox getBoundingBox(StructureTemplateManager templates, BlockPos at, Rotation rotation) {
            return new BoundingBox(at);
        }

        @Override
        public boolean place(StructureTemplateManager templates, net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.StructureManager structures,
                             net.minecraft.world.level.chunk.ChunkGenerator generator, BlockPos at, BlockPos reference, Rotation rotation, BoundingBox box, RandomSource random,
                             LiquidSettings liquids, boolean keepJigsaws) {
            return true;
        }

        @Override
        public StructurePoolElementType<?> getType() {
            return TYPE;
        }
    }
}
