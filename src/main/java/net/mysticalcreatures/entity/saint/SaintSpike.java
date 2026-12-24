package net.mysticalcreatures.entity.saint;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** O que os dragões fazem brotar do chão: o pilar de magma, o de ametista e o espinho de veneno. Sobe, fere quem está em cima e se recolhe. */
public final class SaintSpike extends Entity {
    /** O tick em que fere, quanto dura e quanto leva para se recolher. */
    public static final int BITE = 5, LIFE = 45, SINK = 9;
    private static final EntityDataAccessor<Integer> WAIT = SynchedEntityData.defineId(SaintSpike.class, EntityDataSerializers.INT);
    private @Nullable SaintDragon dragon;
    private float damage = 10.0F;

    public SaintSpike(EntityType<? extends SaintSpike> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Brota em cima do chão mais próximo do ponto, depois de tantos ticks; sem chão por perto, não brota. */
    static void sprout(ServerLevel level, EntityType<SaintSpike> type, SaintDragon dragon, double x, double y, double z, int wait, float damage) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + 2.0, z).mutable();
        for (int down = 0; down < 7; down++, pos.move(0, -1, 0)) {
            BlockState ground = level.getBlockState(pos);
            if (!ground.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP) || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) continue;
            SaintSpike spike = new SaintSpike(type, level);
            spike.dragon = dragon;
            spike.damage = damage;
            spike.entityData.set(WAIT, wait);
            spike.snapTo(x, pos.getY() + 1.0, z, level.getRandom().nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(spike);
            return;
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WAIT, 0);
    }

    /** Há quantos ticks brotou; negativo, ainda está por baixo. */
    public int age() {
        return this.tickCount - this.entityData.get(WAIT);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        int age = this.age();
        if (age == 1) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), this.getType() == SaintEntities.AMETHYST_PILLAR ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.MACE_SMASH_GROUND, this.getSoundSource(), 1.5F, 0.6F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(this.blockPosition().below())), this.getX(), this.getY() + 0.2, this.getZ(), 24, 0.5, 0.2, 0.5, 0.1);
        }
        if (age == BITE) this.bite(level);
        if (age >= LIFE) this.discard();
    }

    private void bite(ServerLevel level) {
        if (this.dragon == null || this.dragon.isRemoved()) return;
        DamageSource source = this.damageSources().indirectMagic(this, this.dragon);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.4))) {
            if (!this.dragon.mayHurt(other) || !this.dragon.wound(level, other, source, this.damage, 0.0)) continue;
            other.setDeltaMovement(other.getDeltaMovement().x, 0.5, other.getDeltaMovement().z);
            other.needsSync = true;
            if (this.getType() == SaintEntities.MAGMA_PILLAR) other.igniteForSeconds(5.0F);
            if (this.getType() == SaintEntities.VENOM_SPINE) other.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1), this.dragon);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
