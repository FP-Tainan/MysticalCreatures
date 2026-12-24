package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A coluna de pedra que sobe do chão com quem a ergueu em cima: a do Escultor, da altura do desafio, e a da manopla. */
public class Pillar extends Geomancy {
    static final float SPEED = 0.25F;
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.FLOAT);
    /** 1 = sobe, 0 = parada, -1 = desce. */
    private static final EntityDataAccessor<Integer> WAY = SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.INT);
    private float height, before;

    public Pillar(EntityType<? extends Pillar> type, Level level) {
        super(type, level);
        this.left = 300;
    }

    static Pillar of(LivingEntity caster, @Nullable BlockState state, Tier tier, Vec3 at) {
        Pillar pillar = new Pillar(MowzEntities.PILLAR, caster.level());
        pillar.setCaster(caster);
        pillar.setBlock(state);
        pillar.setTier(tier);
        pillar.setPos(at);
        if (caster instanceof Sculptor) pillar.left = -1;
        return pillar;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HEIGHT, 0.0F);
        builder.define(WAY, 1);
    }

    public final float height() {
        return this.entityData.get(HEIGHT);
    }

    /** A altura mostrada, um tick atrás da de verdade como quem está em cima. */
    public final float height(float partialTick) {
        return this.before + (this.height - this.before) * partialTick;
    }

    public final boolean isRising() {
        return this.entityData.get(WAY) > 0;
    }

    public final boolean isFalling() {
        return this.entityData.get(WAY) < 0;
    }

    public final void rise() {
        this.entityData.set(WAY, 1);
    }

    public final void fall() {
        this.entityData.set(WAY, -1);
    }

    /** Quantos blocos de lado. */
    public final int wide() {
        return this.tier().ordinal() + 1;
    }

    public final void stop() {
        if (!this.isRising()) return;
        this.entityData.set(WAY, 0);
        this.piece(this.height() - 1.0);
        if (this.caster() instanceof Sculptor sculptor) sculptor.setPos(this.position().add(0.0, this.height(), 0.0));
    }

    private void piece(double up) {
        Piece piece = new Piece(MowzEntities.PILLAR_PIECE, this.level());
        piece.pillar = this;
        piece.setWide(this.wide());
        piece.setPos(this.getX(), this.getY() + up, this.getZ());
        this.level().addFreshEntity(piece);
    }

    @Override
    public void tick() {
        this.before = this.height;
        this.height = this.height();
        if (this.level() instanceof ServerLevel level) {
            this.climb(level);
            if (this.isRemoved()) return;
        }
        this.setBoundingBox(this.makeBoundingBox());
        if (this.isRising()) this.carry();
        super.tick();
        if (this.isRemoved() || !(this.level() instanceof ServerLevel level)) return;
        LivingEntity caster = this.caster();
        if (caster == null || caster.isRemoved() || caster.isDeadOrDying()) this.crumble(level);
        else if (caster instanceof Sculptor && this.isRising() && this.height() >= Sculptor.HEIGHT) this.stop();
    }

    private void climb(ServerLevel level) {
        if (this.caster() instanceof Sculptor sculptor) {
            if (this.isRising() && !level.getBlockState(sculptor.blockPosition().above((int) (sculptor.getBbHeight() + 1.0F))).getCollisionShape(level, sculptor.blockPosition()).isEmpty()) this.stop();
            if (!sculptor.isFighting() && !sculptor.isTesting()) this.fall();
        }
        if (this.tickCount <= 1) this.sound("geomancy.breaklarge", 2.0F, 1.0F);
        if ((this.isRising() || this.isFalling()) && this.tickCount % 8 == 1) this.sound("geomancy.rumble" + (1 + this.random.nextInt(3)), 1.0F, 1.0F);
        float now = this.height();
        if (this.isRising()) {
            if (now == 0.0F) this.piece(-1.0);
            this.entityData.set(HEIGHT, now + SPEED);
            if (Math.floor(now + SPEED) > Math.floor(now)) this.piece(Math.floor(now + SPEED) - 1.0);
            // a rocha maior que ela, no caminho, vira parte da coluna
            if (!(this.caster() instanceof Sculptor)) for (Boulder boulder : level.getEntitiesOfClass(Boulder.class, this.getBoundingBox().deflate(0.1), boulder -> !boulder.isTravelling() && boulder.tier().ordinal() > this.tier().ordinal())) {
                this.setTier(boulder.tier());
                boulder.crumble(level);
            }
        } else if (this.isFalling()) {
            this.entityData.set(HEIGHT, now - SPEED);
            if (now - SPEED <= 0.0F) this.discard();
        }
    }

    /** Leva para cima quem está no topo. */
    private void carry() {
        double top = this.getY() + this.height();
        for (Entity other : this.level().getEntities(this, this.getBoundingBox().deflate(0.1).inflate(0.0, 1.0, 0.0), other -> other.isPickable() && !(other instanceof Geomancy) && Boulder.moves(other))) {
            double below = top - other.getY();
            // quem está ao pé dela, encostado na parede, não vai junto
            if (below < 1.5) other.move(MoverType.PISTON, new Vec3(0.0, below > 0.0 ? below : 0.1, 0.0));
        }
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        if (this.tickCount <= 1) return super.makeBoundingBox(at);
        double half = this.wide() / 2.0 - 0.05;
        return new AABB(at.x - half, at.y, at.z - half, at.x + half, at.y + Math.max(this.height() - 0.05, 0.05), at.z + half);
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return false;
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return false;
    }

    @Override
    protected float shards() {
        return 0.0F;
    }

    @Override
    public void crumble(ServerLevel level) {
        for (int i = 0; i < Math.min((this.tier().ordinal() + 1) * this.height() * 0.25F, 30.0F); i++) {
            Vec3 at = new Vec3(this.random.nextFloat() * this.tier().ordinal() + 0.1, 0.0, 0.0).yRot(this.random.nextFloat() * (float) Math.PI * 2.0F).add(0.0, this.height() * this.random.nextFloat(), 0.0);
            Vec3 way = at.normalize();
            PopBlock.fling(level, this.position().add(at.x, at.y + 0.5, at.z), this.block(), new Vec3(way.x, 0.2 + this.random.nextFloat() * 0.6, way.z));
        }
        super.crumble(level);
    }

    /** Lascas da coluna inteira, e não só do pé. */
    @Override
    protected void chips() {
        BlockParticleOption chip = new BlockParticleOption(ParticleTypes.BLOCK, this.block());
        for (int i = 0; i < Math.min(10.0F * this.wide() * this.height(), 1200.0F); i++) {
            Vec3 at = this.burst(0.7 * this.wide()).add(0.0, this.height() * this.random.nextFloat(), 0.0);
            this.level().addParticle(chip, this.getX() + at.x, this.getY() + 0.5 + at.y, this.getZ() + at.z, at.x, at.y / Math.max(this.height(), 1.0F), at.z);
        }
    }

    /** Um degrau maciço da coluna: um por bloco de altura, para o jogo achar no que se pisa lá em cima. */
    public static class Piece extends Entity {
        private static final EntityDataAccessor<Integer> WIDE = SynchedEntityData.defineId(Piece.class, EntityDataSerializers.INT);
        private @Nullable Pillar pillar;

        public Piece(EntityType<? extends Piece> type, Level level) {
            super(type, level);
        }

        private void setWide(int wide) {
            this.entityData.set(WIDE, wide);
            this.setBoundingBox(this.makeBoundingBox());
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            builder.define(WIDE, 1);
        }

        @Override
        public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
            super.onSyncedDataUpdated(accessor);
            if (WIDE.equals(accessor)) this.setBoundingBox(this.makeBoundingBox());
        }

        @Override
        public void tick() {
            super.tick();
            if (this.level().isClientSide()) return;
            if (this.pillar == null || this.pillar.isRemoved() || this.pillar.isFalling() && this.pillar.height() + this.pillar.getY() < this.getY() + 1.0) this.discard();
            else if (this.pillar.wide() != this.entityData.get(WIDE)) this.setWide(this.pillar.wide());
        }

        @Override
        protected AABB makeBoundingBox(Vec3 at) {
            double half = this.entityData.get(WIDE) / 2.0;
            return new AABB(at.x - half, at.y, at.z - half, at.x + half, at.y + 1.0, at.z + half);
        }

        @Override
        public boolean canBeCollidedWith(@Nullable Entity other) {
            return !(other instanceof Pillar) && !(other instanceof Piece);
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            return false;
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            this.discard();
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {}
    }
}
