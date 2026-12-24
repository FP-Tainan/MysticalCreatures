package net.mysticalcreatures.entity.ice;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

/** A planta de um formigueiro: uma árvore de pontos que começa no salão da rainha e termina nas salas e nas bocas. */
public record Nest(UUID id, boolean jungle, List<Node> nodes) {
    public static final Codec<Nest> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("id").forGetter(Nest::id), Codec.BOOL.fieldOf("jungle").forGetter(Nest::jungle),
            Node.CODEC.listOf(1, 512).fieldOf("nodes").forGetter(Nest::nodes)).apply(i, Nest::new));
    /** Até esta distância de um ponto ainda se está dentro. */
    private static final double INSIDE = 9.0;

    public enum Spot implements StringRepresentable {
        QUEEN, PATH, FOOD, NURSERY, REST, GATE;

        static final Codec<Spot> CODEC = StringRepresentable.fromEnum(Spot::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /** Uma sala, e não um pedaço de caminho. */
        public boolean isRoom() {
            return this != PATH && this != GATE;
        }
    }

    public record Node(BlockPos pos, int parent, Spot spot) {
        static final Codec<Node> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Node::pos), Codec.INT.fieldOf("parent").forGetter(Node::parent),
                Spot.CODEC.fieldOf("spot").forGetter(Node::spot)).apply(i, Node::new));
    }

    public BlockPos center() {
        return this.nodes.getFirst().pos;
    }

    public Vec3 at(int node) {
        return Vec3.atBottomCenterOf(this.nodes.get(node).pos);
    }

    public Spot spot(int node) {
        return this.nodes.get(node).spot;
    }

    /** A altura pesa mais do que o lado: um túnel pode passar bem debaixo do outro. */
    private double away(int node, Vec3 from) {
        Vec3 way = this.at(node).subtract(from);
        return way.x * way.x + way.z * way.z + way.y * way.y * 9.0;
    }

    public int nearest(Vec3 from) {
        int best = 0;
        for (int i = 1; i < this.nodes.size(); i++) if (this.away(i, from) < this.away(best, from)) best = i;
        return best;
    }

    /** A sala ou boca desse tipo mais perto, ou -1. */
    public int nearest(Spot spot, Vec3 from) {
        int best = -1;
        for (int i = 0; i < this.nodes.size(); i++) {
            if (this.nodes.get(i).spot == spot && (best < 0 || this.away(i, from) < this.away(best, from))) best = i;
        }
        return best;
    }

    public int any(Spot spot, RandomSource random) {
        int[] all = java.util.stream.IntStream.range(0, this.nodes.size()).filter(i -> this.nodes.get(i).spot == spot).toArray();
        return all.length == 0 ? -1 : all[random.nextInt(all.length)];
    }

    /** O ponto seguinte de quem vai de um a outro: desce pelo galho do destino, ou sobe até o encontro dos dois. */
    public int step(int from, int to) {
        if (from == to) return to;
        for (int at = to; at > 0; at = this.nodes.get(at).parent) if (this.nodes.get(at).parent == from) return at;
        return Math.max(0, this.nodes.get(from).parent);
    }

    public int rooms() {
        return (int) this.nodes.stream().filter(node -> node.spot.isRoom()).count();
    }

    public boolean covers(Vec3 at) {
        int nearest = this.nearest(at);
        return this.nodes.get(nearest).spot != Spot.GATE && this.at(nearest).distanceToSqr(at) < INSIDE * INSIDE;
    }
}
