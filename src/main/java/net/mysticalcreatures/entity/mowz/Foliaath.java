package net.mysticalcreatures.entity.mowz;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * A Foliata: uma planta da selva que parece folhagem até alguém chegar perto. Enterrada no lugar, ela se ergue, morde de perto e se
 * recolhe quando a presa vai embora; recolhida, nada a fere.
 */
public class Foliaath extends MowzieCreature {
    private static final int RISE = 30, MOUTH_WAIT = 30, MOUTH_ODDS = 50;
    private final Ramp rise = new Ramp(RISE), mouth = new Ramp(15), flail = new Ramp(5), still = new Ramp(10);
    /** Para onde o broto vai agora; só muda de ideia ao chegar. */
    private int goal;
    private boolean awake;
    private int calm, mouthIdle;

    public Foliaath(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Longe dos bichos mansos, e no chão da selva, não na copa das árvores. */
    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        if (level.getBlockState(pos.below()).is(BlockTags.LEAVES)) {
            boolean treetop = true;
            for (int i = 2; i < 4; i++) {
                BlockState state = level.getBlockState(pos.below(i));
                treetop &= state.isAir() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS);
            }
            if (treetop) return false;
        }
        return level.getEntitiesOfClass(Animal.class, new AABB(pos).inflate(5.0)).isEmpty();
    }

    @Override
    protected void registerGoals() {
        Predicate<LivingEntity> prey = other -> (other instanceof PathfinderMob || other instanceof Player) && !(other instanceof Foliaath) && !(other instanceof FoliaathBaby) && !(other instanceof Creeper);
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 0, true, false, (other, level) -> prey.test(other)) {
            /** Troca de presa assim que outra chega mais perto. */
            @Override
            public boolean canContinueToUse() {
                this.findTarget();
                return this.target == Foliaath.this.getTarget() && super.canContinueToUse();
            }
        });
    }

    /** O corpo não vira: só a cabeça procura a presa. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {}
        };
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.FOLIAATH_DIE;
    }

    @Override
    protected MowzAnim hurtAnim() {
        return MowzAnim.FOLIAATH_HURT;
    }

    /** Fora da folhagem e pronta para morder. */
    public boolean isAwake() {
        return this.awake;
    }

    @Override
    public void tick() {
        this.rise.next();
        this.mouth.next();
        this.flail.next();
        this.still.next();
        super.tick();
        if (this.isRemoved()) return;
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        this.yBodyRot = 0.0F;
        this.setYRot(0.0F);
        boolean dying = this.anim() == MowzAnim.FOLIAATH_DIE;
        if (this.level() instanceof ServerLevel && !this.isNoAi() || dying) this.watch(dying);
        this.grow();
        if (this.level().isClientSide()) this.voices();
        this.flail.toward(dying && this.animTick() <= 12);
        if (dying) this.still.step(1);
    }

    /** Quem está perto a faz subir; sem ninguém, ela volta para o chão. */
    private void watch(boolean dying) {
        LivingEntity target = this.getTarget();
        if (target != null) {
            double height = target.getY() - this.getY();
            this.yHeadRot = (float) Math.toDegrees(Mth.atan2(target.getZ() - this.getZ(), target.getX() - this.getX())) - 90.0F;
            if (this.reach() <= 4.0F && height >= -1.0 && height <= 2.0 && this.idle() && this.awake) this.animate(MowzAnim.FOLIAATH_ATTACK);
            if (this.reach() <= 10.5F && height >= -1.5 && height <= 2.0) {
                this.mark(ACTIVE, true);
                this.calm = 0;
            } else {
                this.settle();
            }
        } else {
            this.settle();
        }
        if (dying) this.mark(ACTIVE, true);
        // de boca aberta, ofega um pouco entre uma presa e outra
        if (this.rise.time() < RISE || !this.idle()) {
            this.mark(FLAG, false);
            this.mouthIdle = 0;
        } else if (this.mouth.time() == 0 || this.mouth.share() >= 1.0F) {
            if (++this.mouthIdle > MOUTH_WAIT && this.random.nextInt(MOUTH_ODDS) == 0) {
                this.mark(FLAG, !this.marked(FLAG));
                this.mouthIdle = 0;
            }
        }
    }

    private void settle() {
        if (this.calm > 30 || !this.idle()) return;
        this.mark(ACTIVE, false);
        this.calm++;
    }

    private void grow() {
        int now = this.rise.time();
        if (this.goal == now) this.goal = this.marked(ACTIVE) ? RISE : 0;
        else this.rise.step(now < this.goal ? 1 : -2);
        this.awake = this.rise.share() >= 0.8F;
        this.mouth.toward(this.marked(FLAG));
    }

    private void voices() {
        int up = this.rise.time(), before = this.rise.before(), open = this.mouth.time();
        if (up > before) {
            if (up == 1) this.say("rustle");
            else if (up == 5) this.say("emerge");
        } else if (up < before) {
            if (up == 28) this.say("rustle");
            else if (up == 24) this.say("retreat");
        }
        if (open > this.mouth.before()) {
            if (open == 1) this.say("rustle");
            else if (open == 13) this.say("grunt");
        }
        if (this.tickCount % 13 == 3 && !this.isDeadOrDying()) {
            if (open >= 10) this.say("pant1");
            else if (up >= 25) this.say("pant2");
        }
    }

    private void say(String voice) {
        SoundEvent sound = mowzSound("foliaath." + voice);
        if (sound != null && !this.isSilent()) this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), sound, this.getSoundSource(), 1.0F, 1.0F, false);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim != MowzAnim.FOLIAATH_ATTACK || tick != 3) return;
        LivingEntity target = this.getTarget();
        if (target != null && this.reach() <= 4.0F) this.strike(level, target, 1.0F, 2.0F, 0.0F);
        this.sound("foliaath.bite1", 1.0F, 1.0F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.mark(FLAG, false);
        // recolhida ela é só folhagem
        return (this.awake || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, damage);
    }

    /** Uma presa morta a deixa se curando por 15 s. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity killed, DamageSource source) {
        this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 1, true, true));
        return super.killedEntity(level, killed, source);
    }

    @Override
    public void push(double x, double y, double z) {
        super.push(0.0, y, 0.0);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return mowzSound("foliaath.hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return mowzSound("foliaath.die");
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}

    /** As contas: 0 a subida, 1 o arranque dela, 2 a dança que para na morte, 3 a boca, 4 o arranque da boca, 5 o debater. */
    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        look.values[0] = this.rise.smooth(partialTick);
        look.values[1] = look.values[0] - this.rise.late(partialTick);
        look.values[2] = this.still.late(partialTick);
        look.values[3] = this.mouth.smooth(partialTick);
        look.values[4] = look.values[3] - this.mouth.late(partialTick);
        look.values[5] = this.flail.smooth(partialTick);
    }
}
