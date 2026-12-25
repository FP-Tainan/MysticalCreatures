package net.mysticalcreatures.entity.rift;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import org.jspecify.annotations.Nullable;

/** O projétil do enderman das ilhas: vai atrás da presa por trechos retos, um eixo por vez, e atira longe quem acerta. Um golpe o desfaz. */
public final class EnderBullet extends Projectile {
    private static final double SPEED = 0.25;
    private static final int LIFE = 400;
    private @Nullable EntityReference<Entity> prey;
    private @Nullable Direction heading;
    private int steps;
    private Vec3 push = Vec3.ZERO;

    public EnderBullet(EntityType<? extends EnderBullet> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public EnderBullet(Level level, LivingEntity owner, Entity prey, Direction.Axis avoid) {
        this(RiftEntities.ENDER_BULLET, level);
        this.setOwner(owner);
        this.snapTo(owner.getX(), owner.getY() + 0.5, owner.getZ(), 0.0F, 0.0F);
        this.prey = EntityReference.of(prey);
        this.turn(avoid, prey);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    // ---------------------------------------------------------------- o rumo

    /** Escolhe um dos lados que o deixam mais perto dela, nunca no eixo em que já vinha; perto o bastante, vai direto. */
    private void turn(Direction.@Nullable Axis avoid, Entity prey) {
        Vec3 aim = new Vec3(prey.getBlockX() + 0.5, prey.getY(0.5), prey.getBlockZ() + 0.5), to = aim;
        BlockPos here = this.blockPosition(), there = BlockPos.containing(aim);
        this.heading = null;
        if (!there.closerToCenterThan(this.position(), 2.0)) {
            List<Direction> ways = new ArrayList<>();
            for (Direction way : Direction.values()) {
                int gap = there.get(way.getAxis()) - here.get(way.getAxis());
                if (way.getAxis() != avoid && gap * way.getAxisDirection().getStep() > 0 && this.level().isEmptyBlock(here.relative(way))) ways.add(way);
            }
            if (ways.isEmpty()) {
                this.heading = Direction.getRandom(this.random);
                for (int i = 0; i < 5 && !this.level().isEmptyBlock(here.relative(this.heading)); i++) this.heading = Direction.getRandom(this.random);
            } else {
                this.heading = ways.get(this.random.nextInt(ways.size()));
            }
            to = this.position().add(this.heading.getUnitVec3());
        }
        this.push = to.subtract(this.position()).normalize().scale(SPEED);
        this.needsSync = true;
        this.steps = 10 + this.random.nextInt(5) * 10;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void checkDespawn() {
        if (this.level().getDifficulty() == Difficulty.PEACEFUL) this.discard();
    }

    @Override
    public void tick() {
        super.tick();
        Entity prey = this.level().isClientSide() ? null : EntityReference.getEntity(this.prey, this.level());
        HitResult hit = null;
        if (!this.level().isClientSide()) {
            if (prey == null || !prey.isAlive() || prey instanceof Player && prey.isSpectator()) {
                prey = null;
                this.applyGravity();
            } else {
                this.push = new Vec3(Math.clamp(this.push.x * 1.025, -1.0, 1.0), Math.clamp(this.push.y * 1.025, -1.0, 1.0), Math.clamp(this.push.z * 1.025, -1.0, 1.0));
                this.setDeltaMovement(this.getDeltaMovement().lerp(this.push, 0.6));
            }
            hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        }
        this.setPos(this.position().add(this.getDeltaMovement()));
        this.applyEffectsFromBlocks();
        if (hit != null && this.isAlive() && hit.getType() != HitResult.Type.MISS) this.hitTargetOrDeflectSelf(hit);
        ProjectileUtil.rotateTowardsMovement(this, 0.5F);
        if (this.level().isClientSide()) {
            for (int i = 0; i < 5; i++) this.level().addParticle(ParticleTypes.PORTAL, this.getRandomX(0.5), this.getRandomY() - 0.25, this.getRandomZ(0.5), (this.random.nextDouble() - 0.5) * 2.0, -this.random.nextDouble(), (this.random.nextDouble() - 0.5) * 2.0);
            return;
        }
        if (this.tickCount >= LIFE) this.discard();
        if (prey == null || this.isRemoved()) return;
        Direction.Axis axis = this.heading == null ? null : this.heading.getAxis();
        if (this.steps > 0 && --this.steps == 0) this.turn(axis, prey);
        else if (axis != null && (this.level().loadedAndEntityCanStandOn(this.blockPosition().relative(this.heading), this) || this.blockPosition().get(axis) == prey.blockPosition().get(axis))) this.turn(axis, prey);
    }

    // ---------------------------------------------------------------- o que acerta

    @Override
    protected boolean isAffectedByBlocks() {
        return !this.isRemoved();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !entity.noPhysics && entity.getType() != Kind.byId("end_islands_enderman").type();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(this.level() instanceof ServerLevel level) || !(hit.getEntity() instanceof LivingEntity victim)) return;
        DamageSource source = this.damageSources().mobProjectile(this, this.getOwner() instanceof LivingEntity owner ? owner : null);
        if (!victim.hurtServer(level, source, 7.0F)) return;
        EnchantmentHelper.doPostAttackEffects(level, victim, source);
        Rifts.hurl(level, victim, 32);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (this.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
        this.playSound(SoundEvents.SHULKER_BULLET_HIT);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        this.burst();
    }

    private void burst() {
        this.discard();
        this.level().gameEvent(GameEvent.ENTITY_DAMAGE, this.position(), GameEvent.Context.of(this));
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurtClient(DamageSource source) {
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.playSound(SoundEvents.SHULKER_BULLET_HURT);
        level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 15, 0.2, 0.2, 0.2, 0.0);
        this.burst();
        return true;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 16384.0;
    }

    @Override
    public float getLightLevelDependentMagicValue() {
        return 1.0F;
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        this.setDeltaMovement(packet.getMovement());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        EntityReference.store(this.prey, output, "Prey");
        output.storeNullable("Heading", Direction.LEGACY_ID_CODEC, this.heading);
        output.putInt("Steps", this.steps);
        output.store("Push", Vec3.CODEC, this.push);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.prey = EntityReference.read(input, "Prey");
        this.heading = input.read("Heading", Direction.LEGACY_ID_CODEC).orElse(null);
        this.steps = input.getIntOr("Steps", 0);
        this.push = input.read("Push", Vec3.CODEC).orElse(Vec3.ZERO);
    }
}
