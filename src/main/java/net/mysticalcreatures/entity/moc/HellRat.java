package net.mysticalcreatures.entity.moc;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;

/** A ratazana do inferno: escala paredes e, ferida, chama as outras em volta. */
public class HellRat extends MocCreature {
    public HellRat(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean huntsPlayers() {
        return this.getLightLevelDependentMagicValue() < 0.5F;
    }

    @Override
    public boolean onClimbable() {
        return this.horizontalCollision || super.onClimbable();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide() && this.random.nextInt(100) == 0 && this.getLightLevelDependentMagicValue() > 0.5F) this.setTarget(null);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!super.hurtServer(level, source, damage)) return false;
        if (source.getEntity() instanceof LivingEntity attacker && attacker != this && this.canAttack(attacker)) {
            this.setTarget(attacker);
            for (HellRat rat : level.getEntitiesOfClass(HellRat.class, this.getBoundingBox().inflate(16.0, 4.0, 16.0), rat -> rat != this && rat.getTarget() == null)) rat.setTarget(attacker);
        }
        return true;
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        // a pelagem em brasa: as duas texturas se revezam
        look.texture = kind().variants.get(this.tickCount / 20 % 2);
        look.climbing = !this.onGround() && this.horizontalCollision;
        look.size = 1.3F;
    }
}
