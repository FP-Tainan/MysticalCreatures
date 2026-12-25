package net.mysticalcreatures.world;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.small.Ribbit;
import net.mysticalcreatures.entity.small.Ribbit.Craft;
import net.mysticalcreatures.world.BeastLair.Home;

/**
 * A vila dos ribbits, com planta deste mod: uma praça de tábuas com a fogueira no meio, seis casas de cogumelão em volta, a horta e o
 * tanque de peixes, tudo num assoalho só, sobre estacas, porque o chão do brejo é meio terra e meio água. As contas são feitas de
 * frente para quem chega: {@code ahead} cresce para a escada da entrada.
 */
public final class SwampVillage extends StructurePiece {
    static StructurePieceType TYPE;
    private static final int UP = 9, CROP = 31, WALK = 32, GATE = 33, STAIRS = 16;
    /** Os raios: o da praça, o do assoalho da casa, o de dentro dela e o de fora da parede. */
    private static final double SQUARE = 6.3, DECK = 4.7, ROOM = 2.6, WALL = 3.6;
    /** O chapéu do cogumelão, camada por camada a partir da altura 4; a aba cai uma camada abaixo. */
    private static final double[] CAP = {4.9, 4.2, 3.0, 1.5};
    private static final double BRIM = 4.2, BRIM_END = 5.3;

    private record House(int ahead, int across, String cap, Craft craft) {
        double far(int a, int c) {
            return Math.hypot(a - this.ahead, c - this.across);
        }

        /** Quanto a coluna fica do lado da porta, que é o da praça. */
        double toDoor(int a, int c) {
            return -((a - this.ahead) * this.ahead + (c - this.across) * this.across) / Math.hypot(this.ahead, this.across);
        }

        /** Quanto ela fica fora da linha que vai da praça até o meio da casa. */
        double offLine(int a, int c) {
            return Math.abs(a * this.across - c * this.ahead) / Math.hypot(this.ahead, this.across);
        }

        /** Os três cantos do fundo onde vão os móveis. */
        int[][] slots() {
            int a = Integer.signum(this.ahead), c = Integer.signum(this.across);
            if (a != 0 && c != 0) return new int[][] {{2 * a, c}, {a, 2 * c}, {2 * a, 0}};
            return new int[][] {{2 * a, 2 * c}, {2 * a + c, 2 * c + a}, {2 * a - c, 2 * c - a}};
        }
    }

    private static final List<House> HOUSES = List.of(new House(-15, 0, "brown_toadstool", Craft.FISHERMAN), new House(0, 15, "red_toadstool", Craft.MERCHANT),
            new House(0, -15, "brown_toadstool", Craft.SORCERER), new House(-11, 11, "red_toadstool", Craft.NITWIT), new House(-11, -11, "brown_toadstool", Craft.NITWIT),
            new House(11, -11, "red_toadstool", Craft.GARDENER));
    /** A horta fica no lugar da sétima casa. */
    private static final House GARDEN = new House(11, 11, "", Craft.GARDENER);

    private final BlockPos origin;
    private final int low;
    private final long seed;
    private final Direction gate, side;

    public SwampVillage(BlockPos origin, int low, long seed) {
        super(TYPE, 0, new BoundingBox(origin.getX() - Home.SWAMP_VILLAGE.radius, Math.min(low, origin.getY()) - Home.SWAMP_VILLAGE.deep, origin.getZ() - Home.SWAMP_VILLAGE.radius,
                origin.getX() + Home.SWAMP_VILLAGE.radius, origin.getY() + UP, origin.getZ() + Home.SWAMP_VILLAGE.radius));
        this.origin = origin;
        this.low = low;
        this.seed = seed;
        this.gate = Direction.from2DDataValue((int) (DragonLair.roll(seed, 0, 0, 0, GATE) * 4.0F));
        this.side = this.gate.getClockWise();
    }

    public SwampVillage(CompoundTag tag) {
        this(tag.read("Origin", BlockPos.CODEC).orElse(BlockPos.ZERO), tag.getIntOr("Low", 0), tag.getLongOr("Seed", 0L));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.store("Origin", BlockPos.CODEC, this.origin);
        tag.putInt("Low", this.low);
        tag.putLong("Seed", this.seed);
    }

    private BlockPos at(int ahead, int across, int up) {
        return this.origin.relative(this.gate, ahead).relative(this.side, across).above(up);
    }

    private float roll(BlockPos pos, int salt) {
        return DragonLair.roll(this.seed, pos.getX(), pos.getY(), pos.getZ(), salt);
    }

    private static BlockState own(String id) {
        return BuiltInRegistries.BLOCK.getValue(MysticalCreatures.id(id)).defaultBlockState();
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        int radius = Home.SWAMP_VILLAGE.radius;
        for (int ahead = -radius; ahead <= radius; ahead++) {
            for (int across = -radius; across <= radius; across++) {
                if (chunk.isInside(this.at(ahead, across, 0))) this.column(level, ahead, across);
            }
        }
        this.square(level, chunk);
        for (House house : HOUSES) this.furnish(level, chunk, house);
        this.tank(level, chunk);
        // os quatro da banda, dois na praça; o segundo jardineiro cuida da horta
        this.born(level, chunk, this.at(2, 0, 0), Craft.NITWIT);
        this.born(level, chunk, this.at(-2, 0, 0), Craft.NITWIT);
        this.born(level, chunk, this.at(GARDEN.ahead - 4, GARDEN.across - 4, 0), Craft.GARDENER);
    }

    private void set(WorldGenLevel level, BoundingBox chunk, BlockPos pos, BlockState state) {
        if (chunk.isInside(pos)) level.setBlock(pos, state, 2);
    }

    // ---------------------------------------------------------------- o assoalho e as casas

    private static boolean onPath(House house, int ahead, int across) {
        double reach = Math.hypot(ahead, across);
        return house.offLine(ahead, across) <= 1.2 && house.toDoor(ahead, across) >= 0.0 && reach <= Math.hypot(house.ahead, house.across);
    }

    private static int inGarden(int ahead, int across) {
        return Math.max(Math.abs(ahead - GARDEN.ahead), Math.abs(across - GARDEN.across));
    }

    private void column(WorldGenLevel level, int ahead, int across) {
        if (Math.abs(across) <= 1 && ahead > STAIRS) {
            this.stairs(level, ahead, across);
            return;
        }
        House near = null;
        for (House house : HOUSES) if (house.far(ahead, across) <= BRIM_END) near = house;
        int garden = inGarden(ahead, across);
        boolean deck = Math.hypot(ahead, across) <= SQUARE || near != null && near.far(ahead, across) <= DECK || garden <= 4 || Math.abs(across) <= 1 && ahead > 0 || onPath(GARDEN, ahead, across);
        for (House house : HOUSES) deck |= onPath(house, ahead, across);
        if (deck) {
            this.floor(level, ahead, across, garden);
            for (int y = garden <= 3 ? 1 : 0; y < 4; y++) level.setBlock(this.at(ahead, across, y), Blocks.AIR.defaultBlockState(), 2);
        }
        if (near != null) this.toadstool(level, near, ahead, across);
    }

    /** A escada desce um degrau por bloco até encostar no chão. */
    private void stairs(WorldGenLevel level, int ahead, int across) {
        BlockPos step = this.at(ahead, across, STAIRS - ahead - 1);
        if (!level.getBlockState(step).canBeReplaced()) return;
        level.setBlock(step, own("mossy_oak_planks"), 2);
    }

    private void floor(WorldGenLevel level, int ahead, int across, int garden) {
        BlockPos top = this.at(ahead, across, -1), under = top.below();
        boolean bed = garden <= 3;
        level.setBlock(top, bed ? (garden == 0 ? Blocks.WATER.defaultBlockState() : Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7))
                : this.roll(top, WALK) < 0.2F ? Blocks.OAK_PLANKS.defaultBlockState() : own("mossy_oak_planks"), 2);
        if (bed) {
            // a terra da horta tem fundo, para a água não pingar no brejo
            level.setBlock(under, own("mossy_oak_planks"), 2);
            if (garden > 0) {
                CropBlock crop = (CropBlock) (across < GARDEN.across ? Blocks.CARROTS : Blocks.BEETROOTS);
                level.setBlock(this.at(ahead, across, 0), crop.getStateForAge((int) (this.roll(top, CROP) * (crop.getMaxAge() + 1))), 2);
            } else {
                level.setBlock(this.at(ahead, across, 0), own("pink_waterlily"), 2);
            }
        }
        if (Math.floorMod(ahead, 4) == 0 && Math.floorMod(across, 4) == 0) {
            for (BlockPos post = under; post.getY() >= this.low - 3 && (post.equals(under) && bed || level.getBlockState(post).canBeReplaced()); post = post.below()) {
                if (!bed || !post.equals(under)) level.setBlock(post, Blocks.MANGROVE_LOG.defaultBlockState(), 2);
            }
        } else if (!bed && level.getBlockState(under).canBeReplaced() && !level.getBlockState(under.below()).canBeReplaced()) {
            level.setBlock(under, Blocks.MUD.defaultBlockState(), 2);
        }
    }

    private static boolean capped(House house, int ahead, int across, int y) {
        double far = house.far(ahead, across);
        return y == 3 ? far > BRIM && far <= BRIM_END : y >= 4 && y < 4 + CAP.length && far <= CAP[y - 4];
    }

    private void toadstool(WorldGenLevel level, House house, int ahead, int across) {
        double far = house.far(ahead, across);
        for (int y = 0; y < 4 && far < WALL; y++) {
            boolean wall = far >= ROOM, door = house.toDoor(ahead, across) > 0.0 && house.offLine(ahead, across) <= 0.75 && y < 2;
            if (!wall || door) continue;
            boolean window = y == 1 && Math.abs(house.toDoor(ahead, across)) < 0.6;
            level.setBlock(this.at(ahead, across, y), window ? Blocks.STAINED_GLASS.pick(DyeColor.YELLOW).defaultBlockState() : own("toadstool_stem"), 2);
        }
        for (int y = 3; y < 4 + CAP.length; y++) {
            if (!capped(house, ahead, across, y)) continue;
            // por baixo e por dentro aparecem as lamelas
            BlockState cap = own(house.cap).setValue(HugeMushroomBlock.DOWN, false).setValue(HugeMushroomBlock.UP, !capped(house, ahead, across, y + 1));
            for (Direction to : Direction.Plane.HORIZONTAL) {
                int a = ahead + this.along(to, this.gate), c = across + this.along(to, this.side);
                cap = cap.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(to), !capped(house, a, c, y) && house.far(a, c) > far);
            }
            level.setBlock(this.at(ahead, across, y), cap, 2);
        }
    }

    private int along(Direction to, Direction axis) {
        return to == axis ? 1 : to == axis.getOpposite() ? -1 : 0;
    }

    // ---------------------------------------------------------------- o que há nelas

    private void square(WorldGenLevel level, BoundingBox chunk) {
        this.set(level, chunk, this.at(0, 0, 0), Blocks.CAMPFIRE.defaultBlockState());
        for (int one = -1; one <= 1; one += 2) {
            for (int two = -1; two <= 1; two += 2) {
                this.set(level, chunk, this.at(3 * one, 2 * two, 0), own("toadstool_stem"));
                this.set(level, chunk, this.at(two, 4 * one, 0), own(one == two ? "red_toadstool" : "brown_toadstool"));
                for (int y = 0; y < 2; y++) this.set(level, chunk, this.at(5 * one, 3 * two, y), Blocks.MANGROVE_FENCE.defaultBlockState());
                this.set(level, chunk, this.at(5 * one, 3 * two, 2), own("swamp_lantern"));
            }
            for (int y = 0; y < 2; y++) this.set(level, chunk, this.at(STAIRS, 2 * one, y - 1), Blocks.MANGROVE_FENCE.defaultBlockState());
            this.set(level, chunk, this.at(STAIRS, 2 * one, 1), own("swamp_lantern"));
        }
    }

    private void furnish(WorldGenLevel level, BoundingBox chunk, House house) {
        this.set(level, chunk, this.at(house.ahead, house.across, 3), own("swamp_lantern").setValue(LanternBlock.HANGING, true));
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
        BlockState[] things = switch (house.craft) {
            case FISHERMAN -> new BlockState[] {null, barrel, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3)};
            case MERCHANT -> new BlockState[] {null, barrel, own("potted_light_pink_waterlily")};
            case SORCERER -> new BlockState[] {null, Blocks.BREWING_STAND.defaultBlockState(), Blocks.BOOKSHELF.defaultBlockState()};
            case GARDENER -> new BlockState[] {Blocks.COMPOSTER.defaultBlockState(), barrel, own("potted_yellow_waterlily")};
            case NITWIT -> new BlockState[] {Blocks.NOTE_BLOCK.defaultBlockState(), Blocks.HAY_BLOCK.defaultBlockState(), Blocks.MOSS_CARPET.defaultBlockState()};
        };
        int[][] slots = house.slots();
        for (int i = 0; i < slots.length; i++) {
            BlockPos pos = this.at(house.ahead + slots[i][0], house.across + slots[i][1], 0);
            if (things[i] != null) this.set(level, chunk, pos, things[i]);
            else this.chest(level, chunk, pos, house);
        }
        this.born(level, chunk, this.at(house.ahead, house.across, 0), house.craft);
    }

    /** O tanque de peixes, embutido no assoalho do fundo, onde o pescador pesca mesmo longe do brejo. */
    private void tank(WorldGenLevel level, BoundingBox chunk) {
        for (int ahead = -22; ahead <= -19; ahead++) {
            for (int across = -3; across <= 3; across++) {
                if (HOUSES.getFirst().far(ahead, across) <= DECK) continue;
                boolean water = ahead == -21 && Math.abs(across) <= 2;
                this.set(level, chunk, this.at(ahead, across, -2), own("mossy_oak_planks"));
                this.set(level, chunk, this.at(ahead, across, -1), water ? Blocks.WATER.defaultBlockState() : own("mossy_oak_planks"));
                for (int y = 0; y < 3; y++) if (!capped(HOUSES.getFirst(), ahead, across, y)) this.set(level, chunk, this.at(ahead, across, y), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private void chest(WorldGenLevel level, BoundingBox chunk, BlockPos pos, House house) {
        if (!chunk.isInside(pos)) return;
        Direction facing = house.ahead != 0 ? house.ahead > 0 ? this.gate.getOpposite() : this.gate : house.across > 0 ? this.side.getOpposite() : this.side;
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
        RandomizableContainer.setBlockEntityLootTable(level, DragonLair.random(this.seed, pos.getX(), pos.getY(), pos.getZ(), CROP), pos,
                ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/swamp_village_" + house.craft.name().toLowerCase(java.util.Locale.ROOT))));
    }

    private void born(WorldGenLevel level, BoundingBox chunk, BlockPos pos, Craft craft) {
        if (!chunk.isInside(pos) || !(net.mysticalcreatures.Kind.byId("ribbit").type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Ribbit ribbit)) return;
        float yaw = this.gate.toYRot();
        ribbit.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        ribbit.yBodyRot = ribbit.yHeadRot = yaw;
        ribbit.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        ribbit.setCraft(craft);
        ribbit.setPersistenceRequired();
        ribbit.setHome(ribbit.position());
        level.addFreshEntity(ribbit);
    }
}
