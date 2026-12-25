package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.MyrmexBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.MyrmexItems;
import org.jspecify.annotations.Nullable;

/**
 * O que os myrmex têm em comum: nascem larva, viram pupa e depois adulto; sobem pela parede; sabem de que colônia são e
 * andam pelos túneis dela; e tratam cada jogador conforme o que ele fez à colônia.
 */
public abstract class Myrmex extends IceCreature implements Merchant {
    public static final int DESERT = 0, JUNGLE = 1;

    public enum Stage { LARVA, PUPA, ADULT }

    private static final int YOUNG = OWN, PUPATED = OWN << 1, CLIMBING = OWN << 2;
    /** A marca livre para cada casta. */
    protected static final int SPECIAL = OWN << 3;
    /** Quanto dura cada fase da infância, em ticks. */
    static final int STAGE_TICKS = 12000;
    private static final int RESTOCK = 2400;

    private @Nullable UUID hiveId;
    private @Nullable Hive hive;
    private int grown, hiveRest, restock;
    private Stage shown = Stage.ADULT;
    private @Nullable Player customer;
    private @Nullable MerchantOffers offers;

    protected Myrmex(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    // ---------------------------------------------------------------- a casta

    /** O peso dela na colônia: quanto custa ao jogador bater nela. */
    protected abstract int rank();

    /** O veneno da ferroada, e quanto ela dura. */
    protected MobEffectInstance venom() {
        return new MobEffectInstance(MobEffects.POISON, 200, 2);
    }

    protected float stingShare() {
        return 1.0F;
    }

    /** Só ataca o que passa se não tiver coisa melhor para fazer. */
    protected boolean hunts() {
        return true;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new Barter());
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        this.registerDuties();
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new Defend());
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, true, (other, level) -> other instanceof Player player && this.isEnemy(player)));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 20, true, true,
                (other, level) -> this.hunts() && !(other instanceof Enemy) && !(other instanceof Player) && !this.isAlliedTo(other)));
    }

    /** O serviço de cada casta. */
    protected abstract void registerDuties();

    // ---------------------------------------------------------------- a raça e a idade

    public final boolean isJungle() {
        return this.getVariant() == JUNGLE;
    }

    public final Stage stage() {
        return !this.marked(YOUNG) ? Stage.ADULT : this.marked(PUPATED) ? Stage.PUPA : Stage.LARVA;
    }

    public final void setStage(Stage stage) {
        this.mark(YOUNG, stage != Stage.ADULT);
        this.mark(PUPATED, stage == Stage.PUPA);
        this.grown = 0;
        this.refreshDimensions();
    }

    public final boolean isGrown() {
        return !this.marked(YOUNG);
    }

    @Override
    public boolean isBaby() {
        return !this.isGrown();
    }

    @Override
    public float getAgeScale() {
        return switch (this.stage()) {
            case LARVA -> 0.5F;
            case PUPA -> 0.75F;
            case ADULT -> 1.0F;
        };
    }

    /** Larva e pupa não saem do lugar: alguém as carrega. */
    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || !this.isGrown();
    }

    private void grow(ServerLevel level) {
        if (++this.grown >= STAGE_TICKS) {
            this.setStage(this.stage() == Stage.LARVA ? Stage.PUPA : Stage.ADULT);
            if (this.isGrown()) this.stopRiding();
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TURTLE_EGG_HATCH, this.getSoundSource(), 1.0F, 0.8F);
        }
        if (this.idle() && this.random.nextInt(150) == 0) this.animate(MowzAnim.MYRMEX_PUPA_WIGGLE);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.stage = this.stage().ordinal();
        look.carrying = this.isVehicle();
    }

    // ---------------------------------------------------------------- a colônia

    public final @Nullable UUID hiveId() {
        return this.hiveId;
    }

    /** Só no servidor; nula para quem não tem colônia. */
    public final @Nullable Hive hive() {
        if (this.hiveId == null || !(this.level() instanceof ServerLevel level)) return null;
        if (this.hive != null && this.hive.owner == null) this.hive = null;
        if (this.hive == null && this.hiveRest-- <= 0) {
            this.hive = Hives.of(level).get(this.hiveId);
            this.hiveRest = 20;
        }
        return this.hive;
    }

    public final void join(@Nullable UUID id) {
        this.hiveId = id;
        this.hive = null;
        this.hiveRest = 0;
    }

    protected final @Nullable Nest nest() {
        Hive hive = this.hive();
        return hive == null ? null : hive.nest();
    }

    /** Dentro dos túneis de casa. */
    protected final boolean isInside() {
        Nest nest = this.nest();
        return nest != null && nest.covers(this.position());
    }

    static boolean isNight(Level level) {
        return level.isDarkOutside();
    }

    public final boolean isHiveMate(Entity other) {
        if (other instanceof Myrmex mate) return this.hiveId != null && this.hiveId.equals(mate.hiveId);
        return other instanceof MyrmexEgg egg && egg.isJungle() == this.isJungle();
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return this.isHiveMate(other) || super.considersEntityAsAlly(other);
    }

    /** O jogador que a colônia odeia; sem colônia, ela não tem nada contra ninguém. */
    public final boolean isEnemy(Player player) {
        Hive hive = this.hive();
        return hive != null && hive.hates(player);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isHiveMate(target) && super.canAttack(target);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!this.isGrown()) {
            if (source.is(DamageTypes.IN_WALL)) return false;
            this.animate(MowzAnim.MYRMEX_PUPA_WIGGLE);
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt) return false;
        this.setTradingPlayer(null);
        Hive hive = this.hive();
        if (hive != null && source.getEntity() instanceof LivingEntity foe && !this.isHiveMate(foe) && !(foe instanceof Player player && player.hasInfiniteMaterials())) {
            hive.resents(foe, level.getGameTime());
            if (foe instanceof Player player) {
                hive.regard(player, -5 * Math.max(1, this.rank()));
                if (this.isAlive()) this.puff(ParticleTypes.ANGRY_VILLAGER, 5);
            }
        }
        return true;
    }

    @Override
    public void die(DamageSource source) {
        this.setTradingPlayer(null);
        Hive hive = this.hive();
        if (hive != null) {
            hive.loses(this.getUUID());
            if (hive.size() == 0 && this.level() instanceof ServerLevel level) Hives.of(level).end(hive.id());
            if (source.getEntity() instanceof Player player && !player.hasInfiniteMaterials()) hive.regard(player, -15);
        }
        super.die(source);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        int breed = this.getVariant();
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        if (this.hiveId != null) {
            // quem a pôs no mundo já disse de que raça e de que colônia ela é
            this.setVariant(breed);
        } else {
            Hive near = level instanceof ServerLevel server ? Hives.of(server).nearest(this.blockPosition(), 64.0) : null;
            if (near != null) this.join(near.id());
            this.setVariant((near != null ? near.nest().jungle() : level.getBiome(this.blockPosition()).is(BiomeTags.IS_JUNGLE) || this.random.nextInt(4) == 0) ? JUNGLE : DESERT);
        }
        return data;
    }

    // ---------------------------------------------------------------- o dia a dia

    @Override
    protected void tickBody() {
        if (this.stage() != this.shown) {
            this.shown = this.stage();
            this.refreshDimensions();
        }
        if (!(this.level() instanceof ServerLevel level)) return;
        // no teto ela larga a parede, como no original
        this.mark(CLIMBING, this.horizontalCollision && (this.onGround() || !this.verticalCollision) && this.isGrown());
        if (this.isDeadOrDying()) return;
        if (!this.isGrown()) this.grow(level);
    }

    @Override
    public boolean onClimbable() {
        return this.marked(CLIMBING) || super.onClimbable();
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        PathNavigation navigation = new Tunnels(this, level);
        navigation.setMaxVisitedNodesMultiplier(4.0F);
        return navigation;
    }

    /**
     * Sobe paredes para chegar aonde quer. A do jogo segue empurrando contra a parede depois que ela desiste do passeio, e
     * a formiga ficava presa lá em cima; esta para quando mandam parar.
     */
    private static final class Tunnels extends WallClimberNavigation {
        private boolean halted;

        Tunnels(Mob mob, Level level) {
            super(mob, level);
        }

        @Override
        public Path createPath(BlockPos pos, int reach) {
            this.halted = false;
            return super.createPath(pos, reach);
        }

        @Override
        public Path createPath(Entity target, int reach) {
            this.halted = false;
            return super.createPath(target, reach);
        }

        @Override
        public void stop() {
            super.stop();
            this.halted = true;
        }

        @Override
        public void tick() {
            if (!this.halted || !this.isDone()) super.tick();
        }
    }

    @Override
    protected void tickMind(ServerLevel level) {
        Hive hive = this.hive();
        if (hive != null && this.tickCount % 40 == 0) hive.hears(this.getUUID());
        if (!this.isGrown()) return;
        LivingEntity target = this.getTarget();
        if (target != null && (this.isHiveMate(target) || target instanceof Player player && hive != null && !hive.hates(player) && this.getLastHurtByMob() != player)) this.setTarget(null);
        if (this.getHealth() < this.getMaxHealth() && this.tickCount % 500 == 0 && this.isOnResin()) {
            this.heal(1.0F);
            this.puff(ParticleTypes.HAPPY_VILLAGER, 5);
        }
        this.tickShop();
    }

    protected final boolean isOnResin() {
        BlockPos below = this.getBlockPosBelowThatAffectsMyMovement();
        return this.level().getBlockState(below).is(MyrmexBlocks.HOUSE);
    }

    protected final void puff(net.minecraft.core.particles.ParticleOptions particle, int count) {
        if (this.level() instanceof ServerLevel level) level.sendParticles(particle, this.getX(), this.getY(0.8), this.getZ(), count, this.getBbWidth() * 0.4, 0.3, this.getBbWidth() * 0.4, 0.02);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speed) {
        if (!state.is(MyrmexBlocks.HOUSE)) super.makeStuckInBlock(state, speed);
    }

    // ---------------------------------------------------------------- golpes

    /** Morde ou ferroa; quem fere é o gesto. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.isGrown() && this.idle()) this.animate(this.random.nextBoolean() ? MowzAnim.MYRMEX_STING : MowzAnim.MYRMEX_BITE);
        return true;
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        boolean sting = anim == MowzAnim.MYRMEX_STING;
        if (tick != 6 || !sting && anim != MowzAnim.MYRMEX_BITE) return;
        this.cry(sting ? "myrmex_sting" : "myrmex_bite", 1.0F, 1.0F);
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || !this.isInReach(target)) return;
        if (this.bite(level, target, sting ? this.stingShare() : 1.0F) && sting) target.addEffect(this.venom(), this);
    }

    /** Ao alcance da boca, contando o corpo dos dois. */
    protected final boolean isInReach(LivingEntity target) {
        return this.getBoundingBox().inflate(1.4, 0.8, 1.4).intersects(target.getBoundingBox());
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return this.isInReach(target);
    }

    // ---------------------------------------------------------------- andar pelos túneis

    /** Vai de ponto em ponto da planta até onde mandarem. */
    protected final class Errand extends Goal {
        private static final int PATIENCE = 500;
        private final double speed;
        private final ToIntFunction<Nest> aim;
        private final BooleanSupplier wanted;
        private final Runnable arrived;
        private int to = -1, next, spent;

        /** {@code aim} escolhe o ponto, ou -1 para não ir; {@code wanted} diz se ainda vale a pena; {@code arrived} é a chegada. */
        Errand(double speed, BooleanSupplier wanted, ToIntFunction<Nest> aim, Runnable arrived) {
            this.speed = speed;
            this.aim = aim;
            this.wanted = wanted;
            this.arrived = arrived;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Nest nest = Myrmex.this.nest();
            if (nest == null || Myrmex.this.getTarget() != null || Myrmex.this.customer != null || !this.wanted.getAsBoolean()) return false;
            this.to = this.aim.applyAsInt(nest);
            return this.to >= 0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.to >= 0 && this.spent < PATIENCE && Myrmex.this.nest() != null && Myrmex.this.getTarget() == null && Myrmex.this.customer == null && this.wanted.getAsBoolean();
        }

        @Override
        public void start() {
            Nest nest = Myrmex.this.nest();
            this.next = nest == null ? 0 : nest.nearest(Myrmex.this.position());
            this.spent = 0;
        }

        @Override
        public void stop() {
            this.to = -1;
            Myrmex.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Nest nest = Myrmex.this.nest();
            if (nest == null) return;
            this.spent++;
            Vec3 at = nest.at(this.next), way = at.subtract(Myrmex.this.position());
            double near = 1.6 + Myrmex.this.getBbWidth() / 2.0;
            if (way.horizontalDistanceSqr() < near * near && Math.abs(way.y) < 2.5) {
                if (this.next == this.to) {
                    this.to = -1;
                    this.arrived.run();
                    return;
                }
                this.next = nest.step(this.next, this.to);
                this.spent = 0;
                at = nest.at(this.next);
            } else if (!Myrmex.this.getNavigation().isDone() && this.spent % 20 != 0) return;
            Myrmex.this.getNavigation().moveTo(at.x, at.y, at.z, this.speed);
        }
    }

    /** Um passeio pelas salas, para quem não tem serviço. */
    protected final Goal stroll(double speed, BooleanSupplier wanted) {
        return new Errand(speed, () -> wanted.getAsBoolean() && this.isInside(), nest -> this.random.nextInt(60) != 0 ? -1 : nest.any(Nest.Spot.values()[this.random.nextInt(5)], this.random), () -> { });
    }

    /** De volta para casa. */
    protected final Goal homecoming(double speed, BooleanSupplier wanted) {
        return new Errand(speed, () -> wanted.getAsBoolean() && !this.isInside(), nest -> {
            int rest = nest.any(Nest.Spot.REST, this.random);
            return rest >= 0 ? rest : 0;
        }, () -> { });
    }

    /** Para fora, pela boca que der. */
    protected final Goal outing(double speed, BooleanSupplier wanted) {
        return new Errand(speed, () -> wanted.getAsBoolean() && this.isInside(), nest -> nest.any(Nest.Spot.GATE, this.random), () -> { });
    }

    /** Vai em cima de quem atacou a colônia, ou do jogador odiado que entrou nela. */
    private final class Defend extends TargetGoal {
        private static final double RANGE = 40.0;
        private @Nullable LivingEntity foe;

        Defend() {
            super(Myrmex.this, false, false);
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            Hive hive = Myrmex.this.hive();
            // o jogo só pergunta tick sim, tick não: a conta tem de valer para os dois
            if (hive == null || Myrmex.this.tickCount % 10 > 1) return false;
            this.foe = hive.foe(Myrmex.this, RANGE, Myrmex.this.level().getGameTime());
            return this.foe != null && this.canAttack(this.foe, net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT.copy().range(RANGE).ignoreLineOfSight());
        }

        @Override
        public void start() {
            Myrmex.this.setTarget(this.foe);
            super.start();
        }
    }

    // ---------------------------------------------------------------- o balcão

    protected final boolean trades() {
        return this.isGrown() && this.isAlive() && this.getTarget() == null;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.trades() || this.customer != null || player.isSecondaryUseActive() || player.getItemInHand(hand).getItem() instanceof MyrmexItems.Staff) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel)) return InteractionResult.SUCCESS;
        Hive hive = this.hive();
        if (hive == null || !hive.trusts(player, Hive.TRADE)) {
            this.puff(ParticleTypes.SMOKE, 4);
            return InteractionResult.CONSUME;
        }
        if (this.getOffers().isEmpty()) return InteractionResult.PASS;
        this.setTradingPlayer(player);
        this.openTradingScreen(player, this.getDisplayName(), 1);
        return InteractionResult.SUCCESS;
    }

    private void tickShop() {
        if (this.customer != null && !this.stillValid(this.customer)) this.setTradingPlayer(null);
        if (this.offers == null || this.customer != null || ++this.restock < RESTOCK) return;
        this.restock = 0;
        for (MerchantOffer offer : this.offers) offer.resetUses();
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.offers = new MerchantOffers();
            if (!this.level().isClientSide()) MyrmexTrades.fill(this, this.offers, this.random);
        }
        return this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        Hive hive = this.hive();
        if (hive != null && this.customer != null) hive.regard(this.customer, 1);
        if (this.level() instanceof ServerLevel level) level.addFreshEntity(new ExperienceOrb(level, this.getX(), this.getY() + 0.5, this.getZ(), 2 + this.random.nextInt(3)));
        this.playSound(this.getNotifyTradeSound(), 1.0F, 1.2F);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        Player before = this.customer;
        this.customer = player;
        if (player == null && before instanceof ServerPlayer server && server.containerMenu instanceof MerchantMenu) server.closeContainer();
    }

    @Override
    public @Nullable Player getTradingPlayer() {
        return this.customer;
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
        SoundEvent sound = iceSound("myrmex_idle");
        return sound == null ? SoundEvents.VILLAGER_YES : sound;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide();
    }

    @Override
    public boolean stillValid(Player player) {
        return this.customer == player && this.isAlive() && player.isAlive() && this.distanceToSqr(player) <= 64.0;
    }

    /** Fica parada diante do freguês. */
    private final class Barter extends Goal {
        Barter() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return Myrmex.this.customer != null;
        }

        @Override
        public void start() {
            Myrmex.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (Myrmex.this.customer != null) Myrmex.this.getLookControl().setLookAt(Myrmex.this.customer, 30.0F, 30.0F);
        }
    }

    // ---------------------------------------------------------------- o resto

    @Override
    protected @Nullable String lootName() {
        return this.isGrown() ? this.kind().id + (this.isJungle() ? "_jungle" : "_desert") : null;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Hive", UUIDUtil.CODEC, this.hiveId);
        output.putInt("Stage", this.stage().ordinal());
        output.putInt("Grown", this.grown);
        if (this.offers != null && !this.offers.isEmpty()) output.store("Offers", MerchantOffers.CODEC, this.offers);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.join(input.read("Hive", UUIDUtil.CODEC).orElse(null));
        this.setStage(Stage.values()[Math.clamp(input.getIntOr("Stage", 2), 0, 2)]);
        this.grown = input.getIntOr("Grown", 0);
        this.offers = input.read("Offers", MerchantOffers.CODEC).orElse(null);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.cry("myrmex_walk", 0.16F * this.kind().width / 2.0F, 1.0F);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isGrown() ? iceSound("myrmex_idle") : null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("myrmex_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("myrmex_die");
    }

    /** A raça, para escolher os itens e blocos dela. */
    public final int breed() {
        return this.isJungle() ? JUNGLE : DESERT;
    }

    protected final boolean isDaytime() {
        return this.level().isBrightOutside();
    }
}
