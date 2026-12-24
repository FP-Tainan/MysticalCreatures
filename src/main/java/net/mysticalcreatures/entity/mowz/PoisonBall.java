package net.mysticalcreatures.entity.mowz;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A bola de veneno que a Naga cospe: cai em arco, envenena quem ela toca e estoura no chão, pegando quem está em volta. */
public class PoisonBall extends MagicEffect {
    static final double WEIGHT = 0.05;
    private static final int LIFE = 50;
    private static final byte BURST = 60;
    private Vec3 before = Vec3.ZERO;

    public PoisonBall(EntityType<? extends PoisonBall> type, Level level) {
        super(type, level);
    }

    static PoisonBall of(LivingEntity caster, Vec3 from, Vec3 way) {
        PoisonBall ball = new PoisonBall(MowzEntities.POISON_BALL, caster.level());
        ball.setCaster(caster);
        ball.setPos(from);
        ball.setDeltaMovement(way);
        return ball;
    }

    @Override
    public void tick() {
        this.before = this.getDeltaMovement();
        super.tick();
        this.setDeltaMovement(this.before.subtract(0.0, WEIGHT, 0.0));
        this.move(MoverType.SELF, this.getDeltaMovement());
        Vec3 way = this.getDeltaMovement();
        this.setYRot((float) -Math.toDegrees(Math.atan2(way.x, way.z)));
        if (!(this.level() instanceof ServerLevel level)) {
            this.show();
            return;
        }
        this.poison(level, 1.0, 1);
        if (!level.noCollision(this, this.getBoundingBox().inflate(0.1))) {
            level.broadcastEntityEvent(this, BURST);
            this.sound("naga.acidhit", 1.0F, 1.0F);
            this.poison(level, 2.0, 0);
            this.discard();
        } else if (this.tickCount > LIFE) {
            this.discard();
        }
    }

    private void poison(ServerLevel level, double range, int strength) {
        LivingEntity caster = this.caster();
        for (Entity other : this.near(Entity.class, range, other -> !(other instanceof ItemEntity) && !(other instanceof MagicEffect) && !(other instanceof Naga) && other != caster)) {
            if (other.hurtServer(level, this.damageSources().indirectMagic(this, caster), 3.0F) && other instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(MobEffects.POISON, 80, strength, false, true), caster);
            }
        }
    }

    /** O quanto ela aponta para baixo ou para cima, em radianos. */
    public float slope(float partialTick) {
        Vec3 way = this.before.lerp(this.getDeltaMovement(), partialTick);
        double fast = way.length();
        return fast == 0.0 ? 0.0F : (float) -Math.asin(Math.clamp(way.y / fast, -1.0, 1.0));
    }

    private double wild(double size) {
        return size * (this.random.nextFloat() * 2.0 - 1.0);
    }

    /** A névoa verde, os pingos escuros e as bolhas que ficam no caminho. */
    private void show() {
        Vec3 way = this.getDeltaMovement();
        for (int step = 0; step < 4; step++) {
            double x = this.xo + step * (this.getX() - this.xo) / 4.0 - way.x * 0.5, y = this.yo + step * (this.getY() - this.yo) / 4.0 + this.getBbHeight() / 2.0 - way.y * 0.5,
                    z = this.zo + step * (this.getZ() - this.zo) / 4.0 - way.z * 0.5;
            this.level().addParticle(mist(this.random.nextFloat(), 15 + this.random.nextInt(10), 0.98), x, y, z, this.wild(0.02), this.wild(0.02), this.wild(0.02));
            for (int i = 0; i < 2; i++) this.level().addParticle(drop(this.random.nextFloat(), 9 + this.random.nextInt(5)), x, y, z, this.wild(0.06), this.wild(0.06), this.wild(0.06));
            if (this.random.nextFloat() < 0.9F) this.level().addParticle(bubble(this.random.nextFloat(), 10 + this.random.nextInt(5)), x, y, z, this.wild(0.06), this.wild(0.06), this.wild(0.06));
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event != BURST) {
            super.handleEntityEvent(event);
            return;
        }
        for (int i = 0; i < 75; i++) {
            Vec3 way = new Vec3(this.random.nextFloat() * 0.25, 0.0, 0.0).yRot(this.random.nextFloat() * 6.28F).xRot(this.random.nextFloat() * 6.28F);
            float shade = this.random.nextFloat();
            Puff puff = i < 26 ? mist(shade, 30 + this.random.nextInt(17), 0.6) : i < 52 ? drop(shade, 10 + this.random.nextInt(5)) : bubble(shade, 10 + this.random.nextInt(5));
            this.level().addParticle(puff, this.getX() + way.x, this.getY() + way.y, this.getZ() + way.z, way.x * 3.5, way.y * 3.5, way.z * 3.5);
        }
    }

    // ---------------------------------------------------------------- o veneno em partículas, o mesmo na boca da Naga

    static Puff mist(float shade, int life, double drag) {
        double value = shade * 0.1;
        return Puff.cloud(Puff.rgb(0.25 + value, 0.75 + value, 0.25 + value), 5.0, life, false).alpha(0.8).moving(drag, 0.0, 0.0);
    }

    private static Puff drop(float shade, int life) {
        double value = shade * 0.1;
        return Puff.of(Puff.Sprite.PIXEL, Puff.rgb(0.07 + value, 0.25 + value, 0.07 + value), 0.1, 0.1, life).moving(0.9, 0.0, 0.0).fade(Puff.Fade.NONE);
    }

    private static Puff bubble(float shade, int life) {
        double value = shade * 0.1;
        return Puff.of(Puff.Sprite.BUBBLE, Puff.rgb(0.25 + value, 0.75 + value, 0.25 + value), 0.1, 0.1, life).moving(0.85, 0.0, 0.0).fade(Puff.Fade.NONE);
    }
}
