package net.mysticalcreatures.world;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.mowz.Umvuthana;
import net.mysticalcreatures.entity.mowz.Umvuthi;
import net.mysticalcreatures.item.TribeItems;

/** O bosque da tribo Umvuthana na savana: a fogueira no meio, o trono do Umvuthi, e em volta as casas no alto, as árvores, as fogueiras e as estacas. */
public final class UmvuthanaGrove extends Structure {
    public static final MapCodec<UmvuthanaGrove> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.INT.fieldOf("min_y").forGetter(grove -> grove.minY),
            Codec.INT.fieldOf("max_y").forGetter(grove -> grove.maxY)
    ).apply(i, UmvuthanaGrove::new));
    public static final ResourceKey<LootTable> CHEST = ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/umvuthana_grove"));
    public static StructureType<UmvuthanaGrove> TYPE;

    /** Onde a peça fica em relação ao ponto dela, e o quanto a caixa de choque encolhe em cada canto. */
    private record Place(BlockPos at, BlockPos low, BlockPos high) {
        static Place of(int x, int y, int z) {
            return new Place(new BlockPos(x, y, z), BlockPos.ZERO, BlockPos.ZERO);
        }
    }

    private static final Map<String, Place> PLACES = Map.ofEntries(
            Map.entry("platform_1", new Place(new BlockPos(-5, 0, -5), new BlockPos(1, 0, 0), new BlockPos(-3, 0, -3))),
            Map.entry("platform_2", new Place(new BlockPos(0, 0, -5), BlockPos.ZERO, new BlockPos(0, 0, -3))),
            Map.entry("platform_extend", Place.of(8, 1, -2)), Map.entry("firepit", Place.of(-3, -2, -3)), Map.entry("firepit_small_1", Place.of(-1, 0, -1)), Map.entry("firepit_small_2", Place.of(-1, 0, -1)),
            Map.entry("tree_1", new Place(new BlockPos(-5, 1, -3), new BlockPos(1, 0, 1), new BlockPos(-3, 0, -3))),
            Map.entry("tree_2", new Place(new BlockPos(-3, 1, -3), new BlockPos(2, 0, 1), new BlockPos(-1, 0, -3))),
            Map.entry("tree_3", new Place(new BlockPos(-3, 1, -3), new BlockPos(2, 0, 2), new BlockPos(-2, 0, -2))),
            Map.entry("spike_1", Place.of(-1, 1, 0)), Map.entry("spike_2", Place.of(0, 1, 0)), Map.entry("spike_3", Place.of(0, 1, 0)), Map.entry("spike_4", Place.of(0, 1, 0)),
            Map.entry("throne", new Place(new BlockPos(-9, 0, 0), new BlockPos(4, 0, 1), new BlockPos(-4, 0, -3))));

    private final int minY, maxY;

    public UmvuthanaGrove(StructureSettings settings, int minY, int maxY) {
        super(settings);
        this.minY = minY;
        this.maxY = maxY;
    }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, MysticalCreatures.id("umvuthana_grove"), () -> CODEC);
        Piece.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("umvuthana_grove"), (StructurePieceType) Piece::new);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int lowest = getLowestY(context, 16, 16);
        if (lowest < this.minY || lowest > this.maxY || !MowzLair.dry(context)) return Optional.empty();
        BlockPos center = surface(context, context.chunkPos().getMinBlockX() + 7, context.chunkPos().getMinBlockZ() + 7);
        return Optional.of(new GenerationStub(center, builder -> build(builder, context, center)));
    }

    /** O bloco de cima do chão nesta coluna. */
    private static BlockPos surface(GenerationContext context, int x, int z) {
        return new BlockPos(x, context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()) - 1, z);
    }

    private static void build(StructurePiecesBuilder builder, GenerationContext context, BlockPos center) {
        RandomSource random = context.random();
        Rotation facing = Rotation.getRandom(random);
        List<Piece> pieces = new ArrayList<>();
        add(builder, pieces, new Piece(context.structureTemplateManager(), "firepit", center, Rotation.getRandom(random)));
        BlockPos throne = center.offset(new BlockPos(0, 0, 9).rotate(facing));
        add(builder, pieces, new Piece(context.structureTemplateManager(), "throne", surface(context, throne.getX(), throne.getZ()), facing));
        scatter(builder, pieces, context, center, 2 + random.nextInt(2), 30, 13, 8, "platform_1", "platform_2");
        scatter(builder, pieces, context, center, 2 + random.nextInt(3), 30, 13, 14, "tree_1", "tree_2", "tree_3");
        scatter(builder, pieces, context, center, 2 + random.nextInt(3), 10, 8, 15, "firepit_small_1", "firepit_small_2");
        scatter(builder, pieces, context, center, 7 + random.nextInt(10), 10, 8, 15, "spike_1", "spike_2", "spike_3", "spike_4");
    }

    /** Tantas peças destas em volta do centro, em terra seca e sem encostar umas nas outras. */
    private static void scatter(StructurePiecesBuilder builder, List<Piece> pieces, GenerationContext context, BlockPos center, int count, int tries, int near, int spread, String... templates) {
        RandomSource random = context.random();
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < tries; j++) {
                float far = near + random.nextInt(spread), angle = random.nextInt(360) * Mth.DEG_TO_RAD;
                BlockPos at = surface(context, Mth.floor(center.getX() + far * Mth.sin(angle)), Mth.floor(center.getZ() + far * Mth.cos(angle)));
                if (context.chunkGenerator().getFirstFreeHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()) < at.getY()) continue;
                String template = templates[random.nextInt(templates.length)];
                Rotation rotation = Rotation.getRandom(random);
                Piece piece = new Piece(context.structureTemplateManager(), template, at, rotation);
                if (!clear(pieces, piece, null)) continue;
                add(builder, pieces, piece);
                if (template.equals("platform_2")) {
                    // a casa comprida ganha uma varanda, se couber
                    Piece extension = new Piece(context.structureTemplateManager(), "platform_extend", at, rotation);
                    if (clear(pieces, extension, piece)) add(builder, pieces, extension);
                }
                break;
            }
        }
    }

    private static void add(StructurePiecesBuilder builder, List<Piece> pieces, Piece piece) {
        builder.addPiece(piece);
        pieces.add(piece);
    }

    private static boolean clear(List<Piece> pieces, Piece piece, StructurePiece owner) {
        BoundingBox box = piece.bounds();
        return pieces.stream().allMatch(other -> other == owner || !other.getBoundingBox().intersects(box));
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    /** Uma peça do bosque: o molde e as marcas nele, que viram apoios até o chão, baús, máscaras na parede e o dono do trono. */
    public static final class Piece extends TemplateStructurePiece {
        static StructurePieceType TYPE;
        private final String shape;

        Piece(StructureTemplateManager templates, String shape, BlockPos at, Rotation rotation) {
            super(TYPE, 0, templates, location(shape), location(shape).toString(), MowzLair.Piece.settings(rotation), at.offset(PLACES.get(shape).at.rotate(rotation)));
            this.shape = shape;
        }

        Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(TYPE, tag, context.structureTemplateManager(), template -> MowzLair.Piece.settings(tag.read("Rot", Rotation.LEGACY_CODEC).orElseThrow()));
            this.shape = this.templateName.substring(this.templateName.lastIndexOf('/') + 1);
        }

        private static Identifier location(String shape) {
            return MysticalCreatures.id("mowz/umvuthana/" + shape);
        }

        public String shape() {
            return this.shape;
        }

        /** A caixa menor que o molde, para as copas poderem se cruzar. */
        BoundingBox bounds() {
            Place place = PLACES.get(this.shape);
            BlockPos a = StructureTemplate.transform(place.low, this.placeSettings.getMirror(), this.placeSettings.getRotation(), this.placeSettings.getRotationPivot());
            BlockPos b = StructureTemplate.transform(BlockPos.ZERO.offset(this.template.getSize()).offset(-1, -1, -1).offset(place.high), this.placeSettings.getMirror(), this.placeSettings.getRotation(), this.placeSettings.getRotationPivot());
            return BoundingBox.fromCorners(a.offset(this.templatePosition), b.offset(this.templatePosition));
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.store("Rot", Rotation.LEGACY_CODEC, this.placeSettings.getRotation());
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
            super.postProcess(level, structures, generator, random, chunk, chunkPos, reference);
            // a fogueira do meio cabe inteira num chunk só, então a tribo nasce uma vez
            if (this.shape.equals("firepit")) this.settle(level, random);
        }

        /** De cinco a nove nativos em volta da fogueira, presos a ela. */
        private void settle(WorldGenLevel level, RandomSource random) {
            BlockPos center = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, this.boundingBox.getCenter());
            int count = 5 + random.nextInt(5);
            for (int i = 0; i < count; i++) {
                Umvuthana native_ = Umvuthana.create(level.getLevel(), Umvuthana.Role.NATIVE);
                if (native_ == null) return;
                for (int j = 0; j < 20; j++) {
                    int far = 2 + random.nextInt(10);
                    float angle = random.nextInt(360) * Mth.DEG_TO_RAD;
                    BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.offset((int) (far * Mth.sin(angle)), 0, (int) (far * Mth.cos(angle))));
                    native_.snapTo(at.getX(), at.getY(), at.getZ(), random.nextFloat() * 360.0F, 0.0F);
                    if (at.getY() <= level.getMinY() || !level.noCollision(native_)) continue;
                    native_.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.STRUCTURE, null);
                    native_.setHomeTo(center, 25);
                    level.addFreshEntityWithPassengers(native_);
                    break;
                }
            }
        }

        @Override
        protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
            Rotation rotation = this.placeSettings.getRotation();
            String[] words = marker.split("_");
            switch (words[0]) {
                case "support" -> {
                    level.setBlock(pos, Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
                    down(level, pos.below(), () -> Blocks.OAK_FENCE.defaultBlockState());
                }
                case "trunk" -> down(level, pos, () -> (random.nextFloat() < 0.2F ? TribeItems.CLAWED_LOG : Blocks.STRIPPED_JUNGLE_WOOD).defaultBlockState());
                case "leg" -> down(level, pos, () -> Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState());
                case "base" -> down(level, pos, () -> (random.nextFloat() < 0.5F ? Blocks.STRIPPED_MANGROVE_LOG : Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.RED)).defaultBlockState());
                case "umvuthi" -> this.enthrone(level, pos, rotation);
                case "skull" -> put(level, ground(level, pos).above(), skull(random));
                case "campfire" -> put(level, ground(level, pos).above(), Blocks.CAMPFIRE.defaultBlockState());
                case "spike" -> spike(level, pos, random, count(words, 1, 2), count(words, 2, 1), count(words, 3, 1), count(words, 4, 0));
                case "stairs" -> stairs(level, pos, random, rotation.rotate(way(words, Direction.EAST)));
                case "chest" -> {
                    if (words.length == 1) this.createChest(level, box, random, pos, CHEST, chest(rotation.rotate(Direction.NORTH)));
                    else if (random.nextFloat() < 0.5F) level.removeBlock(pos, false);
                    else this.createChest(level, box, random, ground(level, pos).above(), CHEST, chest(rotation.rotate(random.nextFloat() < 0.5F ? Direction.NORTH : Direction.EAST)));
                }
                case "mask" -> {
                    level.removeBlock(pos, false);
                    ItemFrame frame = new ItemFrame(level.getLevel(), pos, rotation.rotate(way(words, Direction.NORTH)));
                    frame.setItem(new ItemStack(TribeItems.mask(Umvuthana.Mask.values()[random.nextInt(Umvuthana.Mask.values().length)])), false);
                    level.addFreshEntity(frame);
                }
                default -> level.removeBlock(pos, false);
            }
        }

        private void enthrone(ServerLevelAccessor level, BlockPos pos, Rotation rotation) {
            put(level, pos, Blocks.AIR.defaultBlockState());
            if (!(Kind.byId("umvuthi").type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Umvuthi chief)) return;
            chief.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            chief.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
            chief.setDirection(rotation.rotate(3, 4));
            // a casa dele é a fogueira na frente do trono: é para lá que ele chama a tribo
            chief.setHomeTo(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.offset(new BlockPos(0, 0, -18).rotate(rotation))), -1);
            level.addFreshEntityWithPassengers(chief);
        }

        private static int count(String[] words, int index, int otherwise) {
            return words.length > index ? Integer.parseInt(words[index]) : otherwise;
        }

        private static Direction way(String[] words, Direction otherwise) {
            Direction way = words.length > 1 ? Direction.byName(words[1]) : null;
            return way == null ? otherwise : way;
        }

        private static BlockState chest(Direction facing) {
            return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
        }

        private static BlockState skull(RandomSource random) {
            return Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, random.nextInt(16));
        }

        /** Um bloco posto à mão: guarda a água que havia ali, e as cercas se ligam depois. */
        private static void put(ServerLevelAccessor level, BlockPos pos, BlockState state) {
            if (!level.getFluidState(pos).isEmpty() && state.hasProperty(BlockStateProperties.WATERLOGGED)) state = state.setValue(BlockStateProperties.WATERLOGGED, true);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            if (state.getBlock() instanceof CrossCollisionBlock || state.is(Blocks.LADDER) || state.is(Blocks.SKELETON_SKULL)) level.getChunk(pos).markPosForPostProcessing(pos);
        }

        private static BlockPos ground(ServerLevelAccessor level, BlockPos pos) {
            while (!Block.canSupportRigidBlock(level, pos) && pos.getY() > level.getMinY()) pos = pos.below();
            return pos;
        }

        /** Uma coluna daqui até o chão firme. */
        private static void down(ServerLevelAccessor level, BlockPos pos, java.util.function.Supplier<BlockState> state) {
            for (; !Block.canSupportRigidBlock(level, pos) && pos.getY() > level.getMinY(); pos = pos.below()) put(level, pos, state.get());
        }

        /** Quatro meios degraus descendo para este lado e, se o chão ainda não chegou, uma escada de mão até ele. */
        private static void stairs(ServerLevelAccessor level, BlockPos pos, RandomSource random, Direction way) {
            for (int i = 1; i < 5; i++) {
                if (Block.canSupportRigidBlock(level, pos)) return;
                BlockState state = (random.nextFloat() > 0.5F ? Blocks.ACACIA_SLAB : Blocks.SMOOTH_RED_SANDSTONE_SLAB).defaultBlockState();
                put(level, pos, i % 2 == 1 ? state.setValue(SlabBlock.TYPE, SlabType.TOP) : state);
                pos = pos.relative(way);
                if (i % 2 == 0) pos = pos.below();
            }
            down(level, pos.relative(way.getOpposite()), () -> Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState());
            down(level, pos, () -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, way));
        }

        private static void spike(ServerLevelAccessor level, BlockPos at, RandomSource random, int logs, int fences, int bars, int skulls) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(at.getX(), level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, at.getX(), at.getZ()) - 1, at.getZ());
            for (Pair<Block, Integer> part : List.of(Pair.of(Blocks.STRIPPED_MANGROVE_LOG, logs), Pair.of(Blocks.MANGROVE_FENCE, fences), Pair.of(Blocks.IRON_BARS, bars))) {
                for (int i = 0; i < part.getSecond(); i++) {
                    put(level, pos, part.getFirst().defaultBlockState());
                    pos.move(Direction.UP);
                }
            }
            if (skulls > 0 && random.nextFloat() < 0.1F) put(level, pos, skull(random));
        }
    }
}
