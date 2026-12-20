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
public class Creature extends Monster {
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.INT);
    /** Ação em curso nos 4 bits de baixo; o resto conta as trocas, para o cliente ver de novo a mesma ação. */
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.INT);
    private static final int ATTACK_ANIM_TICKS = 12;

    /**
     * O que a criatura está fazendo, para o cliente tocar a animação do original pelo tempo dela (o rugido e os tiros
     * dos orcs). O nome é o papel da animação no modelo.
     */
    public enum Action {
        NONE(""), ATTACK("attack"), ROAR("aggro"), SHOOT("shoot"), HEAVY_SHOOT("heavy"), THROW("throw");

        public final String role;

        Action(String role) {
            this.role = role;
        }
    }

    private int attackAnimTicks;
    /** Tick (no relógio da própria criatura) em que a ação atual começou. */
    private int actionStart;
    /** Ticks até sumir (o lacaio dos lordes); -1 = não some. */
    private int lifeLeft = -1;
    private int summonCooldown;
    /** Nasceu para virar outra criatura (o lorde que é ancestral): troca no primeiro tick. */
    private boolean becoming;
    /** Onde o orc nasceu: o centro do passeio dele. */
    private @Nullable Vec3 home;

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

    @Override
    public boolean canBreatheUnderwater() {
        return kind().move == Kind.Move.SWIM || super.canBreatheUnderwater();
    }

    /** Voando de verdade: criatura de voo, fora do chão e da água (a parada de vitrine aparece pousada). */
    public boolean isFlying() {
        return kind().move == Kind.Move.FLY && !this.onGround() && !this.isInWater() && !this.isNoAi();
    }

    public Kind kind() {
        return Kind.of(this.getType());
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ATTACK_DAMAGE, kind.damage)
                .add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.FOLLOW_RANGE, kind.followRange)
                .add(Attributes.FLYING_SPEED, kind.speed)
                .add(Attributes.ARMOR, kind.armor)
                .add(Attributes.KNOCKBACK_RESISTANCE, Math.clamp(kind.knockbackResistance, 0.0, 1.0))
                .add(Attributes.STEP_HEIGHT, kind.height > 2.0F ? 1.0 : 0.6);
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
                if (kind.strolls) this.goalSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.RandomStrollGoal(this, 0.8));
                this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
                this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
                this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Player.class, false, false));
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

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
        builder.define(ACTION, 0);
    }

    public Action action() {
        int index = this.entityData.get(ACTION) & 15;
        return index < Action.values().length ? Action.values()[index] : Action.NONE;
    }

    /** Começa uma ação; repetir a mesma também recomeça a animação. */
    public void setAction(Action action) {
        int count = (this.entityData.get(ACTION) >>> 4) + 1;
        this.entityData.set(ACTION, (count & 0xFFFFFF) << 4 | action.ordinal());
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
        if (this.lifeLeft >= 0) output.putInt("LifeLeft", this.lifeLeft);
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
        this.lifeLeft = input.getIntOr("LifeLeft", -1);
        this.summonCooldown = input.getIntOr("SummonCooldown", 0);
        double homeY = input.getDoubleOr("HomeY", Double.NaN);
        if (!Double.isNaN(homeY)) this.home = new Vec3(input.getDoubleOr("HomeX", 0.0), homeY, input.getDoubleOr("HomeZ", 0.0));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        Kind kind = kind();
        this.setVariant(kind.pickVariant(this.random));
        if (kind.lifetime > 0) this.lifeLeft = kind.lifetime;
        // Resistência II por 10 horas, sem partículas; um golpe de enxada tira
        if (kind.hoeBreaksResistance) this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 720000, 1, false, false));
        if (kind.becomes != null && this.random.nextFloat() < kind.becomesChance) this.becoming = true;
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    // ---------------------------------------------------------------- habilidades do original

    /** Os lordes invocam lacaios quando o alvo muda (pegar ou largar um), com recarga. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = this.getTarget();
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
        for (ResourceKey<net.minecraft.world.damagesource.DamageType> type : kind.immuneTo) {
            if (source.is(type)) return false;
        }
        if (kind.hoeBreaksResistance && source.getEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ItemTags.HOES)
                && this.hasEffect(MobEffects.RESISTANCE)) {
            this.removeEffect(MobEffects.RESISTANCE);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.HOSTILE, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.COMPOSTER, this.getX(), this.getY() + 0.6, this.getZ(), 20, 0.3, 0.3, 0.3, 0.0);
        }
        return super.hurtServer(level, source, damage);
    }

    /** O molde do MCreator acerta a uma distância fixa, medida entre os pés, e não pela caixa. */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        double reach = kind().meleeReach;
        if (reach <= 0.0) return super.isWithinMeleeAttackRange(target);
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
            if (kind.cap > 0 && level.getEntities(type, new AABB(pos).inflate(Kind.CAP_RADIUS), e -> true).size() >= kind.cap) return false;
        }
        boolean anyLight = EntitySpawnReason.ignoresLightRequirements(reason);
        BlockPos below = pos.below();
        boolean ground = EntitySpawnReason.isSpawner(reason) || level.getBlockState(below).isValidSpawn(level, below, type);
        return switch (kind.spawnRule) {
            case DARK -> Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
            case WATER -> level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER) && pos.getY() <= level.getSeaLevel();
            case GROUND -> ground;
            case SURFACE -> ground && (anyLight || level.canSeeSky(pos));
            case OPEN -> ground && (anyLight || level.getRawBrightness(pos, 0) > 8);
            case NIGHT -> ground && (anyLight || level.getLevel().isDarkOutside()
                    && level.getBrightness(LightLayer.SKY, pos) > 0 && level.getBrightness(LightLayer.BLOCK, pos) == 0);
            case CAVE -> ground && (anyLight || !level.canSeeSky(pos) && level.getRawBrightness(pos, 0) < 8);
            case VILLAGE -> ground && (!natural || !level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(64.0)).isEmpty());
            case SHADE -> ground && (anyLight || level.getBrightness(LightLayer.BLOCK, pos) == 0 && level.getBrightness(LightLayer.SKY, pos) <= 7
                    && !level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.CAVE_AIR));
        };
    }

    // ---------------------------------------------------------------- monstro só quem é hostil

    /** Só os hostis impedem o jogador de dormir; um kodama por perto não. */
    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return kind().temper == Kind.Temper.HOSTILE;
    }

    /** Monstros e bichos de ambiente somem longe do jogador; os outros ficam, como animais. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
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
        return kind().temper == Kind.Temper.HOSTILE ? net.minecraft.sounds.SoundSource.HOSTILE : net.minecraft.sounds.SoundSource.NEUTRAL;
    }

    // ---------------------------------------------------------------- ataque

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.attackAnimTicks = ATTACK_ANIM_TICKS;
        level.broadcastEntityEvent(this, (byte) 4);
        return super.doHurtTarget(level, target);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == 4) this.attackAnimTicks = ATTACK_ANIM_TICKS;
        else super.handleEntityEvent(event);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.attackAnimTicks > 0) this.attackAnimTicks--;
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) this.tickAbilities(level);
        if (kind().burnsInSun && !this.isNoAi() && this.level() instanceof ServerLevel level && level.isBrightOutside() && !this.isInWaterOrRain()
                && level.canSeeSky(this.blockPosition()) && this.getRemainingFireTicks() <= 0) {
            this.igniteForSeconds(8.0F);
        }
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
        if (kind.ambientSound != null || kind.silentAmbient) return kind.ambientSound;
        return MysticalCreatures.sound(kind, "ambient");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        Kind kind = kind();
        if (kind.hurtSound != null) return kind.hurtSound;
        SoundEvent own = MysticalCreatures.sound(kind, "hurt");
        return own != null ? own : super.getHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        Kind kind = kind();
        if (kind.deathSound != null) return kind.deathSound;
        SoundEvent own = MysticalCreatures.sound(kind, "death");
        return own != null ? own : super.getDeathSound();
    }
}
