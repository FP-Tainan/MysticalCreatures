package net.mysticalcreatures.entity.alex;

import net.minecraft.core.PositionAndRotation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.ai.control.StandardLookControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.BodyPart;
import net.mysticalcreatures.entity.ice.IceLook;

/**
 * Quem é uma cabeça e uma fila de pedaços atrás dela. Os dois lados refazem o corpo sozinhos a partir do {@link Trail rastro} da cabeça;
 * no mundo, cada pedaço tem a sua caixa, que recebe os golpes.
 */
public abstract class Segmented extends AlexCreature implements BodyPart.Body {
    /** Daqui em diante a cabeça não andou: passou por um portal. */
    private static final double SNAP = 9.0;
    private Trail trail = new Trail();
    private Vec3[] now = new Vec3[0], before = this.now;
    private double[] along = new double[0];
    private final BodyPart[] parts = new BodyPart[AlexLook.Links.MOST];

    protected Segmented(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        // a cabeça segue o rumo do corpo; o jogo a endireitaria a cada tick
        this.lookControl = new StandardLookControl(this) {
            @Override
            public void tick() {}
        };
    }

    /** O pulo por um portal não desliza de um lado ao outro no cliente. */
    @Override
    public void onInterpolationStart(InterpolationHandler interpolation) {
        super.onInterpolationStart(interpolation);
        PositionAndRotation to = interpolation.target();
        if (to == null || to.position().distanceToSqr(this.position()) < SNAP * SNAP) return;
        interpolation.cancel();
        this.snapTo(to.position(), to.yRot(), to.xRot());
    }

    /** Quantos pedaços há atrás da cabeça. */
    public abstract int links();

    /** Quanto espaço há entre este pedaço e o da frente. */
    protected abstract double gap(int index);

    protected abstract float linkSize(int index);

    protected abstract boolean isTail(int index);

    protected final Trail trail() {
        return this.trail;
    }

    protected final void setTrail(Trail trail) {
        this.trail = trail;
        this.now = this.before = new Vec3[0];
    }

    /** O meio da base deste pedaço, no mundo. */
    public final Vec3 link(int index) {
        return index < this.now.length ? this.now[index] : this.position();
    }

    @Override
    protected void tickBody() {
        this.layBody();
        if (this.level() instanceof ServerLevel level) {
            if (this.isDeadOrDying()) BodyPart.detach(this.parts);
            else BodyPart.attach(level, this, this.parts);
        }
    }

    private void layBody() {
        int count = Math.min(this.links(), AlexLook.Links.MOST);
        Vec3 head = this.position();
        if (this.trail.isEmpty()) this.trail.lay(head, Vec3.directionFromRotation(0.0F, this.getYRot()).scale(-1.0));
        this.trail.follow(head);
        boolean fresh = this.now.length != count;
        if (this.along.length != count) this.along = new double[count];
        double walked = 0.0;
        for (int i = 0; i < count; i++) this.along[i] = walked += this.gap(i);
        this.before = this.now;
        this.now = new Vec3[count];
        this.trail.place(head, this.along, this.now);
        if (fresh) this.before = this.now;
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (!this.level().isClientSide()) BodyPart.detach(this.parts);
    }

    // ---------------------------------------------------------------- as caixas

    @Override
    public int partCount() {
        return Math.min(this.now.length, this.parts.length);
    }

    @Override
    public Vec3 partAt(int index) {
        return this.link(index);
    }

    @Override
    public EntityDimensions partSize(int index) {
        float size = this.linkSize(index) * this.getScale();
        return EntityDimensions.scalable(this.linkWidth() * size, this.linkHeight() * size);
    }

    protected abstract float linkWidth();

    protected abstract float linkHeight();

    @Override
    public float partShare(int index) {
        return 1.0F;
    }

    // ---------------------------------------------------------------- o desenho

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        AlexLook.Links links = look.alex.links;
        links.count = Math.min(this.now.length, this.before.length);
        Vec3 head = this.getPosition(partialTick), front = head;
        for (int i = 0; i < links.count; i++) {
            Vec3 from = this.before[i], to = this.now[i];
            // o que passou por um portal não desliza de um lado ao outro
            Vec3 at = from.distanceToSqr(to) > 16.0 ? to : from.lerp(to, partialTick);
            links.x[i] = (float) (at.x - head.x);
            links.y[i] = (float) (at.y - head.y);
            links.z[i] = (float) (at.z - head.z);
            Vec3 way = front.subtract(at);
            if (way.lengthSqr() > 36.0 && i > 0) {
                links.yaw[i] = links.yaw[i - 1];
                links.pitch[i] = links.pitch[i - 1];
            } else {
                links.yaw[i] = way.horizontalDistanceSqr() < 1.0E-6 && i > 0 ? links.yaw[i - 1] : (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
                links.pitch[i] = (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
            }
            links.size[i] = this.linkSize(i);
            links.tail[i] = this.isTail(i);
            links.hurt[i] = false;
            links.glow[i] = 1.0F;
            links.roll[i] = 0.0F;
            front = at;
        }
    }
}
