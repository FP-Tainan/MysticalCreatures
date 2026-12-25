package net.mysticalcreatures.entity.alex;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/** O filhote do cavaleiro de basalto: um girino de lava. Atirado por um adulto, quica por toda parte; com larvas de mosquito, cresce. */
public final class Stradpole extends AlexCreature implements Bucketable {
    private static final int FROM_BUCKET = MARK;
    private static final float HIT = 3.0F, GROWS = 0.45F;
    private static final int MOST_BOUNCES = 20, LONGEST = 200, FORGOTTEN = 100;
    private static final double WEIGHT = 0.04;
    private @Nullable Vec3 course;
    private @Nullable UUID thrower;
    private int flown, bounces, spent = -1, idle;

    public Stradpole(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Sai da atiradeira com este impulso. */
    static void launch(ServerLevel level, LivingEntity thrower, Vec3 from, Vec3 way) {
        if (!(Kind.byId("stradpole").type().create(level, EntitySpawnReason.TRIGGERED) instanceof Stradpole pole)) return;
        pole.setPos(from);
        pole.thrower = thrower.getUUID();
        pole.mark(ACTIVE, true);
        pole.setDeltaMovement(way);
        pole.steer(way.x, way.z, 360.0F);
        level.addFreshEntity(pole);
    }

    @Override
    protected void registerGoals() {}

    public boolean isLaunched() {
        return this.marked(ACTIVE);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Straddler || other instanceof Stradpole || super.considersEntityAsAlly(other);
    }

    private boolean swims() {
        return this.isInLava() || this.isInWater();
    }

    @Override
    protected boolean floats() {
        return !this.isLaunched() && this.swims();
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
        return false;
    }

    /** No ar, atirado, não perde o impulso: quica no que encontra. */
    @Override
    public void travel(Vec3 input) {
        if (!this.isLaunched()) {
            super.travel(input);
            return;
        }
        Vec3 way = this.getDeltaMovement().subtract(0.0, WEIGHT, 0.0);
        this.setDeltaMovement(way);
        this.move(MoverType.SELF, way);
        if (!this.horizontalCollision && !this.verticalCollision) return;
        Vec3 left = this.getDeltaMovement();
        this.setDeltaMovement(Math.abs(left.x) < Math.abs(way.x) * 0.5 ? -way.x * 0.85 : way.x, Math.abs(left.y) < Math.abs(way.y) * 0.5 ? -way.y * 0.8 : way.y, Math.abs(left.z) < Math.abs(way.z) * 0.5 ? -way.z * 0.85 : way.z);
        if (this.level().isClientSide()) return;
        this.bounces++;
        this.needsSync = true;
        this.playSound(SoundEvents.SLIME_BLOCK.hitSound().orElseThrow().value(), 0.8F, 1.4F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.isLaunched()) {
            this.fly(level);
            return;
        }
        if (this.spent >= 0 && ++this.spent > FORGOTTEN && !this.fromBucket() && !this.hasCustomName()) {
            this.discard();
            return;
        }
        if (this.swims()) {
            if (this.course == null || this.course.distanceToSqr(this.position()) < 1.0 || this.horizontalCollision || --this.idle <= 0) {
                this.idle = 60 + this.random.nextInt(60);
                this.course = Liquid.course(this, 7.0, 3.0);
            }
            if (this.course != null) this.glide(this.course, 0.13, 0.12, 14.0F);
            this.point(this.getDeltaMovement(), 14.0F, 8.0F);
        } else if (this.onGround()) {
            // fora da lava, pula de lado
            this.setXRot(0.0F);
            this.setDeltaMovement(this.getDeltaMovement().add((this.random.nextFloat() * 2.0F - 1.0F) * 0.1F, 0.35, (this.random.nextFloat() * 2.0F - 1.0F) * 0.1F));
            this.needsSync = true;
            this.playSound(SoundEvents.COD_FLOP, 0.8F, 0.8F);
        }
    }

    private void fly(ServerLevel level) {
        this.point(this.getDeltaMovement(), 40.0F, 30.0F);
        if (++this.flown > LONGEST || this.bounces > MOST_BOUNCES || this.flown > 5 && this.swims() || this.bounces > 3 && this.getDeltaMovement().lengthSqr() < 0.02) {
            this.mark(ACTIVE, false);
            this.spent = 0;
            return;
        }
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.2), other -> other != this && huntable(other) && !this.isAlliedTo(other))) {
            Entity owner = this.thrower == null ? null : level.getEntity(this.thrower);
            if (!other.hurtServer(level, this.damageSources().thrown(this, owner), HIT)) continue;
            this.fling(other, 0.4, 0.25);
            this.setDeltaMovement(this.getDeltaMovement().scale(-0.5));
            this.bounces++;
            return;
        }
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(AlexItems.MOSQUITO_LARVA)) {
            if (this.level() instanceof ServerLevel level) {
                stack.consume(1, player);
                this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.4F);
                if (this.random.nextFloat() < GROWS) this.grow(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.LAVA_BUCKET) && this.isAlive()) {
            this.playSound(this.getPickupSound(), 1.0F, 1.0F);
            if (!this.level().isClientSide()) {
                ItemStack bucket = this.getBucketItemStack();
                this.saveToBucketTag(bucket);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, bucket, false));
                this.discard();
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    /** Vira adulto, no mesmo lugar e com o mesmo nome. */
    public @Nullable Straddler grow(ServerLevel level) {
        if (!(Kind.byId("straddler").type().create(level, EntitySpawnReason.CONVERSION) instanceof Straddler adult)) return null;
        adult.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        adult.setCustomName(this.getCustomName());
        adult.setPersistenceRequired();
        if (!level.addFreshEntity(adult)) return null;
        this.discard();
        return adult;
    }

    @Override
    public boolean fromBucket() {
        return this.marked(FROM_BUCKET);
    }

    @Override
    public void setFromBucket(boolean fromBucket) {
        this.mark(FROM_BUCKET, fromBucket);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void saveToBucketTag(ItemStack bucket) {
        Bucketable.saveDefaultDataToBucketTag(this, bucket);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void loadFromBucketTag(CompoundTag tag) {
        Bucketable.loadDefaultDataFromBucketTag(this, tag);
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(AlexItems.STRADPOLE_BUCKET);
    }

    @Override
    public SoundEvent getPickupSound() {
        return SoundEvents.BUCKET_FILL_LAVA;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !this.fromBucket() && !this.hasCustomName() && super.removeWhenFarAway(distSqr);
    }

    @Override
    protected void tickBody() {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("FromBucket", this.fromBucket());
        output.putInt("Spent", this.isLaunched() ? 0 : this.spent);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setFromBucket(input.getBooleanOr("FromBucket", false));
        this.spent = input.getIntOr("Spent", -1);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.COD_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.COD_DEATH;
    }
}
