package net.mysticalcreatures.entity.ice;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.IceItems;
import net.mysticalcreatures.item.IceTags;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * O dragão do Ice and Fire, de fogo, de gelo ou de raio ({@link Element}). Cresce um pouco por dia, da altura de um gato até a de uma
 * casa, e com a idade vêm a vida, a força, o alcance do sopro e o direito de quebrar o que está no caminho. O selvagem guarda o covil
 * e caça; o que saiu do ovo é de quem o chocou. Morto, fica no chão até ser esfolado.
 */
public final class Dragon extends IceMount implements BodyPart.Body {
    /** Os golpes de quem está no chão e os de quem está no ar, sorteados a cada vez. */
    enum Ground { FIRE, BITE, TAIL_WHIP, SHAKE_PREY, WING_BLAST }

    enum Air { SCORCH_STREAM, HOVER_BLAST, TACKLE }

    public static final int DAY = 24000;
    /** A última idade em que ele ainda cresce, em dias. */
    public static final int GROWN = 125;
    private static final EntityDataAccessor<Integer> DAYS = SynchedEntityData.defineId(Dragon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HUNGER = SynchedEntityData.defineId(Dragon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GEAR = SynchedEntityData.defineId(Dragon.class, EntityDataSerializers.INT);
    /** Quanto do corpo morto já foi tirado. */
    private static final EntityDataAccessor<Integer> DECAY = SynchedEntityData.defineId(Dragon.class, EntityDataSerializers.INT);
    /** Onde o sopro acaba. */
    private static final EntityDataAccessor<Vector3fc> BURN = SynchedEntityData.defineId(Dragon.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<ItemStack> BANNER = SynchedEntityData.defineId(Dragon.class, EntityDataSerializers.ITEM_STACK);
    private static final Vector3fc NOWHERE = new Vector3f(0.0F, -10000.0F, 0.0F);
    private static final int ASLEEP = OWN << 10, BREATHING = OWN << 11, TACKLING = OWN << 12, CORPSE = OWN << 13, SWIMMING = OWN << 14, STEADY = OWN << 15;
    private static final TagKey<EntityType<?>> PREY = prey("dragon_targets"), WATER_PREY = prey("ice_dragon_targets"), VILLAGERS = prey("dragon_villagers");
    /** O tamanho em que cada uma das cinco fases começa e acaba. */
    private static final float[] SIZES = {1.0F, 3.0F, 7.0F, 12.5F, 20.0F, 30.0F};
    private static final int[] XP = {5, 20, 150, 300, 650};
    /** Cada pedaço do corpo: a distância do meio, o ângulo, a altura, a largura, a altura da caixa e quanto do golpe chega. */
    private static final float[][] PARTS = {
            {1.55F, 0.0F, 0.6F, 0.5F, 0.35F, 1.5F}, {0.85F, 0.0F, 0.7F, 0.5F, 0.2F, 1.0F},
            {1.0F, 90.0F, 0.5F, 0.85F, 0.3F, 0.5F}, {1.4F, 100.0F, 0.3F, 0.85F, 0.2F, 0.5F}, {1.0F, -90.0F, 0.5F, 0.85F, 0.3F, 0.5F}, {1.4F, -100.0F, 0.3F, 0.85F, 0.2F, 0.5F},
            {-0.75F, 0.0F, 0.6F, 0.35F, 0.35F, 1.0F}, {-1.15F, 0.0F, 0.45F, 0.35F, 0.35F, 1.0F}, {-1.5F, 0.0F, 0.35F, 0.35F, 0.35F, 1.0F}, {-1.95F, 0.0F, 0.25F, 0.45F, 0.3F, 1.5F}};
    /** As patas de trás e as da frente, a esquerda e a direita: quanto para a frente e para o lado, na medida do corpo. */
    private static final float[][] FEET = {{-0.05F, 0.2F}, {-0.05F, -0.2F}, {0.65F, 1.45F}, {0.65F, -1.45F}};
    /** Onde a boca está quando ele agarra a caça e a sacode: o tick, a frente, a altura e o lado, na medida do corpo. */
    private static final float[][] MOUTH = {{0.0F, 1.55F, 0.7F, 0.0F}, {15.0F, 1.4F, 1.05F, 0.0F}, {25.0F, 1.6F, 0.75F, 0.0F}, {35.0F, 1.45F, 0.75F, 0.45F}, {45.0F, 1.45F, 0.75F, -0.45F}, {55.0F, 1.45F, 0.75F, 0.45F}, {65.0F, 1.55F, 0.7F, 0.0F}};

    final DragonFlight flight = new DragonFlight(this);
    private final BodyPart[] parts = new BodyPart[PARTS.length];
    private final Sway tailSway = new Sway(), turnSway = new Sway(), rollSway = new Sway();
    private final float[] legs = new float[4], legsO = new float[4];
    private int lived, breath, burn, breathStop, flyTicks, hoverTicks, tackleTicks, stillTicks, breakCooldown, leap;
    private int walkCycle, flapCycle, swimCycle, swam;
    private long calmSince;
    private float pitch, pitchO, glide;
    private boolean ageless, roosting, overAir, groundFight = true;
    private Ground ground = Ground.BITE;
    Air air = Air.TACKLE;

    public Dragon(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        if (this.element() == Element.FIRE) {
            this.setPathfindingMalus(PathType.FIRE, 0.0F);
            this.setPathfindingMalus(PathType.LAVA, 8.0F);
        }
        this.randomize();
        this.reshape();
        this.setHealth(this.getMaxHealth());
    }

    /** Aldeão foge de qualquer dragão; animal, só não o que tem dono. */
    @Override
    boolean scares(net.minecraft.world.entity.PathfinderMob other) {
        return !this.isCorpse() && (other.is(VILLAGERS) || fairGame(other));
    }

    private static TagKey<EntityType<?>> prey(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DAYS, 0);
        builder.define(HUNGER, 50);
        builder.define(GEAR, 0);
        builder.define(DECAY, 0);
        builder.define(BURN, NOWHERE);
        builder.define(BANNER, ItemStack.EMPTY);
    }

    @Override
    protected void registerGoals() {
        DragonGoals.add(this, this.goalSelector, this.targetSelector);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new DragonGoals.Way(this, level);
    }

    public Element element() {
        return Element.of(this.kind().ice);
    }

    // ---------------------------------------------------------------- idade e tamanho

    public int days() {
        return this.entityData.get(DAYS);
    }

    public static int stageAt(int days) {
        return days >= 100 ? 5 : days >= 75 ? 4 : days >= 50 ? 3 : days >= 25 ? 2 : 1;
    }

    /** A medida do original: um filhote tem 1, um ancião tem 30; o modelo tem 3. */
    public static float sizeAt(int days) {
        int stage = stageAt(days);
        float step = (SIZES[stage] - SIZES[stage - 1]) / 25.0F;
        return SIZES[stage - 1] + step * (days > GROWN ? 25 : stage > 1 ? days - 25 * (stage - 1) : days);
    }

    /** Filhote, criança, jovem, adulto e ancião: de 1 a 5. */
    public int stage() {
        return stageAt(this.days());
    }

    public float size() {
        return sizeAt(this.days());
    }

    @Override
    public boolean isBaby() {
        return this.stage() == 1;
    }

    public boolean isAdult() {
        return this.stage() > 3;
    }

    /** Muda a idade de uma vez, em dias. */
    public void setDays(int days) {
        this.live(days * DAY);
        this.reshape();
    }

    private void live(int ticks) {
        this.lived = Math.max(0, ticks);
        if (this.lived / DAY != this.days()) this.entityData.set(DAYS, this.lived / DAY);
    }

    /** Fica tantos dias mais velho, se ainda envelhece; a cada fase nova, solta faíscas de contente. */
    public void grow(int days) {
        if (this.ageless) return;
        this.live(this.lived + days * DAY);
        this.reshape();
        if (this.days() % 25 == 0 && this.level() instanceof ServerLevel level) this.cloud(level, ParticleTypes.HAPPY_VILLAGER, (int) (this.size() * 4.0F));
    }

    public boolean isAgeless() {
        return this.ageless;
    }

    /** O dragão dos covis e o que comeu a ração estragada não envelhecem mais. */
    public void setAgeless(boolean ageless) {
        this.ageless = ageless;
    }

    /** A vida, a força, o passo e a couraça de cada idade, e o que a armadura soma. */
    private void reshape() {
        int days = this.days();
        double age = Math.min(days, GROWN) / (double) GROWN;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.round(20.0 + 480.0 * age));
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.round(1.0 + 17.0 * age));
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.15 + 0.25 * age);
        double shield = 1.0;
        for (int piece = 0; piece < 4; piece++) {
            shield += switch (this.gear(piece)) {
                case 1 -> 2.0;
                case 2, 4 -> 3.0;
                case 3 -> 5.0;
                case 7 -> 1.5;
                case 0 -> 0.0;
                default -> 10.0;
            };
        }
        this.getAttribute(Attributes.ARMOR).setBaseValue(1.0 + 19.0 / GROWN * days + shield);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(Math.max(1.2, 1.2 + (Math.min(days, GROWN) - 25) * 1.8 / 100.0));
        // quem monta nele vê de mais longe
        this.getAttribute(Attributes.CAMERA_DISTANCE).setBaseValue(4.0 + this.size() * 0.45);
        this.refreshDimensions();
    }

    /** O dele sai do ovo de dragão e cresce pela idade em dias. */
    @Override
    protected boolean raisesYoung() {
        return false;
    }

    @Override
    public float getAgeScale() {
        return Math.min(this.size() * 0.35F, 7.0F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DAYS.equals(accessor)) this.refreshDimensions();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        data = super.finalizeSpawn(level, difficulty, reason, data);
        this.mark(FEMALE, this.random.nextBoolean());
        this.setDays(this.random.nextInt(80) + 1);
        this.setHunger(50);
        this.setHealth(this.getMaxHealth());
        return data;
    }

    /** Como nasce do ovo ou num covil: de tal cor, tal sexo e tantos dias. */
    public void born(int variant, boolean female, int days) {
        this.setVariant(variant);
        this.mark(FEMALE, female);
        this.setDays(days);
        this.setHunger(50);
        this.setHealth(this.getMaxHealth());
        this.setPersistenceRequired();
    }

    public boolean isFemale() {
        return this.marked(FEMALE);
    }

    // ---------------------------------------------------------------- fome

    public int hunger() {
        return this.entityData.get(HUNGER);
    }

    public void setHunger(int hunger) {
        this.entityData.set(HUNGER, Math.clamp(hunger, 0, 100));
    }

    /** Quanto este item mata da fome: carne, e para o de gelo também peixe. */
    public int foodIn(ItemStack stack) {
        if (!stack.is(IceTags.DRAGON_FOOD) && !(this.element() == Element.ICE && stack.is(IceTags.DRAGON_FISH))) return 0;
        var food = stack.get(net.minecraft.core.component.DataComponents.FOOD);
        return food == null ? 10 : Math.max(1, food.nutrition()) * 10;
    }

    private static int foodIn(LivingEntity prey) {
        return prey instanceof Player ? 15 : prey instanceof AgeableMob ? Math.round(prey.getBbWidth() * prey.getBbHeight() * 10.0F) : 0;
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity prey, DamageSource source) {
        this.setHunger(this.hunger() + foodIn(prey));
        return super.killedEntity(level, prey, source);
    }

    /** Come o que achou no chão. */
    void eat(ItemStack food) {
        this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
        int points = this.foodIn(food);
        this.setHunger(this.hunger() + points);
        this.heal(points);
        this.animate(MowzAnim.DRAGON_EAT);
    }

    // ---------------------------------------------------------------- marcas

    public boolean isAsleep() {
        return this.marked(ASLEEP);
    }

    public void setAsleep(boolean asleep) {
        this.mark(ASLEEP, asleep);
        if (asleep) this.navigation.stop();
    }

    public boolean isBreathing() {
        return this.marked(BREATHING);
    }

    private void setBreathing(boolean breathing) {
        this.mark(BREATHING, breathing);
        if (!breathing) this.entityData.set(BURN, NOWHERE);
    }

    public boolean isCorpse() {
        return this.marked(CORPSE);
    }

    public boolean isTackling() {
        return this.marked(TACKLING);
    }

    /** Voa sem ninguém no comando, ou nada (o de gelo): é o rumo do voo que o leva. */
    boolean usesWings() {
        return (this.isFlying() || this.swimsWell() && this.isInWater()) && this.rider() == null;
    }

    boolean swimsWell() {
        return this.element() == Element.ICE;
    }

    boolean isRoosting() {
        return this.roosting;
    }

    boolean isGoingToSit() {
        return this.isOrderedToSit() || this.isInSittingPose();
    }

    /** Em qual ombro do dono o filhote está: 0 = em nenhum, 1 e 2 = nos ombros, 3 = na cabeça. */
    public int perch() {
        return this.armor();
    }

    private void setPerch(int perch) {
        this.mark(ARMOR, (perch & 1) != 0);
        this.mark(ARMOR << 1, (perch & 2) != 0);
    }

    /** O sopro só sai depois de um segundo de fôlego. */
    private boolean isBlowing() {
        return this.isBreathing() && this.breath > 20;
    }

    /** O de raio dorme de dia; os outros, de noite. */
    private boolean isTimeToWake() {
        return this.level().isBrightOutside() != (this.element() == Element.LIGHTNING) || this.petMode() == ESCORT;
    }

    @Override
    public boolean canMove() {
        return !this.isGoingToSit() && !this.isAsleep() && this.rider() == null && this.perch() == 0 && !this.isCorpse() && this.lean(Lean.SLEEP) == 0.0F && this.anim() != MowzAnim.DRAGON_SHAKE_PREY;
    }

    @Override
    public boolean isInWater() {
        return super.isInWater() && this.getFluidHeight(FluidTags.WATER) > this.stage() / 2;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return this.swimsWell() || super.canBreatheUnderwater();
    }

    @Override
    public boolean isPushedByFluid() {
        return !this.swimsWell() && super.isPushedByFluid();
    }

    @Override
    public boolean isNoGravity() {
        return super.isNoGravity() || this.perch() != 0 || this.isVehicle() && (this.isFlying() || this.isHovering());
    }

    @Override
    public boolean canSprint() {
        return true;
    }

    // ---------------------------------------------------------------- inventário

    @Override
    protected int packSize() {
        return 5;
    }

    /** O estandarte e as quatro peças: cabeça, pescoço, corpo e cauda. */
    @Override
    public boolean fits(int slot, ItemStack stack) {
        return slot == 0 ? stack.is(net.minecraft.tags.ItemTags.BANNERS) : IceItems.dragonArmorPiece(stack) == slot - 1;
    }

    /** O metal desta peça, no número da textura dele; 0 = sem. */
    public int gear(int piece) {
        return this.entityData.get(GEAR) >> piece * 4 & 15;
    }

    public ItemStack banner() {
        return this.entityData.get(BANNER);
    }

    @Override
    protected void wear(ServerLevel level) {
        int gear = 0;
        for (int piece = 0; piece < 4; piece++) gear |= IceItems.dragonArmorTier(this.pack.getItem(piece + 1)) << piece * 4;
        this.entityData.set(GEAR, gear);
        this.entityData.set(BANNER, this.pack.getItem(0).copy());
        this.reshape();
    }

    // ---------------------------------------------------------------- mãos do dono

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isCorpse()) return this.skin(player, stack);
        if (stack.is(IceItems.STEWS.get(this.element())) && this.isAdult() && !this.isInLove()) {
            if (this.level() instanceof ServerLevel level) {
                this.setAge(0);
                this.munch(player, stack, 0.0F);
                this.fallInLove(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (!this.isOwnedBy(player) || stack.is(IceItems.DRAGON_HORN)) return super.mobInteract(player, hand);
        boolean sneaks = player.isShiftKeyDown();
        int food = this.foodIn(stack);
        boolean feeds = food > 0 && (this.hunger() < 100 || this.getHealth() < this.getMaxHealth());
        boolean ages = stack.is(IceItems.SICKLY_DRAGON_MEAL) && !this.ageless;
        if (!stack.isEmpty() && !feeds && !ages && !stack.is(IceItems.DRAGON_MEAL) && !stack.is(IceItems.DRAGON_STAFF)) return super.mobInteract(player, hand);
        if (this.level().isClientSide()) return InteractionResult.SUCCESS;
        if (stack.isEmpty()) {
            if (sneaks) this.openPack(player);
            else this.carryOrBeCarried(player);
        } else if (feeds) {
            this.setHunger(this.hunger() + food);
            this.munch(player, stack, food / 10);
        } else if (ages) {
            this.setHunger(this.hunger() + 20);
            this.munch(player, stack, this.getMaxHealth());
            this.playSound(SoundEvents.ZOMBIE_VILLAGER_CURE, 1.0F, this.getVoicePitch());
            this.setAgeless(true);
        } else if (stack.is(IceItems.DRAGON_MEAL)) {
            this.munch(player, stack, 0.0F);
            this.grow(1);
            this.setHunger(this.hunger() + 20);
            this.heal(Math.min(this.getHealth(), (int) (this.getMaxHealth() / 2.0F)));
        } else if (sneaks) {
            this.markHome(player);
        } else {
            this.command((this.petMode() + 1) % 3);
            this.tell(player, "dragon.command." + this.petMode());
            this.playSound(SoundEvents.ZOMBIE_INFECT, 1.0F, this.getVoicePitch());
        }
        return InteractionResult.SUCCESS;
    }

    /** O filhote sobe no ombro do dono; no jovem e no adulto é o dono que sobe. */
    private void carryOrBeCarried(Player player) {
        this.navigation.stop();
        if (this.isBaby()) {
            boolean[] taken = new boolean[4];
            for (Dragon other : this.level().getEntitiesOfClass(Dragon.class, player.getBoundingBox().inflate(6.0), other -> other != this && other.isOwnedBy(player))) taken[other.perch()] = true;
            for (int perch = 1; perch < 4; perch++) {
                if (taken[perch]) continue;
                this.setPerch(perch);
                this.land();
                this.setAsleep(false);
                return;
            }
        } else if (this.stage() > 2 && !player.isPassenger()) {
            player.setShiftKeyDown(false);
            if (player.startRiding(this)) this.setAsleep(false);
        }
    }

    @Override
    public void heedFlute(Player player) {
        if (this.isOwnedBy(player) && (this.isFlying() || this.isHovering())) this.land();
    }

    /** Fica no ombro, virado para onde o dono olha; ele se agacha ou plana, e o filhote desce. */
    private void ridePerch() {
        this.setDeltaMovement(Vec3.ZERO);
        LivingEntity owner = this.getOwner();
        if (!(owner instanceof Player player) || !player.isAlive() || player.isSpectator()) {
            if (!this.level().isClientSide()) this.setPerch(0);
            return;
        }
        int perch = this.perch();
        double radius = (perch == 3 ? -0.2 : 0.5) + (player.isFallFlying() ? 2.0 : 0.0), angle = Math.toRadians(player.yBodyRot) + (perch == 2 ? 2.035 : perch == 1 ? -2.035 : 0.0);
        this.setPos(player.getX() - Math.sin(angle) * radius, player.getY() + (player.isShiftKeyDown() ? 1.2 : 1.4) + (perch == 3 ? 0.4 : 0.0), player.getZ() + Math.cos(angle) * radius);
        this.setYRot(player.yHeadRot);
        this.yBodyRot = this.yHeadRot = player.yHeadRot;
        if (!this.level().isClientSide() && !player.isPassenger() && (player.isShiftKeyDown() || player.isFallFlying())) this.setPerch(0);
    }

    // ---------------------------------------------------------------- cruzamento

    @Override
    protected boolean pairsWith(IceMount other) {
        return other instanceof Dragon dragon && dragon.isFemale() != this.isFemale();
    }

    @Override
    protected double mateRange() {
        return 180.0;
    }

    @Override
    protected double mateReach() {
        return 35.0;
    }

    @Override
    protected int mateXp() {
        return this.random.nextInt(15) + 10;
    }

    /** A fêmea faz o ninho debaixo dela e põe o ovo no meio. */
    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        this.land();
        BlockPos nest = (this.isFemale() ? this : partner).blockPosition().below();
        for (BlockPos pos : BlockPos.betweenClosed(nest.offset(-1, 0, -1), nest.offset(1, 0, 1))) {
            BlockState there = level.getBlockState(pos);
            float hardness = there.getDestroySpeed(level, pos);
            if (hardness < 0.0F || hardness >= 5.0F || there.hasBlockEntity()) continue;
            level.setBlockAndUpdate(pos, pos.equals(nest) ? Blocks.DIRT_PATH.defaultBlockState() : IceBlocks.DRAGON_NEST.defaultBlockState());
        }
        DragonEgg.lay(level, Vec3.atBottomCenterOf(nest.above()), this.element().egg(this.random.nextInt(4)), this.getOwner() == null ? null : this.getOwner().getUUID());
    }

    // ---------------------------------------------------------------- morte

    @Override
    public boolean isAlive() {
        return this.isCorpse() ? !this.isRemoved() : super.isAlive();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.isCorpse() && super.canBeSeenAsEnemy();
    }

    public int decay() {
        return this.entityData.get(DECAY);
    }

    public void setDecay(int decay) {
        this.entityData.set(DECAY, decay);
    }

    /** Metade da carne já foi: só resta o esqueleto. */
    public boolean isSkeletal() {
        return this.isCorpse() && this.decay() >= this.days() / 5 / 2;
    }

    /** Já nasce morto, como os esqueletos que o mundo guarda. */
    public void layDead(int decay) {
        this.setHealth(0.0F);
        this.mark(CORPSE, true);
        this.setDecay(decay);
        this.leans.set(Lean.DEAD, 20.0F);
        this.setPersistenceRequired();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.isDeadOrDying()) return;
        this.mark(CORPSE, true);
        this.setBreathing(false);
        this.land();
        this.setAsleep(false);
        this.setPerch(0);
        this.ejectPassengers();
    }

    /** O corpo não some: fica até tirarem tudo dele. */
    @Override
    protected void tickDeath() {
        this.deathTime = 0;
        if (!(this.level() instanceof ServerLevel level)) return;
        this.mark(CORPSE, true);
        if (this.isVehicle()) this.ejectPassengers();
        if (this.decay() < this.days() / 5) return;
        double wide = this.getBbWidth() * 0.5;
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(0.5), this.getZ(), 40, wide, this.getBbHeight() * 0.3, wide, 0.02);
        level.sendParticles(this.element() == Element.FIRE ? ParticleTypes.FLAME : this.element() == Element.ICE ? ParticleTypes.SNOWFLAKE : ParticleTypes.RAIN, this.getX(), this.getY(0.5), this.getZ(), 10, wide, this.getBbHeight() * 0.3, wide, 0.02);
        this.remove(RemovalReason.KILLED);
    }

    /** Do dragão morto cai o que ele vestia e a experiência; o resto é tirado do corpo. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        this.dropEquipment(level);
        this.dropExperience(level, source.getEntity());
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return XP[this.stage() - 1];
    }

    @Override
    public void kill(ServerLevel level) {
        if (this.isCorpse()) this.remove(RemovalReason.KILLED);
        else super.kill(level);
    }

    /** O vidro leva sangue enquanto há carne; a mão vazia tira escama, carne e osso, o coração no meio do caminho e a caveira no fim. */
    private InteractionResult skin(Player player, ItemStack stack) {
        int last = Math.min(this.days() / 5, 25), decay = this.decay();
        if (decay >= last || !player.mayBuild()) return InteractionResult.PASS;
        boolean bottle = stack.is(Items.GLASS_BOTTLE) && decay < last / 2;
        if (!bottle && !stack.isEmpty()) return InteractionResult.PASS;
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Element element = this.element();
        if (bottle) {
            stack.consume(1, player);
            player.getInventory().placeItemBackInInventory(new ItemStack(IceItems.BLOOD.get(element)), net.minecraft.util.Prediction.SERVER_ONLY);
        } else if (decay >= last - 1) {
            this.spawnAtLocation(level, IceItems.skull(element, this.days()), 1.0F);
            this.setDecay(this.days() / 5);
        } else if (decay == last / 2 - 1) {
            this.spawnAtLocation(level, new ItemStack(IceItems.HEARTS.get(element)), 1.0F);
            if (this.isFemale() && this.stage() > 3) this.spawnAtLocation(level, new ItemStack(IceItems.DRAGON_EGGS.get(element.egg(this.random.nextInt(4)))), 1.0F);
        } else {
            boolean bones = this.isSkeletal();
            String table = bones ? "dragon/skeleton" : "dragon/" + element.colors.get(this.getVariant() & 3) + (this.isFemale() ? "_female" : "_male");
            this.dropFromLootTable(level, this.damageSources().playerAttack(player), true, ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/" + table)));
            this.playSound(bones ? SoundEvents.SKELETON_STEP : SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0F, 1.0F);
        }
        this.setDecay(Math.max(this.decay(), decay + 1));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        BodyPart.detach(this.parts);
    }

    // ---------------------------------------------------------------- dor

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isCorpse() || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FALLING_BLOCK)) return false;
        if (this.perch() != 0 && (source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE) || source.getEntity() != null && source.getEntity() == this.getOwner())) return false;
        if (source.getEntity() != null && this.hasPassenger(source.getEntity())) return false;
        if (source.getEntity() != null && this.random.nextInt(4) == 0) this.roar(level);
        if (damage > 0.0F && this.isAsleep()) {
            this.setAsleep(false);
            if (!this.isTame() && source.getEntity() instanceof Player player && huntable(player)) this.setTarget(player);
        }
        return super.hurtServer(level, source, damage);
    }

    /** O raio cura e fortalece o dragão de raio. */
    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
        if (this.element() != Element.LIGHTNING) {
            super.thunderHit(level, bolt);
            return;
        }
        this.heal(15.0F);
        this.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20));
        this.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20));
    }

    /** O rugido: quem ouve de perto fraqueja, e os do dono se animam. */
    void roar(ServerLevel level) {
        if (this.isCorpse()) return;
        boolean epic = this.random.nextBoolean();
        MowzAnim anim = epic ? MowzAnim.DRAGON_EPIC_ROAR : MowzAnim.DRAGON_ROAR;
        if (this.anim() != anim) {
            this.animate(anim);
            this.cry(this.voice("roar"), epic ? 4.0F + Math.max(0, this.stage() - 2) : 3.0F + Math.max(0, this.stage() - 3), this.getVoicePitch() * (epic ? 0.7F : 1.0F));
        }
        if (this.stage() <= 3) return;
        int reach = (this.stage() - 3) * 30, ticks = (epic ? 50 : 30) * reach;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(reach), other -> other != this && other.isAlive() && !(other instanceof Dragon dragon && dragon.stage() >= this.stage()))) {
            other.addEffect(new MobEffectInstance(this.isAlliedTo(other) && this.isTame() ? MobEffects.STRENGTH : MobEffects.WEAKNESS, ticks));
        }
    }

    // ---------------------------------------------------------------- o corpo, dos dois lados

    private void toward(Lean lean, boolean on, float up, float down, float top) {
        this.leans.toward(lean, on, on ? up : down, top);
    }

    @Override
    protected void tickBody() {
        if (this.perch() != 0) this.ridePerch();
        this.overAir = this.isOverAir();
        boolean corpse = this.isCorpse(), flying = this.isFlying(), hovering = this.isHovering(), asleep = this.isAsleep() && !hovering && !flying, sitting = this.isInSittingPose() && !corpse && !asleep;
        if (this.isBreathing()) {
            this.breath++;
            if (this.burn < 40) this.burn++;
        } else {
            this.breath = this.burn = 0;
        }
        if (this.tickCount < 2) {
            // quem chega já o vê como ele está
            if (sitting) this.leans.set(Lean.SIT, 20.0F);
            if (asleep) this.leans.set(Lean.SLEEP, 20.0F);
            if (corpse) this.leans.set(Lean.DEAD, 20.0F);
            if (flying) this.leans.set(Lean.FLY, 20.0F);
        }
        this.toward(Lean.FLY, flying, 0.5F, 2.0F, 20.0F);
        this.toward(Lean.SLEEP, asleep, 0.5F, 0.5F, 20.0F);
        this.toward(Lean.SIT, sitting, 0.5F, 0.5F, 20.0F);
        this.toward(Lean.BREATH, this.isBreathing(), 0.5F, 0.5F, 10.0F);
        this.toward(Lean.HOVER, hovering || flying && this.marked(STEADY), 0.5F, 2.0F, 20.0F);
        this.toward(Lean.TACKLE, this.isTackling() && this.overAir, 0.5F, 1.5F, 5.0F);
        this.toward(Lean.DEAD, corpse, 0.5F, 0.5F, 20.0F);
        this.toward(Lean.RIDE, this.perch() != 0, 0.5F, 0.5F, 20.0F);
        this.toward(Lean.SWIM, this.swimsWell() && this.isInWater(), 0.5F, 0.5F, 20.0F);
        this.pitchO = this.pitch;
        if (corpse) this.pitch = Nudge.to(this.pitch, 0.0F, 5.0F);
        else this.tip((float) (this.yo - this.getY()));
        if (this.level() instanceof ServerLevel level) {
            if (!corpse && this.perch() == 0 && !this.isBaby() && this.tickCount % 20 == 1) BodyPart.attach(level, this, this.parts);
            else if (corpse || this.perch() != 0) BodyPart.detach(this.parts);
        } else {
            this.tickLook(corpse);
        }
    }

    /** O corpo embica conforme sobe ou desce, e volta aos poucos. */
    private void tip(float drop) {
        if (!this.overAir || this.perch() != 0) {
            this.pitch = Math.abs(this.pitch) < 1.0F ? 0.0F : this.pitch / 1.5F;
            return;
        }
        if (!this.isHovering()) this.pitch += drop * 10.0F;
        this.pitch = Math.clamp(this.pitch, -60.0F, 40.0F);
        Vec3 way = this.getDeltaMovement();
        float pace = (float) ((Math.abs(way.x) + Math.abs(way.z)) * 6.0);
        if (Math.abs(this.pitch) > 2.0F) {
            this.pitch -= Math.signum(this.pitch) * pace * Math.abs(this.pitch) / 90.0F;
            if (Math.abs(this.pitch) > 2.0F) this.pitch -= Math.signum(this.pitch);
        }
        if (!this.level().isClientSide() && this.rider() == null && this.pitch < -45.0F && pace < 3.0F && this.isFlying() && !this.isHovering()) this.setHovering(true);
    }

    /** Só o cliente: os ciclos do andar, do voo e do nado, o balanço nas curvas, as patas no desnível e o sopro. */
    private void tickLook(boolean corpse) {
        this.walkCycle = this.walkCycle < 39 ? this.walkCycle + 1 : 0;
        this.flapCycle = corpse || this.flapCycle >= 58 ? 0 : this.flapCycle + 2;
        this.swimCycle = corpse || this.swimCycle >= 48 ? 0 : this.swimCycle + 2;
        if (corpse) return;
        if (this.flapCycle == 2 && (this.isFlying() || this.isHovering()) && !this.isSilent()) {
            SoundEvent flap = iceSound("dragon_flight");
            if (flap != null) this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), flap, this.getSoundSource(), 4.0F, this.getVoicePitch(), false);
        }
        this.turnSway.turn(this.yBodyRotO, this.yBodyRot, 50.0F, 0, 4.0F, 1.0F, false);
        this.tailSway.turn(this.yBodyRotO, this.yBodyRot, 90.0F, 20, 5.0F, 1.0F, false);
        if (!this.onGround()) this.rollSway.turn(this.yBodyRotO, this.yBodyRot, 55.0F, 1, 2.0F, 0.5F, true);
        double yaw = Math.toRadians(this.yBodyRot), scale = this.size() / 3.0;
        for (int i = 0; i < 4; i++) {
            this.legsO[i] = this.legs[i];
            double front = FEET[i][0] * scale, side = FEET[i][1] * scale;
            this.legs[i] = this.settle(this.getX() - Math.sin(yaw) * front + Math.cos(yaw) * side, this.getZ() + Math.cos(yaw) * front + Math.sin(yaw) * side, this.legs[i], (float) scale);
        }
        if (this.isBlowing() && this.element() != Element.LIGHTNING) this.showBreath();
    }

    /** Quanto a pata desce até o chão de verdade, no máximo a altura do corpo. */
    private float settle(double x, double z, float height, float scale) {
        BlockPos pos = BlockPos.containing(x, this.getY() + 0.001, z);
        double part = this.getY() - Math.floor(this.getY());
        float gap = this.gap(pos);
        gap = 1.0F - gap < 0.001F ? this.gap(pos.below()) + (float) part : (float) (gap - (1.0 - part));
        gap = Math.min(gap, scale);
        if (this.onGround() && height <= gap) return Math.min(height + 0.25F, gap);
        return height > 0.0F ? Math.max(height - 0.25F, gap) : height;
    }

    private float gap(BlockPos pos) {
        var shape = this.level().getBlockState(pos).getCollisionShape(this.level(), pos);
        return shape.isEmpty() ? 1.0F : 1.0F - Math.min((float) shape.max(net.minecraft.core.Direction.Axis.Y), 1.0F);
    }

    // ---------------------------------------------------------------- pedaços do corpo

    @Override
    public int partCount() {
        return PARTS.length;
    }

    @Override
    public Vec3 partAt(int index) {
        float[] part = PARTS[index];
        double scale = this.size() / 3.0, angle = Math.toRadians(this.yBodyRot + part[1]);
        return new Vec3(this.getX() - Math.sin(angle) * part[0] * scale, this.getY() + part[2] * scale, this.getZ() + Math.cos(angle) * part[0] * scale);
    }

    @Override
    public EntityDimensions partSize(int index) {
        float scale = this.size() / 3.0F;
        return EntityDimensions.scalable(PARTS[index][3] * scale, PARTS[index][4] * scale);
    }

    @Override
    public float partShare(int index) {
        return PARTS[index][5];
    }

    /** De onde sai o sopro. */
    public Vec3 headPosition() {
        float size = this.size(), hover = this.lean(Lean.HOVER) * 0.03F, fly = this.lean(Lean.FLY) * 0.01F, pitch = -this.pitch;
        int tick = this.animTick() < 10 ? this.animTick() : this.animTick() > 50 ? 60 - this.animTick() : 10;
        float epic = this.anim() == MowzAnim.DRAGON_EPIC_ROAR ? tick * 0.1F : 0.0F;
        float lift = 0.0F, reach = 0.0F, back = 0.0F;
        if (this.isFlying() || this.isHovering()) {
            float steep = Math.abs(pitch) / 90.0F;
            lift = (float) Math.sin(Math.toRadians(pitch)) * 2.1F * steep;
            lift *= lift > 0.0F ? 1.5F - lift * 0.5F : 1.3F - lift * 0.1F;
            reach = pitch >= 0.0F ? 0.6F * steep : 1.2F;
            back = (pitch >= 0.0F ? 0.95F : 0.3F) * steep;
        }
        double front = 1.7 * size * 0.3 * (1.0 + fly + hover) + size * (0.3 * Math.sin(Math.toRadians(pitch + 90.0F)) * reach - back - hover * 0.45), yaw = Math.toRadians(this.getYRot());
        double up = (0.7 + this.lean(Lean.SIT) * 0.015 + hover - this.lean(Lean.DEAD) * 0.02 + epic - this.lean(Lean.SLEEP) * 0.025 + fly + lift) * size * 0.3;
        return new Vec3(this.getX() - Math.sin(yaw) * front, this.getY() + up, this.getZ() + Math.cos(yaw) * front);
    }

    // ---------------------------------------------------------------- a cabeça do dragão

    /** Livre para levantar voo: três blocos de céu acima, no chão ou na água. */
    boolean mayTakeOff() {
        if (this.isGoingToSit() || this.isVehicle() || this.isBaby() || !this.canMove()) return false;
        if (this.isInWater()) return !this.swimsWell();
        if (!this.onGround()) return false;
        BlockPos top = BlockPos.containing(this.getX(), this.getBoundingBox().maxY, this.getZ());
        for (int up = 1; up < 4; up++) {
            if (!this.level().isEmptyBlock(top.above(up))) return false;
        }
        return true;
    }

    void takeOff() {
        this.setHovering(true);
        this.setAsleep(false);
        this.flyTicks = this.hoverTicks = 0;
    }

    void land() {
        this.setFlying(false);
        this.setHovering(false);
    }

    private boolean wantsToLand() {
        return this.flyTicks > 6000 || this.rider() != null && this.pressed(KEY_DOWN) || this.flyTicks > 40 && this.lean(Lean.FLY) == 0.0F;
    }

    int flyTicks() {
        return this.flyTicks;
    }

    void keepFlying() {
        this.flyTicks = 0;
    }

    private void randomize() {
        this.air = Air.values()[this.random.nextInt(Air.values().length)];
        this.ground = Ground.values()[this.random.nextInt(Ground.values().length)];
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        if (this.flight != null) this.flight.hunt(this.getTarget());
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.perch() != 0) {
            this.setTarget(null);
            this.live(level);
            return;
        }
        Player rider = this.rider();
        if (rider != null) this.obey(level, rider);
        this.rest(level);
        this.stillTicks = this.blockPosition().distToCenterSqr(this.xo, this.yo, this.zo) <= 1.0 ? this.stillTicks + 1 : 0;
        if (this.random.nextInt(500) == 0 && !this.isAsleep()) this.roar(level);
        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || !target.canBeSeenAsEnemy() || !this.canMove() && !this.isVehicle())) {
            this.setTarget(null);
            this.calmSince = level.getGameTime();
            target = null;
        }
        if (!this.canMove() && rider == null) this.navigation.stop();
        this.tickWings(level, rider, target);
        this.live(level);
        this.tickFight(level, rider);
        if (this.usesWings()) this.flight.steer();
        if (!this.isTame() && this.isStuck()) {
            this.breakBlocks(level);
            this.stillTicks = 0;
        }
        this.moveControl = this.flight.control(this.moveControl, rider == null && (this.usesWings() || this.isHovering()));
    }

    /** Os dias passam e a fome aperta. */
    private void live(ServerLevel level) {
        if (!this.ageless) {
            this.live(this.lived + 1);
            if (this.lived % DAY == 0) this.grow(0);
        }
        if (this.tickCount % 3000 == 0 && this.hunger() > 0) this.setHunger(this.hunger() - 1);
    }

    /** Dorme quando é hora, longe de casa procura o caminho dela, e acorda com o dia, com a caça ou com quem chega perto demais. */
    private void rest(ServerLevel level) {
        Vec3 home = this.home();
        boolean tired = !this.isAsleep() && !this.isTimeToWake() && !this.isVehicle() && this.petMode() != ESCORT;
        this.roosting = tired && home != null && this.petMode() == WANDER && this.distanceToSqr(home) > this.getBbWidth() * 10.0F && this.getLastHurtByMob() == null;
        if (tired && !this.roosting && level.getGameTime() - this.calmSince >= 20 && this.onGround() && !this.isInWater() && !this.isFlying() && !this.isHovering() && this.getTarget() == null) this.setAsleep(true);
        if (!this.isAsleep()) return;
        this.navigation.stop();
        if (!this.isTame()) {
            Player near = level.getNearestPlayer(this, this.getBoundingBox().getSize() * 3.0);
            if (near != null && huntable(near)) this.setTarget(near);
        }
        if (this.isFlying() || this.isHovering() || this.isInWater() || this.isVehicle() || this.getTarget() != null || this.isTimeToWake() && (this.isTame() || level.canSeeSky(this.blockPosition()))) this.setAsleep(false);
    }

    private void tickWings(ServerLevel level, @Nullable Player rider, @Nullable LivingEntity target) {
        boolean wet = this.isInWater();
        if (rider == null && this.isTackling() && !this.isFlying() && this.onGround() && ++this.tackleTicks >= 40) {
            this.tackleTicks = 0;
            this.mark(TACKLING, false);
        }
        if (this.isFlying() && target != null) {
            if (this.air == Air.TACKLE) this.mark(TACKLING, true);
            if (this.isTackling() && this.getBoundingBox().inflate(1.0).intersects(target.getBoundingBox())) {
                this.groundFight = true;
                this.randomize();
                this.lash(level, target, this.stage() * 3);
                this.land();
            }
        }
        if (rider == null && this.isTackling() && (target == null || this.air != Air.TACKLE)) {
            this.mark(TACKLING, false);
            this.randomize();
        }
        this.mark(STEADY, this.isFlying() && this.air == Air.HOVER_BLAST && target != null && this.distanceTo(target) < 17.0F);
        if (rider == null && !this.overAir && !wet && this.wantsToLand()) this.land();
        if (this.isHovering()) {
            if (this.isFlying() && this.flyTicks > 40) this.setHovering(false);
            this.hoverTicks++;
        } else {
            this.hoverTicks = 0;
        }
        if (this.isHovering() && !this.isFlying()) {
            if (rider == null && this.wantsToLand() && !this.onGround() && !wet) {
                this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.25, 0.0));
            } else if (rider == null) {
                if (this.getY() <= DragonFlight.CEILING) this.setDeltaMovement(this.getDeltaMovement().add(0.0, wet ? 0.12 : 0.08, 0.0));
                if (this.hoverTicks > 40) {
                    this.setHovering(false);
                    this.setFlying(true);
                    this.hoverTicks = this.flyTicks = 0;
                }
            }
        }
        if (this.onGround() || wet) this.flyTicks = 0;
        if (this.isFlying()) this.flyTicks++;
        if (this.isAsleep()) this.land();
        boolean falling = this.getY() < level.getMinY();
        if (!this.isFlying() && !this.isHovering() && rider == null && (falling || this.mayTakeOff() && (this.random.nextInt(1500) == 0 || target != null && Math.abs(target.getY() - this.getY()) > 5.0 || wet || this.swimsWell() && this.isInLava()))) this.takeOff();
        if (this.swimsWell()) this.tickSwimming(target, rider);
        if (!this.isFlying()) return;
        if (target != null && this.getBoundingBox().inflate(1.5).intersects(target.getBoundingBox())) this.doHurtTarget(level, target);
        if (this.air == Air.TACKLE && (this.horizontalCollision || this.onGround())) {
            this.groundFight = true;
            if (rider == null) this.land();
        }
        if (this.groundFight) this.air = Air.TACKLE;
        if (this.air == Air.TACKLE && target != null && this.isBlocked(target.position())) this.randomize();
    }

    /** O de gelo mora também na água; cansado dela, ou com a caça em terra, salta para o ar. */
    private void tickSwimming(@Nullable LivingEntity target, @Nullable Player rider) {
        boolean wet = this.isInWater(), aloft = this.isFlying() || this.isHovering();
        if (wet && !this.marked(SWIMMING) && (!aloft || this.flyTicks > 100)) {
            this.mark(SWIMMING, true);
            this.land();
            this.flyTicks = this.swam = 0;
        }
        if ((!wet || aloft) && this.marked(SWIMMING)) {
            this.mark(SWIMMING, false);
            this.swam = 0;
        }
        if (this.marked(SWIMMING)) {
            this.swam++;
            if (rider == null && !this.isBaby() && !this.isGoingToSit() && (this.swam > 4000 || target != null && !target.isInWater())) {
                this.setHovering(true);
                this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.8, 0.0));
                this.mark(SWIMMING, false);
            }
        }
        if (rider == null && this.isHovering() && !this.isFlying() && wet) this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.2, 0.0));
    }

    // ---------------------------------------------------------------- golpes

    private boolean lashing() {
        MowzAnim anim = this.anim();
        return anim == MowzAnim.DRAGON_BITE || anim == MowzAnim.DRAGON_SHAKE_PREY || anim == MowzAnim.DRAGON_WING_BLAST || anim == MowzAnim.DRAGON_TAIL_WHACK;
    }

    private boolean lash(ServerLevel level, LivingEntity target, float damage) {
        Player rider = this.rider();
        boolean hit = target.hurtServer(level, rider == null ? this.damageSources().mobAttack(this) : this.damageSources().source(DamageTypes.MOB_ATTACK, this, rider), damage);
        if (hit) this.setLastHurtMob(target);
        return hit;
    }

    private int force() {
        return (int) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    /** Escolhe o golpe do sorteio; quem ele abocanha é sacudido no ar. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.lashing() || this.isCorpse()) return false;
        switch (this.ground) {
            case BITE -> this.animate(MowzAnim.DRAGON_BITE);
            case TAIL_WHIP -> this.animate(MowzAnim.DRAGON_TAIL_WHACK);
            case WING_BLAST -> this.animate(MowzAnim.DRAGON_WING_BLAST);
            case SHAKE_PREY -> {
                boolean grabs = this.random.nextBoolean() && target.getBbWidth() < this.getBbWidth() * 0.5F && this.getPassengers().isEmpty() && this.stage() > 1 && !(target instanceof Dragon)
                        && this.level().clip(new ClipContext(this.position().add(0.0, this.getBbHeight() * 0.5, 0.0), target.position().add(0.0, target.getBbHeight() * 0.5, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.BLOCK;
                if (grabs && target.startRiding(this)) {
                    this.animate(MowzAnim.DRAGON_SHAKE_PREY);
                } else {
                    this.ground = Ground.BITE;
                    this.animate(MowzAnim.DRAGON_BITE);
                }
            }
            case FIRE -> { }
        }
        return false;
    }

    private void tickFight(ServerLevel level, @Nullable Player rider) {
        LivingEntity target = this.getTarget();
        if (this.ground == Ground.FIRE && this.isBaby()) {
            // o filhote só solta uma fumacinha
            this.groundFight = true;
            this.randomize();
            this.playSound(this.element() == Element.ICE ? SoundEvents.GLASS.breakSound().orElseThrow().value() : SoundEvents.FIRE_EXTINGUISH, 1.0F, 1.0F);
            Vec3 mouth = this.headPosition();
            level.sendParticles(this.element() == Element.ICE ? ParticleTypes.SNOWFLAKE : ParticleTypes.SMOKE, mouth.x, mouth.y, mouth.z, 5, 0.15, 0.1, 0.15, 0.0);
        }
        if (this.isBreathing()) {
            if (this.isAsleep() || this.breath > this.stage() * 25 || rider != null && this.breathStop <= 0) this.holdBreath();
            if (this.breathStop > 0) this.breathStop--;
        }
        if (target == null) return;
        this.tickLash(level, target);
        if (rider != null) return;
        float size = this.size();
        if (this.getBoundingBox().inflate((this.element() == Element.ICE ? 0.0 : 2.5) + size * 0.33).intersects(target.getBoundingBox())) this.doHurtTarget(level, target);
        if (this.ground == Ground.FIRE && (this.groundFight || this.onGround())) this.breatheAt(level, target);
        if (this.air != Air.TACKLE || this.groundFight || this.distanceToSqr(target) >= 100.0) return;
        this.setDeltaMovement(this.getDeltaMovement().add(target.position().add(0.0, target.getBbHeight(), 0.0).subtract(this.position()).scale(0.1)));
        if (!this.getBoundingBox().inflate(1.0 + size * 0.5).intersects(target.getBoundingBox())) return;
        this.doHurtTarget(level, target);
        this.groundFight = true;
        this.randomize();
        this.land();
    }

    /** O tick em que cada golpe pega; depois dele vem outro sorteio. */
    private void tickLash(ServerLevel level, LivingEntity target) {
        if (!this.lashing() || this.distanceTo(target) >= this.size() * 0.2574 * 2.0 + 2.0 || !this.hasLineOfSight(target)) return;
        int tick = this.animTick();
        boolean bites = this.anim() == MowzAnim.DRAGON_BITE && tick > 15 && tick < 25, tail = this.anim() == MowzAnim.DRAGON_TAIL_WHACK && tick > 20 && tick < 30,
                wings = this.anim() == MowzAnim.DRAGON_WING_BLAST && (tick == 15 || tick == 25 || tick == 35);
        if (!bites && !tail && !wings) return;
        this.lash(level, target, this.force());
        if (!bites) {
            double yaw = Math.toRadians(this.getYRot());
            target.knockback(this.stage() * 0.6F, Math.sin(yaw), -Math.cos(yaw), this.damageSources().mobAttack(this), 0.0F);
        }
        this.groundFight = this.random.nextBoolean();
        this.randomize();
    }

    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        if (anim != MowzAnim.DRAGON_WING_BLAST || tick != 17 && tick != 22 && tick != 28) return;
        // o vento das asas levanta o chão
        float size = this.size();
        for (int i = 0; i < size * 6.0F; i++) {
            double angle = this.random.nextFloat() * Mth.TWO_PI, radius = 0.525 * size;
            double x = this.getX() + Math.cos(angle) * radius, z = this.getZ() + Math.sin(angle) * radius;
            BlockPos pos = BlockPos.containing(x, this.getY() - 0.5, z);
            BlockState state = this.level().getBlockState(pos);
            if (!state.isAir()) this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), x, pos.getY() + 1.1, z, this.random.nextGaussian() * 0.07, this.random.nextGaussian() * 0.07, this.random.nextGaussian() * 0.07);
        }
    }

    // ---------------------------------------------------------------- sopro

    private MowzAnim chargeAnim() {
        return this.element() == Element.ICE ? MowzAnim.DRAGON_ICE_CHARGE : MowzAnim.DRAGON_FIRE_CHARGE;
    }

    private void holdBreath() {
        this.setBreathing(false);
        this.randomize();
        this.breath = 0;
    }

    private void breathSound(int every) {
        if (this.tickCount % every == 0) this.cry(this.element().id + "dragon_breath", 4.0F, 1.0F);
    }

    /** Cospe a bola da boca, neste rumo. */
    private void spit(ServerLevel level, Vec3 way) {
        this.setYRot(this.yBodyRot);
        Vec3 from = this.headPosition();
        way = way.normalize().add(this.random.nextGaussian() * 0.0075, this.random.nextGaussian() * 0.0075, this.random.nextGaussian() * 0.0075);
        this.cry(this.element() == Element.LIGHTNING ? "lightningdragon_breath_crackle" : this.element().id + "dragon_breath", 4.0F, 1.0F);
        level.addFreshEntity(new DragonCharge(level, this, from, way));
    }

    /** No chão, com o sorteio no sopro: às vezes uma bola, quase sempre o jato. */
    private void breatheAt(ServerLevel level, LivingEntity target) {
        if (this.groundFight || this.air != Air.TACKLE) {
            if (this.groundFight ? this.random.nextInt(5) == 0 : this.air == Air.HOVER_BLAST) {
                if (this.anim() != this.chargeAnim()) {
                    this.animate(this.chargeAnim());
                } else if (this.animTick() == (this.element() == Element.ICE ? 15 : 20)) {
                    this.spit(level, target.position().subtract(this.headPosition()));
                    this.randomize();
                }
            } else {
                this.blow(level, target.position());
            }
        }
        this.lookAt(target, 360.0F, 360.0F);
    }

    /** Do alto, passando por cima da caça: o jato vai varrendo o chão até ela. */
    void scorch(ServerLevel level, LivingEntity target) {
        double done = this.breath / 40.0;
        this.blow(level, new Vec3(Mth.lerp(done, this.getX(), target.getX()), target.getY(), Mth.lerp(done, this.getZ(), target.getZ())));
    }

    /** Parado no ar, uma bola atrás da outra. */
    void bombard(ServerLevel level, LivingEntity target) {
        if (this.anim() != this.chargeAnim()) this.animate(this.chargeAnim());
        else if (this.animTick() == 20) this.spit(level, target.position().subtract(this.headPosition()));
    }

    /** O jato: o primeiro segundo é só fôlego; depois avança até o ponto e queima o que houver no caminho. */
    private void blow(ServerLevel level, Vec3 at) {
        if (!this.isBreathing()) {
            this.setBreathing(true);
            return;
        }
        if (!this.isBlowing()) return;
        this.setYRot(this.yBodyRot);
        this.breathSound(this.element() == Element.LIGHTNING ? 7 : 5);
        this.navigation.stop();
        Vec3 end = this.headPosition().lerp(at, this.burn / 40.0), blocked = this.wallBefore(end);
        if (blocked != null) {
            this.entityData.set(BURN, blocked.toVector3f());
            DragonBreath.scorch(level, this, BlockPos.containing(blocked));
        } else {
            this.entityData.set(BURN, at.toVector3f());
        }
        if (this.burn < 40 || this.wallBefore(at) != null) return;
        DragonBreath.scorch(level, this, BlockPos.containing(at.add(this.random.nextFloat() * 3.0 - 1.5, this.random.nextFloat() * 3.0 - 1.5, this.random.nextFloat() * 3.0 - 1.5)));
    }

    /** O bloco que esconde este ponto dos olhos dele; nada = dá para ver. */
    private @Nullable Vec3 wallBefore(Vec3 at) {
        BlockHitResult hit = this.level().clip(new ClipContext(this.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(at) <= 1.0 ? null : hit.getLocation();
    }

    boolean isBlocked(Vec3 at) {
        BlockHitResult hit = this.level().clip(new ClipContext(this.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.BLOCK || !this.level().isEmptyBlock(hit.getBlockPos());
    }

    private void showBreath() {
        Vector3fc burn = this.entityData.get(BURN);
        if (burn.y() < -5000.0F) return;
        Vec3 head = this.headPosition(), at = new Vec3(burn);
        double far = Math.max(2.5 * this.distanceToSqr(at), 1.0), done = this.burn / 40.0 * far;
        int step = Math.max(1, (int) Math.ceil(done / 100.0)), chance = this.stage() <= 3 ? 6 : 3;
        ParticleOptions flame = new BreathParticle(this.element() == Element.ICE, Math.clamp(this.size() * 0.08F, 0.55F, 3.0F), at);
        for (int i = 0; i < done; i += step) {
            if (this.random.nextInt(chance) == 0) this.level().addAlwaysVisibleParticle(flame, true, head.x, head.y, head.z, 0.0, 0.0, 0.0);
        }
    }

    // ---------------------------------------------------------------- força bruta

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.isNoAi() || --this.breakCooldown > 0) return;
        this.breakCooldown = 5;
        this.breakBlocks(level);
    }

    private boolean isStuck() {
        if (this.stillTicks <= 80 || !this.canMove() || this.isHovering() || this.navigation.isDone()) return false;
        Path path = this.navigation.getPath();
        return path == null || path.getEndNode() != null || this.stillTicks > 200;
    }

    /** O dragão jovem já quebra o que é mole; o adulto, também a pedra. */
    boolean mayBreak(BlockPos pos, BlockState state) {
        if (this.stage() < 3 || state.isAir() || !state.getFluidState().isEmpty() || state.getCollisionShape(this.level(), pos).isEmpty()) return false;
        float hardness = state.getDestroySpeed(this.level(), pos);
        return hardness >= 0.0F && hardness <= (this.stage() > 3 ? 5.0F : 2.0F) && DragonBreath.yields(state);
    }

    private void breakBlocks(ServerLevel level) {
        if (this.stage() < 3 || this.isCorpse() || !level.getGameRules().get(GameRules.MOB_GRIEFING) || !this.canMove() && this.rider() == null) return;
        var box = this.getBoundingBox();
        Path path = this.navigation.getPath();
        boolean down = path != null && !path.isDone() && path.getEntityPosAtNode(this, Math.min(path.getNodeCount() - 1, path.getNextNodeIndex() + 1)).y < this.getY() - 1.0;
        int top = this.isFlying() && this.getTarget() != null ? 0 : 2, broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX) - 1, Mth.floor(box.minY) + (down ? -1 : 1), Mth.floor(box.minZ) - 1, Mth.floor(box.maxX) + 1, Mth.floor(box.maxY) + top, Mth.floor(box.maxZ) + 1)) {
            BlockState state = level.getBlockState(pos);
            if (!this.mayBreak(pos, state)) continue;
            level.destroyBlock(pos, !state.is(DragonBreath.NO_DROPS) && this.random.nextFloat() <= 0.1F, this);
            broken++;
        }
        if (broken > 0) this.setDeltaMovement(this.getDeltaMovement().multiply(Math.pow(0.6, broken), 1.0, Math.pow(0.6, broken)));
    }

    // ---------------------------------------------------------------- montado

    private static float ahead(Player rider) {
        if (!(rider instanceof ServerPlayer player)) return rider.zza;
        var input = player.getLastClientInput();
        return (input.forward() ? 1.0F : 0.0F) - (input.backward() ? 1.0F : 0.0F);
    }

    /** O que quem monta manda: pulo segurado para subir, a tecla de descer, o sopro e a dentada. */
    private void obey(ServerLevel level, Player rider) {
        this.stillTicks = this.hoverTicks = this.flyTicks = 0;
        boolean aloft = this.isFlying() || this.isHovering();
        this.leap = Math.max(0, this.leap + (this.rising() && !aloft ? 1 : -1));
        if (this.leap > 20 && !this.isInWater()) {
            this.setHovering(true);
            this.leap = 0;
            aloft = true;
        }
        if (aloft) {
            boolean forward = ahead(rider) > 0.0F;
            this.setFlying(forward);
            this.setHovering(!forward);
            if (!this.overAir && !this.isInWater() && (forward && rider.getXRot() > 10.0F && !this.rising() || this.pressed(KEY_DOWN))) this.land();
        }
        boolean strikes = this.pressed(KEY_STRIKE), fast = rider.getKnownMovement().lengthSqr() > 1.0;
        this.mark(TACKLING, this.isFlying() && strikes && rider.getXRot() > -5.0F && fast);
        if (this.isTackling()) {
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(1.0), other -> other != this && other != rider && other.isAlive() && !this.isAlliedTo(other))) this.lash(level, victim, this.stage() * 3);
        }
        if (this.pressed(KEY_BREATH) && this.stage() > 1) {
            this.breathStop = 10;
            this.blowFor(level, rider);
        }
        if (!strikes) return;
        if (this.anim() != MowzAnim.DRAGON_BITE) this.animate(MowzAnim.DRAGON_BITE);
        LivingEntity sought = this.sought(rider, this.stage() + this.getBbWidth());
        if (sought != null && this.lash(level, sought, this.force())) this.heal(this.force() * 0.1F);
    }

    /** Para onde quem monta olha: às vezes sai uma bola junto do jato. */
    private void blowFor(ServerLevel level, Player rider) {
        if (this.random.nextInt(5) == 0) {
            if (this.anim() != this.chargeAnim()) this.animate(this.chargeAnim());
            else if (this.animTick() == (this.element() == Element.ICE ? 15 : 20)) this.spit(level, rider.getLookAngle());
        }
        Vec3 eye = rider.getEyePosition();
        this.blow(level, level.clip(new ClipContext(eye, eye.add(rider.getLookAngle().scale(10.0 * this.stage())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation());
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        // quem salta no meio do voo é acompanhado até o chão
        if (!this.level().isClientSide() && passenger instanceof Player player && this.isOwnedBy(player) && !this.isCorpse() && (this.isFlying() || this.isHovering())) this.command(ESCORT);
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        this.setRot(rider.getYRot(), rider.getXRot());
        this.yHeadRot = rider.getYHeadRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        if (this.isInWater() || this.isInLava()) return new Vec3(rider.xxa, this.rising() ? 0.5 : this.pressed(KEY_DOWN) ? -0.5 : 0.0, rider.zza);
        return new Vec3(rider.xxa * 0.5, 0.0, rider.zza * this.getRiddenSpeed(rider) * (rider.isSprinting() ? 1.2 : 1.0) * (rider.zza > 0.0F ? 1.0 : 0.2));
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * (this.isInWater() || this.isInLava() ? 1.0F : 1.8F);
    }

    /** O alcance do passo no ar e na água, de 0 no filhote a 1 no adulto. */
    private double prime() {
        return Math.clamp((this.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.15) / 0.25, 0.0, 1.0);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.perch() != 0) return;
        Player rider = this.rider();
        if (rider != null && !this.isCorpse()) {
            if (this.isFlying() || this.isHovering()) this.soar(rider);
            else if (this.element() == Element.ICE && this.isInWater()) this.paddle(rider, 0.42 + 0.15 * this.prime(), 1.5, 1.0, 0.9);
            else if (this.element() == Element.FIRE && this.isInLava()) this.paddle(rider, 0.28 + 0.15 * this.prime(), 1.4, 0.8, 0.7);
            else super.travel(input);
            return;
        }
        if (this.anim() == MowzAnim.DRAGON_SHAKE_PREY || !this.canMove() && !this.isVehicle() || this.isInSittingPose()) {
            this.navigation.stop();
            input = Vec3.ZERO;
        }
        double drag = this.element() == Element.ICE && this.isInWater() ? 0.9 : this.element() == Element.FIRE && this.isInLava() ? 0.7 : 0.0;
        if (drag == 0.0 || this.isCorpse()) {
            super.travel(input);
            return;
        }
        this.moveRelative(this.getSpeed(), input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(drag));
    }

    /** O nado na água ou na lava, com o dono em cima. */
    private void paddle(Player rider, double share, double sprint, double climb, double drag) {
        float speed = (float) (this.getAttributeValue(Attributes.MOVEMENT_SPEED) * share * (rider.isSprinting() ? sprint : 1.0));
        double up = this.rising() == this.pressed(KEY_DOWN) ? 0.0 : this.rising() ? climb : -climb;
        this.moveRelative(speed, new Vec3(rider.xxa, up, rider.zza));
        this.move(MoverType.SELF, this.getDeltaMovement());
        Vec3 way = this.getDeltaMovement();
        this.setDeltaMovement((this.horizontalCollision ? new Vec3(way.x, 0.2, way.z) : way).scale(drag));
    }

    /** O voo com o dono em cima: correndo ele plana para onde se olha, e o mergulho dá o embalo que a subida gasta. */
    private void soar(Player rider) {
        boolean up = this.rising(), down = this.pressed(KEY_DOWN), glides = rider.isSprinting();
        double base = this.getAttributeValue(Attributes.MOVEMENT_SPEED), speed = base * (5.2 + 1.5 * this.prime()), forward = rider.zza, side = rider.xxa, climb;
        if (glides) {
            float look = this.getXRot() * Mth.DEG_TO_RAD;
            this.glide = Math.clamp(this.glide - (float) this.getDeltaMovement().y * 0.05F, -0.8F, 1.5F);
            speed = speed * 1.5 + this.glide;
            side *= 0.1;
            forward = Math.abs(Mth.cos(look));
            climb = -Mth.sin(look);
            if (up && down) climb = 0.0;
            else if (up) climb = Math.max(Math.abs(climb), 0.5);
            else if (down) climb = Math.min(-Math.abs(climb), -0.5);
        } else {
            speed += this.glide;
            if (forward <= 0.0) forward *= 0.5;
            side *= 0.4;
            climb = up == down ? 0.0 : up ? 1.0 : -1.0;
        }
        this.glide -= this.glide * 0.01F;
        this.setSpeed((float) speed * 0.1F);
        this.moveRelative((float) speed * 0.1F, new Vec3(side, climb, forward));
        this.move(MoverType.SELF, this.getDeltaMovement());
        Vec3 way = this.getDeltaMovement().scale(0.9);
        this.setDeltaMovement(this.horizontalCollision ? new Vec3(way.x * 0.6, 0.1, way.z * 0.6) : way);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (passenger != this.getControllingPassenger()) {
            this.holdPrey(passenger, move);
            return;
        }
        // a sela é o encontro do pescoço com o corpo, que sobe e desce com o passo e com as asas
        float scale = this.size() / 3.0F, fly = this.lean(Lean.FLY) / 20.0F, dip = dip(this.tickCount, 0.05F, 0.65F, 1.0F);
        if (fly > 0.0F || this.lean(Lean.HOVER) > 0.0F) dip += dip(this.tickCount, -0.2F, 2.5F, 1.0F);
        else dip += dip(this.walkAnimation.position(), 0.4F, 0.85F, Math.min(this.walkAnimation.speed(), 1.0F));
        this.put(passenger, move, 0.545F * scale, (0.744F + 0.063F * fly - dip / 16.0F) * scale, 0.0F, -0.25);
    }

    private static float dip(float time, float speed, float degree, float amount) {
        return Mth.sin(time * speed) * amount * degree - amount * degree;
    }

    /** Põe alguém neste ponto do corpo, que embica com o voo; {@code lift} é só para cima, no mundo. */
    private void put(Entity passenger, Entity.MoveFunction move, float front, float up, float side, double lift) {
        double tip = Math.toRadians(this.pitch), yaw = Math.toRadians(this.yBodyRot), ahead = front * Math.cos(tip) + up * Math.sin(tip), high = up * Math.cos(tip) - front * Math.sin(tip);
        move.accept(passenger, this.getX() - Math.sin(yaw) * ahead + Math.cos(yaw) * side, this.getY() + high + lift, this.getZ() + Math.cos(yaw) * ahead + Math.sin(yaw) * side);
    }

    /** A caça na boca: sacudida de um lado para o outro e, no fim, mordida para valer. */
    private void holdPrey(Entity prey, Entity.MoveFunction move) {
        int tick = this.anim() == MowzAnim.DRAGON_SHAKE_PREY ? this.animTick() : 0;
        if (this.level() instanceof ServerLevel level) {
            if (this.anim() != MowzAnim.DRAGON_SHAKE_PREY) this.animate(MowzAnim.DRAGON_SHAKE_PREY);
            if (tick > 55) {
                float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 2.0F;
                if (prey.hurtServer(level, this.damageSources().mobAttack(this), damage)) this.heal(damage * 0.5F);
                if (!(prey instanceof Player)) this.setHunger(this.hunger() + 1);
                prey.stopRiding();
                this.randomize();
                return;
            }
        }
        int next = 1;
        while (next < MOUTH.length - 1 && MOUTH[next][0] < tick) next++;
        float[] from = MOUTH[next - 1], to = MOUTH[next];
        float done = Math.clamp((tick - from[0]) / (to[0] - from[0]), 0.0F, 1.0F), scale = this.size() / 3.0F;
        this.put(prey, move, Mth.lerp(done, from[1], to[1]) * scale, Mth.lerp(done, from[2], to[2]) * scale, Mth.lerp(done, from[3], to[3]) * scale, -prey.getBbHeight() * 0.5);
    }

    // ---------------------------------------------------------------- alvos

    /** Quem ele caça: gente, bichos da lista dele, outro dragão que não seja maior e, sendo selvagem, aldeões. */
    boolean hunts(LivingEntity other) {
        if (other.getType() == this.getType() || !other.canBeSeenAsEnemy()) return false;
        if (other instanceof Dragon dragon && !this.isTame()) return this.getBbWidth() >= dragon.getBbWidth();
        if (other instanceof Player player) return huntable(player);
        if (other.is(this.swimsWell() ? WATER_PREY : PREY)) return this.random.nextInt(100) > this.hunger();
        return !this.isTame() && other.is(VILLAGERS) && this.random.nextInt(100) > this.hunger();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof Dragon dragon && dragon.isCorpse()) && super.canAttack(target);
    }

    // ---------------------------------------------------------------- sons e desenho

    private String voice(String what) {
        return this.element().id + "dragon_" + (this.isAdult() ? "adult_" : this.stage() == 3 ? "teen_" : "child_") + what;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 90;
    }

    @Override
    public void playAmbientSound() {
        if (this.isAsleep() || this.isCorpse()) return;
        if (this.idle()) this.animate(MowzAnim.DRAGON_SPEAK);
        super.playAmbientSound();
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        if (this.isCorpse()) return;
        if (this.idle() && !this.level().isClientSide()) this.animate(MowzAnim.DRAGON_SPEAK);
        super.playHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound(this.voice("idle"));
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound(this.voice("hurt"));
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound(this.voice("death"));
    }

    @Override
    public int getHeadRotSpeed() {
        return 30 * this.stage() / 5;
    }

    @Override
    public boolean isPushable() {
        return !this.isCorpse() && this.perch() == 0 && super.isPushable();
    }

    /** O nome no visor do inventário diz o sexo e a cor. */
    public net.minecraft.network.chat.Component gender() {
        return net.minecraft.network.chat.Component.translatable("tooltip.mysticalcreatures.dragon." + (this.isFemale() ? "female" : "male")).withStyle(ChatFormatting.WHITE);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.armor = 0;
        look.size = this.size() / 3.0F;
        look.blink = this.tickCount % 50 > 43;
        look.tail = this.tailSway.radians(partialTick);
        look.roll = this.onGround() ? 0.0F : this.rollSway.radians(partialTick);
        look.pitch = Mth.lerp(partialTick, this.pitchO, this.pitch);
        DragonLook more = look.dragon;
        more.stage = this.stage();
        more.gear = this.entityData.get(GEAR);
        more.corpse = this.isCorpse();
        more.skeletal = this.isSkeletal();
        more.asleep = this.isAsleep();
        more.breathing = this.isBreathing();
        more.blowing = this.isBlowing();
        more.walk = this.walkCycle;
        more.flap = this.flapCycle;
        more.swim = this.swimCycle;
        more.partial = partialTick;
        more.turn = this.turnSway.radians(partialTick);
        for (int i = 0; i < 4; i++) more.legs[i] = Mth.lerp(partialTick, this.legsO[i], this.legs[i]);
        Vector3fc burn = this.entityData.get(BURN);
        more.bolt = this.element() == Element.LIGHTNING && this.isBlowing() && burn.y() > -5000.0F;
        if (!more.bolt) return;
        more.boltFrom = this.headPosition().subtract(this.position());
        more.boltTo = new Vec3(burn).subtract(this.position());
    }

    // ---------------------------------------------------------------- guardar

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Lived", this.lived);
        output.putInt("Hunger", this.hunger());
        output.putBoolean("Female", this.isFemale());
        if (this.ageless) output.putBoolean("Ageless", true);
        if (this.isAsleep()) output.putBoolean("Asleep", true);
        if (this.isCorpse()) output.putInt("Decay", this.decay());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.live(input.getIntOr("Lived", 0));
        super.readAdditionalSaveData(input);
        this.setHunger(input.getIntOr("Hunger", 50));
        this.mark(FEMALE, input.getBooleanOr("Female", false));
        this.ageless = input.getBooleanOr("Ageless", false);
        this.setAsleep(input.getBooleanOr("Asleep", false));
        int decay = input.getIntOr("Decay", -1);
        if (decay >= 0) this.layDead(decay);
        this.reshape();
    }
}
