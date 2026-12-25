package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.sea.Mermorph;

/** Onde moram as outras criaturas: a caverna do ciclope, a toca da hidra, a vila das pixies, a ilha das sereias, o templo da górgona, o cemitério, o mausoléu do pavor, os formigueiros dos myrmex, as moradas do fundo do mar e a vila dos ribbits. */
public final class BeastLair extends Structure {
    public enum Home implements StringRepresentable {
        /** O raio de cada uma, quanto o chão pode variar debaixo dela e quanto ela desce por baixo dele. */
        CYCLOPS_CAVE(16, 6, 4), HYDRA_CAVE(10, 4, 4), PIXIE_VILLAGE(28, 10, 4), SIREN_ISLAND(20, 64, 4), GORGON_TEMPLE(12, 5, 14), GRAVEYARD(9, 3, 4), MAUSOLEUM(15, 6, 4), MYRMEX_NEST_DESERT(22, 10, 26), MYRMEX_NEST_JUNGLE(22, 12, 26),
        /** As do Saint's Dragons. */
        IGNIVORUS_ROOST(18, 7, 4), VARASUCHUS_ROOST(14, 5, 5), IVY_HOUSE(9, 3, 4),
        /** As do fundo do mar. */
        MERMORPH_REEF(19, 7, 4), DRAGON_GROTTO(12, 7, 4),
        /** A dos ribbits, sobre estacas, em terra e água. */
        SWAMP_VILLAGE(24, 9, 4);

        public static final Codec<Home> CODEC = StringRepresentable.fromEnum(Home::values);
        final int radius, slope, deep;

        Home(int radius, int slope, int deep) {
            this.radius = radius;
            this.slope = slope;
            this.deep = deep;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<BeastLair> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i), Home.CODEC.fieldOf("home").forGetter(lair -> lair.home)).apply(i, BeastLair::new));
    public static StructureType<BeastLair> TYPE;
    /** Nenhuma fica a menos disto do centro do mundo, onde o jogador nasce; a vila das pixies, a dos ribbits, a casa da Ivy e as do fundo do mar não fazem mal a ninguém. */
    private static final int CALM = 400;
    /** Quanta água as do fundo do mar querem por cima. */
    private static final int DEPTH = 11;
    private final Home home;

    public BeastLair(StructureSettings settings, Home home) {
        super(settings);
        this.home = home;
    }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, MysticalCreatures.id("beast_lair"), () -> CODEC);
        BeastHome.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("beast_home"), (StructurePieceType.ContextlessType) BeastHome::new);
        Mausoleum.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("mausoleum"), (StructurePieceType.ContextlessType) Mausoleum::new);
        SaintHome.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("saint_home"), (StructurePieceType.ContextlessType) SaintHome::new);
        SeaHome.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("sea_home"), (StructurePieceType.ContextlessType) SeaHome::new);
        SwampVillage.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("swamp_village"), (StructurePieceType.ContextlessType) SwampVillage::new);
        MyrmexNest.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, MysticalCreatures.id("myrmex_nest"), (StructurePieceType.ContextlessType) MyrmexNest::new);
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX() + 8, z = context.chunkPos().getMinBlockZ() + 8;
        boolean sunken = this.home == Home.MERMORPH_REEF || this.home == Home.DRAGON_GROTTO;
        if (!sunken && this.home != Home.PIXIE_VILLAGE && this.home != Home.IVY_HOUSE && this.home != Home.SWAMP_VILLAGE && (long) x * x + (long) z * z < (long) CALM * CALM) return Optional.empty();
        boolean sea = sunken || this.home == Home.SIREN_ISLAND;
        int surface = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG), step = this.home.radius - 4;
        // no mar o desnível é o do fundo, e não o da água até ele
        int low = sunken ? height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG) : surface, high = low;
        for (int dx = -step; dx <= step; dx += step) {
            for (int dz = -step; dz <= step; dz += step) {
                int ground = height(context, x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG), top = height(context, x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG);
                // a ilha quer mar em volta; a toca da hidra e o lamaçal do Varasuchus aceitam a água rasa do pântano; as outras, chão seco
                if (this.home != Home.SWAMP_VILLAGE && (this.home == Home.HYDRA_CAVE || this.home == Home.VARASUCHUS_ROOST ? top > ground + 3 : sea != top > ground)) return Optional.empty();
                low = Math.min(low, ground);
                high = Math.max(high, ground);
            }
        }
        if (high - low > this.home.slope || sea && surface - low < 6) return Optional.empty();
        RandomSource random = context.random();
        if (sunken) {
            if (surface - high < DEPTH) return Optional.empty();
            BlockPos bottom = new BlockPos(x, (low + high) / 2, z);
            int lowest = low;
            Mermorph.Water water = Mermorph.waterAt(context.noiseBiomeResolver().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(bottom.getY()), QuartPos.fromBlock(z)));
            return Optional.of(new GenerationStub(bottom, builder -> builder.addPiece(new SeaHome(this.home, bottom, lowest, random.nextLong(), water))));
        }
        int floor = low;
        if (this.home == Home.SWAMP_VILLAGE) {
            // o assoalho fica rente à água ou ao ponto mais alto do chão
            BlockPos deck = new BlockPos(x, Math.max(surface, high), z);
            return Optional.of(new GenerationStub(deck, builder -> builder.addPiece(new SwampVillage(deck, floor, random.nextLong()))));
        }
        BlockPos at = new BlockPos(x, sea ? surface - 1 : surface, z);
        if (this.home == Home.MYRMEX_NEST_DESERT || this.home == Home.MYRMEX_NEST_JUNGLE) {
            if (surface - this.home.deep - 4 < context.heightAccessor().getMinY()) return Optional.empty();
            MyrmexNest nest = MyrmexNest.under(MyrmexNest.Size.BIG, at, this.home == Home.MYRMEX_NEST_JUNGLE, random.nextLong(), (gx, gz) -> height(context, gx, gz, Heightmap.Types.WORLD_SURFACE_WG));
            return Optional.of(new GenerationStub(at, builder -> builder.addPiece(nest)));
        }
        if (this.home == Home.IGNIVORUS_ROOST || this.home == Home.VARASUCHUS_ROOST || this.home == Home.IVY_HOUSE) return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new SaintHome(this.home, at, floor, random.nextLong()))));
        return Optional.of(new GenerationStub(at, builder -> builder.addPiece(this.home == Home.MAUSOLEUM ? new Mausoleum(at, floor, random.nextLong()) : new BeastHome(this.home, at, floor, random.nextLong()))));
    }

    private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getFirstFreeHeight(x, z, type, context.heightAccessor(), context.randomState());
    }
}
