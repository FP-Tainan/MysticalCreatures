package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O guster: um redemoinho de areia com olhos. Levanta quem encosta nele, gira a pessoa no ar e só então a solta; de longe, cospe areia.
 * No deserto só aparece com o tempo fechado. A água o desmancha.
 */
public final class Guster extends AlexCreature {
    /** A cor da areia que cada um cospe. */
    private static final int[] COLORS = {0xFFF3C389, 0xFFC66127, 0xFF4E3D33};
    public static final int SAND = 0, RED = 1, SOUL = 2;
    private static final ParticleOptions[] GRAINS = {new DustParticleOptions(0xF3C389, 1.2F), new DustParticleOptions(0xC66127, 1.2F), new DustParticleOptions(0x4E3D33, 1.2F)};
    /** Quanto descansa entre um que girou e o próximo. */
    private static final int REST = 20;
    private @Nullable Entity cargo;
    private int spun, most, rest, reload = 40, path;

    public Guster(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(level.getBiome(pos).is(BiomeTags.IS_NETHER) ? blocks("guster_soul_spawns") : BlockTags.SAND)
                && (level.getBiome(pos).is(BiomeTags.IS_NETHER) || level.getLevel().isRaining() || level.getLevel().isThundering());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        var biome = level.getBiome(this.blockPosition());
        this.setVariant(biome.is(BiomeTags.IS_NETHER) ? SOUL : biome.is(BiomeTags.IS_BADLANDS) ? RED : SAND);
        return data;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Guster.class).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Guster || super.considersEntityAsAlly(other);
    }

    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    /** O que atira nele passa quase todo pelo meio. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return super.hurtServer(level, source, source.is(DamageTypeTags.IS_PROJECTILE) ? damage / 3.0F : damage);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Quem gira nele agora. */
    public @Nullable Entity cargo() {
        return this.cargo;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.tickCount % 2 == 0) level.sendParticles(GRAINS[this.getVariant()], this.getX(), this.getY(0.4), this.getZ(), 4, 0.5, 0.6, 0.5, 0.0);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (!this.onGround() && this.getDeltaMovement().y < 0.0) this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.6, 1.0));
        if (this.rest > 0) this.rest--;
        if (this.cargo != null) this.spin();
        else if (this.rest == 0) this.snatch(level, target);
        if (target == null) return;
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.cargo == target) this.navigation.stop();
        else {
            if (--this.path <= 0) {
                this.path = 8;
                this.navigation.moveTo(target, 1.25);
            }
            if (--this.reload <= 0 && this.hasLineOfSight(target)) this.spit(level, target);
        }
    }

    /** Pega a presa encostada; à toa, o item caído no chão. */
    private void snatch(ServerLevel level, @Nullable LivingEntity target) {
        if (target != null) {
            if (this.distanceTo(target) < this.getBbWidth() + 1.0F) this.lift(target);
        } else if (this.tickCount % 15 == 0) {
            level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(0.8), item -> item.isAlive() && item.onGround()).stream().findFirst().ifPresent(this::lift);
        }
    }

    @Override
    public void playerTouch(Player player) {
        super.playerTouch(player);
        if (!this.level().isClientSide() && this.cargo == null && this.rest == 0 && huntable(player) && !this.isAlliedTo(player)) this.lift(player);
    }

    private void lift(Entity other) {
        if (other.isPassenger() || other instanceof Guster) return;
        this.cargo = other;
        this.spun = 0;
        this.most = 30 + this.random.nextInt(30);
        this.voice("guster_idle", 1.0F, 0.7F);
    }

    /** Uma volta cada vez mais larga, subindo; quem é firme no chão quase não sai do lugar. */
    private void spin() {
        Entity cargo = this.cargo;
        if (!cargo.isAlive() || cargo.level() != this.level() || this.distanceToSqr(cargo) > 64.0 || cargo instanceof Player player && !huntable(player) || ++this.spun > this.most) {
            this.cargo = null;
            this.rest = REST;
            return;
        }
        double firm = cargo instanceof LivingEntity living ? Math.clamp(1.0 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0) : 1.0;
        double radius = cargo instanceof ItemEntity ? 0.2 + this.spun * 0.025 : 1.0 + this.spun * 0.05, angle = this.spun * -0.25;
        double x = this.getX() - radius * Math.sin(angle) - cargo.getX(), z = this.getZ() + radius * Math.cos(angle) - cargo.getZ();
        cargo.setDeltaMovement(x * firm, 0.1 * firm, z * firm);
        cargo.needsSync = true;
        if (cargo instanceof net.minecraft.server.level.ServerPlayer) cargo.syncVelocity = true;
    }

    private void spit(ServerLevel level, LivingEntity target) {
        this.reload = 40 + this.random.nextInt(40);
        Vec3 from = this.getEyePosition(), way = target.position().add(0.0, target.getBbHeight() * 0.33, 0.0).subtract(from);
        AlexShot.shoot(level, AlexShot.Flavor.SAND, this, from, way.add(0.0, way.horizontalDistance() * 0.15, 0.0).add(this.random.nextGaussian() * 0.4, this.random.nextGaussian() * 0.3, this.random.nextGaussian() * 0.4), 1.0, null).paint(COLORS[Math.floorMod(this.getVariant(), 3)]);
        this.playSound(SoundEvents.SAND.breakSound().orElseThrow().value(), 1.0F, 1.2F + this.random.nextFloat() * 0.2F);
    }

    @Override
    protected void tickBody() {}

    @Override
    protected @Nullable String lootName() {
        return switch (this.getVariant()) {
            case RED -> "guster_red";
            case SOUL -> "guster_soul";
            default -> null;
        };
    }
}
