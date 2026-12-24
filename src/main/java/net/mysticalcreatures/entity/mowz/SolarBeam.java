package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O raio solar: carrega por um segundo e depois queima tudo na linha do olhar de quem o soltou, até bater num bloco. */
public class SolarBeam extends MagicEffect {
    public static final int WARM_UP = 20, DURATION = 55;
    private static final EntityDataAccessor<Float> POWER = SynchedEntityData.defineId(SolarBeam.class, EntityDataSerializers.FLOAT);
    private Vec3 end = Vec3.ZERO, endO = Vec3.ZERO;
    private @Nullable Direction side;
    private int shown;

    public SolarBeam(EntityType<? extends SolarBeam> type, Level level) {
        super(type, level);
    }

    public static SolarBeam shoot(ServerLevel level, LivingEntity caster) {
        SolarBeam beam = new SolarBeam(MowzEntities.SOLAR_BEAM, level);
        beam.setCaster(caster);
        beam.entityData.set(POWER, caster instanceof Player ? 0.75F : 1.0F);
        beam.follow(caster);
        level.addFreshEntity(beam);
        return beam;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POWER, 1.0F);
    }

    /** Sai de entre as mãos do Umvuthi, ou da frente do peito do jogador, no rumo do olhar. */
    private void follow(LivingEntity caster) {
        Vec3 look = Vec3.directionFromRotation(caster.getXRot(), caster.getYHeadRot());
        if (caster instanceof Umvuthi) {
            Vec3 front = Vec3.directionFromRotation(0.0F, caster.getYRot());
            this.setPos(caster.position().add(front.x * 0.6 + look.x * 1.2, 1.5 + look.y * 1.2, front.z * 0.6 + look.z * 1.2));
        } else this.setPos(caster.position().add(look.x, 1.2 + look.y, look.z));
        this.setYRot(caster.getYHeadRot());
        this.setXRot(caster.getXRot());
    }

    /** Onde o raio acaba agora. */
    public Vec3 end(float partialTick) {
        return this.endO.lerp(this.end, partialTick);
    }

    /** A face do bloco em que ele bate; nada = acaba no ar. */
    public @Nullable Direction side() {
        return this.side;
    }

    /** O quadro do desenho: ele se abre e se fecha em três ticks; negativo = não aparece. */
    public int frame(float partialTick) {
        return this.shown <= 0 ? -1 : Math.min(5, (int) ((this.shown - 1 + partialTick) * 2.0F));
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity caster = this.caster();
        if (caster != null) this.follow(caster);
        this.endO = this.end;
        Vec3 look = Vec3.directionFromRotation(this.getXRot(), this.getYRot()), far = this.position().add(look.scale(caster instanceof Player ? 20.0 : 30.0));
        BlockHitResult hit = this.level().clip(new ClipContext(this.position(), far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        this.end = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : far;
        this.side = hit.getType() == HitResult.Type.BLOCK ? hit.getDirection() : null;
        if (this.tickCount <= WARM_UP + 1) this.endO = this.end;
        boolean on = this.tickCount > WARM_UP && this.tickCount <= WARM_UP + DURATION;
        this.shown = Math.clamp(this.shown + (on ? 1 : -1), 0, 3);
        if (!(this.level() instanceof ServerLevel level)) {
            this.show(look, on);
            return;
        }
        if (this.tickCount == 1) this.sound("laser", 2.0F, 1.0F);
        if (caster == null || !caster.isAlive() || !on && this.tickCount > WARM_UP && this.shown == 0) {
            this.discard();
            return;
        }
        if (on) this.sear(level, caster);
    }

    private void sear(ServerLevel level, LivingEntity caster) {
        Vec3 from = this.position();
        float power = this.entityData.get(POWER);
        for (Entity other : level.getEntities(this, new AABB(from, this.end).inflate(1.0), other -> other != caster && !(other instanceof ItemEntity) && !(other instanceof MagicEffect))) {
            AABB box = other.getBoundingBox().inflate(other.getPickRadius() + 0.5);
            if ((box.contains(from) || box.clip(from, this.end).isPresent()) && this.burns(caster, other)) this.scorch(level, other, 1.5F * power, power);
        }
    }

    private void show(Vec3 look, boolean on) {
        Level level = this.level();
        if (this.tickCount <= 10) {
            for (int i = 0; i < 8; i++) {
                Vec3 out = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize().scale(2.0);
                Vec3 at = this.position().add(out);
                level.addParticle(Puff.orb(0xFFF5AA, 0.9, 7).moving(1.0, 0.0, 0.0), at.x, at.y, at.z, -out.x / 7.0, -out.y / 7.0, -out.z / 7.0);
            }
        }
        if (!on) return;
        if (this.side != null) Sunstrike.embers(level, this.end, 2);
        for (int i = 0; i < 4; i++) {
            Vec3 out = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize(), at = this.position().subtract(look).add(out), way = this.end.subtract(this.position()).scale(1.0 / 15.0);
            level.addParticle(Puff.orb(0xFFF5AA, 0.8, 15).moving(1.0, 0.0, 0.0), at.x, at.y, at.z, way.x, way.y, way.z);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 4096.0;
    }
}
