package net.mysticalcreatures.entity.mowz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** A rocha que brota do chão e fica pairando: dá para subir nela, e um soco de quem tem a geomancia a arremessa. */
public class Boulder extends Geomancy {
    public static final int GREEN = 0xD4FF63;
    private static final EntityDataAccessor<Boolean> ACTIVE = SynchedEntityData.defineId(Boulder.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3fc> SHOT = SynchedEntityData.defineId(Boulder.class, EntityDataSerializers.VECTOR3);
    /** O balanço de cada uma, para não andarem juntas. */
    public final float sway = this.random.nextFloat() * 8.0F;
    private final List<Entity> riders = new ArrayList<>();
    private final Set<Entity> struck = new HashSet<>();
    /** Há quantos ticks ela brotou. */
    private int risen;
    private boolean travelling;

    public Boulder(EntityType<? extends Boulder> type, Level level) {
        super(type, level);
        this.left = 1200;
    }

    /** Uma rocha deste tamanho, feita deste bloco, com os pés neste ponto. */
    public static Boulder of(LivingEntity caster, @Nullable BlockState state, Tier tier, Vec3 at) {
        return new Boulder(MowzEntities.BOULDER, caster.level()).shaped(caster, state, tier, at);
    }

    final Boulder shaped(LivingEntity caster, @Nullable BlockState state, Tier tier, Vec3 at) {
        this.setCaster(caster);
        this.setBlock(state);
        this.setTier(tier);
        this.refreshDimensions();
        this.setPos(at);
        return this;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTIVE, false);
        builder.define(SHOT, new Vector3f());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (SHOT.equals(accessor) && this.level().isClientSide()) {
            Vec3 way = new Vec3(this.entityData.get(SHOT));
            if (way.lengthSqr() < 1.0E-6 || this.travelling) return;
            this.travelling = true;
            this.setDeltaMovement(way);
            Vec3 back = way.normalize().scale(-1.0);
            this.level().addParticle(Puff.of(Puff.Sprite.RING, GREEN, 0.0, (1.0 + 0.5 * this.getBbWidth()) * 0.8 * this.shotRing(), (int) (5.0F + 2.0F * this.getBbWidth())).alpha(0.7), true, true,
                    this.getX() + back.x, this.getY() + 0.5 + back.y, this.getZ() + back.z, 0.0, 0.0, 0.0);
        }
        this.refreshDimensions();
    }

    // ---------------------------------------------------------------- tamanho

    /** Largura e altura de cada tamanho. */
    static EntityDimensions size(Tier tier) {
        return switch (tier) {
            case NONE, SMALL -> EntityDimensions.scalable(1.0F, 1.0F);
            case MEDIUM -> EntityDimensions.scalable(2.0F, 1.5F);
            case LARGE -> EntityDimensions.scalable(3.0F, 2.5F);
            case HUGE -> EntityDimensions.scalable(4.0F, 3.5F);
        };
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size(this.tier());
    }

    /** Parada, a caixa desce meio bloco, para quem anda poder subir nela. */
    protected boolean reachesDown() {
        return !this.travelling;
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        AABB box = super.makeBoundingBox(at);
        if (this.tier() == Tier.HUGE && this.risen < this.riseTicks()) {
            return new AABB(box.minX, at.y - 0.5, box.minZ, box.maxX, at.y + this.risen / (double) this.riseTicks() * 3.5, box.maxZ);
        }
        if (this.reachesDown()) return box.expandTowards(0.0, -0.5, 0.0);
        if (!this.travelling) return box;
        return switch (this.tier()) {
            case MEDIUM -> box.deflate(0.15);
            case LARGE -> box.deflate(0.35);
            case HUGE -> box.deflate(0.6);
            default -> box;
        };
    }

    final int riseTicks() {
        return switch (this.tier()) {
            case NONE, SMALL -> 4;
            case MEDIUM -> 8;
            case LARGE -> 12;
            case HUGE -> 90;
        };
    }

    /** Cabe aqui sem atravessar outra rocha nem bloco nenhum. */
    final boolean fits(ServerLevel level) {
        AABB box = this.getBoundingBox().deflate(0.01);
        return level.getEntitiesOfClass(Boulder.class, box, other -> other != this).isEmpty() && level.noCollision(this, box);
    }

    // ---------------------------------------------------------------- brotar

    public final void activate() {
        this.entityData.set(ACTIVE, true);
    }

    /** Já se vê e segura quem pisa nela. */
    public final boolean isActive() {
        return this.entityData.get(ACTIVE);
    }

    public final boolean isRisen() {
        return this.risen >= this.riseTicks();
    }

    public final int risen() {
        return this.risen;
    }

    public final boolean isTravelling() {
        return this.travelling;
    }

    protected boolean startsActive() {
        return true;
    }

    /** Quanto o anel do arremesso cresce. */
    protected float shotRing() {
        return 1.0F;
    }

    @Override
    public void tick() {
        ServerLevel level = this.level() instanceof ServerLevel server ? server : null;
        if (level != null && this.tickCount == 1 && this.startsActive()) this.activate();
        super.tick();
        if (this.isRemoved()) return;
        this.setBoundingBox(this.makeBoundingBox());
        if (this.isActive()) {
            if (this.risen < this.riseTicks() + 2) this.lift();
            this.grow(level);
            this.risen++;
        }
        if (level != null && (this.caster() == null || this.caster().isRemoved())) {
            this.crumble(level);
            return;
        }
        this.findRiders();
        if (!this.travelling) return;
        this.move(MoverType.SELF, this.getDeltaMovement());
        for (Entity rider : this.riders) if (moves(rider)) rider.move(MoverType.SHULKER_BOX, this.getDeltaMovement().add(0.0, 0.1, 0.0));
        if (level != null) this.crash(level);
    }

    /** No servidor todos se mexem; no cliente, só quem ele mesmo comanda. */
    static boolean moves(Entity entity) {
        return !entity.level().isClientSide() || entity.isLocalInstanceAuthoritative();
    }

    /** Quem está em cima sobe junto enquanto ela brota. */
    protected void lift() {
        double up = this.tier() == Tier.HUGE ? 0.6 : 2.0 * Math.pow(2.0, -this.risen * (0.6 - 0.1 * this.tier().ordinal()));
        for (Entity other : this.level().getEntities(this, this.getBoundingBox(), other -> other.isPickable() && !(other instanceof Geomancy) && !(other instanceof Sculptor && other == this.caster()))) {
            if (moves(other)) other.move(MoverType.SHULKER_BOX, new Vec3(0.0, up, 0.0));
        }
    }

    private void grow(@Nullable ServerLevel level) {
        Tier tier = this.tier();
        float wide = this.getBbWidth();
        if (level != null) {
            if (this.risen == 1) switch (tier) {
                case NONE, SMALL -> {
                    this.rumble("geomancy.smallcrash", 1.3F);
                    this.rumble("geomancy.hitsmall", 1.0F);
                }
                case MEDIUM -> {
                    this.rumble("geomancy.hitmedium2", 1.5F);
                    this.rumble("geomancy.hitsmall", 0.8F);
                }
                case LARGE -> {
                    this.rumble("geomancy.hitmedium", 0.9F);
                    this.rumble("geomancy.hitbig", 1.5F);
                    Shake.send(level, this.position(), 10.0F, 0.05F, 0, 20);
                }
                case HUGE -> {
                    this.rumble("geomancy.hitbig", 0.5F);
                    this.rumble("geomancy.rumble1", 0.8F);
                    Shake.send(level, this.position(), 15.0F, 0.05F, 50, 30);
                }
            }
            if (this.risen == 30 && tier == Tier.HUGE) this.rumble("geomancy.rumble2", 0.7F);
            return;
        }
        BlockParticleOption chip = new BlockParticleOption(ParticleTypes.BLOCK, this.block());
        if (this.risen == 1) {
            for (int i = 0; i < 20.0F * wide; i++) {
                Vec3 at = new Vec3(this.random.nextFloat() * 1.3 * wide, 0.0, 0.0).yRot(this.random.nextFloat() * (float) Math.PI * 2.0F);
                this.level().addParticle(chip, this.getX() + at.x, this.getY() - 1.0, this.getZ() + at.z, at.x, 2.0, at.z);
            }
            this.level().addParticle(Puff.of(Puff.Sprite.RING, GREEN, 0.0, 1.0 + 0.5 * wide, (int) (5.0F + 2.0F * wide)).onGround(), true, true, this.getX(), this.getY() - 0.9, this.getZ(), 0.0, 0.0, 0.0);
        }
        // a terra que ainda pinga dela
        int since = this.risen - (tier == Tier.HUGE ? 22 : 2);
        int drops = since <= 0 ? 0 : (int) ((int) (wide * 6.0F * Math.pow(1.03 + 0.04 / wide, -since)) * this.random.nextFloat());
        for (int i = 0; i < drops; i++) {
            Vec3 at = new Vec3(this.random.nextFloat() * 0.6 * wide, 0.0, 0.0).yRot(this.random.nextFloat() * (float) Math.PI * 2.0F);
            double up = this.random.nextFloat() * (this.getBbHeight() - 1.0F);
            if (tier == Tier.HUGE && !this.isRisen()) up -= this.getBbHeight() * (this.riseTicks() - this.risen) / this.riseTicks();
            this.level().addParticle(chip, this.getX() + at.x, this.getY() + up, this.getZ() + at.z, 0.0, -1.0, 0.0);
        }
    }

    // ---------------------------------------------------------------- arremesso

    /** Quem está de pé em cima dela. */
    protected void findRiders() {
        this.riders.clear();
        if (this.caster() instanceof Sculptor || !this.isActive()) return;
        AABB top = this.getBoundingBox();
        top = new AABB(top.minX, top.maxY - 0.5, top.minZ, top.maxX, top.maxY + 0.5, top.maxZ).inflate(0.6, 0.0, 0.6);
        this.riders.addAll(this.level().getEntities(this, top, other -> other.isPickable() && !(other instanceof Boulder) && other.getY() >= this.getY() + 0.2 && other.isPushable()));
    }

    public final float speed() {
        return switch (this.tier()) {
            case NONE, SMALL -> 1.5F;
            case MEDIUM -> 1.4F;
            case LARGE -> 1.2F;
            case HUGE -> 1.1F;
        };
    }

    protected float damage() {
        return switch (this.tier()) {
            case NONE, SMALL -> 10.0F;
            case MEDIUM -> 14.0F;
            case LARGE -> 18.0F;
            case HUGE -> 25.0F;
        };
    }

    /** Sai voando neste rumo, que já traz a velocidade. */
    public void shoot(ServerLevel level, Vec3 way) {
        this.setDeltaMovement(way);
        if (!this.travelling) this.left = 60;
        this.travelling = true;
        this.setBoundingBox(this.makeBoundingBox());
        this.entityData.set(SHOT, way.toVector3f());
        this.needsSync = true;
        switch (this.tier()) {
            case NONE, SMALL -> {
                this.rumble("geomancy.smallrockhit", 1.3F);
                this.rumble("geomancy.hitsmall", 0.9F);
            }
            case MEDIUM -> {
                this.rumble("geomancy.smallrockhit", 0.9F);
                this.rumble("geomancy.hitsmall", 0.5F);
            }
            case LARGE -> {
                this.rumble("geomancy.smallrockhit", 0.5F);
                this.rumble("geomancy.hitbig", 1.3F);
                Shake.send(level, this.position(), 10.0F, 0.05F, 0, 20);
            }
            case HUGE -> {
                this.rumble("geomancy.hitmedium", 1.0F);
                this.rumble("geomancy.hitbig", 0.9F);
                Shake.send(level, this.position(), 15.0F, 0.05F, 0, 20);
            }
        }
    }

    /** O voo solto, sem o estrondo do soco: a pedrada do cajado. */
    final void launch(Vec3 way) {
        this.travelling = true;
        this.setDeltaMovement(way);
        this.needsSync = true;
    }

    /** As rochas do Escultor passam pelas outras dele e pelos espinhos de terra. */
    private boolean stoppedBy(Entity other) {
        if (!(this.caster() instanceof Sculptor)) return true;
        return !(other instanceof EarthSpike) && !(other instanceof Boulder boulder && boulder.caster() == this.caster());
    }

    @Override
    public boolean canCollideWith(Entity other) {
        LivingEntity caster = this.caster();
        if (caster instanceof Sculptor && (other == caster || this.travelling && other instanceof EarthSpike || other instanceof Boulder boulder && boulder.caster() == caster)) return false;
        return super.canCollideWith(other);
    }

    private void crash(ServerLevel level) {
        for (Entity other : this.near(Entity.class, 1.7, other -> other != this.caster() && !other.noPhysics && other.canBeHitByProjectile() && !(other instanceof ItemEntity) && !(other instanceof LivingEntity living && living.isDeadOrDying()))) {
            if (!this.stoppedBy(other) || this.riders.contains(other) || this.struck.contains(other)) continue;
            LivingEntity caster = this.caster();
            if (other.hurtServer(level, caster != null ? this.damageSources().mobProjectile(this, caster) : this.damageSources().generic(), this.damage())) this.struck.add(other);
            if (this.tier() == Tier.HUGE) continue;
            this.crumble(level);
            return;
        }
        for (Boulder other : level.getEntitiesOfClass(Boulder.class, this.getBoundingBox().inflate(0.2).move(this.getDeltaMovement().normalize().scale(0.5)), other -> other != this && other.caster() == this.caster() && !other.travelling && this.stoppedBy(other))) {
            // o tranco passa para a outra
            if (other.isRisen()) other.shoot(level, other.position().subtract(this.position()).normalize().scale(other.speed() * 0.5));
            this.crumble(level);
            return;
        }
        AABB skin = this.getBoundingBox().inflate(0.1);
        if (level.getBlockCollisions(this, skin).iterator().hasNext() || !level.getEntities(this, skin, other -> !this.riders.contains(other) && other.canBeCollidedWith(this) && this.stoppedBy(other)).isEmpty()) this.crumble(level);
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && this.isActive();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return this.isActive();
    }

    /** O soco: com a geomancia ela voa; sem, quem a ergueu a desfaz. */
    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (!(attacker instanceof Player player) || this.travelling || this.risen < this.riseTicks()) return super.skipAttackInteraction(attacker);
        if (this.level() instanceof ServerLevel level) {
            if (EarthPower.can(player)) {
                float speed = this.speed() * 0.5F;
                Vec3 way = this.riders.contains(player) ? Vec3.directionFromRotation(0.0F, player.getYRot()).scale(speed).add(0.0, this.getDeltaMovement().y, 0.0) : player.getLookAngle().scale(speed);
                this.shoot(level, way);
            } else if (this.caster() == player) this.crumble(level);
        }
        return true;
    }

    @Override
    public void crumble(ServerLevel level) {
        // a que ainda não brotou some sem barulho
        if (this.isActive()) super.crumble(level);
        else this.discard();
    }
}
