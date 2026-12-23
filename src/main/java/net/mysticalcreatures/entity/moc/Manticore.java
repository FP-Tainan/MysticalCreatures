package net.mysticalcreatures.entity.moc;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import org.jspecify.annotations.Nullable;

/**
 * A manticora: leão com asas de morcego e cauda de escorpião. A selvagem vive no ar e só sai à noite; a que nasce do ovo
 * anda com o dono, caça, se cura com carne e voa montada. O ferrão envenena (a negra e a verde), congela (a azul) ou queima (a
 * do Nether).
 */
public class Manticore extends MocMount {
    public static final int NETHER = 0, DARK = 1, FROST = 2, GREEN = 3;

    public Manticore(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(2, new Roam(this, 1.0, 20));
        this.goalSelector.addGoal(4, new PetGoals.Follow(this, 1.0, 4.0F, 2.0F));
        this.goalSelector.addGoal(5, new Walk(this, 0.8, 30));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true, (target, level) -> !this.isTame()));
        this.targetSelector.addGoal(4, new Hunt(this));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        this.setVariant(biomeType(level, this, NETHER, FROST, this.random.nextBoolean() ? DARK : GREEN));
        return result;
    }

    /** O tipo pelo lugar: do Nether, do gelo ou outro. */
    static int biomeType(ServerLevelAccessor level, Creature mob, int nether, int frost, int other) {
        var biome = level.getBiome(mob.blockPosition());
        if (biome.is(BiomeTags.IS_NETHER)) return nether;
        return biome.value().coldEnoughToSnow(mob.blockPosition(), level.getSeaLevel()) ? frost : other;
    }

    /** Domada: mais forte, com o alcance de vista menor e os passos do felino. */
    @Override
    protected void onTamed() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40.0);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7.0);
        this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(12.0);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.25);
        this.setFlag(AIRBORNE, false);
    }

    @Override
    public boolean flightMode() {
        return !this.isTame() || super.flightMode();
    }

    @Override
    public int maxHeight() {
        return 10;
    }

    @Override
    public int adultAge() {
        return 130;
    }

    @Override
    protected int chestSize() {
        return 18;
    }

    @Override
    protected int saddleAge() {
        return 80;
    }

    @Override
    protected double rideSpeed() {
        return 2.0;
    }

    @Override
    protected float healing(ItemStack stack) {
        return super.healing(stack) > 0.0F ? this.getMaxHealth() : 0.0F;
    }

    @Override
    protected double seatHeight() {
        return this.isTame() ? kind().height * (0.0833 * this.getAge() - 2.5) / 10.0 : kind().height * 0.75 - 0.1;
    }

    @Override
    protected double seatForward() {
        return this.isTame() ? this.getAge() * -0.001 : 0.1;
    }

    @Override
    protected boolean burnsByDay() {
        return !this.isTame();
    }

    /** O sol a fere, embora o fogo do Nether não. */
    @Override
    protected void scorch(ServerLevel level) {
        this.hurtServer(level, this.damageSources().generic(), 1.0F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.5, 0.5, 0.5, 0.02);
    }

    /** Domada, corre a 0,37 com alvo e anda a 0,18 sem ele. */
    @Override
    public void setSpeed(float speed) {
        super.setSpeed(this.isTame() && speed > 0.0F && this.getControllingPassenger() == null ? speed * (this.getTarget() != null ? 1.48F : 0.72F) : speed);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.random.nextInt(200) == 0 && this.ticks(Gesture.TAIL) == 0 && !this.level().isClientSide()) this.gesture(Gesture.TAIL);
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || !this.isAlive()) return;
        if (!this.isTame()) {
            if (!this.isVehicle() && this.random.nextInt(200) == 0) this.seatMonster();
            return;
        }
        this.setSprinting(this.getTarget() != null);
        if (this.random.nextInt(300) == 0) this.heal(1.0F);
        if (this.tickCount % 20 == 0 && !this.isHeld() && !this.isGhost() && this.getHealth() < this.getMaxHealth()) this.scavenge(level);
    }

    /** Ferida, vai atrás da carne caída no chão e se cura com ela. */
    private void scavenge(ServerLevel level) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(12.0), item -> this.healing(item.getItem()) > 0.0F && !item.hasPickUpDelay())) {
            if (this.distanceTo(item) > 2.0F) {
                this.getNavigation().moveTo(item, 1.0);
            } else {
                item.getItem().shrink(1);
                if (item.getItem().isEmpty()) item.discard();
                this.setHealth(this.getMaxHealth());
                this.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
            }
            return;
        }
    }

    @Override
    protected void onGesture(Gesture gesture, int tick) {
        if (this.level().isClientSide()) return;
        if (gesture == Gesture.WING && tick == 5) this.playMoc("wing_flap");
        if (gesture == Gesture.POISON && tick == 1) this.playMoc("scorpion_sting");
    }

    /** Uma em cada cinco vezes é a cauda que acerta. */
    @Override
    protected void onHit(ServerLevel level, LivingEntity target) {
        if (this.ticks(Gesture.POISON) != 0 || this.random.nextInt(5) != 0) {
            this.gesture(Gesture.MOUTH);
            return;
        }
        this.gesture(Gesture.POISON);
        sting(level, this, target, this.getVariant() == NETHER, this.getVariant() == FROST);
    }

    /** A ferroada da manticora e do escorpião: fogo (só em jogador, fora do Nether), lentidão ou veneno. */
    static void sting(ServerLevel level, LivingEntity from, LivingEntity target, boolean fire, boolean frost) {
        if (fire) {
            if (target instanceof Player && !level.getBiome(target.blockPosition()).is(BiomeTags.IS_NETHER)) target.igniteForSeconds(15.0F);
        } else {
            target.addEffect(new MobEffectInstance(frost ? MobEffects.SLOWNESS : MobEffects.POISON, 70, 0), from);
        }
    }

    @Override
    public int getAmbientSoundInterval() {
        return this.isTame() ? 400 : super.getAmbientSoundInterval();
    }

    private @Nullable SoundEvent roar(String adult, String cub) {
        if (!this.level().isClientSide()) this.gesture(Gesture.MOUTH);
        return mocSound(this.isAdult() ? adult : cub);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.roar("lion_grunt", "cub_grunt");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return this.roar("lion_hurt", "cub_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return this.roar("lion_death", "cub_dying");
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        if (!this.isTame()) look.size = 1.4F;
        look.vertical = false;
    }

    /** A mansa só deixa a garra. */
    @Override
    public net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> variantLootTable() {
        return this.isTame() ? net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.mysticalcreatures.MysticalCreatures.id("entities/manticore_tame")) : super.variantLootTable();
    }
}
