package net.mysticalcreatures.entity.prim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.item.PrimItems;
import org.jspecify.annotations.Nullable;

/**
 * O filhote de aranha: da mãe, defende a família; do ovo atirado, é do jogador. Olho de aranha fermentado o faz crescer cinco
 * vezes, e a adulta vira montaria que escala parede e pula alto.
 */
public class BabySpider extends PrimSpider {
    public static final int GROWN = 5;
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(BabySpider.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EYES = SynchedEntityData.defineId(BabySpider.class, EntityDataSerializers.INT);
    private int rideWait;

    public BabySpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.rideWait = this.random.nextInt(100);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROWTH, 0);
        builder.define(EYES, DyeColor.RED.getId());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new PetGoals.Sit(this));
        this.goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4F));
        this.goalSelector.addGoal(4, new Bite(this));
        this.goalSelector.addGoal(5, new PetGoals.Follow(this, 1.0, 8.0F, 2.0F));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(3, new PetGoals.OwnerHurt(this));
    }

    public @Nullable MotherSpider mother() {
        return this.getOwner() instanceof MotherSpider mother ? mother : null;
    }

    /** De um jogador, e não da mãe. */
    private boolean belongsTo(Player player) {
        return this.isTame() && this.isOwnedBy(player);
    }

    @Override
    public boolean followsOwner() {
        return super.followsOwner() || this.mother() != null && !this.isPassenger();
    }

    // ---------------------------------------------------------------- crescer

    public int growth() {
        return this.entityData.get(GROWTH);
    }

    public void setGrowth(int growth) {
        this.entityData.set(GROWTH, Math.clamp(growth, 0, GROWN));
        this.refreshDimensions();
    }

    public DyeColor eyes() {
        return DyeColor.byId(this.entityData.get(EYES));
    }

    public void setEyes(DyeColor color) {
        this.entityData.set(EYES, color.getId());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (GROWTH.equals(accessor)) this.refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        float width = 0.5F + 0.2F * this.growth(), height = 0.3F + 0.1F * this.growth();
        return EntityDimensions.scalable(width, height).withEyeHeight(height * 0.5F);
    }

    private void grow() {
        this.setGrowth(this.growth() + 1);
        this.puff(ParticleTypes.SMOKE, 8);
        if (this.growth() < GROWN) return;
        this.setEyes(DyeColor.byId(this.random.nextInt(16)));
        this.base(Attributes.MOVEMENT_SPEED, 0.3 + this.random.nextFloat() * 0.1);
        this.base(Attributes.MAX_HEALTH, 30.0);
        this.setHealth(30.0F);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean server = this.level() instanceof ServerLevel;
        if (stack.is(Items.FERMENTED_SPIDER_EYE) && this.growth() < GROWN) {
            if (server) {
                stack.consume(1, player);
                this.grow();
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(PrimItems.SPIDER_EGGSHELL) && this.growth() == 0) {
            // de volta ao ovo
            if (server) {
                stack.consume(1, player);
                this.puff(ParticleTypes.POOF, 8);
                ItemStack egg = new ItemStack(PrimItems.SPIDER_EGG);
                if (!player.getInventory().add(egg)) this.spawnAtLocation((ServerLevel) this.level(), egg);
                this.discard();
            }
            return InteractionResult.SUCCESS;
        }
        DyeColor dye = stack.get(DataComponents.DYE);
        if (dye != null && dye != this.eyes()) {
            if (server) {
                stack.consume(1, player);
                this.setEyes(dye);
            }
            return InteractionResult.SUCCESS;
        }
        if (!this.belongsTo(player)) return super.mobInteract(player, hand);
        if (stack.is(Items.ROTTEN_FLESH) && this.getHealth() < this.getMaxHealth()) {
            if (server) {
                stack.consume(1, player);
                this.heal(20.0F);
                this.puff(ParticleTypes.HEART, 5);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            // crescida, leva o dono; agachado (ou ainda pequena), senta e levanta
            if (server) {
                if (this.growth() >= GROWN && !player.isSecondaryUseActive()) {
                    this.setOrderedToSit(false);
                    this.setInSittingPose(false);
                    player.startRiding(this);
                } else {
                    this.setOrderedToSit(!this.isOrderedToSit());
                    this.puff(ParticleTypes.NOTE, 3);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    // ---------------------------------------------------------------- a família

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (!this.isTame()) this.level().addParticle(ParticleTypes.SPLASH, this.getRandomX(1.0), this.getY() + 0.6, this.getRandomZ(1.0), 0.0, 0.0, 0.0);
            return;
        }
        MotherSpider mother = this.mother();
        if (++this.rideWait > 100 && mother != null && !mother.isVehicle() && this.distanceToSqr(mother) < 16.0) {
            this.rideWait = 0;
            this.startRiding(mother, true, false);
        }
        // órfão, fica sem dono
        if (this.isTame() && this.tickCount > 100 && this.tickCount % 40 == 0 && this.getOwner() == null && !this.isPersistenceRequired()) this.setOwnerReference(null);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        MotherSpider mother = this.mother();
        if (source.is(DamageTypes.IN_WALL) && this.isPassenger()) return false;
        if (mother != null) mother.avenge(source.getEntity() instanceof LivingEntity living ? living : null);
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean isPushable() {
        return !this.isVehicle() && super.isPushable();
    }

    // ---------------------------------------------------------------- a montaria

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.growth() >= GROWN && this.getFirstPassenger() instanceof Player player ? player : null;
    }

    /** Montada, agarra-se a qualquer parede do lado. */
    @Override
    public boolean onClimbable() {
        if (super.onClimbable()) return true;
        if (!this.isVehicle()) return false;
        BlockPos pos = this.blockPosition();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos wall = pos.relative(side);
            if (this.level().getBlockState(wall).isCollisionShapeFullBlock(this.level(), wall)) return true;
        }
        return false;
    }

    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        this.setRot(controller.getYRot(), controller.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        if (this.isInWater() && !this.isClimbing()) this.setDeltaMovement(this.getDeltaMovement().x, 0.02, this.getDeltaMovement().z);
        if (controller.isJumping() && this.onGround()) this.jumpFromGround();
    }

    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        float ahead = controller.zza <= 0.0F ? controller.zza * 0.5F : controller.zza;
        return new Vec3(controller.xxa * 0.5F, 0.0, ahead);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) / 1.5F;
    }

    @Override
    protected float getJumpPower() {
        return this.isVehicle() ? 0.62F * this.getBlockJumpFactor() : super.getJumpPower();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return !this.isVehicle() && super.causeFallDamage(distance, multiplier, source);
    }

    // ---------------------------------------------------------------- gravação e desenho

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Growth", this.growth());
        output.putInt("Eyes", this.eyes().getId());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setGrowth(input.getIntOr("Growth", 0));
        this.setEyes(DyeColor.byId(input.getIntOr("Eyes", DyeColor.RED.getId())));
        if (this.growth() >= GROWN) {
            this.base(Attributes.MAX_HEALTH, 30.0);
            this.setHealth(input.getFloatOr("Health", 30.0F));
        }
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.width = look.tall = this.growth() >= GROWN ? 1.0F : 0.5F + 0.1F * this.growth();
        if (this.growth() >= GROWN) look.texture = "prim/spider";
        look.glow("prim/spider_eyes", 0xFFA60202);
        if (this.growth() >= GROWN) look.dye = this.eyes();
    }
}
