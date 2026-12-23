package net.mysticalcreatures.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.ConversionTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveThroughVillageGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import org.jspecify.annotations.Nullable;

/**
 * Os mortos-vivos do Luminous Overworld. No original cada um estende o zumbi ou o esqueleto do jogo e soma o molde do
 * MCreator; aqui esta classe refaz sobre o {@link Creature} o que eles herdam. O esqueleto: arco, fuga do sol e do lobo,
 * errante na neve fofa. O zumbi: aldeões, portas, reforços no difícil, líder, aldeão zumbi e afogado na água. A queima ao
 * sol, a pancada sagrada e o veneno que não pega vêm das etiquetas do jogo.
 */
public class Undead extends Creature {
    private static final EntityDataAccessor<Boolean> CONVERTING = SynchedEntityData.defineId(Undead.class, EntityDataSerializers.BOOLEAN);
    private static final Identifier CALLER_CHARGE = Identifier.withDefaultNamespace("reinforcement_caller_charge");
    private static final AttributeModifier CALLEE_CHARGE = new AttributeModifier(Identifier.withDefaultNamespace("reinforcement_callee_charge"), -0.05F,
            AttributeModifier.Operation.ADD_VALUE);
    private static final Identifier LEADER_BONUS = Identifier.withDefaultNamespace("leader_zombie_bonus");
    private static final Identifier SPAWN_BONUS = Identifier.withDefaultNamespace("random_spawn_bonus");
    private static final Identifier ZOMBIE_SPAWN_BONUS = Identifier.withDefaultNamespace("zombie_random_spawn_bonus");
    /** Ticks na neve fofa (esqueleto) ou com a cabeça na água (zumbi) até começar a virar outro bicho, e quanto dura a virada. */
    public static final int FREEZE_TICKS = 140, DROWN_TICKS = 600, CONVERSION_TICKS = 300;
    /** Intervalo e alcance do tiro do molde do MCreator. */
    public static final int VOLLEY_TICKS = 50;
    public static final float VOLLEY_RANGE = 10.0F;

    // os campos nascem depois das metas (o construtor do Mob chama registerGoals), como no esqueleto do jogo
    private final RangedBowAttackGoal<Undead> bowGoal = new RangedBowAttackGoal<>(this, 1.0, 20, 15.0F);
    private final MeleeAttackGoal fistGoal = new MeleeAttackGoal(this, 1.2, false);
    private final BreakDoorGoal breakDoorGoal = new BreakDoorGoal(this, difficulty -> difficulty == Difficulty.HARD);
    private final ConversionTracker<Mob> conversion;
    private boolean canBreakDoors;

    public Undead(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        Kind kind = kind();
        this.conversion = this.isSkeleton()
                ? new ConversionTracker<>(this, CONVERTING, () -> EntityTypes.STRAY, () -> 1048,
                        () -> this.isInPowderSnow && !this.isWearingFreezeImmuneWearables(), "FreezingTime", FREEZE_TICKS, "StrayConversionTime", CONVERSION_TICKS, null)
                : new ConversionTracker<>(this, CONVERTING, () -> EntityTypes.DROWNED, () -> 1040,
                        () -> this.isEyeInFluid(FluidTags.WATER), "InWaterTime", DROWN_TICKS, "DrownedConversionTime", CONVERSION_TICKS, null);
        if (kind.helmet != null) this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(kind.helmet));
        this.reassessWeaponGoal();
    }

    private boolean isSkeleton() {
        return kind().undead == Kind.Undead.SKELETON;
    }

    private boolean isZombie() {
        return kind().undead == Kind.Undead.ZOMBIE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CONVERTING, false);
    }

    /** Virando errante ou afogado: treme, como no jogo. */
    public boolean isConverting() {
        return this.entityData.get(CONVERTING);
    }

    // ---------------------------------------------------------------- metas

    @Override
    protected void registerGoals() {
        Kind kind = kind();
        if (this.isSkeleton()) this.registerSkeletonGoals();
        else this.registerZombieGoals();
        // no submerso o golpe e o tiro têm a mesma prioridade, como no original: quem entra primeiro fica até o alvo morrer. O
        // golpe só se avalia uma vez por segundo, então quase sempre é o tiro
        if (kind.closeMelee > 0.0) {
            this.goalSelector.addGoal(1, new MeleeAttackGoal(this, kind.closeMelee, false) {
                @Override
                protected boolean canPerformAttack(LivingEntity target) {
                    // o alcance curto do molde: a menos de um bloco, entre os pés
                    double reach = this.mob.getBbWidth() * this.mob.getBbWidth() + target.getBbWidth();
                    return this.isTimeToAttack() && this.mob.distanceToSqr(target) < reach && this.mob.getSensing().hasLineOfSight(target);
                }
            });
        }
        if (kind.volley) {
            this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.25, VOLLEY_TICKS, VOLLEY_RANGE) {
                @Override
                public boolean canContinueToUse() {
                    return this.canUse();
                }
            });
        }
        if (kind.template) {
            this.goalSelector.addGoal(3, new RandomStrollGoal(this, 0.8));
            if (kind.staresAt > 0.0F) this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, kind.staresAt));
            this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
            this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
            this.targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, Player.class, false, false));
        }
        if (kind.floats) this.goalSelector.addGoal(7, new FloatGoal(this));
    }

    private void registerSkeletonGoals() {
        this.goalSelector.addGoal(2, new RestrictSunGoal(this));
        this.goalSelector.addGoal(3, new FleeSunGoal(this, 1.0));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Wolf.class, 6.0F, 1.0, 1.2));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Turtle.class, 10, true, false, Turtle.BABY_ON_LAND_SELECTOR));
    }

    private void registerZombieGoals() {
        this.goalSelector.addGoal(6, new MoveThroughVillageGoal(this, 1.0, true, 4, this::canBreakDoors));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers(ZombifiedPiglin.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Turtle.class, 10, true, false, Turtle.BABY_ON_LAND_SELECTOR));
    }

    // ---------------------------------------------------------------- o arco

    /** De arco na mão atira (a cada 2 s, 1 s no difícil); sem ele, vai no soco. */
    private void reassessWeaponGoal() {
        // o Mob põe itens antes de os campos existirem
        if (this.bowGoal == null || !this.isSkeleton() || this.level() == null || this.level().isClientSide()) return;
        this.goalSelector.removeGoal(this.fistGoal);
        this.goalSelector.removeGoal(this.bowGoal);
        if (this.isHolding(Items.BOW)) {
            this.bowGoal.setMinAttackInterval(this.level().getDifficulty() == Difficulty.HARD ? 20 : 40);
            this.goalSelector.addGoal(4, this.bowGoal);
        } else {
            this.goalSelector.addGoal(4, this.fistGoal);
        }
    }

    @Override
    public void onEquipItem(EquipmentSlot slot, ItemStack oldStack, ItemStack stack) {
        super.onEquipItem(slot, oldStack, stack);
        this.reassessWeaponGoal();
    }

    @Override
    public boolean canUseNonMeleeWeapon(ItemStack item) {
        return this.isSkeleton() && item.is(Items.BOW);
    }

    @Override
    public @Nullable TagKey<Item> getPreferredWeaponType() {
        return this.isSkeleton() ? ItemTags.SKELETON_PREFERRED_WEAPONS : super.getPreferredWeaponType();
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(this.level() instanceof ServerLevel level)) return;
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (kind().volley) {
            // a flecha simples do molde: sem som e com a mira fixa, sem olhar a dificuldade
            Arrow arrow = new Arrow(level, this, new ItemStack(Items.ARROW), null);
            double dy = target.getY() + target.getEyeHeight() - 1.1 - arrow.getY();
            arrow.shoot(dx, dy + flat * 0.2F, dz, 1.6F, 12.0F);
            level.addFreshEntity(arrow);
            return;
        }
        ItemStack bow = this.getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, Items.BOW));
        ItemStack projectile = this.getProjectile(bow);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, projectile, power, bow);
        double dy = target.getY(0.3333333333333333) - arrow.getY();
        Projectile.spawnProjectileUsingShoot(arrow, level, projectile, dx, dy + flat * arrow.getTrajectoryCorrectionFactor(), dz, 1.6F, this.rangedAttackUncertainty(level));
        this.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
    }

    // ---------------------------------------------------------------- nascimento

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        super.populateDefaultEquipmentSlots(random, difficulty);
        if (this.isSkeleton()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        } else if (random.nextFloat() < (this.level().getDifficulty() == Difficulty.HARD ? 0.05F : 0.01F)) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(random.nextInt(3) == 0 ? Items.IRON_SWORD : Items.IRON_SHOVEL));
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        RandomSource random = level.getRandom();
        float modifier = difficulty.getSpecialMultiplier();
        this.setCanPickUpLoot(random.nextFloat() < 0.55F * modifier);
        this.populateDefaultEquipmentSlots(random, difficulty);
        this.populateDefaultEquipmentEnchantments(level, random, difficulty);
        if (this.isZombie()) {
            this.setCanBreakDoors(random.nextFloat() < modifier * 0.1F);
            this.rollZombieAttributes(modifier);
        }
        return data;
    }

    /** O sorteio do zumbi do jogo: chance de reforço, um pouco de firmeza e de faro e, raro, o líder (mais vida e portas). */
    private void rollZombieAttributes(float modifier) {
        this.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(this.random.nextDouble() * 0.1F);
        this.getAttribute(Attributes.KNOCKBACK_RESISTANCE)
                .addOrReplacePermanentModifier(new AttributeModifier(SPAWN_BONUS, this.random.nextDouble() * 0.05F, AttributeModifier.Operation.ADD_VALUE));
        double follow = this.random.nextDouble() * 1.5 * modifier;
        if (follow > 1.0) {
            this.getAttribute(Attributes.FOLLOW_RANGE)
                    .addOrReplacePermanentModifier(new AttributeModifier(ZOMBIE_SPAWN_BONUS, follow, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (this.random.nextFloat() < modifier * 0.05F) this.becomeLeader();
    }

    /** O líder: chama reforço à toa, tem de duas a cinco vezes a vida e arromba portas. */
    public void becomeLeader() {
        this.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE)
                .addOrReplacePermanentModifier(new AttributeModifier(LEADER_BONUS, this.random.nextDouble() * 0.25 + 0.5, AttributeModifier.Operation.ADD_VALUE));
        this.getAttribute(Attributes.MAX_HEALTH)
                .addOrReplacePermanentModifier(new AttributeModifier(LEADER_BONUS, this.random.nextDouble() * 3.0 + 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        this.setHealth(this.getMaxHealth());
        this.setCanBreakDoors(true);
    }

    public boolean canBreakDoors() {
        return this.canBreakDoors;
    }

    public void setCanBreakDoors(boolean canBreakDoors) {
        if (this.canBreakDoors == canBreakDoors || !this.navigation.canNavigateGround()) return;
        this.canBreakDoors = canBreakDoors;
        this.navigation.setCanOpenDoors(canBreakDoors);
        if (canBreakDoors) this.goalSelector.addGoal(1, this.breakDoorGoal);
        else this.goalSelector.removeGoal(this.breakDoorGoal);
    }

    // ---------------------------------------------------------------- dia a dia

    @Override
    public void tick() {
        super.tick();
        this.conversion.tick();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // o primeiro alvo troca a textura pela dos braços que miram, e ela fica (o original nunca volta)
        if (this.isSkeleton() && this.getSkin() < 0 && !this.level().isClientSide() && this.getTarget() != null) this.raiseArms();
    }

    private void raiseArms() {
        int calm = kind().variants.size() / 2;
        this.setSkin(this.getVariant() % calm + calm);
    }

    /** O esqueleto não congela. */
    @Override
    public boolean canFreeze() {
        return !this.isSkeleton() && super.canFreeze();
    }

    @Override
    public boolean wantsToPickUp(ServerLevel level, ItemStack stack) {
        return !(this.isZombie() && stack.is(Items.GLOW_INK_SAC)) && !(this.isSkeleton() && stack.is(ItemTags.SPEARS)) && super.wantsToPickUp(level, stack);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.getSkin() >= 0) output.putBoolean("Aiming", true);
        if (this.canBreakDoors) output.putBoolean("CanBreakDoors", true);
        this.conversion.addAdditionalSaveData(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        if (this.isSkeleton() && input.getBooleanOr("Aiming", false)) this.raiseArms();
        this.setCanBreakDoors(input.getBooleanOr("CanBreakDoors", false));
        this.conversion.readAdditionalSaveData(input);
        this.reassessWeaponGoal();
    }

    // ---------------------------------------------------------------- golpes

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && this.isZombie()) {
            // zumbi em chamas e de mão vazia passa o fogo
            float difficulty = level.getCurrentDifficultyAt(this.blockPosition()).getEffectiveDifficulty();
            if (this.getMainHandItem().isEmpty() && this.isOnFire() && this.random.nextFloat() < difficulty * 0.3F) target.igniteForSeconds(2 * (int) difficulty);
        }
        return hit;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!super.hurtServer(level, source, damage)) return false;
        if (this.isZombie()) this.callReinforcement(level, source);
        return true;
    }

    /** No difícil, o zumbi ferido pode chamar outro igual, de 7 a 40 blocos dali; os dois ficam menos propensos a chamar mais. */
    private void callReinforcement(ServerLevel level, DamageSource source) {
        LivingEntity target = this.getTarget();
        if (target == null && source.getEntity() instanceof LivingEntity attacker) target = attacker;
        if (target == null || level.getDifficulty() != Difficulty.HARD || !level.isSpawningMonsters()
                || this.random.nextFloat() >= this.getAttributeValue(Attributes.SPAWN_REINFORCEMENTS_CHANCE)) return;
        EntityType<Creature> type = kind().type();
        if (!(type.create(level, EntitySpawnReason.REINFORCEMENT) instanceof Undead other)) return;
        for (int i = 0; i < 50; i++) {
            BlockPos pos = new BlockPos(this.getBlockX() + this.reinforcementOffset(), this.getBlockY() + this.reinforcementOffset(), this.getBlockZ() + this.reinforcementOffset());
            if (!SpawnPlacements.isSpawnPositionOk(type, level, pos)
                    || !SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.REINFORCEMENT, pos, level.getRandom())) continue;
            other.setPos(pos.getX(), pos.getY(), pos.getZ());
            if (level.hasNearbyAlivePlayer(pos.getX(), pos.getY(), pos.getZ(), 7.0) || !level.isUnobstructed(other) || !level.noCollision(other)
                    || level.containsAnyLiquid(other.getBoundingBox())) continue;
            other.setTarget(target);
            other.finalizeSpawn(level, level.getCurrentDifficultyAt(other.blockPosition()), EntitySpawnReason.REINFORCEMENT, null);
            level.addFreshEntityWithPassengers(other);
            AttributeInstance chance = this.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
            AttributeModifier spent = chance.getModifier(CALLER_CHARGE);
            chance.addOrReplacePermanentModifier(new AttributeModifier(CALLER_CHARGE, (spent != null ? spent.amount() : 0.0) - 0.05, AttributeModifier.Operation.ADD_VALUE));
            other.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).addOrReplacePermanentModifier(CALLEE_CHARGE);
            return;
        }
    }

    private int reinforcementOffset() {
        return Mth.nextInt(this.random, 7, 40) * Mth.nextInt(this.random, -1, 1);
    }

    /** O aldeão morto por um zumbi vira aldeão zumbi: sempre no difícil, metade das vezes no normal. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source) {
        boolean perished = super.killedEntity(level, entity, source);
        Difficulty difficulty = level.getDifficulty();
        if (!this.isZombie() || !(entity instanceof Villager villager) || difficulty != Difficulty.NORMAL && difficulty != Difficulty.HARD) return perished;
        if (difficulty != Difficulty.HARD && this.random.nextBoolean()) return perished;
        ZombieVillager turned = villager.convertTo(EntityTypes.ZOMBIE_VILLAGER, ConversionParams.single(villager, true, true), zombie -> {
            zombie.setVillagerDataFinalized(villager.getVillagerDataFinalized());
            zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(zombie.blockPosition()), EntitySpawnReason.CONVERSION, new Zombie.ZombieGroupData(false, true));
            zombie.setVillagerData(villager.getVillagerData());
            zombie.setGossips(villager.getGossips().copy());
            zombie.setTradeOffers(villager.getOffers().copy());
            zombie.setVillagerXp(villager.getVillagerXp());
            if (!this.isSilent()) level.levelEvent(null, 1026, this.blockPosition(), 0);
        });
        return turned == null && perished;
    }

    /** Some um segundo depois da morte numa nuvem maior que a do jogo, da altura do corpo. */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= 20 && this.level() instanceof ServerLevel level && !this.isRemoved()) {
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 50, 0.125, 0.7, 0.125, 0.0);
            this.remove(RemovalReason.KILLED);
        }
    }
}
