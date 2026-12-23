package net.mysticalcreatures.entity.moc;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.item.MocItems;
import org.jspecify.annotations.Nullable;

/**
 * O escorpião gigante: escala paredes, agarra e ferroa. Uma mãe em cada quatro anda com os filhotes nas costas e os solta ao
 * morrer; o filhote pego com a mão vazia vai na cabeça do jogador, fica manso e, adulto, aceita a sela.
 */
public class Scorpion extends MocMount {
    private static final EntityDataAccessor<Integer> CARRIER = SynchedEntityData.defineId(Scorpion.class, EntityDataSerializers.INT);
    public static final int DIRT = 0, CAVE = 1, NETHER = 2, FROST = 3, UNDEAD = 4;
    /** Até que idade ele cabe na mão, e a que altura vai (a do assento no jogador, no original). */
    public static final int CARRY_AGE = 60;
    public static final double CARRY_HEIGHT = 1.45;

    public Scorpion(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(2, new RestrictSunGoal(this) {
            @Override
            public boolean canUse() {
                return !Scorpion.this.isTame() && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new Walk(this, 1.0, 80));
        // só o filhote solto foge do jogador
        this.goalSelector.addGoal(5, new AvoidEntityGoal<>(this, Player.class, 4.0F, 1.0, 1.2, player -> !this.isAdult() && !this.isTame() && this.getAge() <= 70));
        this.goalSelector.addGoal(6, new LeapAtTargetGoal(this, 0.4F));
        this.goalSelector.addGoal(6, new PetGoals.Follow(this, 1.0, 4.0F, 2.0F));
        this.goalSelector.addGoal(7, new FleeSunGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !Scorpion.this.isTame() && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true, (target, level) -> !this.isTame() && this.isAdult()));
        this.targetSelector.addGoal(2, new Hunt(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CARRIER, 0);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        boolean cave = this.getY() < 50.0 && !level.canSeeSky(this.blockPosition());
        this.setVariant(Manticore.biomeType(level, this, NETHER, FROST, cave ? CAVE : DIRT));
        this.setBabies(this.random.nextInt(4) == 0);
        return result;
    }

    public boolean hasBabies() {
        return this.isAdult() && this.flag(BABIES);
    }

    public void setBabies(boolean babies) {
        this.setFlag(BABIES, babies);
    }

    @Override
    protected void onTamed() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40.0);
    }

    @Override
    public boolean flightMode() {
        return false;
    }

    @Override
    protected boolean canFly() {
        return false;
    }

    @Override
    public void flap() {}

    @Override
    public boolean isFlying() {
        return false;
    }

    @Override
    protected boolean leavesGhost() {
        return false;
    }

    @Override
    public int adultAge() {
        return 120;
    }

    @Override
    protected int chestSize() {
        return 0;
    }

    @Override
    protected int saddleAge() {
        return 119;
    }

    @Override
    protected double seatHeight() {
        return kind().height * 0.75 - 0.15;
    }

    @Override
    protected double seatForward() {
        return -0.2;
    }

    @Override
    protected boolean isPrey(LivingEntity target) {
        return target.getBbHeight() <= 1.0F && target.getBbWidth() <= 1.0F;
    }

    @Override
    protected boolean readyToHunt() {
        return this.isTame() && super.readyToHunt();
    }

    @Override
    protected boolean fightsBack() {
        return this.isAdult();
    }

    @Override
    public boolean fireImmune() {
        return super.fireImmune() || this.getVariant() == NETHER;
    }

    @Override
    public boolean onClimbable() {
        return this.horizontalCollision && this.carrier() == null || super.onClimbable();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    // ---------------------------------------------------------------- na mão do jogador

    /** Quem o leva pendurado na mão. O jogo de hoje não deixa um bicho montar num jogador, então ele acompanha a posição. */
    public @Nullable Player carrier() {
        int id = this.entityData.get(CARRIER);
        return id != 0 && this.level().getEntity(id) instanceof Player player ? player : null;
    }

    public void setCarrier(@Nullable Player player) {
        this.entityData.set(CARRIER, player == null ? 0 : player.getId());
        this.setNoGravity(player != null);
    }

    @Override
    public boolean isHeld() {
        return super.isHeld() || this.entityData.get(CARRIER) != 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.entityData.get(CARRIER) == 0) return;
        Player carrier = this.carrier();
        if (carrier == null || !carrier.isAlive() || carrier.isSpectator() || this.getAge() >= CARRY_AGE) {
            if (!this.level().isClientSide()) this.setCarrier(null);
            return;
        }
        this.setPos(carrier.getX(), carrier.getY() + CARRY_HEIGHT, carrier.getZ());
        this.setYRot(carrier.getYRot());
        this.yBodyRot = this.yHeadRot = carrier.getYRot();
        this.setDeltaMovement(Vec3.ZERO);
        this.resetFallDistance();
        // agachar joga ele para a frente, com o embalo de quem o leva
        if (!this.level().isClientSide() && carrier.isShiftKeyDown()) this.throwOff(carrier);
    }

    private void throwOff(Player carrier) {
        this.setCarrier(null);
        Vec3 push = carrier.getKnownMovement();
        this.setPos(carrier.getX() + carrier.getLookAngle().x, carrier.getY() + 1.0, carrier.getZ() + carrier.getLookAngle().z);
        this.setDeltaMovement(push.x * 5.0, push.y / 2.0 + 0.5, push.z * 5.0);
        this.playSound(SoundEvents.CHICKEN_EGG, 1.0F, 1.0F);
    }

    @Override
    public boolean isPushable() {
        return this.entityData.get(CARRIER) == 0 && super.isPushable();
    }

    @Override
    protected @Nullable InteractionResult special(Player player, InteractionHand hand, ItemStack stack) {
        boolean server = this.level() instanceof ServerLevel;
        if (this.carrier() == player) {
            if (server) this.throwOff(player);
            return InteractionResult.SUCCESS;
        }
        if (stack.isEmpty() && !this.isAdult() && this.getAge() < CARRY_AGE && this.carrier() == null && (!this.isTame() || this.isOwnedBy(player))) {
            if (server) {
                if (!this.isTame()) this.tame(player);
                this.setCarrier(player);
            }
            return InteractionResult.SUCCESS;
        }
        if (!this.isTame() || !this.isOwnedBy(player)) return null;
        if (stack.is(MocItems.ESSENCE_UNDEAD) && this.getVariant() != UNDEAD && this.ticks(Gesture.TRANSFORM) == 0) {
            if (server) {
                MocItems.bottle(player, hand, stack);
                this.gesture(Gesture.TRANSFORM);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(MocItems.ESSENCE_DARKNESS)) {
            if (server) {
                MocItems.bottle(player, hand, stack);
                this.setHealth(this.getMaxHealth());
                MocEgg.lay((ServerLevel) this.level(), player.position(), MocEgg.SCORPION, this.getVariant());
            }
            return InteractionResult.SUCCESS;
        }
        return null;
    }

    // ---------------------------------------------------------------- vida

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide() && !this.isNoAi() && this.isAlive() && !this.isTame() && this.isAdult() && !this.hasBabies() && !this.isVehicle() && this.random.nextInt(100) == 0) this.seatMonster();
    }

    @Override
    protected void onGesture(Gesture gesture, int tick) {
        if (this.level().isClientSide()) return;
        if (gesture == Gesture.ARM && tick == 10) this.playMoc("scorpion_claw");
        if (gesture == Gesture.POISON && tick == 1) this.playMoc("scorpion_sting");
        if (gesture != Gesture.TRANSFORM) return;
        if (tick == 40) this.playMoc("transform");
        if (tick >= Gesture.TRANSFORM.ticks) this.setVariant(UNDEAD);
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target) {
        if (this.ticks(Gesture.POISON) != 0 || this.random.nextInt(5) != 0) {
            this.gesture(Gesture.ARM);
            return;
        }
        this.gesture(Gesture.POISON);
        if (this.getVariant() != UNDEAD) Manticore.sting(level, this, target, this.getVariant() == NETHER, this.getVariant() == FROST);
    }

    /** A mãe solta de zero a quatro filhotes, que ainda não são de ninguém. */
    @Override
    public void die(DamageSource source) {
        boolean mother = !this.dead && this.hasBabies() && !this.isTame();
        super.die(source);
        if (!mother || !this.dead || !(this.level() instanceof ServerLevel level)) return;
        for (int i = this.random.nextInt(5); i > 0; i--) {
            if (!(this.getType().create(level, EntitySpawnReason.BREEDING) instanceof Scorpion baby)) return;
            baby.snapTo(this.getX(), this.getY(), this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
            baby.setVariant(this.getVariant());
            baby.setGrowth(20, false);
            baby.setPersistenceRequired();
            level.addFreshEntity(baby);
            baby.playSound(SoundEvents.CHICKEN_EGG, 1.0F, 1.0F);
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (!this.level().isClientSide()) this.gesture(Gesture.MOUTH);
        return super.getAmbientSound();
    }

    @Override
    public void look(MocLook look, float partialTick) {
        super.look(look, partialTick);
        look.babies = this.hasBabies();
        look.climbing = !this.onGround() && this.horizontalCollision && this.entityData.get(CARRIER) == 0;
        look.carried = this.entityData.get(CARRIER) != 0;
        int variant = this.getVariant(), tick = this.ticks(Gesture.TRANSFORM);
        if (tick > 0 && (tick % 5 == 0 || tick > 50 && tick % 3 == 0 || tick > 75 && tick % 4 == 0)) variant = UNDEAD;
        look.texture = kind().variants.get(variant) + (look.saddled ? "_saddle" : "");
        // o adulto é desenhado no tamanho do modelo; o filhote, pela idade
        if (look.adult) look.size = 1.0F;
        look.lift = (look.sitting ? 0.4F : 0.0F) - (look.adult ? 0.1F : 0.0F);
    }

    /** O filhote só deixa linha. */
    @Override
    public net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> variantLootTable() {
        return !this.isAdult() ? net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.mysticalcreatures.MysticalCreatures.id("entities/scorpion_baby")) : super.variantLootTable();
    }
}
