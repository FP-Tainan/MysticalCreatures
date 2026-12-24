package net.mysticalcreatures.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.GraveyardBlocks;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.block.PixieBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.Element;
import net.mysticalcreatures.entity.ice.Siren;
import net.mysticalcreatures.entity.ice.StoneStatue;
import net.mysticalcreatures.world.BeastLair.Home;

/**
 * Uma morada, posta pedaço por pedaço do mundo. Cada bloco sai de uma conta só da posição e da semente, então os pedaços
 * se encaixam sem um precisar olhar o outro.
 */
public final class BeastHome extends StructurePiece {
    static StructurePieceType TYPE;
    private static final int UP = 16, WALL = 1, FLOOR = 2, THING = 3, PATH = 4, HOUSE = 5, OWNER = 6;
    private static final Block[] CYCLOPS_WALL = {Blocks.STONE, Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE}, HYDRA_WALL = {Blocks.DIRT, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.MUD, Blocks.MOSSY_COBBLESTONE},
            ISLAND = {Blocks.STONE, Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.GRAVEL};

    /** As oito colunas em volta do miolo da escada, na ordem em que ela sobe. */
    private static final int[][] RING = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};

    private final Home home;
    private final BlockPos origin;
    /** O chão mais baixo debaixo dela: até onde vão os alicerces. */
    private final int low;
    private final long seed;

    public BeastHome(Home home, BlockPos origin, int low, long seed) {
        super(TYPE, 0, new BoundingBox(origin.getX() - home.radius, Math.min(low, origin.getY()) - home.deep, origin.getZ() - home.radius, origin.getX() + home.radius, origin.getY() + UP, origin.getZ() + home.radius));
        this.home = home;
        this.origin = origin;
        this.low = low;
        this.seed = seed;
    }

    public BeastHome(CompoundTag tag) {
        super(TYPE, tag);
        this.home = tag.read("Home", Home.CODEC).orElse(Home.CYCLOPS_CAVE);
        this.origin = tag.read("Origin", BlockPos.CODEC).orElse(BlockPos.ZERO);
        this.low = tag.getIntOr("Low", this.origin.getY());
        this.seed = tag.getLongOr("Seed", 0L);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.store("Home", Home.CODEC, this.home);
        tag.store("Origin", BlockPos.CODEC, this.origin);
        tag.putInt("Low", this.low);
        tag.putLong("Seed", this.seed);
    }

    private float roll(int x, int y, int z, int salt) {
        return DragonLair.roll(this.seed, x, y, z, salt);
    }

    private BlockState any(Block[] blocks, int x, int y, int z) {
        return blocks[(int) (this.roll(x, y, z, WALL) * blocks.length)].defaultBlockState();
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        int radius = this.home.radius;
        if (this.home == Home.PIXIE_VILLAGE) {
            this.village(level, chunk);
            return;
        }
        for (int x = Math.max(-radius, chunk.minX() - this.origin.getX()); x <= Math.min(radius, chunk.maxX() - this.origin.getX()); x++) {
            for (int z = Math.max(-radius, chunk.minZ() - this.origin.getZ()); z <= Math.min(radius, chunk.maxZ() - this.origin.getZ()); z++) {
                switch (this.home) {
                    case CYCLOPS_CAVE -> this.dome(level, x, z, 12, CYCLOPS_WALL, 3);
                    case HYDRA_CAVE -> this.dome(level, x, z, 7, HYDRA_WALL, 2);
                    case GORGON_TEMPLE -> this.temple(level, x, z);
                    case GRAVEYARD -> this.graveyard(level, x, z);
                    default -> this.island(level, x, z);
                }
            }
        }
        switch (this.home) {
            case CYCLOPS_CAVE -> this.furnishCyclops(level, chunk);
            case HYDRA_CAVE -> this.furnishHydra(level, chunk);
            case GORGON_TEMPLE -> this.furnishTemple(level, chunk);
            case GRAVEYARD -> this.furnishGraveyard(level, chunk);
            default -> this.settleSirens(level, chunk);
        }
    }

    // ---------------------------------------------------------------- a caverna e a toca

    /** Se por aqui se entra: a do ciclope tem uma boca de cada lado; a da hidra, uma só. */
    private boolean isDoor(int x, int y, int z) {
        if (this.home == Home.CYCLOPS_CAVE) return y <= 9 && (Math.abs(x) <= 2 || Math.abs(z) <= 2);
        Direction way = this.mouth();
        int ahead = x * way.getStepX() + z * way.getStepZ(), side = Math.abs(x * way.getStepZ()) + Math.abs(z * way.getStepX());
        return y <= 4 && ahead > 0 && side <= 2;
    }

    private Direction mouth() {
        return Direction.from2DDataValue((int) (this.roll(0, 0, 0, OWNER) * 4.0F));
    }

    private void dome(WorldGenLevel level, int x, int z, int high, Block[] wall, int thick) {
        int radius = this.home.radius - 1;
        // a borda ondula um pouco, para não parecer feita a compasso
        double round = Math.sqrt(x * x + z * z) + Mth.sin((float) Mth.atan2(z, x) * 5.0F + this.seed % 7) * 0.6;
        if (round > radius) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int wx = this.origin.getX() + x, wy = this.origin.getY(), wz = this.origin.getZ() + z;
        boolean hydra = this.home == Home.HYDRA_CAVE;
        for (int y = Math.min(this.low, wy) - 3; y < wy; y++) {
            BlockState ground = level.getBlockState(pos.set(wx, y, wz));
            if (y == wy - 1) level.setBlock(pos, this.floor(wx, wz, hydra), 2);
            else if (ground.isAir() || ground.canBeReplaced()) level.setBlock(pos, this.any(wall, wx, y, wz), 2);
        }
        for (int y = 0; y <= high; y++) {
            double far = Math.sqrt(round * round / (radius * radius) + (double) (y * y) / (high * high)) * radius;
            pos.set(wx, wy + y, wz);
            if (far > radius) {
                if (y > 0 && hydra && level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK) && this.roll(wx, y, wz, THING) < 0.3F) level.setBlock(pos, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                continue;
            }
            if (far <= radius - thick || this.isDoor(x, y, z)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                continue;
            }
            boolean top = hydra && Math.sqrt(round * round / (radius * radius) + (double) ((y + 1) * (y + 1)) / (high * high)) > 1.0;
            level.setBlock(pos, top ? Blocks.GRASS_BLOCK.defaultBlockState() : this.any(wall, wx, wy + y, wz), 2);
        }
    }

    private BlockState floor(int x, int z, boolean hydra) {
        float roll = this.roll(x, 0, z, FLOOR);
        if (hydra) return (roll < 0.5F ? Blocks.MUD : roll < 0.8F ? Blocks.COARSE_DIRT : Blocks.MOSS_BLOCK).defaultBlockState();
        return (roll < 0.4F ? Blocks.MOSSY_COBBLESTONE : roll < 0.8F ? Blocks.COBBLESTONE : Blocks.GRAVEL).defaultBlockState();
    }

    private BlockPos at(int x, int up, int z) {
        return this.origin.offset(x, up, z);
    }

    private void set(WorldGenLevel level, BoundingBox chunk, BlockPos pos, BlockState state) {
        if (chunk.isInside(pos)) level.setBlock(pos, state, 2);
    }

    private void chest(WorldGenLevel level, BoundingBox chunk, BlockPos pos, Direction facing, String table) {
        if (!chunk.isInside(pos)) return;
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
        RandomizableContainer.setBlockEntityLootTable(level, DragonLair.random(this.seed, pos.getX(), pos.getY(), pos.getZ(), THING), pos, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/" + table)));
    }

    private void born(WorldGenLevel level, BoundingBox chunk, BlockPos pos, EntityType<?> type) {
        if (!chunk.isInside(pos) || !(type.create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Mob mob)) return;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.roll(pos.getX(), 0, pos.getZ(), OWNER) * 360.0F, 0.0F);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        mob.setPersistenceRequired();
        if (mob instanceof Creature creature) creature.setHome(mob.position());
        if (mob instanceof Siren siren) siren.setSong(DragonLair.random(this.seed, pos.getX(), 0, pos.getZ(), OWNER).nextInt(3));
        level.addFreshEntity(mob);
    }

    /** O curral das ovelhas em dois dos cantos, o tesouro nos outros, ossos pelo chão e tochas nas estacas. */
    private void furnishCyclops(WorldGenLevel level, BoundingBox chunk) {
        for (int corner = 0; corner < 4; corner++) {
            int sx = corner % 2 == 0 ? 1 : -1, sz = corner < 2 ? 1 : -1;
            if (corner == 0 || corner == 3) this.pen(level, chunk, sx, sz);
            else {
                BlockPos hoard = this.at(sx * 7, 0, sz * 7);
                this.chest(level, chunk, hoard, sz > 0 ? Direction.NORTH : Direction.SOUTH, "cyclops_cave");
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        BlockPos pos = hoard.offset(x, 0, z);
                        int coins = 8 - 2 * (Math.abs(x) + Math.abs(z)) + (int) (this.roll(pos.getX(), 1, pos.getZ(), THING) * 3.0F);
                        if ((x != 0 || z != 0) && coins > 0 && this.isInside(pos)) this.set(level, chunk, pos, IceBlocks.PILES.get(Element.FIRE).defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, Math.min(8, coins)));
                    }
                }
            }
            BlockPos stake = this.at(sx * 4, 0, sz * 10);
            if (this.isInside(stake)) {
                this.set(level, chunk, stake, Blocks.OAK_FENCE.defaultBlockState());
                this.set(level, chunk, stake.above(), Blocks.TORCH.defaultBlockState());
            }
        }
        for (int i = 0; i < 5; i++) {
            BlockPos bone = this.at((int) (this.roll(i, 1, 0, THING) * 17.0F) - 8, 0, (int) (this.roll(i, 2, 0, THING) * 17.0F) - 8);
            if (chunk.isInside(bone) && level.getBlockState(bone).isAir()) level.setBlock(bone, Blocks.BONE_BLOCK.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, i % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z), 2);
        }
        this.born(level, chunk, this.origin, Kind.byId("cyclops").type());
    }

    private boolean isInside(BlockPos pos) {
        return pos.distSqr(this.origin) < Mth.square(this.home.radius - 5);
    }

    private void pen(WorldGenLevel level, BoundingBox chunk, int sx, int sz) {
        for (int x = 4; x <= 8; x++) {
            for (int z = 4; z <= 8; z++) {
                boolean edge = x == 4 || x == 8 || z == 4 || z == 8;
                BlockState state = !edge ? Blocks.AIR.defaultBlockState() : Blocks.OAK_FENCE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.FenceBlock.EAST, (z == 4 || z == 8) && (sx > 0 ? x < 8 : x > 4)).setValue(net.minecraft.world.level.block.FenceBlock.WEST, (z == 4 || z == 8) && (sx > 0 ? x > 4 : x < 8))
                        .setValue(net.minecraft.world.level.block.FenceBlock.SOUTH, (x == 4 || x == 8) && (sz > 0 ? z < 8 : z > 4)).setValue(net.minecraft.world.level.block.FenceBlock.NORTH, (x == 4 || x == 8) && (sz > 0 ? z > 4 : z < 8));
                this.set(level, chunk, this.at(sx * x, 0, sz * z), state);
            }
        }
        for (int i = 0; i < 3; i++) this.born(level, chunk, this.at(sx * (5 + i), 0, sz * (5 + i)), EntityTypes.SHEEP);
    }

    /** Dois baús, crânios, arbustos e cogumelos, e a dona no meio. */
    private void furnishHydra(WorldGenLevel level, BoundingBox chunk) {
        Direction back = this.mouth().getOpposite(), side = back.getClockWise();
        for (int turn = -1; turn <= 1; turn += 2) this.chest(level, chunk, this.origin.relative(back, 5).relative(side, turn * 2), back.getOpposite(), "hydra_cave");
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                BlockPos pos = this.at(x, 0, z);
                if (x * x + z * z > 36 || x * x + z * z < 8 || !chunk.isInside(pos) || !level.getBlockState(pos).isAir()) continue;
                float roll = this.roll(pos.getX(), 3, pos.getZ(), THING);
                BlockState thing = roll < 0.03F ? Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (int) (roll * 500.0F) % 16)
                        : roll < 0.07F ? Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true) : roll < 0.12F ? Blocks.BROWN_MUSHROOM.defaultBlockState() : roll < 0.16F ? Blocks.RED_MUSHROOM.defaultBlockState() : null;
                if (thing != null) level.setBlock(pos, thing, 2);
            }
        }
        this.born(level, chunk, this.origin, Kind.byId("hydra").type());
    }

    // ---------------------------------------------------------------- o templo

    /** Tijolos gastos: a maioria inteira, o resto rachado ou com musgo. */
    private BlockState brick(int x, int y, int z) {
        float roll = this.roll(x, y, z, WALL);
        return (roll < 0.6F ? Blocks.STONE_BRICKS : roll < 0.8F ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS).defaultBlockState();
    }

    /**
     * Em cima, um terraço de dois degraus com oito colunas e um telhado em anel, já com buracos; no meio dele, o poço com a
     * escada em caracol que desce à cripta.
     */
    private void temple(WorldGenLevel level, int x, int z) {
        int wide = Math.max(Math.abs(x), Math.abs(z)), wx = this.origin.getX() + x, wy = this.origin.getY(), wz = this.origin.getZ() + z;
        if (wide > 11) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int top = wide > 9 ? 0 : 1;
        for (int y = Math.min(this.low, wy) - 3; y <= wy + top; y++) {
            if (y >= wy - 1 || level.getBlockState(pos.set(wx, y, wz)).canBeReplaced()) level.setBlock(pos.set(wx, y, wz), this.brick(wx, y, wz), 2);
        }
        boolean column = wide == 8 && Math.abs(x) % 4 == 0 && Math.abs(z) % 4 == 0 && (x != 0 && z != 0 || this.roll(wx, 0, wz, PATH) < 0.5F);
        // uma ou outra coluna já caiu pela metade
        int stands = this.roll(wx, 1, wz, PATH) < 0.2F ? 4 : 8;
        for (int y = top + 1; y <= 10; y++) {
            BlockState state = Blocks.AIR.defaultBlockState();
            if (column && y <= stands) state = y == 2 || y == 8 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState();
            else if (y == 9 && wide <= 9 && wide >= 6 && this.roll(wx, y, wz, WALL) > 0.18F) state = this.brick(wx, y, wz);
            else if (y == 10 && wide == 9 && this.roll(wx, y, wz, WALL) > 0.4F) state = Blocks.STONE_BRICK_SLAB.defaultBlockState();
            level.setBlock(pos.set(wx, wy + y, wz), state, 2);
        }
        this.crypt(level, pos, x, z, wide);
    }

    /** A sala debaixo do terraço, de nove por nove, com quatro pilares e o poço da escada, de cinco por cinco. */
    private void crypt(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int z, int wide) {
        if (wide > 8) return;
        int wx = this.origin.getX() + x, wy = this.origin.getY(), wz = this.origin.getZ() + z;
        for (int y = -12; y <= -6; y++) {
            boolean shell = wide == 8 || y == -12 || y == -6, pillar = Math.abs(x) == 5 && Math.abs(z) == 5;
            level.setBlock(pos.set(wx, wy + y, wz), shell ? this.brick(wx, wy + y, wz) : pillar ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        if (wide > 2) return;
        for (int y = -11; y <= 1; y++) {
            boolean wall = wide == 2 && y > -6 && y < 1, core = wide == 0;
            level.setBlock(pos.set(wx, wy + y, wz), wall || core && y < 1 ? this.brick(wx, wy + y, wz) : Blocks.AIR.defaultBlockState(), 2);
        }
        // a escada dá a volta no miolo, um degrau por bloco
        for (int i = 0; i < RING.length; i++) {
            if (RING[i][0] != x || RING[i][1] != z) continue;
            for (int y = -11 + i; y <= 1; y += 8) level.setBlock(pos.set(wx, wy + y, wz), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE), 2);
        }
    }

    /** A dona, a arca no fundo, e quem olhou para ela: gente de pedra pela sala e pelo terraço. */
    private void furnishTemple(WorldGenLevel level, BoundingBox chunk) {
        Direction back = this.mouth();
        this.chest(level, chunk, this.origin.relative(back, 7).below(11), back.getOpposite(), "gorgon_temple");
        for (int turn = -1; turn <= 1; turn += 2) {
            this.set(level, chunk, this.origin.relative(back, 7).relative(back.getClockWise(), turn).below(11), Blocks.SOUL_LANTERN.defaultBlockState());
            this.set(level, chunk, this.origin.relative(back.getOpposite(), 7).relative(back.getClockWise(), turn * 7).below(11), Blocks.COBWEB.defaultBlockState());
        }
        EntityType<?>[] lookers = {EntityTypes.VILLAGER, EntityTypes.ZOMBIE, EntityTypes.PILLAGER, EntityTypes.SHEEP, EntityTypes.SKELETON, EntityTypes.WANDERING_TRADER};
        for (int i = 0; i < 6; i++) {
            Direction way = Direction.from2DDataValue(i % 4);
            BlockPos at = i < 4 ? this.origin.relative(way, 5).relative(way.getClockWise(), (int) (this.roll(i, 1, 0, THING) * 5.0F) - 2).below(11) : this.origin.relative(way, 5).above(2);
            if (!chunk.isInside(at) || !(lookers[(int) (this.roll(i, 2, 0, THING) * lookers.length)].create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Mob looker)) continue;
            looker.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, this.roll(i, 3, 0, THING) * 360.0F, 0.0F);
            looker.yBodyRot = looker.yHeadRot = looker.getYRot();
            StoneStatue statue = StoneStatue.of(looker);
            statue.snapTo(looker.position(), looker.getYRot(), 0.0F);
            level.addFreshEntity(statue);
        }
        this.born(level, chunk, this.origin.relative(back, 4).below(11), Kind.byId("gorgon").type());
    }

    // ---------------------------------------------------------------- o cemitério

    /** O terreno plano, com a grade em volta e o portão numa das quatro beiras. */
    private void graveyard(WorldGenLevel level, int x, int z) {
        int wide = Math.max(Math.abs(x), Math.abs(z)), wx = this.origin.getX() + x, wy = this.origin.getY(), wz = this.origin.getZ() + z;
        if (wide > 8) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = Math.min(this.low, wy) - 3; y < wy; y++) {
            boolean top = y == wy - 1;
            if (top || level.getBlockState(pos.set(wx, y, wz)).canBeReplaced()) {
                float roll = this.roll(wx, y, wz, FLOOR);
                level.setBlock(pos.set(wx, y, wz), (!top ? Blocks.DIRT : roll < 0.55F ? Blocks.GRASS_BLOCK : roll < 0.85F ? Blocks.COARSE_DIRT : Blocks.PODZOL).defaultBlockState(), 2);
            }
        }
        for (int y = 0; y <= 5; y++) level.setBlock(pos.set(wx, wy + y, wz), Blocks.AIR.defaultBlockState(), 2);
        pos.set(wx, wy, wz);
        if (wide == 8) {
            Direction gate = this.mouth();
            if (x * gate.getStepX() + z * gate.getStepZ() == 8 && Math.abs(x * gate.getStepZ()) + Math.abs(z * gate.getStepX()) <= 1) return;
            boolean corner = Math.abs(x) == 8 && Math.abs(z) == 8, along = Math.abs(z) == 8;
            level.setBlock(pos, corner || (x + z) % 4 == 0 ? this.brick(wx, wy, wz) : Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE), 2);
            level.setBlock(pos.above(), corner || (x + z) % 4 == 0 ? Blocks.STONE_BRICK_SLAB.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState()
                    .setValue(IronBarsBlock.EAST, along).setValue(IronBarsBlock.WEST, along).setValue(IronBarsBlock.NORTH, !along).setValue(IronBarsBlock.SOUTH, !along), 2);
        } else if (this.roll(wx, 2, wz, THING) < 0.12F && level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)) level.setBlock(pos, (this.roll(wx, 3, wz, THING) < 0.8F ? Blocks.SHORT_GRASS : Blocks.FERN).defaultBlockState(), 2);
    }

    /** Duas fileiras de covas de cada lado do caminho e, no fundo, o jazigo com o baú amaldiçoado. */
    private void furnishGraveyard(WorldGenLevel level, BoundingBox chunk) {
        Direction gate = this.mouth(), side = gate.getClockWise();
        for (int along = -1; along <= 8; along++) for (int across = -1; across <= 1; across++) {
            BlockPos path = this.origin.relative(gate, along).relative(side, across).below();
            if (this.roll(path.getX(), 4, path.getZ(), PATH) < 0.75F) this.set(level, chunk, path, Blocks.GRAVEL.defaultBlockState());
        }
        for (int row = 0; row < 2; row++) {
            for (int place = 0; place < 4; place++) {
                BlockPos head = this.origin.relative(gate, 6 - row * 4).relative(side, place < 2 ? -6 + place * 3 : place * 3 - 3);
                if (this.roll(row, place, 0, HOUSE) < 0.12F) continue;
                float roll = this.roll(row, place, 1, HOUSE);
                this.set(level, chunk, head, roll < 0.5F ? Blocks.COBBLESTONE_WALL.defaultBlockState() : this.brick(head.getX(), 0, head.getZ()));
                if (roll > 0.75F) this.set(level, chunk, head.above(), Blocks.STONE_BRICK_SLAB.defaultBlockState());
                for (int long_ = 1; long_ <= 2; long_++) {
                    BlockPos grave = head.relative(gate.getOpposite(), long_);
                    this.set(level, chunk, grave.below(), GraveyardBlocks.GRAVEYARD_SOIL.defaultBlockState());
                    this.set(level, chunk, grave, Blocks.AIR.defaultBlockState());
                }
                if (roll > 0.35F && roll < 0.5F) this.set(level, chunk, head.relative(gate.getOpposite()), Blocks.WITHER_ROSE.defaultBlockState());
            }
        }
        BlockPos tomb = this.origin.relative(gate.getOpposite(), 5);
        for (int across = -2; across <= 2; across++) {
            for (int along = -2; along <= 2; along++) {
                for (int y = -1; y <= 4; y++) {
                    BlockPos pos = tomb.relative(side, across).relative(gate, along).above(y);
                    boolean edge = Math.abs(across) == 2 || Math.abs(along) == 2, door = along == 2 && across == 0 && (y == 0 || y == 1);
                    BlockState state = y == 4 ? edge ? null : Blocks.STONE_BRICK_SLAB.defaultBlockState() : y == 3 || y == -1 || edge && !door ? this.brick(pos.getX(), pos.getY(), pos.getZ()) : Blocks.AIR.defaultBlockState();
                    if (state != null) this.set(level, chunk, pos, state);
                }
            }
        }
        this.set(level, chunk, tomb.relative(side).relative(gate.getOpposite()).above(2), Blocks.COBWEB.defaultBlockState());
        BlockPos chest = tomb.relative(gate.getOpposite());
        if (chunk.isInside(chest)) {
            level.setBlock(chest, GraveyardBlocks.GHOST_CHEST.defaultBlockState().setValue(ChestBlock.FACING, gate), 2);
            RandomizableContainer.setBlockEntityLootTable(level, DragonLair.random(this.seed, chest.getX(), chest.getY(), chest.getZ(), THING), chest, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/graveyard")));
        }
    }

    // ---------------------------------------------------------------- a ilha

    /** Um morro de pedra que sobe do fundo e mal passa da água. */
    private void island(WorldGenLevel level, int x, int z) {
        double round = Math.sqrt(x * x + z * z) + Mth.sin((float) Mth.atan2(z, x) * 3.0F + this.seed % 5) * 1.2;
        int top = this.origin.getY() + (round < 6.0 ? 2 : round < 8.0 ? 1 : round < 9.5 ? 0 : -(int) ((round - 9.0) * 2.0));
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int wx = this.origin.getX() + x, wz = this.origin.getZ() + z;
        for (int y = top; y >= this.low - 3; y--) {
            BlockState there = level.getBlockState(pos.set(wx, y, wz));
            if (!there.isAir() && there.getFluidState().isEmpty() && !there.canBeReplaced()) return;
            level.setBlock(pos, this.any(ISLAND, wx, y, wz), 2);
        }
    }

    private void settleSirens(WorldGenLevel level, BoundingBox chunk) {
        int many = 1 + (int) (this.roll(0, 0, 0, OWNER) * 3.0F);
        for (int i = 0; i < many; i++) {
            double turn = Mth.TWO_PI * i / many;
            this.born(level, chunk, this.at((int) Math.round(Math.cos(turn) * 3.0), 3, (int) Math.round(Math.sin(turn) * 3.0)), Kind.byId("siren").type());
        }
    }

    // ---------------------------------------------------------------- a vila

    /** Caminhos de terra que saem do meio e dobram uma vez, com uma casa aqui e ali na beira. */
    private void village(WorldGenLevel level, BoundingBox chunk) {
        int roads = 5 + (int) (this.roll(0, 0, 0, PATH) * 4.0F);
        for (int road = 0; road < roads; road++) {
            Direction way = Direction.from2DDataValue(road % 4), bend = this.roll(road, 1, 0, PATH) < 0.5F ? way.getClockWise() : way.getCounterClockWise();
            int straight = 4 + (int) (this.roll(road, 2, 0, PATH) * 9.0F) + (road >= 4 ? 5 : 0), after = 5 + (int) (this.roll(road, 3, 0, PATH) * 9.0F);
            BlockPos at = this.origin;
            for (int step = 0; step < straight + after; step++) {
                Direction go = step < straight ? way : bend;
                at = at.relative(go);
                this.pave(level, chunk, at);
                if (step > 1 && step % 2 == 0 && this.roll(road, 4, step, HOUSE) < 0.25F) this.house(level, chunk, at.relative(this.roll(road, 5, step, HOUSE) < 0.5F ? go.getClockWise() : go.getCounterClockWise(), 1), road * 100 + step);
            }
        }
    }

    private static BlockPos ground(WorldGenLevel level, BlockPos pos) {
        return level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, pos).below();
    }

    private void pave(WorldGenLevel level, BoundingBox chunk, BlockPos column) {
        if (!chunk.isInside(column.atY(this.origin.getY()))) return;
        BlockPos ground = ground(level, column);
        BlockState there = level.getBlockState(ground);
        if (!there.getFluidState().isEmpty()) level.setBlock(ground, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
        else if (there.is(BlockTags.DIRT) || there.is(Blocks.GRASS_BLOCK)) level.setBlock(ground, Blocks.DIRT_PATH.defaultBlockState(), 2);
    }

    private void house(WorldGenLevel level, BoundingBox chunk, BlockPos column, int number) {
        if (!chunk.isInside(column.atY(this.origin.getY()))) return;
        BlockPos ground = ground(level, column), door = ground.above();
        BlockState there = level.getBlockState(ground);
        if (!there.getFluidState().isEmpty() || !level.getBlockState(door).canBeReplaced() || there.is(Blocks.DIRT_PATH)) return;
        level.setBlock(ground, Blocks.COARSE_DIRT.defaultBlockState(), 2);
        level.setBlock(door, PixieBlocks.HOUSES.get((int) (this.roll(number, 6, 0, HOUSE) * PixieBlocks.HOUSES.size())).defaultBlockState().setValue(PixieBlocks.House.FACING, Direction.from2DDataValue(number % 4)), 2);
        this.born(level, chunk, door.above(), Kind.byId("pixie").type());
    }
}
