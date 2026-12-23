package net.mysticalcreatures.entity.mowz;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.fangs.FangEffects;

/** A bola de gelo que o Frostmaw cospe em quem está longe: quem ela pega fica preso no gelo na hora. */
public class IceBall extends MagicEffect {
    private static final int LIFE = 50;
    private static final byte BURST = 60;

    public IceBall(EntityType<? extends IceBall> type, Level level) {
        super(type, level);
    }

    static IceBall of(LivingEntity caster, Vec3 from, Vec3 way) {
        IceBall ball = new IceBall(MowzEntities.ICE_BALL, caster.level());
        ball.setCaster(caster);
        ball.setPos(from);
        ball.setDeltaMovement(way);
        return ball;
    }

    @Override
    public void tick() {
        super.tick();
        this.move(MoverType.SELF, this.getDeltaMovement());
        if (!(this.level() instanceof ServerLevel level)) {
            this.show();
            return;
        }
        LivingEntity caster = this.caster();
        for (Entity other : this.near(Entity.class, 2.0, other -> !(other instanceof ItemEntity) && !(other instanceof MagicEffect) && other != caster && !(other instanceof EnderDragon)
                && !other.is(EntityTypeTags.IMMUNE_TO_FREEZING))) {
            if (other.hurtServer(level, this.damageSources().freeze(), 3.0F) && other instanceof LivingEntity living) FangEffects.frost(living, living.getTicksRequiredToFreeze(), IceBreath.STUCK);
        }
        if (!level.noCollision(this, this.getBoundingBox().inflate(0.15))) {
            level.broadcastEntityEvent(this, BURST);
            this.discard();
        } else if (this.tickCount > LIFE) {
            this.discard();
        }
    }

    private double wild(double size) {
        return size * (this.random.nextFloat() * 2.0 - 1.0);
    }

    private void show() {
        double x = this.getX(), y = this.getY(0.5), z = this.getZ();
        Vec3 way = this.getDeltaMovement();
        for (int i = 0; i < 4; i++) {
            float white = 0.75F + this.random.nextFloat() * 0.15F;
            this.level().addParticle(Puff.cloud(Puff.rgb(white, white, 1.0), 20.0 + this.random.nextFloat() * 40.0, 20, false), x, y, z, this.wild(0.01), this.wild(0.01), this.wild(0.01));
        }
        this.level().addParticle(Puff.cloud(0xFFFFFF, 10.0 + this.random.nextFloat() * 20.0, 40, false), x, y, z, this.wild(0.01), this.wild(0.01), this.wild(0.01));
        for (int i = 0; i < 5; i++) {
            double sx = this.wild(0.1), sy = this.wild(0.1), sz = this.wild(0.1);
            this.level().addParticle(Puff.snow(40), x - 20.0 * sx + way.x, y - 20.0 * sy + way.y, z - 20.0 * sz + way.z, sx, sy, sz);
        }
        float yaw = (float) Math.atan2(way.x, way.z), pitch = (float) -Math.atan2(way.y, way.horizontalDistance());
        if (this.tickCount % 3 == 0 || this.tickCount == 1) {
            this.level().addParticle(Puff.ring(0xE6E6FF, this.tickCount == 1 ? 20.0 : 26.0, 32).alpha(0.4).facing(yaw, pitch), x + 1.5 * way.x, y + 1.5 * way.y, z + 1.5 * way.z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event != BURST) {
            super.handleEntityEvent(event);
            return;
        }
        for (int i = 0; i < 18; i++) {
            Vec3 way = new Vec3(this.random.nextFloat() * 0.3, 0.0, 0.0).yRot(this.random.nextFloat() * 6.28F).xRot(this.random.nextFloat() * 6.28F);
            float white = 0.75F + this.random.nextFloat() * 0.15F;
            this.level().addParticle(i < 8 ? Puff.cloud(Puff.rgb(white, white, 1.0), 10.0 + this.random.nextFloat() * 20.0, 40, true) : Puff.snow(40),
                    this.getX() + way.x, this.getY() + way.y, this.getZ() + way.z, way.x, way.y, way.z);
        }
    }
}
