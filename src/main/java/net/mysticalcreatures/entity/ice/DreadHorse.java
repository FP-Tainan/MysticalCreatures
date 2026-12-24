package net.mysticalcreatures.entity.ice;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.level.Level;

/** O cavalo do cavaleiro: como o cavalo esqueleto, mais forte, e leva o dono até o inimigo. */
public class DreadHorse extends SkeletonHorse {
    public DreadHorse(EntityType<? extends DreadHorse> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return SkeletonHorse.createAttributes().add(Attributes.MAX_HEALTH, 25.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ARMOR, 4.0);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Dread || other instanceof DreadHorse || super.considersEntityAsAlly(other);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** O jogador que matar o cavaleiro fica com o cavalo. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!this.isTamed() && !this.isVehicle() && this.tickCount % 20 == 0) this.setTamed(true);
    }
}
