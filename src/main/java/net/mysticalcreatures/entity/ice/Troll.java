package net.mysticalcreatures.entity.ice;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.BeastItems;
import org.jspecify.annotations.Nullable;

/** O troll das cavernas: uma arma por troll, cura-se sozinho, não sente flechas e vira pedra ao sol. */
public class Troll extends IceCreature {
    /** As armas, na ordem do original. */
    public enum Weapon {
        AXE, COLUMN, COLUMN_FOREST, COLUMN_FROST, HAMMER, TRUNK, TRUNK_FROST;

        public final String id = "troll_weapon_" + this.name().toLowerCase(Locale.ROOT);
    }

    public static final int FOREST = 0, FROST = 1, MOUNTAIN = 2;
    /** Os nomes das variantes, como estão nas texturas e nas tabelas de saque. */
    public static final List<String> BREEDS = List.of("forest", "frost", "mountain");
    private static final List<List<Weapon>> ARMS = List.of(List.of(Weapon.TRUNK, Weapon.COLUMN_FOREST, Weapon.AXE, Weapon.HAMMER),
            List.of(Weapon.COLUMN_FROST, Weapon.TRUNK_FROST, Weapon.AXE, Weapon.HAMMER), List.of(Weapon.COLUMN, Weapon.AXE, Weapon.HAMMER));
    private static final EntityDataAccessor<Integer> WEAPON = SynchedEntityData.defineId(Troll.class, EntityDataSerializers.INT);

    public Troll(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Fundo na caverna: pelo menos onze blocos abaixo da superfície. */
    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return pos.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 10;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WEAPON, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new FleeDaylight());
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F, 1.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    public final Weapon weapon() {
        return Weapon.values()[Math.clamp(this.entityData.get(WEAPON), 0, Weapon.values().length - 1)];
    }

    public final void setWeapon(Weapon weapon) {
        this.entityData.set(WEAPON, weapon.ordinal());
    }

    public static int breedOf(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
        List<Integer> fit = new ArrayList<>();
        var biome = level.getBiome(pos);
        if (biome.value().coldEnoughToSnow(pos, level.getSeaLevel())) fit.add(FROST);
        if (biome.is(BiomeTags.IS_FOREST)) fit.add(FOREST);
        if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL)) fit.add(MOUNTAIN);
        return fit.isEmpty() ? random.nextInt(BREEDS.size()) : fit.get(random.nextInt(fit.size()));
    }

    /** Uma das armas que esta raça usa. */
    public final void arm() {
        List<Weapon> arms = ARMS.get(Math.floorMod(this.getVariant(), ARMS.size()));
        this.setWeapon(arms.get(this.random.nextInt(arms.size())));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(breedOf(level, this.blockPosition(), this.random));
        this.arm();
        return data;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Weapon", this.weapon().ordinal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(WEAPON, input.getIntOr("Weapon", 0));
    }

    // ---------------------------------------------------------------- golpes

    /** O golpe só sai no meio da animação. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.animate(this.random.nextBoolean() ? MowzAnim.TROLL_STRIKE_VERTICAL : MowzAnim.TROLL_STRIKE_HORIZONTAL);
        return true;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim == MowzAnim.TROLL_ROAR && tick == 5) this.cry("troll_roar", 1.0F, 1.0F);
        boolean down = anim == MowzAnim.TROLL_STRIKE_VERTICAL;
        if (tick != 10 || !down && anim != MowzAnim.TROLL_STRIKE_HORIZONTAL) return;
        this.playSound(SoundEvents.ANVIL_LAND, 2.5F, 0.5F);
        LivingEntity target = this.getTarget();
        if (this.isDeadOrDying() || target == null) return;
        if (down && this.quakes(level, target)) {
            Vec3 at = this.ahead(1.9, 0.0, this.getEyeHeight() / 2.0F);
            level.explode(this, at.x, at.y, at.z, 1.0F + this.random.nextFloat(), Level.ExplosionInteraction.MOB);
        }
        if (this.distanceToSqr(target) >= 4.0) return;
        this.bite(level, target, 1.0F);
        if (down) return;
        // de lado, a arma o joga para onde o troll está virado (no original os eixos saíam trocados)
        double yaw = Math.toRadians(this.getYRot());
        target.setDeltaMovement(-Math.sin(yaw), 0.4, Math.cos(yaw));
        target.needsSync = true;
    }

    /** Sem caminho até quem está quase ao alcance, ele abre um a pancadas. */
    private boolean quakes(ServerLevel level, LivingEntity target) {
        double far = this.distanceToSqr(target);
        return this.getNavigation().isDone() && far > 3.0 && far < 30.0 && level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    /** A poeira do chão onde a arma bate. */
    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        if (anim != MowzAnim.TROLL_STRIKE_VERTICAL || tick != 10) return;
        Vec3 at = this.ahead(1.9, 0.0, 0.2);
        BlockState ground = this.level().getBlockState(BlockPos.containing(at.x, at.y - 1.0, at.z));
        if (ground.isAir()) return;
        for (int i = 0; i < 20; i++) {
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x + this.random.nextFloat() - 0.5, at.y + this.random.nextFloat() - 0.5, at.z + this.random.nextFloat() - 0.5,
                    this.random.nextGaussian() * 0.07, this.random.nextGaussian() * 0.07, this.random.nextGaussian() * 0.07);
        }
    }

    @Override
    protected void tickBody() {}

    @Override
    protected void tickMind(ServerLevel level) {
        boolean day = level.isBrightOutside();
        if (this.getNavigation() instanceof GroundPathNavigation navigation) navigation.setAvoidSun(day);
        if (day && level.canSeeSky(this.blockPosition())) {
            Stone.turn(level, this);
            return;
        }
        LivingEntity target = this.getTarget();
        if (this.idle() && target != null && this.random.nextInt(100) == 0) this.animate(MowzAnim.TROLL_ROAR);
        if (this.getHealth() < this.getMaxHealth() && this.tickCount % 30 == 0) this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 30, 1, false, false));
        if (target != null && this.quakes(level, target)) {
            this.lookAt(target, 30.0F, 30.0F);
            if (this.idle() && this.random.nextInt(15) == 0) this.animate(MowzAnim.TROLL_STRIKE_VERTICAL);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !source.getMsgId().contains("arrow") && super.hurtServer(level, source, damage);
    }

    @Override
    boolean scares(PathfinderMob other) {
        return Fright.isVillager(other);
    }

    // ---------------------------------------------------------------- saque e voz

    @Override
    protected String lootName() {
        return "troll_" + BREEDS.get(Math.floorMod(this.getVariant(), BREEDS.size()));
    }

    /** Uma em três vezes a arma sai inteira, já gasta; nas outras, em pedaços. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if (this.random.nextInt(3) == 0) {
            ItemStack weapon = new ItemStack(BeastItems.TROLL_WEAPONS.get(this.weapon()));
            weapon.setDamageValue(this.random.nextInt(250));
            this.spawnAtLocation(level, weapon);
            return;
        }
        int one = 1 + this.random.nextInt(2), other = 1 + this.random.nextInt(2), many = 1 + this.random.nextInt(4), more = 1 + this.random.nextInt(4);
        List<ItemStack> pieces = switch (this.weapon()) {
            case AXE -> List.of(new ItemStack(Items.STICK, one), new ItemStack(Items.COBBLESTONE, other));
            case COLUMN, COLUMN_FOREST -> List.of(new ItemStack(Items.STONE_BRICKS, one), new ItemStack(Items.STONE_BRICKS, other));
            case COLUMN_FROST -> List.of(new ItemStack(Items.STONE_BRICKS, one), new ItemStack(Items.SNOWBALL, many));
            case HAMMER -> List.of(new ItemStack(Items.BONE, one), new ItemStack(Items.COBBLESTONE, other));
            case TRUNK -> List.of(new ItemStack(Items.OAK_LOG, one), new ItemStack(Items.OAK_LOG, other));
            case TRUNK_FROST -> List.of(new ItemStack(Items.SPRUCE_LOG, many), new ItemStack(Items.SNOWBALL, more));
        };
        for (ItemStack piece : pieces) this.spawnAtLocation(level, piece);
    }

    @Override
    protected MowzAnim hurtAnim() {
        return MowzAnim.TROLL_SPEAK;
    }

    @Override
    public void playAmbientSound() {
        if (this.idle()) this.animate(MowzAnim.TROLL_SPEAK);
        super.playAmbientSound();
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.weapon = this.weapon().ordinal();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("troll_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("troll_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("troll_die");
    }

    /** De dia, a céu aberto, corre para o primeiro canto escuro. */
    private final class FleeDaylight extends Goal {
        private @Nullable Vec3 shelter;

        FleeDaylight() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Troll self = Troll.this;
            BlockPos here = self.blockPosition();
            if (!self.level().isBrightOutside() || !self.level().canSeeSky(here)) return false;
            this.shelter = null;
            for (int i = 0; i < 10 && this.shelter == null; i++) {
                BlockPos pos = here.offset(self.random.nextInt(20) - 10, self.random.nextInt(6) - 3, self.random.nextInt(20) - 10);
                if (!self.level().canSeeSky(pos) && self.getWalkTargetValue(pos) < 0.0F) this.shelter = Vec3.atBottomCenterOf(pos);
            }
            return this.shelter != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !Troll.this.getNavigation().isDone();
        }

        @Override
        public void start() {
            if (this.shelter != null) Troll.this.getNavigation().moveTo(this.shelter.x, this.shelter.y, this.shelter.z, 1.0);
        }
    }
}
