package net.mysticalcreatures.world;

import java.util.List;
import java.util.Optional;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.mysticalcreatures.MysticalCreatures;

/**
 * Os acampamentos: um jigsaw comum (os mesmos campos do {@code minecraft:jigsaw} que os originais usam) com a
 * checagem de terreno opcional que o The Orcs fazia por mixin: o centro numa faixa de altura e o chão em volta quase
 * plano e sem água, olhado em 9 colunas a cada distância de {@code sample_distances} blocos do meio do chunk. A outra
 * checagem ({@code footprint}) é a do Goblins Tyranny: o chão sob a caixa inteira das peças, com margem.
 */
public final class CampStructure extends Structure {
    public static final MapCodec<CampStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(c -> c.startPool),
            Codec.intRange(0, 20).fieldOf("size").forGetter(c -> c.maxDepth),
            HeightProvider.CODEC.fieldOf("start_height").forGetter(c -> c.startHeight),
            Heightmap.Types.CODEC.optionalFieldOf("project_start_to_heightmap").forGetter(c -> c.projectStartToHeightmap),
            Codec.intRange(1, 116).fieldOf("max_distance_from_center").forGetter(c -> c.maxDistance),
            Terrain.CODEC.optionalFieldOf("terrain").forGetter(c -> c.terrain),
            Footprint.CODEC.optionalFieldOf("footprint").forGetter(c -> c.footprint),
            LiquidSettings.CODEC.optionalFieldOf("liquid_settings", JigsawStructure.DEFAULT_LIQUID_SETTINGS).forGetter(c -> c.liquidSettings)
    ).apply(i, CampStructure::new));

    public static StructureType<CampStructure> TYPE;

    private final Holder<StructureTemplatePool> startPool;
    private final int maxDepth;
    private final HeightProvider startHeight;
    private final Optional<Heightmap.Types> projectStartToHeightmap;
    private final int maxDistance;
    private final Optional<Terrain> terrain;
    private final Optional<Footprint> footprint;
    private final LiquidSettings liquidSettings;

    public CampStructure(Structure.StructureSettings settings, Holder<StructureTemplatePool> startPool, int maxDepth, HeightProvider startHeight,
                         Optional<Heightmap.Types> projectStartToHeightmap, int maxDistance, Optional<Terrain> terrain) {
        this(settings, startPool, maxDepth, startHeight, projectStartToHeightmap, maxDistance, terrain, Optional.empty(), JigsawStructure.DEFAULT_LIQUID_SETTINGS);
    }

    public CampStructure(Structure.StructureSettings settings, Holder<StructureTemplatePool> startPool, int maxDepth, HeightProvider startHeight,
                         Optional<Heightmap.Types> projectStartToHeightmap, int maxDistance, Optional<Terrain> terrain, Optional<Footprint> footprint,
                         LiquidSettings liquidSettings) {
        super(settings);
        this.startPool = startPool;
        this.maxDepth = maxDepth;
        this.startHeight = startHeight;
        this.projectStartToHeightmap = projectStartToHeightmap;
        this.maxDistance = maxDistance;
        this.terrain = terrain;
        this.footprint = footprint;
        this.liquidSettings = liquidSettings;
    }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, MysticalCreatures.id("camp"), () -> CODEC);
    }

    /**
     * A checagem de terreno: o centro com altura entre {@code min_y} e {@code max_y}; em cada coluna olhada, o topo do
     * chão (sem contar água) a no máximo {@code max_step} blocos dessa altura e, com {@code avoid_water}, sem água por cima.
     */
    public record Terrain(int minY, int maxY, int maxStep, boolean avoidWater, List<Integer> sampleDistances) {
        public static final Codec<Terrain> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("min_y").forGetter(Terrain::minY),
                Codec.INT.fieldOf("max_y").forGetter(Terrain::maxY),
                Codec.intRange(0, 64).fieldOf("max_step").forGetter(Terrain::maxStep),
                Codec.BOOL.optionalFieldOf("avoid_water", true).forGetter(Terrain::avoidWater),
                Codec.intRange(1, 64).listOf().optionalFieldOf("sample_distances", List.of(16, 32)).forGetter(Terrain::sampleDistances)
        ).apply(i, Terrain::new));

        /** Os deslocamentos (em passos de x e z) das 9 colunas de cada distância: o meio, os 4 lados e as 4 diagonais. */
        private static final int[][] STEPS = {{0, 0}, {0, -1}, {0, 1}, {1, 0}, {-1, 0}, {1, -1}, {-1, -1}, {1, 1}, {-1, 1}};

        boolean accepts(Structure.GenerationContext context, BlockPos start) {
            if (start.getY() < this.minY || start.getY() > this.maxY) return false;
            BlockPos middle = context.chunkPos().getMiddleBlockPosition(0);
            for (int distance : this.sampleDistances) {
                for (int[] step : STEPS) {
                    int x = middle.getX() + step[0] * distance, z = middle.getZ() + step[1] * distance;
                    // o chão (o primeiro bloco sólido de cima para baixo) e a superfície (que conta a água)
                    int ground = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
                    int surface = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                    if (this.avoidWater && surface > ground) return false;
                    if (Math.abs(ground - start.getY()) > this.maxStep) return false;
                }
            }
            return true;
        }
    }

    /**
     * A checagem do Goblins Tyranny ({@code GoblinsCampStructure.hasSuitableTerrain}): de {@code step} em {@code step}
     * blocos sob a caixa das peças, com {@code margin} de folga, o chão fica entre {@code below} abaixo e {@code above}
     * acima da altura do acampamento, sem água por cima, e o mais alto e o mais baixo não se afastam mais que
     * {@code max_spread}.
     */
    public record Footprint(int margin, int step, int below, int above, int maxSpread, boolean avoidWater) {
        public static final Codec<Footprint> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 32).optionalFieldOf("margin", 4).forGetter(Footprint::margin),
                Codec.intRange(1, 32).optionalFieldOf("step", 4).forGetter(Footprint::step),
                Codec.intRange(0, 64).fieldOf("below").forGetter(Footprint::below),
                Codec.intRange(0, 64).fieldOf("above").forGetter(Footprint::above),
                Codec.intRange(0, 64).fieldOf("max_spread").forGetter(Footprint::maxSpread),
                Codec.BOOL.optionalFieldOf("avoid_water", true).forGetter(Footprint::avoidWater)
        ).apply(i, Footprint::new));

        boolean accepts(Structure.GenerationContext context, BoundingBox box, int groundY) {
            int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
            for (int x = box.minX() - this.margin; x <= box.maxX() + this.margin; x += this.step) {
                for (int z = box.minZ() - this.margin; z <= box.maxZ() + this.margin; z += this.step) {
                    int surface = context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                    int floor = context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
                    if (surface < groundY - this.below || surface > groundY + this.above) return false;
                    if (this.avoidWater && surface != floor) return false;
                    lowest = Math.min(lowest, surface);
                    highest = Math.max(highest, surface);
                    if (highest - lowest > this.maxSpread) return false;
                }
            }
            return true;
        }
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int height = this.startHeight.sample(context.random(), VerticalAnchor.Context.from(context.chunkGenerator(), context.heightAccessor()));
        BlockPos start = new BlockPos(chunk.getMinBlockX(), height, chunk.getMinBlockZ());
        Optional<Structure.GenerationStub> stub = JigsawPlacement.addPieces(context, this.startPool, Optional.empty(), this.maxDepth, start, false,
                this.projectStartToHeightmap, new JigsawStructure.MaxDistance(this.maxDistance), PoolAliasLookup.EMPTY,
                JigsawStructure.DEFAULT_DIMENSION_PADDING, this.liquidSettings);
        if (stub.isEmpty()) return stub;
        if (this.terrain.isPresent() && !this.terrain.get().accepts(context, stub.get().position())) return Optional.empty();
        if (this.footprint.isEmpty()) return stub;
        // as peças saem uma vez só: o esboço devolvido leva as já montadas
        StructurePiecesBuilder pieces = stub.get().getPiecesBuilder();
        if (pieces.isEmpty() || !this.footprint.get().accepts(context, pieces.build().calculateBoundingBox(), stub.get().position().getY())) return Optional.empty();
        return Optional.of(new Structure.GenerationStub(stub.get().position(), Either.right(pieces)));
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }
}
