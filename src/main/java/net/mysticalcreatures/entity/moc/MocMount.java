package net.mysticalcreatures.entity.moc;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.MocItems;
import org.jspecify.annotations.Nullable;

/**
 * As três que nascem de ovo, crescem, obedecem ao dono e o carregam: a serpe, a manticora e o escorpião. A idade vai de 1 à
 * idade adulta e é o tamanho do corpo em porcentagem; a domada pode deixar um fantasma ao morrer, que renasce pequeno e cresce.
 */
public abstract class MocMount extends MocFlyer {
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(MocMount.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(MocMount.class, EntityDataSerializers.BYTE);
    protected static final int SADDLE = 1, CHEST = 2, GHOST = 4, ADULT = 8, AIRBORNE = 16, BABIES = 32;
    /** Com que idade o ovo solta o filhote. */
    public static final int HATCH_AGE = 30;
    /** O teto da velocidade montado em voo, em blocos por tick; a conta do original passaria disso. */
    public static final double MAX_FLIGHT = 1.0;
    private SimpleContainer chest = new SimpleContainer(this.chestSize());
    private int hunting;

    protected MocMount(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setAge(this.adultAge());
        this.setFlag(ADULT, true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AGE, 100);
        builder.define(FLAGS, (byte) 0);
    }

    // ---------------------------------------------------------------- o que muda de uma para outra

    public abstract int adultAge();

    protected abstract int chestSize();

    /** Com que idade ela aceita a sela. */
    protected abstract int saddleAge();

    protected double flapThrust() {
        return 0.3;
    }

    protected float flightFriction() {
        return 0.91F;
    }

    protected double rideSpeed() {
        return 1.0;
    }

    /** Voa montada. */
    protected boolean canFly() {
        return true;
    }

    /** A comida que cura, e quanto. */
    protected float healing(ItemStack stack) {
        return stack.is(net.minecraft.tags.ItemTags.MEAT) ? 5.0F : 0.0F;
    }

    /** Altura do assento, como no original (que contava o jogador 0,35 mais baixo do que o jogo de hoje conta). */
    protected abstract double seatHeight();

    /** Quanto o assento fica à frente (negativo, atrás) do meio do corpo. */
    protected abstract double seatForward();

    /** O que ela faz com um item na mão do dono antes das ordens comuns; null = nada. */
    protected @Nullable InteractionResult special(Player player, InteractionHand hand, ItemStack stack) {
        return null;
    }

    // ---------------------------------------------------------------- idade e marcas

    protected final boolean flag(int flag) {
        return (this.entityData.get(FLAGS) & flag) != 0;
    }

    protected final void setFlag(int flag, boolean on) {
        byte flags = this.entityData.get(FLAGS);
        this.entityData.set(FLAGS, (byte) (on ? flags | flag : flags & ~flag));
    }

    public int getAge() {
        return this.entityData.get(AGE);
    }

    public void setAge(int age) {
        this.entityData.set(AGE, age);
        this.refreshDimensions();
    }

    public boolean isAdult() {
        return this.flag(ADULT);
    }

    /** Filhote com esta idade, ou adulta. */
    public void setGrowth(int age, boolean adult) {
        this.setFlag(ADULT, adult);
        this.setAge(age);
    }

    @Override
    public boolean isBaby() {
        return !this.isAdult() && this.getAge() < this.saddleAge();
    }

    public boolean isGhost() {
        return this.flag(GHOST);
    }

    public void setGhost(boolean ghost) {
        this.setFlag(GHOST, ghost);
    }

    @Override
    public boolean isSaddled() {
        return this.flag(SADDLE);
    }

    public void setSaddled(boolean saddled) {
        this.setFlag(SADDLE, saddled);
    }

    public boolean hasChest() {
        return this.flag(CHEST);
    }

    public void setChested(boolean chested) {
        this.setFlag(CHEST, chested);
    }

    public SimpleContainer chest() {
        return this.chest;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (AGE.equals(accessor)) this.refreshDimensions();
    }

    /** O tamanho vem só da idade: o corte pela metade dos filhotes do jogo não entra. */
    @Override
    public float getAgeScale() {
        return 1.0F;
    }

    /** A caixa acompanha o filhote; da idade 100 em diante é a da espécie. */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions full = super.getDefaultDimensions(pose);
        float scale = this.getAge() >= 100 ? 1.0F : Math.max(this.getAge(), 10) / 100.0F;
        return scale == 1.0F ? full : full.scale(scale);
    }

    // ---------------------------------------------------------------- vida

    @Override
    public boolean isHeld() {
        return super.isHeld() || this.getControllingPassenger() != null;
    }

    @Override
    public boolean flightMode() {
        return this.flag(AIRBORNE);
    }

    @Override
    public int maxHeight() {
        return 5;
    }

    /** Senta ou levanta. */
    public void toggleSit() {
        boolean sit = !this.isOrderedToSit();
        this.setOrderedToSit(sit);
        this.setInSittingPose(sit);
        this.setJumping(false);
        this.navigation.stop();
        this.setTarget(null);
        if (sit) this.setFlag(AIRBORNE, false);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || !this.isAlive()) return;
        if (this.isHeld()) this.navigation.stop();
        this.grow();
        if (this.hunting > 0) this.hunting--;
        else if (this.readyToHunt() && this.random.nextInt(500) == 0) this.hunting = 50;
    }

    private void grow() {
        int age = this.getAge();
        if (this.isGhost() && age < 10) {
            if (this.random.nextInt(5) != 0) return;
            if (age + 1 < 9) this.setAge(age + 1);
            else this.setGrowth(this.ghostAge(), true);
        } else if (!this.isAdult() && this.random.nextInt(300) == 0) {
            this.setAge(age + 1);
            if (age + 1 >= this.adultAge()) this.setFlag(ADULT, true);
        }
    }

    /** A idade a que o fantasma chega de uma vez. */
    protected int ghostAge() {
        return this.adultAge();
    }

    protected boolean readyToHunt() {
        return this.isAdult() && !this.isHeld() && !this.isVehicle();
    }

    protected boolean isPrey(LivingEntity target) {
        return target.getBbHeight() <= this.getBbHeight() && target.getBbWidth() <= this.getBbWidth();
    }

    /** Caça bichos menores de tempos em tempos (não os de estimação). */
    static final class Hunt extends net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<Animal> {
        private final MocMount hunter;

        Hunt(MocMount hunter) {
            super(hunter, Animal.class, 10, true, false, (target, level) -> hunter.isPrey(target)
                    && !(target instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isTame()));
            this.hunter = hunter;
        }

        @Override
        public boolean canUse() {
            return this.hunter.hunting > 0 && this.hunter.readyToHunt() && super.canUse();
        }
    }

    /** O passeio a pé, que para quando ela está sentada, montada ou no ar. */
    static final class Walk extends RandomStrollGoal {
        private final MocMount mount;

        Walk(MocMount mount, double speed, int interval) {
            super(mount, speed, interval);
            this.mount = mount;
        }

        @Override
        public boolean canUse() {
            return !this.mount.flightMode() && !this.mount.isHeld() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !this.mount.flightMode() && !this.mount.isHeld() && super.canContinueToUse();
        }
    }

    /** O dono, e os outros jogadores, não ferem a domada; ela não revida em jogador. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity attacker = source.getEntity();
        if (attacker != null && this.hasPassenger(attacker)) return false;
        if (this.isTame() && attacker instanceof Player player && !this.isOwnedBy(player)) return false;
        if (!super.hurtServer(level, source, damage)) return false;
        if (attacker instanceof LivingEntity living && living != this && !(this.isTame() && living instanceof Player) && this.fightsBack() && this.canAttack(living) && !this.isHeld()) {
            this.setTarget(living);
        }
        return true;
    }

    protected boolean fightsBack() {
        return true;
    }

    /** Doma, como o ovo que choca perto do jogador. */
    @Override
    public void tame(Player player) {
        super.tame(player);
        this.setPersistenceRequired();
        this.onTamed();
        this.setHealth(this.getMaxHealth());
    }

    /** Os números de domada. */
    protected void onTamed() {}

    // ---------------------------------------------------------------- mão do jogador

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean server = !this.level().isClientSide();
        InteractionResult own = this.special(player, hand, stack);
        if (own != null) return own;
        if (!this.isTame() || !this.isOwnedBy(player)) return super.mobInteract(player, hand);
        if (stack.is(MocItems.WHIP) && !this.isVehicle()) {
            if (server) this.toggleSit();
            return InteractionResult.SUCCESS;
        }
        float healing = this.healing(stack);
        if (healing > 0.0F) {
            if (server) {
                stack.consume(1, player);
                this.heal(healing);
                this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
                ((ServerLevel) this.level()).sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + this.getBbHeight(), this.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.SADDLE) && !this.isSaddled() && this.getAge() > this.saddleAge()) {
            if (server) {
                stack.consume(1, player);
                this.setSaddled(true);
                this.playSound(SoundEvents.HORSE_SADDLE.value(), 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.CHEST) && this.chestSize() > 0 && !this.hasChest() && (this.isAdult() || this.getAge() > this.saddleAge())) {
            if (server) {
                stack.consume(1, player);
                this.setChested(true);
                this.playSound(SoundEvents.CHICKEN_EGG, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.hasChest() && player.isSecondaryUseActive()) {
            if (server) this.openChest(player);
            return InteractionResult.SUCCESS;
        }
        if (this.isSaddled() && this.getAge() > this.saddleAge() && !this.isVehicle() && !player.isSecondaryUseActive()) {
            if (server) {
                if (this.isOrderedToSit()) this.toggleSit();
                player.setYRot(this.getYRot());
                player.setXRot(this.getXRot());
                player.startRiding(this);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    private void openChest(Player player) {
        int rows = this.chestSize() / 9;
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new ChestMenu(rows == 1 ? MenuType.GENERIC_9x1 : MenuType.GENERIC_9x2, id, inventory, this.chest, rows) {
            @Override
            public boolean stillValid(Player viewer) {
                return MocMount.this.isAlive() && MocMount.this.hasChest() && viewer.distanceToSqr(MocMount.this) < 64.0;
            }
        }, this.getDisplayName()));
    }

    /** O filhote também deixa o que tem, ao contrário dos do jogo. */
    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return true;
    }

    /** Larga a sela, o baú com o que há dentro e o resto. */
    protected void dropGear(ServerLevel level) {
        if (this.isSaddled()) this.drop(level, new ItemStack(Items.SADDLE));
        this.setSaddled(false);
        if (!this.hasChest()) return;
        for (int i = 0; i < this.chest.getContainerSize(); i++) this.drop(level, this.chest.removeItemNoUpdate(i));
        this.drop(level, new ItemStack(Items.CHEST));
        this.setChested(false);
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        this.dropGear(level);
    }

    /** Uma em cada quatro domadas volta como fantasma. */
    @Override
    public void die(DamageSource source) {
        boolean haunts = !this.isRemoved() && !this.dead && this.leavesGhost() && this.isTame() && !this.isGhost() && this.random.nextInt(4) == 0;
        super.die(source);
        if (haunts && this.dead && this.level() instanceof ServerLevel level) this.spawnGhost(level);
    }

    protected boolean leavesGhost() {
        return true;
    }

    public void spawnGhost(ServerLevel level) {
        if (!(this.getType().create(level, EntitySpawnReason.CONVERSION) instanceof MocMount ghost)) return;
        ghost.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        ghost.setVariant(this.getVariant());
        ghost.setOwnerReference(this.getOwnerReference());
        ghost.setPersistenceRequired();
        ghost.onTamed();
        ghost.setHealth(ghost.getMaxHealth());
        ghost.setCustomName(this.getCustomName());
        ghost.setGhost(true);
        ghost.setGrowth(1, false);
        level.addFreshEntity(ghost);
        this.playMoc("magic_appear");
    }

    // ---------------------------------------------------------------- montado

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.isSaddled() && this.isTame() && this.getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0.0, this.seatHeight() + 0.25, this.seatForward()).yRot(-this.yBodyRot * (float) (Math.PI / 180.0));
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        this.setRot(rider.getYRot(), rider.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        if (!this.isLocalInstanceAuthoritative()) return;
        Vec3 motion = this.getDeltaMovement();
        if (rider.isJumping()) {
            if (this.canFly()) motion = new Vec3(motion.x, Math.min(motion.y + this.flapThrust(), 0.5), motion.z);
            else if (this.onGround()) motion = new Vec3(motion.x, 0.8, motion.z);
        }
        // o original mergulha com uma tecla própria; aqui, avançando com o olhar bem para baixo
        if (this.canFly() && !this.onGround() && rider.zza > 0.0F && rider.getXRot() > 45.0F && !rider.isJumping()) motion = motion.add(0.0, -0.3, 0.0);
        this.setDeltaMovement(motion);
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        return new Vec3(rider.xxa * 0.5 * this.rideSpeed(), 0.0, rider.zza * this.rideSpeed());
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.getControllingPassenger() == null || !this.canFly() || this.onGround() || !this.isOnAir() || this.isInWater()) {
            super.travel(input);
            return;
        }
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.moveRelative(this.flightFriction() / 10.0F, input);
        Vec3 motion = this.getDeltaMovement();
        double x = motion.x * this.flightFriction(), z = motion.z * this.flightFriction(), speed = Math.sqrt(x * x + z * z);
        if (speed > MAX_FLIGHT) {
            x *= MAX_FLIGHT / speed;
            z *= MAX_FLIGHT / speed;
        }
        this.setDeltaMovement(x, motion.y * 0.6 - 0.055, z);
        this.resetFallDistance();
    }

    @Override
    protected boolean glides() {
        return this.canFly() && this.getControllingPassenger() == null;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!this.level().isClientSide()) this.setFlag(AIRBORNE, false);
    }

    // ---------------------------------------------------------------- gravação

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Edad", this.getAge());
        output.putByte("MocFlags", this.entityData.get(FLAGS));
        if (this.hasChest()) ContainerHelper.saveAllItems(output, this.chest.getItems());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(FLAGS, input.getByteOr("MocFlags", (byte) ADULT));
        this.setAge(input.getIntOr("Edad", this.adultAge()));
        if (this.hasChest()) ContainerHelper.loadAllItems(input, this.chest.getItems());
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        look.adult = this.isAdult();
        look.saddled = this.isSaddled();
        look.chested = this.hasChest();
        look.ghost = this.isGhost();
        look.size = this.getAge() * 0.01F;
        if (!look.ghost) return;
        // o fantasma cintila; enquanto cresce, não se vê
        look.shade = 0.8F;
        look.alpha = this.getAge() < 10 ? 0.05F : 0.25F + 0.1F * (float) Math.sin((this.tickCount + partialTick) * 0.1F);
    }

    /** Os que estão em volta e obedecem ao mesmo dono (para o chicote). */
    public static List<MocMount> petsOf(Player player, double range) {
        return player.level().getEntitiesOfClass(MocMount.class, player.getBoundingBox().inflate(range), pet -> pet.isTame() && pet.isOwnedBy(player) && !pet.isVehicle());
    }

}
