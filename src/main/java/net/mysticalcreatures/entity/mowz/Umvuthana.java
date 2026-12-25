package net.mysticalcreatures.entity.mowz;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.TribeItems;
import org.jspecify.annotations.Nullable;

/**
 * Os Umvuthana, o povo mascarado do sol. O mesmo corpo faz seis papéis: o morador do bosque (que negocia com quem usa máscara), a Garça que
 * protege o Umvuthi, o Falcão que caça na savana com o bando dele, e os que saem da máscara de um jogador.
 */
public class Umvuthana extends MowzieCreature implements Merchant {
    /** As máscaras, com o poder que dão a quem veste. As duas de elite deixam o corpo maior e com crista. */
    public enum Mask {
        FURY(MobEffects.STRENGTH), FEAR(MobEffects.SPEED), RAGE(MobEffects.HASTE), BLISS(MobEffects.JUMP_BOOST), MISERY(MobEffects.RESISTANCE), FAITH(MobEffects.HEALTH_BOOST);

        public final Holder<MobEffect> gift;

        Mask(Holder<MobEffect> gift) {
            this.gift = gift;
        }

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public boolean elite() {
            return this == FURY || this == FAITH;
        }
    }

    public enum Role { NATIVE, CRANE, RAPTOR, PACK, FOLLOWER }

    private static final EntityDataAccessor<Integer> MASK = SynchedEntityData.defineId(Umvuthana.class, EntityDataSerializers.INT);
    private static final int ATTACK_WAIT = 80, MAX_FOLLOWERS = 10;
    /** Quem saiu da máscara de cada jogador. */
    private static final Map<Player, List<Umvuthana>> FOLLOWERS = new WeakHashMap<>();
    private Role role = Role.NATIVE;
    private @Nullable UUID leaderId, misbehaved;
    private @Nullable LivingEntity leader;
    /** O bando do Falcão. */
    private final List<Umvuthana> pack = new ArrayList<>();
    private int index, circleTick, blocks, idleTicks, dying = -1;
    private boolean clockwise = true;
    // a troca do morador
    private @Nullable Player customer;
    private @Nullable MerchantOffers offers;
    private int offering;
    private ItemStack stored = ItemStack.EMPTY;
    // o teleporte da Garça
    private boolean teleported = true;
    private int attempts;
    private Vec3 from = Vec3.ZERO, destination = Vec3.ZERO;
    /** Para onde o corpo anda, visto de frente dele, e se corre: só para o desenho. */
    private final float[] gait = new float[5], gaitO = new float[5];

    public Umvuthana(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.role = switch (this.kind().mowz) {
            case CRANE -> Role.CRANE;
            case RAPTOR -> Role.RAPTOR;
            default -> Role.NATIVE;
        };
        this.setMask(this.role == Role.CRANE ? Mask.FAITH : this.role == Role.RAPTOR ? Mask.FURY : Mask.values()[Mth.nextInt(this.random, 1, 4)]);
        this.circleTick = this.random.nextInt(200);
        if (!level.isClientSide()) this.chooseGoals();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MASK, 0);
    }

    public Mask mask() {
        return Mask.values()[Math.clamp(this.entityData.get(MASK), 0, Mask.values().length - 1)];
    }

    public void setMask(Mask mask) {
        this.entityData.set(MASK, mask.ordinal());
    }

    public Role role() {
        return this.role;
    }

    public boolean isAwake() {
        return this.marked(ACTIVE);
    }

    /** Os do bosque, a Garça e o bando do Falcão seguem o Umvuthi; os da máscara do jogador, não. */
    public boolean devoted() {
        return this.role != Role.FOLLOWER;
    }

    // ---------------------------------------------------------------- vontades

    @Override
    protected void registerGoals() {}

    /** Os objetivos dependem do papel, que só se sabe depois do corpo pronto. */
    private void chooseGoals() {
        this.goalSelector.removeAllGoals(goal -> true);
        this.targetSelector.removeAllGoals(goal -> true);
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(3, new FleeSunstrike(this));
        this.goalSelector.addGoal(5, new Circle(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.4));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Umvuthana.class, 8.0F));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Umvuthi.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        switch (this.role) {
            case NATIVE, CRANE -> {
                this.goalSelector.addGoal(7, new MoveTowardsRestrictionGoal(this, 0.4));
                this.targetSelector.addGoal(3, new Avenge(this));
                if (this.role == Role.CRANE) {
                    this.goalSelector.addGoal(1, new Blink(this));
                    this.goalSelector.addGoal(6, new AvoidEntityGoal<>(this, Player.class, 7.0F, 0.8, 0.6, other -> other instanceof Player player && this.anim() == MowzAnim.NONE && !(this.getTarget() instanceof Umvuthi) && this.angryAt(player)));
                    this.goalSelector.addGoal(6, new AvoidEntityGoal<>(this, Zombie.class, 7.0F, 0.8, 0.6));
                    this.goalSelector.addGoal(6, new AvoidEntityGoal<>(this, AbstractSkeleton.class, 7.0F, 0.8, 0.6));
                } else {
                    this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, true, (other, level) -> other instanceof Player player && this.angryAt(player)));
                    this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Zombie.class, 0, true, true, null));
                    this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, AbstractSkeleton.class, 0, true, false, null));
                    this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Creature.class, 0, true, false, (other, level) -> elokosa(other)));
                }
            }
            case RAPTOR -> {
                this.targetSelector.addGoal(3, new Avenge(this));
                this.hunt();
            }
            case PACK -> {
                this.targetSelector.addGoal(3, new Avenge(this));
                if (this.leaderId == null) this.hunt();
            }
            case FOLLOWER -> { }
        }
    }

    /** O Falcão caça: jogador sem máscara, morto-vivo, Elokosa e bicho manso de bom tamanho. */
    private void hunt() {
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Animal.class, 200, true, false, (other, level) -> {
            float volume = other.getBbWidth() * other.getBbWidth() * other.getBbHeight();
            return (other.getAttribute(Attributes.ATTACK_DAMAGE) == null || other.getAttributeValue(Attributes.ATTACK_DAMAGE) < 3.0) && volume > 0.1F && volume < 6.0F;
        }));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Zombie.class, 0, true, false, (other, level) -> !(other instanceof ZombifiedPiglin)));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, AbstractSkeleton.class, 0, true, false, null));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Zoglin.class, 0, true, false, null));
        this.goalSelector.addGoal(4, new AvoidEntityGoal<>(this, Creeper.class, 6.0F, 1.0, 1.2));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, true, (other, level) -> other instanceof Player player && this.angryAt(player)));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Creature.class, 0, true, false, (other, level) -> elokosa(other)));
    }

    static boolean elokosa(Entity other) {
        return other instanceof Creature creature && creature.kind().mowz == Kind.Mowz.ELOKOSA;
    }

    /** Quem usa uma máscara da tribo passa por amigo, a menos que tenha aprontado. */
    boolean angryAt(Player player) {
        return this.level().getDifficulty() != Difficulty.PEACEFUL && (!TribeItems.isMask(player.getItemBySlot(EquipmentSlot.HEAD)) || player.getUUID().equals(this.misbehaved));
    }

    void blame(@Nullable UUID player) {
        this.misbehaved = player;
    }

    /** Mexer em baú, acender fogo ou bater num deles perto do bosque irrita todos. */
    public static void anger(Player player) {
        if (player.isCreative() || player.isSpectator() || player.level().isClientSide()) return;
        for (MowzieCreature one : player.level().getEntitiesOfClass(MowzieCreature.class, player.getBoundingBox().inflate(50.0))) {
            if (one.getTarget() instanceof Player || one.hasHome() && player.blockPosition().distSqr(one.getHomePosition()) >= 900.0) continue;
            if (one instanceof Umvuthana native_ && (native_.role == Role.NATIVE || native_.role == Role.CRANE)) native_.misbehaved = player.getUUID();
            else if (one instanceof Umvuthi chief) chief.blame(player.getUUID());
        }
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim != MowzAnim.NONE && anim != MowzAnim.TRIBE_HURT || !this.isAwake() || this.customer != null;
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.TRIBE_DIE;
    }

    @Override
    protected @Nullable MowzAnim hurtAnim() {
        return this.isAwake() ? MowzAnim.TRIBE_HURT : null;
    }

    // ---------------------------------------------------------------- a vida

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, group);
        if (this.role == Role.RAPTOR) {
            int size = 4 + this.random.nextInt(2);
            for (int i = 0; i < size; i++) {
                Umvuthana hunter = create(level.getLevel(), Role.PACK);
                if (hunter == null) break;
                hunter.snapTo(this.getX() + 0.1 * Mth.cos(Mth.TWO_PI / size * i), this.getY(), this.getZ() + 0.1 * Mth.sin(Mth.TWO_PI / size * i), this.getYRot(), 0.0F);
                hunter.follow(this);
                level.addFreshEntity(hunter);
            }
        }
        if (reason == EntitySpawnReason.COMMAND || reason == EntitySpawnReason.SPAWN_ITEM_USE) this.setHomeTo(this.blockPosition(), 25);
        return data;
    }

    /** Um corpo da tribo no papel pedido, ainda fora do mundo. */
    public static @Nullable Umvuthana create(ServerLevel level, Role role) {
        String id = role == Role.CRANE ? "umvuthana_crane" : role == Role.RAPTOR ? "umvuthana_raptor" : "umvuthana";
        if (!(Kind.byId(id).type().create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Umvuthana one)) return null;
        one.role = role;
        if (role == Role.FOLLOWER) {
            one.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7.0);
            one.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0);
            one.setHealth(20.0F);
            one.xpReward = 0;
        }
        one.chooseGoals();
        return one;
    }

    private void follow(LivingEntity leader) {
        this.leader = leader;
        this.leaderId = leader.getUUID();
        List<Umvuthana> with = leader instanceof Umvuthana raptor ? raptor.pack : leader instanceof Player player ? followers(player) : new ArrayList<>();
        if (!with.contains(this)) with.add(this);
        this.chooseGoals();
    }

    public static List<Umvuthana> followers(Player player) {
        List<Umvuthana> list = FOLLOWERS.computeIfAbsent(player, key -> new ArrayList<>());
        list.removeIf(one -> !one.isAlive() || one.isRemoved());
        return list;
    }

    /** Sai da máscara na mão do jogador, com a vida que ela tinha. */
    public static boolean unmask(ServerLevel level, Player player, ItemStack mask, Mask type) {
        if (followers(player).size() >= MAX_FOLLOWERS) return false;
        Umvuthana one = create(level, Role.FOLLOWER);
        if (one == null) return false;
        double yaw = Math.toRadians(player.getYHeadRot()), x = -Math.sin(yaw), z = Math.cos(yaw);
        one.setMask(type);
        one.snapTo(player.getX() + x, player.getY() + 1.5, player.getZ() + z, player.getYHeadRot(), 0.0F);
        one.setDeltaMovement(0.5 * x, 0.5, 0.5 * z);
        one.stored = mask.copyWithCount(1);
        one.setHealth(Math.max(1.0F, (1.0F - (float) mask.getDamageValue() / Math.max(1, mask.getMaxDamage())) * one.getMaxHealth()));
        if (mask.has(DataComponents.CUSTOM_NAME)) one.setCustomName(mask.getHoverName());
        one.setPersistenceRequired();
        one.follow(player);
        return level.addFreshEntity(one);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) return;
        System.arraycopy(this.gait, 0, this.gaitO, 0, this.gait.length);
        double dx = this.getX() - this.xo, dz = this.getZ() - this.zo, length = Math.sqrt(dx * dx + dz * dz);
        double turn = length < 1.0E-3 ? 0.0 : Mth.atan2(dz, dx) - Math.toRadians(this.yBodyRot + 90.0F);
        float front = (float) Math.cos(turn), side = (float) Math.sin(turn);
        boolean runs = this.walkAnimation.speed() > (this.gait[4] > 0.5F ? 0.7F : 0.9F) && Math.abs(side) < 0.5F;
        float[] want = {Math.max(0.0F, front), Math.max(0.0F, -front), Math.max(0.0F, -side), Math.max(0.0F, side), runs ? 1.0F : 0.0F};
        for (int i = 0; i < want.length; i++) this.gait[i] += (want[i] - this.gait[i]) * 0.3F;
    }

    @Override
    protected void tickShow() {
        if (this.isAwake() && this.deathTime < 20 && this.random.nextFloat() < 0.3F && this.anim() != MowzAnim.TRIBE_TELEPORT_START && this.anim() != MowzAnim.TRIBE_TELEPORT_LOOP) {
            double angle = this.random.nextFloat() * Mth.TWO_PI, far = this.random.nextFloat() * 0.4;
            this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, this.getX() + far * Math.cos(angle), this.getEyeY() + 0.1, this.getZ() + far * Math.sin(angle), 0.0, 0.0, 0.0);
        }
        if (this.role == Role.FOLLOWER && this.isAwake() && this.tickCount % 10 == 0) this.level().addParticle(Puff.ring(0xFFDF42, 10.0, 15).onGround(), this.getX(), this.getY() + 0.05, this.getZ(), 0.0, 0.0, 0.0);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        this.circleTick += this.clockwise ? 1 : -1;
        if (this.random.nextInt(200) == 0) this.clockwise = !this.clockwise;
        if (this.getTarget() != null && !this.getTarget().isAlive() || this.getTarget() instanceof Player player && (player.isCreative() || player.isSpectator()) && this.role != Role.FOLLOWER) this.setTarget(null);
        if (!this.isAwake()) {
            // cai enrolado na máscara e só se abre no chão
            this.getNavigation().stop();
            this.keepFacing();
            if ((this.onGround() || this.isInWater() || this.isInLava()) && this.idle()) this.animate(MowzAnim.TRIBE_EMERGE);
            return;
        }
        if (this.anim() != MowzAnim.TRIBE_BLOCK && this.blocks > 0 && this.tickCount % 10 == 0) this.blocks--;
        if (this.getTarget() == null) this.idleTicks++;
        else {
            if (this.idleTicks > 3 && this.idle() && !(this.getTarget() instanceof Umvuthi)) this.animate(MowzAnim.TRIBE_ALERT);
            this.idleTicks = 0;
        }
        if (this.dying > 0) this.dying--;
        else if (this.dying == 0) {
            this.dying = -1;
            this.hurtServer(level, this.damageSources().magic(), this.getHealth() + 1.0F);
            return;
        }
        this.followLeader(level);
        this.tickPack();
        if (this.role == Role.NATIVE && (this.offers == null || --this.offering <= 0) && this.customer == null) this.newOffer();
        if (this.customer != null && (!this.stillValid(this.customer) || this.getTarget() != null)) this.setTradingPlayer(null);
        if (this.role == Role.CRANE || this.role == Role.FOLLOWER && this.mask() == Mask.FAITH) this.tend(level);
        if ((this.role == Role.RAPTOR || this.role == Role.PACK) && level.getDifficulty() == Difficulty.PEACEFUL) this.discard();
    }

    /** O bando procura o Falcão e o ataca junto; o da máscara volta para ela quando o dono some. */
    private void followLeader(ServerLevel level) {
        if (this.leaderId == null) return;
        if (this.leader == null || this.leader.isRemoved()) {
            this.leader = level.getEntity(this.leaderId) instanceof LivingEntity found && found.isAlive() ? found : null;
            if (this.leader != null) this.follow(this.leader);
        }
        if (this.role == Role.PACK) {
            if (this.leader != null && !this.leader.isAlive() || this.leader == null && this.tickCount % 100 == 99) {
                this.leaderId = null;
                this.leader = null;
                this.setTarget(null);
                this.chooseGoals();
            } else if (this.leader instanceof Umvuthana raptor) this.setTarget(raptor.getTarget());
            return;
        }
        if (this.role != Role.FOLLOWER) return;
        if (this.tickCount > 30 && (this.leader == null || !this.leader.isAlive())) {
            this.retract();
            return;
        }
        if (!(this.leader instanceof Player player) || this.getTarget() != null || !this.idle()) return;
        List<Umvuthana> all = followers(player);
        this.index = Math.max(0, all.indexOf(this));
        float far = this.distanceTo(player), theta = Mth.TWO_PI / Math.max(1, all.size()) * this.index;
        if (far > 4.0F) this.getNavigation().moveTo(player.getX() + 3.0 * Mth.cos(theta), player.getY(), player.getZ() + 3.0 * Mth.sin(theta), 0.45);
        else this.getNavigation().stop();
        if (far > 20.0F && player.onGround()) this.jumpTo(player);
    }

    /** Longe demais do dono, aparece num canto livre ao lado dele. */
    private void jumpTo(LivingEntity owner) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) < 2 && Math.abs(z) < 2) continue;
                BlockPos at = owner.blockPosition().offset(x, 0, z);
                if (!this.level().getBlockState(at.below()).isValidSpawn(this.level(), at.below(), this.getType()) || !this.level().isEmptyBlock(at) || !this.level().isEmptyBlock(at.above())) continue;
                this.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, this.getYRot(), this.getXRot());
                this.getNavigation().stop();
                return;
            }
        }
    }

    private void tickPack() {
        if (this.role != Role.RAPTOR) return;
        this.pack.removeIf(one -> !one.isAlive() || one.isRemoved());
        for (int i = 0; i < this.pack.size(); i++) {
            Umvuthana hunter = this.pack.get(i);
            hunter.index = i;
            if (hunter.getTarget() != null) continue;
            double x = this.getX() + 3.0 * Mth.cos(Mth.TWO_PI / this.pack.size() * i), z = this.getZ() + 3.0 * Mth.sin(Mth.TWO_PI / this.pack.size() * i);
            hunter.getNavigation().moveTo(x, this.getY(), z, 0.45);
            if (this.distanceTo(hunter) > 20.0F && this.onGround()) hunter.setPos(x, this.getY(), z);
        }
    }

    private int packSize() {
        return this.role == Role.RAPTOR ? this.pack.size() : this.leader instanceof Umvuthana raptor ? raptor.pack.size() : this.leader instanceof Player player ? followers(player).size() : -1;
    }

    private int attackWait() {
        int pack = this.packSize();
        return pack < 0 ? ATTACK_WAIT : 8 * pack + (this.role == Role.FOLLOWER ? 30 : 40);
    }

    /** O dono bateu em alguém: o bando vai junto, menos as Garças. */
    public static void sic(Player player, LivingEntity victim) {
        if (victim instanceof Umvuthana one && one.role == Role.FOLLOWER) return;
        for (Umvuthana one : followers(player)) if (one.mask() != Mask.FAITH) one.setTarget(victim);
    }

    // ---------------------------------------------------------------- a Garça

    /** Quem ela protege: o Umvuthi na luta ou ferido; a da máscara, o dono. */
    private boolean tends(@Nullable LivingEntity one) {
        if (one == null || !one.isAlive()) return false;
        if (this.role == Role.CRANE) return one instanceof Umvuthi chief && (chief.getTarget() != null || chief.getHealth() < chief.getMaxHealth());
        if (one != this.leader || !(one instanceof Player player) || player.isCreative() || player.isSpectator() || this.distanceToSqr(one) >= 256.0) return false;
        LivingEntity foe = player.getLastHurtMob();
        return player.getHealth() < player.getMaxHealth() || foe != null && foe.isAlive() && !(foe instanceof Umvuthana) && player.tickCount - player.getLastHurtMobTimestamp() < 120;
    }

    private void tend(ServerLevel level) {
        if (this.role == Role.CRANE && !(this.getTarget() instanceof Umvuthi)) {
            Umvuthi chief = level.getNearestEntity(Umvuthi.class, TargetingConditions.forNonCombat().range(this.getAttributeValue(Attributes.FOLLOW_RANGE) * 2.0).ignoreLineOfSight().ignoreInvisibilityTesting(), this,
                    this.getX(), this.getY(), this.getZ(), this.getBoundingBox().inflate(32.0));
            if (this.tends(chief)) this.setTarget(chief);
        } else if (this.role == Role.FOLLOWER && this.getTarget() == null && this.tends(this.leader)) this.setTarget(this.leader);
        LivingEntity target = this.getTarget();
        boolean tends = this.tends(target);
        if (!tends && (target instanceof Umvuthi || target != null && target == this.leader)) this.setTarget(null);
        if (tends && this.teleported && this.idle()) this.animate(MowzAnim.TRIBE_HEAL_START);
        else if (!tends && this.anim() == MowzAnim.TRIBE_HEAL_LOOP) this.animate(MowzAnim.TRIBE_HEAL_END);
        if (this.attempts > 3 && target == null) this.teleported = true;
    }

    /** O fio de luz até quem ela protege: a proteção do sol, a cura e as partículas. */
    private void shine(ServerLevel level, int tick) {
        LivingEntity target = this.getTarget();
        this.addEffect(new MobEffectInstance(MobEffects.GLOWING, 5, 0, false, false));
        if (target == null) return;
        this.getLookControl().setLookAt(target, 40.0F, 40.0F);
        this.lookAt(target, 40.0F, 40.0F);
        target.addEffect(new MobEffectInstance(MowzEffects.SUNBLOCK, 20, 0, true, false));
        if (this.role == Role.CRANE && target.tickCount % 20 == 0) target.heal(0.15F);
        if (tick % 5 != 0) return;
        Vec3 head = this.getEyePosition(), way = target.getBoundingBox().getCenter().subtract(head);
        level.sendParticles(Puff.ring(0xFFDF42, 10.0, 15), head.x, head.y, head.z, 1, 0.0, 0.0, 0.0, 0.0);
        int steps = Math.min(24, (int) (way.length() * 2.0));
        for (int i = 1; i < steps; i++) {
            Vec3 at = head.add(way.scale((double) i / steps)).offsetRandom(this.random, 0.4F);
            puff(level, Puff.orb(0xF2E659, 1.6, 12), at, way.normalize().scale(0.05));
        }
    }

    /** Procura um canto longe da briga, dentro do bosque, de onde quem ataca o Umvuthi não a veja. */
    private boolean findRefuge() {
        BlockPos center = this.hasHome() ? this.getHomePosition() : this.getTarget() != null ? this.getTarget().blockPosition() : this.blockPosition();
        LivingEntity foe = this.getTarget() instanceof Mob mob ? mob.getTarget() : null;
        boolean found = false;
        for (int i = 0; i < 50; i++) {
            double radius = Math.pow(this.random.nextFloat(), 1.35) * 25.0, angle = this.random.nextFloat() * Mth.TWO_PI;
            BlockPos at = center.offset((int) (Math.cos(angle) * radius), Mth.nextInt(this.random, 0, 15) * Mth.nextInt(this.random, -1, 1), (int) (Math.sin(angle) * radius));
            Vec3 spot = Vec3.atBottomCenterOf(at);
            AABB box = this.getBoundingBox().move(spot.subtract(this.position()));
            // carregado não basta: onde o mundo não anda, ela pararia no meio do pulo
            if (!(this.level() instanceof ServerLevel level) || !level.isPositionEntityTicking(at) || !this.level().getBlockState(at.below()).isSolid() || !this.level().noCollision(this, box) || !this.level().getEntitiesOfClass(Umvuthi.class, box.inflate(7.0)).isEmpty()) continue;
            this.destination = spot;
            if (this.attempts >= 3) found = true;
            if (!this.level().getEntitiesOfClass(Umvuthana.class, box.inflate(5.0), one -> one != this && one.role == Role.CRANE).isEmpty()) continue;
            if (this.attempts >= 2) found = true;
            if (this.level().hasNearbyAlivePlayer(spot.x, spot.y, spot.z, 5.0) || this.level().containsAnyLiquid(box)) continue;
            if (this.attempts >= 1) found = true;
            if (foe == null || this.level().clip(new ClipContext(spot.add(0.0, this.getEyeHeight(), 0.0), foe.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK) return true;
        }
        if (++this.attempts > 3) this.teleported = true;
        return found;
    }

    private static final class Blink extends Goal {
        private final Umvuthana self;

        Blink(Umvuthana self) {
            this.self = self;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.self.getTarget();
            if (!this.self.isAwake() || !(target instanceof Umvuthi) || this.self.blinking() || !this.self.idle() && !this.self.healing()) return false;
            return (!this.self.teleported || this.self.distanceTo(target) < 11.0F && this.self.random.nextInt(10) == 0) && this.self.findRefuge();
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            this.self.teleported = true;
            this.self.animate(MowzAnim.TRIBE_TELEPORT_START);
        }
    }

    private boolean healing() {
        return this.anim() == MowzAnim.TRIBE_HEAL_START || this.anim() == MowzAnim.TRIBE_HEAL_LOOP || this.anim() == MowzAnim.TRIBE_HEAL_END;
    }

    private boolean blinking() {
        return this.anim() == MowzAnim.TRIBE_TELEPORT_START || this.anim() == MowzAnim.TRIBE_TELEPORT_LOOP || this.anim() == MowzAnim.TRIBE_TELEPORT_END;
    }

    // ---------------------------------------------------------------- os golpes

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        switch (anim) {
            case TRIBE_EMERGE -> {
                if (tick == 5) this.sound("umvuthana.emerge", 1.0F, 1.0F);
                if (tick == 10) this.mark(ACTIVE, true);
            }
            case TRIBE_RETRACT -> {
                if (tick == anim.ticks) this.backToMask(level);
            }
            case TRIBE_ALERT -> {
                if (tick == 1 + this.tickCount % 7) this.sound("umvuthana.alert", this.getSoundVolume(), this.getVoicePitch());
                this.face(this.getTarget(), 30.0F);
            }
            case TRIBE_ROAR -> {
                if (tick == 2) this.sound("umvuthana.roar", this.getSoundVolume() + 0.5F, this.getVoicePitch());
            }
            case TRIBE_ATTACK -> {
                if (tick == 1) this.sound("umvuthana.attack" + (1 + this.random.nextInt(3)), 1.0F, Mth.randomBetween(this.random, 0.9F, 1.1F));
                if (tick < 13) this.face(this.getTarget(), 30.0F);
                if (tick == 5) this.setDeltaMovement(this.getDeltaMovement().add(this.getForward().normalize().scale(0.5)));
                if (tick == 13) this.claw(level, 3.0F, 1.0F, 1.0F);
            }
            case TRIBE_BLOCK_COUNTER -> {
                if (tick == 1) this.sound("umvuthana.attack_big", 1.0F, Mth.randomBetween(this.random, 0.9F, 1.1F));
                if (tick == 5) this.setDeltaMovement(this.getDeltaMovement().add(this.getForward().normalize().scale(1.6 * (this.getTarget() == null ? 1.0 : Math.clamp(this.distanceTo(this.getTarget()) / 2.0 - 1.0, 0.0, 1.0)))));
                if (tick == 7) this.claw(level, 2.2F, 1.2F, 3.0F);
            }
            case TRIBE_BLOCK -> this.face(this.getTarget(), 30.0F);
            case TRIBE_HEAL_START -> {
                if (tick == 6) this.sound("umvuthana.healstart" + (1 + this.random.nextInt(3)), 4.0F, 1.0F);
                if (tick >= 6) this.shine(level, tick);
            }
            case TRIBE_HEAL_LOOP -> this.shine(level, tick);
            case TRIBE_TELEPORT_START -> {
                if (tick == 2) this.sound("umvuthana.teleport" + (1 + this.random.nextInt(3)), 3.0F, 1.0F);
                if (tick == 4) this.sparks(level);
                if (tick == 5) level.sendParticles(Puff.of(Puff.Sprite.SUN, 0xFFFFFF, 1.8, 1.8, 15).fade(Puff.Fade.NONE), this.getX(), this.getY() + 1.2, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            }
            case TRIBE_TELEPORT_LOOP -> {
                double t = 0.5 - 0.5 * Math.cos((double) tick / anim.ticks * Math.PI);
                Vec3 at = this.from.lerp(this.destination, t);
                this.teleportTo(at.x, at.y, at.z);
                this.setDeltaMovement(Vec3.ZERO);
                level.sendParticles(Puff.of(Puff.Sprite.SUN, 0xFFFFFF, 1.6, 0.2, 8), this.getX(), this.getY() + 1.2, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            }
            case TRIBE_TELEPORT_END -> {
                if (tick == 2) this.sound("umvuthana.teleport" + (1 + this.random.nextInt(3)), 3.0F, 1.2F);
                if (tick == 4) this.sparks(level);
            }
            case TRIBE_DIE -> {
                if (tick == 1) this.sound("umvuthana.hurt", this.getSoundVolume(), this.getVoicePitch());
                if (tick == 15) this.sound("umvuthana.retract", this.getSoundVolume(), 1.0F);
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        switch (anim) {
            case TRIBE_ALERT -> {
                if (this.random.nextFloat() < 0.2F) this.animate(MowzAnim.TRIBE_ROAR);
            }
            case TRIBE_HEAL_START -> this.animate(this.tends(this.getTarget()) ? MowzAnim.TRIBE_HEAL_LOOP : MowzAnim.TRIBE_HEAL_END);
            case TRIBE_TELEPORT_START -> {
                this.from = this.position();
                this.animate(MowzAnim.TRIBE_TELEPORT_LOOP);
            }
            case TRIBE_TELEPORT_LOOP -> {
                this.getNavigation().stop();
                this.animate(MowzAnim.TRIBE_TELEPORT_END);
            }
            case TRIBE_BLOCK_COUNTER -> this.setPermanentlyInvulnerable(false);
            default -> { }
        }
    }

    private void sparks(ServerLevel level) {
        for (int i = 0; i < 25; i++) {
            Vec3 way = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize().scale(0.24 + 0.12 * this.random.nextFloat());
            puff(level, Puff.of(Puff.Sprite.PIXEL, 0xFAF063, 0.4, 0.05, 6 + this.random.nextInt(4)).moving(0.8, 0.0, 0.0), this.position().add(0.0, 1.2, 0.0), way);
        }
    }

    /** As garras: o alvo e só ele, se ainda estiver ao alcance. */
    private void claw(ServerLevel level, float range, float power, float push) {
        LivingEntity target = this.getTarget();
        if (target == null || this.distanceTo(target) - target.getBbWidth() / 2.0F > range) return;
        if (this.strike(level, target, power, 1.0F, 0.0F) && push > 1.0F) target.knockback(push * 0.5, this.getX() - target.getX(), this.getZ() - target.getZ(), this.damageSources().mobAttack(this), 0.0F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.anim() == MowzAnim.TRIBE_RETRACT || source.is(DamageTypes.HOT_FLOOR)) return false;
        boolean away = !source.is(DamageTypes.FELL_OUT_OF_WORLD) && !source.is(DamageTypes.GENERIC_KILL);
        // a Garça não se machuca antes de achar o canto dela
        if (this.role == Role.CRANE && away && this.dying != 0 && this.dying != -1) away = false;
        if (this.role == Role.CRANE && away && !source.is(DamageTypes.MAGIC) && (!this.isAwake() || !this.teleported || this.blinking())) return false;
        Entity foe = source.getEntity();
        boolean ready = this.idle() || this.anim() == MowzAnim.TRIBE_HURT || this.anim() == MowzAnim.TRIBE_BLOCK;
        if (this.mask() == Mask.FURY && this.isAwake() && ready && foe instanceof LivingEntity && !source.is(DamageTypeTags.BYPASSES_ARMOR) && Math.abs(this.angleTo(foe)) <= 110.0F) {
            this.sound("wroughtnaut.undamaged", 0.4F, 2.0F);
            if (foe == this.getTarget() && this.random.nextFloat() < this.blocks / 5.0F && this.distanceTo(foe) < 4.0F) {
                this.blocks = 0;
                this.setPermanentlyInvulnerable(true);
                this.animate(MowzAnim.TRIBE_BLOCK_COUNTER);
            } else {
                this.blocks++;
                this.animate(MowzAnim.TRIBE_BLOCK);
            }
            if (this.getTarget() == null && huntable((LivingEntity) foe)) this.setTarget((LivingEntity) foe);
            return false;
        }
        if (this.anim() == MowzAnim.TRIBE_HURT) this.setPermanentlyInvulnerable(false);
        boolean side = this.random.nextBoolean();
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) {
            this.mark(SIDE, side);
            this.setTradingPlayer(null);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        this.setTradingPlayer(null);
        // quem a derrubou se vira contra o Umvuthi outra vez
        if (this.role == Role.CRANE && this.getTarget() instanceof Umvuthi chief) {
            for (Mob mob : this.level().getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(30.0), other -> other.getTarget() == this)) mob.setTarget(chief);
        }
        super.die(source);
    }

    /** O Umvuthi morreu: cada um cai logo depois. */
    void mourn() {
        if (this.devoted() && this.isAlive()) {
            this.teleported = true;
            this.dying = this.random.nextInt(20) + 1;
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float damage, DamageSource source) {
        return this.isAwake() && super.causeFallDamage(distance, damage, source);
    }

    @Override
    public boolean isPickable() {
        return this.isAwake() && super.isPickable();
    }

    // ---------------------------------------------------------------- de volta à máscara

    private void retract() {
        if (!this.isAwake() || this.anim() == MowzAnim.TRIBE_RETRACT) return;
        this.animate(MowzAnim.TRIBE_RETRACT);
        this.sound("umvuthana.retract", 1.0F, 1.0F);
    }

    private void backToMask(ServerLevel level) {
        ItemStack mask = this.stored.isEmpty() ? new ItemStack(TribeItems.mask(this.mask())) : this.stored.copy();
        mask.setDamageValue((int) Math.ceil((1.0F - this.getHealth() / this.getMaxHealth()) * mask.getMaxDamage()));
        if (this.getCustomName() != null) mask.set(DataComponents.CUSTOM_NAME, this.getCustomName());
        ItemEntity drop = this.spawnAtLocation(level, mask, 1.5F);
        if (drop != null) drop.setNoPickUpDelay();
        this.discard();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.role == Role.FOLLOWER && player.getUUID().equals(this.leaderId)) {
            if (this.level() instanceof ServerLevel) this.retract();
            return InteractionResult.SUCCESS;
        }
        if (this.role != Role.NATIVE || hand != InteractionHand.MAIN_HAND || !this.isAlive() || !TribeItems.isMask(player.getItemBySlot(EquipmentSlot.HEAD))) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel) {
            if (this.customer != null || this.getTarget() != null || this.offers == null) return InteractionResult.PASS;
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), 1);
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- a troca

    private record Bargain(Item price, int count, ItemLike goods, int amount, int weight) {}

    /** O que eles trocam, com o peso de cada proposta. */
    private static List<Bargain> bargains() {
        Item gold = Items.GOLD_NUGGET;
        return List.of(new Bargain(gold, 4, TribeItems.CLAWED_LOG, 1, 9), new Bargain(gold, 7, TribeItems.CLAWED_LOG, 2, 9), new Bargain(gold, 5, Items.COOKED_CHICKEN, 2, 2), new Bargain(gold, 4, Items.COOKED_CHICKEN, 1, 2),
                new Bargain(gold, 7, Items.COOKED_PORKCHOP, 2, 2), new Bargain(gold, 4, Items.COOKED_PORKCHOP, 1, 2), new Bargain(gold, 1, Items.FEATHER, 4, 2), new Bargain(gold, 1, Items.STICK, 12, 2),
                new Bargain(gold, 3, Items.CAMPFIRE, 1, 2), new Bargain(Items.MELON_SLICE, 3, gold, 5, 2), new Bargain(Items.CHICKEN, 1, gold, 3, 2), new Bargain(Items.CHICKEN, 1, gold, 4, 2), new Bargain(Items.PORKCHOP, 1, gold, 6, 2),
                new Bargain(Items.BEETROOT, 3, gold, 6, 2), new Bargain(Items.SALMON, 2, gold, 8, 1), new Bargain(Items.COD, 2, gold, 7, 1), new Bargain(Items.FLINT, 2, Items.FEATHER, 5, 2), new Bargain(Items.FEATHER, 5, Items.FLINT, 2, 2),
                new Bargain(Items.ACACIA_SAPLING, 2, gold, 4, 2), new Bargain(Items.BONE, 3, gold, 4, 1), new Bargain(Items.BONE, 2, gold, 2, 1));
    }

    private void newOffer() {
        List<Bargain> all = bargains();
        int roll = this.random.nextInt(all.stream().mapToInt(Bargain::weight).sum());
        for (Bargain one : all) {
            roll -= one.weight;
            if (roll >= 0) continue;
            this.offers = new MerchantOffers();
            this.offers.add(new MerchantOffer(new ItemCost(one.price, one.count), new ItemStack(one.goods, one.amount), Integer.MAX_VALUE, 0, 0.0F));
            break;
        }
        this.offering = 6000 + this.random.nextInt(18001);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        Player before = this.customer;
        this.customer = player;
        if (player == null && before instanceof net.minecraft.server.level.ServerPlayer server && server.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu) server.closeContainer();
    }

    @Override
    public @Nullable Player getTradingPlayer() {
        return this.customer;
    }

    @Override
    public MerchantOffers getOffers() {
        return this.offers == null ? this.offers = new MerchantOffers() : this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        this.sound("umvuthana.idle" + (1 + this.random.nextInt(8)), 1.0F, 1.0F);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        SoundEvent sound = mowzSound("umvuthana.idle1");
        return sound != null ? sound : SoundEvents.ITEM_PICKUP;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide();
    }

    @Override
    public boolean stillValid(Player player) {
        return this.customer == player && this.isAlive() && player.isAlive() && this.distanceTo(player) < 8.0F;
    }

    // ---------------------------------------------------------------- sons, saque e gravação

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (!this.isAwake() || this.anim() == MowzAnim.TRIBE_RETRACT || this.role == Role.FOLLOWER && this.random.nextBoolean()) return null;
        return mowzSound("umvuthana.idle" + (1 + this.random.nextInt(8)));
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return this.isAwake() ? mowzSound("umvuthana.hurt") : null;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return mowzSound("umvuthana.die");
    }

    @Override
    protected String lootName() {
        return this.role == Role.FOLLOWER ? "" : "umvuthana_" + this.mask().id();
    }

    @Override
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || this.role == Role.NATIVE || this.role == Role.CRANE || this.role == Role.FOLLOWER || this.leader != null;
    }

    /** O bando some junto com o Falcão. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason == RemovalReason.DISCARDED && this.role == Role.RAPTOR && !this.level().isClientSide()) List.copyOf(this.pack).forEach(Entity::discard);
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Mask", this.mask().ordinal());
        output.putInt("Role", this.role.ordinal());
        output.putBoolean("Awake", this.isAwake());
        output.putInt("Offering", this.offering);
        output.storeNullable("Offers", MerchantOffers.CODEC, this.offers);
        output.storeNullable("Leader", UUIDUtil.CODEC, this.leaderId);
        output.storeNullable("Misbehaved", UUIDUtil.CODEC, this.misbehaved);
        if (!this.stored.isEmpty()) output.store("StoredMask", ItemStack.CODEC, this.stored);
        output.store("Teleported", Codec.BOOL, this.teleported);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setMask(Mask.values()[Math.clamp(input.getIntOr("Mask", this.mask().ordinal()), 0, 5)]);
        this.role = Role.values()[Math.clamp(input.getIntOr("Role", this.role.ordinal()), 0, 4)];
        this.mark(ACTIVE, input.getBooleanOr("Awake", false));
        this.offering = input.getIntOr("Offering", 0);
        this.offers = input.read("Offers", MerchantOffers.CODEC).orElse(null);
        this.leaderId = input.read("Leader", UUIDUtil.CODEC).orElse(null);
        this.misbehaved = input.read("Misbehaved", UUIDUtil.CODEC).orElse(null);
        this.stored = input.read("StoredMask", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        this.teleported = input.getBooleanOr("Teleported", true);
        if (this.role == Role.FOLLOWER) this.xpReward = 0;
        if (!this.level().isClientSide()) this.chooseGoals();
    }

    // ---------------------------------------------------------------- desenho

    /** Sai voando da mão do Umvuthi, enrolado: a Garça ainda vai procurar o canto dela. */
    void thrown() {
        this.teleported = this.role != Role.CRANE;
        this.mark(ACTIVE, false);
    }

    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        boolean moves = this.walkAnimation.speed(partialTick) > 0.05F, angry = this.isAggressive();
        look.pose = !this.isAwake() ? this.onGround() || this.isInWater() ? "inactive" : "tumble" : (moves ? "walk_" : "idle_") + (angry ? "aggressive" : "neutral");
        if (this.isAwake() && !this.healing() && this.isAlive()) look.loops.add("mask_twitch");
        look.clip = switch (this.anim()) {
            case TRIBE_HURT -> "hurt_" + (look.side ? "right" : "left") + (angry ? "_aggressive" : "_neutral");
            case TRIBE_ATTACK -> look.side ? "attack_slash_right" : "attack_slash_left";
            default -> "";
        };
        look.mask = this.mask().id();
        look.texture = this.mask().elite() ? "mowz/umvuthana_elite" : "mowz/umvuthana";
        look.sun = this.isAwake() && this.deathTime < 20 && this.anim() != MowzAnim.TRIBE_TELEPORT_LOOP;
        for (int i = 0; i < this.gait.length; i++) look.values[i] = Mth.lerp(partialTick, this.gaitO[i], this.gait[i]);
        look.headLook = this.isAwake() && this.isAlive();
    }

    // ---------------------------------------------------------------- objetivos

    /** Sai de baixo de um raio de sol que vai cair. */
    private static final class FleeSunstrike extends Goal {
        private final Umvuthana self;
        private @Nullable Vec3 away;

        FleeSunstrike(Umvuthana self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            for (Sunstrike strike : this.self.level().getEntitiesOfClass(Sunstrike.class, this.self.getBoundingBox().inflate(3.0), Sunstrike::strikes)) {
                Vec3 out = this.self.position().subtract(strike.position()).multiply(1.0, 0.0, 1.0);
                this.away = this.self.position().add((out.lengthSqr() < 0.01 ? this.self.getForward() : out).normalize().scale(4.0));
                return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.self.getNavigation().isDone();
        }

        @Override
        public void start() {
            this.self.getNavigation().moveTo(this.away.x, this.away.y, this.away.z, 0.7);
        }
    }

    /** Quem apanha chama a tribo toda, mais longe que os outros bichos. */
    static final class Avenge extends HurtByTargetGoal {
        Avenge(MowzieCreature self) {
            super(self);
            this.setAlertOthers();
        }

        @Override
        protected double getFollowDistance() {
            return super.getFollowDistance() * 1.7;
        }

        @Override
        protected void alertOthers() {
            LivingEntity foe = this.mob.getLastHurtByMob();
            if (foe == null) return;
            double far = this.getFollowDistance();
            for (MowzieCreature one : this.mob.level().getEntitiesOfClass(MowzieCreature.class, this.mob.getBoundingBox().inflate(far, 10.0, far))) {
                boolean kin = one instanceof Umvuthi || one instanceof Umvuthana brother && brother.devoted() && brother.role != Role.CRANE;
                if (one != this.mob && kin && one.getTarget() == null && !one.isAlliedTo(foe)) one.setTarget(foe);
            }
        }
    }

    /** Ronda o alvo a seis blocos e meio, de lado, e de vez em quando entra para arranhar. */
    private static final class Circle extends Goal {
        private static final float RADIUS = 6.5F;
        private final Umvuthana self;
        private boolean chasing, attacking;
        private int waited;

        Circle(Umvuthana self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.self.getTarget() != null && !this.self.tends(this.self.getTarget()) && this.self.isAwake();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.self.setAggressive(true);
            this.waited = this.self.random.nextInt(80);
        }

        @Override
        public void stop() {
            this.self.setAggressive(false);
            this.self.setXxa(0.0F);
            this.self.getMoveControl().strafe(0.0F, 0.0F);
            this.attacking = false;
        }

        @Override
        public void tick() {
            Umvuthana self = this.self;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            if (this.waited < ATTACK_WAIT) this.waited++;
            double far = self.distanceTo(target);
            if (this.chasing && far <= RADIUS) this.chasing = false;
            else if (!this.chasing && far >= RADIUS + 2.0F) this.chasing = true;
            if (this.chasing) {
                self.setXxa(0.0F);
                self.getNavigation().moveTo(target, 0.6);
                self.getLookControl().setLookAt(target, 30.0F, 30.0F);
                return;
            }
            if (!this.attacking && self.idle()) this.circle(self, target, far);
            int wait = self.attackWait();
            if (self.random.nextInt(wait) == 0 && this.waited >= Math.min(wait, ATTACK_WAIT) && self.getSensing().hasLineOfSight(target)) this.attacking = true;
            if (!this.attacking || !self.idle()) return;
            self.setXxa(0.0F);
            self.getNavigation().moveTo(target, 0.5);
            self.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (far <= 3.75 && self.getSensing().hasLineOfSight(target)) {
                this.attacking = false;
                this.waited = 0;
                self.mark(SIDE, self.random.nextBoolean());
                self.animate(MowzAnim.TRIBE_ATTACK);
            }
        }

        private void circle(Umvuthana self, LivingEntity target, double far) {
            LivingEntity leader = self.leader;
            int size = self.packSize(), ticks = leader instanceof Umvuthana raptor ? raptor.circleTick : leader != null ? leader.tickCount : self.circleTick;
            double angle = 0.3 * ticks / RADIUS + (size < 0 ? 0.0 : (self.index + 1) * Mth.TWO_PI / (size + 1));
            Vec3 spot = target.position().add(RADIUS * Math.cos(angle), 0.0, RADIUS * Math.sin(angle));
            double off = self.position().distanceTo(spot);
            if (off > 1.5) {
                self.setXxa(0.0F);
                self.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.53);
                self.getLookControl().setLookAt(target, 30.0F, 30.0F);
                return;
            }
            self.getNavigation().stop();
            Vec3 toTarget = target.position().subtract(self.position()).multiply(1.0, 0.0, 1.0).normalize(), toSpot = spot.subtract(self.position()).multiply(1.0, 0.0, 1.0).normalize();
            float front = far > RADIUS + 0.5 ? 0.5F : far < RADIUS - 0.5 ? -0.5F : 0.0F, side = (float) (Math.signum(toTarget.cross(toSpot).y) * 0.5 * Math.min(Math.pow(off / 1.5, 0.7), 1.0));
            self.getMoveControl().strafe(front, side);
            self.lookAt(target, 30.0F, 30.0F);
            if (self.random.nextFloat() < 0.002F) self.animate(MowzAnim.TRIBE_ROAR);
        }
    }

    /** O Falcão nasce sozinho longe de outro bando, de aldeões, do Umvuthi e de bichos mansos. */
    static boolean alone(ServerLevelAccessor level, BlockPos pos) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(30.0, 10.0, 30.0), one -> one instanceof Umvuthana hunter && hunter.role == Role.RAPTOR || one instanceof Villager || one instanceof Umvuthi || one instanceof Animal).isEmpty();
    }
}
