package net.mysticalcreatures.entity.mowz;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** O espinho de terra que brota no fim da fenda: fere quem está em cima e fica nove segundos no caminho. */
public class EarthSpike extends Geomancy {
    private static final int LIFE = 180;

    public EarthSpike(EntityType<? extends EarthSpike> type, Level level) {
        super(type, level);
        this.left = LIFE;
    }

    static EarthSpike of(Level level, @Nullable LivingEntity caster, BlockState ground, Vec3 at, float yaw) {
        EarthSpike spike = new EarthSpike(MowzEntities.EARTH_SPIKE, level);
        if (caster != null) spike.setCaster(caster);
        spike.setBlock(ground);
        spike.setTier(Tier.SMALL);
        spike.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        return spike;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            if (this.tickCount == 1) dig(this, this.block(), 30, 0.6, 0.2, 0.2, 0.45, this.getForward().scale(0.1), 28);
            return;
        }
        if (this.tickCount == 1) this.sound("bluff.spike_emerge", 1.0F, (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F);
        if (this.tickCount != 3) return;
        LivingEntity caster = this.caster();
        float damage = caster instanceof Bluff bluff ? (float) bluff.getAttributeValue(Attributes.ATTACK_DAMAGE) : 10.0F;
        for (Entity other : level.getEntities(this, this.getBoundingBox().inflate(0.4), other -> other.canBeHitByProjectile() && other != caster && !(other instanceof ItemEntity) && !(other instanceof Bluff && caster instanceof Bluff))) {
            other.hurtServer(level, this.damageSources().mobProjectile(this, caster), damage);
            if (!other.onGround()) continue;
            double firm = other instanceof LivingEntity living ? living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) : 0.0;
            other.setDeltaMovement(other.getDeltaMovement().add(0.0, 0.15 * (1.0 - firm), 0.0));
            other.needsSync = true;
        }
    }
}
