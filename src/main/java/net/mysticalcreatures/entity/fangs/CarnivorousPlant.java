package net.mysticalcreatures.entity.fangs;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * A planta carnívora e o broto dela (a variante 1, que no original é outra criatura). A planta se esconde no chão e brota
 * quando algo vivo chega a 3 blocos; o broto é a armadilha em que se pisa e, bem alimentado, cresce até virar a planta.
 */
public class CarnivorousPlant extends FangCreature {
    public static final int SPROUT = 1;
    public static final int HIDDEN = 0, SHOWING = 1, READY = 2, HIDING = 3;
    /** O broto: de boca aberta, mastigando, digerindo. */
    public static final int OPEN = 0, TRAPPING = 1, CLOSED = 2;
    public static final int FOLD = 10, BITE = 15, BITE_HIT = 11, PATIENCE = 60, CHEW = 20, DIGEST = 200;
    private static final Vec3 STUCK = new Vec3(0.8, 0.75, 0.8);
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, MysticalCreatures.id("carnivorous_plant"));
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(CarnivorousPlant.class, EntityDataSerializers.INT);
    private int alone, chew, digest, meals, appetite;
    private @Nullable Vec3 root;
    /** Só no cliente: para onde a haste está virada. */
    private float stem, stemOld;

    public CarnivorousPlant(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.appetite = 2 + this.random.nextInt(2);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, HIDDEN);
    }

    @Override
    protected void registerGoals() {}

    public int state() {
        return this.entityData.get(STATE);
    }

    private void setState(int state) {
        this.entityData.set(STATE, state);
    }

    // ---------------------------------------------------------------- broto

    public boolean isSprout() {
        return this.getVariant() == SPROUT;
    }

    @Override
    public void setVariant(int variant) {
        boolean changed = variant != this.getVariant();
        super.setVariant(variant);
        if (!changed) return;
        this.refreshDimensions();
        if (this.level().isClientSide()) return;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.isSprout() ? 8.0 : kind().health);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(this.isSprout() ? 3.0 : kind().damage);
        this.setHealth(this.getMaxHealth());
        this.setState(HIDDEN);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (VARIANT.equals(accessor)) this.refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return this.isSprout() ? EntityDimensions.scalable(0.8F, 0.4F) : super.getDefaultDimensions(pose);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        SpawnGroupData group = super.finalizeSpawn(level, difficulty, reason, data);
        // uma em cinco ainda é broto
        boolean wild = reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION || reason == EntitySpawnReason.SPAWNER;
        if (wild && this.random.nextFloat() < 0.2F) this.setVariant(SPROUT);
        return group;
    }

    /** O broto que comeu o bastante vira a planta. */
    public void growUp() {
        this.meals = 0;
        this.setVariant(0);
    }

    // ---------------------------------------------------------------- caça

    private static boolean edible(LivingEntity food) {
        return !(food instanceof CarnivorousPlant) && !(food instanceof ArmorStand) && huntable(food);
    }

    private @Nullable LivingEntity food(double range) {
        LivingEntity best = null;
        double nearest = range * range;
        for (LivingEntity food : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(range), CarnivorousPlant::edible)) {
            double distance = this.distanceToSqr(food);
            if (distance >= nearest) continue;
            nearest = distance;
            best = food;
        }
        return best;
    }

    private List<LivingEntity> stepped() {
        AABB area = this.getBoundingBox().inflate(0.1, 0.0, 0.1).expandTowards(0.0, 0.6, 0.0);
        return this.level().getEntitiesOfClass(LivingEntity.class, area, CarnivorousPlant::edible);
    }

    private void rustle(String event) {
        this.sound(event, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.isSprout()) {
            if (this.state() == CLOSED) this.digest();
            else this.trap(level);
            return;
        }
        switch (this.state()) {
            case HIDDEN -> {
                if (this.food(3.0) == null) return;
                this.setState(SHOWING);
                this.act(Action.REVEAL, FOLD);
                this.rustle("plant_open");
            }
            case READY -> {
                if (this.acting()) return;
                if (this.food(3.0) != null) {
                    this.alone = 0;
                    this.act(Action.ATTACK, BITE);
                    this.rustle("plant_bite");
                } else if (this.food(4.5) != null) {
                    this.alone = 0;
                } else if (++this.alone >= PATIENCE) {
                    this.setState(HIDING);
                    this.act(Action.HIDE, FOLD);
                    this.rustle("plant_close");
                }
            }
            // voltou do disco no meio do gesto
            default -> {
                if (!this.acting()) this.setState(this.state() == SHOWING ? READY : HIDDEN);
            }
        }
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        if (action != Action.ATTACK || tick != BITE_HIT) return;
        LivingEntity food = this.food(3.5);
        if (food != null) this.strike(level, food);
    }

    @Override
    protected void onActEnd(ServerLevel level, Action action) {
        if (action == Action.REVEAL) this.setState(READY);
        if (action == Action.HIDE) this.setState(HIDDEN);
        this.alone = 0;
    }

    private void trap(ServerLevel level) {
        List<LivingEntity> caught = this.stepped();
        if (caught.isEmpty()) {
            if (this.state() != OPEN) this.rustle("plant_open");
            this.setState(OPEN);
            this.chew = 0;
            return;
        }
        this.setState(TRAPPING);
        if (++this.chew < CHEW) return;
        this.chew = 0;
        this.rustle("plant_bite");
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE), this);
        boolean fed = false;
        for (LivingEntity food : caught) {
            food.hurtServer(level, source, (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE));
            fed |= !food.isAlive();
        }
        if (!fed) return;
        this.meals++;
        this.digest = DIGEST;
        this.setState(CLOSED);
        this.rustle("plant_close");
    }

    private void digest() {
        if (--this.digest > 0) return;
        if (this.meals >= this.appetite) {
            this.growUp();
        } else {
            this.setState(OPEN);
            this.rustle("plant_open");
        }
    }

    // ---------------------------------------------------------------- enraizada

    @Override
    public void tick() {
        super.tick();
        float yaw = Math.round(this.getYRot() / 90.0F) * 90.0F;
        this.setYRot(yaw);
        this.yRotO = this.yBodyRot = this.yBodyRotO = this.yHeadRot = this.yHeadRotO = yaw;
        this.setXRot(0.0F);
        if (this.isSprout() && this.state() != CLOSED) for (LivingEntity food : this.stepped()) food.makeStuckInBlock(Blocks.AIR.defaultBlockState(), STUCK);
        if (this.level().isClientSide()) {
            this.stemOld = this.stem;
            LivingEntity food = this.state() == SHOWING || this.state() == READY ? this.food(8.0) : null;
            float want = food == null ? 0.0F : (float) (Mth.atan2(food.getZ() - this.getZ(), food.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F - yaw;
            this.stem = Mth.wrapDegrees(this.stem + Mth.wrapDegrees(want - this.stem) * 0.2F);
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
        if (this.root == null) this.root = this.position();
        else if (this.getX() != this.root.x || this.getZ() != this.root.z) this.setPos(this.root.x, this.getY(), this.root.z);
    }

    @Override
    public void knockback(double power, double x, double z, DamageSource source, float damage, boolean comesFromEffect) {}

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
        if (!this.isSprout()) super.pushEntities();
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    /** Escondida, ninguém a vê como inimiga; o broto, nunca. */
    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.isSprout() && this.state() != HIDDEN && super.canBeSeenAsEnemy();
    }

    /** O broto plantado fica. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.isSprout() && super.removeWhenFarAway(distance);
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AZALEA.hitSound().orElseThrow().value();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.AZALEA.breakSound().orElseThrow().value();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("PlantState", this.state());
        output.putInt("Digest", this.digest);
        output.putInt("Meals", this.meals);
        output.putInt("Appetite", this.appetite);
        output.storeNullable("Root", Vec3.CODEC, this.root);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setHealth(input.getFloatOr("Health", this.getMaxHealth()));
        this.setState(input.getIntOr("PlantState", HIDDEN));
        this.digest = input.getIntOr("Digest", 0);
        this.meals = input.getIntOr("Meals", 0);
        this.appetite = input.getIntOr("Appetite", this.appetite);
        this.root = input.read("Root", Vec3.CODEC).orElse(null);
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        look.headLook = false;
        if (this.isSprout()) {
            look.pose = switch (this.state()) {
                case TRAPPING -> "trap";
                case CLOSED -> "closed";
                default -> "open";
            };
            return;
        }
        if (this.state() == HIDDEN) {
            look.pose = "hide";
            look.poseAtEnd = true;
        }
        look.turn("Body", 0.0F, Mth.rotLerp(partialTick, this.stemOld, this.stem) - 90.0F, 0.0F);
    }
}
