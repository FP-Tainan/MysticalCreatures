package net.mysticalcreatures.world;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.mysticalcreatures.MysticalCreatures;

/**
 * A vila dos anões (e a abandonada): um jigsaw no fundo da terra dentro de uma caverna própria, a {@link DwarfCavern}, que
 * é escavada antes das casas. Só nasce com rocha de sobra em cima, e longe das cidades ancestrais e das câmaras de
 * desafio.
 */
public final class DwarfVillageStructure extends Structure {
    public static final MapCodec<DwarfVillageStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
            HeightProvider.CODEC.fieldOf("start_height").forGetter(s -> s.startHeight),
            Codec.intRange(8, 64).fieldOf("cave_margin").forGetter(s -> s.margin),
            Codec.intRange(12, 64).fieldOf("cave_height").forGetter(s -> s.height),
            Codec.intRange(0, 64).fieldOf("surface_clearance").forGetter(s -> s.clearance)
    ).apply(i, DwarfVillageStructure::new));
    public static StructureType<DwarfVillageStructure> TYPE;

    /** As estruturas fundas que a caverna cortaria. */
    private static final List<ResourceKey<StructureSet>> AVOIDED = List.of(BuiltinStructureSets.ANCIENT_CITIES, BuiltinStructureSets.TRIAL_CHAMBERS);
    /** Até onde uma delas se espalha a partir do chunk em que começa. */
    private static final int REACH = 8;

    private final Holder<StructureTemplatePool> startPool;
    private final HeightProvider startHeight;
    private final int margin, height, clearance;

    public DwarfVillageStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, HeightProvider startHeight, int margin, int height, int clearance) {
        super(settings);
        this.startPool = startPool;
        this.startHeight = startHeight;
        this.margin = margin;
        this.height = height;
        this.clearance = clearance;
    }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, MysticalCreatures.id("dwarf_village"), () -> CODEC);
        DwarfCavern.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("dwarf_cavern"),
                (net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType.ContextlessType) DwarfCavern::new);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int y = this.startHeight.sample(context.random(), VerticalAnchor.Context.from(context.chunkGenerator(), context.heightAccessor()));
        Optional<GenerationStub> stub = JigsawPlacement.addPieces(context, this.startPool, Optional.empty(), 1, new BlockPos(chunk.getMinBlockX(), y, chunk.getMinBlockZ()),
                false, Optional.empty(), new JigsawStructure.MaxDistance(116), PoolAliasLookup.EMPTY, DimensionPadding.ZERO, LiquidSettings.IGNORE_WATERLOGGING);
        if (stub.isEmpty()) return stub;
        StructurePiecesBuilder houses = stub.get().getPiecesBuilder();
        if (houses.isEmpty()) return Optional.empty();
        PiecesContainer pieces = houses.build();
        DwarfCavern cavern = DwarfCavern.around(pieces.pieces().stream().map(StructurePiece::getBoundingBox).toList(), this.margin, this.height,
                context.seed() ^ chunk.x() * 341873128712L ^ chunk.z() * 132897987541L);
        BoundingBox box = cavern.getBoundingBox();
        if (box.minY() <= context.heightAccessor().getMinY() + 2 || !this.underRock(context, box) || overlaps(context, box, AVOIDED)) return Optional.empty();
        // a caverna primeiro: as casas entram depois, por cima do que ela escavou
        StructurePiecesBuilder all = new StructurePiecesBuilder();
        all.addPiece(cavern);
        pieces.pieces().forEach(all::addPiece);
        return Optional.of(new GenerationStub(stub.get().position(), Either.right(all)));
    }

    /** O chão lá em cima (nos cantos, nos lados e no meio) fica acima do teto da caverna, com folga. */
    private boolean underRock(GenerationContext context, BoundingBox box) {
        for (int x : new int[] {box.minX(), box.getCenter().getX(), box.maxX()}) {
            for (int z : new int[] {box.minZ(), box.getCenter().getZ(), box.maxZ()}) {
                int ground = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
                if (ground < box.maxY() + this.clearance) return false;
            }
        }
        return true;
    }

    /** Se uma estrutura destes conjuntos, no lugar em que ela de fato nasce, toca esta caixa. */
    static boolean overlaps(GenerationContext context, BoundingBox box, List<ResourceKey<StructureSet>> avoided) {
        HolderGetter<StructureSet> sets = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        for (ResourceKey<StructureSet> key : avoided) {
            StructureSet set = sets.get(key).map(Holder::value).orElse(null);
            if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement placement)) continue;
            int spacing = placement.spacing();
            int fromX = (box.minX() >> 4) - REACH, toX = (box.maxX() >> 4) + REACH, fromZ = (box.minZ() >> 4) - REACH, toZ = (box.maxZ() >> 4) + REACH;
            for (int gridX = Math.floorDiv(fromX, spacing); gridX <= Math.floorDiv(toX, spacing); gridX++) {
                for (int gridZ = Math.floorDiv(fromZ, spacing); gridZ <= Math.floorDiv(toZ, spacing); gridZ++) {
                    ChunkPos start = placement.getPotentialStructureChunk(context.seed(), gridX * spacing, gridZ * spacing);
                    if (start.x() < fromX || start.x() > toX || start.z() < fromZ || start.z() > toZ) continue;
                    for (StructureSet.StructureSelectionEntry entry : set.structures()) {
                        Structure structure = entry.structure().value();
                        GenerationContext there = new GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(), context.climateSampler(),
                                context.randomState(), context.structureTemplateManager(), context.seed(), start, context.heightAccessor(), structure.biomes()::contains);
                        StructurePiecesBuilder found = structure.findValidGenerationPoint(there).map(GenerationStub::getPiecesBuilder).orElse(null);
                        if (found != null && !found.isEmpty() && found.build().calculateBoundingBox().intersects(box)) return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }
}
