package net.mysticalcreatures.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.DreadKnight;

/**
 * O mausoléu do pavor: uma nave de ardósia e gelo azul, com telhado de duas águas, seis túmulos e um estrado no fundo, onde a
 * rainha dorme. A planta é deste mod. As contas são feitas de frente para quem entra: {@code ahead} cresce para o portão.
 */
public final class Mausoleum extends StructurePiece {
    static StructurePieceType TYPE;
    static final int LONG = 11, WIDE = 8, HIGH = 8;
    private static final int UP = HIGH + 6, WALL = 11, OWNER = 12;
    private static final Block[] BRICK = {Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.PACKED_ICE};

    private final BlockPos origin;
    private final int low;
    private final long seed;
    /** Para que lado fica o portão. */
    private final Direction gate, side;

    public Mausoleum(BlockPos origin, int low, long seed) {
        super(TYPE, 0, new BoundingBox(origin.getX() - LONG - 4, Math.min(low, origin.getY()) - 4, origin.getZ() - LONG - 4, origin.getX() + LONG + 4, origin.getY() + UP, origin.getZ() + LONG + 4));
        this.origin = origin;
        this.low = low;
        this.seed = seed;
        this.gate = Direction.from2DDataValue((int) (DragonLair.roll(seed, 0, 0, 0, OWNER) * 4.0F));
        this.side = this.gate.getClockWise();
    }

    public Mausoleum(CompoundTag tag) {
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

    private BlockState brick(BlockPos pos) {
        return BRICK[(int) (DragonLair.roll(this.seed, pos.getX(), pos.getY(), pos.getZ(), WALL) * BRICK.length)].defaultBlockState();
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        for (int ahead = -LONG; ahead <= LONG; ahead++) {
            for (int across = -WIDE; across <= WIDE; across++) {
                if (chunk.isInside(this.at(ahead, across, 0))) this.column(level, ahead, across);
            }
        }
        this.furnish(level, chunk);
        this.people(level, chunk);
    }

    /** Uma coluna da nave, do alicerce ao telhado. */
    private void column(WorldGenLevel level, int ahead, int across) {
        int wide = Math.abs(across), roof = HIGH + 1 + (WIDE - wide) / 2;
        boolean end = Math.abs(ahead) == LONG, wall = end || wide == WIDE, buttress = wall && (end ? wide % 4 == 0 : Math.abs(ahead) % 4 == 3);
        for (int y = Math.min(this.low, this.origin.getY()) - 3 - this.origin.getY(); y < 0; y++) {
            BlockPos pos = this.at(ahead, across, y);
            if (y == -1) level.setBlock(pos, (wall ? this.brick(pos) : wide <= 1 ? Blocks.BLUE_ICE.defaultBlockState() : wide == 2 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState()), 2);
            else if (level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, this.brick(pos), 2);
        }
        for (int y = 0; y <= UP; y++) {
            BlockPos pos = this.at(ahead, across, y);
            BlockState state = Blocks.AIR.defaultBlockState();
            if (y > roof) state = y == roof + 1 && wide > 0 ? Blocks.SNOW.defaultBlockState() : state;
            else if (y == roof) state = Blocks.DEEPSLATE_TILES.defaultBlockState();
            else if (wall && !(ahead == LONG && (wide <= 1 && y <= 4 || wide == 2 && y <= 3))) {
                boolean window = !buttress && y >= 3 && y <= 6 && (end ? wide == 6 : Math.abs(ahead) % 4 == 1);
                state = buttress && y < HIGH ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : window ? Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState() : this.brick(pos);
            } else if (this.isPillar(ahead, wide)) state = y == 0 || y >= HIGH ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            level.setBlock(pos, state, 2);
        }
    }

    private boolean isPillar(int ahead, int wide) {
        return wide == 4 && (ahead == -5 || ahead == -1 || ahead == 3 || ahead == 7);
    }

    private void set(WorldGenLevel level, BoundingBox chunk, BlockPos pos, BlockState state) {
        if (chunk.isInside(pos)) level.setBlock(pos, state, 2);
    }

    private void furnish(WorldGenLevel level, BoundingBox chunk) {
        // o estrado, com um degrau na frente, e o espaldar de gelo
        for (int across = -3; across <= 3; across++) {
            for (int ahead = -LONG + 1; ahead <= -LONG + 4; ahead++) this.set(level, chunk, this.at(ahead, across, 0), (Math.abs(across) == 3 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
            this.set(level, chunk, this.at(-LONG + 5, across, 0), Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, this.gate.getOpposite()));
        }
        for (int across = -1; across <= 1; across++) {
            for (int y = 1; y <= (across == 0 ? 5 : 4); y++) this.set(level, chunk, this.at(-LONG + 1, across, y), Blocks.BLUE_ICE.defaultBlockState());
        }
        for (int turn = -1; turn <= 1; turn += 2) {
            this.set(level, chunk, this.at(-LONG + 3, turn * 3, 1), Blocks.SOUL_LANTERN.defaultBlockState());
            // as luzes penduradas entre as colunas
            for (int ahead = -5; ahead <= 7; ahead += 4) {
                for (int y = HIGH - 1; y <= HIGH + 2; y++) this.set(level, chunk, this.at(ahead, turn * 3, y), y == HIGH - 1 ? Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : Blocks.IRON_CHAIN.defaultBlockState());
            }
            // três túmulos de cada lado; o do fundo guarda o que enterraram com o morto
            for (int ahead = -7; ahead <= 5; ahead += 6) {
                for (int length = 0; length < 3; length++) {
                    BlockPos tomb = this.at(ahead + length, turn * 6, 0);
                    this.set(level, chunk, tomb, Blocks.DEEPSLATE.defaultBlockState().setValue(RotatedPillarBlock.AXIS, this.gate.getAxis()));
                    this.set(level, chunk, tomb.above(), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
                }
                if (ahead == -7) this.chest(level, chunk, this.at(ahead + 1, turn * 6, 0));
            }
        }
    }

    private void chest(WorldGenLevel level, BoundingBox chunk, BlockPos pos) {
        if (!chunk.isInside(pos)) return;
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, this.gate), 2);
        RandomizableContainer.setBlockEntityLootTable(level, DragonLair.random(this.seed, pos.getX(), pos.getY(), pos.getZ(), WALL), pos, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/mausoleum")));
    }

    /** A rainha dorme no estrado; o lich a guarda, e os outros guardam o lich. */
    private void people(WorldGenLevel level, BoundingBox chunk) {
        this.born(level, chunk, this.at(-LONG + 2, 0, 1), "dread_queen");
        this.born(level, chunk, this.at(-3, 0, 0), "dread_lich");
        for (int turn = -1; turn <= 1; turn += 2) {
            this.born(level, chunk, this.at(LONG - 2, turn * 3, 0), "dread_knight");
            this.born(level, chunk, this.at(1, turn * 4, 0), "dread_thrall");
            this.born(level, chunk, this.at(5, turn * 4, 0), "dread_thrall");
            this.born(level, chunk, this.at(-3, turn * 5, 0), "dread_ghoul");
            this.born(level, chunk, this.at(LONG - 4, turn, 0), "dread_beast");
        }
        this.born(level, chunk, this.at(3, 0, 0), "dread_scuttler");
    }

    private void born(WorldGenLevel level, BoundingBox chunk, BlockPos pos, String id) {
        if (!chunk.isInside(pos) || !(Kind.byId(id).type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Mob mob)) return;
        // de frente para quem entra
        float yaw = this.gate.toYRot();
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        mob.yBodyRot = mob.yHeadRot = yaw;
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        mob.setPersistenceRequired();
        if (mob instanceof Creature creature) creature.setHome(mob.position());
        // um dos cavaleiros já está montado
        if (mob instanceof DreadKnight knight && DragonLair.roll(this.seed, pos.getX(), 1, pos.getZ(), OWNER) < 0.5F) knight.saddleUp(level);
        level.addFreshEntity(mob);
    }
}
