package net.mysticalcreatures.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/** Entidade única de todas as criaturas: o que muda de uma para outra vem do {@link Kind} ligado ao tipo. */
public class Creature extends Monster implements net.minecraft.world.entity.monster.RangedAttackMob, net.minecraft.world.entity.OwnableEntity {
    protected static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.INT);
    /** Textura que tapa a da variante por um tempo (a cara de fôlego do yeti); -1 = a da variante. */
    private static final EntityDataAccessor<Integer> SKIN = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.INT);
    /** Ação em curso nos 8 bits de baixo; o resto conta as trocas, para o cliente ver de novo a mesma ação. */
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.INT);
    /** O dono de quem foi domada; vazio = selvagem. */
    private static final EntityDataAccessor<java.util.Optional<net.minecraft.world.entity.EntityReference<LivingEntity>>> OWNER =
            SynchedEntityData.defineId(Creature.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);
    /** Bit 1: sentada; os bits de cima guardam o modo do domado (o que cada criatura quiser). */
    private static final EntityDataAccessor<Byte> PET = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.BYTE);
    private static final int ATTACK_ANIM_TICKS = 12;

    /**
     * O que a criatura está fazendo, para o cliente tocar a animação do original pelo tempo dela (o rugido e os tiros
     * dos orcs). O nome é o papel da animação no modelo.
     */
    public enum Action {
        NONE(""), ATTACK("attack"), ROAR("aggro"), SHOOT("shoot"), HEAVY_SHOOT("heavy"), THROW("throw"),
        /** Saindo da terra (Legendary Creatures). */
        SPAWN("spawn"),
        /** O fim da investida do cão. */
        CHARGE("charge"),
        /** A mordida longa do cão, que prende. */
        ROOT("root"),
        /** Os golpes em área sorteados do Luminous Beasts e a troca de maldição da múmia. */
        ATTACK2("attack2"), ATTACK3("attack3"), CHANGE("change"),
        /** A pancada lenta, o esconderijo e a volta do hermit king, o feitiço e o capuz do feiticeiro. */
        SLAM("slam"), HIDE("hide"), REVEAL("reveal"), CAST("cast"), HOOD("hood"),
        /** O chocalho e a troca do kodama, o enterrar do fantasminha, o desencantar e a tocha do fantasma. */
        RATTLE("rattle"), RATTLE2("rattle2"), BARTER("barter"), BURY("bury"), UNENCHANT("unenchant"), PLACE("place"),
        /** A invocação da engenheira, os feitiços e a cura do xamã, o escudo dos guardas e a moeda do andarilho. */
        TURRET("turret"), FIRE("fire"), POISON("poison"), HEAL("heal"), BLOCK("block"), GOLD("gold"),
        /** O rugido da serpente do mar (fatia 12). */
        THRASH("thrash"),
        /** O bardo goblin (a onda), o taverneiro (o aceno e o susto) e os gobs bêbados (o gole). */
        SHOCKWAVE("shockwave"), HELLO("hello"), FLINCH("hurt"), DRINK("drink"),
        /** Os anões (fatia 14): as pausas de quem está à toa, a conversa, o sentar e os gestos da reputação. */
        BREAK1("break1"), BREAK2("break2"), BREAK3("break3"), BREAK4("break4"), BREAK5("break5"), TALK_A("talk_a"), TALK_B("talk_b"),
        SIT_DOWN("sit_down"), SIT_UP("sit_up"), WAVE("wave"), GIFT("gift"), EAT("eat"), SPIT("spit"), NO("no"),
        /** A pancada no chão dos reis anões e a invocação do rei esqueleto; o golem toupeira cavando e recolhendo. */
        SMASH("smash"), SUMMON("summon"), MINE("mine"), COLLECT("collect"),
        /** Fangs n' Claws (fatia 16): o gancho e as fases do golem, o sopro, o voo da owlbear, o furto, a investida e a boca do mímico. */
        UPPERCUT("uppercut"), WAKE("wake"), FALL("fall"), DOWN("down"), RISE("rise"), BREATH("breath"), DIVE("dive"), DIVE_END("dive_end"),
        STEAL("steal"), DASH("dash"), CATCH("catch"), CHEW("chew"), JUMP("jump"),
        /** O verme roxo: as garras, a mordida, as cuspidas e a virada do corpo. */
        CLAW_RIGHT("claw_right"), CLAW_LEFT("claw_left"), BITE("bite"), SPLIT("split"), MULTISPLIT("multisplit"), VOLLEY("volley"),
        TURN_RIGHT_START("turn_right_start"), TURN_RIGHT("turn_right"), TURN_RIGHT_END("turn_right_end"),
        TURN_LEFT_START("turn_left_start"), TURN_LEFT("turn_left"), TURN_LEFT_END("turn_left_end");

        public final String role;

        Action(String role) {
            this.role = role;
        }

        /** A ação que toca esta animação; ATTACK se nenhuma. */
        public static Action byRole(String role) {
            for (Action action : values()) if (action.role.equals(role)) return action;
            return ATTACK;
        }
    }

    private int attackAnimTicks;
    /** O dono mandou sentar (o que se grava; a pose sentada vem da meta). */
    private boolean orderedToSit;
    /** Tick (no relógio da própria criatura) em que a ação atual começou. */
    private int actionStart;
    /** Ticks até sumir (o lacaio dos lordes); -1 = não some. */
    private int lifeLeft = -1;
    private int summonCooldown;
    /** Nasceu para virar outra criatura (o lorde que é ancestral): troca no primeiro tick. */
    private boolean becoming;
    /** Onde o orc nasceu: o centro do passeio dele. */
    private @Nullable Vec3 home;
    /** Ticks que faltam do nascimento saindo da terra; 0 = não está nascendo. */
    private int birthLeft;
    /** As feras do Luminous Beasts; null nas outras. Nasce depois das metas, que a leem só quando rodam. */
    private final @Nullable Beast beast;
    /** O que os bichos de estimação guardam (troca do kodama, desencantar do fantasma...). */
    private final Pets.State petState = new Pets.State();
    private final Goblins.State goblinState = new Goblins.State();
    private final Lizards.State lizardState = new Lizards.State();

    public Creature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        Kind kind = kind();
        // sem número do original: 5 para hostis (o do Monster), 1 a 3 para os outros (o dos animais)
        this.xpReward = kind.xp >= 0 ? kind.xp : kind.temper == Kind.Temper.HOSTILE ? 5 : 1 + this.random.nextInt(3);
        switch (kind().move) {
            case FLY -> this.moveControl = new net.minecraft.world.entity.ai.control.FlyingMoveControl(this, 20, true);
            case SWIM -> {
                this.moveControl = new net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl(this, 85, 10, 0.02F, 0.1F, true);
                this.lookControl = new net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl(this, 10);
                this.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0.0F);
            }
            default -> { }
        }
        // o fogo-fátuo flutua sempre, mesmo parado
        if (kind.brain == Kind.Brain.WISP) this.setNoGravity(true);
        // a Sombra e a fênix também, como no original
        if (kind.beast == Kind.Beast.SHADOW || kind.beast == Kind.Beast.PHOENIX) this.setNoGravity(true);
        this.beast = kind.brain == Kind.Brain.LUMINOUS ? new Beast(this) : null;
        if (kind.pet != Kind.Pet.NONE) Pets.init(this);
    }

    Pets.State petState() {
        return this.petState;
    }

    public Goblins.State goblinState() {
        return this.goblinState;
    }

    public Lizards.State lizardState() {
        return this.lizardState;
    }

    /** Põe o item no lugar com saque garantido na morte e deixa a criatura ficar (o que o bicho segura não se perde). */
    public void holdItem(net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.world.item.ItemStack stack) {
        this.setItemSlotAndDropWhenKilled(slot, stack);
        this.setPersistenceRequired();
    }

    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return switch (kind().move) {
            case SWIM -> new net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation(this, level);
            case FLY -> {
                net.minecraft.world.entity.ai.navigation.FlyingPathNavigation navigation = new net.minecraft.world.entity.ai.navigation.FlyingPathNavigation(this, level);
                navigation.setCanFloat(true);
                yield navigation;
            }
            default -> super.createNavigation(level);
        };
    }

    @Override
    public void travel(net.minecraft.world.phys.Vec3 input) {
        if (kind().move == Kind.Move.SWIM && this.isInWater()) {
            this.moveRelative(this.getSpeed(), input);
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
            if (this.getTarget() == null) this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.005, 0.0));
        } else {
            super.travel(input);
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return kind().move != Kind.Move.FLY && super.causeFallDamage(distance, multiplier, source);
    }

    /** A serpente do mar não é levada pela correnteza. */
    @Override
    public boolean isPushedByFluid() {
        return kind().beast != Kind.Beast.VIPER && super.isPushedByFluid();
    }

    @Override
    public boolean canBreatheUnderwater() {
        return kind().move == Kind.Move.SWIM || super.canBreatheUnderwater();
    }

    /** Voando de verdade: criatura de voo, fora do chão e da água (a parada de vitrine aparece pousada). */
    public boolean isFlying() {
        return kind().move == Kind.Move.FLY && !this.onGround() && !this.isInWater() && !this.isNoAi();
    }

    // ---------------------------------------------------------------- dono (a base de domar)

    @Override
    public net.minecraft.world.entity.@Nullable EntityReference<LivingEntity> getOwnerReference() {
        return this.entityData.get(OWNER).orElse(null);
    }

    public void setOwner(@Nullable LivingEntity owner) {
        this.entityData.set(OWNER, java.util.Optional.ofNullable(owner).map(net.minecraft.world.entity.EntityReference::of));
    }

    /** Passa o dono adiante sem precisar dele por perto (o filhote da montaria nasce do mesmo dono). */
    public void setOwnerReference(net.minecraft.world.entity.@Nullable EntityReference<LivingEntity> owner) {
        this.entityData.set(OWNER, java.util.Optional.ofNullable(owner));
    }

    /** Some sozinha daqui a tantos ticks (a Sombra do chocalho de osso, 300 s). */
    public void setLifeLeft(int ticks) {
        this.lifeLeft = ticks;
    }

    public boolean isTame() {
        return this.entityData.get(OWNER).isPresent();
    }

    /** Domada: passa a ser do jogador, não some mais e esquece o alvo. */
    public void tame(Player player) {
        this.setOwner(player);
        this.setPersistenceRequired();
        this.setTarget(null);
        this.navigation.stop();
        this.afterTamed();
    }

    /** Domada (ou carregada domada): o bicho troca as metas de selvagem pelas de estimação e passa a dar o XP de animal. */
    private void afterTamed() {
        if (kind().brain != Kind.Brain.PET) return;
        this.xpReward = 1 + this.random.nextInt(3);
        this.goalSelector.removeAllGoals(goal -> true);
        this.targetSelector.removeAllGoals(goal -> true);
        this.registerGoals();
    }

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        if (kind().brain == Kind.Brain.PET) {
            net.minecraft.world.InteractionResult result = Pets.interact(this, player, hand);
            if (result != null) return result;
        }
        if (kind().brain == Kind.Brain.GOBLIN) {
            net.minecraft.world.InteractionResult result = Goblins.interact(this, player, hand);
            if (result != null) return result;
        }
        if (kind().brain == Kind.Brain.LIZARD) {
            net.minecraft.world.InteractionResult result = Lizards.interact(this, player, hand);
            if (result != null) return result;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void checkDespawn() {
        // o bicho domado fica, até no modo pacífico
        if (!this.isTame()) super.checkDespawn();
    }

    public boolean isOwnedBy(LivingEntity entity) {
        return entity == this.getOwner();
    }

    public boolean isOrderedToSit() {
        return this.orderedToSit;
    }

    public void setOrderedToSit(boolean sit) {
        this.orderedToSit = sit;
    }

    public boolean isInSittingPose() {
        return (this.entityData.get(PET) & 1) != 0;
    }

    public void setInSittingPose(boolean sitting) {
        int flags = this.entityData.get(PET);
        this.entityData.set(PET, (byte) (sitting ? flags | 1 : flags & ~1));
    }

    /** O modo do domado (seguir, ficar, vagar...), que o cliente também vê. */
    public int petMode() {
        return (this.entityData.get(PET) & 0xFF) >> 1;
    }

    public void setPetMode(int mode) {
        this.entityData.set(PET, (byte) (mode << 1 | this.entityData.get(PET) & 1));
    }

    /** Se segue o dono agora (cada criatura pode ter modos em que não segue). */
    public boolean followsOwner() {
        return Pets.followsOwner(this);
    }

    public boolean unableToMoveToOwner() {
        LivingEntity owner = this.getOwner();
        return this.orderedToSit || this.isPassenger() || this.mayBeLeashed() || owner != null && owner.isSpectator();
    }

    /** Longe do dono (12 blocos; o fantasma 10, os gnomos 15), no mesmo mundo, ela se teleporta para perto dele. */
    public boolean shouldTryTeleportToOwner() {
        LivingEntity owner = this.getOwner();
        double distance = Pets.teleportDistance(this);
        return owner != null && this.distanceToSqr(owner) >= distance * distance && owner.level().dimension().equals(this.level().dimension());
    }

    public void tryToTeleportToOwner() {
        LivingEntity owner = this.getOwner();
        if (owner == null) return;
        BlockPos target = owner.blockPosition();
        for (int attempt = 0; attempt < 10; attempt++) {
            int dx = this.random.nextIntBetweenInclusive(-3, 3);
            int dz = this.random.nextIntBetweenInclusive(-3, 3);
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
            BlockPos pos = target.offset(dx, this.random.nextIntBetweenInclusive(-1, 1), dz);
            if (this.canTeleportTo(pos)) {
                this.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.getYRot(), this.getXRot());
                this.navigation.stop();
                return;
            }
        }
    }

    private boolean canTeleportTo(BlockPos pos) {
        if (net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getPathTypeStatic(this, pos) != net.minecraft.world.level.pathfinder.PathType.WALKABLE) return false;
        if (this.level().getBlockState(pos.below()).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) return false;
        return this.level().noCollision(this, this.getBoundingBox().move(pos.subtract(this.blockPosition())));
    }

    /** O bicho domado não ataca o dono, os outros bichos do mesmo dono nem jogador que o dono não pode ferir. */
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof Creature other && other.isTame() && other.getOwner() == owner) return false;
        if (target instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isTame() && pet.getOwner() == owner) return false;
        return !(target instanceof Player victim && owner instanceof Player player && !player.canHarmPlayer(victim));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isOwnedBy(target) && super.canAttack(target);
    }

    @Override
    public net.minecraft.world.scores.@Nullable PlayerTeam getTeam() {
        net.minecraft.world.scores.PlayerTeam own = super.getTeam();
        if (own != null || !this.isTame()) return own;
        LivingEntity owner = this.getRootOwner();
        return owner != null ? owner.getTeam() : null;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        if (this.isTame()) {
            LivingEntity owner = this.getRootOwner();
            if (other == owner) return true;
            if (owner != null) return owner.isAlliedTo(other);
        }
        return super.considersEntityAsAlly(other);
    }

    @Override
    public void die(DamageSource source) {
        // o dono fica sabendo da morte, como nos bichos do jogo
        if (this.level() instanceof ServerLevel level && level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.SHOW_DEATH_MESSAGES)
                && this.getOwner() instanceof net.minecraft.server.level.ServerPlayer player) {
            player.sendSystemMessage(this.getCombatTracker().getDeathMessage());
        }
        super.die(source);
    }

    /** O porta-estandarte morto por jogador sempre solta o estandarte, como o do molde do tral (que grava a chance 1); vale também para o que o ganha por comando. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        if (this.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.SADDLE).is(net.mysticalcreatures.block.ModBlocks.LIZARD_BANNER.asItem())) {
            this.setDropChance(net.minecraft.world.entity.EquipmentSlot.SADDLE, 1.0F);
        }
        super.dropCustomDeathLoot(level, source, killedByPlayer);
    }

    public Kind kind() {
        return Kind.of(this.getType());
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        AttributeSupplier.Builder builder = Monster.createMonsterAttributes();
        if (kind.undead == Kind.Undead.ZOMBIE) builder.add(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        return builder
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ATTACK_DAMAGE, kind.damage)
                .add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.FOLLOW_RANGE, kind.followRange)
                .add(Attributes.FLYING_SPEED, kind.speed)
                .add(Attributes.ARMOR, kind.armor)
                .add(Attributes.KNOCKBACK_RESISTANCE, Math.clamp(kind.knockbackResistance, 0.0, 1.0))
                .add(Attributes.ATTACK_KNOCKBACK, kind.attackKnockback)
                .add(Attributes.STEP_HEIGHT, kind.height > 2.0F ? 1.0 : 0.6)
                // o alcance da isca (o glitteron atrás da carne, o andarilho atrás da moeda)
                .add(Attributes.TEMPT_RANGE, 10.0);
    }

    @Override
    protected void registerGoals() {
        Kind kind = kind();
        switch (kind.brain) {
            case ORC -> {
                // o original não boia; aqui boia, para não se afogar num rio
                this.goalSelector.addGoal(0, new FloatGoal(this));
                this.goalSelector.addGoal(1, new OrcBrain(this));
                return;
            }
            case MCREATOR -> {
                // o molde do MCreator: golpe (1,2×), revide, passeio (0,8×), olhar em volta e caça ao jogador sem precisar vê-lo
                this.goalSelector.addGoal(0, new FloatGoal(this));
                this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, false));
                if (kind.strolls) this.goalSelector.addGoal(3, new RandomStrollGoal(this, 0.8));
                this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
                this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
                this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Player.class, false, false));
                return;
            }
            case LEGENDARY -> {
                // o devorador encara o jogador antes de golpear e passeia depois de olhar em volta; o mojo passeia antes
                this.goalSelector.addGoal(1, new FloatGoal(this));
                if (kind.staresAt > 0.0F) this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, kind.staresAt));
                this.goalSelector.addGoal(4, new StrikeGoal(this, kind.strike, null));
                // o espantalho fica parado até ter alvo e sente o jogador sem precisar vê-lo
                if (!kind.standsStill) {
                    this.goalSelector.addGoal(kind.staresAt > 0.0F ? 7 : 5, new RandomStrollGoal(this, kind.strollSpeed, kind.strollInterval));
                    this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
                }
                this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
                this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Player.class, !kind.standsStill));
                return;
            }
            case HOUND -> {
                // investida de longe, mordida de raiz e, enquanto as duas recarregam, a mordida simples
                HoundCharge charge = new HoundCharge(this);
                HoundRoot root = new HoundRoot(this);
                this.goalSelector.addGoal(1, new FloatGoal(this));
                this.goalSelector.addGoal(3, charge);
                this.goalSelector.addGoal(4, root);
                this.goalSelector.addGoal(5, new StrikeGoal(this, kind.strike, () -> charge.canUse() || root.canUse()));
                this.goalSelector.addGoal(8, new RandomStrollGoal(this, kind.strollSpeed, kind.strollInterval));
                this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0F));
                this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
                this.targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(this, Player.class, true));
                return;
            }
            case WISP -> {
                this.goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.PanicGoal(this, 5.0));
                this.goalSelector.addGoal(2, new WispGoals.Flee(this));
                this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
                this.goalSelector.addGoal(4, new FloatGoal(this));
                this.goalSelector.addGoal(5, new WispGoals.Wander(this));
                return;
            }
            case LUMINOUS -> {
                this.registerBeastGoals(kind);
                return;
            }
            case PET -> {
                Pets.registerGoals(this, this.goalSelector, this.targetSelector);
                return;
            }
            case GOBLIN -> {
                Goblins.registerGoals(this, this.goalSelector, this.targetSelector);
                return;
            }
            case LIZARD -> {
                Lizards.registerGoals(this, this.goalSelector, this.targetSelector);
                return;
            }
            default -> { }
        }
        if (kind.move != Kind.Move.SWIM) this.goalSelector.addGoal(0, new FloatGoal(this));
        if (kind.temper != Kind.Temper.PASSIVE) this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, false));
        switch (kind.move) {
            case FLY -> this.goalSelector.addGoal(6, new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal(this, 1.0));
            case SWIM -> this.goalSelector.addGoal(6, new net.minecraft.world.entity.ai.goal.RandomSwimmingGoal(this, 1.0, 40));
            default -> this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        }
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        if (kind.temper != Kind.Temper.PASSIVE) this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        if (kind.temper == Kind.Temper.HOSTILE) this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** O tiro da Sombra, só na selvagem ou só na domada (cada uma com o seu intervalo). */
    private net.minecraft.world.entity.ai.goal.RangedAttackGoal shadowShot(Kind kind, boolean tame, int interval) {
        return new net.minecraft.world.entity.ai.goal.RangedAttackGoal(this, kind.chaseSpeed, interval, 35.0F) {
            @Override
            public boolean canUse() {
                return Creature.this.isTame() == tame && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return Creature.this.isTame() == tame && super.canContinueToUse();
            }
        };
    }

    /**
     * O molde das feras do Luminous: boiar, golpe (ou tiro, na Sombra), passeio fora das fases, olhar em volta, revide
     * (o yeti, o ent dourado e os crocodilos chamam os iguais) e caça ao jogador mesmo sem vê-lo.
     */
    private void registerBeastGoals(Kind kind) {
        if (kind.beast == Kind.Beast.PHOENIX || kind.beast == Kind.Beast.VIPER) {
            RareBeasts.registerGoals(this, kind, this.goalSelector, this.targetSelector);
            return;
        }
        if (kind.beast == Kind.Beast.SHADOW) {
            // a Sombra voa a esmo num cubo de 16 blocos e atira a cada 3 segundos em quem estiver a até 35; a domada (a do
            // chocalho de osso) segue o dono e atira a cada 2 segundos em quem ele ataca ou em quem o ataca, sem Escuridão
            this.goalSelector.addGoal(0, new PetGoals.Follow(this, 3.0, 20.0F, 4.0F));
            this.goalSelector.addGoal(1, new RandomStrollGoal(this, 1.0, 20) {
                @Override
                protected @Nullable Vec3 getPosition() {
                    RandomSource random = Creature.this.getRandom();
                    return new Vec3(Creature.this.getX() + (random.nextFloat() * 2.0F - 1.0F) * 16.0F, Creature.this.getY() + (random.nextFloat() * 2.0F - 1.0F) * 16.0F,
                            Creature.this.getZ() + (random.nextFloat() * 2.0F - 1.0F) * 16.0F);
                }
            });
            this.goalSelector.addGoal(1, this.shadowShot(kind, false, 60));
            this.goalSelector.addGoal(1, this.shadowShot(kind, true, 40));
            this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
            this.goalSelector.addGoal(5, new FloatGoal(this));
            this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
            this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
            this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false, false) {
                @Override
                public boolean canUse() {
                    // a Sombra domada do ovo, sem dono, não caça ninguém
                    return !Creature.this.isTame() && kind.temper == Kind.Temper.HOSTILE && super.canUse();
                }
            });
            this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
            return;
        }
        if (kind.beast == Kind.Beast.WITCH) {
            this.registerWitchGoals(kind);
            return;
        }
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(4, new BeastStrikeGoal(this, kind));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return (Creature.this.beast == null || !Creature.this.beast.busy()) && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        HurtByTargetGoal revenge = new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !Creature.this.beastBlind() && super.canUse();
            }
        };
        if (kind.beast == Kind.Beast.YETI || kind.beast == Kind.Beast.GILDED || kind.beast == Kind.Beast.GATOR) revenge.setAlertOthers();
        this.targetSelector.addGoal(2, revenge);
        this.targetSelector.addGoal(3, this.seekPlayers());
    }

    /**
     * O feiticeiro não golpeia: atira o feitiço a cada 3 segundos (para de andar a até 20 blocos do alvo) e, invisível
     * depois de chamar os lacaios, larga o alvo e foge do jogador.
     */
    private void registerWitchGoals(Kind kind) {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.RangedAttackGoal(this, kind.chaseSpeed, 60, 20.0F));
        this.goalSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.AvoidEntityGoal<>(this, Player.class, 12.0F, 1.2, 1.8) {
            @Override
            public boolean canUse() {
                return Creature.this.beast != null && Creature.this.beast.retreating() && super.canUse();
            }
        });
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !Creature.this.beastBlind() && super.canUse();
            }
        });
        this.targetSelector.addGoal(4, this.seekPlayers());
    }

    /** Procura jogadores através das paredes, menos quando a fera está na concha ou fugindo. */
    private NearestAttackableTargetGoal<Player> seekPlayers() {
        return new NearestAttackableTargetGoal<>(this, Player.class, false, false) {
            @Override
            public boolean canUse() {
                return !Creature.this.beastBlind() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !Creature.this.beastBlind() && super.canContinueToUse();
            }
        };
    }

    private boolean beastBlind() {
        return this.beast != null && this.beast.blind();
    }

    /** O golpe da fera do Luminous, que a meta de perseguição pede quando o alvo está ao alcance. */
    void beastAttack(ServerLevel level, LivingEntity target) {
        if (this.beast != null) this.beast.attack(level, target);
    }

    /** O comportamento de fera do Luminous Beasts; null nas outras criaturas. */
    public @Nullable Beast beast() {
        return this.beast;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (this.beast != null && this.level() instanceof ServerLevel level) this.beast.shoot(level, target);
        if (kind().lizard == Kind.Lizard.ENGINEER) Lizards.armShot(this);
    }

    public int getSkin() {
        return this.entityData.get(SKIN);
    }

    public void setSkin(int skin) {
        this.entityData.set(SKIN, skin);
    }

    /** Quantos ticks dura a morte; zero = a do jogo. */
    protected int deathTicks() {
        return kind().deathTicks;
    }

    /** A morte das feras segura a animação dela por tantos ticks antes de sumir; nas outras, a queda do jogo. */
    @Override
    protected void tickDeath() {
        if (this.beast != null && this.level() instanceof ServerLevel level) this.beast.deathTick(level, this.deathTime + 1);
        int ticks = this.deathTicks();
        if (ticks <= 0) {
            super.tickDeath();
            return;
        }
        this.deathTime++;
        if (this.deathTime >= ticks && this.level() instanceof ServerLevel level && !this.isRemoved()) {
            // os goblins somem sem o "puf" do jogo
            if (kind().brain == Kind.Brain.GOBLIN) Goblins.vanish(this, level);
            else level.broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
        builder.define(SKIN, -1);
        builder.define(ACTION, 0);
        builder.define(OWNER, java.util.Optional.empty());
        builder.define(PET, (byte) 0);
    }

    public Action action() {
        int index = this.entityData.get(ACTION) & 255;
        return index < Action.values().length ? Action.values()[index] : Action.NONE;
    }

    /** Começa uma ação; repetir a mesma também recomeça a animação. */
    public void setAction(Action action) {
        int count = (this.entityData.get(ACTION) >>> 8) + 1;
        this.entityData.set(ACTION, (count & 0x7FFFFF) << 8 | action.ordinal());
        this.actionStart = this.tickCount;
    }

    /** Segundos desde o começo da ação atual. */
    public float actionSeconds(float partialTick) {
        return (this.tickCount - this.actionStart + partialTick) / 20.0F;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (ACTION.equals(accessor)) this.actionStart = this.tickCount;
    }

    /** Centro do passeio do orc: onde ele estava no primeiro tick. */
    public Vec3 home() {
        if (this.home == null) this.home = this.position();
        return this.home;
    }

    /** O lar que ela já tem, sem marcar um. */
    protected final @Nullable Vec3 markedHome() {
        return this.home;
    }

    /** Muda o centro do passeio (a montaria guarda onde foi deixada). */
    public void setHome(@Nullable Vec3 home) {
        this.home = home;
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(VARIANT, variant);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        net.minecraft.world.entity.EntityReference.store(this.getOwnerReference(), output, "Owner");
        if (this.orderedToSit) output.putBoolean("Sitting", true);
        if (this.petMode() != 0) output.putInt("PetMode", this.petMode());
        if (this.lifeLeft >= 0) output.putInt("LifeLeft", this.lifeLeft);
        if (this.beast != null) this.beast.save(output);
        if (kind().pet != Kind.Pet.NONE) Pets.save(this, output);
        if (kind().brain == Kind.Brain.GOBLIN) Goblins.save(this, output);
        if (this.summonCooldown > 0) output.putInt("SummonCooldown", this.summonCooldown);
        if (this.home != null) {
            output.putDouble("HomeX", this.home.x);
            output.putDouble("HomeY", this.home.y);
            output.putDouble("HomeZ", this.home.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
        this.entityData.set(OWNER, java.util.Optional.ofNullable(net.minecraft.world.entity.EntityReference.readWithOldOwnerConversion(input, "Owner", this.level())));
        this.orderedToSit = input.getBooleanOr("Sitting", false);
        this.setInSittingPose(this.orderedToSit);
        this.setPetMode(input.getIntOr("PetMode", 0));
        if (this.isTame()) this.afterTamed();
        this.lifeLeft = input.getIntOr("LifeLeft", -1);
        this.summonCooldown = input.getIntOr("SummonCooldown", 0);
        if (this.beast != null) this.beast.load(input);
        if (kind().pet != Kind.Pet.NONE) Pets.load(this, input);
        if (kind().brain == Kind.Brain.GOBLIN) Goblins.load(this, input);
        double homeY = input.getDoubleOr("HomeY", Double.NaN);
        if (!Double.isNaN(homeY)) this.home = new Vec3(input.getDoubleOr("HomeX", 0.0), homeY, input.getDoubleOr("HomeZ", 0.0));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        Kind kind = kind();
        this.setVariant(kind.pickVariant(this.random));
        if (kind.pet != Kind.Pet.NONE) Pets.finalizeSpawn(this, level);
        if (kind.brain == Kind.Brain.GOBLIN) Goblins.finalizeSpawn(this, level);
        if (kind.lifetime > 0) this.lifeLeft = kind.lifetime;
        // Resistência II por 10 horas, sem partículas; um golpe de enxada tira
        if (kind.hoeBreaksResistance) this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 720000, 1, false, false));
        if (kind.becomes != null && this.random.nextFloat() < kind.becomesChance) this.becoming = true;
        // do ovo também sai da terra, como no original
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE && kind.birthTicks > 0) this.startBirth();
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    // ---------------------------------------------------------------- Legendary Creatures

    /** Começa a sair da terra: a animação de nascimento, o som no primeiro tick e a terra voando. */
    public void startBirth() {
        int ticks = kind().birthTicks;
        if (ticks <= 0) return;
        this.birthLeft = ticks + 5;
        this.setAction(Action.SPAWN);
    }

    /** Está saindo da terra. */
    public boolean isBeingBorn() {
        return this.birthLeft > 0;
    }

    private void tickBirth(ServerLevel level) {
        Kind kind = kind();
        int age = kind.birthTicks + 5 - this.birthLeft;
        if (age == 1) {
            SoundEvent sound = MysticalCreatures.sound(kind, "spawn");
            if (sound != null) level.playSound(null, this.getX(), this.getY(), this.getZ(), sound, this.getSoundSource(), 10.0F, 1.0F);
            // o devorador sai espirrando pedaços de carne (no original, uma partícula própria)
            if (kind.doomFire) {
                level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK.defaultBlockState()),
                        this.getX(), this.getY() + 0.3, this.getZ(), 30, 0.3, 0.2, 0.3, 0.1);
            }
        }
        if (--this.birthLeft == 0 && this.action() == Action.SPAWN) this.setAction(Action.NONE);
    }

    /** Alcance ao quadrado do golpe com tempo: o do original, mais a largura do alvo. */
    public double strikeReachSqr(LivingEntity target) {
        Kind.Strike strike = kind().strike;
        double reach = strike != null ? strike.reach() : this.getBbWidth() * 2.0;
        return reach * reach + target.getBbWidth();
    }

    /** Toca um som próprio da criatura ("attack", "attack_hit", "root", "step"), se ela tiver. */
    public void playOwnSound(String type, float volume) {
        this.playOwnSound(type, volume, 1.0F);
    }

    public void playOwnSound(String type, float volume, float pitch) {
        SoundEvent sound = MysticalCreatures.sound(kind(), type);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        Kind kind = kind();
        SoundEvent step = MysticalCreatures.sound(kind, "step");
        // os passos do goblin das cavernas, do engenheiro e do bruto lagartos são baixinhos
        if (step != null) this.playSound(step, kind.goblin == Kind.Goblin.CAVE || kind.brain == Kind.Brain.LIZARD ? 0.15F : 1.0F, 1.0F);
        else if (kind.stepSound != null) this.playSound(kind.stepSound, 0.15F, 1.0F);
        // a Sombra voa em silêncio
        else if (kind.beast != Kind.Beast.SHADOW) super.playStepSound(pos, state);
    }

    /** Ao sumir morto: o devorador espalha Doom Fire e o fogo-fátuo deixa a bolsa de XP. */
    @Override
    public void remove(RemovalReason reason) {
        if (kind().pet != Kind.Pet.NONE && this.level() instanceof ServerLevel level) Pets.onRemove(this, level, reason);
        if (!this.isRemoved() && this.isDeadOrDying() && this.level() instanceof ServerLevel level) {
            Kind kind = kind();
            if (kind.doomFire) net.mysticalcreatures.Legendary.spreadDoomFire(level, this);
            if (kind.purse >= 0) net.mysticalcreatures.Legendary.dropPurse(level, this, kind.purse);
        }
        super.remove(reason);
    }

    /** O fogo-fátuo, o fantasminha e o grobô não empurram nem são empurrados. */
    @Override
    public boolean isPushable() {
        return this.pushes() && super.isPushable();
    }

    @Override
    protected void pushEntities() {
        if (this.pushes()) super.pushEntities();
    }

    private boolean pushes() {
        Kind kind = kind();
        return kind.brain != Kind.Brain.WISP && kind.pet != Kind.Pet.SMALL_GHOST && kind.goblin != Kind.Goblin.GROBOT;
    }

    /** O kodama só pega ametista do chão, e só quando está livre. */
    @Override
    public boolean wantsToPickUp(ServerLevel level, net.minecraft.world.item.ItemStack stack) {
        return kind().pet == Kind.Pet.KODAMA ? Pets.wantsToPickUp(this, stack) : super.wantsToPickUp(level, stack);
    }

    @Override
    protected void pickUpItem(ServerLevel level, net.minecraft.world.entity.item.ItemEntity entity) {
        if (kind().pet == Kind.Pet.KODAMA) Pets.pickUp(this, level, entity);
        else super.pickUpItem(level, entity);
    }

    /** O kodama pega do chão pelo jeito do jogo, que põe o item na mão com saque garantido. */
    void pickUpLikeMob(ServerLevel level, net.minecraft.world.entity.item.ItemEntity entity) {
        super.pickUpItem(level, entity);
    }

    /** Os gnomos falam com a voz do aldeão uma oitava acima. */
    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * kind().voicePitch;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) this.tickClientEffects();
    }

    /** Terra saindo do chão enquanto nasce e o rastro de partículas (a areia do mojo do deserto). */
    private void tickClientEffects() {
        Kind kind = kind();
        if (this.action() == Action.SPAWN && kind.birthTicks > 0 && this.tickCount - this.actionStart < kind.birthTicks * 0.6F) {
            net.minecraft.world.level.block.state.BlockState ground = this.level().getBlockState(this.blockPosition().below());
            if (!ground.isAir()) {
                net.minecraft.core.particles.BlockParticleOption dirt = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground);
                for (int i = 0; i < 6; i++) {
                    this.level().addParticle(dirt, this.getRandomX(0.6), this.getY() + 0.1, this.getRandomZ(0.6), 0.0, 0.15, 0.0);
                }
            }
        }
        if (kind.trail != null && kind.trailEvery > 0 && this.tickCount % kind.trailEvery == 0) {
            this.level().addParticle(kind.trail, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0.0, 0.0, 0.0);
        }
        // os corvos do espantalho: 6 por tick nos 10 primeiros ticks de quem sai da terra, 5 por tick do 4º ao 8º da morte
        if (kind.crows) {
            if (this.action() == Action.SPAWN && this.tickCount - this.actionStart < 10) this.crows(6, 0.7, 0.1, 0.2);
            if (this.deathTime >= 4 && this.deathTime <= 8) this.crows(5, 0.4, 0.5, 0.5);
        }
    }

    private void crows(int count, double spread, double low, double range) {
        for (int i = 0; i < count; i++) {
            double dx = (this.random.nextDouble() * 2.0 - 1.0) * spread, dz = (this.random.nextDouble() * 2.0 - 1.0) * spread;
            this.level().addParticle(net.mysticalcreatures.Legendary.CROWS, this.getX() + dx, this.getY() + low + this.random.nextDouble() * range,
                    this.getZ() + dz, dx / 6.0, 0.23, dz / 6.0);
        }
    }

    // ---------------------------------------------------------------- habilidades do original

    /** Os lordes invocam lacaios quando o alvo muda (pegar ou largar um), com recarga. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = this.getTarget();
        // o goblin larga o alvo que não vale (outro goblin, disfarçado, criativo)
        if (target != null && kind().brain == Kind.Brain.GOBLIN && GoblinFaction.isGoblin(this) && !GoblinFaction.validTarget(target)) target = null;
        super.setTarget(target);
        Kind kind = kind();
        if (kind.summons != null && this.summonCooldown <= 0 && this.getTarget() != before && this.level() instanceof ServerLevel level) {
            this.summonCooldown = kind.summonCooldown;
            EntityType<Creature> minion = Kind.byId(kind.summons).type();
            for (int i = 0; i < kind.summonCount; i++) {
                Creature summoned = minion.spawn(level, this.blockPosition(), EntitySpawnReason.MOB_SUMMONED);
                if (summoned != null) summoned.setYRot(this.random.nextFloat() * 360.0F);
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Kind kind = kind();
        // a concha do hermit king segura tudo; a pancada lenta começa antes do dano, como no original
        if (this.beast != null && !this.beast.beforeHurt(level, source)) return false;
        for (ResourceKey<net.minecraft.world.damagesource.DamageType> type : kind.immuneTo) {
            if (source.is(type)) return false;
        }
        if (kind.pet != Kind.Pet.NONE) Pets.beforeHurt(this, level, source);
        if (kind.brain == Kind.Brain.GOBLIN && !Goblins.beforeHurt(this, level, source)) return false;
        if (kind.brain == Kind.Brain.LIZARD) Lizards.beforeHurt(this, level, source);
        if (kind.hoeBreaksResistance && source.getEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ItemTags.HOES)
                && this.hasEffect(MobEffects.RESISTANCE)) {
            this.removeEffect(MobEffects.RESISTANCE);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.HOSTILE, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.COMPOSTER, this.getX(), this.getY() + 0.6, this.getZ(), 20, 0.3, 0.3, 0.3, 0.0);
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.beast != null) this.beast.afterHurt(level, source);
        return hurt;
    }

    /**
     * O último passo: o caminho do jogo termina no bloco vizinho ao do alvo, e daí o golpe de quem mede a distância entre os corpos pode
     * não alcançar quem está parado. Com o caminho feito, segue em linha reta até encostar.
     */
    public final void closeIn(LivingEntity target, double speed) {
        net.minecraft.world.level.pathfinder.Path path = this.navigation.getPath();
        if (path == null || !path.isDone() || !path.canReach() || !path.getTarget().closerThan(target.blockPosition(), 2.0)) return;
        if (!this.onGround() && !this.isInWater() || Math.abs(target.getY() - this.getY()) > 1.5) return;
        this.moveControl.setWantedPosition(target.getX(), target.getY(), target.getZ(), speed);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = this.getTarget();
        if (target == null || !this.navigation.isDone() || this.isWithinMeleeAttackRange(target)) return;
        for (var goal : this.goalSelector.getAvailableGoals()) {
            if (goal.isRunning() && goal.getGoal() instanceof MeleeAttackGoal) this.closeIn(target, 1.2);
        }
    }

    /** O molde do MCreator acerta a uma distância fixa, medida entre os pés, e não pela caixa. */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        double reach = kind().meleeReach;
        // o creepling domado bate com o alcance do jogo, como os bichos domáveis do original
        if (reach <= 0.0 || this.isTame()) return super.isWithinMeleeAttackRange(target);
        return this.distanceToSqr(target.getX(), target.getY(), target.getZ()) <= reach * reach;
    }

    /** Some com fumaça e fogo, sem saque (o lacaio quando acaba a influência do lorde). */
    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY(), this.getZ(), 3, 0.4, 0.4, 0.4, 0.1);
        level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 6, 0.4, 0.4, 0.4, 0.1);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(), this.getZ(), 9, 0.4, 0.4, 0.4, 0.1);
        this.discard();
    }

    /** Nasceu para virar outra criatura no primeiro tick (o lorde que é ancestral). */
    public boolean willBecomeOther() {
        return this.becoming;
    }

    /** Troca esta criatura pela que ela nasceu para ser, no mesmo lugar e virada para um lado qualquer. */
    private void becomeOther(ServerLevel level) {
        Creature other = Kind.byId(kind().becomes).type().spawn(level, this.blockPosition(), EntitySpawnReason.MOB_SUMMONED);
        if (other != null) other.setYRot(this.random.nextFloat() * 360.0F);
        this.discard();
    }

    private void tickAbilities(ServerLevel level) {
        if (this.becoming) {
            this.becoming = false;
            this.becomeOther(level);
            return;
        }
        if (this.birthLeft > 0) this.tickBirth(level);
        if (this.summonCooldown > 0) this.summonCooldown--;
        if (this.lifeLeft > 0 && --this.lifeLeft == 0) this.vanish(level);
    }

    /** Onde a criatura pode nascer sozinha: a regra do {@link Kind.SpawnRule}, mais altura, lua, chance e teto. */
    public static boolean checkSpawnRules(EntityType<Creature> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        Kind kind = Kind.of(type);
        boolean natural = reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION;
        if (natural) {
            if (pos.getY() < kind.minY || pos.getY() > kind.maxY) return false;
            if (kind.chance < 1.0F && random.nextFloat() >= kind.chance) return false;
            if (kind.moonPhase >= 0 && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, Vec3.atCenterOf(pos)).index() != kind.moonPhase) return false;
            if (kind.brain == Kind.Brain.FANGS && !net.mysticalcreatures.entity.fangs.FangCreature.mayBeBorn(kind, type, level, pos)) return false;
            if (kind.brain == Kind.Brain.PRIMITIVE && !net.mysticalcreatures.entity.prim.PrimCreature.mayBeBorn(kind, type, level, pos)) return false;
            if (kind.brain == Kind.Brain.MOWZIE && !net.mysticalcreatures.entity.mowz.MowzieCreature.mayBeBorn(kind, type, level, pos)) return false;
            if (kind.cap > 0 && level.getEntities(type, new AABB(pos).inflate(Kind.CAP_RADIUS), e -> true).size() >= kind.cap) return false;
        }
        boolean anyLight = EntitySpawnReason.ignoresLightRequirements(reason);
        BlockPos below = pos.below();
        boolean ground = EntitySpawnReason.isSpawner(reason) || level.getBlockState(below).isValidSpawn(level, below, type);
        return switch (kind.spawnRule) {
            case DARK -> Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
            case WATER -> level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER) && pos.getY() <= level.getSeaLevel();
            case LAVA -> level.getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA) && level.getBlockState(pos.above()).isAir();
            case GROUND -> ground;
            // quem nasce na copa já conferiu a folha embaixo dela (a Elokosa)
            case TREETOP -> true;
            case SURFACE -> ground && (anyLight || level.canSeeSky(pos));
            case OPEN -> ground && (anyLight || level.getRawBrightness(pos, 0) > 8);
            // o kodama povoa as florestas na geração do mundo, a qualquer hora
            case NIGHT -> ground && (anyLight || kind.atGeneration && reason == EntitySpawnReason.CHUNK_GENERATION || level.getLevel().isDarkOutside()
                    && level.getBrightness(LightLayer.SKY, pos) > 0 && level.getBrightness(LightLayer.BLOCK, pos) == 0);
            case CAVE -> ground && (anyLight || !level.canSeeSky(pos) && level.getRawBrightness(pos, 0) < 8);
            case VILLAGE -> ground && (!natural || !level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(64.0)).isEmpty());
            case SHADE -> ground && (anyLight || level.getBrightness(LightLayer.BLOCK, pos) == 0 && level.getBrightness(LightLayer.SKY, pos) <= 7
                    && !level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.CAVE_AIR));
            case UNLIT -> ground && (anyLight || level.getBrightness(LightLayer.BLOCK, pos) == 0);
        };
    }

    // ---------------------------------------------------------------- monstro só quem é hostil

    /** Só os hostis impedem o jogador de dormir; um kodama por perto não. */
    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        // os goblins do original não eram monstros: não impedem o sono
        return kind().temper == Kind.Temper.HOSTILE && kind().brain != Kind.Brain.GOBLIN && !this.isTame();
    }

    /** Monstros e bichos de ambiente somem longe do jogador; os outros ficam, como animais. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
        // as Sombras e os embers invocados e o lacaio espantalho ficam, como no original
        if (kind().persistent) return false;
        return kind().category() != net.minecraft.world.entity.MobCategory.CREATURE && super.removeWhenFarAway(distSqr);
    }

    /**
     * Monstro procura o escuro (e por isso não nasce sob luz forte); bicho manso, e hostil que nasce com qualquer luz
     * ({@link Kind.SpawnRule#SURFACE}), anda por onde for.
     */
    @Override
    public float getWalkTargetValue(BlockPos pos, net.minecraft.world.level.LevelReader level) {
        Kind kind = kind();
        return kind.temper == Kind.Temper.HOSTILE && kind.spawnRule != Kind.SpawnRule.SURFACE ? super.getWalkTargetValue(pos, level) : 0.0F;
    }

    // ---------------------------------------------------------------- saque

    /** Tabela de saque da variante, para quem solta coisas diferentes conforme a textura (o goblin das cavernas). */
    public ResourceKey<LootTable> variantLootTable() {
        Kind kind = kind();
        return ResourceKey.create(Registries.LOOT_TABLE, MysticalCreatures.id("entities/" + kind.variants.get(Math.clamp(this.getVariant(), 0, kind.variants.size() - 1))));
    }

    @Override
    protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        // uma tabela posta por comando (DeathLootTable) vale mais que a da variante
        if (kind().lootByVariant && this.getLootTable().equals(this.getType().getDefaultLootTable())) {
            this.dropFromLootTable(level, source, playerKilled, this.variantLootTable());
        } else {
            super.dropFromLootTable(level, source, playerKilled);
        }
    }

    @Override
    public net.minecraft.sounds.SoundSource getSoundSource() {
        // os goblins do original não eram monstros: falam no canal neutro
        return kind().temper == Kind.Temper.HOSTILE && kind().brain != Kind.Brain.GOBLIN && !this.isTame() ? net.minecraft.sounds.SoundSource.HOSTILE : net.minecraft.sounds.SoundSource.NEUTRAL;
    }

    // ---------------------------------------------------------------- ataque

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        // o bruto lagarto começa o golpe da maça; o dano sai no meio da animação
        if (kind().lizard == Kind.Lizard.BRUTE) return Lizards.startSwing(this, target);
        // o golpe com tempo já toca a animação dele pela ação
        if (kind().strike == null) {
            this.attackAnimTicks = ATTACK_ANIM_TICKS;
            level.broadcastEntityEvent(this, (byte) 4);
        }
        boolean hit = super.doHurtTarget(level, target);
        if (hit && this.beast != null) this.beast.onMeleeHit(level, target);
        return hit;
    }

    /** O golpe do jogo puro, sem animação: o das criaturas que contam o próprio gesto. */
    protected final boolean landHit(ServerLevel level, Entity target) {
        return super.doHurtTarget(level, target);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == 4) this.attackAnimTicks = ATTACK_ANIM_TICKS;
        else if ((event == 6 || event == 7) && kind().brain == Kind.Brain.GOBLIN) Goblins.tameParticles(this, event == 7);
        else super.handleEntityEvent(event);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.attackAnimTicks > 0) this.attackAnimTicks--;
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            this.tickAbilities(level);
            if (this.beast != null) this.beast.tick(level);
            if (kind().pet != Kind.Pet.NONE && !this.isNoAi()) Pets.tick(this, level);
            if (kind().brain == Kind.Brain.GOBLIN && !this.isNoAi()) Goblins.tick(this, level);
            if (kind().brain == Kind.Brain.LIZARD && !this.isNoAi()) Lizards.tick(this, level);
        }
        if (kind().pet != Kind.Pet.NONE && this.level().isClientSide()) Pets.clientTick(this);
        if (this.beast != null && this.level().isClientSide()) this.beast.clientTick(this.level());
        if (kind().burnsInSun && !this.isNoAi() && this.level() instanceof ServerLevel level && level.isBrightOutside() && !this.isInWaterOrRain()
                && level.canSeeSky(this.blockPosition()) && this.getRemainingFireTicks() <= 0) {
            this.igniteForSeconds(8.0F);
        }
    }

    /** Tocar num goblin acorda o grupo. */
    @Override
    public void playerTouch(Player player) {
        super.playerTouch(player);
        if (kind().brain == Kind.Brain.GOBLIN) Goblins.playerTouch(this, player);
    }

    /** O bolso dos glitterons cai na morte. */
    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        if (kind().brain == Kind.Brain.GOBLIN) Goblins.dropInventory(this, level);
    }

    // ---------------------------------------------------------------- montaria (o glitteron gordo)

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        if (kind().goblin == Kind.Goblin.CHUBBY && this.getFirstPassenger() instanceof Player player) return player;
        return super.getControllingPassenger();
    }

    /** Vira na hora para onde o jogador olha. */
    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        if (kind().goblin != Kind.Goblin.CHUBBY) return;
        this.setRot(controller.getYRot(), controller.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    /** Frente, ré e lado na mesma velocidade, sem pulo. */
    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        if (kind().goblin != Kind.Goblin.CHUBBY) return super.getRiddenInput(controller, selfInput);
        return new Vec3(controller.xxa, 0.0, controller.zza);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        if (kind().goblin != Kind.Goblin.CHUBBY) return super.getRiddenSpeed(controller);
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    /** Avanço da animação de ataque, de 0 a 1; -1 quando não está atacando. */
    public float attackProgress(float partialTick) {
        if (this.attackAnimTicks <= 0) return -1.0F;
        return Math.clamp((ATTACK_ANIM_TICKS - this.attackAnimTicks + partialTick) / ATTACK_ANIM_TICKS, 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- sons

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        Kind kind = kind();
        if (kind.brain == Kind.Brain.GOBLIN) return Goblins.ambient(this);
        if (kind.ambientSound != null || kind.silentAmbient) return kind.ambientSound;
        return MysticalCreatures.sound(kind, "ambient");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        Kind kind = kind();
        SoundEvent own = MysticalCreatures.sound(kind, "hurt");
        if (own != null) return own;
        return kind.hurtSound != null ? kind.hurtSound : super.getHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        Kind kind = kind();
        if (kind.deathSound != null) return kind.deathSound;
        SoundEvent own = MysticalCreatures.sound(kind, "death");
        return own != null ? own : super.getDeathSound();
    }
}
