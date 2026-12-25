package net.mysticalcreatures.entity.rift;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** Os mansos: o miúdo dos campos de flores e o dos campos de cogumelos. Não brigam com ninguém; feridos, somem dali. */
public final class MeekEnderman extends RiftEnderman {
    public MeekEnderman(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0, 0.0F));
        this.lookAbout();
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive() && source.getEntity() != null && (this.kind().ice == Kind.Ice.FLOWER_FIELDS_ENDERMAN || this.random.nextBoolean())) for (int i = 0; i < 16; i++) if (this.blink()) break;
        return hurt;
    }
}
