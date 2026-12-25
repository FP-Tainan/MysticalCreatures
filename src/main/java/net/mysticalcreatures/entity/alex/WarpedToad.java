package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O sapo distorcido: pula, nada na água e na lava, e pesca insetos com a língua. Os mosquitos carmesins ele engole inteiros; com uma larva
 * deles se faz um amigo.
 */
public final class WarpedToad extends AlexCreature {
    /** A língua: até onde chega, quantos ticks leva para ir e voltar, e quantos espera até a próxima. */
    public static final double TONGUE = 7.0;
    private static final int LASH = 10, REST = 14;
    private static final float WHOLE = 1000.0F;
    private int lash, rest, leap, blink, nextBlink = 60, swim;
    private boolean leapt;
    private @Nullable Vec3 course, shore;

    public WarpedToad(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.LAVA, 0.0F);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
        this.setPathfindingMalus(PathType.FIRE, 0.0F);
        this.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0.0F);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new PetGoals.Sit(this));
        this.goalSelector.addGoal(2, new Mate(this, 1.0));
        this.goalSelector.addGoal(4, new PetGoals.Follow(this, 1.3, 7.0F, 3.0F));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0, 60));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this, WarpedToad.class));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 20, true, false, (other, level) -> !this.isStaying() && other.is(beasts("warped_toad_prey"))));
    }

    private boolean swims() {
        return this.isInLava() || this.isInWater();
    }

    @Override
    protected boolean floats() {
        return this.swims();
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return distance > 8.0 && super.causeFallDamage(distance - 8.0, multiplier, source);
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean larva = stack.is(AlexItems.MOSQUITO_LARVA);
        if (larva && !this.isTame() && !this.isBaby()) {
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 0.0F);
                if (this.random.nextInt(3) == 0) {
                    this.tame(player);
                    this.command(ESCORT);
                    this.hearts(level, 7);
                } else {
                    this.cloud(level, ParticleTypes.SMOKE, 7);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isTame() && stack.is(AlexItems.INSECTS) && (this.getHealth() < this.getMaxHealth() || this.isBaby())) {
            if (!this.level().isClientSide()) {
                this.munch(player, stack, 5.0F);
                if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
            }
            return InteractionResult.SUCCESS;
        }
        if (larva && this.isTame() && this.canCourt()) {
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 0.0F);
                this.fallInLove(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isOwnedBy(player) && !this.isBaby() && hand == InteractionHand.MAIN_HAND) {
            if (!this.level().isClientSide()) this.nextOrder(player);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    /** O domado aguenta mais. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return super.hurtServer(level, source, this.isTame() && source.getEntity() != null ? (damage + 1.0F) / 3.0F : damage);
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        if (this.leap > 0) this.leap--;
        if (this.onGround() && this.leapt) {
            this.leapt = false;
            this.leap = Math.max(this.leap, 12);
        }
        if (--this.nextBlink <= 0) {
            this.blink = 8;
            this.nextBlink = 40 + this.random.nextInt(120);
        }
        if (this.blink > 0) this.blink--;
        this.mark(SIDE, this.blink > 0);
        LivingEntity target = this.getTarget();
        if (target != null && (!huntable(target) || this.isStaying())) this.setTarget(target = null);
        if (this.lash > 0) this.lash(level);
        else if (target != null) this.pursue(target);
        if (this.swims()) this.paddle(target);
        else if (this.onGround() && !this.isStaying()) this.hop(target);
    }

    private void pursue(LivingEntity target) {
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.distanceTo(target) < TONGUE && this.getSensing().hasLineOfSight(target)) {
            this.navigation.stop();
            this.face(target, 30.0F);
            if (this.rest > 0) return;
            this.lash = 1;
            this.hold(target);
            this.mark(ACTIVE, true);
            this.playSound(SoundEvents.FROG_TONGUE, 1.0F, 0.8F);
        } else if (this.tickCount % 10 == 0 && !this.swims()) {
            this.navigation.moveTo(target, 1.4);
        }
    }

    /** A língua vai em cinco ticks, agarra, e volta trazendo o que pegou. */
    private void lash(ServerLevel level) {
        LivingEntity prey = this.held();
        if (prey != null) this.face(prey, 40.0F);
        this.lash++;
        if (this.lash == LASH / 2 + 1 && prey != null && this.distanceTo(prey) < TONGUE + 1.5) {
            this.wound(level, prey, (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) + 2.0F);
            Vec3 pull = this.position().subtract(prey.position());
            prey.setDeltaMovement(prey.getDeltaMovement().scale(0.3).add(pull.scale(0.22)).add(0.0, 0.15, 0.0));
            prey.needsSync = true;
        }
        if (this.lash == LASH / 2 + 2) this.mark(ACTIVE, false);
        if (this.lash <= LASH) return;
        if (prey instanceof CrimsonMosquito mosquito && this.distanceTo(mosquito) < 4.0F) {
            // o mosquito desce inteiro
            mosquito.hurtServer(level, this.damageSources().mobAttack(this), WHOLE);
            this.heal(5.0F);
            this.playSound(SoundEvents.GENERIC_EAT.value(), 1.2F, 0.7F);
        }
        this.lash = 0;
        this.rest = REST;
        this.mark(ACTIVE, false);
        this.hold(null);
    }

    /** Pula para a frente quando já vai para algum lugar. */
    private void hop(@Nullable LivingEntity target) {
        if (this.leap > 0 || this.lash > 0 || this.navigation.isDone() || this.navigation.getPath() == null) return;
        BlockPos next = this.navigation.getPath().getEndNode() == null ? null : this.navigation.getPath().getEndNode().asBlockPos();
        if (next == null) return;
        Vec3 way = Vec3.atBottomCenterOf(next).subtract(this.position());
        double far = way.horizontalDistance();
        if (far < 3.0 || this.random.nextInt(target == null ? 30 : 8) != 0) return;
        Vec3 out = way.horizontal().normalize().scale(Math.min(0.75, 0.25 + far * 0.06));
        // só pula para onde há chão, água ou lava
        Vec3 land = this.position().add(out.scale(7.0));
        if (this.ground(land.add(0.0, 2.0, 0.0)) < this.getY() - 6.0) return;
        this.setDeltaMovement(out.x, 0.55, out.z);
        this.steer(out.x, out.z, 180.0F);
        this.needsSync = true;
        this.leapt = true;
        this.leap = 40;
        this.playSound(SoundEvents.FROG_LONG_JUMP, 0.8F, 0.7F);
    }

    /** Nada: atrás da presa, do dono, a esmo, e depois de um tempo procura a margem. */
    private void paddle(@Nullable LivingEntity target) {
        this.leapt = false;
        LivingEntity owner = this.getOwner();
        double depth = Liquid.surface(this.level(), this.position().add(0.0, 0.3, 0.0)) - 0.55;
        if (this.isStaying()) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.7).add(0.0, Math.clamp((depth - this.getY()) * 0.05, -0.03, 0.03), 0.0));
            return;
        }
        Vec3 to;
        if (target != null) to = target.position();
        else if (this.isEscorting() && owner != null && this.distanceToSqr(owner) > 25.0) to = owner.position();
        else {
            if (++this.swim > 160 || this.shore != null) {
                if (this.shore == null || this.tickCount % 60 == 0) this.shore = this.bank();
                if (this.shore == null) this.swim = 60;
            }
            if (this.shore == null && (this.course == null || this.course.distanceToSqr(this.position()) < 1.5 || this.horizontalCollision || this.tickCount % 80 == 0)) this.course = Liquid.course(this, 8.0, 2.0);
            to = this.shore != null ? this.shore : this.course;
        }
        if (to == null) return;
        this.glide(to, 0.22, 0.12, 14.0F);
        if (this.horizontalCollision && this.getY() > depth - 1.0) this.setDeltaMovement(this.getDeltaMovement().x, 0.42, this.getDeltaMovement().z);
    }

    private @Nullable Vec3 bank() {
        BlockPos pos = Liquid.closest(this, 10, 3, at -> {
            BlockState below = this.level().getBlockState(at.below());
            return below.isFaceSturdy(this.level(), at.below(), net.minecraft.core.Direction.UP) && this.level().isEmptyBlock(at) && this.level().isEmptyBlock(at.above());
        });
        return pos == null ? null : Vec3.atBottomCenterOf(pos);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        boolean air = !this.onGround() && !this.swims() && !this.isPassenger();
        double rise = this.getY() - this.yo;
        if (!this.level().isClientSide() && !this.swims()) {
            this.swim = 0;
            this.shore = null;
        }
        this.leans.toward(Lean.SNAP, this.marked(ACTIVE), 1.0F, 5.0F);
        this.leans.toward(Lean.BLINK, this.marked(SIDE), 1.0F, 5.0F);
        this.leans.toward(Lean.SIT, this.isInSittingPose(), 1.0F, 5.0F);
        this.leans.toward(Lean.SWIM, this.swims(), 1.0F, 5.0F);
        this.leans.toward(Lean.JUMP, air && rise > 0.02, air && rise > 0.02 ? 2.0F : 1.0F, 5.0F);
        this.leans.toward(Lean.FALL, air && rise < -0.08, 1.0F, 5.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        LivingEntity prey = this.held();
        look.alex.reach = prey == null ? 1.0F : Math.clamp(this.distanceTo(prey), 1.0F, (float) TONGUE);
        look.size = 1.25F;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.hold(null);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof WarpedToad toad && !toad.isTame() && !this.isTame() || super.considersEntityAsAlly(other);
    }
}
