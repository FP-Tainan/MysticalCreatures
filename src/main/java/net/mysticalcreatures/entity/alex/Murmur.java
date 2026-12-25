package net.mysticalcreatures.entity.alex;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.BodyPart;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * O murmur: de longe, uma mulher parada no escuro das cavernas fundas. A cabeça se solta do corpo na ponta de um pescoço sem fim, dá uma
 * volta e vai morder a presa onde ela estiver.
 */
public final class Murmur extends AlexCreature implements BodyPart.Body {
    /** Onde a cabeça está, a partir dos pés do corpo. */
    private static final EntityDataAccessor<Vector3fc> HEAD = SynchedEntityData.defineId(Murmur.class, EntityDataSerializers.VECTOR3);
    private static final EntityDimensions SKULL = EntityDimensions.scalable(0.55F, 0.55F);
    /** Quantos ticks rodeia antes do bote, o quanto a mordida tira, de quão perto, e até onde o pescoço vai. */
    public static final int CIRCLES = 30;
    private static final float BITE = 5.0F;
    private static final double NEAR = 1.5, NECK = 64.0, WALKS = 16.0;
    /** O pescoço sai desta altura abaixo do alto do corpo, e a cabeça descansa este tanto acima dele. */
    private static final double COLLAR = 0.4, CHIN = 0.55;
    private final BodyPart[] parts = new BodyPart[1];
    private Vec3 skull = Vec3.ZERO, way = Vec3.ZERO, shown, shownBefore, hair, hairBefore;
    private int hunt, chew, stuck;

    public Murmur(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.shown = this.shownBefore = this.rest();
        this.hair = this.hairBefore = Vec3.ZERO;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HEAD, new Vector3f(0.0F, 1.6F, 0.0F));
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return Murmur.this.getTarget() == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, true, null));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, 30, false, true, null));
    }

    // ---------------------------------------------------------------- a cabeça solta

    /** Onde a cabeça descansa, a partir dos pés. */
    private Vec3 rest() {
        return new Vec3(0.0, this.getBbHeight() - COLLAR + CHIN, 0.0);
    }

    /** Onde ela está agora, a partir dos pés do corpo. */
    public Vec3 head() {
        return new Vec3(this.entityData.get(HEAD));
    }

    public boolean isAngry() {
        return this.marked(ACTIVE);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.skull == Vec3.ZERO) this.skull = this.position().add(this.head());
        if (this.chew > 0) this.chew--;
        this.hold(target);
        double far = target == null ? 0.0 : this.distanceTo(target);
        if (target == null) {
            this.hunt = 0;
            this.mark(ACTIVE, false);
        } else {
            if (this.hunt++ == 0) this.voice("murmur_neck", 1.5F, 0.9F + this.random.nextFloat() * 0.2F);
            // o corpo só anda quando o pescoço já foi longe, ou quando a cabeça não acha caminho
            if (this.hunt > CIRCLES && (far > WALKS || this.stuck > 40)) {
                if (this.tickCount % 10 == 0) this.navigation.moveTo(target, 1.35);
            } else if (!this.navigation.isDone()) {
                this.navigation.stop();
            }
        }
        if (target == null || this.chew > 0 || far > NECK || this.stuck > 40) this.retreat(target != null);
        else this.lunge(level, target);
        Vec3 off = this.skull.subtract(this.position());
        this.entityData.set(HEAD, off.toVector3f());
    }

    /** Volta para cima dos ombros, atravessando o que houver. */
    private void retreat(boolean hunting) {
        Vec3 home = this.position().add(this.rest()), way = home.subtract(this.skull);
        double far = way.length(), speed = hunting ? 0.3 : 0.15 + Math.min(far * 0.02, 0.4);
        this.way = Vec3.ZERO;
        this.skull = far <= speed ? home : this.skull.add(way.scale(speed / far));
        if (far <= speed) this.stuck = 0;
    }

    private void lunge(ServerLevel level, LivingEntity target) {
        Vec3 eyes = target.getEyePosition(), to = eyes;
        double speed = 0.42;
        if (this.hunt <= CIRCLES) {
            // sai do corpo rodando em volta dele, mais alto que a presa
            float angle = this.hunt * 12.0F * Mth.DEG_TO_RAD;
            to = this.position().add(this.rest()).add(-Mth.sin(angle) * 2.5, 2.0, Mth.cos(angle) * 2.5);
            speed = 0.3;
        } else if (!this.isAngry()) {
            this.mark(ACTIVE, true);
            this.voice("murmur_anger", 1.5F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        Vec3 middle = this.skull.add(0.0, SKULL.height() * 0.5, 0.0), course = to.subtract(middle);
        double far = course.length();
        Vec3 wanted = far < 1.0E-3 ? Vec3.ZERO : course.scale(Math.min(speed, far) / far);
        this.way = this.way.add(wanted.subtract(this.way).scale(0.3));
        this.fly(level);
        if (this.hunt > CIRCLES && eyes.distanceTo(this.skull.add(0.0, SKULL.height() * 0.5, 0.0)) < NEAR) {
            this.voice("murmur_attack", 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
            this.wound(level, target, BITE);
            this.chew = 5 + this.random.nextInt(15);
        }
    }

    /** Vai até onde cabe; contra a parede, escorrega por ela. */
    private void fly(ServerLevel level) {
        Vec3 before = this.skull;
        for (Vec3 step : new Vec3[] {new Vec3(0.0, this.way.y, 0.0), new Vec3(this.way.x, 0.0, 0.0), new Vec3(0.0, 0.0, this.way.z)}) {
            Vec3 at = this.skull.add(step);
            AABB box = SKULL.makeBoundingBox(at).deflate(0.05);
            // de dentro da pedra ela sempre pode sair
            if (level.noCollision(this, box) || !level.noCollision(this, SKULL.makeBoundingBox(this.skull).deflate(0.05))) this.skull = at;
        }
        boolean slow = this.skull.distanceToSqr(before) < 0.05 * 0.05;
        this.stuck = slow ? this.stuck + 1 : Math.max(0, this.stuck - 2);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        if (this.level() instanceof ServerLevel level) {
            if (this.isDeadOrDying()) BodyPart.detach(this.parts);
            else BodyPart.attach(level, this, this.parts);
        }
        this.shownBefore = this.shown;
        Vec3 now = this.head();
        // o servidor manda o lugar a cada tick; o desenho o segue de perto, sem trancos
        this.shown = this.level().isClientSide() ? this.shown.lerp(now, 0.6) : now;
        this.hairBefore = this.hair;
        Vec3 world = this.position().add(this.shown);
        this.hair = this.hair == Vec3.ZERO || this.hair.distanceToSqr(world) > 100.0 ? world : this.hair.lerp(world, 0.25);
        if (this.hairBefore == Vec3.ZERO) this.hairBefore = this.hair;
        this.leans.toward(Lean.ANGRY, this.isAngry() || this.isDeadOrDying(), 1.0F, 5.0F);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!this.level().isClientSide()) BodyPart.detach(this.parts);
        super.remove(reason);
    }

    @Override
    public int partCount() {
        return this.isDeadOrDying() ? 0 : 1;
    }

    @Override
    public Vec3 partAt(int index) {
        return this.position().add(this.head());
    }

    @Override
    public EntityDimensions partSize(int index) {
        return SKULL;
    }

    /** O golpe na cabeça vale metade. */
    @Override
    public float partShare(int index) {
        return 0.5F;
    }

    /** O tanto que o passo ergue os ombros. */
    private double bounce(float partialTick) {
        return Math.abs(Math.sin(this.walkAnimation.position(partialTick) * 0.9F) * this.walkAnimation.speed(partialTick) * 0.25);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        AlexLook alex = look.alex;
        double bounce = this.bounce(partialTick);
        Vec3 collar = new Vec3(0.0, this.getBbHeight() - COLLAR + bounce, 0.0), at = this.shownBefore.lerp(this.shown, partialTick);
        float body = Mth.rotLerp(partialTick, this.yBodyRotO, this.yBodyRot);
        if (this.deathTime > 0) {
            // o corpo tomba de lado, e a cabeça cai com ele
            float fall = Math.min(Mth.sqrt((this.deathTime + partialTick - 1.0F) / 20.0F * 1.6F), 1.0F);
            collar = collar.add(fall * 0.1F, fall * 0.4F, 0.0).zRot(fall * Mth.HALF_PI).yRot(-body * Mth.DEG_TO_RAD);
            at = at.lerp(collar, fall);
        } else {
            at = at.add(0.0, bounce, 0.0);
        }
        // de volta aos ombros, o pescoço desce reto
        if (at.subtract(collar).horizontalDistance() <= 0.06) collar = new Vec3(at.x, collar.y, at.z);
        alex.from = collar;
        alex.to = at;
        LivingEntity prey = this.held();
        if (prey != null && this.deathTime == 0) {
            Vec3 sees = prey.getEyePosition(partialTick).subtract(this.getPosition(partialTick)).subtract(at);
            alex.headYaw = (float) (Mth.atan2(sees.z, sees.x) * Mth.RAD_TO_DEG) - 90.0F;
            alex.headHeight = (float) (-Mth.atan2(sees.y, sees.horizontalDistance()) * Mth.RAD_TO_DEG);
        } else {
            alex.headYaw = Mth.rotLerp(partialTick, this.yHeadRotO, this.yHeadRot);
            alex.headHeight = this.getXRot(partialTick);
        }
        alex.hair = this.hairBefore.lerp(this.hair, partialTick).subtract(this.getPosition(partialTick).add(this.shownBefore.lerp(this.shown, partialTick)));
    }

    /** Só geme parada. */
    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getAmbientSound() {
        return this.getTarget() == null ? super.getAmbientSound() : null;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Murmur || super.considersEntityAsAlly(other);
    }
}
