package net.mysticalcreatures.entity.mowz;

import java.util.List;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Um degrau do desafio do Escultor. Cada um escolhe onde nasce o seguinte, até a altura da coluna, e só brota quando ela chega lá; na luta eles giram em volta
 * dele e viram munição. Os de terra se desfazem debaixo de quem demora.
 */
public class CourseRock extends Boulder {
    public static final int CRUMBLE = 35;
    private static final int TRIES = 12, REPLACED = 40;
    private static final double GRAVITY = 0.08;
    private static final EntityDataAccessor<Boolean> CRUMBLING = SynchedEntityData.defineId(CourseRock.class, EntityDataSerializers.BOOLEAN);
    /** O degrau que vem depois deste no caminho principal. */
    private @Nullable CourseRock next;
    private boolean joined, main, descending, spread;
    /** Entrou no lugar de um que se foi; conta os ticks até brotar. */
    private int wait = -1;
    private float orbit;
    /** De terra: quantos do mesmo tipo ainda vêm em seguida; negativo = de pedra. */
    private int brittle = -1;
    private int crumble = CRUMBLE;
    /** Há quantos ticks o caminho principal está preso aqui, cercado pelos laterais. */
    private int stuck;

    public CourseRock(EntityType<? extends CourseRock> type, Level level) {
        super(type, level);
        this.left = -1;
    }

    static CourseRock of(Sculptor sculptor, Tier tier, int brittle, Vec3 at) {
        CourseRock rock = new CourseRock(MowzEntities.COURSE_ROCK, sculptor.level());
        rock.shaped(sculptor, (brittle < 0 ? Blocks.STONE : Blocks.DIRT).defaultBlockState(), tier, at);
        rock.brittle = brittle;
        return rock;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CRUMBLING, false);
    }

    /** Alguém pisou no de terra e ele treme até se desfazer. */
    public final boolean isCrumbling() {
        return this.entityData.get(CRUMBLING);
    }

    final boolean isBrittle() {
        return this.brittle >= 0;
    }

    final void setMain() {
        this.main = true;
    }

    /** Leva para o chão quem passou no desafio. */
    final void descend() {
        this.descending = true;
        this.entityData.set(CRUMBLING, false);
        if (this.sculptor() != null) this.sculptor().rocks.remove(this);
    }

    private @Nullable Sculptor sculptor() {
        return this.caster() instanceof Sculptor sculptor ? sculptor : null;
    }

    @Override
    protected boolean startsActive() {
        return false;
    }

    @Override
    protected boolean reachesDown() {
        return false;
    }

    @Override
    protected float shotRing() {
        return 4.0F;
    }

    @Override
    protected float shards() {
        return 0.2F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isRemoved() || !(this.level() instanceof ServerLevel level)) return;
        Sculptor sculptor = this.sculptor();
        Pillar pillar = sculptor == null ? null : sculptor.pillar();
        if (this.tickCount > 2 && (sculptor == null || sculptor.isDeadOrDying() || pillar == null || pillar.isRemoved() || pillar.isFalling() && !this.descending)) {
            this.crumble(level);
            return;
        }
        if (sculptor == null) return;
        if (!this.joined) {
            this.joined = true;
            sculptor.rocks.add(this);
        }
        if (!this.isTravelling()) {
            boolean hunts = sculptor.getTarget() != null;
            this.orbit = Math.clamp(this.orbit + (hunts ? 0.001F : -0.001F), 0.0F, 0.02F);
            if (hunts) this.setPos(this.position().subtract(sculptor.position()).yRot(this.orbit).add(sculptor.position()));
        }
        if (this.wait >= 0) {
            if (this.wait-- == 0) this.activate();
        } else if (pillar != null) {
            if (!this.spread && this.tickCount >= 2) this.branch(level, sculptor, pillar);
            // com a coluna parada, quem ficou para trás brota sozinho
            if (!this.isActive() && (pillar.getY() + pillar.height() >= this.getY() || !pillar.isRising() && this.getY() - pillar.getY() < pillar.tickCount)) this.activate();
        }
        if (this.descending) {
            this.move(MoverType.SELF, new Vec3(0.0, -0.25, 0.0));
            if (level.getBlockCollisions(this, this.getBoundingBox().inflate(0.1)).iterator().hasNext()) this.discard();
            return;
        }
        if (this.isBrittle() && this.isActive()) this.crack(level, sculptor);
    }

    private void crack(ServerLevel level, Sculptor sculptor) {
        if (!this.isCrumbling()) {
            AABB box = this.getBoundingBox(), top = new AABB(box.minX, box.maxY - 0.5, box.minZ, box.maxX, box.maxY + 0.5, box.maxZ).inflate(-0.1, 0.0, -0.1);
            if (level.getEntities(this, top, other -> other.isPickable() && !(other instanceof Boulder) && other.getY() >= this.getY() + 0.2 && other.onGround()).isEmpty()) return;
            this.entityData.set(CRUMBLING, true);
            this.sound("sculptor.platform_crumble", 1.0F, 1.0F);
            return;
        }
        if (--this.crumble > 0) return;
        this.crumble(level);
        this.replace(level, sculptor);
    }

    /** Outro igual brota no lugar dois segundos depois. */
    private void replace(ServerLevel level, Sculptor sculptor) {
        CourseRock rock = of(sculptor, this.tier(), this.brittle, this.position());
        rock.wait = REPLACED;
        level.addFreshEntity(rock);
    }

    @Override
    public void shoot(ServerLevel level, Vec3 way) {
        super.shoot(level, way);
        if (this.sculptor() != null) this.replace(level, this.sculptor());
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (this.sculptor() != null) this.sculptor().rocks.remove(this);
    }

    // ---------------------------------------------------------------- o percurso

    /** De 0 no chão a 1 no alto da coluna. */
    private double climbed(Pillar pillar) {
        return (this.getY() + this.getBbHeight() - pillar.getY()) / Sculptor.HEIGHT;
    }

    static double fit(double value, double low, double high, double from, double to) {
        return from + Math.clamp((value - low) / (high - low), 0.0, 1.0) * (to - from);
    }

    /** Quantos caminhos saem daqui: um lateral pode acabar, e qualquer um pode se dividir. */
    private void branch(ServerLevel level, Sculptor sculptor, Pillar pillar) {
        this.spread = true;
        if (!this.main && this.random.nextFloat() < fit(sculptor.paths, 3.0, 7.0, 0.0, 0.33)) {
            sculptor.paths--;
            return;
        }
        int count = this.random.nextFloat() < fit(sculptor.paths, 1.0, 5.0, 0.27, 0.0) ? 2 : 1;
        for (int i = 0; i < count; i++) if (this.follow(level, sculptor, pillar) && i > 0) sculptor.paths++;
    }

    private CourseRock sprout(Sculptor sculptor, Pillar pillar) {
        double climbed = this.climbed(pillar);
        int tier = (int) (Math.pow(this.random.nextFloat(), this.isBrittle() ? 2.0 : 2.6) * (Tier.values().length - 2) + 1.0);
        if (climbed > (this.isBrittle() ? 0.85 : 0.75) && tier == 3) tier = 1;
        int brittle = this.isBrittle() ? this.brittle - 1 : climbed > 0.45 && this.random.nextFloat() < 0.15F ? this.random.nextInt(2) : -1;
        return of(sculptor, Tier.values()[tier], Math.max(brittle, -1), this.position());
    }

    private boolean follow(ServerLevel level, Sculptor sculptor, Pillar pillar) {
        CourseRock rock = this.sprout(sculptor, pillar);
        AABB column = pillar.getBoundingBox();
        column = new AABB(column.minX, column.minY, column.minZ, column.maxX, pillar.getY() + Sculptor.HEIGHT, column.maxZ);
        // preso há um segundo, o principal aceita pedras mais juntas: sem ele não há como subir
        boolean tight = this.stuck > 20;
        for (int i = 0; i < TRIES; i++) {
            if (this.climbed(pillar) < 1.0) {
                rock.setPos(this.onward(rock, sculptor, pillar));
            } else {
                // no alto, só falta chegar perto dele
                if (this.position().subtract(sculptor.position()).horizontalDistance() <= 4.0) return false;
                rock.setPos(this.inward(rock, sculptor));
            }
            AABB box = rock.getBoundingBox();
            if (column.intersects(box) || level.getBlockCollisions(rock, box).iterator().hasNext() || !level.getEntitiesOfClass(CourseRock.class, tight ? box : box.inflate(0.7, 1.0, 0.7), other -> other != this).isEmpty()) continue;
            List<CourseRock> near = tight ? List.of() : level.getEntitiesOfClass(CourseRock.class, box.inflate(4.0, 2.7, 4.0).move(0.0, -2.7, 0.0));
            if (near.stream().anyMatch(other -> other != rock && rock.blocks(other))) continue;
            level.addFreshEntity(rock);
            if (this.main && this.next == null) {
                this.next = rock;
                rock.setMain();
            }
            return true;
        }
        // o caminho principal não pode acabar: tenta de novo no próximo tick
        if (this.main) {
            this.spread = false;
            this.stuck++;
        }
        return false;
    }

    /** O lugar do próximo: para o lado, dentro do raio do percurso, e até 2,4 blocos acima. */
    private Vec3 onward(CourseRock rock, Sculptor sculptor, Pillar pillar) {
        EntityDimensions mine = size(this.tier()), its = size(rock.tier());
        Vec3 at = this.position();
        double dx = sculptor.getX() - at.x, dz = sculptor.getZ() - at.z, away = Math.sqrt(dx * dx + dz * dz);
        double far = Mth.nextFloat(this.random, 2.0F, 4.0F) + mine.width() / 2.0F + its.width() / 2.0F;
        double up = Mth.nextFloat(this.random, 0.0F, 2.4F) - (its.height() - mine.height());
        double radius = Sculptor.radiusAt(at.y + up + its.height() - pillar.getY());
        double base = -Math.toDegrees(Math.atan2(dz, dx));
        double least = Math.min(Math.pow(3.0, 3.0 - away), 1.0) * 90.0, most = 180.0 - Math.min(Math.pow(3.0, away - radius), 1.0) * 90.0;
        double turn = least + this.random.nextFloat() * (most - least);
        if (this.random.nextBoolean()) turn = -turn;
        turn *= 1.0 - Math.pow(this.climbed(pillar), 5.0) * 0.75;
        Vec3 to = at.add(new Vec3(far, up, 0.0).yRot((float) Math.toRadians(base + turn)));
        Vec3 middle = new Vec3(sculptor.getX(), to.y, sculptor.getZ());
        if (to.distanceToSqr(middle) > radius * radius) to = middle.add(to.subtract(middle).normalize().scale(radius));
        double top = pillar.getY() + Sculptor.HEIGHT - its.height();
        return to.y > top ? new Vec3(to.x, top, to.z) : to;
    }

    private Vec3 inward(CourseRock rock, Sculptor sculptor) {
        double far = Mth.nextFloat(this.random, 1.0F, 4.0F) + size(this.tier()).width() / 2.0F + size(rock.tier()).width() / 2.0F;
        Vec3 way = sculptor.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
        return this.position().add(way.scale(far));
    }

    /** Este ficaria no meio do pulo daquele degrau para o seguinte. */
    private boolean blocks(CourseRock from) {
        CourseRock to = from.next;
        if (to == null) return false;
        EntityDimensions mine = size(from.tier()), its = size(to.tier());
        Vec3 way = to.position().subtract(from.position()).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 start = from.position().add(0.0, mine.height(), 0.0).add(way.scale(mine.width() / 2.0F)), end = to.position().add(0.0, its.height(), 0.0).add(way.scale(-its.width() / 2.0F));
        double time = (1.0 + Math.sqrt(Math.max(1.0 - 4.0 * GRAVITY * (end.y - start.y), 0.0))) / (2.0 * GRAVITY);
        Vec3 leap = new Vec3((end.x - start.x) / time, 1.0, (end.z - start.z) / time);
        AABB box = size(this.tier()).makeBoundingBox(this.position());
        for (int i = 0; i < 5; i++) {
            double now = time / 5.0 * i;
            if (box.intersects(EntityTypes.PLAYER.getDimensions().makeBoundingBox(start.add(leap.scale(now)).add(0.0, -GRAVITY * now * now, 0.0)).expandTowards(0.0, 0.5, 0.0))) return true;
        }
        return false;
    }
}
