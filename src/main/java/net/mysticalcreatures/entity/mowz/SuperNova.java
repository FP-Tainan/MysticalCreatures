package net.mysticalcreatures.entity.mowz;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A supernova: uma bola de fogo que cresce até cinco blocos em dois segundos, fere, queima e empurra para fora. */
public class SuperNova extends MagicEffect {
    public static final int DURATION = 40;
    /** Quanto dura o preparo: primeiro puxa todos para perto, depois explode. */
    public static final int STARTUP = 44, PULL = 30;

    public SuperNova(EntityType<? extends SuperNova> type, Level level) {
        super(type, level);
    }

    static void burst(ServerLevel level, LivingEntity caster, Vec3 at) {
        SuperNova nova = new SuperNova(MowzEntities.SUPER_NOVA, level);
        nova.setCaster(caster);
        nova.setPos(at);
        level.addFreshEntity(nova);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        LivingEntity caster = this.caster();
        if (caster == null || !caster.isAlive() || this.tickCount > DURATION) {
            this.discard();
            return;
        }
        if (this.tickCount == 1) {
            Shake.send(level, this.position(), 30.0F, 0.05F, 10, 30);
            this.sound("supernova.end", 3.0F, 1.0F);
        }
        double radius = Math.sqrt((double) this.tickCount / DURATION) * 5.0;
        float power = caster instanceof Player ? 0.8F : 1.0F;
        for (Entity other : level.getEntities(this, this.getBoundingBox().inflate(radius), other -> other != caster && !(other instanceof ItemEntity) && !(other instanceof MagicEffect))) {
            if (!this.burns(caster, other) || other instanceof LivingEntity living && !caster.canAttack(living)) continue;
            if (!this.scorch(level, other, 4.0F * power, 4.0F * power) || !(other instanceof LivingEntity living)) continue;
            Vec3 way = living.position().subtract(this.position()).normalize();
            living.knockback(0.4, -way.x, -way.z, this.damageSources().mobProjectile(this, caster), 0.0F);
            living.igniteForSeconds(5.0F);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 4096.0;
    }

    // ---------------------------------------------------------------- o preparo, igual para o Umvuthi e para o jogador

    /** Um tick do preparo e do que vem depois dele; {@code center} é o ponto entre as mãos. */
    static void charge(ServerLevel level, LivingEntity caster, Vec3 center, Vec3 birth, int tick) {
        if (tick == 1) voice(caster, "supernova.start", 3.0F, 1.0F);
        if (tick == PULL) voice(caster, "supernova.blackhole", 2.0F, 1.2F);
        if (tick < PULL) {
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(16.0), other -> other != caster && other.isAlive() && caster.distanceTo(other) <= 16.0F + other.getBbWidth() / 2.0F)) {
                if (other instanceof Player player && (player.getAbilities().invulnerable || player.isSpectator()) || caster instanceof Umvuthi && tribe(other)) continue;
                Vec3 way = other.position().subtract(caster.position().add(0.0, 3.0, 0.0)).normalize().scale(0.03);
                other.setDeltaMovement(other.getDeltaMovement().subtract(way).add(0.0, other.getY() < caster.getY() + 3.0 ? 0.075 : 0.0, 0.0));
                other.needsSync = true;
            }
        }
        if (tick == STARTUP) burst(level, caster, birth);
        show(level, center, tick);
    }

    private static void voice(LivingEntity caster, String event, float volume, float pitch) {
        var sound = net.mysticalcreatures.MysticalCreatures.sound("mowz." + event);
        if (sound != null) caster.playSound(sound, volume, pitch);
    }

    /** A luz se junta num ponto, escurece como um buraco negro e se abre num clarão. */
    private static void show(ServerLevel level, Vec3 at, int tick) {
        RandomSource random = level.getRandom();
        if (tick == 1) MowzieCreature.puff(level, Puff.of(Puff.Sprite.SUN, 0xFFFFFF, 0.0, 2.8, 30).fade(Puff.Fade.NONE), at, Vec3.ZERO);
        if (tick == 14) MowzieCreature.puff(level, Puff.of(Puff.Sprite.FLARE, 0xFFFFFF, 0.5, 3.5, 18).fade(Puff.Fade.IN), at.add(0.0, -0.1, 0.0), Vec3.ZERO);
        if (tick == 32) MowzieCreature.puff(level, Puff.of(Puff.Sprite.BURST_IN, 0x000000, 2.5, 0.0, 10).fade(Puff.Fade.IN).onGround(), at, Vec3.ZERO);
        if (tick == 33) MowzieCreature.puff(level, Puff.of(Puff.Sprite.SUN_NOVA, 0xFFFFFF, 1.1, 0.3, 12).fade(Puff.Fade.NONE).moving(1.0, 0.0, -0.5), at, Vec3.ZERO);
        if (tick > 1 && tick < 27 || tick > 30 && tick < 41) {
            for (int i = 0; i < 6; i++) {
                Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(tick < 27 ? random.nextFloat() * 5.0 : 0.5 + random.nextFloat());
                float gray = (tick < 27 ? 0.1F : 0.05F) + random.nextFloat() * (tick < 27 ? 0.5F : 0.3F);
                MowzieCreature.puff(level, Puff.of(Puff.Sprite.PIXEL, Puff.rgb(gray, gray, gray), 0.1, 0.35, 7).fade(Puff.Fade.NONE).moving(1.0, 0.0, 0.0), at.add(out), out.scale(-1.0 / 7.0));
            }
        }
        float share = Math.min(tick / 20.0F, 1.0F);
        if (tick > 1 && tick < 25 && tick % (int) (4.0F * (1.0F - share) + 1.0F) == 0) {
            MowzieCreature.puff(level, Puff.of(Puff.Sprite.RING_SPARKS, 0xFFFFFF, 1.0 + 2.0 * share * share + random.nextFloat() * share, 0.0, 6 + random.nextInt(3)).fade(Puff.Fade.IN).alpha(0.7), at, Vec3.ZERO);
        }
        if (tick == STARTUP) {
            MowzieCreature.puff(level, Puff.of(Puff.Sprite.RING_BIG, 0xFFFFFF, 0.0, 8.5, 40).onGround(), at, Vec3.ZERO);
            MowzieCreature.puff(level, Puff.of(Puff.Sprite.GLOW, 0xF2E659, 2.0, 12.0, 40), at, Vec3.ZERO);
            for (int i = 0; i < 15; i++) {
                double angle = random.nextFloat() * Mth.TWO_PI;
                MowzieCreature.puff(level, Puff.orb(0xF2E659, 2.0, 30).moving(0.95, 0.0, 0.0), at, new Vec3(0.35 * Math.cos(angle), 0.0, 0.35 * Math.sin(angle)));
            }
        }
    }
}
