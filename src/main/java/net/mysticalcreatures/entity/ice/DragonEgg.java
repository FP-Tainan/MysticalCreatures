package net.mysticalcreatures.entity.ice;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.block.IceBlocks;
import net.mysticalcreatures.item.IceItems;
import org.jspecify.annotations.Nullable;

/**
 * O ovo de dragão posto no chão. Cada elemento pede o seu para chocar: o de fogo, estar dentro do fogo; o de gelo, estar na água, que
 * congela em volta dele; o de raio, tomar chuva a céu aberto. Quem o pôs ali é o dono do filhote.
 */
public final class DragonEgg extends Entity {
    /** Quanto tempo leva, nas condições certas. */
    public static final int HATCHING = 7200;
    private static final EntityDataAccessor<Integer> EGG = SynchedEntityData.defineId(DragonEgg.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(DragonEgg.class, EntityDataSerializers.INT);
    private @Nullable UUID owner;

    public DragonEgg(EntityType<? extends DragonEgg> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    /** Põe um ovo no mundo. */
    public static DragonEgg lay(ServerLevel level, Vec3 at, int egg, @Nullable UUID owner) {
        DragonEgg laid = new DragonEgg(IceEntities.DRAGON_EGG, level);
        laid.entityData.set(EGG, egg);
        laid.owner = owner;
        laid.setPos(at);
        level.addFreshEntity(laid);
        return laid;
    }

    /** O filhote sai, já manso se o ovo tinha dono. */
    public static @Nullable Dragon hatch(ServerLevel level, int egg, Vec3 at, @Nullable UUID owner) {
        Element element = Element.ofEgg(egg);
        if (!(element.dragon().type().create(level, EntitySpawnReason.BREEDING) instanceof Dragon chick)) return null;
        chick.born(egg & 3, level.getRandom().nextBoolean(), 0);
        chick.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        if (owner != null) chick.setOwnerReference(EntityReference.of(owner));
        level.addFreshEntity(chick);
        if (element == Element.LIGHTNING) {
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                bolt.snapTo(at.x, at.y - 1.0, at.z);
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
            }
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.NEUTRAL, 2.5F, 1.0F);
        } else if (element == Element.FIRE) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 2.5F, 1.0F);
        }
        SoundEvent crack = MysticalCreatures.sound("ice.egg_hatch");
        if (crack != null) level.playSound(null, at.x, at.y, at.z, crack, SoundSource.NEUTRAL, 2.5F, 1.0F);
        return chick;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(EGG, 0);
        builder.define(AGE, 0);
    }

    /** A cor, de 0 a 11. */
    public int egg() {
        return this.entityData.get(EGG);
    }

    public int age() {
        return this.entityData.get(AGE);
    }

    public void setAge(int age) {
        this.entityData.set(AGE, age);
    }

    public @Nullable UUID owner() {
        return this.owner;
    }

    @Override
    public void tick() {
        super.tick();
        this.applyGravity();
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.5, this.isInWater() ? 0.8 : 0.98, 0.5));
        this.applyEffectsFromBlocks();
        if (this.level() instanceof ServerLevel level) this.brood(level);
    }

    @Override
    protected double getDefaultGravity() {
        return this.isInWater() ? 0.02 : 0.08;
    }

    /** Se está no lugar certo para chocar: o de fogo no fogo ou na lava, o de raio na chuva. */
    public boolean isWarm() {
        BlockPos pos = this.blockPosition();
        BlockState state = this.level().getBlockState(pos);
        return switch (Element.ofEgg(this.egg())) {
            case FIRE -> state.is(BlockTags.FIRE) || state.is(Blocks.LAVA);
            case ICE -> false;
            case LIGHTNING -> this.level().isRainingAt(pos) || this.level().isRainingAt(pos.above());
        };
    }

    private void brood(ServerLevel level) {
        BlockPos pos = this.blockPosition();
        if (this.isWarm()) this.setAge(this.age() + 1);
        if (Element.ofEgg(this.egg()) == Element.ICE && level.getBlockState(pos).is(Blocks.WATER) && this.random.nextInt(500) == 0) {
            this.freezeAround(level, pos);
            return;
        }
        if (this.age() <= HATCHING) return;
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        Dragon chick = hatch(level, this.egg(), new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5), this.owner);
        if (chick != null && this.hasCustomName()) chick.setCustomName(this.getCustomName());
        this.discard();
    }

    /** A água em volta do ovo de gelo congela com ele dentro. */
    public void freezeAround(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, IceBlocks.EGG_IN_ICE.defaultBlockState());
        level.playSound(null, pos, SoundEvents.GLASS.breakSound().orElseThrow().value(), SoundSource.NEUTRAL, 2.5F, 1.0F);
        if (level.getBlockEntity(pos) instanceof IceBlocks.FrozenEgg frozen) frozen.hold(this.egg(), this.age(), this.owner);
        this.discard();
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    /** Só um golpe de alguém o tira do lugar, e ele volta a ser item. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isRemoved() || source.getEntity() == null && !source.isCreativePlayer() || source.is(DamageTypeTags.IS_FIRE) && Element.ofEgg(this.egg()) == Element.FIRE) return false;
        if (!source.isCreativePlayer()) {
            ItemStack item = this.getPickResult();
            item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, this.getCustomName());
            this.spawnAtLocation(level, item);
        }
        this.discard();
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(IceItems.DRAGON_EGGS.get(this.egg()));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Egg", this.egg());
        output.putInt("Age", this.age());
        output.storeNullable("Owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(EGG, Math.clamp(input.getIntOr("Egg", 0), 0, 11));
        this.setAge(input.getIntOr("Age", 0));
        Optional<UUID> owner = input.read("Owner", UUIDUtil.CODEC);
        this.owner = owner.orElse(null);
    }
}
