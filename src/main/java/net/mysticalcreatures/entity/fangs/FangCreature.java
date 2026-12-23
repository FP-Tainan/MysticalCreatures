package net.mysticalcreatures.entity.fangs;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * A base das criaturas do Fangs n' Claws 1.2.6. O original conta em ticks cada gesto (o golpe, a queda, o mergulho) e faz o
 * efeito no meio da conta; aqui o gesto é a {@link Creature.Action} da criatura, que o cliente já toca, e a conta é uma só.
 */
public abstract class FangCreature extends Creature {
    /** Gesto que fica até alguém trocar (escondida, caída). */
    protected static final int HOLD = Integer.MAX_VALUE;
    private int actTick, actLength;

    protected FangCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Turn(this);
    }

    /** A classe de cada espécie. */
    public static EntityType.EntityFactory<Creature> factory(Kind.Fang species) {
        return switch (species) {
            case HOBGOBLIN, CYCLOPS, HELL_HOBGOBLIN -> Hobgoblin::new;
            case DIRT_GOLEM, ICE_GOLEM -> DirtGolem::new;
            case GOBLIN -> FangGoblin::new;
            case DART_GOBLIN -> DartGoblin::new;
            case IMP -> FangImp::new;
            case OWLBEAR, SHRIKE -> Owlbear::new;
            case EVIL_BAT -> EvilBat::new;
            case FIRE_GHOST -> FireGhost::new;
            case MIMIC -> Mimic::new;
            case PLANT -> CarnivorousPlant::new;
            case WORM -> PurpleWorm::new;
            case NONE -> throw new IllegalArgumentException("sem espécie");
        };
    }

    /** O que cada espécie exige do lugar além da regra de luz, só para nascer sozinha no mundo. */
    public static boolean mayBeBorn(Kind kind, EntityType<Creature> type, ServerLevelAccessor level, BlockPos pos) {
        int hard = level.getDifficulty().getId();
        return switch (kind.fang) {
            // uma por região
            case DIRT_GOLEM, ICE_GOLEM -> crowd(type, level, pos, 48.0, 16.0) == 0;
            case OWLBEAR, SHRIKE -> crowd(type, level, pos, 48.0, 48.0) == 0;
            case DART_GOBLIN -> level.getLevel().isDarkOutside() && crowd(type, level, pos, 24.0, 8.0) < hard + 1;
            case IMP -> crowd(type, level, pos, 24.0, 8.0) < Math.min(4, hard + 1);
            case PLANT -> level.getBrightness(LightLayer.SKY, pos) > 0 && level.getBrightness(LightLayer.BLOCK, pos) <= 7;
            default -> true;
        };
    }

    private static int crowd(EntityType<Creature> type, ServerLevelAccessor level, BlockPos pos, double range, double height) {
        return level.getEntities(type, new AABB(pos).inflate(range, height, range), other -> true).size();
    }

    // ---------------------------------------------------------------- gestos

    /** Começa um gesto de tantos ticks; o tick 1 é este. */
    public final void act(Action action, int ticks) {
        this.setAction(action);
        this.actTick = 1;
        this.actLength = ticks;
    }

    /** Larga o gesto em curso. */
    public final void stopAct() {
        if (this.actLength == 0) return;
        this.actLength = 0;
        this.actTick = 0;
        this.setAction(Action.NONE);
    }

    public final boolean acting() {
        return this.actLength > 0;
    }

    public final boolean acting(Action action) {
        return this.actLength > 0 && this.action() == action;
    }

    /** Em que tick o gesto está; 0 = nenhum. */
    public final int actTick() {
        return this.actTick;
    }

    /** Chamado no servidor a cada tick do gesto, do segundo ao último. */
    protected void onAct(ServerLevel level, Action action, int tick) {}

    /** O gesto acabou sozinho (já sem ele). */
    protected void onActEnd(ServerLevel level, Action action) {}

    /** O tick da criatura no servidor, com a IA ligada, depois das metas. */
    protected void tickMind(ServerLevel level) {}

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || this.isRemoved() || this.isDeadOrDying() || FangEffects.helpless(this)) return;
        if (this.actLength > 0) {
            Action action = this.action();
            this.actTick++;
            this.onAct(level, action, this.actTick);
            if (this.actLength > 0 && this.actLength != HOLD && this.action() == action && this.actTick >= this.actLength) {
                this.actLength = 0;
                this.actTick = 0;
                this.setAction(Action.NONE);
                this.onActEnd(level, action);
            }
        }
        this.tickMind(level);
    }

    // ---------------------------------------------------------------- andar

    /** Quanto da virada até o rumo o corpo faz por tick, no lugar dos 90 graus do jogo; 0 = o do jogo. */
    protected float turnRate() {
        return 0.0F;
    }

    /** Correndo: o cliente troca de animação. */
    public boolean isRunning() {
        return this.isAggressive();
    }

    public void setRunning(boolean running) {
        this.setAggressive(running);
    }

    /** O controle do original, que vira devagar. */
    private static final class Turn extends MoveControl<FangCreature> {
        Turn(FangCreature mob) {
            super(mob);
        }

        @Override
        protected float rotlerp(float from, float to, float max) {
            float rate = this.mob.turnRate();
            return rate <= 0.0F ? super.rotlerp(from, to, max) : from + Mth.wrapDegrees(to - from) * rate;
        }
    }

    // ---------------------------------------------------------------- ajudas

    /** O golpe de verdade, sem animação nem conta: é o que o gesto chama na hora certa. */
    protected final boolean strike(ServerLevel level, LivingEntity target) {
        return this.landHit(level, target);
    }

    protected final void sound(String event, float volume, float pitch) {
        SoundEvent sound = MysticalCreatures.sound("fangs." + event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    protected static @Nullable SoundEvent fangSound(String event) {
        return MysticalCreatures.sound("fangs." + event);
    }

    protected final void particles(ServerLevel level, ParticleOptions particle, double x, double y, double z, int count, double spread, double speed) {
        level.sendParticles(particle, x, y, z, count, spread, spread, spread, speed);
    }

    /** O jogador que se pode caçar (nem criativo nem espectador) mais perto. */
    protected final @Nullable Player nearestPrey(double range) {
        return this.level().getNearestPlayer(this.getX(), this.getY(), this.getZ(), range, true);
    }

    /** Quantos vivos desta espécie há em volta. */
    protected final long countNear(double range, double height, Predicate<Creature> which) {
        return this.level().getEntitiesOfClass(Creature.class, this.getBoundingBox().inflate(range, height, range), other -> other != this && other.kind() == this.kind() && which.test(other)).size();
    }

    protected static boolean huntable(@Nullable LivingEntity target) {
        return target != null && target.isAlive() && !(target instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    /** O que o desenho precisa saber além do comum; cada criatura completa. */
    public void look(FangLook look, float partialTick) {
        look.reset();
        look.running = this.isRunning();
    }

    /** Uma meta que vale enquanto houver alvo vivo. */
    protected abstract static class CombatGoal extends Goal {
        protected final Mob self;

        protected CombatGoal(Mob self) {
            this.self = self;
            this.setFlags(java.util.EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.self.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }
}
