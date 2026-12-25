package net.mysticalcreatures.entity.alex;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * O mosco distorcido, em que o mosquito carmesim doente se transforma: soca com os dois braços, esmaga o chão, agarra a presa e lhe bebe
 * o sangue. Quem corre dele o vê levantar voo e cair em cima; ferido, cospe a hemolinfa de longe.
 */
public final class WarpedMosco extends AlexCreature {
    private static final double PUNCH = 4.7, SLAM = 5.0, FAR = 12.0;
    private static final float WEAK = 0.25F;
    private int wait, flight, dash, lost, path;

    public WarpedMosco(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return !WarpedMosco.this.isAloft() && WarpedMosco.this.getTarget() == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 30, true, false, (other, level) -> other.is(beasts("mosquito_prey"))));
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof CrimsonMosquito || other instanceof WarpedMosco || super.considersEntityAsAlly(other);
    }

    public boolean isAloft() {
        return this.marked(ACTIVE);
    }

    @Override
    protected boolean floats() {
        return this.isAloft();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.wait > 0) this.wait--;
        if (this.anim() != MowzAnim.WARPED_MOSCO_SUCK && this.isVehicle()) this.ejectPassengers();
        if (this.horizontalCollision) this.clear(level, this.getBoundingBox().inflate(0.4), state -> state.is(BlockTags.LEAVES) || state.is(Blocks.NETHER_WART_BLOCK) || state.is(Blocks.WARPED_WART_BLOCK));
        if (this.isAloft()) {
            this.fly(level, target);
            return;
        }
        if (target == null || !this.idle()) {
            this.lost = 0;
            return;
        }
        float reach = this.reach();
        boolean sees = this.hasLineOfSight(target);
        this.lost = !sees || Math.abs(target.getY() - this.getY()) > 4.0 && this.navigation.isDone() ? this.lost + 1 : 0;
        if (reach > FAR && this.wait == 0 || this.lost > 60) {
            this.takeOff();
            return;
        }
        if (this.wait == 0 && sees && this.getHealth() < this.getMaxHealth() * WEAK && reach > 6.0F) {
            this.navigation.stop();
            this.animate(MowzAnim.WARPED_MOSCO_SPIT);
            return;
        }
        if (reach < PUNCH - 1.2 && this.wait == 0 && sees) {
            this.navigation.stop();
            this.animate(this.pickBlow(target));
            return;
        }
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (--this.path <= 0) {
            this.path = 8;
            this.navigation.moveTo(target, 1.25);
        }
    }

    /** O golpe da vez: beber só de quem cabe nas mãos dele. */
    private MowzAnim pickBlow(LivingEntity target) {
        int roll = this.random.nextInt(10);
        if (roll < 2 && target.getBbWidth() < 1.6F && !target.isPassenger()) return MowzAnim.WARPED_MOSCO_SUCK;
        if (roll < 4) return MowzAnim.WARPED_MOSCO_SLAM;
        return roll % 2 == 0 ? MowzAnim.WARPED_MOSCO_PUNCH_R : MowzAnim.WARPED_MOSCO_PUNCH_L;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (target != null && anim != MowzAnim.WARPED_MOSCO_SUCK) this.face(target, 12.0F);
        switch (anim) {
            case WARPED_MOSCO_PUNCH_R, WARPED_MOSCO_PUNCH_L -> {
                if (tick != 13 || target == null || this.reach() > PUNCH) return;
                this.strike(level, target, 1.0F, 1.0F, 0.0F);
                this.fling(target, 0.9, 0.35);
            }
            case WARPED_MOSCO_SLAM -> {
                if (tick == 19) this.slam(level);
            }
            case WARPED_MOSCO_SUCK -> this.suck(level, target, tick);
            case WARPED_MOSCO_SPIT -> {
                if (target != null && tick >= 10 && tick <= 40 && tick % 10 == 0) this.spit(level, target);
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        this.ejectPassengers();
        this.wait = 8 + this.random.nextInt(14);
    }

    private void slam(ServerLevel level) {
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.3F);
        this.shake(level, 12.0F, 0.12F, 6, 8);
        BlockState ground = level.getBlockState(this.blockPosition().below());
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.2, this.getZ(), 80, 2.4, 0.1, 2.4, 0.2);
        for (LivingEntity other : this.around(SLAM, 3.0)) {
            if (this.isAlliedTo(other) || !huntable(other) || !this.wound(level, other, 10.0F + this.random.nextInt(9))) continue;
            this.fling(other, 0.6, 0.75);
        }
    }

    /** Agarra a presa na frente do corpo e bebe até a animação acabar, ou até ela escapar. */
    private void suck(ServerLevel level, @Nullable LivingEntity target, int tick) {
        if (tick == 3 && target != null && this.reach() < PUNCH) {
            this.face(target, 60.0F);
            target.startRiding(this, true, true);
        }
        if (tick < 10 || tick % 4 != 0 || !(this.getFirstPassenger() instanceof LivingEntity held)) return;
        if (!this.wound(level, held, 3.0F)) return;
        this.heal(1.0F);
        this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1));
    }

    private void spit(ServerLevel level, LivingEntity target) {
        Vec3 mouth = this.ahead(1.0, 0.0, 3.0), way = target.getEyePosition().subtract(mouth);
        for (int i = 2 + this.random.nextInt(2); i > 0; i--) {
            Vec3 stray = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).scale(way.length() * 0.04);
            AlexShot.shoot(level, AlexShot.Flavor.HEMOLYMPH, this, mouth, way.add(stray).add(0.0, way.horizontalDistance() * 0.07, 0.0), 1.2, null);
        }
        this.playSound(SoundEvents.LLAMA_SPIT, 1.5F, 0.6F);
    }

    // ---------------------------------------------------------------- o voo

    public void takeOff() {
        this.navigation.stop();
        this.mark(ACTIVE, true);
        this.flight = 0;
        this.dash = 20;
        this.lost = 0;
    }

    private void land() {
        this.mark(ACTIVE, false);
        this.wait = 30;
    }

    /** Sobe um segundo inteiro e cai em cima da presa; acertou, pousa. */
    private void fly(ServerLevel level, @Nullable LivingEntity target) {
        if (++this.flight > 240 || target == null) {
            Vec3 way = this.getDeltaMovement();
            this.setDeltaMovement(way.x * 0.8, -0.35, way.z * 0.8);
            if (this.onGround() || this.flight > 400) this.land();
            return;
        }
        if (this.dash > 0) {
            this.dash--;
            this.glide(this.position().add(0.0, 4.0, 0.0), 0.4, 0.15, 0.0F);
            this.face(target, 20.0F);
            return;
        }
        Vec3 at = target.position();
        this.glide(at, 0.95, 0.2, 25.0F);
        if (this.touches(target, 0.6)) {
            this.wound(level, target, 5.0F);
            this.fling(target, 1.1, 0.4);
            if (this.random.nextInt(3) == 0 && this.reach() > 6.0F) this.dash = 20;
            else this.land();
        } else if (this.onGround() && this.reach() < 6.0F) {
            this.land();
        } else if ((this.horizontalCollision || this.verticalCollision) && this.flight % 30 == 0) {
            this.dash = 15;
        }
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vec3 at = this.ahead(2.0, 0.0, 1.1);
        move.accept(passenger, at.x, at.y, at.z);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected void tickBody() {
        boolean left = this.getId() % 2 == 0;
        this.leans.toward(Lean.LEFT, this.isAloft() && left, 1.0F, 5.0F);
        this.leans.toward(Lean.RIGHT, this.isAloft() && !left, 1.0F, 5.0F);
        if (this.isAloft() && !this.level().isClientSide() && this.tickCount % 12 == 0) this.playSound(SoundEvents.BEE_LOOP, 1.4F, 0.5F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.flying = this.isAloft();
    }

    /** O mosquito doente cresceu e virou isto: guarda dele o nome e a presa. */
    static @Nullable WarpedMosco grownFrom(ServerLevel level, CrimsonMosquito mosquito) {
        if (!(net.mysticalcreatures.Kind.byId("warped_mosco").type().create(level, net.minecraft.world.entity.EntitySpawnReason.CONVERSION) instanceof WarpedMosco mosco)) return null;
        mosco.snapTo(mosquito.getX(), mosquito.getY(), mosquito.getZ(), mosquito.getYRot(), 0.0F);
        mosco.setCustomName(mosquito.getCustomName());
        if (mosquito.isPersistenceRequired()) mosco.setPersistenceRequired();
        if (!level.addFreshEntity(mosco)) return null;
        mosco.setTarget(mosquito.getTarget());
        mosco.wait = 20;
        level.sendParticles(ParticleTypes.WARPED_SPORE, mosco.getX(), mosco.getY(0.5), mosco.getZ(), 80, 1.0, Math.clamp(mosco.getBbHeight() * 0.4, 0.5, 2.0), 1.0, 0.05);
        return mosco;
    }
}
