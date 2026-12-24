package net.mysticalcreatures.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * O mosteiro do Escultor, no alto das montanhas. As peças são de encaixe, como as das aldeias, mas a montagem é a
 * do Mowzie's Mobs: primeiro os muros e as torres a partir do pátio, depois os arremates do que ficou aberto e por
 * fim a mobília das salas, cada passada só no espaço que lhe cabe.
 */
public final class Monastery extends Structure {
    public static final MapCodec<Monastery> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(monastery -> monastery.start),
            Codec.INT.fieldOf("min_y").forGetter(monastery -> monastery.minY),
            Codec.INT.fieldOf("max_y").forGetter(monastery -> monastery.maxY)
    ).apply(i, Monastery::new));
    public static StructureType<Monastery> TYPE;
    private static final int REACH = 140, DEPTH = 23;
    /** O jogo só constrói o que fica a até oito chunks do chunk de origem. */
    private static final int CHUNKS = 8;
    private static final Identifier PATH = MysticalCreatures.id("monastery/path"), INTERIOR = MysticalCreatures.id("monastery/interior");
    /** A mobília que precisa de lugar certo entra antes do resto. */
    private static final Map<Identifier, Integer> FIRST = new HashMap<>();

    static {
        for (String name : List.of("tower_stairs_1", "tower_stairs_2", "room_stairs_1", "room_stairs_2")) FIRST.put(MysticalCreatures.id("monastery/interior/" + name), -5);
        FIRST.put(MysticalCreatures.id("monastery/interior/blocker"), -4);
        FIRST.put(MysticalCreatures.id("monastery/interior/center"), -3);
        FIRST.put(MysticalCreatures.id("monastery/interior/wall_corner"), -2);
        FIRST.put(MysticalCreatures.id("monastery/interior/wall_middle"), -2);
    }

    private final Holder<StructureTemplatePool> start;
    private final int minY, maxY;

    public Monastery(StructureSettings settings, Holder<StructureTemplatePool> start, int minY, int maxY) {
        super(settings);
        this.start = start;
        this.minY = minY;
        this.maxY = maxY;
    }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, MysticalCreatures.id("monastery"), () -> CODEC);
        MonasteryPiece.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_POOL_ELEMENT, MysticalCreatures.id("monastery_piece"), () -> MonasteryPiece.CODEC);
        MonasteryPiece.Later.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_POOL_ELEMENT, MysticalCreatures.id("monastery_later"), () -> MonasteryPiece.Later.CODEC);
        MonasteryProcessors.register();
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int lowest = getLowestY(context, 16, 16);
        if (lowest < this.minY || lowest > this.maxY || !MowzLair.dry(context)) return Optional.empty();
        Rotation rotation = Rotation.getRandom(context.random());
        if (!(this.start.value().getRandomTemplate(context.random()) instanceof MonasteryPiece first)) return Optional.empty();
        BlockPos corner = context.chunkPos().getMiddleBlockPosition(0);
        BoundingBox box = first.getBoundingBox(context.structureTemplateManager(), corner, rotation);
        // a altura é a do chão na porta do pátio
        BlockPos door = first.bounds.offset().rotate(rotation);
        int x = (box.minX() + box.maxX()) / 2, z = (box.minZ() + box.maxZ()) / 2;
        int ground = context.chunkGenerator().getFirstFreeHeight(x + door.getX(), z + door.getZ(), Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()) + door.getY();
        PoolElementStructurePiece court = piece(context, first, corner.atY(ground - box.minY() - first.getGroundLevelDelta()), rotation);
        return Optional.of(new GenerationStub(new BlockPos(x, ground, z), builder -> new Builder(context, court, new BlockPos(x, ground, z)).build().forEach(builder::addPiece)));
    }

    private static PoolElementStructurePiece piece(GenerationContext context, StructurePoolElement element, BlockPos at, Rotation rotation) {
        return new PoolElementStructurePiece(context.structureTemplateManager(), element, at, element.getGroundLevelDelta(), rotation,
                element.getBoundingBox(context.structureTemplateManager(), at, rotation), LiquidSettings.IGNORE_WATERLOGGING);
    }

    /** A peça montada, de quem ela saiu e o assunto dela. */
    private record Placed(PoolElementStructurePiece piece, int depth, @Nullable Placed parent, @Nullable String tag) {}

    /** Um encaixe à espera, na ordem em que apareceu. */
    private record Open(StructureTemplate.JigsawBlockInfo jigsaw, Placed from, int number) {
        static final Comparator<Open> ORDER = Comparator.<Open>comparingInt(open -> FIRST.getOrDefault(open.jigsaw.pool().identifier(), 0))
                .thenComparingInt(open -> open.from.depth).thenComparingInt(Open::number);
    }

    private enum Pass { WALLS, ENDS, ROOMS }

    private static final class Builder {
        private final GenerationContext context;
        private final RandomSource random;
        private final HolderGetter<StructureTemplatePool> pools;
        private final BoundingBox region;
        private final List<PoolElementStructurePiece> pieces = new ArrayList<>();
        private final List<BoundingBox> taken = new ArrayList<>(), rooms = new ArrayList<>(), furniture = new ArrayList<>();
        private final Map<String, List<BoundingBox>> special = new HashMap<>();
        private final PriorityQueue<Open> open = new PriorityQueue<>(Open.ORDER);
        private final List<Open> later = new ArrayList<>(), inside = new ArrayList<>();
        private Pass pass = Pass.WALLS;
        private int paths, count;

        Builder(GenerationContext context, PoolElementStructurePiece court, BlockPos center) {
            this.context = context;
            this.random = context.random();
            this.pools = context.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
            int x = context.chunkPos().getMinBlockX(), z = context.chunkPos().getMinBlockZ();
            this.region = new BoundingBox(Math.max(center.getX() - REACH, x - CHUNKS * 16), center.getY() - REACH, Math.max(center.getZ() - REACH, z - CHUNKS * 16),
                    Math.min(center.getX() + REACH, x + CHUNKS * 16 + 15), center.getY() + REACH, Math.min(center.getZ() + REACH, z + CHUNKS * 16 + 15));
            this.pieces.add(court);
            this.taken.add(court.getBoundingBox());
            Placed first = new Placed(court, 0, null, court.getElement() instanceof MonasteryPiece piece ? piece.pickTag(this.random) : null);
            for (StructureTemplate.JigsawBlockInfo jigsaw : this.jigsaws(first)) this.open.add(new Open(jigsaw, first, this.count++));
        }

        List<PoolElementStructurePiece> build() {
            for (Open next; (next = this.open.poll()) != null && next.from.depth <= DEPTH; ) this.fill(next);
            this.pass = Pass.ENDS;
            this.open.addAll(this.later);
            this.later.clear();
            for (Open next; (next = this.open.poll()) != null; ) this.fill(next);
            this.pass = Pass.ROOMS;
            this.open.addAll(this.inside);
            for (Open next; (next = this.open.poll()) != null; ) this.fill(next);
            this.pieces.sort(Comparator.comparingInt(piece -> piece.getElement() instanceof MonasteryPiece own ? own.order : 0));
            return this.pieces;
        }

        private List<StructureTemplate.JigsawBlockInfo> jigsaws(Placed placed) {
            return placed.piece.getElement().getShuffledJigsawBlocks(this.context.structureTemplateManager(), placed.piece.getPosition(), placed.piece.getRotation(), this.random);
        }

        private void fill(Open socket) {
            if (this.pass != Pass.ROOMS && socket.jigsaw.target().equals(INTERIOR)) {
                this.inside.add(socket);
                return;
            }
            if (socket.jigsaw.target().equals(PATH) && this.paths > 0) this.paths--;
            Optional<Holder.Reference<StructureTemplatePool>> pool = this.pools.get(socket.jigsaw.pool());
            if (pool.isEmpty()) return;
            StructureTemplatePool from = this.pass == Pass.ENDS ? pool.get().value().getFallback().value() : pool.get().value();
            List<StructurePoolElement> candidates = new ArrayList<>(from.getShuffledTemplates(this.random));
            candidates.sort(Comparator.comparingInt(element -> element instanceof MonasteryPiece piece ? piece.priority : 0));
            for (StructurePoolElement candidate : candidates) {
                if (candidate == MonasteryPiece.Later.INSTANCE) break;
                // o sorteio que cai no vazio encerra o encaixe
                if (!(candidate instanceof MonasteryPiece piece)) return;
                if (this.suits(piece, socket.from) && this.tryPlace(piece, socket)) return;
            }
            this.later.add(socket);
        }

        private boolean suits(MonasteryPiece piece, Placed parent) {
            MonasteryPiece.Conditions wants = piece.conditions;
            if (wants.maxDepth() != -1 && parent.depth > wants.maxDepth() || wants.minDepth() != -1 && parent.depth < wants.minDepth()) return false;
            Placed one = parent;
            for (int i = 0; i < wants.parentsDepth() && one != null; i++, one = one.parent) {
                if (one.piece.getElement() instanceof MonasteryPiece own && wants.forbiddenParents().contains(own.getTemplateLocation())) return false;
            }
            if (piece.tags.needs().isPresent()) {
                boolean found = false;
                one = parent;
                for (int i = 0; i < piece.tags.needsDepth() && one != null && !found; i++, one = one.parent) found = piece.tags.needs().get().equals(one.tag);
                if (!found) return false;
            }
            return this.pass == Pass.ENDS || this.paths >= wants.minPaths().orElse(0) && this.paths <= wants.maxPaths().orElse(Integer.MAX_VALUE);
        }

        private boolean tryPlace(MonasteryPiece piece, Open socket) {
            BlockPos target = socket.jigsaw.pos().relative(JigsawBlock.getFrontFacing(socket.jigsaw.state()));
            for (Rotation rotation : Rotation.getShuffled(this.random)) {
                for (StructureTemplate.JigsawBlockInfo plug : piece.getShuffledJigsawBlocks(this.context.structureTemplateManager(), BlockPos.ZERO, rotation, this.random)) {
                    if (!(piece.twoWay ? attachesTwoWays(socket.jigsaw, plug) : JigsawBlock.canAttach(socket.jigsaw, plug))) continue;
                    BlockPos at = target.subtract(plug.pos());
                    BoundingBox box = piece.getBoundingBox(this.context.structureTemplateManager(), at, rotation);
                    if (!this.rightHeight(piece, box, at) || !this.hasRoom(piece, socket.from, at, rotation) || !this.overlaps(piece, box)) continue;
                    this.place(piece, socket, at, rotation, box, target);
                    return true;
                }
            }
            return false;
        }

        /** O encaixe de quem continua reto: os dois olham para o mesmo lado. */
        private static boolean attachesTwoWays(StructureTemplate.JigsawBlockInfo socket, StructureTemplate.JigsawBlockInfo plug) {
            return JigsawBlock.getFrontFacing(socket.state()) == JigsawBlock.getFrontFacing(plug.state())
                    && (socket.jointType() == JigsawBlockEntity.JointType.ROLLABLE || JigsawBlock.getTopFacing(socket.state()) == JigsawBlock.getTopFacing(plug.state()))
                    && socket.target().equals(plug.name());
        }

        private boolean rightHeight(MonasteryPiece piece, BoundingBox box, BlockPos at) {
            MonasteryPiece.Conditions wants = piece.conditions;
            if (wants.minHeight().isEmpty() && wants.maxHeight().isEmpty()) return true;
            int above = at.getY() - this.context.chunkGenerator().getFirstFreeHeight(box.minX() + box.getXSpan() / 2, box.minZ() + box.getZSpan() / 2,
                    Heightmap.Types.WORLD_SURFACE_WG, this.context.heightAccessor(), this.context.randomState());
            return above >= wants.minHeight().orElse(Integer.MIN_VALUE) && above <= wants.maxHeight().orElse(Integer.MAX_VALUE);
        }

        private boolean hasRoom(MonasteryPiece piece, Placed from, BlockPos at, Rotation rotation) {
            if (piece.bounds.ignore()) return true;
            BoundingBox box = piece.checkBox(this.context.structureTemplateManager(), at, rotation);
            if (this.pass == Pass.ROOMS) return this.fitsInside(box);
            // em cima de quem a chamou ela pode ficar
            BoundingBox parent = from.piece.getBoundingBox();
            if (!contains(this.region, box) && !contains(parent, box)) return false;
            for (BoundingBox other : this.taken) {
                BoundingBox shared = shared(box, other);
                if (shared != null && !contains(parent, shared)) return false;
            }
            return true;
        }

        /** A mobília só cabe dentro das salas, e não em cima de outra. */
        private boolean fitsInside(BoundingBox box) {
            for (BoundingBox other : this.furniture) if (box.intersects(other)) return false;
            List<BoundingBox> near = this.rooms.stream().filter(box::intersects).toList();
            for (BoundingBox room : near) if (contains(room, box)) return true;
            if (near.size() < 2) return false;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (near.stream().noneMatch(room -> room.isInside(pos))) return false;
            }
            return true;
        }

        private boolean overlaps(MonasteryPiece piece, BoundingBox box) {
            return (piece.bounds.needs().isEmpty() || this.touches(piece.bounds.needs().get(), box)) && (piece.bounds.forbids().isEmpty() || !this.touches(piece.bounds.forbids().get(), box));
        }

        private boolean touches(String name, BoundingBox box) {
            for (BoundingBox other : this.special.getOrDefault(name, List.of())) if (box.intersects(other)) return true;
            return false;
        }

        private void place(MonasteryPiece piece, Open socket, BlockPos at, Rotation rotation, BoundingBox box, BlockPos plug) {
            if (!piece.bounds.ignore() && piece.bounds.place()) (this.pass == Pass.ROOMS ? this.furniture : this.taken).add(box);
            BoundingBox interior = piece.interiorBox(this.context.structureTemplateManager(), at, rotation);
            if (interior != null) this.rooms.add(interior);
            piece.bounds.special().ifPresent(name -> this.special.computeIfAbsent(name, key -> new ArrayList<>()).add(box));
            Placed placed = new Placed(piece(this.context, piece, at, rotation), socket.from.depth + 1, socket.from, piece.tags.inherits() ? socket.from.tag : piece.pickTag(this.random));
            this.pieces.add(placed.piece);
            List<StructureTemplate.JigsawBlockInfo> next = new ArrayList<>(this.jigsaws(placed));
            if (!piece.twoWay) next.removeIf(jigsaw -> jigsaw.pos().equals(plug));
            this.paths += piece.conditions.paths().orElseGet(() -> (int) next.stream().filter(jigsaw -> jigsaw.target().equals(PATH)).count());
            for (StructureTemplate.JigsawBlockInfo jigsaw : next) this.open.add(new Open(jigsaw, placed, this.count++));
        }

        private static boolean contains(BoundingBox outer, BoundingBox inner) {
            return outer.minX() <= inner.minX() && outer.minY() <= inner.minY() && outer.minZ() <= inner.minZ() && outer.maxX() >= inner.maxX() && outer.maxY() >= inner.maxY() && outer.maxZ() >= inner.maxZ();
        }

        private static @Nullable BoundingBox shared(BoundingBox one, BoundingBox other) {
            if (!one.intersects(other)) return null;
            return new BoundingBox(Math.max(one.minX(), other.minX()), Math.max(one.minY(), other.minY()), Math.max(one.minZ(), other.minZ()),
                    Math.min(one.maxX(), other.maxX()), Math.min(one.maxY(), other.maxY()), Math.min(one.maxZ(), other.maxZ()));
        }
    }
}
