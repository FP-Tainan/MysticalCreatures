package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O creeper de apoio: foge do jogador e fortalece o monstro mais próximo (outro creeper, ele carrega). Com menos da metade
 * da vida, desiste de fugir e explode. O domado fortalece o dono.
 */
public class SupportCreeper extends PrimCreeper {
    public SupportCreeper(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.petGoals();
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new Swell(this, 49.0));
        this.goalSelector.addGoal(3, new Shy<>(this, Player.class));
        this.goalSelector.addGoal(3, new Shy<>(this, Ocelot.class));
        this.goalSelector.addGoal(3, new Shy<>(this, Cat.class));
        this.goalSelector.addGoal(4, new Buff(this));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(3, new WildHunt(this, this::isDesperate));
    }

    public boolean isDesperate() {
        return this.getHealth() < this.getMaxHealth() / 2.0F;
    }

    /** O dono, para o domado; o monstro sem efeitos mais perto, para o selvagem. */
    private @Nullable LivingEntity findIdol() {
        if (this.isTame()) {
            LivingEntity owner = this.getOwner();
            return owner != null && owner.distanceToSqr(this) < 30.0 ? owner : null;
        }
        Mob best = null;
        for (Mob mob : this.level().getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(10.0, 4.0, 10.0))) {
            if (mob instanceof SupportCreeper || !(mob instanceof Enemy) || mob.getType().getCategory() != MobCategory.MONSTER || !mob.isAlive() || !mob.getActiveEffects().isEmpty()) continue;
            if (best == null || mob.distanceToSqr(this) < best.distanceToSqr(this)) best = mob;
        }
        return best;
    }

    void support(ServerLevel level, LivingEntity idol) {
        int strength = this.isPowered() ? 2 : 1;
        if (idol instanceof PrimCreeper creeper) {
            creeper.setPowered(true);
        } else if (idol instanceof Creeper creeper && !creeper.isPowered()) {
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) creeper.thunderHit(level, bolt);
        } else if (!(idol instanceof Creeper)) {
            if (idol instanceof Trollager troll) troll.support();
            give(idol, MobEffects.STRENGTH, strength);
            give(idol, MobEffects.SPEED, strength);
        }
        give(idol, MobEffects.FIRE_RESISTANCE, strength);
        if (idol instanceof Creeper || idol instanceof PrimCreeper) give(this, MobEffects.FIRE_RESISTANCE, strength);
        give(this, MobEffects.SPEED, strength);
    }

    private static void give(LivingEntity target, Holder<MobEffect> effect, int strength) {
        if (!target.hasEffect(effect)) target.addEffect(new MobEffectInstance(effect, 60, strength));
    }

    private static final class Shy<T extends LivingEntity> extends AvoidEntityGoal<T> {
        private final SupportCreeper creeper;

        Shy(SupportCreeper creeper, Class<T> from) {
            super(creeper, from, 6.0F, 1.0, 1.2);
            this.creeper = creeper;
        }

        @Override
        public boolean canUse() {
            return !this.creeper.isTame() && !this.creeper.isDesperate() && super.canUse();
        }
    }

    private static final class Buff extends Goal {
        private final SupportCreeper creeper;
        private @Nullable LivingEntity idol;
        private int look;

        Buff(SupportCreeper creeper) {
            this.creeper = creeper;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.creeper.isInSittingPose() || --this.look > 0) return false;
            this.look = 5;
            this.idol = this.creeper.findIdol();
            return this.idol != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.idol != null && this.idol.isAlive() && !this.creeper.isInSittingPose() && this.creeper.distanceToSqr(this.idol) <= (this.creeper.isTame() ? 30.0 : 625.0);
        }

        @Override
        public void stop() {
            this.idol = null;
        }

        @Override
        public void tick() {
            if (this.idol == null || !(this.creeper.level() instanceof ServerLevel level)) return;
            if (this.creeper.distanceTo(this.idol) > 2.0F) this.creeper.getNavigation().moveTo(this.idol, 1.0);
            this.creeper.support(level, this.idol);
        }
    }
}
