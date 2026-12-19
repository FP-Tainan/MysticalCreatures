package net.mysticalcreatures.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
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
    private static final int ATTACK_ANIM_TICKS = 12;

    private int attackAnimTicks;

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
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        this.setVariant(kind().pickVariant(this.random));
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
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
        return MysticalCreatures.sound(kind(), "ambient");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        SoundEvent own = MysticalCreatures.sound(kind(), "hurt");
        return own != null ? own : super.getHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        SoundEvent own = MysticalCreatures.sound(kind(), "death");
        return own != null ? own : super.getDeathSound();
    }
}
