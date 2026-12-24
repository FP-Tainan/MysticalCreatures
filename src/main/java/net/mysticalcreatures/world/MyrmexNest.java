package net.mysticalcreatures.world;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.MyrmexBlocks;
import net.mysticalcreatures.entity.ice.IceEntities;
import net.mysticalcreatures.entity.ice.Myrmex;
import net.mysticalcreatures.entity.ice.MyrmexEgg;
import net.mysticalcreatures.entity.ice.MyrmexQueen;
import net.mysticalcreatures.entity.ice.Nest;

/**
 * O formigueiro: o salão da rainha no fundo, salas em volta dele e rampas que sobem em curva até a superfície, tudo forrado de
 * resina. A planta é deste mod. O grande vem com o mundo; o pequeno, a rainha sem casa cava.
 */
public final class MyrmexNest extends StructurePiece {
    static StructurePieceType TYPE;
    private static final int SHELL = 21, LAMP = 22, FLOOR = 23, LARDER = 24, ROOMS = 25;
    /** Quanto da volta a rampa dá do começo até a boca, em radianos, e a grossura da resina. */
    private static final double TURN = Math.PI * 0.75, CRUST = 1.3;

    /** O tamanho de cada um: a que profundidade fica o salão, o raio dele, a distância e o raio das salas, quantas salas e quantas bocas. */
    public enum Size {
        BIG(22, 7.0, 17, 5.0, 4, 2), SMALL(12, 5.0, 12, 3.8, 3, 1);

        final int deep, far, rooms, gates;
        final double hall, room;

        Size(int deep, double hall, int far, double room, int rooms, int gates) {
            this.deep = deep;
            this.hall = hall;
            this.far = far;
            this.room = room;
            this.rooms = rooms;
            this.gates = gates;
        }

        int reach() {
            return this.far + 8;
        }
    }

    /** Um vão: do chão de um ponto ao do outro, com largura e altura; uma sala é um vão que não sai do lugar. */
    private record Hollow(Vec3 from, Vec3 to, double wide, double high) {
        /** 0 = fora, 1 = resina, 2 = ar. */
        int at(int x, int y, int z) {
            double dx = this.to.x - this.from.x, dz = this.to.z - this.from.z, px = x - this.from.x, pz = z - this.from.z, long2 = dx * dx + dz * dz;
            double t = long2 < 1.0E-6 ? 0.0 : Math.clamp((px * dx + pz * dz) / long2, 0.0, 1.0);
            int up = y - Mth.floor(this.from.y + (this.to.y - this.from.y) * t + 1.0E-4);
            if (up < -1) return 0;
            double sx = px - dx * t, sz = pz - dz * t, side = sx * sx + sz * sz;
            if (up >= 0 && side / (this.wide * this.wide) + up * up / (this.high * this.high) < 1.0) return 2;
            double w = this.wide + CRUST, h = this.high + CRUST;
            return side / (w * w) + (up < 0 ? 0.0 : up * up / (h * h)) < 1.0 ? 1 : 0;
        }
    }

    private final BlockPos hall;
    private final boolean jungle;
    private final long seed;
    private final Size size;
    /** O chão de cada boca. */
    private final int[] gates;
    private final Nest nest;
    private final List<Hollow> hollows = new ArrayList<>();

    private MyrmexNest(Size size, BlockPos hall, boolean jungle, long seed, int[] gates) {
        super(TYPE, 0, box(size, hall, gates));
        this.size = size;
        this.hall = hall;
        this.jungle = jungle;
        this.seed = seed;
        this.gates = gates;
        this.nest = this.plan();
    }

    public MyrmexNest(CompoundTag tag) {
        this(Size.values()[Math.clamp(tag.getIntOr("Size", 0), 0, 1)], tag.read("Hall", BlockPos.CODEC).orElse(BlockPos.ZERO), tag.getBooleanOr("Jungle", false), tag.getLongOr("Seed", 0L),
                tag.getIntArray("Gates").filter(gates -> gates.length > 0).orElse(new int[] {0, 0}));
    }

    /** O formigueiro debaixo de um ponto da superfície; {@code ground} diz a altura do chão em cada lugar. */
    public static MyrmexNest under(Size size, BlockPos surface, boolean jungle, long seed, IntBinaryOperator ground) {
        int[] gates = new int[size.gates];
        for (int i = 0; i < gates.length; i++) {
            double angle = start(seed) + Math.PI * i + TURN;
            gates[i] = ground.applyAsInt(surface.getX() + Mth.floor(Math.cos(angle) * size.far + 0.5), surface.getZ() + Mth.floor(Math.sin(angle) * size.far + 0.5));
        }
        return new MyrmexNest(size, surface.below(size.deep), jungle, seed, gates);
    }

    private static BoundingBox box(Size size, BlockPos hall, int[] gates) {
        int top = hall.getY() + 12;
        for (int gate : gates) top = Math.max(top, gate + 6);
        return new BoundingBox(hall.getX() - size.reach(), hall.getY() - 2, hall.getZ() - size.reach(), hall.getX() + size.reach(), top, hall.getZ() + size.reach());
    }

    private static double start(long seed) {
        return DragonLair.roll(seed, 0, 0, 0, ROOMS) * Math.PI * 2.0;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("Size", this.size.ordinal());
        tag.store("Hall", BlockPos.CODEC, this.hall);
        tag.putBoolean("Jungle", this.jungle);
        tag.putLong("Seed", this.seed);
        tag.putIntArray("Gates", this.gates);
    }

    public Nest nest() {
        return this.nest;
    }

    // ---------------------------------------------------------------- a planta

    private Vec3 round(double angle, double far, double y) {
        return new Vec3(this.hall.getX() + Math.cos(angle) * far, y, this.hall.getZ() + Math.sin(angle) * far);
    }

    private static int add(List<Nest.Node> nodes, Vec3 at, int parent, Nest.Spot spot) {
        nodes.add(new Nest.Node(BlockPos.containing(at.x + 0.5, at.y + 1.0E-4, at.z + 0.5), parent, spot));
        return nodes.size() - 1;
    }

    /** Ao mesmo tempo, os vãos a cavar e os pontos por onde se anda. */
    private Nest plan() {
        List<Nest.Node> nodes = new ArrayList<>();
        Vec3 middle = new Vec3(this.hall.getX(), this.hall.getY(), this.hall.getZ());
        add(nodes, middle, -1, Nest.Spot.QUEEN);
        this.hollows.add(new Hollow(middle, middle, this.size.hall, this.size.hall * 0.8));
        Nest.Spot[] spots = {Nest.Spot.REST, Nest.Spot.FOOD, this.size == Size.BIG ? Nest.Spot.REST : Nest.Spot.NURSERY, Nest.Spot.NURSERY};
        double start = start(this.seed), y = this.hall.getY();
        int[] rooms = new int[this.size.rooms];
        for (int i = 0; i < rooms.length; i++) {
            double angle = start + Math.PI * 2.0 * i / rooms.length;
            Vec3 room = this.round(angle, this.size.far, y);
            this.hollows.add(new Hollow(middle, room, 2.6, 3.6));
            this.hollows.add(new Hollow(room, room, this.size.room, this.size.room * 0.9));
            int path = add(nodes, this.round(angle, this.size.hall, y), 0, Nest.Spot.PATH);
            path = add(nodes, this.round(angle, (this.size.hall + this.size.far) / 2.0, y), path, Nest.Spot.PATH);
            rooms[i] = add(nodes, room, path, spots[i]);
        }
        for (int i = 0; i < this.size.gates; i++) {
            // a primeira rampa sai da sala de descanso; a segunda, da que fica em frente
            int steps = this.size == Size.BIG ? 9 : 6, last = rooms[i * 2];
            double from = start + Math.PI * i;
            // dentro da sala o caminho é plano; a subida só começa na parede dela
            double level = (this.size.room + 1.0) / this.size.far;
            Vec3 before = this.round(from, this.size.far, y);
            for (int step = 0; step <= steps; step++) {
                double part = (double) step / steps;
                Vec3 next = this.round(from + level + (TURN - level) * part, this.size.far, y + (this.gates[i] - y) * part);
                this.hollows.add(new Hollow(before, next, 2.6, 3.6));
                last = add(nodes, next, last, Nest.Spot.PATH);
                before = next;
            }
            Vec3 out = this.round(from + TURN + 5.0 / this.size.far, this.size.far + 1.0, this.gates[i]);
            this.hollows.add(new Hollow(before, out, 2.6, 3.6));
            add(nodes, out, last, Nest.Spot.GATE);
        }
        return new Nest(new UUID(this.seed, this.hall.asLong()), this.jungle, List.copyOf(nodes));
    }

    private int top() {
        int top = this.gates[0];
        for (int gate : this.gates) top = Math.max(top, gate);
        return top;
    }

    /** 2 = ar, 1 = resina, 0 = a terra que já estava lá. */
    private int at(int x, int y, int z) {
        int best = 0;
        for (Hollow hollow : this.hollows) {
            int here = hollow.at(x, y, z);
            if (here == 2) return 2;
            best = Math.max(best, here);
        }
        return best;
    }

    // ---------------------------------------------------------------- a obra

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        this.carve(level, chunk, false);
        this.stock(level, chunk);
        this.people(level, chunk);
    }

    private void carve(WorldGenLevel level, BoundingBox chunk, boolean gently) {
        BoundingBox box = this.getBoundingBox();
        BlockState resin = MyrmexBlocks.RESIN.get(this.breed()).defaultBlockState(), sticky = MyrmexBlocks.STICKY_RESIN.get(this.breed()).defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), chunk.minX()); x <= Math.min(box.maxX(), chunk.maxX()); x++) {
            for (int z = Math.max(box.minZ(), chunk.minZ()); z <= Math.min(box.maxZ(), chunk.maxZ()); z++) {
                int below = 0;
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    int here = this.at(x, y, z), under = below;
                    below = here;
                    if (here == 0) continue;
                    pos.set(x, y, z);
                    BlockState old = level.getBlockState(pos);
                    // quem cava num mundo já habitado não come baú nem rocha-mãe
                    if (gently && (old.hasBlockEntity() || old.getDestroySpeed(level, pos) < 0.0F)) continue;
                    if (here == 2) {
                        if (!old.isAir()) level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        continue;
                    }
                    if (under == 2) this.lamp(level, x, y, z);
                    // fora da terra, só a beirada da boca
                    if (!old.isSolidRender() && y > this.lowest(level, x, z, gently)) continue;
                    level.setBlock(pos, DragonLair.roll(this.seed, x, y, z, SHELL) < 0.12F ? sticky : resin, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Até que altura a resina fecha o que está aberto: no fundo, tudo; perto da superfície, o chão e um bloco de beirada. */
    private int lowest(WorldGenLevel level, int x, int z, boolean gently) {
        int near = Integer.MAX_VALUE;
        for (int i = 0; i < this.size.gates; i++) {
            Vec3 mouth = this.round(start(this.seed) + Math.PI * i + TURN, this.size.far, this.gates[i]);
            double dx = mouth.x - x, dz = mouth.z - z;
            if (dx * dx + dz * dz < 144.0) near = Math.min(near, this.gates[i]);
        }
        return near == Integer.MAX_VALUE ? this.hall.getY() + this.size.deep - 2 : near;
    }

    /** Uma luz pende do teto aqui e ali. */
    private void lamp(WorldGenLevel level, int x, int ceiling, int z) {
        float roll = DragonLair.roll(this.seed, x, ceiling, z, LAMP);
        if (roll > 0.07F || ceiling > this.top()) return;
        int free = 0;
        while (free < 8 && this.at(x, ceiling - 1 - free, z) == 2) free++;
        int length = Math.min(1 + (int) (roll * 40.0F), free - 2);
        BlockState light = MyrmexBlocks.BIOLIGHT.get(this.breed()).defaultBlockState();
        // a resina de cima vem depois, mas no mesmo passo
        for (int i = 1; i <= length; i++) level.setBlock(new BlockPos(x, ceiling - i, z), light.setValue(MyrmexBlocks.Biolight.TIP, i == length), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private int breed() {
        return this.jungle ? Myrmex.JUNGLE : Myrmex.DESERT;
    }

    /** Os casulos: comida no celeiro, sobras onde descansam e o tesouro com a rainha. */
    private void stock(WorldGenLevel level, BoundingBox chunk) {
        for (int i = 0; i < this.nest.nodes().size(); i++) {
            Nest.Spot spot = this.nest.spot(i);
            if (!spot.isRoom() || spot == Nest.Spot.NURSERY) continue;
            int count = spot == Nest.Spot.FOOD ? 7 : 2;
            double far = (spot == Nest.Spot.QUEEN ? this.size.hall : this.size.room) - 1.4, turn = DragonLair.roll(this.seed, i, 0, 0, LARDER) * Math.PI;
            String loot = spot == Nest.Spot.QUEEN ? "myrmex_treasure" : spot == Nest.Spot.FOOD ? "myrmex_" + MyrmexBlocks.BREEDS.get(this.breed()) + "_food" : "myrmex_trash";
            BlockPos middle = this.nest.nodes().get(i).pos();
            for (int n = 0; n < count; n++) {
                double angle = turn + Math.PI * 2.0 * n / count;
                BlockPos pos = middle.offset(Mth.floor(Math.cos(angle) * far + 0.5), 0, Mth.floor(Math.sin(angle) * far + 0.5));
                if (!chunk.isInside(pos) || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.below()).isSolidRender()) continue;
                level.setBlock(pos, MyrmexBlocks.COCOON.get(this.breed()).defaultBlockState(), Block.UPDATE_CLIENTS);
                RandomizableContainer.setBlockEntityLootTable(level, DragonLair.random(this.seed, pos.getX(), pos.getY(), pos.getZ(), LARDER), pos, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("chests/" + loot)));
            }
        }
    }

    // ---------------------------------------------------------------- quem mora lá

    private void people(WorldGenLevel level, BoundingBox chunk) {
        this.born(level, chunk, "myrmex_queen", this.nest.at(0), 0.0, 0.0, Myrmex.Stage.ADULT);
        for (int i = 0; i < this.nest.nodes().size(); i++) {
            Vec3 at = this.nest.at(i);
            switch (this.nest.spot(i)) {
                case FOOD -> {
                    for (int n = 0; n < 4; n++) this.born(level, chunk, "myrmex_worker", at, n % 2 * 2 - 1, n / 2 * 2 - 1, Myrmex.Stage.ADULT);
                }
                case REST -> {
                    this.born(level, chunk, "myrmex_worker", at, -1.5, 1.5, Myrmex.Stage.ADULT);
                    this.born(level, chunk, "myrmex_soldier", at, 1.5, 1.5, Myrmex.Stage.ADULT);
                    this.born(level, chunk, "myrmex_soldier", at, 1.5, -1.5, Myrmex.Stage.ADULT);
                    this.born(level, chunk, "myrmex_royal", at, -1.0, -1.0, Myrmex.Stage.ADULT);
                }
                case NURSERY -> {
                    this.born(level, chunk, "myrmex_worker", at, -2.0, 0.0, Myrmex.Stage.LARVA);
                    this.born(level, chunk, "myrmex_soldier", at, 2.0, 0.0, Myrmex.Stage.PUPA);
                    for (int n = 0; n < 4; n++) this.laid(level, chunk, at.add(n % 2 * 1.2 - 0.6, 0.0, n / 2 * 1.2 - 0.6), MyrmexEgg.Caste.of(n % 2));
                }
                case GATE -> this.born(level, chunk, "myrmex_sentinel", at, 0.0, 0.0, Myrmex.Stage.ADULT);
                default -> { }
            }
        }
    }

    private void born(WorldGenLevel level, BoundingBox chunk, String id, Vec3 at, double dx, double dz, Myrmex.Stage stage) {
        BlockPos pos = BlockPos.containing(at.x + dx, at.y, at.z + dz);
        if (!chunk.isInside(pos) || !(Kind.byId(id).type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Myrmex one)) return;
        one.setVariant(this.breed());
        one.join(this.nest.id());
        one.setStage(stage);
        one.snapTo(at.x + dx, at.y, at.z + dz, DragonLair.roll(this.seed, pos.getX(), pos.getY(), pos.getZ(), FLOOR) * 360.0F, 0.0F);
        one.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        one.setPersistenceRequired();
        if (one instanceof MyrmexQueen queen) queen.setPlan(this.nest);
        level.addFreshEntity(one);
    }

    private void laid(WorldGenLevel level, BoundingBox chunk, Vec3 at, MyrmexEgg.Caste caste) {
        if (!chunk.isInside(BlockPos.containing(at))) return;
        MyrmexEgg egg = new MyrmexEgg(IceEntities.MYRMEX_EGG, level.getLevel());
        egg.write(caste, this.jungle, this.nest.id());
        egg.setPos(at);
        level.addFreshEntity(egg);
    }

    // ---------------------------------------------------------------- a rainha que cava

    /** Se há terra que chegue debaixo dali. */
    public static boolean fits(ServerLevel level, BlockPos surface) {
        return surface.getY() - Size.SMALL.deep - 4 > level.getMinY() && level.getBlockState(surface.below()).isSolidRender() && level.getFluidState(surface).isEmpty();
    }

    /** Abre o formigueiro pequeno debaixo da rainha e devolve a planta dele. */
    public static Nest dig(ServerLevel level, BlockPos surface, boolean jungle, long seed) {
        MyrmexNest nest = under(Size.SMALL, surface, jungle, seed, (x, z) -> level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
        nest.carve(level, nest.getBoundingBox(), true);
        return nest.nest;
    }

    /** Uma colônia sem túnel nenhum: só o lugar da rainha, a céu aberto. */
    public static Nest camp(BlockPos at, boolean jungle) {
        return new Nest(UUID.randomUUID(), jungle, List.of(new Nest.Node(at, -1, Nest.Spot.QUEEN)));
    }
}
