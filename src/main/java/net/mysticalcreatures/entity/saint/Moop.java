package net.mysticalcreatures.entity.saint;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.item.SaintItems;

/** O moop, peixinho de cardume dos rios e mares: cabe no balde, e fora d'água se debate até faltar ar. */
public final class Moop extends IceCreature implements Bucketable {
    private static final int FROM_BUCKET = OWN;
    private final Roles roles = new Roles();

    public Moop(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new PanicGoal(this, 1.6));
        this.goalSelector.addGoal(1, new School());
        this.goalSelector.addGoal(2, new RandomSwimmingGoal(this, 1.0, 30));
    }

    @Override
    public boolean turnsToStone() {
        return false;
    }

    // ---------------------------------------------------------------- balde

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        return Bucketable.bucketMobPickup(player, hand, this).orElseGet(() -> super.mobInteract(player, hand));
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
        return new ItemStack(SaintItems.BUCKET_OF_MOOP);
    }

    @Override
    public SoundEvent getPickupSound() {
        return SoundEvents.BUCKET_FILL_FISH;
    }

    /** O que saiu de um balde não some. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !this.fromBucket() && !this.hasCustomName() && super.removeWhenFarAway(distSqr);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("FromBucket", this.fromBucket());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setFromBucket(input.getBooleanOr("FromBucket", false));
    }

    // ---------------------------------------------------------------- na água e fora dela

    @Override
    public void baseTick() {
        int air = this.getAirSupply();
        super.baseTick();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) return;
        if (this.isInWater()) {
            this.setAirSupply(this.getMaxAirSupply());
            return;
        }
        this.setAirSupply(air - 1);
        if (air - 1 > -20) return;
        this.setAirSupply(0);
        this.hurtServer(level, this.damageSources().dryOut(), 2.0F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.isInWater() || !this.onGround() || !this.verticalCollision) return;
        this.setDeltaMovement(this.getDeltaMovement().add((this.random.nextFloat() * 2.0F - 1.0F) * 0.05F, 0.4, (this.random.nextFloat() * 2.0F - 1.0F) * 0.05F));
        this.setOnGround(false);
        this.needsSync = true;
        this.playSound(SoundEvents.COD_FLOP, 1.0F, 1.1F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.COD_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.COD_DEATH;
    }

    @Override
    protected SoundEvent getSwimSound() {
        return SoundEvents.FISH_SWIM;
    }

    @Override
    protected void tickBody() {
        if (!this.level().isClientSide()) return;
        double gone = Math.sqrt(Math.pow(this.getX() - this.xo, 2.0) + Math.pow(this.getZ() - this.zo, 2.0));
        this.roles.play(!this.isInWater() ? "on_land" : gone > 0.1 ? "run" : gone > 0.02 ? "swim" : "idle", 4);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        this.roles.look(look.saint, partialTick);
    }

    /** O cardume: cada um segue o vizinho mais velho até oito blocos, e esse nada para onde quer. */
    private final class School extends Goal {
        private @Nullable Moop leader;
        private int wait;

        School() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!Moop.this.isInWater() || --this.wait > 0) return false;
            this.wait = 20 + Moop.this.random.nextInt(20);
            Moop eldest = Moop.this;
            for (Moop other : Moop.this.level().getEntitiesOfClass(Moop.class, Moop.this.getBoundingBox().inflate(8.0), Moop::isInWater)) if (other.getId() < eldest.getId()) eldest = other;
            this.leader = eldest;
            return eldest != Moop.this && Moop.this.distanceToSqr(eldest) > 6.0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.leader != null && this.leader.isAlive() && this.leader.isInWater() && Moop.this.isInWater() && Moop.this.distanceToSqr(this.leader) > 4.0 && Moop.this.distanceToSqr(this.leader) < 196.0;
        }

        @Override
        public void tick() {
            if (Moop.this.tickCount % 10 == 0 || Moop.this.navigation.isDone()) Moop.this.navigation.moveTo(this.leader, 1.3);
        }

        @Override
        public void stop() {
            this.leader = null;
            Moop.this.navigation.stop();
        }
    }
}
