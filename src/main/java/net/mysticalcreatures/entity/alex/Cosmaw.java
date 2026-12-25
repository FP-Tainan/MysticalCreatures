package net.mysticalcreatures.entity.alex;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O cosmaw: uma baleia do End que engole bacalhaus cósmicos. Quem lhe dá um pode ganhar a amizade dela, e o amigo que cai no vazio é
 * apanhado no ar e levado de volta ao último chão firme.
 */
public final class Cosmaw extends AlexCreature {
    /** Quantos ticks mastiga, a que distância morde e quanto uma queda precisa ter para ela vir buscar o dono. */
    private static final int CHEWS = 30;
    private static final double BITE = 3.3, FALL = 4.0;
    private static final float TAMES = 0.3F;
    private @Nullable BlockPos firm;
    private @Nullable UUID giver;
    private @Nullable ItemEntity fish;
    private int chewed, bite, search, carried;
    private float stuck;

    public Cosmaw(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Mate(this, 1.0));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, CosmicCod.class, 40, true, false, (other, level) -> !this.isStaying() && this.getMainHandItem().isEmpty()));
    }

    @Override
    protected double mateRange() {
        return 16.0;
    }

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    public boolean isFlyingVehicle() {
        return true;
    }

    /** Quem ela leva é carga, mesmo o dono. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return !this.isVehicle() && !this.isBaby();
    }

    /** Pendurado debaixo dela, nas garras. */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        move.accept(passenger, this.getX(), this.getY() + 0.3 - passenger.getBbHeight(), this.getZ());
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(AlexItems.COSMIC_COD)) {
            if (this.isTame() && this.canCourt() && this.getHealth() >= this.getMaxHealth()) {
                if (this.level() instanceof ServerLevel level) {
                    this.munch(player, stack, 0.0F);
                    this.fallInLove(level);
                }
                return InteractionResult.SUCCESS;
            }
            if (this.getMainHandItem().isEmpty()) {
                if (!this.level().isClientSide()) {
                    this.setItemSlot(EquipmentSlot.MAINHAND, stack.copyWithCount(1));
                    this.giver = player.getUUID();
                    stack.consume(1, player);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (this.isOwnedBy(player) && !this.isBaby() && hand == InteractionHand.MAIN_HAND) {
            if (!this.level().isClientSide()) this.nextOrder(player);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        this.chew(level);
        if (this.firm == null || this.tickCount % 100 == 0) {
            double floor = this.ground(this.position());
            if (floor > level.getMinY() + 1.0) this.firm = BlockPos.containing(this.getX(), floor, this.getZ());
        }
        if (this.isVehicle()) {
            this.carry();
            return;
        }
        this.carried = 0;
        if (this.isTame() && this.rescue()) return;
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.isStaying()) {
            this.setTarget(null);
            this.setDeltaMovement(this.getDeltaMovement().scale(0.7));
            return;
        }
        if (target != null) {
            this.hunt(level, target);
            return;
        }
        this.mark(ACTIVE, false);
        Vec3 there = this.isInLove() ? this.matePlace() : null;
        LivingEntity owner = this.getOwner();
        if (there != null) this.glide(there, 0.25, 0.08, 8.0F);
        else if (this.isEscorting() && owner != null && this.distanceToSqr(owner) > 49.0) this.escort(owner);
        else if (!this.fetch(level)) this.roam(0.2, 0.05, 6.0F, 2.0, 8.0);
    }

    private void escort(LivingEntity owner) {
        if (this.distanceToSqr(owner) > 1600.0 && !owner.isSpectator() && owner.onGround()) {
            this.setPos(owner.getX(), owner.getY() + 3.0, owner.getZ());
            return;
        }
        this.glide(owner.position().add(0.0, owner.getBbHeight() + 1.0, 0.0), 0.45, 0.1, 10.0F);
    }

    /** O peixe na boca: mastiga um segundo e meio, engole, e talvez goste de quem deu. */
    private void chew(ServerLevel level) {
        ItemStack held = this.getMainHandItem();
        if (held.isEmpty()) {
            this.chewed = 0;
            return;
        }
        if (++this.chewed <= CHEWS) return;
        this.chewed = 0;
        this.heal(4.0F);
        this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 0.8F);
        held.shrink(1);
        Player friend = this.giver == null ? null : level.getPlayerByUUID(this.giver);
        this.giver = null;
        if (friend == null || this.isTame()) return;
        if (this.random.nextFloat() >= TAMES) {
            this.cloud(level, ParticleTypes.SMOKE, 7);
            return;
        }
        this.tame(friend);
        this.command(ESCORT);
        this.hearts(level, 7);
    }

    /** O bacalhau largado por perto vai para a boca dela. */
    private boolean fetch(ServerLevel level) {
        if (!this.getMainHandItem().isEmpty()) return false;
        if (--this.search <= 0) {
            this.search = 20;
            this.fish = level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(12.0), item -> item.isAlive() && item.getItem().is(AlexItems.COSMIC_COD) && this.isOpen(item.position().add(0.0, 0.3, 0.0))).stream().findFirst().orElse(null);
        }
        if (this.fish == null || !this.fish.isAlive()) return false;
        this.glide(this.fish.position(), 0.3, 0.1, 12.0F);
        if (!this.getBoundingBox().inflate(1.2).intersects(this.fish.getBoundingBox())) return true;
        if (this.fish.getOwner() instanceof Player player) this.giver = player.getUUID();
        this.setItemSlot(EquipmentSlot.MAINHAND, this.fish.getItem().split(1));
        if (this.fish.getItem().isEmpty()) this.fish.discard();
        this.fish = null;
        return true;
    }

    private void hunt(ServerLevel level, LivingEntity target) {
        this.glide(target.position(), 0.42, 0.1, 14.0F);
        if (this.bite > 0) {
            // a boca abre e só então fecha em cima dele
            if (--this.bite == 6 && this.distanceTo(target) < BITE) this.wound(level, target, (float) this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
            if (this.bite < 6) this.mark(ACTIVE, false);
        } else if (this.distanceTo(target) < BITE) {
            this.bite = 10;
            this.mark(ACTIVE, true);
        }
    }

    // ---------------------------------------------------------------- o resgate

    /** O dono que despenca: ela mergulha até ele e, se já for tarde para voar, aparece embaixo dele. */
    private boolean rescue() {
        LivingEntity owner = this.getOwner();
        if (owner == null || this.isBaby() || this.isStaying() || owner.isPassenger() || owner.onGround() || owner.isFallFlying() || owner.isInWater() || owner.fallDistance <= FALL || owner.level() != this.level()) return false;
        if (owner instanceof Player player && (player.isSpectator() || player.getAbilities().flying)) return false;
        double floor = this.level().getMinY(), far = this.distanceTo(owner);
        if (far < 3.0 || owner.getY() < floor - 24.0) {
            this.setPos(owner.getX(), owner.getY() + owner.getBbHeight() - 0.3, owner.getZ());
            this.catchFalling(owner);
        } else if (far > 100.0 || owner.getY() < floor) {
            this.setPos(owner.getX(), owner.getY() - 1.0, owner.getZ());
        } else {
            Vec3 lead = owner.position().add(owner.getDeltaMovement().scale(4.0));
            this.glide(lead, 1.0 + Math.min(far * 0.1, 2.0), 0.4, 30.0F);
        }
        return true;
    }

    private void catchFalling(LivingEntity owner) {
        owner.resetFallDistance();
        this.setDeltaMovement(Vec3.ZERO);
        this.stuck = this.getYRot();
        owner.startRiding(this, true, true);
        this.voice("cosmaw_idle", 1.0F, 1.2F);
    }

    /** Leva quem apanhou até o último chão que viu e só larga em cima dele. */
    private void carry() {
        Entity cargo = this.getFirstPassenger();
        if (cargo == null) return;
        cargo.resetFallDistance();
        this.carried++;
        Vec3 now = this.position();
        double least = this.level().getMinY() + 1.0, below = this.ground(now);
        if (this.firm == null || this.carried > 1200) {
            this.glide(now.add(0.0, 4.0, 0.0), 0.5, 0.2, 0.0F);
        } else {
            Vec3 goal = Vec3.atBottomCenterOf(this.firm);
            double speed = now.y < least + 24.0 ? 1.2 : 0.55;
            if (this.horizontalCollision && goal.distanceToSqr(now) > 196.0) {
                // bateu numa ilha: sobe e contorna
                if (this.random.nextInt(50) == 0) this.stuck += 90.0F;
                this.glide(now.add(Vec3.directionFromRotation(0.0F, this.stuck).scale(2.0)).add(0.0, 2.0, 0.0), speed, 0.2, 10.0F);
            } else if (goal.y > now.y - 2.3) {
                this.glide(new Vec3(now.x, goal.y + 4.0, now.z), speed, 0.2, 0.0F);
            } else {
                this.glide(goal.add(0.0, 2.6, 0.0), speed, 0.2, 10.0F);
            }
            if (goal.subtract(now).horizontalDistance() > 5.0) return;
        }
        double gap = now.y - cargo.getBbHeight() - below;
        if (below > least && gap < 1.5) {
            this.ejectPassengers();
            cargo.resetFallDistance();
        } else if (below > least) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.05, 0.0));
        }
    }

    /** Quem vai pendurado se solta onde está, e não em cima dela. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return new Vec3(this.getX(), Math.max(passenger.getY(), Math.min(this.ground(this.position()), this.getY())), this.getZ());
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.CLUTCH, this.isVehicle(), 1.0F, 5.0F);
        this.leans.toward(Lean.SNAP, this.marked(ACTIVE), this.marked(ACTIVE) ? 2.0F : 1.0F, 5.0F);
        this.leans.toward(Lean.SUCK, !this.getMainHandItem().isEmpty(), 1.0F, 5.0F);
        this.dip(150.0F, 60.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.ridden = this.isVehicle();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Firm", BlockPos.CODEC, this.firm);
        output.storeNullable("Giver", UUIDUtil.CODEC, this.giver);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.firm = input.read("Firm", BlockPos.CODEC).orElse(null);
        this.giver = input.read("Giver", UUIDUtil.CODEC).orElse(null);
    }
}
