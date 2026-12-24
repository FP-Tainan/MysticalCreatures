package net.mysticalcreatures.entity.mowz;

import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A cauda solta da Naga, como o DynamicChain do original: cada gomo é um pêndulo preso no anterior, que arrasta para trás, pesa e
 * tende a voltar à pose do modelo. Só existe no cliente; o modelo dá os pontos da pose e recebe para onde cada gomo aponta.
 */
public final class NagaTail {
    private static final int STEPS = 30;
    private static final double GRAVITY = 0.5, STIFFNESS = 0.5, DAMPING = 0.97;
    /** Os pontos no mundo, o comprimento e o peso de cada gomo. */
    private Vec3[] points = new Vec3[0];
    private double[] length = new double[0], weight = new double[0];
    /** O rumo de cada gomo (volta no plano do chão e abertura a partir do céu), o de antes e a velocidade com que ele gira. */
    private double[] turn = new double[0], tilt = new double[0], turnO = new double[0], tiltO = new double[0], turnSpeed = new double[0], tiltSpeed = new double[0];
    private int tick = -1;
    /** Onde está a boca dela, para a névoa do cuspe. */
    public @Nullable Vec3 mouth;

    /** Um tick de balanço, dados os pontos da pose agora; repetir no mesmo tick não faz nada. */
    public void follow(int tick, Vec3[] rest, boolean grounded, double floor) {
        if (tick == this.tick) return;
        if (this.points.length != rest.length) this.begin(rest);
        this.tick = tick;
        int links = rest.length - 1;
        for (int i = 0; i < links; i++) {
            this.turnO[i] = this.turn[i];
            this.tiltO[i] = this.tilt[i];
        }
        this.points[0] = rest[0];
        for (int step = 0; step < STEPS; step++) {
            for (int i = 0; i < links; i++) {
                Vec3 way = this.points[i + 1].subtract(this.points[i]), pose = rest[i + 1].subtract(rest[i]);
                double turn = turnOf(way), tilt = tiltOf(way), stiff = -STIFFNESS / Math.sqrt(i + 1.0), heavy = this.length[i + 1] * this.weight[i + 1] * Math.sin(tilt);
                double pullTurn = wrap(turn - turnOf(pose)) * stiff, pullTilt = wrap(tilt - tiltOf(pose)) * stiff;
                if (grounded && this.points[i + 1].y < floor) pullTilt -= heavy;
                double inertia = this.weight[i + 1] * this.length[i + 1] * this.length[i + 1];
                this.turnSpeed[i] = wrap((this.turnSpeed[i] + wrap(pullTurn) / inertia / STEPS) * DAMPING);
                this.tiltSpeed[i] = wrap((this.tiltSpeed[i] + wrap(pullTilt + GRAVITY * heavy) / inertia / STEPS) * DAMPING);
                this.turn[i] = wrap(turn + this.turnSpeed[i] / STEPS);
                this.tilt[i] = wrap(tilt + this.tiltSpeed[i] / STEPS);
                this.points[i + 1] = way(this.turn[i], this.tilt[i]).scale(this.length[i + 1]).add(this.points[i]);
            }
        }
    }

    private void begin(Vec3[] rest) {
        int count = rest.length;
        this.points = rest.clone();
        this.length = new double[count];
        this.weight = new double[count];
        this.turn = new double[count];
        this.tilt = new double[count];
        this.turnO = new double[count];
        this.tiltO = new double[count];
        this.turnSpeed = new double[count];
        this.tiltSpeed = new double[count];
        for (int i = 0; i < count; i++) {
            this.weight[i] = 0.5 + 0.5 / (i + 1);
            this.length[i] = i == 0 ? 1.0 : Math.max(0.05, rest[i].distanceTo(rest[i - 1]));
            if (i + 1 == count) continue;
            Vec3 way = rest[i + 1].subtract(rest[i]);
            this.turn[i] = turnOf(way);
            this.tilt[i] = tiltOf(way);
        }
    }

    /** Para onde este gomo aponta no mundo, entre o tick de antes e o de agora. */
    public Vec3 way(int link, float partialTick) {
        return way(this.turnO[link] + wrap(this.turn[link] - this.turnO[link]) * partialTick, this.tiltO[link] + wrap(this.tilt[link] - this.tiltO[link]) * partialTick);
    }

    private static Vec3 way(double turn, double tilt) {
        return new Vec3(Math.cos(turn) * Math.sin(tilt), Math.cos(tilt), Math.sin(turn) * Math.sin(tilt));
    }

    private static double turnOf(Vec3 way) {
        return Math.atan2(way.z, way.x);
    }

    private static double tiltOf(Vec3 way) {
        return Math.atan2(way.horizontalDistance(), way.y);
    }

    private static double wrap(double angle) {
        double turn = angle % (Math.PI * 2.0);
        return turn > Math.PI ? turn - Math.PI * 2.0 : turn < -Math.PI ? turn + Math.PI * 2.0 : turn;
    }
}
