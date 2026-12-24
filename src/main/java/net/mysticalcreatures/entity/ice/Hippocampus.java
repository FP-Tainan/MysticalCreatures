package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.StandardLookControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.IceTags;
import org.jspecify.annotations.Nullable;

/**
 * O hipocampo: o cavalo do mar. Come alga da mão e, por sorte, fica de quem a deu; de sela, nada depressa e deixa o dono respirar
 * debaixo d'água.
 */
public class Hippocampus extends IceMount {
    private final Sway tailSway = new Sway();

    public Hippocampus(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Paddle();
        this.lookControl = new StandardLookControl(this);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new TemptGoal(this, 1.0, stack -> stack.is(IceTags.TEMPT_HIPPOCAMPUS), false));
        this.goalSelector.addGoal(0, new PetGoals.Sit(this));
        this.goalSelector.addGoal(1, new Roam());
        this.goalSelector.addGoal(2, new Return());
        this.goalSelector.addGoal(3, new RandomStrollGoal(this, 1.0, 60) {
            @Override
            public boolean canUse() {
                return !Hippocampus.this.isInWater() && Hippocampus.this.canMove() && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new Mate(this, 1.0));
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return level.getFluidState(pos.below()).is(FluidTags.WATER) ? 10.0F : 0.0F;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** Filho de peixe: só falta ar a quem está nas costas, e a esse ele dá. */
    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Senta também na água; o objetivo comum só vale no seco. */
    @Override
    public boolean isInSittingPose() {
        return super.isInSittingPose() || this.petMode() == SIT && this.getControllingPassenger() == null;
    }

    @Override
    public int armorTier(ItemStack stack) {
        return stack.is(Items.IRON_HORSE_ARMOR) ? 1 : stack.is(Items.GOLDEN_HORSE_ARMOR) ? 2 : stack.is(Items.DIAMOND_HORSE_ARMOR) ? 3 : 0;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean owner = this.isOwnedBy(player), sneaks = player.isShiftKeyDown();
        boolean breeds = stack.is(IceTags.BREED_HIPPOCAMPUS) && this.age() == 0 && !this.isInLove(), feeds = stack.is(IceTags.HEAL_HIPPOCAMPUS);
        boolean sits = owner && stack.is(Items.STICK), opens = owner && stack.isEmpty() && sneaks, mounts = owner && !sneaks && this.isSaddled() && !this.isBaby() && !player.isPassenger();
        if (!breeds && !feeds && !sits && !opens && !mounts) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (breeds) {
            if (this.petMode() == SIT) this.command(WANDER);
            this.munch(player, stack, 0.0F);
            this.fallInLove(level);
        } else if (feeds) {
            this.munch(player, stack, 5.0F);
            if (!this.isTame() && this.random.nextInt(3) == 0) {
                this.tame(player);
                this.hearts(level, 6);
            }
        } else if (sits) {
            this.command(this.petMode() == SIT ? WANDER : SIT);
        } else if (opens) {
            this.openPack(player);
        } else {
            this.command(WANDER);
            player.setYRot(this.getYRot());
            player.startRiding(this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        if (!(this.getType().create(level, EntitySpawnReason.BREEDING) instanceof Hippocampus baby)) return;
        baby.setVariant((this.random.nextBoolean() ? this : partner).getVariant());
        baby.setAge(-CHILDHOOD);
        baby.snapTo(this.getX(), this.getY(), this.getZ(), 0.0F, 0.0F);
        baby.setPersistenceRequired();
        level.addFreshEntity(baby);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.LAND, !this.isInWater(), 1.0F, 20.0F);
        this.leans.toward(Lean.SIT, this.isInSittingPose(), 0.5F, 20.0F);
        if (this.level().isClientSide()) this.tailSway.turn(this.yBodyRotO, this.yBodyRot, 40.0F, 10, 1.0F, 1.0F, false);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.random.nextInt(900) == 0) this.heal(1.0F);
        if (!this.canMove()) this.navigation.stop();
        Player rider = this.rider();
        if (rider != null && this.tickCount % 20 == 0) rider.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 30, 0, true, false));
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.isInWater()) {
            super.travel(input);
            return;
        }
        this.moveRelative(0.1F, input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        move.accept(passenger, this.getX(), this.getY() + 0.6 - this.lean(Lean.LAND) * 0.02, this.getZ());
        if (passenger == this.getControllingPassenger()) this.yBodyRot = passenger.getYRot();
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        this.setRot(rider.getYRot(), rider.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        if (!this.isLocalInstanceAuthoritative()) return;
        if (this.isInWater()) {
            double rise = (this.rising() ? 0.04 : 0.0) - (this.pressed(KEY_DOWN) ? 0.025 : 0.0);
            if (rise != 0.0) this.setDeltaMovement(this.getDeltaMovement().add(0.0, rise, 0.0));
        } else if (this.rising() && this.onGround()) {
            this.jumpFromGround();
        }
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        return new Vec3(rider.xxa * 0.5, 0.0, rider.zza <= 0.0F ? rider.zza * 0.25 : rider.zza);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.6F * (this.isInWater() ? 1.0F : 0.2F);
    }

    // ---------------------------------------------------------------- sons e desenho

    private void speak() {
        if (this.idle()) this.animate(MowzAnim.HIPPOCAMPUS_SPEAK);
    }

    @Override
    public void playAmbientSound() {
        this.speak();
        super.playAmbientSound();
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        this.speak();
        super.playHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("hippocampus_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("hippocampus_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("hippocampus_die");
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.blink = this.tickCount % 50 > 43;
        look.tail = this.tailSway.radians(partialTick);
        look.rainbow = this.hasCustomName() && this.getCustomName().getString().toLowerCase(Locale.ROOT).contains("rainbow") ? 1 : 0;
    }

    // ---------------------------------------------------------------- objetivos

    /** Na água, vai de um ponto a outro dela. */
    private final class Roam extends Goal {
        Roam() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Hippocampus self = Hippocampus.this;
            if (!self.isInWater() || !self.canMove() || self.isVehicle() || !self.navigation.isDone() || self.random.nextFloat() >= 0.15F) return false;
            for (int i = 0; i < 10; i++) {
                BlockPos pos = self.blockPosition().offset(self.random.nextInt(20) - 10, self.random.nextInt(6) - 3, self.random.nextInt(20) - 10);
                if (self.level().getFluidState(pos).is(FluidTags.WATER)) return self.navigation.moveTo(pos.getX(), pos.getY(), pos.getZ(), 1.0);
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !Hippocampus.this.navigation.isDone() && Hippocampus.this.canMove();
        }
    }

    /** No seco, o selvagem procura a água mais perto. */
    private final class Return extends Goal {
        private @Nullable BlockPos shore;

        Return() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Hippocampus self = Hippocampus.this;
            if (self.isTame() || self.isVehicle() || self.isInWater() || !self.canMove() || self.random.nextInt(reducedTickDelay(20)) != 0) return false;
            this.shore = null;
            for (BlockPos pos : BlockPos.withinManhattan(self.blockPosition(), 16)) {
                if (Math.abs(pos.getY() - self.getBlockY()) > 5 || !self.level().getFluidState(pos).is(FluidTags.WATER)) continue;
                this.shore = pos.immutable();
                break;
            }
            return this.shore != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !Hippocampus.this.navigation.isDone() && !Hippocampus.this.isInWater();
        }

        @Override
        public void start() {
            if (this.shore != null) Hippocampus.this.navigation.moveTo(this.shore.getX() + 0.5, this.shore.getY(), this.shore.getZ() + 0.5, 1.0);
        }
    }

    /** As braçadas: na água flutua um pouco e desliza; em terra se arrasta. */
    private final class Paddle extends MoveControl<Hippocampus> {
        Paddle() {
            super(Hippocampus.this);
        }

        @Override
        public void tick() {
            Hippocampus self = Hippocampus.this;
            boolean wet = self.isInWater();
            if (wet) self.setDeltaMovement(self.getDeltaMovement().add(0.0, 0.005, 0.0));
            if (this.operation != MoveControl.Operation.MOVE_TO || self.navigation.isDone()) {
                self.setSpeed(0.0F);
                self.setZza(0.0F);
                return;
            }
            double x = this.wantedX - self.getX(), y = this.wantedY - self.getY(), z = this.wantedZ - self.getZ(), far = Math.sqrt(x * x + y * y + z * z);
            if (far < 1.0E-5) {
                self.setSpeed(0.0F);
                return;
            }
            self.setYRot(this.rotlerp(self.getYRot(), (float) Math.toDegrees(Mth.atan2(z, x)) - 90.0F, 90.0F));
            self.yBodyRot = self.getYRot();
            float fastest = (float) (this.speedModifier * self.getAttributeValue(Attributes.MOVEMENT_SPEED)) * 0.6F * (wet ? 1.0F : 0.4F);
            self.setSpeed(Mth.lerp(0.125F, self.getSpeed(), fastest));
            if (wet) self.setDeltaMovement(self.getDeltaMovement().add(0.0, self.getSpeed() * y / far * 0.1, 0.0));
        }
    }
}
