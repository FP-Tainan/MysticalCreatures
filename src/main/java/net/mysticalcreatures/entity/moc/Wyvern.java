package net.mysticalcreatures.entity.moc;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.MocItems;
import net.mysticalcreatures.world.WyvernLair;
import org.jspecify.annotations.Nullable;

/**
 * A serpe, dona do Covil. São doze: sete comuns, a do mar, a mãe (rara e forte) e as três em que uma essência transforma a mãe
 * domada (morta-viva, da luz e das trevas). Ora anda, ora voa; domada, aceita sela, baú e armadura de cavalo.
 */
public class Wyvern extends MocMount {
    private static final EntityDataAccessor<Integer> ARMOR_KIND = SynchedEntityData.defineId(Wyvern.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BECOMING = SynchedEntityData.defineId(Wyvern.class, EntityDataSerializers.INT);
    /** As variantes que têm regra própria, na ordem das texturas. */
    public static final int MOTHER = 4, UNDEAD = 5, LIGHT = 6, DARK = 7;
    private static final net.minecraft.world.item.Item[] ARMORS = {Items.AIR, Items.IRON_HORSE_ARMOR, Items.GOLDEN_HORSE_ARMOR, Items.DIAMOND_HORSE_ARMOR};
    private static final double[] ARMOR_POINTS = {0.0, 5.0, 7.0, 11.0};

    public Wyvern(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(4, new Walk(this, 1.0, 80));
        this.goalSelector.addGoal(4, new Roam(this, 1.0, 30));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true, (target, level) -> !this.isTame()));
        this.targetSelector.addGoal(2, new Hunt(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ARMOR_KIND, 0);
        builder.define(BECOMING, -1);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        this.setGrowth(this.random.nextInt(6) == 0 ? 50 + this.random.nextInt(50) : 80 + this.random.nextInt(20), false);
        this.applyType();
        return result;
    }

    /** A vida e o dano de cada tipo. */
    public void applyType() {
        int variant = this.getVariant();
        boolean changed = variant >= UNDEAD && variant <= DARK;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(changed ? 60.0 : variant == MOTHER ? 80.0 : kind().health);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(changed ? 8.0 : variant == MOTHER ? 12.0 : kind().damage);
        this.setHealth(this.getMaxHealth());
    }

    @Override
    protected void onTamed() {
        this.applyType();
    }

    @Override
    public int adultAge() {
        int variant = this.getVariant();
        return variant == MOTHER ? 180 : variant >= UNDEAD && variant <= DARK ? 160 : 120;
    }

    @Override
    protected int ghostAge() {
        return 140;
    }

    @Override
    protected int chestSize() {
        return 9;
    }

    @Override
    protected int saddleAge() {
        return 90;
    }

    @Override
    protected double flapThrust() {
        return 0.6;
    }

    @Override
    protected float flightFriction() {
        return this.getVariant() == MOTHER ? 0.96F : 0.94F;
    }

    @Override
    protected double seatHeight() {
        return kind().height * 0.85 * this.getAge() * 0.01;
    }

    @Override
    protected double seatForward() {
        return this.getAge() * 0.003;
    }

    @Override
    public int maxHeight() {
        return this.isTame() ? 5 : 18;
    }

    /** Voando, vai a 0,4 em vez de 0,3. */
    @Override
    public void setSpeed(float speed) {
        super.setSpeed(this.flightMode() && speed > 0.0F && this.getControllingPassenger() == null ? speed * 4.0F / 3.0F : speed);
    }

    @Override
    protected boolean isPrey(LivingEntity target) {
        return target.getBbHeight() <= 1.0F && target.getBbWidth() <= 1.0F;
    }

    @Override
    protected boolean readyToHunt() {
        return !this.isHeld() && !this.isVehicle();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    // ---------------------------------------------------------------- a armadura e a transformação

    public int armorKind() {
        return this.entityData.get(ARMOR_KIND);
    }

    public void setArmorKind(int armor) {
        this.entityData.set(ARMOR_KIND, armor);
        this.getAttribute(Attributes.ARMOR).setBaseValue(ARMOR_POINTS[armor]);
    }

    /** A mãe domada vira outra coisa em 100 ticks. */
    public void transform(int variant) {
        this.entityData.set(BECOMING, variant);
        this.gesture(Gesture.TRANSFORM);
    }

    @Override
    protected @Nullable InteractionResult special(Player player, InteractionHand hand, ItemStack stack) {
        if (!this.isTame() || !this.isOwnedBy(player)) return null;
        boolean server = this.level() instanceof ServerLevel, grown = this.getAge() > this.saddleAge();
        for (int armor = 1; armor < ARMORS.length; armor++) {
            if (!grown || !stack.is(ARMORS[armor])) continue;
            if (server) {
                boolean bare = this.armorKind() == 0;
                this.dropArmor((ServerLevel) this.level());
                stack.consume(1, player);
                this.setArmorKind(armor);
                if (bare) this.playMoc("armor_on");
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isGhost()) return null;
        // a essência da luz numa serpe comum da selva, mista, da areia ou do sol põe um ovo igual a ela
        if (stack.is(MocItems.ESSENCE_LIGHT) && grown && this.getVariant() < MOTHER) {
            if (server) {
                MocItems.bottle(player, hand, stack);
                MocEgg.lay((ServerLevel) this.level(), player.position(), MocEgg.WYVERN, this.getVariant());
            }
            return InteractionResult.SUCCESS;
        }
        if (this.getVariant() != MOTHER || this.ticks(Gesture.TRANSFORM) != 0) return null;
        int becomes = stack.is(MocItems.ESSENCE_UNDEAD) ? UNDEAD : stack.is(MocItems.ESSENCE_LIGHT) ? LIGHT : stack.is(MocItems.ESSENCE_DARKNESS) ? DARK : -1;
        if (becomes < 0) return null;
        if (server) {
            MocItems.bottle(player, hand, stack);
            this.transform(becomes);
        }
        return InteractionResult.SUCCESS;
    }

    private void dropArmor(ServerLevel level) {
        if (this.armorKind() == 0) return;
        this.playMoc("armor_off");
        this.drop(level, new ItemStack(ARMORS[this.armorKind()]));
        this.setArmorKind(0);
    }

    @Override
    protected void dropGear(ServerLevel level) {
        this.dropArmor(level);
        super.dropGear(level);
    }

    @Override
    protected void onGesture(Gesture gesture, int tick) {
        if (!(this.level() instanceof ServerLevel)) return;
        if (gesture == Gesture.WING && tick == 5) this.playMoc("wyvern_wing_flap");
        if (gesture != Gesture.TRANSFORM) return;
        if (tick == 40) this.playMoc("transform");
        int becomes = this.entityData.get(BECOMING);
        if (tick < Gesture.TRANSFORM.ticks || becomes < 0) return;
        this.setVariant(becomes);
        this.applyType();
        this.entityData.set(BECOMING, -1);
    }

    // ---------------------------------------------------------------- vida

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || this.isNoAi() || !this.isAlive()) return;
        if (this.isHeld()) this.setFlag(AIRBORNE, false);
        else if (!this.isTame() && this.random.nextInt(300) == 0) this.setFlag(AIRBORNE, !this.flightMode());
        if (this.getTarget() != null && !this.isTame() && !this.isHeld() && this.random.nextInt(20) == 0) this.setFlag(AIRBORNE, true);
        if (this.getDeltaMovement().y > 0.5) this.setDeltaMovement(this.getDeltaMovement().x, 0.5, this.getDeltaMovement().z);
        // no Covil, a que despenca das ilhas some
        if (!this.isTame() && this.getY() < 10.0 && level.dimension() == WyvernLair.LEVEL && this.random.nextInt(50) == 0) this.discard();
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.gesture(Gesture.MOUTH);
        return super.doHurtTarget(level, target);
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target) {
        if (target instanceof Player && this.random.nextInt(3) == 0) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0), this);
            this.playMoc("wyvern_poisoning");
        }
    }

    @Override
    public boolean isInvertedHealAndHarm() {
        return this.getVariant() == UNDEAD || this.isGhost() || super.isInvertedHealAndHarm();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (!this.level().isClientSide()) this.gesture(Gesture.MOUTH);
        return super.getAmbientSound();
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        if (!this.level().isClientSide()) this.gesture(Gesture.MOUTH);
        return super.getHurtSound(source);
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("ArmorType", this.armorKind());
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setArmorKind(Math.clamp(input.getIntOr("ArmorType", 0), 0, ARMORS.length - 1));
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        look.armor = this.armorKind();
        look.lift = look.sitting ? 0.4F : 0.0F;
        look.diving = this.isVehicle() && look.onAir && this.getDeltaMovement().y < -0.3;
        int tick = this.ticks(Gesture.TRANSFORM), becomes = this.entityData.get(BECOMING);
        if (becomes >= 0 && tick > 0 && (tick % 5 == 0 || tick > 50 && tick % 3 == 0 || tick > 75 && tick % 4 == 0)) look.texture = kind().variants.get(becomes);
    }
}
