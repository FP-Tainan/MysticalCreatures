package net.mysticalcreatures.entity.prim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;

/** O creeper foguete: no meio do pavio dispara para cima, na direção da presa, e explode onde cair. O domado sobrevive à queda. */
public class RocketCreeper extends PrimCreeper {
    private static final EntityDataAccessor<Boolean> ROCKET = SynchedEntityData.defineId(RocketCreeper.class, EntityDataSerializers.BOOLEAN);
    private int flight;

    public RocketCreeper(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROCKET, false);
    }

    @Override
    protected void registerGoals() {
        this.petGoals();
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new Swell(this, 49.0));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Ocelot.class, 6.0F, 1.0, 1.2));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Cat.class, 6.0F, 1.0, 1.2));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(3, new WildHunt(this, () -> true));
        this.targetSelector.addGoal(4, new HurtByTargetGoal(this));
    }

    public boolean isRocket() {
        return this.entityData.get(ROCKET);
    }

    /** Sem quatro blocos livres acima da cabeça, ele nem tenta: explode no chão como os outros. */
    private boolean hasRoom() {
        Vec3 eyes = this.getEyePosition();
        return this.level().clip(new ClipContext(eyes, eyes.add(0.0, 4.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) return;
        if (this.isRocket()) {
            this.setSwellDir(-1);
            this.puff(ParticleTypes.SMOKE, 3);
            if (++this.flight > 3 && this.onGround()) this.land(level);
            return;
        }
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return;
        if (this.distanceToSqr(target) > 25.0 && this.swell > 0) this.swell = 0;
        if (this.swell > 15 && this.onGround() && this.hasRoom()) this.launch(target);
    }

    void launch(LivingEntity target) {
        this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0F, 0.5F);
        this.setDeltaMovement((target.getX() - this.getX()) / 6.0, 1.2, (target.getZ() - this.getZ()) / 6.0);
        this.needsSync = true;
        this.flight = 0;
        this.swell = 0;
        this.entityData.set(ROCKET, true);
    }

    private void land(ServerLevel level) {
        if (!this.isTame()) {
            this.burst(level);
            return;
        }
        this.entityData.set(ROCKET, false);
        this.setSwellDir(-1);
        this.blast(level);
        super.hurtServer(level, this.damageSources().generic(), 1.0F);
    }

    /** A própria explosão não o mata quando é de alguém. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isTame() && source.getEntity() == this) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (!this.isRocket()) super.playStepSound(pos, state);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Rocket", this.isRocket());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(ROCKET, input.getBooleanOr("Rocket", false));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.flying = this.isRocket();
        // subindo aponta para cima; caindo, de cabeça para baixo
        if (this.isRocket()) look.pitch = Math.clamp(90.0F - (float) this.getDeltaMovement().y * 175.0F, 0.0F, 180.0F);
    }
}
