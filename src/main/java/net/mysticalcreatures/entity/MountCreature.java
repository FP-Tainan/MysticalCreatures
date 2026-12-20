package net.mysticalcreatures.entity;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * As montarias do Mythic Mounts. No original elas são cavalos do jogo ({@code HorseEntity}); aqui são criaturas como as
 * outras, com o que o cavalo dava refeito: sela e armadura de cavalo nos lugares do jogo, baú com o menu do original,
 * pulo carregado, voo, nado e escalada montados, domar por item, comandos com o graveto, o ciclo de sentar e dormir,
 * filhotes e a versão mini.
 */
public class MountCreature extends Creature implements PlayerRideableJumping, HasCustomInventoryScreen {
    private static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(MountCreature.class, EntityDataSerializers.BYTE);
    /** Idade: negativa enquanto filhote, como nos animais do jogo. */
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(MountCreature.class, EntityDataSerializers.INT);
    /** O padrão de cor da colelytra ({@code SPECIAL_NUM} do original): cor e padrão das três camadas, em dígitos. */
    private static final EntityDataAccessor<Integer> SPECIAL = SynchedEntityData.defineId(MountCreature.class, EntityDataSerializers.INT);
    private static final int CHEST = 1, FLYING = 2, SLEEPING = 4, CLIMBING = 8, MINI = 16, FOLLOW = 32;
    public static final int BABY_AGE = -24000;
    private static final Identifier SCALE_ID = MysticalCreatures.id("mount_scale");
    private static final Identifier SOUL_SPEED_ID = MysticalCreatures.id("nightmare_soul_speed");
    /** Cores de casco da colelytra selvagem: vermelha 4 em 7, preta 2, amarela 1. */
    private static final DyeColor[] WILD_COLELYTRA = {DyeColor.RED, DyeColor.RED, DyeColor.RED, DyeColor.RED, DyeColor.BLACK, DyeColor.BLACK, DyeColor.YELLOW};
    /** Os padrões da colelytra; o último, 9, é "nenhum". */
    public static final String[] PATTERNS = {"22spot", "22spot", "22spot", "5spot", "5spot", "splotch", "splotch", "stripe", "netty", "none"};
    public static final String[] PATTERN_COLORS = {"black", "cream", "red"};

    private final SimpleContainer chest;
    private final MoveControl groundMove;
    private final PathNavigation groundNavigation;
    private @Nullable MoveControl airMove;
    private @Nullable PathNavigation airNavigation;
    /** Força do pulo carregado, esperando o chão (ou o ar, para decolar). */
    private float jumpPending;
    /** Do lado de quem pilota: voando montada (o original liga com o pulo no ar ou caindo mais de 2 blocos). */
    private boolean riderFlying, riderFalling;
    private double fallStartY;
    /** Ticks seguidos no ar com alguém montado (o servidor só vê a montaria subir e descer). */
    private int airTicks;
    /** O primeiro clique agachado é carinho; o segundo, em menos de 10 ticks, abre o baú. */
    private int clickTimer;
    /** Ticks até a firebird soltar a próxima pena. */
    private int featherTimer;
    // o ciclo do original: anda 500 a 5500 ticks, senta 100 a 1100, dorme 100 a 1100 e acorda sentada
    private int walkCounter, sitCounter, sleepCounter, maxWalk, maxSit, maxSleep;
    private boolean wakeUp;
    // o voo das selvagens: alterna chão e ar, cada um por 200 a 2200 ticks
    private int flyingCounter, groundCounter, minFlying, maxGround, takeOffDelay;
    private boolean takingOff, landing;
    // amor e filhotes
    private int inLove;
    private @Nullable UUID loveCause;
    /** O corante que a colelytra comeu (vale enquanto ela está no amor). */
    private @Nullable DyeColor eatenDye;
    private int healCounter;

    public MountCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        Kind.Mount mount = this.mount();
        this.chest = new SimpleContainer(mount.chestSize());
        this.groundNavigation = this.navigation;
        if (mount.style == Kind.Mount.Style.FLY) {
            this.airMove = this.moveControl;
            this.groundMove = new MoveControl(this);
            this.moveControl = this.groundMove;
            FlyingPathNavigation air = new FlyingPathNavigation(this, level);
            air.setCanFloat(true);
            this.airNavigation = air;
        } else if (mount.style == Kind.Mount.Style.SWIM) {
            this.groundMove = new SmoothSwimmingMoveControl(this, 85, 10, 0.02F, mount.landSpeed, true);
            this.moveControl = this.groundMove;
        } else {
            this.groundMove = this.moveControl;
        }
        if (this.kind().id.equals("nightmare")) {
            // anda sobre a lava como o strider
            this.setPathfindingMalus(PathType.LAVA, 0.0F);
            this.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0.0F);
            this.setPathfindingMalus(PathType.FIRE, 0.0F);
        }
        this.resetRoutine();
        this.minFlying = 200 + this.random.nextInt(2000);
        this.maxGround = 200 + this.random.nextInt(2000);
    }

    public Kind.Mount mount() {
        return java.util.Objects.requireNonNull(this.kind().mount);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        // chamado no construtor do Mob, antes dos campos desta classe: só o que vale para todas
        Kind.Mount mount = this.kind().mount;
        if (mount != null && mount.style == Kind.Mount.Style.SWIM) return new AmphibiousPathNavigation(this, level);
        return new GroundPathNavigation(this, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLAGS, (byte) 0);
        builder.define(AGE, 0);
        builder.define(SPECIAL, 0);
    }

    @Override
    protected void registerGoals() {
        MountGoals.register(this, this.goalSelector, this.targetSelector);
    }

    // ---------------------------------------------------------------- estado

    private boolean flag(int bit) {
        return (this.entityData.get(FLAGS) & bit) != 0;
    }

    private void setFlag(int bit, boolean on) {
        byte flags = this.entityData.get(FLAGS);
        this.entityData.set(FLAGS, (byte) (on ? flags | bit : flags & ~bit));
    }

    public boolean hasChest() {
        return this.flag(CHEST);
    }

    public void setChest(boolean chest) {
        this.setFlag(CHEST, chest);
    }

    public boolean isMountSleeping() {
        return this.flag(SLEEPING);
    }

    /** Dormir também senta, como no original. */
    public void setMountSleeping(boolean sleeping) {
        this.setFlag(SLEEPING, sleeping);
        if (sleeping && !this.isInSittingPose()) this.setInSittingPose(true);
    }

    public boolean isClimbing() {
        return this.flag(CLIMBING);
    }

    public boolean isMini() {
        return this.flag(MINI);
    }

    public void setMini(boolean mini) {
        this.setFlag(MINI, mini);
        this.updateScale();
    }

    public boolean isFollowing() {
        return this.flag(FOLLOW);
    }

    public void setFollowing(boolean follow) {
        this.setFlag(FOLLOW, follow);
    }

    public int getAge() {
        return this.entityData.get(AGE);
    }

    public void setAge(int age) {
        this.entityData.set(AGE, age);
        this.updateScale();
    }

    @Override
    public boolean isBaby() {
        return this.getAge() < 0;
    }

    public int special() {
        return this.entityData.get(SPECIAL);
    }

    public void setSpecial(int special) {
        this.entityData.set(SPECIAL, special);
    }

    public SimpleContainer chest() {
        return this.chest;
    }

    public boolean isInLove() {
        return this.inLove > 0;
    }

    /** Filhote na escala do original; a mini adulta fica a 75% do filhote. */
    private void updateScale() {
        AttributeInstance scale = this.getAttribute(Attributes.SCALE);
        if (scale == null) return;
        float target = this.isBaby() ? this.mount().childScale : this.isMini() ? this.mount().childScale * 0.75F : 1.0F;
        scale.removeModifier(SCALE_ID);
        if (target != 1.0F) scale.addPermanentModifier(new AttributeModifier(SCALE_ID, target - 1.0F, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /**
     * Voando. Montada, do lado de quem pilota vale só o voo que o cavaleiro ligou (pulo no ar ou queda de mais de 2
     * blocos); nos outros, o estado sincronizado (o servidor marca quando ela passa um tempo no ar).
     */
    @Override
    public boolean isFlying() {
        if (this.mount().style != Kind.Mount.Style.FLY) return false;
        if (this.getControllingPassenger() != null && this.isLocalInstanceAuthoritative()) return this.riderFlying && !this.onGround();
        return this.flag(FLYING);
    }

    // ---------------------------------------------------------------- nascer, gravar e ler

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.randomizeAttributes();
        if (this.kind().id.equals("colelytra")) {
            DyeColor color = WILD_COLELYTRA[this.random.nextInt(WILD_COLELYTRA.length)];
            this.setVariant(color.getId());
            this.setSpecial(randomPattern(this.random, color));
        }
        this.setChest(false);
        this.setHome(this.position());
        return data;
    }

    /** Vida, velocidade e pulo sorteados como no original, com o piso de velocidade dele. */
    private void randomizeAttributes() {
        Kind.Mount mount = this.mount();
        Kind kind = this.kind();
        double health = kind.health + this.random.nextInt(mount.healthDie) + this.random.nextInt(mount.healthDie);
        java.util.Objects.requireNonNull(this.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(health);
        this.setHealth((float) health);
        double range = 0.9 / 3.0;
        double speed = (mount.configSpeed + this.random.nextDouble() * range + this.random.nextDouble() * range + this.random.nextDouble() * range) * 0.25;
        java.util.Objects.requireNonNull(this.getAttribute(Attributes.MOVEMENT_SPEED)).setBaseValue(Math.max(speed, mount.minSpeed()));
        double jumpRange = 0.8 / 3.0;
        double jump = 0.4 + this.random.nextDouble() * jumpRange + this.random.nextDouble() * jumpRange + this.random.nextDouble() * jumpRange;
        java.util.Objects.requireNonNull(this.getAttribute(Attributes.JUMP_STRENGTH)).setBaseValue(jump * mount.jumpFactor);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("ChestedMount", this.hasChest());
        if (this.hasChest()) ContainerHelper.saveAllItems(output, this.chest.getItems());
        byte flags = (byte) (this.entityData.get(FLAGS) & (SLEEPING | MINI | FOLLOW | FLYING));
        if (flags != 0) output.putByte("MountFlags", flags);
        if (this.getAge() != 0) output.putInt("Age", this.getAge());
        if (this.special() != 0) output.putInt("Special", this.special());
        if (this.inLove > 0) output.putInt("InLove", this.inLove);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setChest(input.getBooleanOr("ChestedMount", false));
        if (this.hasChest()) ContainerHelper.loadAllItems(input, this.chest.getItems());
        byte flags = input.getByteOr("MountFlags", (byte) 0);
        this.entityData.set(FLAGS, (byte) (flags | (this.hasChest() ? CHEST : 0)));
        this.setAge(input.getIntOr("Age", 0));
        this.setSpecial(input.getIntOr("Special", 0));
        this.inLove = input.getIntOr("InLove", 0);
        if (this.isFlying()) this.enterFlight(true);
    }

    // ---------------------------------------------------------------- clique

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        Kind.Mount mount = this.mount();
        boolean server = !this.level().isClientSide();
        // a colelytra guarda o corante que comeu, para o filhote
        if (server && this.kind().id.equals("colelytra")) {
            DyeColor dye = dyeOf(stack);
            if (dye != null) this.eatenDye = dye;
        }
        if (server) this.setMountSleeping(false);
        if (this.isTame()) {
            InteractionResult result = this.tameInteract(player, stack, mount, server);
            if (result != null) return result;
        }
        // fungo distorcido deixa o filhote mini; o carmesim desfaz
        if (this.isBaby() && (stack.is(Items.WARPED_FUNGUS) || stack.is(Items.CRIMSON_FUNGUS))) {
            if (server) {
                this.setMini(stack.is(Items.WARPED_FUNGUS));
                this.playSound(SoundEvents.GENERIC_EAT.value(), this.getSoundVolume(), 1.0F);
                this.level().broadcastEntityEvent(this, (byte) 8);
            }
            return InteractionResult.SUCCESS;
        }
        if (!this.isTame()) {
            if (mount.tames.test(stack) && !this.isVehicle()) {
                if (server) {
                    stack.consume(1, player);
                    if (this.random.nextFloat() < mount.tameChance) {
                        this.tame(player);
                        this.setDeltaMovement(Vec3.ZERO);
                        this.setInSittingPose(true);
                        this.resetRoutine();
                        this.level().broadcastEntityEvent(this, (byte) 7);
                    } else {
                        this.level().broadcastEntityEvent(this, (byte) 6);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (this.isFlying()) return InteractionResult.PASS;
            if (server && this.isInSittingPose()) this.standUp();
            return InteractionResult.PASS;
        }
        // montar: mão vazia, sem agachar, adulta; a mini só aceita quem é baixo
        if (stack.isEmpty() && !player.isSecondaryUseActive() && !this.isBaby() && !this.isVehicle()) {
            if (this.isMini() && player.getBbHeight() > 1.0F) return InteractionResult.PASS;
            if (server) {
                this.standUp();
                player.setYRot(this.getYRot());
                player.setXRot(this.getXRot());
                player.startRiding(this);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** O que a domada faz com o clique; null = segue para o resto (sela e armadura caem no jogo). */
    private @Nullable InteractionResult tameInteract(Player player, ItemStack stack, Kind.Mount mount, boolean server) {
        boolean breeds = this.isBreedingItem(stack);
        boolean eats = mount.eats.test(stack) && this.getHealth() < this.getMaxHealth();
        if (eats || breeds) {
            if (server) {
                boolean consume = true;
                if (breeds) {
                    if (!this.isInLove() && !this.isBaby()) {
                        this.setInLove(player);
                    } else if (this.isInLove()) {
                        consume = false;
                        this.level().broadcastEntityEvent(this, (byte) 6);
                    }
                }
                if (consume) stack.consume(1, player);
                FoodProperties food = stack.get(DataComponents.FOOD);
                this.heal(food != null ? food.nutrition() : 5.0F);
                this.level().broadcastEntityEvent(this, (byte) 7);
                this.playSound(SoundEvents.GENERIC_EAT.value(), this.getSoundVolume(), 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        // a armadura de cavalo ela veste no clique, como o cavalo (a sela entra pelo próprio item)
        if (this.isEquippableInSlot(stack, EquipmentSlot.BODY) && !this.isWearingBodyArmor()) {
            if (server) this.setItemSlotAndDropWhenKilled(EquipmentSlot.BODY, stack.consumeAndReturn(1, player));
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.CHEST) && !this.hasChest() && !this.isBaby()) {
            if (server) {
                stack.consume(1, player);
                this.setChest(true);
                this.playSound(SoundEvents.DONKEY_CHEST, this.getSoundVolume() * 4.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.SHEARS) && this.hasChest()) {
            if (server) this.dropChest();
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive()) {
            if (server) {
                if (this.clickTimer == 0) {
                    // o carinho: a voz um pouco mais aguda e corações
                    SoundEvent ambient = this.getAmbientSound();
                    if (ambient != null) this.playSound(ambient, this.getSoundVolume(), 1.5F);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                    this.clickTimer = 10;
                } else {
                    this.openCustomInventoryScreen(player);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.STICK) && !this.isFlying()) {
            if (server) this.command(player);
            return InteractionResult.SUCCESS;
        }
        // o cajado ligado a esta montaria dá as ordens do graveto; outro cajado (ou um sem ligação) passa a ser dela
        if (stack.is(net.mysticalcreatures.item.ExtraItems.SUMMONING_STAFF)) {
            boolean linked = net.mysticalcreatures.item.ExtraItems.linkedTo(stack, this);
            if (linked && this.isFlying()) return null;
            if (server) {
                if (linked) this.command(player);
                else net.mysticalcreatures.item.ExtraItems.link(stack, this, player);
            }
            return InteractionResult.SUCCESS;
        }
        return null;
    }

    /** O graveto: o dono alterna seguir, sentar e vagar; os outros só sentar e levantar. */
    private void command(Player player) {
        boolean sitting = this.isInSittingPose();
        if (this.isOwnedBy(player) && !sitting && !this.isFollowing()) {
            this.setFollowing(true);
            this.resetRoutine();
            this.standUp();
            player.sendOverlayMessage(Component.translatable("info.mysticalcreatures.mount_follow"));
            return;
        }
        this.setFollowing(false);
        boolean sit = !this.isOrderedToSit();
        this.setOrderedToSit(sit);
        this.setInSittingPose(sit);
        if (!sit) this.setMountSleeping(false);
        this.setDeltaMovement(Vec3.ZERO);
        this.navigation.stop();
        this.setTarget(null);
        player.sendOverlayMessage(Component.translatable(sit ? "info.mysticalcreatures.mount_sit" : "info.mysticalcreatures.mount_wander"));
        if (!sit) this.setHome(this.position());
    }

    /**
     * Chamada pelo cajado: tenta pular para perto do ponto (como o enderman, descendo até achar chão) e, dando certo ou
     * não, levanta, acorda e pousa, como no original.
     */
    public void callTo(double x, double y, double z) {
        if (this.randomTeleport(x, y, z, true, state -> false)) this.navigation.stop();
        this.setInSittingPose(false);
        this.setMountSleeping(false);
        this.enterFlight(false);
    }

    private void standUp() {
        this.setMountSleeping(false);
        if (!this.isOrderedToSit()) this.setInSittingPose(false);
    }

    @Override
    public boolean followsOwner() {
        return this.isFollowing() && !this.isVehicle();
    }

    public boolean isBreedingItem(ItemStack stack) {
        return this.mount().breeds.test(stack) || this.kind().id.equals("colelytra") && dyeOf(stack) != null;
    }

    // ---------------------------------------------------------------- sela, armadura e baú

    @Override
    public boolean canUseSlot(EquipmentSlot slot) {
        if (slot == EquipmentSlot.SADDLE || slot == EquipmentSlot.BODY) return this.isAlive() && this.isTame() && !this.isBaby();
        return super.canUseSlot(slot);
    }

    /** O dispensador põe sela e armadura na domada, como no cavalo. */
    @Override
    protected boolean canDispenserEquipIntoSlot(EquipmentSlot slot) {
        return (slot == EquipmentSlot.BODY || slot == EquipmentSlot.SADDLE) && this.isTame() || super.canDispenserEquipIntoSlot(slot);
    }

    @Override
    public void openCustomInventoryScreen(Player player) {
        if (this.level().isClientSide() || !this.isTame() || this.isVehicle() && !this.hasPassenger(player)) return;
        player.openMenu(new MountMenu.Provider(this));
    }

    /** Tira o baú: derruba o que tinha dentro e o próprio baú. */
    public void dropChest() {
        if (!(this.level() instanceof ServerLevel level)) return;
        for (int i = 0; i < this.chest.getContainerSize(); i++) {
            ItemStack stack = this.chest.removeItemNoUpdate(i);
            if (!stack.isEmpty()) this.spawnAtLocation(level, stack);
        }
        if (this.hasChest()) {
            this.spawnAtLocation(level, new ItemStack(Items.CHEST));
            this.playSound(SoundEvents.DONKEY_CHEST, this.getSoundVolume() * 4.0F, 1.0F);
        }
        this.setChest(false);
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        this.dropChest();
    }

    // ---------------------------------------------------------------- montar

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.isSaddled() && this.isTame() && this.getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        this.setRot(controller.getYRot(), controller.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
        if (!this.isLocalInstanceAuthoritative()) return;
        Kind.Mount.Style style = this.mount().style;
        if (style == Kind.Mount.Style.FLY) this.tickRiderFlight();
        if (this.jumpPending > 0.0F) {
            if (this.onGround()) {
                this.riderJump(this.jumpPending, riddenInput);
            } else if (style == Kind.Mount.Style.CLIMB && this.horizontalCollision) {
                // a acencia escala: encostada na parede, no ar, o pulo vale de novo
                this.riderJump(this.jumpPending, riddenInput);
            } else if (style == Kind.Mount.Style.FLY && !this.isInWater()) {
                this.riderTakeOff(this.jumpPending, riddenInput);
            } else if (style == Kind.Mount.Style.SWIM && this.isInWater()) {
                // a arrancada na água: o embalo atual, normalizado, vezes o dobro do pulo
                Vec3 motion = this.getDeltaMovement();
                if (motion.lengthSqr() > 1.0E-6) this.setDeltaMovement(motion.normalize().scale(2.0 * this.getJumpPower(this.jumpPending)));
            }
            this.jumpPending = 0.0F;
        }
    }

    /** Voo montado: desliga ao tocar o chão; liga sozinho caindo mais de 2 blocos. */
    private void tickRiderFlight() {
        if (this.onGround() || this.isInWater()) {
            this.riderFlying = false;
            this.riderFalling = false;
            return;
        }
        if (this.riderFlying) return;
        if (!this.riderFalling) {
            this.riderFalling = true;
            this.fallStartY = this.getY();
        } else if (Math.abs(this.getY() - this.fallStartY) > 2.0) {
            this.riderFalling = false;
            this.riderFlying = true;
        }
    }

    /** O pulo do cavalo: força do pulo carregado, com um empurrão para a frente se o jogador anda. */
    private void riderJump(float amount, Vec3 input) {
        double impulse = this.getJumpPower(amount);
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.x, impulse, motion.z);
        if (input.z > 0.0) {
            float sin = Mth.sin(this.getYRot() * Mth.DEG_TO_RAD);
            float cos = Mth.cos(this.getYRot() * Mth.DEG_TO_RAD);
            this.addDeltaMovement(new Vec3(-0.4F * sin * amount, 0.0, 0.4F * cos * amount));
        }
    }

    /** No ar, o pulo liga o voo e dá um impulso para cima e para a frente (o livro manda pular várias vezes). */
    private void riderTakeOff(float amount, Vec3 input) {
        this.riderFlying = true;
        this.riderFalling = false;
        Vec3 flat = new Vec3(input.x, 0.0, input.z).yRot(-this.getYRot() * Mth.DEG_TO_RAD).scale(this.maxFlightSpeed());
        this.setDeltaMovement(flat.x, 1.0, flat.z);
        if (input.z > 0.0) {
            float sin = Mth.sin(this.getYRot() * Mth.DEG_TO_RAD);
            float cos = Mth.cos(this.getYRot() * Mth.DEG_TO_RAD);
            this.addDeltaMovement(new Vec3(-0.4F * sin * amount, 0.0, 0.4F * cos * amount));
        }
    }

    /**
     * A velocidade máxima de voo do original: a velocidade atual (×4 em voo) × o bônus de pulo de filhote × 30. O original
     * sorteia o bônus (0,4 a 1) a cada tick; aqui vale a média, 0,7.
     */
    private double maxFlightSpeed() {
        return this.getSpeed() * 0.7 * 30.0;
    }

    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        float sideways = controller.xxa * 0.5F;
        float forward = controller.zza;
        if (forward <= 0.0F) forward *= 0.25F;
        if (this.isInSittingPose()) return Vec3.ZERO;
        Kind.Mount.Style style = this.mount().style;
        float pitch = controller.getXRot();
        if (style == Kind.Mount.Style.FLY && this.isFlying()) return flightInput(pitch, sideways, forward, this.maxFlightSpeed());
        if (style == Kind.Mount.Style.SWIM && this.isInWater()) return swimInput(pitch, sideways, forward, this.maxFlightSpeed() * 200.0 / 30.0);
        return new Vec3(sideways, 0.0, forward);
    }

    /**
     * Para onde o voo vai pelo olhar do cavaleiro, como no original: olhando reto (±25°) e andando, sobe de leve (o que,
     * com a gravidade lenta, mantém a altura); para cima de 20°, sobe pelo ângulo, e de 40° quase não avança; para baixo de
     * 45°, desce, quase sem avançar.
     */
    public static Vec3 flightInput(float pitch, float sideways, float forward, double maxSpeed) {
        double upDown = 0.0;
        if (pitch < 25.0F && pitch > -25.0F && forward != 0.0F) {
            upDown = 0.225;
        } else if (pitch < -20.0F) {
            upDown = pitch / 90.0F * -maxSpeed * forward;
            if (pitch < -40.0F) forward *= 0.1F;
        } else if (pitch > 45.0F) {
            upDown = 0.5 * -maxSpeed * forward;
            forward *= 0.1F;
        }
        return new Vec3(sideways, upDown, forward);
    }

    /** Nadando montada: para cima de 10° sobe pelo ângulo; para baixo de 20°, desce devagar. */
    public static Vec3 swimInput(float pitch, float sideways, float forward, double maxSpeed) {
        double upDown = 0.0;
        if (pitch < -10.0F) upDown = pitch / 90.0F * -maxSpeed * forward;
        else if (pitch > 20.0F) upDown = 0.05 * -maxSpeed * forward;
        return new Vec3(sideways, upDown, forward);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        float speed = (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (this.isFlying()) return speed * 4.0F;
        Kind.Mount mount = this.mount();
        if (mount.style == Kind.Mount.Style.SWIM && !this.isInWater()) return speed * mount.landSpeed;
        return speed;
    }

    @Override
    public void travel(Vec3 input) {
        if (this.getControllingPassenger() instanceof Player && this.mount().style == Kind.Mount.Style.SWIM && this.isInWater()) {
            // nado montado: a aceleração da água do original (0,02 + 0,05) e o arrasto dela
            this.moveRelative(0.07F, input);
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
            return;
        }
        super.travel(input);
    }

    /** Voando montada, a queda é lenta (o Slow Falling que o original põe nela). */
    @Override
    protected double getEffectiveGravity() {
        if (this.isVehicle() && this.isFlying() && this.getDeltaMovement().y <= 0.0) return Math.min(this.getGravity(), 0.01);
        return super.getEffectiveGravity();
    }

    @Override
    public void onPlayerJump(int jumpAmount) {
        if (!this.isSaddled()) return;
        this.jumpPending = jumpAmount <= 0 ? 0.0F : this.getPlayerJumpPendingScale(jumpAmount);
    }

    @Override
    public boolean canJump() {
        return this.isSaddled();
    }

    @Override
    public void handleStartJump(int jumpScale) {
        this.standUp();
        this.playSound(SoundEvents.HORSE_JUMP, this.getSoundVolume(), 1.0F);
    }

    @Override
    public void handleStopJump() {
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (this.level().isClientSide()) return;
        // montar desfaz a ordem de sentar: quem vai em cima guia
        this.setOrderedToSit(false);
        this.standUp();
        this.setHome(this.position());
        // montada, quem decide o voo é o cavaleiro: volta a gravidade e o controle do chão
        if (this.flag(FLYING)) this.enterFlight(false);
        this.airTicks = 0;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        this.riderFlying = false;
        if (this.level().isClientSide()) return;
        this.setHome(this.position());
        this.setFlag(CLIMBING, false);
        // largada no ar, continua voando e vai pousar
        if (this.mount().style == Kind.Mount.Style.FLY && !this.onGround() && !this.isInWater() && this.flag(FLYING)) {
            this.enterFlight(true);
            this.landing = true;
        } else {
            this.enterFlight(false);
        }
    }

    // ---------------------------------------------------------------- dano e queda

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        this.setMountSleeping(false);
        if (!this.isOrderedToSit()) this.setInSittingPose(false);
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        if (distance > 1.0) this.playSound(SoundEvents.HORSE_LAND, this.getSoundVolume(), 1.0F);
        // quem voa não sente a queda, nem o cavaleiro
        if (this.mount().style == Kind.Mount.Style.FLY) return false;
        int damage = this.calculateFallDamage(distance * this.fallFactor(), multiplier);
        if (damage <= 0) return false;
        this.hurt(source, damage);
        for (Entity passenger : this.getIndirectPassengers()) passenger.hurt(source, damage);
        this.playBlockFallSound();
        return true;
    }

    /** A queda do pesadelo vale 75% e a da acencia 35%; na lava e na neve, nada. */
    private double fallFactor() {
        String id = this.kind().id;
        if (id.equals("nightmare")) {
            return this.isInLava() || this.level().getBlockState(this.blockPosition().below()).is(Blocks.LAVA) ? 0.0 : 0.75;
        }
        if (id.equals("acencia")) {
            BlockState below = this.level().getBlockState(this.blockPosition().below());
            boolean snow = below.is(Blocks.SNOW) || below.is(Blocks.SNOW_BLOCK) || below.is(Blocks.POWDER_SNOW)
                    || this.level().getBlockState(this.blockPosition()).is(Blocks.POWDER_SNOW) || this.isInPowderSnow;
            return snow ? 0.0 : 0.35;
        }
        return 1.0;
    }

    /** O pesadelo fica em pé sobre a lava, como o strider. */
    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return this.kind().id.equals("nightmare") && fluid.is(FluidTags.LAVA) || super.canStandOnFluid(fluid);
    }

    /** A lava é chão para o pesadelo (a forma do strider). */
    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getLiquidCollisionShape() {
        return this.kind().id.equals("nightmare") ? net.minecraft.world.level.block.Block.column(16.0, 0.0, 8.0) : super.getLiquidCollisionShape();
    }

    /** A acencia não congela na neve em pó. */
    @Override
    public boolean canFreeze() {
        return !this.kind().id.equals("acencia") && super.canFreeze();
    }

    // ---------------------------------------------------------------- tick

    private void dropFeather(ServerLevel level) {
        SoundEvent sound = net.mysticalcreatures.MysticalCreatures.sound("mounts.feather_drops");
        if (sound != null) this.playSound(sound, 1.0F, (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F);
        this.spawnAtLocation(level, net.mysticalcreatures.item.ExtraItems.feather(this.getVariant()));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level() instanceof ServerLevel level && this.isAlive()) this.serverTick(level);
        if (this.level().isClientSide()) this.clientTick();
    }

    private void serverTick(ServerLevel level) {
        if (this.clickTimer > 0) this.clickTimer--;
        // a firebird deixa cair uma pena da sua cor a cada 5 a 10 minutos (o relógio recomeça ao carregar, como lá)
        if (this.kind().id.equals("firebird") && --this.featherTimer <= 0) {
            if (this.featherTimer > -1) this.dropFeather(level);
            this.featherTimer = 6000 + this.random.nextInt(6000);
        }
        if (this.inLove > 0) {
            this.inLove--;
            if (this.inLove % 10 == 0) level.broadcastEntityEvent(this, (byte) 18);
        } else {
            this.loveCause = null;
            this.eatenDye = null;
        }
        int age = this.getAge();
        if (age < 0) this.setAge(age + 1);
        if (this.isVehicle()) {
            // montada: o servidor só acompanha o que o cliente faz (voo e escalada para a animação, a casa a cada 30 ticks)
            Kind.Mount.Style style = this.mount().style;
            this.airTicks = this.onGround() || this.isInWater() ? 0 : this.airTicks + 1;
            this.setFlag(FLYING, style == Kind.Mount.Style.FLY && this.airTicks > 10);
            this.setFlag(CLIMBING, style == Kind.Mount.Style.CLIMB && this.horizontalCollision && !this.onGround());
            if (this.tickCount % 30 == 0) this.setHome(this.position());
            this.resetRoutine();
            this.setMountSleeping(false);
            if (!this.isOrderedToSit()) this.setInSittingPose(false);
        } else {
            this.setFlag(CLIMBING, false);
            if (this.isLeashed() && this.tickCount % 30 == 0) this.setHome(this.position());
            if (this.mount().style == Kind.Mount.Style.FLY && !this.isNoAi()) this.tickWildFlight();
            if (!this.isNoAi()) this.tickRoutine();
        }
        if (this.isMountSleeping() && this.tickCount % 10 == 0 && this.getHealth() < this.getMaxHealth()) this.heal(0.5F);
        // as asas: o bater a cada 15 ticks; o zumbido da colelytra a cada 2, como no original
        if (this.isFlying() && this.tickCount % (this.kind().id.equals("colelytra") ? 2 : 15) == 0) this.playFlap();
        this.tickSpecials(level);
    }

    /** O ciclo de rotina do original (andar, sentar, dormir, acordar sentada), fora da água e sem lutar. */
    private void tickRoutine() {
        if (this.isInWater() || this.isInLava() || this.getTarget() != null) {
            this.resetRoutine();
            if (this.isInSittingPose() && !this.isOrderedToSit()) this.standUp();
            return;
        }
        if (this.isFollowing() || this.isFlying()) return;
        if (!this.isInSittingPose() && !this.isMountSleeping()) {
            if (++this.walkCounter > this.maxWalk) {
                this.resetRoutine();
                this.setInSittingPose(true);
            }
        } else if (!this.isMountSleeping()) {
            if (++this.sitCounter > this.maxSit) {
                this.resetRoutine();
                if (this.wakeUp) {
                    if (!this.isOrderedToSit()) this.setInSittingPose(false);
                    this.wakeUp = false;
                } else {
                    this.setMountSleeping(true);
                }
            }
        } else if (++this.sleepCounter > this.maxSleep) {
            this.resetRoutine();
            this.wakeUp = true;
            this.setFlag(SLEEPING, false);
            this.setInSittingPose(true);
        }
    }

    public void resetRoutine() {
        this.walkCounter = this.sitCounter = this.sleepCounter = 0;
        this.maxSit = 100 + this.random.nextInt(1000);
        this.maxSleep = 100 + this.random.nextInt(1000);
        this.maxWalk = 500 + this.random.nextInt(5000);
    }

    /** As selvagens que voam alternam chão e ar; só decolam com 4 blocos livres acima, soltas e sem seguir o dono. */
    private void tickWildFlight() {
        if (this.isLeashed() && this.isFlying()) {
            this.enterFlight(false);
            return;
        }
        if (this.isOrderedToSit() || this.isInSittingPose() || this.isBaby()) return;
        if (this.takingOff && ++this.takeOffDelay > 25 && !this.onGround()) {
            this.takingOff = false;
            this.takeOffDelay = 0;
        }
        if (this.landing && !this.takingOff && this.isFlying() && (this.onGround() || this.nearGround())) {
            this.enterFlight(false);
            this.flyingCounter = this.groundCounter = 0;
        }
        if (this.isFlying()) {
            if (++this.flyingCounter >= this.minFlying && !this.landing && !this.takingOff) {
                this.landing = true;
                this.minFlying = 200 + this.random.nextInt(1000);
            }
        } else {
            this.takingOff = this.landing = false;
            if (++this.groundCounter >= this.maxGround && this.roomToTakeOff() && !this.isLeashed() && !this.isFollowing()) this.takeOff();
        }
    }

    /** Decola: liga o voo e guarda a casa (a selvagem voa em volta dela). */
    public void takeOff() {
        this.takingOff = true;
        this.takeOffDelay = this.flyingCounter = this.groundCounter = 0;
        this.landing = false;
        this.enterFlight(true);
        if (!this.isTame()) this.setHome(this.position());
        this.maxGround = 200 + this.random.nextInt(2000);
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.5, 0.0));
    }

    /** Pousando, ela vai descendo até perto do chão. */
    public boolean isLanding() {
        return this.landing;
    }

    private boolean nearGround() {
        for (int i = 0; i < 3; i++) {
            if (this.level().getBlockState(this.blockPosition().below(i)).isSolid()) return true;
        }
        return false;
    }

    private boolean roomToTakeOff() {
        return this.level().noCollision(this, this.getBoundingBox().inflate(1.0).move(0.0, 4.0, 0.0));
    }

    /** Troca entre o controle e a navegação do chão e os do ar. */
    private void enterFlight(boolean flying) {
        if (this.airNavigation == null || this.airMove == null) return;
        this.setFlag(FLYING, flying);
        this.setNoGravity(flying);
        this.navigation.stop();
        this.navigation = flying ? this.airNavigation : this.groundNavigation;
        this.moveControl = flying ? this.airMove : this.groundMove;
        if (flying) {
            this.setMountSleeping(false);
            if (!this.isOrderedToSit()) this.setInSittingPose(false);
        }
    }

    /** O que cada uma tem de próprio a cada tick. */
    private void tickSpecials(ServerLevel level) {
        switch (this.kind().id) {
            case "dragon" -> {
                // voando, a rajada das asas empurra quem estiver em volta (10 × 20 × 10 blocos)
                if (this.isFlying()) {
                    AABB box = new AABB(this.blockPosition()).inflate(10.0, 20.0, 10.0);
                    for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && !this.hasPassenger(e))) {
                        entity.knockback(0.25, this.getX() - entity.getX(), this.getZ() - entity.getZ(), level.damageSources().mobAttack(this), 0.0F);
                    }
                }
            }
            case "nudibranch" -> {
                // cura a si e a quem vai montado, 0,5 de vida a cada segundo
                if (++this.healCounter % 20 == 0) {
                    this.healCounter = 0;
                    if (this.getHealth() < this.getMaxHealth()) this.heal(0.5F);
                    for (Entity passenger : this.getPassengers()) {
                        if (passenger instanceof LivingEntity rider && rider.getHealth() < rider.getMaxHealth()) rider.heal(0.5F);
                    }
                }
            }
            case "nightmare" -> {
                this.floatOnLava();
                this.clearFire();
                AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
                if (speed != null) {
                    boolean soul = this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).is(BlockTags.SOUL_SPEED_BLOCKS);
                    if (soul && !speed.hasModifier(SOUL_SPEED_ID)) {
                        speed.addTransientModifier(new AttributeModifier(SOUL_SPEED_ID, 0.07725, AttributeModifier.Operation.ADD_VALUE));
                    } else if (!soul && speed.hasModifier(SOUL_SPEED_ID)) {
                        speed.removeModifier(SOUL_SPEED_ID);
                    }
                }
            }
            default -> { }
        }
    }

    /** Dentro da lava, sobe até ficar de pé nela (o strider). */
    private void floatOnLava() {
        if (!this.isInLava()) return;
        net.minecraft.world.phys.shapes.CollisionContext context = net.minecraft.world.phys.shapes.CollisionContext.of(this);
        if (context.isAbove(this.getLiquidCollisionShape(), this.blockPosition(), true)
                && !this.level().getFluidState(this.blockPosition().above()).is(FluidTags.LAVA)) {
            this.setOnGround(true);
        } else {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.5).add(0.0, 0.05, 0.0));
        }
    }

    private void clientTick() {
        String id = this.kind().id;
        if (id.equals("firebird") && this.isFlying() && this.tickCount % 5 == 0) {
            // as faíscas da firebird em voo
            for (int i = 0; i < 3; i++) {
                this.level().addParticle(ParticleTypes.END_ROD, this.getX() + this.random.nextFloat() * 3.0F - 1.5F, this.getY() + 0.5 + this.random.nextFloat() * 3.0F - 1.5F,
                        this.getZ() + this.random.nextFloat() * 3.0F - 1.5F, (this.random.nextFloat() * 2.0F - 1.0F) / 3.5F, 5.0E-5, (this.random.nextFloat() * 2.0F - 1.0F) / 3.5F);
            }
        }
        if (id.equals("nightmare")) {
            // o fogo do pesadelo: estalos e brasas
            if (this.random.nextInt(10) == 0) {
                SoundEvent fire = MysticalCreatures.sound("mounts.fire");
                if (fire != null) {
                    this.level().playLocalSound(this.getX() + 0.5, this.getY() + 0.5, this.getZ() + 0.5, fire, SoundSource.NEUTRAL, 0.5F + this.random.nextFloat(),
                            this.random.nextFloat() * 0.7F + 0.6F, false);
                }
            }
            if (this.random.nextInt(5) == 0) {
                this.level().addParticle(ParticleTypes.LAVA, this.getX() + 0.5, this.getY() + 0.5, this.getZ() + 0.5, this.random.nextFloat() / 2.0F, 5.0E-5,
                        this.random.nextFloat() / 2.0F);
            }
        }
    }

    private void playFlap() {
        if (this.kind().id.equals("colelytra")) {
            SoundEvent whir = MysticalCreatures.sound("mounts.wing_whir");
            if (whir != null) this.playSound(whir, this.getSoundVolume() * 1.5F * 0.333F, 1.0F);
        } else {
            this.playSound(SoundEvents.ENDER_DRAGON_FLAP, this.getSoundVolume() * 0.5F, 1.4F);
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        switch (event) {
            case 6 -> this.particles(ParticleTypes.SMOKE);
            case 7, 18 -> this.particles(ParticleTypes.HEART);
            case 8 -> this.particles(ParticleTypes.HAPPY_VILLAGER);
            default -> super.handleEntityEvent(event);
        }
    }

    private void particles(ParticleOptions particle) {
        for (int i = 0; i < 7; i++) {
            this.level().addParticle(particle, this.getRandomX(1.0), this.getRandomY() + 0.5, this.getRandomZ(1.0),
                    this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02);
        }
    }

    // ---------------------------------------------------------------- amor e filhotes

    public void setInLove(@Nullable Player player) {
        this.inLove = 600;
        this.loveCause = player != null ? player.getUUID() : null;
        this.level().broadcastEntityEvent(this, (byte) 18);
    }

    /** Pode reproduzir: domada, adulta, com a vida cheia, no amor e sem ninguém montado. */
    public boolean canMate() {
        return !this.isVehicle() && !this.isPassenger() && this.isTame() && !this.isBaby() && this.getHealth() >= this.getMaxHealth() && this.isInLove();
    }

    /** Nasce o filhote: domado pelo mesmo dono, sem baú, com a textura de um dos pais (ou sorteada, 25%) e XP para quem deu o amor. */
    public void breedWith(ServerLevel level, MountCreature other) {
        if (!(this.getType().create(level, EntitySpawnReason.BREEDING) instanceof MountCreature child)) return;
        child.snapTo(this.getX(), this.getY(), this.getZ(), 0.0F, 0.0F);
        child.setAge(BABY_AGE);
        child.randomizeAttributes();
        // o filhote fica entre os pais nos atributos, como o cavalo
        for (var attribute : List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            AttributeInstance mine = this.getAttribute(attribute), theirs = other.getAttribute(attribute), childs = child.getAttribute(attribute);
            if (mine != null && theirs != null && childs != null) {
                childs.setBaseValue((mine.getBaseValue() + theirs.getBaseValue() + childs.getBaseValue()) / 3.0);
            }
        }
        child.setHealth(child.getMaxHealth());
        if (this.kind().id.equals("colelytra")) {
            child.setVariant(colelytraChildColor(this, other, this.random));
            child.setSpecial(childPattern(this.special(), other.special(), DyeColor.byId(child.getVariant()), this.random));
        } else {
            child.setVariant(this.random.nextFloat() < 0.25F ? this.kind().pickVariant(this.random) : (this.random.nextBoolean() ? this : other).getVariant());
        }
        child.setOwnerReference(this.getOwnerReference());
        child.setPersistenceRequired();
        child.setChest(false);
        child.setHome(this.position());
        level.addFreshEntityWithPassengers(child);
        this.inLove = other.inLove = 0;
        Player player = this.loveCause != null ? level.getPlayerByUUID(this.loveCause) : null;
        if (player instanceof ServerPlayer serverPlayer) serverPlayer.awardStat(net.minecraft.stats.Stats.ANIMALS_BRED);
        level.broadcastEntityEvent(this, (byte) 18);
        if (level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_DROPS)) {
            level.addFreshEntity(new ExperienceOrb(level, this.getX(), this.getY(), this.getZ(), this.random.nextInt(7) + 1));
        }
    }

    // ---------------------------------------------------------------- a colelytra

    /** A cor de corante que este item faz (o corante ou um ingrediente dele, como a flor), ou null. */
    public static @Nullable DyeColor dyeOf(ItemStack stack) {
        DyeColor dye = stack.get(DataComponents.DYE);
        if (dye != null) return dye;
        return DYE_SOURCES.get(stack.getItem());
    }

    /** Os ingredientes de corante do jogo (as receitas de um item só), sem ler as receitas. */
    private static final java.util.Map<net.minecraft.world.item.Item, DyeColor> DYE_SOURCES = java.util.Map.ofEntries(
            java.util.Map.entry(Items.DANDELION, DyeColor.YELLOW), java.util.Map.entry(Items.SUNFLOWER, DyeColor.YELLOW),
            java.util.Map.entry(Items.WILDFLOWERS, DyeColor.YELLOW), java.util.Map.entry(Items.POPPY, DyeColor.RED),
            java.util.Map.entry(Items.RED_TULIP, DyeColor.RED), java.util.Map.entry(Items.ROSE_BUSH, DyeColor.RED),
            java.util.Map.entry(Items.BEETROOT, DyeColor.RED), java.util.Map.entry(Items.BLUE_ORCHID, DyeColor.LIGHT_BLUE),
            java.util.Map.entry(Items.ALLIUM, DyeColor.MAGENTA), java.util.Map.entry(Items.LILAC, DyeColor.MAGENTA),
            java.util.Map.entry(Items.AZURE_BLUET, DyeColor.LIGHT_GRAY), java.util.Map.entry(Items.OXEYE_DAISY, DyeColor.LIGHT_GRAY),
            java.util.Map.entry(Items.WHITE_TULIP, DyeColor.LIGHT_GRAY), java.util.Map.entry(Items.ORANGE_TULIP, DyeColor.ORANGE),
            java.util.Map.entry(Items.TORCHFLOWER, DyeColor.ORANGE), java.util.Map.entry(Items.PINK_TULIP, DyeColor.PINK),
            java.util.Map.entry(Items.PEONY, DyeColor.PINK), java.util.Map.entry(Items.PINK_PETALS, DyeColor.PINK),
            java.util.Map.entry(Items.CORNFLOWER, DyeColor.BLUE), java.util.Map.entry(Items.LAPIS_LAZULI, DyeColor.BLUE),
            java.util.Map.entry(Items.LILY_OF_THE_VALLEY, DyeColor.WHITE), java.util.Map.entry(Items.BONE_MEAL, DyeColor.WHITE),
            java.util.Map.entry(Items.WITHER_ROSE, DyeColor.BLACK), java.util.Map.entry(Items.INK_SAC, DyeColor.BLACK),
            java.util.Map.entry(Items.COCOA_BEANS, DyeColor.BROWN), java.util.Map.entry(Items.CACTUS, DyeColor.GREEN),
            java.util.Map.entry(Items.SEA_PICKLE, DyeColor.LIME), java.util.Map.entry(Items.PITCHER_PLANT, DyeColor.CYAN),
            java.util.Map.entry(Items.OPEN_EYEBLOSSOM, DyeColor.ORANGE), java.util.Map.entry(Items.CLOSED_EYEBLOSSOM, DyeColor.GRAY));

    /** As misturas de corante do original (azul e branco dão azul-claro...); null quando não há. */
    public static @Nullable DyeColor blend(@Nullable DyeColor a, @Nullable DyeColor b) {
        if (a == null || b == null) return null;
        DyeColor[][] mixes = {
                {DyeColor.BLUE, DyeColor.WHITE, DyeColor.LIGHT_BLUE}, {DyeColor.GRAY, DyeColor.WHITE, DyeColor.LIGHT_GRAY},
                {DyeColor.GREEN, DyeColor.WHITE, DyeColor.LIME}, {DyeColor.PURPLE, DyeColor.PINK, DyeColor.MAGENTA},
                {DyeColor.RED, DyeColor.YELLOW, DyeColor.ORANGE}, {DyeColor.RED, DyeColor.WHITE, DyeColor.PINK},
                {DyeColor.BLUE, DyeColor.GREEN, DyeColor.CYAN}, {DyeColor.CYAN, DyeColor.YELLOW, DyeColor.LIME},
                {DyeColor.BLUE, DyeColor.YELLOW, DyeColor.GREEN}, {DyeColor.BLACK, DyeColor.WHITE, DyeColor.GRAY},
                {DyeColor.RED, DyeColor.BLUE, DyeColor.PURPLE}};
        for (DyeColor[] mix : mixes) {
            if (a == mix[0] && b == mix[1] || a == mix[1] && b == mix[0]) return mix[2];
        }
        return null;
    }

    /** A cor do casco do filhote: a do corante que cada pai comeu, a mistura dos dois, a de um dos pais ou sorteada. */
    static int colelytraChildColor(MountCreature a, MountCreature b, net.minecraft.util.RandomSource random) {
        DyeColor colorA = DyeColor.byId(a.getVariant()), colorB = DyeColor.byId(b.getVariant());
        DyeColor dyeA = a.eatenDye != null ? a.eatenDye : colorA, dyeB = b.eatenDye != null ? b.eatenDye : colorB;
        DyeColor mixed = blend(a.eatenDye, b.eatenDye);
        DyeColor mixA = mixed != null ? mixed : colorA, mixB = mixed != null ? mixed : colorB;
        DyeColor[] options = {dyeA, dyeA, dyeB, dyeB, mixA, mixA, mixB, mixB, colorA, colorB, WILD_COLELYTRA[random.nextInt(WILD_COLELYTRA.length)]};
        return options[random.nextInt(options.length)].getId();
    }

    /** As três camadas da colelytra selvagem, no número do original: cor + 10 × padrão, por camada (base, meio, topo). */
    static int randomPattern(net.minecraft.util.RandomSource random, DyeColor shell) {
        int shellIndex = java.util.Arrays.asList(PATTERN_COLORS).indexOf(shell.getName());
        if (shellIndex < 0) shellIndex = 0;
        int[] bicolor = {random.nextInt(PATTERN_COLORS.length), shellIndex};
        int base = bicolor[random.nextInt(2)], mid = bicolor[random.nextInt(2)], top = bicolor[random.nextInt(2)];
        int basePattern = random.nextInt(PATTERNS.length), midPattern = random.nextInt(PATTERNS.length), topPattern = random.nextInt(PATTERNS.length);
        if (topPattern == 9) topPattern = random.nextInt(PATTERNS.length - 1);
        if (top == shellIndex && (topPattern == midPattern || topPattern == basePattern)) top = bicolor[0] == top ? bicolor[1] : bicolor[0];
        if (shellIndex == base && shellIndex == mid && shellIndex == top) top = (shellIndex + random.nextInt(PATTERN_COLORS.length - 2) + 1) % PATTERN_COLORS.length;
        return base + 10 * basePattern + 100 * mid + 1000 * midPattern + 10000 * top + 100000 * topPattern;
    }

    /** O padrão do filhote: cada parte de um dos pais, com 25% de sortear as cores e cada padrão de novo. */
    static int childPattern(int a, int b, DyeColor shell, net.minecraft.util.RandomSource random) {
        int[] colors = new int[3], patterns = new int[3];
        for (int layer = 0; layer < 3; layer++) {
            colors[layer] = layerColor(random.nextBoolean() ? a : b, layer);
            patterns[layer] = layerPattern(random.nextBoolean() ? a : b, layer);
        }
        if (random.nextDouble() < 0.25) {
            int shellIndex = Math.max(0, java.util.Arrays.asList(PATTERN_COLORS).indexOf(shell.getName()));
            int[] bicolor = {random.nextInt(PATTERN_COLORS.length), shellIndex};
            for (int layer = 0; layer < 3; layer++) colors[layer] = bicolor[random.nextInt(2)];
        }
        for (int layer = 0; layer < 3; layer++) {
            if (random.nextDouble() < 0.25) patterns[layer] = random.nextInt(PATTERNS.length);
        }
        return colors[0] + 10 * patterns[0] + 100 * colors[1] + 1000 * patterns[1] + 10000 * colors[2] + 100000 * patterns[2];
    }

    /** A cor (0 preto, 1 creme, 2 vermelho) da camada 0 (base), 1 (meio) ou 2 (topo). */
    public static int layerColor(int special, int layer) {
        return special / (int) Math.pow(100, layer) % 10;
    }

    /** O padrão da camada; 9 = nenhum. */
    public static int layerPattern(int special, int layer) {
        return special / ((int) Math.pow(100, layer) * 10) % 10;
    }

    // ---------------------------------------------------------------- sons

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (this.isAggressive()) {
            SoundEvent angry = MysticalCreatures.sound(this.kind(), "angry");
            if (angry != null) return angry;
        }
        return super.getAmbientSound();
    }

    /** Os sons do original saem a 25% (o grifo e a geckotoa a 12,5%, a archelon a 19%; a colelytra 25% mais alto). */
    @Override
    protected float getSoundVolume() {
        float volume = 0.25F * this.mount().volume;
        return this.kind().id.equals("colelytra") ? volume * 1.25F : volume;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        // no original são animais: não somem
        return false;
    }

    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return false;
    }
}
