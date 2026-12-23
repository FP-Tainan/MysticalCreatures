package net.mysticalcreatures.entity;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.ModBlocks;
import net.mysticalcreatures.item.DwarfItems;
import org.jspecify.annotations.Nullable;

/**
 * Os seis anões vivos do Dwarfs Tyranny (fatia 14). Moram em volta do tambor da vila, conversam, descansam e tratam o
 * jogador pela {@link DwarfReputation}: acenam e dão presentes a quem gostam, cospem e se afastam de quem não gostam, e os
 * guardas e o rei atacam quem chegou a -5. O aldeão pede gemas, o ferreiro, o estalajadeiro e o joalheiro vendem por
 * reputação e o rei dá missões. Morto por alguém, o anão deixa um ovo; morto por um odiado, volta como esqueleto.
 */
public class Dwarf extends Creature {
    /** O que ele mostra na mão nos gestos (o presente, a gema que come, a recompensa). */
    private static final EntityDataAccessor<ItemStack> GIFT = SynchedEntityData.defineId(Dwarf.class, EntityDataSerializers.ITEM_STACK);
    /** A gema que o aldeão quer hoje, desenhada acima da cabeça. */
    private static final EntityDataAccessor<ItemStack> REQUEST = SynchedEntityData.defineId(Dwarf.class, EntityDataSerializers.ITEM_STACK);
    public static final int EXCHANGE_TICKS = 66, GIFT_COOLDOWN = 12000;
    /** Tempo do mundo em que o jogador pode ganhar outro presente. */
    private static AttachmentType<Long> PLAYER_GIFT;

    // relógios das metas, em ticks que faltam
    int restIn = 6000, throneIn = 200, restRetry, breakIn = 400, talkIn = 100, greetIn = 100;
    int smashCooldown = 60;
    /** Voltando ao tambor depois de ir longe demais: não pega alvo novo. */
    int returning;
    /** Com quem está conversando; quem convidou é quem anda até o outro. */
    @Nullable Dwarf partner;
    boolean invited;
    /** Quem está com a tela dele aberta. */
    @Nullable Player customer;
    final DwarfPatrols.State patrol = new DwarfPatrols.State();

    private int actionLeft, calmDelay, growlDelay;
    private @Nullable BlockPos drum, called;
    private int calledLeft;
    private DwarfPlaces.@Nullable Place workplace;
    private int workplaceIn;
    private boolean halfPenalty;
    private long nextGift, requestDay = -1L;
    private int exchange = -1;
    private @Nullable Player exchangePartner;
    private ItemStack reward = ItemStack.EMPTY;

    public Dwarf(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.navigation.setCanOpenDoors(true);
        this.navigation.setMaxVisitedNodesMultiplier(2.0F);
        this.setPathfindingMalus(PathType.WATER, 16.0F);
        this.setPathfindingMalus(PathType.WATER_BORDER, 8.0F);
        this.restIn = 6000 + this.random.nextInt(6000);
        this.throneIn = 200 + this.random.nextInt(400);
        this.breakIn = 400 + this.random.nextInt(500);
        this.talkIn = 100 + this.random.nextInt(140);
        this.greetIn = 100 + this.random.nextInt(100);
    }

    static void register() {
        PLAYER_GIFT = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).copyOnDeath().buildAndRegister(MysticalCreatures.id("dwarf_gift"));
    }

    public Kind.Dwarf job() {
        return kind().dwarf;
    }

    /** Quem foge em vez de lutar: o aldeão, o ferreiro, o estalajadeiro e o joalheiro. */
    boolean isCivilian() {
        return this.job() != Kind.Dwarf.KING && this.job() != Kind.Dwarf.GUARD;
    }

    /** Quem conversa com os outros. */
    boolean isTalkative() {
        return this.job() != Kind.Dwarf.KING && this.job() != Kind.Dwarf.INNKEEPER;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GIFT, ItemStack.EMPTY);
        builder.define(REQUEST, ItemStack.EMPTY);
    }

    public ItemStack gift() {
        return this.entityData.get(GIFT);
    }

    void setGift(ItemStack stack) {
        this.entityData.set(GIFT, stack);
    }

    /** A gema pedida hoje; vazio = nenhuma. */
    public ItemStack request() {
        return this.entityData.get(REQUEST);
    }

    public void setRequest(ItemStack stack) {
        this.entityData.set(REQUEST, stack);
    }

    // ---------------------------------------------------------------- metas

    @Override
    protected void registerGoals() {
        Kind.Dwarf job = this.job();
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new DwarfGoals.Busy(this));
        this.goalSelector.addGoal(0, new DwarfGoals.Alarm(this));
        this.goalSelector.addGoal(2, new DwarfGoals.Greet(this));
        this.goalSelector.addGoal(3, new DwarfGoals.Rest(this));
        this.goalSelector.addGoal(4, new DwarfGoals.Called(this));
        if (this.isTalkative()) this.goalSelector.addGoal(4, new DwarfGoals.Talk(this));
        this.goalSelector.addGoal(4, new DwarfGoals.Break(this));
        switch (job) {
            case GUARD -> {
                this.goalSelector.addGoal(1, new DwarfGoals.GoHome(this));
                this.goalSelector.addGoal(1, new DwarfGoals.GuardCombat(this));
                this.goalSelector.addGoal(2, new DwarfPatrols.FollowLeader(this));
                this.goalSelector.addGoal(2, new DwarfGoals.Watch(this));
                this.goalSelector.addGoal(3, new DwarfGoals.AvoidOutcast(this, 6.0, 0.85));
            }
            case KING -> {
                this.goalSelector.addGoal(1, new DwarfGoals.Smash(this));
                this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, false) {
                    @Override
                    public boolean canUse() {
                        return Dwarf.this.action() != Action.SMASH && super.canUse();
                    }

                    @Override
                    public boolean canContinueToUse() {
                        return Dwarf.this.action() != Action.SMASH && super.canContinueToUse();
                    }
                });
                this.goalSelector.addGoal(3, this.fleeMonsters(4.0F));
                this.goalSelector.addGoal(3, new DwarfPatrols.March(this));
                this.goalSelector.addGoal(3, new DwarfGoals.AvoidOutcast(this, 6.0, 0.8));
            }
            default -> {
                this.goalSelector.addGoal(1, this.fleeMonsters(8.0F));
                this.goalSelector.addGoal(2, new PanicGoal(this, 1.5) {
                    @Override
                    public void start() {
                        super.start();
                        this.mob.setAggressive(true);
                    }

                    @Override
                    public void stop() {
                        super.stop();
                        this.mob.setAggressive(false);
                    }
                });
                if (job == Kind.Dwarf.VILLAGER) {
                    this.goalSelector.addGoal(3, new DwarfGoals.AvoidOutcast(this, 6.0, 1.15));
                    this.goalSelector.addGoal(4, new DwarfGoals.FollowGem(this));
                } else {
                    this.goalSelector.addGoal(3, new DwarfGoals.AvoidOutcast(this, 8.0, 0.8));
                }
            }
        }
        this.goalSelector.addGoal(5, new DwarfGoals.WorkStroll(this, this::workplace));
        this.goalSelector.addGoal(6, new OpenDoorGoal(this, false));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, LivingEntity.class, 3.0F) {
            @Override
            public boolean canUse() {
                return super.canUse() && DwarfReputation.of(this.lookAt) > -3.0;
            }
        });
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        if (this.isCivilian()) return;
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            protected void alertOther(Mob other, LivingEntity attacker) {
                if (other instanceof Dwarf dwarf && dwarf.job() == Dwarf.this.job() && dwarf.canAttack(attacker)) super.alertOther(other, attacker);
            }
        }.setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (target, level) -> DwarfReputation.isHostile(target)));
        if (job == Kind.Dwarf.KING) {
            this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Dwarf.class, 10, false, true, (target, level) -> target instanceof Dwarf other && other.job() == Kind.Dwarf.KING));
        }
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Monster.class, 10, false, true, (target, level) -> isFoe(target)));
    }

    /** Monstro de verdade: as criaturas mansas e neutras do mod são {@code Monster} por dentro e não contam. */
    static boolean isFoe(LivingEntity entity) {
        return entity instanceof Monster && !(entity instanceof Dwarf) && !Golems.spares(entity);
    }

    private AvoidEntityGoal<Monster> fleeMonsters(float distance) {
        return new AvoidEntityGoal<>(this, Monster.class, Dwarf::isFoe, distance, 1.5, 1.5, entity -> true) {
            @Override
            public boolean canUse() {
                return Dwarf.this.getTarget() == null && super.canUse();
            }

            @Override
            public void start() {
                super.start();
                if (Dwarf.this.isCivilian()) this.mob.setAggressive(true);
            }

            @Override
            public void stop() {
                super.stop();
                if (Dwarf.this.isCivilian()) this.mob.setAggressive(false);
            }
        };
    }

    // ---------------------------------------------------------------- calma, gestos e lugares

    /** Sem perigo nem ocupação: pode descansar, conversar, acenar e se distrair. */
    boolean isCalm() {
        return this.isAlive() && this.getTarget() == null && this.hurtTime == 0 && this.calmDelay <= 0 && !this.isAggressive() && this.customer == null && this.exchange < 0
                && !this.isInWater() && !this.isInLava() && !this.isOnFire() && !this.isPassenger() && !this.isLeashed() && this.returning <= 0 && !DwarfColony.isAlarmed(this);
    }

    /** Descansando: sentando, sentado ou levantando. */
    boolean isResting() {
        return this.isInSittingPose() || this.action() == Action.SIT_DOWN || this.action() == Action.SIT_UP;
    }

    /** Interrompe a pausa, o descanso e a conversa por tantos ticks. */
    void disturb(int ticks) {
        this.calmDelay = Math.max(this.calmDelay, ticks);
    }

    /** Uma ação com hora para acabar. */
    void perform(Action action, int ticks) {
        this.setAction(action);
        this.actionLeft = ticks;
    }

    /** Para estas ações, se uma delas é a atual. */
    void endAction(Action... actions) {
        for (Action action : actions) if (this.action() == action) this.perform(Action.NONE, 0);
    }

    /** O tambor da vila em que mora; null = nenhum por perto. */
    public @Nullable BlockPos drum() {
        return this.drum;
    }

    /** O tambor chamou: vai até ele por até 30 segundos. */
    void callTo(BlockPos drum) {
        this.called = drum;
        this.calledLeft = 600;
    }

    @Nullable BlockPos called() {
        return this.calledLeft > 0 ? this.called : null;
    }

    void answered() {
        this.calledLeft = 0;
    }

    DwarfPlaces.@Nullable Place workplace() {
        return this.workplace;
    }

    boolean canGiveGift(Player player) {
        long now = this.level().getGameTime();
        return now >= this.nextGift && now >= player.getAttachedOrElse(PLAYER_GIFT, 0L);
    }

    void gaveGift(Player player) {
        this.nextGift = this.level().getGameTime() + GIFT_COOLDOWN;
        player.setAttached(PLAYER_GIFT, this.nextGift);
    }

    /** Joga o item para o jogador, por cima. */
    void toss(ItemStack stack, @Nullable Entity to) {
        if (stack.isEmpty() || !(this.level() instanceof ServerLevel level)) return;
        ItemEntity item = new ItemEntity(level, this.getX(), this.getEyeY() - 0.3, this.getZ(), stack.copy());
        Vec3 way = to == null ? Vec3.ZERO : to.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.22);
        item.setDeltaMovement(way.x, 0.2, way.z);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    /** Balança a cabeça e resmunga: não quer nada com o jogador. */
    void refuse(Player player) {
        this.getLookControl().setLookAt(player, 30.0F, 30.0F);
        if (this.action() == Action.NO) return;
        this.perform(Action.NO, 24);
        this.playSound(voice("no"), 0.85F, 0.96F + this.random.nextFloat() * 0.08F);
    }

    private static SoundEvent voice(String type) {
        return java.util.Objects.requireNonNull(MysticalCreatures.sound("dwarfs." + type));
    }

    // ---------------------------------------------------------------- conversa com o jogador

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive()) return super.mobInteract(player, hand);
        ItemStack held = player.getItemInHand(hand);
        Kind.Dwarf job = this.job();
        boolean wanted = !this.request().isEmpty() && held.is(this.request().getItem());
        boolean serves = job != Kind.Dwarf.VILLAGER && job != Kind.Dwarf.GUARD;
        if (!(this.level() instanceof ServerLevel level)) return serves || wanted ? InteractionResult.SUCCESS : InteractionResult.PASS;
        this.disturb(20);
        if (DwarfReputation.of(player) <= (job == Kind.Dwarf.KING ? DwarfReputation.MIN : -2.0)) {
            this.refuse(player);
            return InteractionResult.SUCCESS;
        }
        if (wanted) return this.takeGem(level, player, held) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        if (serves) {
            if (this.customer == null && this.getTarget() == null && !DwarfColony.isAlarmed(this) && player instanceof ServerPlayer customer) {
                if (job == Kind.Dwarf.KING) DwarfMenus.openQuests(this, customer);
                else DwarfMenus.openShop(this, customer);
            }
            return InteractionResult.SUCCESS;
        }
        if (!this.request().isEmpty() && player instanceof ServerPlayer server && server.connection != null) {
            server.sendOverlayMessage(Component.translatable("gui.mysticalcreatures.dwarfs.gem_request", this.getDisplayName(), this.request().getHoverName()));
        }
        return InteractionResult.PASS;
    }

    /** O aldeão recebe a gema: reputação e XP na hora, e a recompensa depois de comer a gema. */
    private boolean takeGem(ServerLevel level, Player player, ItemStack held) {
        if (this.exchange >= 0 || this.getTarget() != null || this.hurtTime > 0 || this.isOnFire() || this.isAggressive()) return false;
        int value = DwarfItems.gemValue(held);
        this.setGift(held.copyWithCount(1));
        held.consume(1, player);
        this.setRequest(ItemStack.EMPTY);
        this.reward = DwarfGems.reward(value, this.random);
        this.exchange = 0;
        this.exchangePartner = player;
        this.perform(Action.EAT, EXCHANGE_TICKS);
        DwarfReputation.add(player, value);
        ExperienceOrb.award(level, this.position(), value * 2);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getEyeY() + 0.32, this.getZ(), 4 * value, 0.3, 0.2, 0.3, 0.0);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.9F, 1.0F + this.random.nextFloat() * 0.15F);
        return true;
    }

    boolean isExchanging() {
        return this.exchange >= 0;
    }

    @Nullable Player exchangePartner() {
        return this.exchangePartner;
    }

    private void tickExchange(ServerLevel level) {
        int age = this.exchange++;
        if (age >= 10 && age <= 35 && age % 5 == 0) {
            Vec3 mouth = this.getEyePosition().add(this.getLookAngle().multiply(0.35, 0.0, 0.35)).add(0.0, -0.15, 0.0);
            if (!this.gift().isEmpty()) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, this.gift().getItem()), mouth.x, mouth.y, mouth.z, 5, 0.08, 0.08, 0.08, 0.03);
            }
            this.playSound(SoundEvents.GENERIC_EAT.value(), 0.7F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        if (age == 40) this.setGift(this.reward);
        if (age >= EXCHANGE_TICKS - 1) this.endExchange();
    }

    private void endExchange() {
        this.exchange = -1;
        this.toss(this.reward, this.exchangePartner);
        this.reward = ItemStack.EMPTY;
        this.exchangePartner = null;
        this.setGift(ItemStack.EMPTY);
        this.endAction(Action.EAT);
    }

    // ---------------------------------------------------------------- dia a dia

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || this.isNoAi()) return;
        if (this.actionLeft > 0 && --this.actionLeft == 0) this.setAction(Action.NONE);
        if (this.calmDelay > 0) this.calmDelay--;
        if (this.growlDelay > 0) this.growlDelay--;
        if (this.calledLeft > 0) this.calledLeft--;
        if (this.returning > 0) this.returning--;
        if (this.smashCooldown > 0) this.smashCooldown--;
        if (this.restIn > 0) this.restIn--;
        if (this.throneIn > 0) this.throneIn--;
        if (this.restRetry > 0) this.restRetry--;
        if (this.breakIn > 0) this.breakIn--;
        if (this.talkIn > 0) this.talkIn--;
        if (this.greetIn > 0) this.greetIn--;
        if (this.exchange >= 0) this.tickExchange(level);
        if (this.customer != null && (!this.customer.isAlive() || !DwarfMenus.isOpen(this.customer, this))) this.customer = null;
        // o jogador perdoado (ou no criativo) deixa de ser alvo
        if (this.getTarget() instanceof Player player && !DwarfReputation.isHostile(player)) this.setTarget(null);

        int turn = this.tickCount + this.getId();
        if (turn % 20 == 0) this.tickRequest(level);
        if (this.workplaceIn-- <= 0) {
            this.workplaceIn = 200;
            String name = DwarfPlaces.workplace(this.job(), false);
            this.workplace = name == null ? null : DwarfPlaces.nearest(level, this.blockPosition(), name::equals);
        }
        this.patrol.tick(this, level);
        if (this.patrol.isActive()) return;
        if (turn % 40 == 0) this.settle(level);
        if (this.isCivilian() && turn % 7 == 0) DwarfColony.watch(level, this);
    }

    /** Fica preso à vila do tambor mais perto. */
    void settle(ServerLevel level) {
        this.drum = DwarfColony.nearestDrum(level, this.blockPosition());
        if (this.drum != null && !this.isLeashed()) this.setHomeTo(this.drum, DwarfColony.RADIUS);
        else this.clearHome();
    }

    /** A cada dia, um aldeão em dez acorda querendo uma gema; o pedido velho caduca. */
    private void tickRequest(ServerLevel level) {
        if (this.job() != Kind.Dwarf.VILLAGER) return;
        long day = level.getOverworldClockTime() / 24000L;
        if (day == this.requestDay) return;
        this.requestDay = day;
        this.setRequest(this.random.nextFloat() < 0.1F ? DwarfGems.request(this.random) : ItemStack.EMPTY);
    }

    @Override
    public boolean isPushable() {
        return !this.isInSittingPose() && super.isPushable();
    }

    @Override
    public int getAmbientSoundInterval() {
        return this.getTarget() == null ? 400 + this.random.nextInt(400) : super.getAmbientSoundInterval();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return voice(this.job() == Kind.Dwarf.GUARD && this.getTarget() != null ? "aggressive" : "ambient");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return voice("hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return voice("death");
    }

    // ---------------------------------------------------------------- luta

    /** O guarda e o rei só atacam jogador odiado; nenhum anão ataca outro, menos rei contra rei. */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (this.isCivilian() || this.returning > 0) return false;
        if (target instanceof Player) return DwarfReputation.isHostile(target) && super.canAttack(target);
        if (target instanceof Dwarf other && !(this.job() == Kind.Dwarf.KING && other.job() == Kind.Dwarf.KING)) return false;
        return super.canAttack(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && !this.canAttack(target)) return;
        boolean calm = this.getTarget() == null;
        super.setTarget(target);
        if (calm && this.getTarget() != null && this.job() == Kind.Dwarf.GUARD && this.growlDelay <= 0) {
            this.growlDelay = 100;
            this.playSound(voice("aggressive"), 1.0F, 0.96F + this.random.nextFloat() * 0.08F);
        }
    }

    /** O rei alcança 2 blocos entre os pés; o guarda, 2 blocos na horizontal com os corpos na mesma altura. */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        double dx = target.getX() - this.getX(), dy = target.getY() - this.getY(), dz = target.getZ() - this.getZ();
        if (this.job() == Kind.Dwarf.KING) return dx * dx + dy * dy + dz * dz < 4.0;
        return dx * dx + dz * dz < 4.0 && target.getBoundingBox().maxY >= this.getBoundingBox().minY && target.getBoundingBox().minY <= this.getBoundingBox().maxY;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt) return false;
        this.disturb(100);
        if (this.isAlive() && source.getEntity() instanceof Player player) this.resent(level, player);
        if (source.getEntity() instanceof LivingEntity attacker) this.patrol.defend(this, level, attacker);
        return true;
    }

    /** Ferir o rei leva a reputação ao fundo; os outros cobram um ponto uma vez, ao passar da metade da vida. */
    private void resent(ServerLevel level, Player player) {
        double before = DwarfReputation.of(player);
        if (this.job() == Kind.Dwarf.KING) {
            DwarfReputation.set(player, DwarfReputation.MIN);
        } else if (!this.halfPenalty && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            this.halfPenalty = true;
            DwarfReputation.add(player, -1.0);
        }
        if (DwarfReputation.of(player) < before) level.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY() + 2.0, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel level && !this.dead) {
            if (this.exchange >= 0) this.endExchange();
            Entity killer = source.getEntity();
            if (killer instanceof Player player) this.resent(level, player);
            if (killer != null) this.rebirth(level, killer);
            if (killer instanceof Player player && this.job() != Kind.Dwarf.KING) DwarfReputation.add(player, -1.0);
        }
        super.die(source);
    }

    /**
     * O que fica do anão morto por alguém: odiado (até -4), o esqueleto dele; de reputação negativa, nada; qualquer outro,
     * monstro ou jogador, um ovo que cai no lugar, quase sempre do mesmo ofício.
     */
    private void rebirth(ServerLevel level, Entity killer) {
        double reputation = DwarfReputation.of(killer);
        if (reputation <= -4.0) {
            Creature skeleton = Kind.byId("skeleton_" + kind().id).type().spawn(level, this.blockPosition(), EntitySpawnReason.MOB_SUMMONED);
            if (skeleton != null) {
                skeleton.snapTo(this.getX(), this.getY(), this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
            }
            return;
        }
        if (reputation < 0.0) return;
        boolean other = this.job() == Kind.Dwarf.KING ? killer instanceof Dwarf : this.random.nextInt(10) == 0;
        // o do joalheiro fica fora do sorteio, como no original
        List<String> lottery = List.of("dwarf_villager", "dwarf_king", "dwarf_blacksmith", "dwarf_guard", "dwarf_innkeeper");
        Block egg = ModBlocks.DWARF_EGGS.get(other ? lottery.get(this.random.nextInt(lottery.size())) : kind().id);
        BlockPos pos = other ? this.blockPosition().above() : this.blockPosition();
        if (!level.getBlockState(pos).canBeReplaced()) pos = pos.above();
        if (level.getBlockState(pos).canBeReplaced()) FallingBlockEntity.fall(level, pos, egg.defaultBlockState());
        else this.spawnAtLocation(level, egg);
    }

    // ---------------------------------------------------------------- nascimento e gravação

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setLeftHanded(false);
        if (this.job() == Kind.Dwarf.GUARD) this.arm(Items.IRON_SWORD);
        if (this.job() == Kind.Dwarf.VILLAGER) {
            if (this.random.nextInt(3) == 0) this.arm(Items.IRON_PICKAXE);
            if (this.random.nextInt(100) == 0) {
                this.setCustomName(Component.literal("Wario"));
                this.setCustomNameVisible(true);
            }
        }
        return data;
    }

    private void arm(net.minecraft.world.item.Item item) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    /** Quatro nomes dão textura própria ao aldeão. */
    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        if (name == null || this.level().isClientSide() || this.job() != Kind.Dwarf.VILLAGER) return;
        String text = name.getString(), lower = text.toLowerCase(java.util.Locale.ROOT);
        if (text.equals("Wario")) this.setVariant(64);
        else if (lower.equals("sir_color") || lower.equals("sircolor")) this.setVariant(65);
        else if (lower.equals("lubo")) this.setVariant(66);
        else if (lower.equals("fuzeiii") || lower.equals("fuze3")) this.setVariant(67);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.halfPenalty) output.putBoolean("HalfPenalty", true);
        if (this.job() == Kind.Dwarf.KING) output.putInt("SmashCooldown", this.smashCooldown);
        output.putLong("NextGift", this.nextGift);
        output.putLong("RequestDay", this.requestDay);
        if (!this.request().isEmpty()) output.store("Request", ItemStack.CODEC, this.request());
        if (!this.reward.isEmpty()) output.store("Reward", ItemStack.CODEC, this.reward);
        this.patrol.save(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.halfPenalty = input.getBooleanOr("HalfPenalty", false);
        this.smashCooldown = input.getIntOr("SmashCooldown", 60);
        this.nextGift = input.getLongOr("NextGift", 0L);
        this.requestDay = input.getLongOr("RequestDay", -1L);
        this.setRequest(input.read("Request", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        this.reward = input.read("Reward", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        // salvo no meio da troca: joga a recompensa assim que volta
        if (!this.reward.isEmpty()) this.exchange = EXCHANGE_TICKS - 1;
        this.patrol.load(input);
    }

}
