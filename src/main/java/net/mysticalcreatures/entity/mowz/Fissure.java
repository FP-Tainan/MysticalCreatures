package net.mysticalcreatures.entity.mowz;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A fenda que corre pelo chão até alguém, um degrau alto ou três segundos, e termina num {@link EarthSpike}. */
public class Fissure extends MagicEffect {
    /** Ticks que a fenda leva para abrir cada pedaço de dois blocos. */
    static final int PER_PIECE = 5;
    static final double SPEED = 2.0 / PER_PIECE;
    private static final int REACH = 60, LINGER = 180;
    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(Fissure.class, EntityDataSerializers.BOOLEAN);
    private int closing = -1;

    public Fissure(EntityType<? extends Fissure> type, Level level) {
        super(type, level);
    }

    /** Abre a fenda deste ponto para este rumo; a altura não conta. */
    static Fissure of(LivingEntity caster, Vec3 way) {
        Fissure fissure = new Fissure(MowzEntities.FISSURE, caster.level());
        fissure.setCaster(caster);
        Vec3 flat = new Vec3(way.x, 0.0, way.z);
        flat = (flat.lengthSqr() < 1.0E-6 ? Vec3.directionFromRotation(0.0F, caster.getYRot()) : flat).normalize().scale(SPEED);
        fissure.snapTo(caster.getX(), caster.getY(), caster.getZ(), (float) -Math.toDegrees(Math.atan2(flat.x, flat.z)), 0.0F);
        fissure.setDeltaMovement(flat);
        return fissure;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RUNNING, true);
    }

    public boolean isRunning() {
        return this.entityData.get(RUNNING);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            if (this.isRunning()) dig(this);
            return;
        }
        if (this.closing >= 0 && --this.closing < 0) {
            this.discard();
            return;
        }
        if (!this.isRunning()) return;
        if (!this.step() || this.tickCount > REACH) {
            this.stab(level);
            return;
        }
        if (this.tickCount % PER_PIECE == 1) {
            Crack crack = new Crack(MowzEntities.CRACK, level);
            Vec3 at = this.position().add(this.getDeltaMovement().scale(PER_PIECE / 3.0));
            crack.snapTo(at.x, at.y, at.z, this.getYRot(), 0.0F);
            crack.setSource(this);
            level.addFreshEntity(crack);
        }
        if (this.tickCount % 8 == 1) this.sound("geomancy.rumble" + (1 + this.random.nextInt(3)), 0.5F, 1.3F);
        LivingEntity caster = this.caster();
        if (!level.getEntities(this, this.getBoundingBox().inflate(0.3), other -> other.canBeHitByProjectile() && other != caster && !(other instanceof Bluff) && !(other instanceof MagicEffect)).isEmpty()) this.stab(level);
    }

    private static void dig(Fissure fissure) {
        Geomancy.dig(fissure, fissure.level().getBlockState(fissure.getOnPos()), 10, 0.0, 0.45, 0.02, 0.25, fissure.getDeltaMovement().scale(0.4), 20);
    }

    /** Segue rente ao chão, subindo e descendo um bloco; falso = não há por onde. */
    private boolean step() {
        Vec3 next = this.position().add(this.getDeltaMovement());
        BlockHitResult hit = this.level().clip(new ClipContext(next.add(0.0, 1.1, 0.0), next.add(0.0, -1.1, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() != HitResult.Type.BLOCK || hit.isInside()) return false;
        this.setPos(hit.getLocation());
        return true;
    }

    private void stab(ServerLevel level) {
        level.addFreshEntity(EarthSpike.of(level, this.caster(), Geomancy.ground(level, this.getOnPos()), this.position(), this.getYRot()));
        this.entityData.set(RUNNING, false);
        this.closing = LINGER;
        this.setDeltaMovement(Vec3.ZERO);
    }

    /** Um pedaço da rachadura no chão, que abre junto com a passagem da fenda e some com ela. */
    public static class Crack extends MagicEffect {
        private static final EntityDataAccessor<Integer> GROWN = SynchedEntityData.defineId(Crack.class, EntityDataSerializers.INT);
        private Entity source;

        public Crack(EntityType<? extends Crack> type, Level level) {
            super(type, level);
        }

        void setSource(Fissure source) {
            this.source = source;
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(GROWN, 0);
        }

        /** Qual dos seis desenhos, do risco à rachadura inteira. */
        public int stage() {
            return Math.min(this.entityData.get(GROWN), PER_PIECE);
        }

        @Override
        public void tick() {
            super.tick();
            if (this.level().isClientSide()) return;
            if (this.source == null || this.source.isRemoved()) this.discard();
            else if (this.source instanceof Fissure fissure && fissure.isRunning() && this.stage() < PER_PIECE) this.entityData.set(GROWN, this.stage() + 1);
        }
    }
}
