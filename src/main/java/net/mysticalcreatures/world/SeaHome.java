package net.mysticalcreatures.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.sea.Mermorph;
import net.mysticalcreatures.world.BeastLair.Home;

/**
 * As moradas do fundo do mar, com planta deste mod: a vila dos mermorfos, quatro cúpulas em volta de uma praça, e a gruta do dragão
 * do oceano. As contas são feitas de frente para quem chega: {@code ahead} cresce para a entrada.
 */
public final class SeaHome extends StructurePiece {
    static StructurePieceType TYPE;
    private static final int UP = 12, WALL = 31, FLOOR = 32, THING = 33, OWNER = 34;
    /** O meio de cada casa da vila, e o raio de dentro dela. */
    private static final int HUT = 12;
    private static final double ROOM = 3.4, SHELL = 4.6;
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final Block[] ROCK = {Blocks.TUFF, Blocks.TUFF, Blocks.STONE, Blocks.ANDESITE, Blocks.DEEPSLATE, Blocks.MOSSY_COBBLESTONE},
            PAVED = {Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE},
            CORAL = {Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK},
            FROST = {Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK}, STONES = {Blocks.PRISMARINE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE},
            WARM_FLOOR = {Blocks.SAND}, TEMPERATE_FLOOR = {Blocks.SAND, Blocks.SAND, Blocks.GRAVEL}, COLD_FLOOR = {Blocks.GRAVEL, Blocks.GRAVEL, Blocks.GRAVEL, Blocks.STONE};

    private final Home home;
    private final BlockPos origin;
    private final int low;
    private final long seed;
    private final Mermorph.Water water;
    private final Direction gate, side;

    public SeaHome(Home home, BlockPos origin, int low, long seed, Mermorph.Water water) {
        super(TYPE, 0, new BoundingBox(origin.getX() - home.radius, Math.min(low, origin.getY()) - home.deep, origin.getZ() - home.radius, origin.getX() + home.radius, origin.getY() + UP, origin.getZ() + home.radius));
        this.home = home;
        this.origin = origin;
        this.low = low;
        this.seed = seed;
        this.water = water;
        this.gate = Direction.from2DDataValue((int) (DragonLair.roll(seed, 0, 0, 0, OWNER) * 4.0F));
        this.side = this.gate.getClockWise();
    }

    public SeaHome(CompoundTag tag) {
        this(tag.read("Home", Home.CODEC).orElse(Home.MERMORPH_REEF), tag.read("Origin", BlockPos.CODEC).orElse(BlockPos.ZERO), tag.getIntOr("Low", 0), tag.getLongOr("Seed", 0L), Mermorph.Water.values()[Math.floorMod(tag.getIntOr("Water", 1), 3)]);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.store("Home", Home.CODEC, this.home);
        tag.store("Origin", BlockPos.CODEC, this.origin);
        tag.putInt("Low", this.low);
        tag.putLong("Seed", this.seed);
        tag.putInt("Water", this.water.ordinal());
    }

    private BlockPos at(int ahead, int across, int up) {
        return this.origin.relative(this.gate, ahead).relative(this.side, across).above(up);
    }

    private float roll(BlockPos pos, int salt) {
        return DragonLair.roll(this.seed, pos.getX(), pos.getY(), pos.getZ(), salt);
    }

    private BlockState any(Block[] blocks, BlockPos pos) {
        return blocks[(int) (this.roll(pos, WALL) * blocks.length)].defaultBlockState();
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        for (int ahead = -this.home.radius; ahead <= this.home.radius; ahead++) {
            for (int across = -this.home.radius; across <= this.home.radius; across++) {
                if (!chunk.isInside(this.at(ahead, across, 0))) continue;
                if (this.home == Home.DRAGON_GROTTO) this.cave(level, ahead, across);
                else this.reef(level, ahead, across);
            }
        }
        if (this.home == Home.DRAGON_GROTTO) this.hoard(level, chunk);
        else this.settle(level, chunk);
    }

    private void set(WorldGenLevel level, BoundingBox chunk, BlockPos pos, BlockState state) {
        if (chunk.isInside(pos)) level.setBlock(pos, state, 2);
    }

    /** O alicerce de uma coluna, do fundo mais baixo até um bloco debaixo do piso. */
    private void prop(WorldGenLevel level, int ahead, int across, Block[] blocks) {
        for (int y = Math.min(this.low, this.origin.getY()) - 3 - this.origin.getY(); y < -1; y++) {
            BlockPos pos = this.at(ahead, across, y);
            if (level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, this.any(blocks, pos), 2);
        }
    }

    private Block[] bed() {
        return switch (this.water) {
            case WARM -> WARM_FLOOR;
            case TEMPERATE -> TEMPERATE_FLOOR;
            case COLD -> COLD_FLOOR;
        };
    }

    // ---------------------------------------------------------------- a vila

    /** Uma coluna da vila: a praça calçada, os caminhos até as quatro cúpulas, dois canteiros de alga e dois jardins. */
    private void reef(WorldGenLevel level, int ahead, int across) {
        double far = Math.sqrt(ahead * ahead + across * across);
        if (far > 18.5) return;
        BlockPos ground = this.at(ahead, across, -1);
        // a borda se desmancha no fundo natural
        if (far > 16.5 && this.roll(ground, OWNER) < (far - 16.5) / 2.2) return;
        this.prop(level, ahead, across, this.bed());
        int deep = Math.abs(ahead), wide = Math.abs(across);
        // a casa desta coluna: o quanto anda para a praça e o quanto anda de lado
        int in = HUT - Math.max(deep, wide), off = Math.min(deep, wide);
        boolean hut = in * in + off * off < SHELL * SHELL, plaza = far < 5.6, path = off <= 1 && !hut && far < HUT;
        level.setBlock(ground, hut ? Blocks.DARK_PRISMARINE.defaultBlockState() : plaza && far > 4.6 ? Blocks.DARK_PRISMARINE.defaultBlockState() : plaza || path ? this.any(PAVED, ground) : this.any(this.bed(), ground), 2);
        for (int y = 0; y <= UP; y++) {
            BlockPos pos = this.at(ahead, across, y);
            BlockState state = hut ? this.dome(in, off, y) : WATER;
            if (state != WATER || !level.getBlockState(pos).is(Blocks.WATER)) level.setBlock(pos, state, 2);
        }
        if (hut || plaza || path || deep < 3 || wide < 3) return;
        if (ahead * across > 0 && deep <= 11 && wide <= 11) {
            if (wide % 2 == 0) this.kelp(level, this.at(ahead, across, 0));
        } else this.garden(level, ground);
    }

    /** A cúpula: nervuras escuras, vidro nos quatro lados, uma lanterna no alto e a porta virada para a praça. */
    private BlockState dome(int in, int off, int y) {
        double round = Math.sqrt(in * in + off * off + y * y);
        if (round < ROOM || round >= SHELL || in > 0 && off <= 1 && y <= 2) return WATER;
        if (in == 0 && off == 0) return Blocks.SEA_LANTERN.defaultBlockState();
        if ((in == 0 || off == 0) && (y == 1 || y == 2)) return Blocks.STAINED_GLASS.pick(DyeColor.CYAN).defaultBlockState();
        return (in == 0 || off == 0 || Math.abs(in) == off ? Blocks.DARK_PRISMARINE : Blocks.PRISMARINE_BRICKS).defaultBlockState();
    }

    private void kelp(WorldGenLevel level, BlockPos pos) {
        int tall = 2 + (int) (this.roll(pos, THING) * 4.0F);
        for (int y = 0; y < tall; y++) level.setBlock(pos.above(y), (y == tall - 1 ? Blocks.KELP : Blocks.KELP_PLANT).defaultBlockState(), 2);
    }

    /** Onde o mar é quente, corais; onde é frio, gelo; e capim-do-mar e pepinos em toda parte. */
    private void garden(WorldGenLevel level, BlockPos ground) {
        float roll = this.roll(ground, THING);
        BlockPos pos = ground.above();
        if (roll < 0.14F) {
            Block[] lumps = switch (this.water) {
                case WARM -> CORAL;
                case TEMPERATE -> STONES;
                case COLD -> FROST;
            };
            level.setBlock(pos, this.any(lumps, pos), 2);
            if (roll < 0.05F) level.setBlock(pos.above(), this.any(lumps, pos.above()), 2);
            else if (roll < 0.1F && this.water != Mermorph.Water.COLD) level.setBlock(pos.above(), pickles(1 + (int) (roll * 40.0F)), 2);
        } else if (roll < 0.5F) level.setBlock(pos, Blocks.SEAGRASS.defaultBlockState(), 2);
    }

    private static BlockState pickles(int count) {
        return Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, Math.clamp(count, 1, 4)).setValue(SeaPickleBlock.WATERLOGGED, true);
    }

    /** O pilar da praça, o que há em cada casa, e quem mora nela: um de cada ofício. */
    private void settle(WorldGenLevel level, BoundingBox chunk) {
        for (int y = 0; y <= 2; y++) this.set(level, chunk, this.at(0, 0, y), (y == 1 ? Blocks.PRISMARINE_BRICKS : Blocks.DARK_PRISMARINE).defaultBlockState());
        this.set(level, chunk, this.at(0, 0, 3), Blocks.SEA_LANTERN.defaultBlockState());
        int first = (int) (this.roll(this.origin, OWNER) * 6.0F);
        Mermorph.Job[] jobs = Mermorph.Job.values();
        Direction way = this.gate;
        for (int i = 0; i < 4; i++) {
            BlockPos corner = this.origin.relative(way).relative(way.getClockWise());
            this.set(level, chunk, corner, pickles(4));
            BlockPos hut = this.origin.relative(way, HUT);
            Mermorph.Job job = jobs[(first + i) % jobs.length];
            this.set(level, chunk, hut.relative(way, 2).relative(way.getClockWise(), 1), bench(job));
            if (i % 2 == 0) this.chest(level, chunk, hut.relative(way, 2).relative(way.getCounterClockWise(), 1), way.getOpposite(), "mermorph_reef");
            else this.set(level, chunk, hut.relative(way, 2).relative(way.getCounterClockWise(), 1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.born(level, chunk, hut, "mermorph", job);
            way = way.getClockWise();
        }
        this.born(level, chunk, this.at(3, 0, 0), "mermorph", jobs[(first + 4) % jobs.length]);
        this.born(level, chunk, this.at(-3, 0, 0), "mermorph", jobs[(first + 5) % jobs.length]);
    }

    private static BlockState bench(Mermorph.Job job) {
        return (switch (job) {
            case FISHER -> Blocks.BARREL;
            case FARMER -> Blocks.COMPOSTER;
            case SMITH -> Blocks.SMITHING_TABLE;
            case MASON -> Blocks.CHISELED_STONE_BRICKS;
            case COLLECTOR -> Blocks.CARTOGRAPHY_TABLE;
            case HUNTER -> Blocks.FLETCHING_TABLE;
        }).defaultBlockState();
    }

    // ---------------------------------------------------------------- a gruta

    /** Uma casca de pedra com lascas de prismarinho por dentro, aberta na frente. */
    private void cave(WorldGenLevel level, int ahead, int across) {
        double round = Math.sqrt(ahead * ahead + across * across) + Mth.sin((float) Mth.atan2(across, ahead) * 5.0F + this.seed % 7) * 0.7;
        if (round > 11.5) return;
        this.prop(level, ahead, across, ROCK);
        BlockPos ground = this.at(ahead, across, -1);
        level.setBlock(ground, this.any(round < 9.0 ? TEMPERATE_FLOOR : ROCK, ground), 2);
        boolean mouth = ahead > 0 && Math.abs(across) <= 3;
        for (int y = 0; y <= UP; y++) {
            BlockPos pos = ground.above(y + 1);
            double inner = round * round / 81.0 + y * y / 49.0, outer = round * round / 132.0 + y * y / 90.0;
            if (inner < 1.0 || mouth && y <= 4 + (Math.abs(across) < 2 ? 1 : 0)) {
                if (!level.getBlockState(pos).is(Blocks.WATER)) level.setBlock(pos, WATER, 2);
            } else if (outer < 1.0) {
                float roll = this.roll(pos, FLOOR);
                boolean lining = inner < 1.35;
                level.setBlock(pos, lining && roll < 0.05F ? Blocks.SEA_LANTERN.defaultBlockState() : lining && roll < 0.22F ? Blocks.PRISMARINE.defaultBlockState() : this.any(ROCK, pos), 2);
            }
        }
        if (round < 8.0 && round > 4.0 && !mouth && this.roll(ground, THING) < 0.18F) level.setBlock(ground.above(), pickles(1 + (int) (this.roll(ground, OWNER) * 4.0F)), 2);
    }

    /** O tesouro no fundo e o dono no meio. */
    private void hoard(WorldGenLevel level, BoundingBox chunk) {
        this.set(level, chunk, this.at(-6, -1, 0), Blocks.GOLD_BLOCK.defaultBlockState());
        this.set(level, chunk, this.at(-6, 2, 0), Blocks.GOLD_BLOCK.defaultBlockState());
        this.set(level, chunk, this.at(-7, 1, 0), Blocks.DARK_PRISMARINE.defaultBlockState());
        this.set(level, chunk, this.at(-7, 1, 1), Blocks.SEA_LANTERN.defaultBlockState());
        this.chest(level, chunk, this.at(-6, 0, 0), this.gate, "dragon_grotto");
        this.born(level, chunk, this.origin, "ocean_dragon", null);
    }

    // ---------------------------------------------------------------- quem mora e o que guarda

    private void chest(WorldGenLevel level, BoundingBox chunk, BlockPos pos, Direction facing, String table) {
        if (!chunk.isInside(pos)) return;
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing).setValue(ChestBlock.WATERLOGGED, true), 2);
        RandomizableContainer.setBlockEntityLootTable(level, DragonLair.random(this.seed, pos.getX(), pos.getY(), pos.getZ(), THING), pos, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/" + table)));
    }

    private void born(WorldGenLevel level, BoundingBox chunk, BlockPos pos, String id, Mermorph.Job job) {
        if (!chunk.isInside(pos) || !(Kind.byId(id).type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Creature creature)) return;
        float yaw = this.gate.toYRot();
        creature.snapTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, yaw, 0.0F);
        creature.yBodyRot = creature.yHeadRot = yaw;
        creature.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        if (creature instanceof Mermorph mermorph && job != null) mermorph.settle(this.water, job);
        creature.setPersistenceRequired();
        creature.setHome(creature.position());
        level.addFreshEntity(creature);
    }
}
