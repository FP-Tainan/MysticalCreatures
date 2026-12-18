package net.mysticalcreatures;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.mysticalcreatures.entity.Creature;

/** Um tipo de criatura: tamanho, força, temperamento, onde nasce e quais texturas usa. A lista sai de {@link GeneratedKinds}. */
public final class Kind {
    /** HOSTILE ataca jogador à vista; NEUTRAL só revida; PASSIVE nunca ataca. */
    public enum Temper { HOSTILE, NEUTRAL, PASSIVE }

    /** GROUND anda, FLY voa, SWIM vive na água. */
    public enum Move { GROUND, FLY, SWIM }

    public static final List<ResourceKey<Biome>> FORESTS = List.of(Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.FLOWER_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.CHERRY_GROVE);
    public static final List<ResourceKey<Biome>> DARK = List.of(Biomes.DARK_FOREST, Biomes.PALE_GARDEN);
    public static final List<ResourceKey<Biome>> PLAINS = List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU);
    public static final List<ResourceKey<Biome>> SNOWY = List.of(Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA, Biomes.ICE_SPIKES, Biomes.SNOWY_SLOPES, Biomes.GROVE, Biomes.FROZEN_PEAKS);
    public static final List<ResourceKey<Biome>> TAIGAS = List.of(Biomes.TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA);
    public static final List<ResourceKey<Biome>> DESERTS = List.of(Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS);
    public static final List<ResourceKey<Biome>> SWAMPS = List.of(Biomes.SWAMP, Biomes.MANGROVE_SWAMP);
    public static final List<ResourceKey<Biome>> JUNGLES = List.of(Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.SPARSE_JUNGLE);
    public static final List<ResourceKey<Biome>> MOUNTAINS = List.of(Biomes.WINDSWEPT_HILLS, Biomes.STONY_PEAKS, Biomes.JAGGED_PEAKS, Biomes.WINDSWEPT_FOREST, Biomes.WINDSWEPT_GRAVELLY_HILLS);
    public static final List<ResourceKey<Biome>> SHORES = List.of(Biomes.BEACH, Biomes.STONY_SHORE);
    public static final List<ResourceKey<Biome>> OCEANS = List.of(Biomes.OCEAN, Biomes.DEEP_OCEAN, Biomes.LUKEWARM_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN, Biomes.COLD_OCEAN, Biomes.DEEP_COLD_OCEAN, Biomes.WARM_OCEAN);
    public static final List<ResourceKey<Biome>> NETHER = List.of(Biomes.NETHER_WASTES, Biomes.CRIMSON_FOREST, Biomes.WARPED_FOREST, Biomes.SOUL_SAND_VALLEY, Biomes.BASALT_DELTAS);
    public static final List<ResourceKey<Biome>> CRIMSON = List.of(Biomes.CRIMSON_FOREST);
    public static final List<ResourceKey<Biome>> WARPED = List.of(Biomes.WARPED_FOREST);
    public static final List<ResourceKey<Biome>> SOUL = List.of(Biomes.SOUL_SAND_VALLEY);
    public static final List<ResourceKey<Biome>> BASALT = List.of(Biomes.BASALT_DELTAS);
    public static final List<ResourceKey<Biome>> END = List.of(Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS, Biomes.SMALL_END_ISLANDS, Biomes.END_BARRENS);
    public static final List<ResourceKey<Biome>> WOODS = join(FORESTS, DARK, TAIGAS);
    public static final List<ResourceKey<Biome>> COLD = join(SNOWY, TAIGAS);
    public static final List<ResourceKey<Biome>> WILDS = join(FORESTS, PLAINS, TAIGAS, MOUNTAINS);
    public static final List<ResourceKey<Biome>> OVERWORLD = join(FORESTS, DARK, PLAINS, SNOWY, TAIGAS, DESERTS, SWAMPS, JUNGLES, MOUNTAINS);

    @SafeVarargs
    private static List<ResourceKey<Biome>> join(List<ResourceKey<Biome>>... lists) {
        List<ResourceKey<Biome>> all = new ArrayList<>();
        for (List<ResourceKey<Biome>> list : lists) all.addAll(list);
        return List.copyOf(all);
    }

    /** Não nasce sozinha (chefes, invocados): só por ovo ou comando. */
    public static final List<ResourceKey<Biome>> NONE = List.of();

    private static final Map<String, Kind> BY_ID = new LinkedHashMap<>();
    private static final Map<EntityType<?>, Kind> BY_TYPE = new HashMap<>();

    public final String id;
    public final float width, height;
    public final double health, damage, speed;
    public final Temper temper;
    public final List<ResourceKey<Biome>> biomes = new ArrayList<>();
    public final int weight, minGroup, maxGroup;
    public final List<String> variants;
    public boolean fireImmune, burnsInSun;
    public Move move = Move.GROUND;
    /** Variantes que têm uma segunda textura {@code <variante>_glow.png}, que brilha no escuro. */
    public List<String> glowing = List.of();
    private EntityType<Creature> type;

    Kind(String id, double width, double height, double health, double damage, double speed, Temper temper,
         List<ResourceKey<Biome>> biomes, int weight, int minGroup, int maxGroup, String... variants) {
        this.id = id;
        this.width = (float) width;
        this.height = (float) height;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.temper = temper;
        this.biomes.addAll(biomes);
        this.weight = weight;
        this.minGroup = minGroup;
        this.maxGroup = maxGroup;
        this.variants = List.of(variants);
        BY_ID.put(id, this);
    }

    /** Imune a fogo e lava. */
    Kind fireImmune() {
        this.fireImmune = true;
        return this;
    }

    /** Pega fogo sob o sol, como zumbi. */
    Kind burnsInSun() {
        this.burnsInSun = true;
        return this;
    }

    Kind glows(String... variants) {
        this.glowing = List.of(variants);
        return this;
    }

    Kind flies() {
        this.move = Move.FLY;
        return this;
    }

    Kind swims() {
        this.move = Move.SWIM;
        return this;
    }

    /** Hostis entram na cota de monstros (somem no pacífico); o resto, na de criaturas. */
    public MobCategory category() {
        return this.temper == Temper.HOSTILE ? MobCategory.MONSTER : MobCategory.CREATURE;
    }

    void bind(EntityType<Creature> type) {
        this.type = type;
        BY_TYPE.put(type, this);
    }

    public EntityType<Creature> type() {
        return this.type;
    }

    public static Kind of(EntityType<?> type) {
        return BY_TYPE.get(type);
    }

    public static Kind byId(String id) {
        Kind kind = BY_ID.get(id);
        if (kind == null) throw new IllegalArgumentException("criatura desconhecida: " + id);
        return kind;
    }

    public static Collection<Kind> all() {
        return BY_ID.values();
    }
}
