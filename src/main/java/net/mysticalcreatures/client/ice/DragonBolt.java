package net.mysticalcreatures.client.ice;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * O raio que sai da boca do dragão elétrico: quinze trechos tortos, com galhos, do ponto da boca até onde ele acerta. O original
 * solta um a cada quadro e cada um dura quatro ticks, aparecendo pela boca e sumindo por ela; aqui são três por tick, sorteados
 * pelo relógio, para o mesmo instante mostrar sempre o mesmo raio.
 */
final class DragonBolt {
    private static final int SEGMENTS = 15, PER_TICK = 3, LIFE = 4;
    private static final float NOISE = 0.5F, SPREAD = 0.25F, BRANCH = 0.25F, KEEP = 0.15F, MEMORY = 0.8F;
    private static final int COLOR = ARGB.colorFromFloat(0.8F, 0.7F, 0.45F, 0.89F);

    private DragonBolt() {}

    /** O fim de um trecho, de onde o seguinte continua. */
    private record Edge(Vec3 end, Vec3 right, Vec3 back) {}

    private record Tip(Vec3 at, float progress, Vec3 drift, @Nullable Edge edge, boolean branch) {}

    static void submit(Vec3 from, Vec3 to, float time, long seed, float size, PoseStack poseStack, SubmitNodeCollector collector) {
        int now = Mth.floor(time * PER_TICK);
        List<Vec3> corners = new ArrayList<>();
        for (int slot = now - LIFE * PER_TICK + 1; slot <= now; slot++) {
            float age = (time - (float) slot / PER_TICK) / LIFE;
            if (age < 0.0F || age > 1.0F) continue;
            List<Vec3> bolt = generate(from, to, size, new Random(seed * 31L + slot * 0x9E3779B9L));
            int pieces = bolt.size() / 16, first = age > 0.5F ? (int) (pieces * (age - 0.5F) / 0.5F) : 0, last = age < 0.5F ? (int) (pieces * age / 0.5F) : pieces;
            corners.addAll(bolt.subList(first * 16, last * 16));
        }
        if (corners.isEmpty()) return;
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
            for (Vec3 corner : corners) buffer.addVertex(pose, (float) corner.x, (float) corner.y, (float) corner.z).setColor(COLOR);
        });
    }

    private static List<Vec3> generate(Vec3 from, Vec3 to, float size, Random random) {
        List<Vec3> corners = new ArrayList<>();
        Vec3 whole = to.subtract(from);
        double length = whole.length();
        Deque<Tip> queue = new ArrayDeque<>();
        queue.add(new Tip(from, 0.0F, Vec3.ZERO, null, false));
        while (!queue.isEmpty()) {
            Tip tip = queue.poll();
            Vec3 drift = tip.drift, end;
            float progress = tip.progress + 1.0F / SEGMENTS * (1.0F - NOISE + random.nextFloat() * NOISE * 2.0F);
            boolean done = progress >= 1.0F;
            if (done) {
                end = to;
            } else {
                float wide = Mth.sin(Mth.PI * progress);
                double most = SPREAD * wide * length * random.nextGaussian();
                Vec3 side = whole.cross(new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5)).normalize().scale(most * (1.0F - MEMORY));
                // na segunda metade ele volta para a reta, para acabar no alvo
                if (progress > 0.5F) side = side.add(drift.scale(wide - 1.0F));
                drift = drift.add(side);
                end = from.add(whole.scale(progress)).add(drift);
            }
            Edge edge = quads(corners, tip, end, size * (0.5F + (1.0F - progress) * 0.5F));
            if (done) break;
            if (!tip.branch || random.nextFloat() < KEEP) queue.add(new Tip(end, progress, drift, edge, tip.branch));
            while (random.nextFloat() < BRANCH * (1.0F - progress)) queue.add(new Tip(end, progress, drift, edge, true));
        }
        return corners;
    }

    /** Um trecho é uma tira de três faces, uma delas dos dois lados. */
    private static Edge quads(List<Vec3> corners, Tip tip, Vec3 end, float size) {
        Vec3 way = end.subtract(tip.at), right = way.cross(new Vec3(0.5, 0.5, 0.5)).normalize().scale(size), back = way.cross(right).normalize().scale(size), half = right.scale(0.5);
        Edge edge = tip.edge != null ? tip.edge : new Edge(tip.at, tip.at.add(right), tip.at.add(half).add(back));
        Edge next = new Edge(end, end.add(right), end.add(half).add(back));
        quad(corners, edge.end, next.end, next.right, edge.right);
        quad(corners, edge.right, next.right, next.end, edge.end);
        quad(corners, edge.right, next.right, next.back, edge.back);
        quad(corners, edge.back, next.back, next.right, edge.right);
        return next;
    }

    private static void quad(List<Vec3> corners, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        corners.add(a);
        corners.add(b);
        corners.add(c);
        corners.add(d);
    }
}
