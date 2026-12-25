package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * A centopeia das cavernas: uma cabeça e de cinco a oito pedaços atrás dela, que fazem as mesmas curvas e sobem os mesmos degraus. Foge da
 * luz e a mordida envenena. O golpe em qualquer pedaço dói nela inteira.
 */
public final class Centipede extends Segmented {
    public static final int LEAST = 5, MOST = 8;
    /** Daqui para cima a luz a incomoda. */
    private static final int BRIGHT = 7;

    public Centipede(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.4, false));
        this.goalSelector.addGoal(2, new Shade());
        this.goalSelector.addGoal(3, new RandomStrollGoal(this, 1.0, 40));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    public int links() {
        return this.store();
    }

    @Override
    protected double gap(int index) {
        return index == 0 ? 0.9 : 1.0;
    }

    @Override
    protected float linkSize(int index) {
        return 1.0F;
    }

    @Override
    protected boolean isTail(int index) {
        return index == this.links() - 1;
    }

    @Override
    protected float linkWidth() {
        return 0.9F;
    }

    @Override
    protected float linkHeight() {
        return 0.9F;
    }

    @Override
    protected void tickBody() {
        if (!this.level().isClientSide() && this.links() == 0) this.setStore(LEAST + this.random.nextInt(MOST - LEAST + 1));
        super.tickBody();
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!super.doHurtTarget(level, target)) return false;
        this.voice("centipede_attack", 1.0F, 1.0F);
        int seconds = switch (level.getDifficulty()) {
            case HARD -> 20;
            case NORMAL -> 10;
            default -> 3;
        };
        if (level.getDifficulty() != Difficulty.PEACEFUL && target instanceof LivingEntity victim) victim.addEffect(new MobEffectInstance(MobEffects.POISON, seconds * 20, 1), this);
        return true;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.voice("centipede_walk", 0.7F, 1.0F);
    }

    /** No claro, procura o canto mais escuro por perto. */
    private final class Shade extends RandomStrollGoal {
        Shade() {
            super(Centipede.this, 1.0, 5);
        }

        @Override
        public boolean canUse() {
            return Centipede.this.getTarget() == null && light(Centipede.this.blockPosition()) > BRIGHT && super.canUse();
        }

        @Override
        protected @Nullable Vec3 getPosition() {
            Vec3 best = null;
            int least = light(Centipede.this.blockPosition());
            for (int i = 0; i < 8; i++) {
                Vec3 at = super.getPosition();
                if (at == null || light(BlockPos.containing(at)) >= least) continue;
                best = at;
                least = light(BlockPos.containing(at));
            }
            return best;
        }

        private int light(BlockPos pos) {
            return Centipede.this.level().getMaxLocalRawBrightness(pos);
        }
    }
}
