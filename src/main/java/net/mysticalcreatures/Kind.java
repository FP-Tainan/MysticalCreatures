package net.mysticalcreatures;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * Um tipo de criatura: tamanho, força, temperamento, onde nasce e quais texturas usa. A lista está em {@link Kinds},
 * com os números dos mods originais.
 */
public final class Kind {
    /** HOSTILE ataca jogador à vista; NEUTRAL só revida; PASSIVE nunca ataca. */
    public enum Temper { HOSTILE, NEUTRAL, PASSIVE }

    /** GROUND anda, FLY voa, SWIM vive na água. */
    public enum Move { GROUND, FLY, SWIM }

    /** Onde, no bioma escolhido, a criatura pode nascer sozinha. */
    public enum SpawnRule {
        /** Dentro da lava, com ar em cima. */
        LAVA,
        /** Em cima das copas das árvores, que o jogo não conta como chão. */
        TREETOP,
        /** Regra dos monstros do jogo: só no escuro. */
        DARK,
        /** Em chão firme, sem olhar a luz (o Nether e o End dos mods originais). */
        GROUND,
        /** Em chão firme com céu à vista, com qualquer luz, de dia ou de noite. */
        SURFACE,
        /** Em chão firme e claro, como os animais. */
        OPEN,
        /** Só de noite, em chão firme com luz do céu e sem luz de bloco (as feras do Luminous Beasts). */
        NIGHT,
        /** Em caverna: sem céu à vista e no escuro. */
        CAVE,
        /** Na água, abaixo do nível do mar. */
        WATER,
        /** Em chão firme, com um aldeão a até 64 blocos. */
        VILLAGE,
        /** Em chão firme na sombra, a qualquer hora: sem luz de bloco, luz do céu até 7 e fora de caverna (o Cherry Tree Ent). */
        SHADE,
        /**
         * Em chão firme sem luz de bloco, a qualquer hora (os mortos-vivos do Luminous Overworld); a conta de luz dos
         * monstros do jogo ainda tira o dia claro.
         */
        UNLIT
    }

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
    /** Os mares fundos, onde cabem os maiores. */
    public static final List<ResourceKey<Biome>> DEEPS = List.of(Biomes.DEEP_OCEAN, Biomes.DEEP_COLD_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN);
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

    /** O mundo comum sem os biomas de neve (os ogros do Mo'Creatures). */
    public static final List<ResourceKey<Biome>> TEMPERATE = join(FORESTS, DARK, PLAINS, TAIGAS, DESERTS, SWAMPS, JUNGLES, MOUNTAINS);

    @SafeVarargs
    static List<ResourceKey<Biome>> join(List<ResourceKey<Biome>>... lists) {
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
    /** Biomas por etiqueta, somados a {@link #biomes}; e os que ficam de fora mesmo estando numa delas. */
    public final List<TagKey<Biome>> biomeTags = new ArrayList<>(), excludedTags = new ArrayList<>();
    public final int weight, minGroup, maxGroup;
    public final List<String> variants;
    public boolean fireImmune, burnsInSun;
    public Move move = Move.GROUND;
    /** Variantes que têm uma segunda textura {@code <variante>_glow.png}, que brilha no escuro. */
    public List<String> glowing = List.of();
    /** Peso de cada variante ao nascer; vazio = todas iguais. */
    public int[] variantWeights = new int[0];
    public double armor, knockbackResistance, followRange = 16.0;
    /** Empurrão extra do golpe (o atributo do jogo), como nos lagartos do tral. */
    public double attackKnockback;
    /** XP ao morrer; negativo = o padrão do jogo (5 para hostis; 1 a 3 para os outros, como os animais). */
    public int xp = -1;
    public SpawnRule spawnRule;
    /** Faixa de altura para nascer sozinha. */
    public int minY = Integer.MIN_VALUE, maxY = Integer.MAX_VALUE;
    /** Temperatura do bioma precisa passar desta para nascer (NaN = qualquer uma). */
    public float minTemperature = Float.NaN;
    /** Fase da lua exigida para nascer (0 = cheia; -1 = qualquer). */
    public int moonPhase = -1;
    /** Chance de cada tentativa de spawn vingar, depois do bioma. */
    public float chance = 1.0F;
    /** Teto: com tantas desta criatura a até {@link #CAP_RADIUS} blocos, outra não nasce sozinha (0 = sem teto). */
    public int cap;
    public static final int CAP_RADIUS = 128;
    /** Cada variante tem a sua tabela de saque, {@code entities/<variante>}. */
    public boolean lootByVariant;
    /** Grupo de spawn quando não é o do temperamento (o goblin das cavernas é ambiente, como o morcego). */
    public MobCategory group;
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
        this.spawnRule = temper == Temper.HOSTILE ? SpawnRule.DARK : SpawnRule.OPEN;
        BY_ID.put(id, this);
    }

    Kind armor(double armor) {
        this.armor = armor;
        return this;
    }

    /** Resistência a empurrão, de 0 a 1. */
    Kind knockback(double resistance) {
        this.knockbackResistance = resistance;
        return this;
    }

    Kind punch(double knockback) {
        this.attackKnockback = knockback;
        return this;
    }

    Kind follow(double range) {
        this.followRange = range;
        return this;
    }

    Kind xp(int xp) {
        this.xp = xp;
        return this;
    }

    Kind rule(SpawnRule rule) {
        this.spawnRule = rule;
        return this;
    }

    @SafeVarargs
    final Kind tags(TagKey<Biome>... tags) {
        this.biomeTags.addAll(List.of(tags));
        return this;
    }

    @SafeVarargs
    final Kind except(TagKey<Biome>... tags) {
        this.excludedTags.addAll(List.of(tags));
        return this;
    }

    Kind minY(int y) {
        this.minY = y;
        return this;
    }

    Kind maxY(int y) {
        this.maxY = y;
        return this;
    }

    Kind moon(int phase) {
        this.moonPhase = phase;
        return this;
    }

    Kind chance(float chance) {
        this.chance = chance;
        return this;
    }

    Kind cap(int cap) {
        this.cap = cap;
        return this;
    }

    Kind lootByVariant() {
        this.lootByVariant = true;
        return this;
    }

    Kind group(MobCategory group) {
        this.group = group;
        return this;
    }

    Kind minTemperature(float temperature) {
        this.minTemperature = temperature;
        return this;
    }

    Kind weights(int... weights) {
        if (weights.length != this.variants.size()) throw new IllegalArgumentException(this.id + ": um peso por variante");
        this.variantWeights = weights;
        return this;
    }

    // ---------------------------------------------------------------- comportamento do original

    /**
     * Quem decide o que a criatura faz: a IA genérica, o molde do MCreator, a máquina de estados dos orcs, o golpe com
     * tempo do Legendary Creatures (que o cão soma à investida e à mordida de raiz), a fuga dos fogos-fátuos e as feras do
     * Luminous Beasts (golpe em área com atraso e fases por vida).
     */
    public enum Brain { GENERIC, MCREATOR, ORC, LEGENDARY, HOUND, WISP, LUMINOUS, PET, GOBLIN, MOUNT, LIZARD, ELF, UNDEAD, DWARF, SKELETON_DWARF, GOLEM_MOLE, MOC, FANGS, PRIMITIVE, MOWZIE }

    /** As espécies do Mo'Creatures; cada uma tem a sua classe ({@link net.mysticalcreatures.entity.moc.MocCreature#factory}). */
    public enum Moc { NONE, GREEN_OGRE, CAVE_OGRE, FIRE_OGRE, WRAITH, FLAME_WRAITH, HELL_RAT, MINI_GOLEM, BIG_GOLEM, SILVER_SKELETON, ENT, WEREWOLF, WYVERN, MANTICORE, SCORPION }

    public Moc moc = Moc.NONE;

    /** As espécies do Primitive Mobs (fatias 17 e 18). */
    public enum Prim { NONE, TROLLAGER, GOBLIN, HARPY, BRAIN_SLIME, TREASURE_SLIME, FLAME_SPEWER, HAUNTED_TOOL, TOME, LILY_LURKER, MIMIC, JUGGERNAUT, VOID_EYE, MOTHER_SPIDER, BABY_SPIDER,
        ROCKET_CREEPER, FESTIVE_CREEPER, SUPPORT_CREEPER, SKELETON_WARRIOR, LOST_MINER, MERCHANT, SHEEPMAN, FILCH_LIZARD, GROVE_SPRITE }

    public Prim prim = Prim.NONE;

    /** As espécies do Mowzie's Mobs (fatias 19 e 20); cada uma tem a sua classe ({@link net.mysticalcreatures.entity.mowz.MowzieCreature#factory}). */
    public enum Mowz { NONE, NAUT, FROSTMAW, UMVUTHANA, CRANE, RAPTOR, UMVUTHI, FOLIAATH, GROTTOL, LANTERN, NAGA, BLUFF, ELOKOSA, SCULPTOR }

    public Mowz mowz = Mowz.NONE;

    /** As espécies do Ice and Fire (fatias 21 a 23); cada uma tem a sua classe ({@link net.mysticalcreatures.entity.ice.IceCreature#factory}). */
    public enum Ice {
        NONE, HIPPOGRYPH, AMPHITHERE, HIPPOCAMPUS, FIRE_DRAGON, ICE_DRAGON, LIGHTNING_DRAGON,
        TROLL, GHOST, PIXIE, COCKATRICE, GORGON, SIREN, STYMPHALIAN_BIRD, CYCLOPS, DEATH_WORM, SEA_SERPENT, HYDRA,
        DREAD_THRALL, DREAD_GHOUL, DREAD_BEAST, DREAD_SCUTTLER, DREAD_KNIGHT, DREAD_LICH, DREAD_QUEEN,
        MYRMEX_WORKER, MYRMEX_SOLDIER, MYRMEX_SENTINEL, MYRMEX_ROYAL, MYRMEX_QUEEN, MYRMEX_SWARMER,
        // o Saint's Dragons (fatia 24)
        ATROXIIA, CINDERVANE, IGNIVORUS, NULLJAW, RAEVYX, STEGONAUT, VARASUCHUS, VOLITANS, IVY, MOOP, MOSSBACK,
        // o mar: o Thalassophobia e o Sea Dwellers (fatia 25)
        COLOSSOTEUS, GRAN_MAJA, ALPHA_REAVERFISH, REAVERFISH, BATHOTRAP, CNIDARIA, MAKA_MAKA,
        MEGASTAR, OCTUS, RIFFHEAD, SEA_PHANTOM, SEA_SLUDGE, VERTEBRAT, ZAPFIN, OCEAN_DRAGON, MERMORPH,
        // o Alex's Mobs (fatias 26 a 28)
        BONE_SERPENT, FARSEER, LAVIATHAN, VOID_WORM, WARPED_MOSCO, CRIMSON_MOSQUITO, SOUL_VULTURE, STRADDLER, STRADPOLE,
        ENDERIOPHAGE, ENDERGRADE, COSMAW, MIMICUBE, WARPED_TOAD, SPECTRE, MURMUR, UNDERMINER, SKREECHER, MUNGUS, COSMIC_COD,
        BUNFUNGUS, CENTIPEDE, DROPBEAR, FLUTTER, FROSTSTALKER, GUSTER, ROCKY_ROLLER, SEA_BEAR, SKELEWAG, SUNBIRD, TUSKLIN,
        // o Creatures and Beasts e os pequenos: Ribbits, Snuffles, Familiar Fauna e Bee Queen (fatia 29)
        END_WHALE, CACTEM, CINDERSHELL, LILYTAD, MINIPAD, SPORELING, GLACIER_YETI, RIBBIT, SNUFFLE, MEADOW_PIXIE, BEE_GUARD, TAMED_BEE,
        // as fênix do Exotic Birds, as aranhas do Spider Overhaul e a do Realistic Spider (fatia 30)
        FIRE_PHOENIX, CLOUD_PHOENIX, DESERT_PHOENIX, ENDER_PHOENIX, NETHER_PHOENIX, SKELETON_PHOENIX, SNOWY_PHOENIX, TWILIGHT_PHOENIX, WATER_PHOENIX,
        CAVERN_SPIDER, DESERT_SPIDER, ICE_SPIDER, JUNGLE_SPIDER, MUSHROOM_SPIDER, SPIDER_CRAB, SCULK_SPIDER, TAIGA_SPIDER, BIRCH_SPIDER, SAVANNA_SPIDER, SWAMP_SPIDER,
        REALISTIC_SPIDER,
        // o Enderman Overhaul (fatias 31 e 32)
        BADLANDS_ENDERMAN, CAVE_ENDERMAN, CORAL_ENDERMAN, CRIMSON_FOREST_ENDERMAN, DARK_OAK_ENDERMAN, DESERT_ENDERMAN, END_ENDERMAN, END_ISLANDS_ENDERMAN, FLOWER_FIELDS_ENDERMAN,
        ICE_SPIKES_ENDERMAN, MUSHROOM_FIELDS_ENDERMAN, NETHER_WASTES_ENDERMAN, SAVANNA_ENDERMAN, SNOWY_ENDERMAN, SOULSAND_VALLEY_ENDERMAN, SWAMP_ENDERMAN, WARPED_FOREST_ENDERMAN,
        WINDSWEPT_HILLS_ENDERMAN, PET_ENDERMAN, HAMMERHEAD_PET_ENDERMAN, AXOLOTL_PET_ENDERMAN, SCARAB, SPIRIT;

        /** As criaturas do mar da fatia 25. */
        public boolean isSea() {
            return this.ordinal() >= COLOSSOTEUS.ordinal() && this.ordinal() <= MERMORPH.ordinal();
        }

        /** As criaturas do Alex's Mobs. */
        public boolean isAlex() {
            return this.ordinal() >= BONE_SERPENT.ordinal() && this.ordinal() <= TUSKLIN.ordinal();
        }

        /** As criaturas do Creatures and Beasts e dos mods pequenos. */
        public boolean isSmall() {
            return this.ordinal() >= END_WHALE.ordinal() && this.ordinal() <= TAMED_BEE.ordinal();
        }

        /** As fênix e as aranhas da fatia 30. */
        public boolean isBrood() {
            return this.ordinal() >= FIRE_PHOENIX.ordinal() && this.ordinal() <= REALISTIC_SPIDER.ordinal();
        }

        /** Só as nove fênix. */
        public boolean isPhoenix() {
            return this.ordinal() >= FIRE_PHOENIX.ordinal() && this.ordinal() <= WATER_PHOENIX.ordinal();
        }

        /** Os endermen do Enderman Overhaul e o que sai de dentro deles. */
        public boolean isRift() {
            return this.ordinal() >= BADLANDS_ENDERMAN.ordinal() && this.ordinal() <= SPIRIT.ordinal();
        }

        /** As raças de dragão do Saint's Dragons. */
        public boolean isSaint() {
            return this.ordinal() >= ATROXIIA.ordinal() && this.ordinal() <= VOLITANS.ordinal();
        }

        public boolean isDragon() {
            return this == FIRE_DRAGON || this == ICE_DRAGON || this == LIGHTNING_DRAGON;
        }
    }

    public Ice ice = Ice.NONE;

    /** As espécies do Fangs n' Claws; cada uma tem a sua classe ({@link net.mysticalcreatures.entity.fangs.FangCreature#factory}). */
    public enum Fang { NONE, HOBGOBLIN, CYCLOPS, HELL_HOBGOBLIN, DIRT_GOLEM, ICE_GOLEM, GOBLIN, DART_GOBLIN, IMP, OWLBEAR, SHRIKE, EVIL_BAT, FIRE_GHOST, MIMIC, PLANT, WORM }

    public Fang fang = Fang.NONE;

    /** O ofício dos anões do Dwarfs Tyranny; o mesmo vale para os vivos e para os esqueletos. */
    public enum Dwarf { NONE, KING, GUARD, BLACKSMITH, VILLAGER, INNKEEPER, JEWELER }

    public Dwarf dwarf = Dwarf.NONE;

    /**
     * Os mortos-vivos do Luminous Overworld: no original são o zumbi e o esqueleto do jogo com outra cara, e herdam deles
     * o arco, a queima ao sol, os reforços, a conversão e o resto.
     */
    public enum Undead { NONE, ZOMBIE, SKELETON }

    public Undead undead = Undead.NONE;
    /**
     * O tiro do molde do MCreator, que passa na frente do arco do jogo: uma flecha simples e muda a cada 2,5 s, até 10
     * blocos, andando a 1,25×.
     */
    public boolean volley;
    /** O golpe de alcance curto do molde do MCreator na frente de tudo, com a velocidade dele; 0 = sem. */
    public double closeMelee;
    /** As metas que o molde do MCreator soma: revide, passeio a 0,8×, olhar em volta e caça ao jogador sem precisar vê-lo. */
    public boolean template;
    /** Boia na água (os zumbis da floresta escura e do pântano), e por isso quase nunca vira afogado. */
    public boolean floats;
    /** O que nasce na cabeça (o capacete de ferro dos mineiros). */
    public net.minecraft.world.item.@Nullable Item helmet;

    /** Os homens-lagarto do tral: o comum, o guerreiro, o engenheiro (tiro e coronhada), o bruto (quatro golpes) e a mulher-lagarto (cura e choca). */
    public enum Lizard { NONE, LIZARD, WARRIOR, ENGINEER, BRUTE, WOMAN }

    /**
     * Os goblins do Goblins Tyranny, pela classe do original. {@code fights} diz quem atende ao alerta de combate.
     */
    public enum Goblin {
        NONE(false), HUNTER(true), HUNTSMAN(true), GOBS(true), CAVE(false), KNIGHT(true), CHAMPION(true), LEADER(true), SHAMAN(true),
        BLACKSMITH(false), ENGINEER(true), ENGINEERESS(true), WANDERER(false), GROBOT(false), GLITTERON(false), CHUBBY(false),
        /** Os da taverna e da caravana (fatia 12): o drone curandeiro, o bardo, o taverneiro, o mercador e os gobs bêbados. */
        DROBLIN(false), BARD(false), BARTENDER(false), MERCHANT(false), DRUNK(true);

        public final boolean fights;

        Goblin(boolean fights) {
            this.fights = fights;
        }
    }

    public Goblin goblin = Goblin.NONE;
    public Lizard lizard = Lizard.NONE;

    /** Bichos de estimação: o que cada um faz além de seguir o dono e sentar. */
    public enum Pet { NONE, CREEPLING, GHOST, SMALL_GHOST, KODAMA, WARRIOR_GNOME, ARCHER_GNOME, HEALING_GNOME }

    public Pet pet = Pet.NONE;
    /** Nasce também na geração do mundo, a qualquer hora (o kodama povoa as florestas assim). */
    public boolean atGeneration;
    /** Tom da voz em relação ao do jogo (os gnomos falam com a voz do aldeão uma oitava acima). */
    public float voicePitch = 1.0F;
    /** Só brilha domada (o creepling). */
    public boolean glowsTame;
    /** Opacidade do corpo (os fantasmas são translúcidos); 1 = opaco. */
    public float alpha = 1.0F;
    /** Item que aparece na mão quando ela está vazia (o arco do gnomo arqueiro, que no original é só desenho). */
    public net.minecraft.world.item.@Nullable Item shownItem;

    /**
     * Golpe com tempo do Legendary Creatures: duração da animação, tick em que o dano sai, recarga depois dela, velocidade
     * da perseguição e o alcance (o dobro da largura do original; o alcance ao quadrado soma a largura do alvo).
     */
    public record Strike(int duration, int hitTick, int cooldown, double speed, double reach) {}

    /** O que o orc faz à distância. */
    public enum Ranged { NONE, BOW, POTION }

    /**
     * Números da máquina de estados de um orc: raio em que ele nota o jogador, raio e espera do passeio, alcance do golpe
     * (ou do tiro leve, no batedor) e o extra que o golpe ainda acerta, duração do rugido e o ataque à distância.
     */
    public record Orc(float aggroRadius, float wanderDistance, int wanderWait, float meleeRange, float extraRange, int roarTicks, Ranged ranged) {}

    public Brain brain = Brain.GENERIC;
    public @Nullable Orc orc;
    /** Passeia quando não tem o que fazer (o lacaio dos lordes não passeia). */
    public boolean strolls = true;
    /** Alcance fixo do golpe, em blocos, medido entre os pés (o molde do MCreator); 0 = o do jogo, pela caixa. */
    public double meleeReach;
    /** Sons do jogo que o original usa; o ambiente pode ser calado de propósito. */
    public @Nullable SoundEvent ambientSound, hurtSound, deathSound;
    public boolean silentAmbient;
    /** Tipos de dano que não ferem (além do fogo, que vem de {@link #fireImmune}). */
    public final List<ResourceKey<DamageType>> immuneTo = new ArrayList<>();
    /** Invoca {@link #summonCount} desta criatura ao trocar de alvo, com recarga (os lordes demônios). */
    public @Nullable String summons;
    public int summonCount, summonCooldown;
    /** Some sozinha tantos ticks depois de nascer (o lacaio); 0 = nunca. */
    public int lifetime;
    /** Ao nascer, vira esta outra criatura com esta chance (o lorde que nasce ancestral). */
    public @Nullable String becomes;
    public float becomesChance;
    /** Nasce com Resistência II quase eterna, que um golpe de enxada tira (o halloweed). */
    public boolean hoeBreaksResistance;
    public @Nullable Strike strike;
    /** Ticks da animação de nascimento (sai da terra) de quem nasce de ovo ou por evento; 0 = não tem. */
    public int birthTicks;
    /** Ao morrer, espalha Doom Fire em volta (o devorador de cadáveres). */
    public boolean doomFire;
    /** Variante da bolsa de XP que fica ao morrer (o fogo-fátuo); -1 = não deixa. */
    public int purse = -1;
    /** Passeio do Legendary: velocidade e espera média, em ticks. */
    public double strollSpeed = 0.6;
    public int strollInterval = 40;
    /** Antes de golpear, encara o jogador que está a até tantos blocos (o devorador); 0 = não. */
    public float staresAt;
    /** Partícula que a criatura solta a cada tantos ticks (a areia do mojo do deserto). */
    public @Nullable ParticleOptions trail;
    public int trailEvery;
    /** Fica parado sem alvo (sem passeio nem olhar em volta) e sente o jogador sem precisar vê-lo (o espantalho). */
    public boolean standsStill;
    /** Solta corvos ao sair da terra e ao morrer (o espantalho). */
    public boolean crows;
    /** Quem nasce no lugar ao fim da morte (a fênix renasce filhote). */
    public @Nullable String rebirth;

    Kind brain(Brain brain) {
        this.brain = brain;
        return this;
    }

    Kind moc(Moc moc) {
        this.brain = Brain.MOC;
        this.moc = moc;
        return this;
    }

    Kind prim(Prim prim) {
        this.brain = Brain.PRIMITIVE;
        this.prim = prim;
        return this;
    }

    /** As do Ice and Fire usam o corpo animado das do Mowzie's Mobs. */
    Kind ice(Ice ice) {
        this.brain = Brain.MOWZIE;
        this.ice = ice;
        return this;
    }

    Kind mowz(Mowz mowz) {
        this.brain = Brain.MOWZIE;
        this.mowz = mowz;
        return this;
    }

    Kind fang(Fang fang) {
        this.brain = Brain.FANGS;
        this.fang = fang;
        return this;
    }

    /** O molde do MCreator, com o alcance fixo do golpe em blocos. */
    Kind mcreator(double reach) {
        this.brain = Brain.MCREATOR;
        this.meleeReach = reach;
        return this;
    }

    Kind orc(float aggroRadius, float wanderDistance, int wanderWait, float meleeRange, float extraRange, int roarTicks, Ranged ranged) {
        this.brain = Brain.ORC;
        this.orc = new Orc(aggroRadius, wanderDistance, wanderWait, meleeRange, extraRange, roarTicks, ranged);
        return this;
    }

    Kind stays() {
        this.strolls = false;
        return this;
    }

    /** Sons do jogo; null no ambiente = sem som de ambiente. */
    Kind sounds(@Nullable SoundEvent ambient, SoundEvent hurt, SoundEvent death) {
        this.ambientSound = ambient;
        this.silentAmbient = ambient == null;
        this.hurtSound = hurt;
        this.deathSound = death;
        return this;
    }

    @SafeVarargs
    final Kind immune(ResourceKey<DamageType>... types) {
        this.immuneTo.addAll(List.of(types));
        return this;
    }

    Kind summons(String id, int count, int cooldown) {
        this.summons = id;
        this.summonCount = count;
        this.summonCooldown = cooldown;
        return this;
    }

    Kind lifetime(int ticks) {
        this.lifetime = ticks;
        return this;
    }

    Kind becomes(String id, float chance) {
        this.becomes = id;
        this.becomesChance = chance;
        return this;
    }

    Kind hoeBreaksResistance() {
        this.hoeBreaksResistance = true;
        return this;
    }

    /** Golpe com tempo do Legendary Creatures. */
    Kind strike(int duration, int hitTick, int cooldown, double speed, double reach) {
        if (this.brain == Brain.GENERIC) this.brain = Brain.LEGENDARY;
        this.strike = new Strike(duration, hitTick, cooldown, speed, reach);
        return this;
    }

    Kind birth(int ticks) {
        this.birthTicks = ticks;
        return this;
    }

    Kind doomFire() {
        this.doomFire = true;
        return this;
    }

    Kind purse(int variant) {
        this.purse = variant;
        return this;
    }

    Kind wander(double speed, int interval) {
        this.strollSpeed = speed;
        this.strollInterval = interval;
        return this;
    }

    Kind stares(float range) {
        this.staresAt = range;
        return this;
    }

    Kind trail(ParticleOptions particle, int every) {
        this.trail = particle;
        this.trailEvery = every;
        return this;
    }

    Kind standsStill() {
        this.standsStill = true;
        return this;
    }

    Kind crows() {
        this.crows = true;
        return this;
    }

    Kind rebirth(String id) {
        this.rebirth = id;
        return this;
    }

    // ---------------------------------------------------------------- Luminous Beasts

    /**
     * Ataque em área do Luminous Beasts: o dano sai tantos ticks depois do começo da animação em todo ser vivo a até
     * {@code radius} blocos; o escudo levantado segura, mas perde durabilidade e fica tantos ticks sem uso. O dano é do
     * tipo próprio da fera e as animações de {@code roles} são sorteadas a cada golpe. A fera fica parada {@code lock}
     * ticks depois de cada golpe, e quem está na etiqueta {@code spares} (a família da fera) não leva o golpe.
     */
    public record Area(int delay, double radius, int shieldTicks, String damage, List<String> roles, int lock, @Nullable String spares) {}

    /** Quantos de quem uma fase invoca ({@code id} sem dois-pontos é uma criatura deste mod). */
    public record Summon(String id, int count) {}

    /** Uma fase por vida: começa quando a vida cai a {@code health} e invoca o que estiver em {@code summons}. */
    public record Phase(float health, List<Summon> summons) {}

    /**
     * A pancada lenta do headsman, do espantalho e dos executores, uma vez quando a vida cai à metade: dano fixo, o
     * desgaste fixo do escudo e os lacaios que vêm depois dela.
     */
    public record Slam(float damage, int wear, String minion, int count) {}

    /** Quem tem algo além do ataque em área: o combo e o fôlego do yeti, o ouro do ent dourado, as maldições da múmia... */
    public enum Beast { PLAIN, YETI, GILDED, MUMMY, STALKER, GATOR, SHADOW, FURNACE, HEADSMAN, EXECUTIONER, HERMIT, WITCH, PHOENIX, VIPER, MUSHLIN }

    public Beast beast = Beast.PLAIN;
    /** Velocidade da perseguição do golpe (a do MeleeAttackGoal do original). */
    public double chaseSpeed = 1.0;
    /** Segue o alvo que some de vista (o segundo parâmetro do MeleeAttackGoal do original). */
    public boolean chaseMemory = true;
    public @Nullable Area area;
    /** Ticks que a morte segura a animação antes de a fera sumir; 0 = a queda do jogo. */
    public int deathTicks;
    /** Morre de pé: o corpo não tomba enquanto a morte é segurada. */
    public boolean upright;
    /** Variante (textura) que a fera mostra morta, como a fornalha apagada; -1 = a mesma. */
    public int deathSkin = -1;
    /** Som dos passos do jogo (volume 0,15, como no original). */
    public @Nullable SoundEvent stepSound;
    /** Efeito no alvo do golpe e a chance dele (o veneno do crocodilo, a Escuridão do stalker). */
    public @Nullable Holder<MobEffect> hitEffect;
    public int hitEffectTicks;
    public float hitEffectChance;
    /** Fogo no alvo do golpe normal: chance e segundos (os embers). */
    public float hitFireChance;
    public int hitFireSeconds;
    /** Fases por vida: o fôlego do yeti, as trocas da múmia, as invocações do stalker, da fornalha e do feiticeiro. */
    public List<Phase> phases = List.of();
    /** Bola da fase de fôlego do yeti, do tiro da Sombra e do feitiço. */
    public net.mysticalcreatures.entity.BeastBall.@Nullable Type ball;
    /** Maldição da múmia: ticks dos efeitos, segundos de fogo e a cura no golpe. */
    public int curseTicks, curseFire;
    public float curseHeal;
    /** O lacaio que o headsman e o espantalho chamam de tempos em tempos depois da pancada lenta. */
    public @Nullable String minion;
    public @Nullable Slam slam;
    /** Quanto dura a fase escondida do hermit king, do começo até voltar a lutar. */
    public int hideTicks;
    /** Não some longe do jogador (as Sombras e os embers invocados, o lacaio espantalho). */
    public boolean persistent;
    /** Montaria do Mythic Mounts; null nas outras. */
    public @Nullable Mount mount;
    /**
     * No original é um monstro do jogo (as feras do Luminous, os demônios e o Creep & Crop): os golens o caçam. As outras
     * (orcs, goblins, Legendary, fantasmas, gnomos e montarias) não eram, e os golens as deixam em paz.
     */
    public boolean enemy;

    /** Fera do Luminous Beasts: perseguição com esta velocidade e golpe a até tantos blocos, medidos entre os pés. */
    Kind beast(Beast beast, double chaseSpeed, double reach) {
        this.brain = Brain.LUMINOUS;
        this.beast = beast;
        this.chaseSpeed = chaseSpeed;
        this.meleeReach = reach;
        return this;
    }

    /** Larga o alvo que some de vista. */
    Kind forgetful() {
        this.chaseMemory = false;
        return this;
    }

    Kind area(int delay, double radius, int shieldTicks, String damage, String... roles) {
        this.area = new Area(delay, radius, shieldTicks, damage, List.of(roles), 30, null);
        return this;
    }

    /** Trava depois do golpe em área e a etiqueta de quem ele poupa. */
    Kind lock(int ticks, @Nullable String spares) {
        Area a = java.util.Objects.requireNonNull(this.area);
        this.area = new Area(a.delay(), a.radius(), a.shieldTicks(), a.damage(), a.roles(), ticks, spares);
        return this;
    }

    Kind death(int ticks) {
        this.deathTicks = ticks;
        return this;
    }

    /** Morre de pé, sem tombar (o grobô e os glitterons do original). */
    Kind upright() {
        this.upright = true;
        return this;
    }

    /** Ferido e morte do jogo, sem calar o som de ambiente próprio. */
    Kind cries(@Nullable SoundEvent hurt, @Nullable SoundEvent death) {
        this.hurtSound = hurt;
        this.deathSound = death;
        return this;
    }

    Kind deathSkin(int skin) {
        this.deathSkin = skin;
        return this;
    }

    Kind step(SoundEvent sound) {
        this.stepSound = sound;
        return this;
    }

    Kind hitEffect(Holder<MobEffect> effect, int ticks, float chance) {
        this.hitEffect = effect;
        this.hitEffectTicks = ticks;
        this.hitEffectChance = chance;
        return this;
    }

    Kind hitFire(float chance, int seconds) {
        this.hitFireChance = chance;
        this.hitFireSeconds = seconds;
        return this;
    }

    /** Fases sem invocação, pela vida em que começam. */
    Kind phases(float... health) {
        List<Phase> list = new java.util.ArrayList<>(this.phases);
        for (float h : health) list.add(new Phase(h, List.of()));
        this.phases = List.copyOf(list);
        return this;
    }

    /** Uma fase que invoca {@code count} de {@code id}. */
    Kind phase(float health, String id, int count) {
        return this.addPhase(new Phase(health, List.of(new Summon(id, count))));
    }

    /** Uma fase que invoca dois tipos (os zumbis e as aranhas do feiticeiro). */
    Kind phase(float health, String id, int count, String id2, int count2) {
        return this.addPhase(new Phase(health, List.of(new Summon(id, count), new Summon(id2, count2))));
    }

    private Kind addPhase(Phase phase) {
        List<Phase> list = new java.util.ArrayList<>(this.phases);
        list.add(phase);
        this.phases = List.copyOf(list);
        return this;
    }

    Kind ball(net.mysticalcreatures.entity.BeastBall.Type ball) {
        this.ball = ball;
        return this;
    }

    Kind curse(int ticks, int fireSeconds, float heal) {
        this.curseTicks = ticks;
        this.curseFire = fireSeconds;
        this.curseHeal = heal;
        return this;
    }

    Kind minion(String id) {
        this.minion = id;
        return this;
    }

    Kind slam(float damage, int wear, String minion, int count) {
        this.slam = new Slam(damage, wear, minion, count);
        return this;
    }

    Kind hide(int ticks) {
        this.hideTicks = ticks;
        return this;
    }

    Kind persistent() {
        this.persistent = true;
        return this;
    }

    /**
     * Montaria do Mythic Mounts: colunas do baú (10 = os 54 espaços da archelon), chance de domar, o que doma, o que
     * reproduz e o que ela come para curar.
     */
    Kind mount(int columns, float tameChance, java.util.function.Predicate<net.minecraft.world.item.ItemStack> tames,
               java.util.function.Predicate<net.minecraft.world.item.ItemStack> breeds, java.util.function.Predicate<net.minecraft.world.item.ItemStack> eats) {
        this.brain = Brain.MOUNT;
        this.mount = new Mount(columns, tameChance, tames, breeds, eats);
        return this;
    }

    /** Ajustes da montaria depois de {@link #mount}. */
    Kind mountWith(java.util.function.Consumer<Mount> setup) {
        setup.accept(this.mount);
        return this;
    }

    /** O que uma montaria do Mythic Mounts tem de próprio, lido da configuração do original. */
    public static final class Mount {
        /** WALK só anda; FLY alterna chão e voo; SWIM nada (e anda); CLIMB escala paredes montada. */
        public enum Style { WALK, FLY, SWIM, CLIMB }

        public final int columns;
        public final float tameChance;
        public final java.util.function.Predicate<net.minecraft.world.item.ItemStack> tames, breeds, eats;
        public Style style = Style.WALK;
        /** Presas que ela caça enquanto selvagem. */
        public List<EntityType<?>> prey = List.of();
        /** Foge do jogador (o courier bird). */
        public boolean flees;
        /** Defende o dono e ataca com ele; sem isso e sem hostilidade, foge em pânico quando apanha. */
        public boolean battles = true;
        /** Velocidade da configuração do original (0,45; a archelon 0,15), de onde sai o sorteio. */
        public double configSpeed = 0.45;
        /** Vida a mais no sorteio: dois dados de tantas faces (5; a acencia e o pesadelo 6). */
        public int healthDie = 5;
        /** Fator do pulo sorteado (1,25; a acencia e o pesadelo 1,5). */
        public double jumpFactor = 1.25;
        /** Escala do filhote. */
        public float childScale = 0.5F;
        /** Desenhada com a luz no máximo (a firebird e o pesadelo). */
        public boolean bright;
        /** Fator da velocidade em terra das que nadam (a archelon é lenta fora da água). */
        public float landSpeed = 1.0F;
        /** Volume dos sons, em relação ao padrão do original (o grifo e a geckotoa falam baixo). */
        public float volume = 1.0F;
        /** Blocos que ela procura e fica olhando (as tochas da mariposa). */
        public List<net.minecraft.world.level.block.Block> seeks = List.of();

        Mount(int columns, float tameChance, java.util.function.Predicate<net.minecraft.world.item.ItemStack> tames,
              java.util.function.Predicate<net.minecraft.world.item.ItemStack> breeds, java.util.function.Predicate<net.minecraft.world.item.ItemStack> eats) {
            this.columns = columns;
            this.tameChance = tameChance;
            this.tames = tames;
            this.breeds = breeds;
            this.eats = eats;
        }

        /** Espaços do baú: 3 fileiras por coluna, ou 54 na archelon. */
        public int chestSize() {
            return this.columns >= 10 ? 54 : 3 * this.columns;
        }

        /** Velocidade mínima do sorteio do original: a da configuração mais a metade da faixa, vezes 0,25. */
        public double minSpeed() {
            return (this.configSpeed + 0.45) * 0.25;
        }
    }

    /** Sorteia a variante de quem nasce, pelos pesos quando há. */
    public int pickVariant(net.minecraft.util.RandomSource random) {
        if (this.variantWeights.length == 0) return random.nextInt(this.variants.size());
        int total = 0;
        for (int w : this.variantWeights) total += w;
        int roll = random.nextInt(total);
        for (int i = 0; i < this.variantWeights.length; i++) {
            roll -= this.variantWeights[i];
            if (roll < 0) return i;
        }
        return 0;
    }

    /** Nasce sozinha em algum bioma? */
    public boolean spawnsNaturally() {
        return this.weight > 0 && (!this.biomes.isEmpty() || !this.biomeTags.isEmpty());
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

    /** Brilha só depois de domada. */
    Kind translucent(float alpha) {
        this.alpha = alpha;
        return this;
    }

    Kind shows(net.minecraft.world.item.Item item) {
        this.shownItem = item;
        return this;
    }

    Kind glowsTame(String... variants) {
        this.glowsTame = true;
        return this.glows(variants);
    }

    /** Goblin do Goblins Tyranny: as metas, o combate e o resto de {@code goblin}. */
    Kind goblin(Goblin goblin) {
        this.brain = Brain.GOBLIN;
        this.goblin = goblin;
        return this;
    }

    /** O elfo da floresta do Rich's Races: classe própria (arqueiro, comerciante, bando que marcha). */
    Kind elf() {
        this.brain = Brain.ELF;
        return this;
    }

    /** Homem-lagarto do tral: as metas, os golpes e o resto de {@code lizard}. */
    Kind lizard(Lizard lizard) {
        this.brain = Brain.LIZARD;
        this.lizard = lizard;
        return this;
    }

    /** Anão vivo do Dwarfs Tyranny: não some, não dá XP nem saque. */
    Kind dwarf(Dwarf dwarf) {
        this.brain = Brain.DWARF;
        this.dwarf = dwarf;
        return this.xp(0).persistent();
    }

    /** Anão esqueleto do Dwarfs Tyranny: monstro, mas fora da conta dos monstros do mapa, como no original. */
    Kind skeletonDwarf(Dwarf dwarf) {
        this.brain = Brain.SKELETON_DWARF;
        this.dwarf = dwarf;
        this.enemy = true;
        return this.xp(0).persistent().group(MobCategory.CREATURE)
                .sounds(net.minecraft.sounds.SoundEvents.SKELETON_AMBIENT, net.minecraft.sounds.SoundEvents.SKELETON_HURT, net.minecraft.sounds.SoundEvents.SKELETON_DEATH);
    }

    Kind golemMole() {
        this.brain = Brain.GOLEM_MOLE;
        return this.xp(0).persistent();
    }

    /** Zumbi do Luminous Overworld: o zumbi do jogo com o golpe curto (1,0×) e as metas do molde do MCreator. */
    Kind zombie() {
        this.brain = Brain.UNDEAD;
        this.undead = Undead.ZOMBIE;
        this.closeMelee = 1.0;
        this.template = true;
        return this;
    }

    /** Esqueleto do Luminous Overworld: o esqueleto do jogo, com o arco e a fuga do sol. */
    Kind skeleton() {
        this.brain = Brain.UNDEAD;
        this.undead = Undead.SKELETON;
        return this;
    }

    Kind volley() {
        this.volley = true;
        return this;
    }

    Kind closeMelee(double speed) {
        this.closeMelee = speed;
        return this;
    }

    Kind template() {
        this.template = true;
        return this;
    }

    Kind floats() {
        this.floats = true;
        return this;
    }

    Kind helmet(net.minecraft.world.item.Item helmet) {
        this.helmet = helmet;
        return this;
    }

    /** Bicho de estimação: domável, com as metas e a interação de {@code pet}. */
    Kind pet(Pet pet) {
        this.brain = Brain.PET;
        this.pet = pet;
        return this;
    }

    Kind atGeneration() {
        this.atGeneration = true;
        return this;
    }

    Kind voice(float pitch) {
        this.voicePitch = pitch;
        return this;
    }

    /** Golpe a até tantos blocos, medidos entre os pés (o molde do MCreator), sem trocar o cérebro. */
    Kind reach(double reach) {
        this.meleeReach = reach;
        return this;
    }

    Kind flies() {
        this.move = Move.FLY;
        return this;
    }

    Kind swims() {
        this.move = Move.SWIM;
        this.spawnRule = SpawnRule.WATER;
        return this;
    }

    /** Hostis entram na cota de monstros (somem no pacífico); o resto, na de criaturas, salvo outro {@link #group}. */
    public MobCategory category() {
        if (this.group != null) return this.group;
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
