package net.mysticalcreatures.entity.moc;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.item.MocItems;

/**
 * O ovo posto no chão: fora da água choca em uns dez segundos por conta própria, avisa quando falta pouco e entrega um
 * filhote manso ao jogador mais perto. Dá para pegar de volta encostando nele.
 */
public class MocEgg extends Mob {
    private static final EntityDataAccessor<Integer> SPECIES = SynchedEntityData.defineId(MocEgg.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(MocEgg.class, EntityDataSerializers.INT);
    /** De quem é o ovo. */
    public static final int SCORPION = 0, WYVERN = 1, MANTICORE = 2;
    public static final String[] CREATURES = {"scorpion", "wyvern", "manticore"};
    /** Os passos até chocar (um a cada segundo, em média), o do aviso e quantos esperam até poder ser pego. */
    public static final int HATCH = 30, WARNING = 5, PICKUP = 10;
    /** Longe de todos por tanto tempo, o ovo some. */
    private static final int FORGOTTEN = 500;
    private int hatching, laid;

    public MocEgg(EntityType<? extends MocEgg> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SPECIES, SCORPION);
        builder.define(VARIANT, 0);
    }

    /** Põe um ovo, com um empurrãozinho para o lado. */
    public static MocEgg lay(ServerLevel level, Vec3 pos, int species, int variant) {
        MocEgg egg = new MocEgg(MocEntities.EGG, level);
        egg.setKind(species, variant);
        egg.snapTo(pos.x, pos.y, pos.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        egg.setDeltaMovement((level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.3F, level.getRandom().nextFloat() * 0.05F, (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.3F);
        level.addFreshEntity(egg);
        return egg;
    }

    public void setKind(int species, int variant) {
        this.entityData.set(SPECIES, Math.clamp(species, 0, CREATURES.length - 1));
        this.entityData.set(VARIANT, variant);
    }

    public int species() {
        return this.entityData.get(SPECIES);
    }

    public int variant() {
        return this.entityData.get(VARIANT);
    }

    public ItemStack asItem() {
        return MocItems.egg(this.species(), this.variant());
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || this.random.nextInt(20) != 0) return;
        if (++this.laid > FORGOTTEN && level.getNearestPlayer(this, 24.0) == null) {
            this.discard();
            return;
        }
        if (!this.isInWater()) this.hatchStep(level);
    }

    /** Um passo da choca: a cada cinco, o ovo dá um pulinho. */
    public void hatchStep(ServerLevel level) {
        this.hatching++;
        if (this.hatching % 5 == 0) this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.2, 0.0));
        if (this.hatching == WARNING && level.getNearestPlayer(this, 24.0) instanceof Player player) {
            player.sendSystemMessage(Component.translatable("message.mysticalcreatures.egg_hatching", this.getBlockX(), this.getBlockY(), this.getBlockZ()));
        }
        if (this.hatching >= HATCH) this.hatch(level);
    }

    private void hatch(ServerLevel level) {
        if (Kind.byId(CREATURES[this.species()]).type().create(level, EntitySpawnReason.BREEDING) instanceof MocMount baby) {
            baby.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            baby.setVariant(this.variant());
            baby.setGrowth(MocMount.HATCH_AGE, false);
            baby.setPersistenceRequired();
            level.addFreshEntity(baby);
            Player player = level.getNearestPlayer(this, 24.0);
            if (player != null) baby.tame(player);
            else baby.setHealth(baby.getMaxHealth());
        }
        this.playSound(SoundEvents.CHICKEN_EGG, 1.0F, (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F);
        this.discard();
    }

    @Override
    public void playerTouch(Player player) {
        if (this.level().isClientSide() || this.laid <= PICKUP || !this.isAlive() || !player.getInventory().add(this.asItem())) return;
        this.playSound(SoundEvents.ITEM_PICKUP, 0.2F, ((this.random.nextFloat() - this.random.nextFloat()) * 0.7F + 1.0F) * 2.0F);
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !source.is(DamageTypes.DROWN) && !source.is(DamageTypes.FALL) && super.hurtServer(level, source, damage);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Species", this.species());
        output.putInt("Variant", this.variant());
        output.putInt("Hatching", this.hatching);
        output.putInt("Laid", this.laid);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setKind(input.getIntOr("Species", 0), input.getIntOr("Variant", 0));
        this.hatching = input.getIntOr("Hatching", 0);
        this.laid = input.getIntOr("Laid", 0);
    }
}
