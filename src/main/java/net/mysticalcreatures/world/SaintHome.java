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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.SaintEggs;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.saint.Breed;
import net.mysticalcreatures.world.BeastLair.Home;

/**
 * As moradas do Saint's Dragons, com planta deste mod: a cratera do Ignivorus, o lamaçal do Varasuchus e a casa da Ivy. As
 * contas são feitas de frente para quem chega: {@code ahead} cresce para a entrada.
 */
public final class SaintHome extends StructurePiece {
    static StructurePieceType TYPE;
    private static final int UP = 14, WALL = 21, FLOOR = 22, THING = 23, OWNER = 24;
    /** Uma em cada tantas moradas de dragão tem um ovo no ninho. */
    private static final float EGG = 0.4F;
    private static final Block[] BURNT = {Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF},
            // no miolo, só o que não segura muda de mangue: as árvores nascem depois e tomariam a poça
            MIRE = {Blocks.PACKED_MUD, Blocks.PACKED_MUD, Blocks.PACKED_MUD, Blocks.GRAVEL}, SHORE = {Blocks.MUD, Blocks.MUD, Blocks.PACKED_MUD, Blocks.COARSE_DIRT, Blocks.MOSS_BLOCK};

    private final Home home;
    private final BlockPos origin;
    private final int low;
    private final long seed;
    private final Direction gate, side;

    public SaintHome(Home home, BlockPos origin, int low, long seed) {
        super(TYPE, 0, new BoundingBox(origin.getX() - home.radius, Math.min(low, origin.getY()) - home.deep, origin.getZ() - home.radius, origin.getX() + home.radius, origin.getY() + UP, origin.getZ() + home.radius));
        this.home = home;
        this.origin = origin;
        this.low = low;
        this.seed = seed;
        this.gate = Direction.from2DDataValue((int) (DragonLair.roll(seed, 0, 0, 0, OWNER) * 4.0F));
        this.side = this.gate.getClockWise();
    }

    public SaintHome(CompoundTag tag) {
        this(tag.read("Home", Home.CODEC).orElse(Home.IVY_HOUSE), tag.read("Origin", BlockPos.CODEC).orElse(BlockPos.ZERO), tag.getIntOr("Low", 0), tag.getLongOr("Seed", 0L));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.store("Home", Home.CODEC, this.home);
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

    private BlockState any(Block[] blocks, BlockPos pos) {
        return blocks[(int) (this.roll(pos, WALL) * blocks.length)].defaultBlockState();
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        for (int ahead = -this.home.radius; ahead <= this.home.radius; ahead++) {
            for (int across = -this.home.radius; across <= this.home.radius; across++) {
                if (!chunk.isInside(this.at(ahead, across, 0))) continue;
                switch (this.home) {
                    case IGNIVORUS_ROOST -> this.crater(level, ahead, across);
                    case VARASUCHUS_ROOST -> this.wallow(level, ahead, across);
                    default -> this.cabin(level, ahead, across);
                }
            }
        }
        switch (this.home) {
            case IGNIVORUS_ROOST -> this.nest(level, chunk, Breed.IGNIVORUS, 11, Blocks.MAGMA_BLOCK, "ignivorus_roost");
            case VARASUCHUS_ROOST -> this.nest(level, chunk, Breed.VARASUCHUS, 9, Blocks.PACKED_MUD, "varasuchus_roost");
            default -> this.furnish(level, chunk);
        }
    }

    private void set(WorldGenLevel level, BoundingBox chunk, BlockPos pos, BlockState state) {
        if (chunk.isInside(pos)) level.setBlock(pos, state, 2);
    }

    /** O alicerce de uma coluna, do chão mais baixo até um bloco debaixo do piso. */
    private void prop(WorldGenLevel level, int ahead, int across, Block[] blocks) {
        for (int y = Math.min(this.low, this.origin.getY()) - 3 - this.origin.getY(); y < -1; y++) {
            BlockPos pos = this.at(ahead, across, y);
            if (level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, this.any(blocks, pos), 2);
        }
    }

    // ---------------------------------------------------------------- os ninhos

    /** Uma cova rasa de pedra queimada, com lascas de basalto na borda, magma nas rachaduras e a frente aberta. */
    private void crater(WorldGenLevel level, int ahead, int across) {
        BlockPos ground = this.at(ahead, across, -1);
        double round = Math.sqrt(ahead * ahead + across * across) + Mth.sin((float) Mth.atan2(across, ahead) * 7.0F + this.seed % 9) * 0.8;
        if (round > 17.0) return;
        this.prop(level, ahead, across, BURNT);
        float roll = this.roll(ground, FLOOR);
        boolean crack = Math.abs(Mth.sin((float) Mth.atan2(across, ahead) * 5.0F + (float) round * 0.35F)) < 0.12F && round > 4.0;
        level.setBlock(ground, round > 15.0 && roll < 0.45F ? level.getBlockState(ground) : crack ? Blocks.MAGMA_BLOCK.defaultBlockState() : roll < 0.12F ? Blocks.GRAVEL.defaultBlockState() : this.any(BURNT, ground), 2);
        // a borda sobe em lascas; a frente fica aberta para o dono passar
        boolean open = ahead > 0 && Math.abs(across) < 7;
        int spike = open || round < 13.0 || round > 15.6 ? 0 : (int) (this.roll(ground, THING) * 1.35F * (1.0 + 3.6 * Math.abs(Mth.sin((float) Mth.atan2(across, ahead) * 6.0F))));
        for (int y = 0; y <= UP; y++) {
            BlockPos pos = ground.above(y + 1);
            if (y < spike) level.setBlock(pos, y == spike - 1 && spike > 2 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState(), 2);
            else if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Um lamaçal com uma poça no meio, raízes de mangue em volta e capim na beira. */
    private void wallow(WorldGenLevel level, int ahead, int across) {
        BlockPos ground = this.at(ahead, across, -1);
        double round = Math.sqrt(ahead * ahead + across * across) + Mth.sin((float) Mth.atan2(across, ahead) * 4.0F + this.seed % 5) * 1.1;
        if (round > 13.0) return;
        this.prop(level, ahead, across, MIRE);
        boolean pool = round < 6.5;
        if (pool) level.setBlock(ground.below(), Blocks.GRAVEL.defaultBlockState(), 2);
        else if (level.getBlockState(ground.below()).canBeReplaced()) level.setBlock(ground.below(), Blocks.PACKED_MUD.defaultBlockState(), 2);
        level.setBlock(ground, pool ? Blocks.WATER.defaultBlockState() : this.any(round > 11.0 ? SHORE : MIRE, ground), 2);
        float roll = this.roll(ground, THING);
        // as raízes ficam nos lados e atrás
        int root = !pool && round > 10.5 && !(ahead > 0 && Math.abs(across) < 6) && roll < 0.16F ? 1 + (int) (roll * 25.0F) : 0;
        for (int y = 0; y <= UP; y++) {
            BlockPos pos = ground.above(y + 1);
            if (y < root) level.setBlock(pos, (y == root - 1 ? Blocks.MANGROVE_ROOTS : Blocks.MUDDY_MANGROVE_ROOTS).defaultBlockState(), 2);
            else if (y == 0 && root == 0 && !pool && round > 9.0 && roll > 0.8F && level.getBlockState(ground).is(Blocks.MOSS_BLOCK)) level.setBlock(pos, Blocks.SHORT_GRASS.defaultBlockState(), 2);
            else if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** O ninho no fundo, com ovo ou sem ele, o baú de quem não voltou, uma carcaça e o dono no meio. */
    private void nest(WorldGenLevel level, BoundingBox chunk, Breed breed, int back, Block rim, String table) {
        for (int ahead = -2; ahead <= 2; ahead++) {
            for (int across = -2; across <= 2; across++) {
                int wide = ahead * ahead + across * across;
                if (wide > 5) continue;
                BlockPos pos = this.at(ahead - back, across, 0);
                this.set(level, chunk, pos.below(), (wide <= 1 ? Blocks.BONE_BLOCK : rim).defaultBlockState());
                this.set(level, chunk, pos, wide > 1 ? this.roll(pos, FLOOR) < 0.7F ? Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, across * across > ahead * ahead ? this.gate.getAxis() : this.side.getAxis()) : Blocks.AIR.defaultBlockState()
                        : Blocks.AIR.defaultBlockState());
            }
        }
        if (this.roll(this.origin, THING) < EGG) this.set(level, chunk, this.at(-back, 0, 0), SaintEggs.EGGS.get(breed).defaultBlockState());
        this.chest(level, chunk, this.at(-back + 1, 5, 0), this.gate, table);
        // a carcaça de quem serviu de jantar: a espinha e três pares de costelas
        for (int rib = 0; rib < 5; rib++) {
            BlockPos spine = this.at(back - 7 + rib, -back + 2, 0);
            this.set(level, chunk, spine, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, this.gate.getAxis()));
            if (rib % 2 != 0) continue;
            for (int turn = -1; turn <= 1; turn += 2) {
                this.set(level, chunk, spine.relative(this.side, turn * 2), Blocks.BONE_BLOCK.defaultBlockState());
                if (this.roll(spine, WALL + turn) < 0.7F) this.set(level, chunk, spine.relative(this.side, turn * 2).above(), Blocks.BONE_BLOCK.defaultBlockState());
            }
        }
        this.born(level, chunk, this.origin, breed.id);
    }

    // ---------------------------------------------------------------- a casa da Ivy

    /** Uma coluna da casa: alicerce de pedra, paredes de abeto com vigas escuras e telhado de duas águas. */
    private void cabin(WorldGenLevel level, int ahead, int across) {
        int deep = Math.abs(ahead), wide = Math.abs(across);
        BlockState air = Blocks.AIR.defaultBlockState();
        if (deep > 5 || wide > 6) {
            this.garden(level, ahead, across);
            return;
        }
        boolean wall = deep == 4 && wide <= 5 || wide == 5 && deep <= 4, corner = deep == 4 && wide == 5, inside = deep < 4 && wide < 5;
        this.prop(level, ahead, across, new Block[] {Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE});
        BlockPos ground = this.at(ahead, across, -1);
        level.setBlock(ground, wall || inside ? inside ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        int roof = 8 - deep;
        for (int y = 0; y <= UP - 1; y++) {
            BlockPos pos = this.at(ahead, across, y);
            BlockState state = air;
            if (wide <= 6 && y == roof) {
                state = deep == 0 ? Blocks.DARK_OAK_SLAB.defaultBlockState() : Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, ahead > 0 ? this.gate.getOpposite() : this.gate);
            } else if (y == roof - 1 && deep < 5 && (wide == 5 || wide < 5 && deep > 0 && y >= 4)) state = Blocks.DARK_OAK_PLANKS.defaultBlockState();
            else if (corner && y < roof) state = Blocks.DARK_OAK_LOG.defaultBlockState();
            else if (wall && y < roof) {
                boolean door = ahead == 4 && across == 0 && y <= 1, window = y == 1 || y == 2;
                if (door) state = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, this.gate.getOpposite()).setValue(DoorBlock.HALF, y == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
                else if (window && (deep == 4 && wide >= 2 && wide <= 3 || wide == 5 && deep == 2)) state = this.pane(deep == 4);
                else if (y == 3 && deep == 4) state = Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, this.side.getAxis());
                else state = y == 0 ? this.any(new Block[] {Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE}, pos) : Blocks.SPRUCE_PLANKS.defaultBlockState();
            }
            level.setBlock(pos, state, 2);
        }
    }

    private BlockState pane(boolean front) {
        boolean east = front == (this.side.getAxis() == Direction.Axis.X);
        return Blocks.GLASS_PANE.defaultBlockState().setValue(IronBarsBlock.EAST, east).setValue(IronBarsBlock.WEST, east).setValue(IronBarsBlock.NORTH, !east).setValue(IronBarsBlock.SOUTH, !east);
    }

    /** O terreno em volta, aplainado: o caminho até a porta e flores vermelhas e brancas. */
    private void garden(WorldGenLevel level, int ahead, int across) {
        if (ahead * ahead + across * across > 80) return;
        this.prop(level, ahead, across, new Block[] {Blocks.DIRT});
        BlockPos ground = this.at(ahead, across, -1);
        boolean path = ahead > 0 && Math.abs(across) <= 1;
        level.setBlock(ground, (path ? this.roll(ground, FLOOR) < 0.7F ? Blocks.DIRT_PATH : Blocks.GRAVEL : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
        for (int y = 1; y <= UP; y++) level.setBlock(ground.above(y), Blocks.AIR.defaultBlockState(), 2);
        float roll = this.roll(ground, THING);
        if (!path && roll < 0.3F) level.setBlock(ground.above(), (roll < 0.06F ? Blocks.POPPY : roll < 0.1F ? Blocks.LILY_OF_THE_VALLEY : Blocks.SHORT_GRASS).defaultBlockState(), 2);
    }

    /** O que há dentro: a cama e os livros de um lado, a forja e o balcão do outro, a vitrola, o baú e a dona. */
    private void furnish(WorldGenLevel level, BoundingBox chunk) {
        Direction in = this.gate.getOpposite();
        // a chaminé, da fornalha até passar do telhado
        this.set(level, chunk, this.at(-3, -4, 0), Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, this.gate));
        for (int y = 1; y <= 7; y++) this.set(level, chunk, this.at(-3, -4, y), Blocks.BRICKS.defaultBlockState());
        this.set(level, chunk, this.at(-3, -4, 8), Blocks.CAMPFIRE.defaultBlockState());
        this.set(level, chunk, this.at(-3, -3, 0), Blocks.SMITHING_TABLE.defaultBlockState());
        this.set(level, chunk, this.at(-3, -2, 0), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        this.set(level, chunk, this.at(-3, -2, 1), Blocks.POTTED_POPPY.defaultBlockState());
        // o balcão, com a tábua que levanta
        this.set(level, chunk, this.at(0, -4, 0), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        this.set(level, chunk, this.at(0, -3, 0), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        this.set(level, chunk, this.at(0, -2, 0), Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
        this.chest(level, chunk, this.at(-3, 0, 0), this.gate, "ivy_house");
        // a cama, encostada na parede do fundo
        this.set(level, chunk, this.at(-3, 4, 0), Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, in).setValue(BedBlock.PART, BedPart.HEAD));
        this.set(level, chunk, this.at(-2, 4, 0), Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, in).setValue(BedBlock.PART, BedPart.FOOT));
        for (int y = 0; y <= 2; y++) for (int across = 2; across <= 3; across++) this.set(level, chunk, this.at(-3, across, y), Blocks.BOOKSHELF.defaultBlockState());
        this.set(level, chunk, this.at(3, 4, 0), Blocks.JUKEBOX.defaultBlockState());
        this.set(level, chunk, this.at(3, -4, 0), Blocks.CRAFTING_TABLE.defaultBlockState());
        for (int ahead = 0; ahead <= 1; ahead++) for (int across = 0; across <= 2; across++) this.set(level, chunk, this.at(ahead, across, 0), Blocks.CARPET.pick(across == 1 ? DyeColor.BLACK : DyeColor.RED).defaultBlockState());
        for (int turn = -1; turn <= 1; turn += 2) {
            for (int y = 5; y <= 6; y++) this.set(level, chunk, this.at(0, turn * 3, y), Blocks.IRON_CHAIN.defaultBlockState());
            this.set(level, chunk, this.at(0, turn * 3, 7), Blocks.DARK_OAK_PLANKS.defaultBlockState());
            this.set(level, chunk, this.at(0, turn * 3, 4), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            // as lanternas da entrada
            this.set(level, chunk, this.at(7, turn * 2, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
            this.set(level, chunk, this.at(7, turn * 2, 1), Blocks.LANTERN.defaultBlockState());
        }
        this.born(level, chunk, this.at(1, -1, 0), "ivy");
    }

    // ---------------------------------------------------------------- quem mora e o que guarda

    private void chest(WorldGenLevel level, BoundingBox chunk, BlockPos pos, Direction facing, String table) {
        if (!chunk.isInside(pos)) return;
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
        RandomizableContainer.setBlockEntityLootTable(level, DragonLair.random(this.seed, pos.getX(), pos.getY(), pos.getZ(), THING), pos, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/" + table)));
    }

    private void born(WorldGenLevel level, BoundingBox chunk, BlockPos pos, String id) {
        if (!chunk.isInside(pos) || !(Kind.byId(id).type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Mob mob)) return;
        float yaw = this.gate.toYRot();
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        mob.yBodyRot = mob.yHeadRot = yaw;
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        mob.setPersistenceRequired();
        if (mob instanceof Creature creature) creature.setHome(mob.position());
        level.addFreshEntity(mob);
    }
}
