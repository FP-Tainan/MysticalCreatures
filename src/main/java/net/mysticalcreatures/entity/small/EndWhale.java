package net.mysticalcreatures.entity.small;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import org.jspecify.annotations.Nullable;

/**
 * A baleia do End: nada no vazio entre as ilhas e canta de longe em longe. Com fruta do coro se faz amiga; com a sela, leva o dono para
 * onde ele olha, tombando nas curvas com ele em cima.
 */
public final class EndWhale extends SmallCreature {
    /** Quanto a sela fica acima dos pés, e até onde o dono consegue chamar a baleia selada. */
    private static final double SEAT = 1.3, LEASH = 100.0, SMELLS = 48.0;
    private static final float THRUST = 0.082F;

    public EndWhale(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {}

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    protected double drag() {
        return 0.95;
    }

    @Override
    public boolean isFlyingVehicle() {
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    // ---------------------------------------------------------------- na mão

    public void saddle(boolean on) {
        this.mark(SADDLED, on);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isTame()) {
            if (!stack.is(Items.CHORUS_FRUIT)) return super.mobInteract(player, hand);
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 5.0F);
                if (this.random.nextInt(10) == 0) {
                    this.tame(player);
                    this.hearts(level, 7);
                } else {
                    this.cloud(level, ParticleTypes.SMOKE, 7);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.CHORUS_FRUIT) && this.getHealth() < this.getMaxHealth()) {
            if (!this.level().isClientSide()) this.munch(player, stack, 8.0F);
            return InteractionResult.SUCCESS;
        }
        if (!this.isOwnedBy(player)) return super.mobInteract(player, hand);
        if (this.isSaddled()) {
            if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            if (player.isSecondaryUseActive()) {
                this.saddle(false);
                this.ejectPassengers();
                this.spawnAtLocation(level, new ItemStack(Items.SADDLE));
                this.playSound(SoundEvents.PIG_SADDLE.value(), 0.8F, 1.0F);
            } else if (!this.isVehicle()) {
                player.setYRot(this.getYRot());
                player.setXRot(this.getXRot());
                player.startRiding(this);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.SADDLE)) {
            if (!this.level().isClientSide()) {
                this.saddle(true);
                this.playSound(SoundEvents.PIG_SADDLE.value(), 1.0F, 1.0F);
                stack.consume(1, player);
            }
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

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.isSaddled() && this.getFirstPassenger() instanceof Player player && this.isOwnedBy(player) ? player : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return !this.isVehicle();
    }

    /** Quanto ela tomba e embica com o cavaleiro, em graus. */
    private float bank(Entity rider, float partialTick) {
        return Mth.wrapDegrees(this.getViewYRot(partialTick) - rider.getViewYRot(partialTick)) * 0.5F;
    }

    /** A sela acompanha o tombo do corpo. */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        float roll = -this.bank(passenger, 1.0F) * Mth.DEG_TO_RAD, pitch = this.getXRot() * Mth.DEG_TO_RAD, yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double side = SEAT * Mth.cos(pitch) * Mth.sin(roll), front = SEAT * Mth.sin(pitch), up = SEAT * Mth.cos(pitch) * Mth.cos(roll);
        move.accept(passenger, this.getX() - Mth.cos(yaw) * side - Mth.sin(yaw) * front, this.getY() + up - passenger.getVehicleAttachmentPoint(this).y, this.getZ() - Mth.sin(yaw) * side + Mth.cos(yaw) * front);
        this.clampRider(passenger);
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        this.clampRider(passenger);
    }

    private void clampRider(Entity rider) {
        rider.setYBodyRot(this.getYRot());
        float off = Mth.wrapDegrees(rider.getYRot() - this.getYRot()), kept = Math.clamp(off, -90.0F, 90.0F);
        rider.yRotO += kept - off;
        rider.setYRot(rider.getYRot() + kept - off);
        rider.setYHeadRot(rider.getYRot());
    }

    /** Vira devagar para onde o cavaleiro olha. */
    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        this.setRot(Mth.rotLerp(0.05F, this.getYRot(), rider.getYRot()), rider.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        float ahead = rider.zza <= 0.0F ? rider.zza * 0.25F : rider.zza;
        double rise = Math.abs(rider.getXRot()) > 7.0F ? rider.getXRot() * -ahead / 50.0 : 0.0;
        return new Vec3(0.0, rise, ahead);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return THRUST;
    }

    @Override
    public void travel(Vec3 input) {
        if (this.getControllingPassenger() == null) {
            super.travel(input);
            return;
        }
        this.moveRelative(this.isInWater() ? THRUST * 0.3F : THRUST, input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.91));
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.getControllingPassenger() != null) return;
        if (this.isVehicle()) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
            return;
        }
        LivingEntity owner = this.getOwner();
        Player bait = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), SMELLS, other -> other instanceof Player player && !player.isSpectator() && player.isHolding(Items.CHORUS_FRUIT));
        if (bait != null) this.approach(bait);
        else if (this.isSaddled() && owner != null && owner.level() == level && this.distanceTo(owner) > LEASH) this.approach(owner);
        else this.roam(0.22, 0.03, 3.0F, 6.0, 26.0);
    }

    private void approach(LivingEntity other) {
        Vec3 to = other.position().add(0.0, 1.0, 0.0);
        if (this.position().distanceTo(to) > 4.5) this.glide(to, 0.3, 0.05, 5.0F);
        else this.steer(to.x - this.getX(), to.z - this.getZ(), 5.0F);
    }

    // ---------------------------------------------------------------- desenho e voz

    @Override
    protected String pose() {
        return "fly";
    }

    @Override
    protected void tickBody() {
        super.tickBody();
        this.dip(120.0F, 35.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        Entity rider = this.getControllingPassenger();
        look.pitch = rider == null ? look.alex.dip : this.getViewXRot(partialTick);
        look.roll = rider == null ? 0.0F : this.bank(rider, partialTick);
    }

    @Override
    public int getAmbientSoundInterval() {
        return 800;
    }

    @Override
    protected float getSoundVolume() {
        return 5.0F;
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
}
