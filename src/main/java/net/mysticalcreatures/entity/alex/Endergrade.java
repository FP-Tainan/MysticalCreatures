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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O endergrade: um tardígrado do End que boia de ilha em ilha comendo flores de coro. Com a sela leva um, e quem segura o coro na vara o
 * leva para onde olha, até para cima.
 */
public final class Endergrade extends AlexCreature {
    private static final int HUNGER = 400;
    /** A sela: a que altura fica e quanto está para trás do meio. */
    private static final double SEAT = 1.0, SEAT_BACK = 0.25;
    private @Nullable BlockPos flower;
    private @Nullable ItemEntity fruit;
    private int hunger = 100, search;

    public Endergrade(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Mate(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10.0F));
    }

    @Override
    protected double mateRange() {
        return 16.0;
    }

    public void saddle(boolean on) {
        this.mark(SADDLED, on);
    }

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    public boolean isFlyingVehicle() {
        return true;
    }

    // ---------------------------------------------------------------- na mão

    private static boolean isFood(ItemStack stack) {
        return stack.is(Items.CHORUS_FRUIT) || stack.is(Items.CHORUS_FLOWER);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isFood(stack)) {
            boolean sick = this.hasEffect(AlexEffects.ENDER_FLU);
            if (sick || this.getHealth() < this.getMaxHealth()) {
                if (!this.level().isClientSide()) {
                    this.munch(player, stack, sick ? 8.0F : 5.0F);
                    this.removeEffect(AlexEffects.ENDER_FLU);
                }
                return InteractionResult.SUCCESS;
            }
            if (this.isBaby()) {
                if (!this.level().isClientSide()) {
                    this.munch(player, stack, 0.0F);
                    this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
                }
                return InteractionResult.SUCCESS;
            }
            if (this.canCourt() && stack.is(Items.CHORUS_FRUIT)) {
                if (this.level() instanceof ServerLevel level) {
                    this.munch(player, stack, 0.0F);
                    this.fallInLove(level);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (this.isBaby()) return super.mobInteract(player, hand);
        if (stack.is(Items.SADDLE) && !this.isSaddled()) {
            if (!this.level().isClientSide()) {
                this.saddle(true);
                this.playSound(SoundEvents.PIG_SADDLE.value(), 1.0F, 1.0F);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isSaddled() && !this.isVehicle() && !player.isSecondaryUseActive()) {
            if (!this.level().isClientSide()) player.startRiding(this);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        if (this.isSaddled()) this.spawnAtLocation(level, new ItemStack(Items.SADDLE));
        this.saddle(false);
    }

    // ---------------------------------------------------------------- quem monta

    /** Só obedece a quem tem o coro na vara, com dono ou sem. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.isSaddled() && this.getFirstPassenger() instanceof Player player && (player.getMainHandItem().is(AlexItems.CHORUS_ON_A_STICK) || player.getOffhandItem().is(AlexItems.CHORUS_ON_A_STICK)) ? player : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.isSaddled() && !this.isBaby() && !this.isVehicle();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vec3 back = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(-SEAT_BACK);
        move.accept(passenger, this.getX() + back.x, this.getY() + SEAT - passenger.getVehicleAttachmentPoint(this).y, this.getZ() + back.z);
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        if (rider.zza == 0.0F && rider.xxa == 0.0F) return;
        this.setRot(rider.getYRot(), rider.getXRot() * 0.25F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    /** Vai para onde o cavaleiro olha: para cima e para baixo também. */
    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        if (rider.zza == 0.0F) return Vec3.ZERO;
        double up = rider.getLookAngle().y * 0.7;
        return new Vec3(rider.xxa * 0.5, rider.zza < 0.0F ? -up : up, rider.zza < 0.0F ? rider.zza * 0.5 : rider.zza);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return this.onGround() ? 0.012F : 0.036F;
    }

    @Override
    public void travel(Vec3 input) {
        if (this.getControllingPassenger() == null) {
            super.travel(input);
            return;
        }
        this.moveRelative(this.getSpeed(), input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(this.drag()));
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 5 == 0 && this.getDeltaMovement().lengthSqr() > 0.003) level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(0.4), this.getZ(), 1, 0.3, 0.2, 0.3, 0.01);
        if (this.hunger > 0) this.hunger--;
        this.mark(ACTIVE, this.hunger > HUNGER - 8);
        if (this.getControllingPassenger() != null) return;
        Vec3 there = this.isInLove() ? this.matePlace() : null;
        if (there != null) this.glide(there, 0.16, 0.06, 12.0F);
        else if (!this.graze(level)) this.roam(0.13, 0.04, 8.0F, 2.0, 9.0);
    }

    /** Come a fruta largada e a flor do pé de coro, quando tem fome. */
    private boolean graze(ServerLevel level) {
        if (this.hunger > 0) return false;
        if (--this.search <= 0) {
            this.search = 40;
            this.fruit = level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(12.0), item -> item.isAlive() && isFood(item.getItem()) && this.isOpen(item.position().add(0.0, 0.3, 0.0))).stream().findFirst().orElse(null);
            this.flower = this.fruit != null || !level.getGameRules().get(GameRules.MOB_GRIEFING) ? null : Liquid.closest(this, 12, 8, pos -> level.getBlockState(pos).is(Blocks.CHORUS_FLOWER));
        }
        if (this.fruit != null && this.fruit.isAlive()) {
            this.glide(this.fruit.position(), 0.2, 0.08, 14.0F);
            if (this.distanceToSqr(this.fruit) < 2.0) {
                this.fruit.getItem().shrink(1);
                if (this.fruit.getItem().isEmpty()) this.fruit.discard();
                this.eat();
            }
            return true;
        }
        if (this.flower != null && level.getBlockState(this.flower).is(Blocks.CHORUS_FLOWER)) {
            Vec3 at = Vec3.atCenterOf(this.flower);
            this.glide(at, 0.2, 0.08, 14.0F);
            if (this.getBoundingBox().inflate(0.7).contains(at)) {
                level.destroyBlock(this.flower, false, this);
                this.eat();
            }
            return true;
        }
        this.fruit = null;
        this.flower = null;
        return false;
    }

    private void eat() {
        this.hunger = HUNGER;
        this.fruit = null;
        this.flower = null;
        this.heal(5.0F);
        this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 0.9F);
    }

    /** Quanto falta para ter fome de novo. */
    public void starve() {
        this.hunger = 0;
        this.search = 0;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.SNAP, this.marked(ACTIVE), 1.0F, 5.0F);
        this.dip(172.0F, 60.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.size = 1.2F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Saddled", this.isSaddled());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.saddle(input.getBooleanOr("Saddled", false));
    }

    @Override
    protected @Nullable String lootName() {
        return "";
    }
}
