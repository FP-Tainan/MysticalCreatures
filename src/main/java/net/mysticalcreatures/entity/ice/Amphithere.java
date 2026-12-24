package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.IceItems;
import net.mysticalcreatures.item.IceTags;
import org.jspecify.annotations.Nullable;

/**
 * O anfíptero: a serpente emplumada das selvas. Foge de gente e voa em círculos; uma flechada no voo o derruba, e quem monta nele
 * e aguenta as bicadas por vinte segundos fica com ele.
 */
public class Amphithere extends IceMount {
    /** Quanto tempo montado o amansa, e quanto fica no chão depois de derrubado (o selvagem e o domado). */
    public static final int TAMING = 400, GROUNDED_WILD = 12000, GROUNDED_TAME = 50;
    private int ticksFlying, cooldown, ridden, flap, circling;
    private boolean overAir;
    /** O meio da volta que ele dá no céu; sem ele, voa a esmo. */
    private @Nullable Vec3 orbit;
    private float orbitAngle;
    private final Sway tailSway = new Sway(), rollSway = new Sway();

    public Amphithere(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.getAttribute(Attributes.FLYING_SPEED).setBaseValue(1.75);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return pos.getY() >= level.getSeaLevel() && level.getFluidState(pos).isEmpty() && level.getBlockState(pos).isAir() && (below.is(BlockTags.LEAVES) || below.is(Blocks.GRASS_BLOCK));
    }

    @Override
    protected int packSize() {
        return 0;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new PetGoals.Sit(this));
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Fight());
        this.goalSelector.addGoal(2, new PetGoals.Follow(this, 1.0, 10.0F, 2.0F));
        this.goalSelector.addGoal(3, new Mate(this, 1.0));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 32.0F, 0.8, 1.8) {
            @Override
            public boolean canUse() {
                return !Amphithere.this.isTame() && !Amphithere.this.isVehicle() && Amphithere.this.onGround() && !Amphithere.this.isInLove() && super.canUse();
            }
        });
        this.goalSelector.addGoal(3, new Fly());
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return Amphithere.this.onGround() && Amphithere.this.canMove() && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, LivingEntity.class, 6.0F));
        this.goalSelector.addGoal(4, new Fetch(this, stack -> stack.is(IceTags.HEAL_AMPHITHERE), 4.0, food -> {
            this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
            this.heal(5.0F);
        }));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
            // o selvagem não se vinga de gente: foge
            @Override
            public boolean canUse() {
                return !Amphithere.this.isBaby() && (Amphithere.this.isTame() || !(Amphithere.this.getLastHurtByMob() instanceof Player)) && super.canUse();
            }
        });
    }

    // ---------------------------------------------------------------- ordens

    /** No ar ele acompanha o dono dando voltas em cima dele. */
    @Override
    public boolean unableToMoveToOwner() {
        return this.isFlying() || !this.canMove() || super.unableToMoveToOwner();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean owner = this.isOwnedBy(player), sneaks = player.isShiftKeyDown();
        boolean breeds = stack.is(IceTags.BREED_AMPHITHERE) && this.age() == 0 && !this.isInLove(), heals = stack.is(IceTags.HEAL_AMPHITHERE) && this.getHealth() < this.getMaxHealth();
        boolean home = owner && sneaks && stack.is(IceItems.DRAGON_STAFF), orders = owner && sneaks && stack.isEmpty();
        boolean mounts = stack.isEmpty() && !sneaks && !this.isBaby() && (owner || !this.isTame()) && !this.isVehicle() && !player.isPassenger();
        if (!breeds && !heals && !home && !orders && !mounts) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (breeds) {
            if (this.petMode() == SIT) this.command(WANDER);
            this.munch(player, stack, 0.0F);
            this.fallInLove(level);
        } else if (heals) {
            this.munch(player, stack, 5.0F);
        } else if (home) {
            this.markHome(player);
        } else if (orders) {
            this.command((this.petMode() + 1) % 3);
            this.tell(player, "amphithere.command." + this.petMode());
            this.playSound(SoundEvents.ZOMBIE_INFECT, 1.0F, 1.0F);
        } else {
            player.startRiding(this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        if (!(this.getType().create(level, EntitySpawnReason.BREEDING) instanceof Amphithere baby)) return;
        baby.setVariant(this.getVariant());
        baby.setAge(-CHILDHOOD);
        baby.snapTo(this.getX(), this.getY(), this.getZ(), 0.0F, 0.0F);
        baby.setPersistenceRequired();
        level.addFreshEntity(baby);
    }

    @Override
    public void heedFlute(Player player) {
        if (!this.onGround() && this.isTame()) this.mark(FALLEN, true);
    }

    public final boolean isFallen() {
        return this.marked(FALLEN);
    }

    // ---------------------------------------------------------------- voo

    private boolean isOverLeaves() {
        return this.level().getBlockState(this.blockPosition().below()).getBlock() instanceof LeavesBlock;
    }

    @Override
    protected void tickBody() {
        this.overAir = this.level().isEmptyBlock(this.blockPosition().below());
        double rise = this.getY() - this.yo;
        boolean flying = this.overAir;
        this.leans.toward(Lean.SIT, this.isInSittingPose() && !this.isFlying(), 0.5F, 20.0F);
        this.leans.toward(Lean.GROUND, !flying && this.anim() != MowzAnim.AMPHITHERE_WING_BLAST, 2.0F, 20.0F);
        this.leans.toward(Lean.DIVE, flying && rise <= -0.1 || this.isFallen(), 1.0F, 20.0F);
        this.leans.toward(Lean.FLAP, this.flap > 0, 1.0F, 10.0F);
        if (this.flap > 0) this.flap--;
        else if (this.overAir && (rise > 0.15 || rise > 0.0 && this.tickCount % 200 == 0)) this.flapWings();
        if (!this.level().isClientSide()) return;
        if (!this.onGround()) {
            boolean sharp = this.isVehicle() ? this.rollSway.turn(this.yHeadRot, this.yHeadRotO, 40.0F, 1, 2.0F, 0.5F, true) : this.rollSway.turn(this.yBodyRotO, this.yBodyRot, 70.0F, 1, 2.0F, 0.5F, true);
            if (sharp) this.flapWings();
        }
        this.tailSway.turn(this.yBodyRotO, this.yBodyRot, 70.0F, 20, 5.0F, 1.0F, false);
    }

    private void flapWings() {
        this.flap = 20;
    }

    private void land() {
        this.setFlying(false);
        this.ticksFlying = 0;
        this.orbit = null;
    }

    private void takeOff() {
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.5, 0.0));
        this.setFlying(true);
        this.navigation.stop();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        Player rider = this.rider();
        if (target != null && (this.isBaby() || this.isOrderedToSit() || this.isOwnedBy(target))) this.setTarget(null);
        if (this.isOrderedToSit()) this.navigation.stop();
        this.ticksFlying = this.overAir ? this.ticksFlying + 1 : 0;
        if (this.cooldown > 0) this.cooldown--;
        this.tickTaming();
        this.moveControl = this.isFlying() == this.moveControl instanceof Glide ? this.moveControl : this.isFlying() ? new Glide() : new MoveControl<>(this);

        if (this.isFlying() && this.onGround() && this.ticksFlying == 0) this.land();
        if (this.isInLove() && rider == null) this.land();
        if (!this.isFlying() && !this.isBaby() && (this.onGround() && this.cooldown == 0 && !this.isVehicle() && this.canMove() && this.random.nextInt(200) == 0 || this.getY() < level.getMinY() - 1.0)) this.takeOff();
        if (this.isFallen()) {
            this.orbit = null;
            if (this.onGround()) {
                this.land();
                this.cooldown = this.isTame() ? GROUNDED_TAME : GROUNDED_WILD;
                this.mark(FALLEN, false);
            } else if (rider == null) {
                // cai de bico até o chão
                this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.2, 0.0));
                this.setXRot(Math.min(this.getXRot() + 5.0F, 75.0F));
            }
        }
        if (rider == null) return;
        if (this.rising() && !this.isFlying()) this.setFlying(true);
        else if (this.isFlying() && !this.overAir && !this.rising() && (this.onGround() || this.ticksFlying > 25)) this.land();
        if (!this.pressed(KEY_STRIKE)) return;
        if (this.anim() != MowzAnim.AMPHITHERE_BITE) this.animate(MowzAnim.AMPHITHERE_BITE);
        LivingEntity sought = this.sought(rider, 2.5);
        if (sought != null) this.bite(level, sought, 1.0F);
    }

    /** Quem monta no selvagem leva bicadas; se aguentar, ele se rende. */
    private void tickTaming() {
        if (this.isTame() || !(this.getFirstPassenger() instanceof Player player)) {
            this.ridden = 0;
            return;
        }
        if (this.idle() && this.random.nextInt(15) == 0) this.animate(MowzAnim.AMPHITHERE_BITE_RIDER);
        if (++this.ridden <= TAMING) return;
        this.tame(player);
        if (this.level() instanceof ServerLevel level) this.hearts(level, 7);
    }

    /** Um lugar aberto a até tantos blocos, pouco acima do chão. */
    private Vec3 somewhere(int spread) {
        BlockPos pos = new BlockPos(this.getBlockX() + this.random.nextInt(spread * 2) - spread, this.getBlockY(), this.getBlockZ() + this.random.nextInt(spread * 2) - spread);
        int clearance = 6 + this.random.nextInt(6);
        for (int down = 0; down < clearance; down++) {
            if (!this.level().isEmptyBlock(pos.below(down))) return Vec3.atCenterOf(pos.above(down));
        }
        return Vec3.atCenterOf(pos);
    }

    /** O próximo ponto da volta: em torno do dono, do lar ou de um ponto qualquer do céu. */
    private Vec3 nextOnOrbit(Vec3 middle) {
        double radius = 10.0;
        if (this.petMode() == ESCORT && this.getOwner() != null) {
            middle = this.getOwner().position().add(0.0, 7.0, 0.0);
            radius = 5.0;
        } else if (this.home() != null) {
            middle = this.home().add(0.0, 30.0, 0.0);
            radius = 30.0;
        }
        this.orbitAngle += 300.0F / (float) radius;
        double angle = Math.toRadians(this.orbitAngle);
        return middle.add(-Math.sin(angle) * radius, 0.0, Math.cos(angle) * radius);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // a flechada no ar derruba o selvagem
        if (!this.isTame() && this.isFlying() && !this.onGround() && source.is(DamageTypeTags.IS_PROJECTILE)) this.mark(FALLEN, true);
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void travel(Vec3 input) {
        float power = this.isInWater() || this.isInLava() ? 0.02F : this.isFlying() ? 0.1F : 0.0F;
        if (power == 0.0F) {
            super.travel(input);
            return;
        }
        this.moveRelative(power, input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(this.isInWater() ? 0.8 : this.isInLava() ? 0.5 : 0.9));
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, net.minecraft.world.level.LevelReader level) {
        return this.isFlying() ? level.isEmptyBlock(pos) ? 10.0F : 0.0F : super.getWalkTargetValue(pos, level);
    }

    // ---------------------------------------------------------------- golpes

    private boolean striking() {
        return this.anim() == MowzAnim.AMPHITHERE_BITE || this.anim() == MowzAnim.AMPHITHERE_TAIL_WHIP || this.anim() == MowzAnim.AMPHITHERE_WING_BLAST;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.striking() || this.getControllingPassenger() != null) return false;
        if (this.random.nextBoolean()) this.animate(MowzAnim.AMPHITHERE_BITE);
        else this.animate(!this.random.nextBoolean() && !this.isFlying() ? MowzAnim.AMPHITHERE_TAIL_WHIP : MowzAnim.AMPHITHERE_WING_BLAST);
        return true;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (tick == 1 && (anim == MowzAnim.AMPHITHERE_BITE || anim == MowzAnim.AMPHITHERE_BITE_RIDER)) this.cry("amphithere_bite", 1.0F, 1.0F);
        if (tick == 5 && anim == MowzAnim.AMPHITHERE_WING_BLAST) this.cry("amphithere_gust", 1.0F, 1.0F);
        if (tick == 6 && anim == MowzAnim.AMPHITHERE_BITE_RIDER && !this.isTame() && this.getFirstPassenger() instanceof LivingEntity rider) rider.hurtServer(level, this.damageSources().mobAttack(this), 1.0F);
        if (target == null) return;
        double far = this.distanceToSqr(target);
        if (tick == 7 && far < 10.0 && anim == MowzAnim.AMPHITHERE_BITE) {
            this.bite(level, target, 1.0F);
        } else if (tick == 7 && far < 10.0 && anim == MowzAnim.AMPHITHERE_TAIL_WHIP) {
            this.bite(level, target, 1.0F);
            this.recoil(target);
        } else if (tick > 5 && tick < 22 && far < 25.0 && anim == MowzAnim.AMPHITHERE_WING_BLAST) {
            this.bite(level, target, 0.5F);
            this.recoil(target);
        }
    }

    /** O golpe da cauda e o das asas o jogam para trás. */
    private void recoil(LivingEntity target) {
        Vec3 way = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
        if (way.lengthSqr() < 1.0E-4) return;
        way = way.normalize().scale(0.5);
        Vec3 now = this.getDeltaMovement();
        this.setDeltaMovement(now.x / 2.0 - way.x, this.onGround() ? Math.min(0.4, now.y / 2.0 + 0.5) : now.y, now.z / 2.0 - way.z);
        this.needsSync = true;
    }

    // ---------------------------------------------------------------- montado

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        double dip = this.getXRot() > 0.0F && this.isFlying() ? this.getXRot() / 45.0 * 0.45 : 0.0, ground = this.lean(Lean.GROUND) * 0.1;
        double radius = (this.isTame() ? 0.5 : 0.3) - ground * 0.5 + dip, angle = Math.toRadians(this.yBodyRot);
        move.accept(passenger, this.getX() - Math.sin(angle) * radius, this.getY() + 0.7 - ground * 0.14 + dip, this.getZ() + Math.cos(angle) * radius);
        if (passenger == this.getControllingPassenger()) this.yBodyRot = this.yHeadRot = passenger.getYRot();
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        this.setRot(rider.getYRot(), rider.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        if (!this.isLocalInstanceAuthoritative() || !this.isFlying()) return;
        double rise = this.rising() ? 0.2 : this.pressed(KEY_DOWN) ? -0.2 : 0.0;
        // com o olhar para baixo ele mergulha; para cima, sobe
        if (!this.onGround()) rise += rider.getXRot() > 25.0F ? -0.1 : rider.getXRot() < -25.0F ? 0.1 : 0.0;
        Vec3 way = this.getDeltaMovement();
        this.setDeltaMovement(way.x, Math.clamp(way.y + rise, -FASTEST, FASTEST), way.z);
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        return new Vec3(rider.xxa * 0.5, 0.0, rider.zza <= 0.0F ? rider.zza * 0.25 : rider.zza);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return this.isFlying() ? (float) this.getAttributeValue(Attributes.FLYING_SPEED) * 2.0F : (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.5F;
    }

    // ---------------------------------------------------------------- sons e desenho

    private void speak() {
        if (this.idle()) this.animate(MowzAnim.AMPHITHERE_SPEAK);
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
        return iceSound("amphithere_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("amphithere_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("amphithere_die");
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.blink = this.tickCount % 50 > 40;
        look.tail = this.tailSway.radians(partialTick);
        look.roll = this.onGround() ? 0.0F : this.rollSway.radians(partialTick);
        look.pitch = this.getXRot(partialTick);
    }

    // ---------------------------------------------------------------- objetivos

    /** Voa sozinho: a esmo, até se decidir por dar voltas; e de novo a esmo, quando cansa delas. */
    private final class Fly extends Goal {
        private @Nullable Vec3 next;
        private int left;

        Fly() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return Amphithere.this.isFlying() && Amphithere.this.canMove() && !Amphithere.this.isFallen() && Amphithere.this.getTarget() == null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.next = null;
        }

        @Override
        public void tick() {
            Amphithere self = Amphithere.this;
            boolean bound = self.home() != null || self.petMode() == ESCORT;
            if (self.orbit != null) self.circling++;
            double far = this.next == null ? 0.0 : self.position().distanceTo(this.next);
            if (this.next == null || far < (self.orbit != null || bound ? 3.5 : 2.0) || --this.left <= 0 || self.horizontalCollision) {
                if (self.orbit == null && (bound || self.random.nextInt(3) == 0)) {
                    self.orbit = self.position();
                    self.circling = 0;
                    self.orbitAngle = self.random.nextFloat() * 360.0F;
                } else if (self.orbit != null && !bound && (self.circling > 150 && self.random.nextInt(5) == 0 || self.horizontalCollision)) {
                    self.orbit = null;
                }
                this.next = self.orbit != null ? self.nextOnOrbit(self.orbit) : self.somewhere(15);
                this.left = 60;
            }
            self.getMoveControl().setWantedPosition(this.next.x, this.next.y, this.next.z, 0.1);
            self.getLookControl().setLookAt(this.next.x, this.next.y, this.next.z, 180.0F, 20.0F);
        }
    }

    /** Vai atrás do alvo pelo ar ou pelo chão e bate quando chega. */
    private final class Fight extends Goal {
        private int repath;

        Fight() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return huntable(Amphithere.this.getTarget()) && Amphithere.this.canMove() && !Amphithere.this.isFallen();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void stop() {
            Amphithere.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            Amphithere self = Amphithere.this;
            LivingEntity target = self.getTarget();
            if (target == null || !(self.level() instanceof ServerLevel level)) return;
            self.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (self.isFlying()) {
                self.getMoveControl().setWantedPosition(target.getX(), target.getEyeY(), target.getZ(), 0.1);
            } else if (--this.repath <= 0) {
                this.repath = 10;
                self.getNavigation().moveTo(target, 1.0);
            }
            double reach = 4.0 * self.getBbWidth() * self.getBbWidth() + target.getBbWidth();
            if (!self.striking() && self.distanceToSqr(target) <= reach) self.doHurtTarget(level, target);
        }
    }

    /** O planar: acelera para o ponto e vira o corpo para onde vai. */
    private final class Glide extends MoveControl<Amphithere> {
        Glide() {
            super(Amphithere.this);
        }

        @Override
        public void tick() {
            Amphithere self = Amphithere.this;
            if (!self.canMove() || this.operation != MoveControl.Operation.MOVE_TO) return;
            this.operation = MoveControl.Operation.WAIT;
            Vec3 way = new Vec3(this.wantedX - self.getX(), this.wantedY - self.getY(), this.wantedZ - self.getZ());
            double far = way.length();
            if (far < 1.0 && self.getTarget() == null) {
                self.setDeltaMovement(self.getDeltaMovement().scale(0.5));
                return;
            }
            self.setDeltaMovement(self.getDeltaMovement().add(way.scale(0.5 * this.speedModifier / far)));
            self.setXRot((float) -Math.toDegrees(Mth.atan2(way.y, far)));
            Vec3 to = self.getTarget() != null ? self.getTarget().position().subtract(self.position()) : self.getDeltaMovement();
            self.setYRot(this.rotlerp(self.getYRot(), (float) -Math.toDegrees(Mth.atan2(to.x, to.z)), 20.0F));
            self.yBodyRot = self.getYRot();
        }
    }
}
