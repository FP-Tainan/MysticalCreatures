package net.mysticalcreatures.entity.moc;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O esqueleto de prata: dispara atrás do alvo e golpeia com uma lâmina em cada mão. */
public class SilverSkeleton extends MocCreature {
    public SilverSkeleton(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean burnsByDay() {
        return true;
    }

    /** Corre a 0,35 com alvo e anda a 0,2 sem ele, como no original. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        this.setSprinting(this.getTarget() != null);
    }

    @Override
    public void setSprinting(boolean sprinting) {
        super.setSprinting(sprinting);
        var speed = this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        // o jogo soma 30% ao correr; a base completa os 0,35
        if (speed != null && !this.level().isClientSide()) speed.setBaseValue(sprinting ? 0.35 / 1.3 : kind().speed);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.gesture(this.random.nextBoolean() ? Gesture.LEFT : Gesture.RIGHT);
        return super.doHurtTarget(level, target);
    }
}
