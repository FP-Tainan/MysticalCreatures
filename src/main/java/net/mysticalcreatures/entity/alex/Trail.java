package net.mysticalcreatures.entity.alex;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * O rastro de quem é uma fila de pedaços: por onde a cabeça passou, do ponto mais novo para o mais velho. Cada pedaço fica a uma
 * distância da cabeça medida pelo caminho, e por isso faz as mesmas curvas que ela. O salto de um portal não conta como caminho: os
 * pedaços entram por um lado e saem pelo outro, um de cada vez.
 */
public final class Trail {
    private static final double STEP = 0.25, JUMP = 6.0;

    /** Um ponto por onde a cabeça passou; {@code jump} = ela chegou nele de um salto. */
    private record Point(Vec3 at, boolean jump) {}

    /** O mais novo fica no fim da lista. */
    private final List<Point> points = new ArrayList<>();
    private Vec3 back = new Vec3(0.0, 0.0, -1.0);

    /** Estica o corpo atrás da cabeça, para este lado. */
    public void lay(Vec3 head, Vec3 back) {
        this.points.clear();
        this.points.add(new Point(head, false));
        if (back.lengthSqr() > 1.0E-6) this.back = back.normalize();
    }

    public boolean isEmpty() {
        return this.points.isEmpty();
    }

    /** A cabeça andou até aqui. */
    public void follow(Vec3 head) {
        double far = this.points.getLast().at.distanceTo(head);
        if (far >= STEP) this.points.add(new Point(head, far > JUMP));
    }

    /** Põe cada pedaço no lugar; {@code along} são as distâncias até a cabeça, da menor para a maior. O que sobra do rastro se perde. */
    public void place(Vec3 head, double[] along, Vec3[] out) {
        Vec3 from = head, way = this.back;
        double walked = 0.0;
        int next = 0, oldest = this.points.size() - 1;
        boolean jumped = false;
        for (; oldest >= 0 && next < along.length; oldest--) {
            Point point = this.points.get(oldest);
            double far = jumped ? 0.0 : from.distanceTo(point.at);
            if (far > 1.0E-4) {
                way = point.at.subtract(from).scale(1.0 / far);
                while (next < along.length && walked + far >= along[next]) out[next] = from.add(way.scale(along[next++] - walked));
                walked += far;
            }
            from = point.at;
            jumped = point.jump;
        }
        // o rastro ainda é curto: o resto do corpo segue reto
        for (; next < along.length; next++) out[next] = from.add(way.scale(along[next] - walked));
        if (oldest > 8) this.points.subList(0, oldest - 8).clear();
    }

    /** O rastro de quem se solta deste corpo aqui: os mesmos pontos, dali para trás. */
    public Trail cut(Vec3 here) {
        Trail tail = new Trail();
        int near = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < this.points.size(); i++) {
            double far = this.points.get(i).at.distanceToSqr(here);
            if (far > best) continue;
            best = far;
            near = i;
        }
        tail.points.addAll(this.points.subList(0, near));
        tail.points.add(new Point(here, false));
        tail.back = this.back;
        return tail;
    }
}
