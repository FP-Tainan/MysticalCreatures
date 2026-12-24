package net.mysticalcreatures.entity.ice;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityDataRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.BeastItems;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A estátua de quem virou pedra: guarda a criatura inteira, só para desenhá-la. Dez golpes de picareta a desfazem em pedregulho; com toque
 * suave ela sai inteira.
 */
public final class StoneStatue extends Entity {
    private static final EntityDataSerializer<CompoundTag> TAG = EntityDataSerializer.forValueType(ByteBufCodecs.TRUSTED_COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> CAPTIVE = SynchedEntityData.defineId(StoneStatue.class, TAG);
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(StoneStatue.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(StoneStatue.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> CRACKS = SynchedEntityData.defineId(StoneStatue.class, EntityDataSerializers.INT);
    /** O que não vale a pena guardar de quem virou pedra. */
    private static final String[] FORGET = {"Passengers", "UUID", "DeathTime", "HurtTime", "HurtByTimestamp", "Fire", "leash", "Brain", "CustomNameVisible", "Glowing", "Invisible"};
    private static final int LAST_CRACK = 9;
    private static final SoundEvent BREAKING = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.stone.break"));
    private @Nullable Entity captive;

    public StoneStatue(EntityType<? extends StoneStatue> type, Level level) {
        super(type, level);
    }

    static void registerData() {
        FabricEntityDataRegistry.register(MysticalCreatures.id("compound_tag"), TAG);
    }

    /** Uma estátua dele, no lugar e no rumo em que ele está; ainda fora do mundo. */
    public static StoneStatue of(LivingEntity body) {
        StoneStatue statue = new StoneStatue(IceEntities.STONE_STATUE, body.level());
        statue.hold(copy(body), body.getBbWidth(), body.getBbHeight());
        statue.snapTo(body.getX(), body.getY(), body.getZ(), body.yBodyRot, 0.0F);
        return statue;
    }

    /** Uma vazia, para quem a põe no chão; ainda fora do mundo. */
    public static StoneStatue place(Level level, Vec3 at, float yaw) {
        StoneStatue statue = new StoneStatue(IceEntities.STONE_STATUE, level);
        statue.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        return statue;
    }

    /** A criatura em dados; do jogador fica só a aparência, num manequim. */
    private static CompoundTag copy(LivingEntity body) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, body.registryAccess());
        if (body instanceof Player player) {
            output.store("profile", ResolvableProfile.CODEC, ResolvableProfile.createResolved(player.getGameProfile()));
        } else {
            body.saveWithoutId(output);
        }
        CompoundTag tag = output.buildResult();
        for (String key : FORGET) tag.remove(key);
        tag.putString("id", EntityType.getKey(body instanceof Player ? EntityTypes.MANNEQUIN : body.getType()).toString());
        return tag;
    }

    /** O jogador qualquer do item sem dono. */
    public static CompoundTag nobody() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(EntityTypes.MANNEQUIN).toString());
        return tag;
    }

    public void hold(CompoundTag captive, float width, float height) {
        this.entityData.set(CAPTIVE, captive);
        this.entityData.set(WIDTH, width);
        this.entityData.set(HEIGHT, height);
    }

    public CompoundTag captiveData() {
        return this.entityData.get(CAPTIVE);
    }

    public float captiveWidth() {
        return this.entityData.get(WIDTH);
    }

    public float captiveHeight() {
        return this.entityData.get(HEIGHT);
    }

    /** Que criatura está dentro. */
    public static @Nullable EntityType<?> typeOf(CompoundTag captive) {
        Identifier id = Identifier.tryParse(captive.getStringOr("id", ""));
        return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
    }

    public int cracks() {
        return this.entityData.get(CRACKS);
    }

    /** A criatura de dentro, parada no mesmo lugar, só para o desenho; ela nunca entra no mundo. */
    public @Nullable Entity captive() {
        if (this.captive == null) {
            EntityType<?> type = typeOf(this.captiveData());
            if (type == null) return null;
            this.captive = EntityType.create(type, TagValueInput.create(ProblemReporter.DISCARDING, this.registryAccess(), this.captiveData()), this.level(), EntitySpawnReason.LOAD).orElse(null);
            // fora do mundo ninguém lhe dá um número, e o desenho pede um; o gerador de monstros faz o mesmo
            if (this.captive != null) this.captive.setId(-1);
            if (this.captive instanceof IceCreature beast) beast.petrify();
        }
        if (this.captive != null) {
            float yaw = this.getYRot();
            this.captive.snapTo(this.getX(), this.getY(), this.getZ(), yaw, 0.0F);
            this.captive.setOldPosAndRot();
            if (this.captive instanceof LivingEntity body) {
                body.yBodyRot = body.yBodyRotO = yaw;
                body.yHeadRot = body.yHeadRotO = yaw;
                body.hurtTime = 0;
            }
        }
        return this.captive;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CAPTIVE, nobody());
        builder.define(WIDTH, 0.6F);
        builder.define(HEIGHT, 1.8F);
        builder.define(CRACKS, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (CAPTIVE.equals(accessor)) this.captive = null;
        else if (WIDTH.equals(accessor) || HEIGHT.equals(accessor)) this.refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(this.captiveWidth(), this.captiveHeight());
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public ItemStack getPickResult() {
        return BeastItems.statue(this.captiveData(), this.captiveWidth(), this.captiveHeight());
    }

    @Override
    protected double getDefaultGravity() {
        return 0.08;
    }

    @Override
    public void tick() {
        super.tick();
        this.applyGravity();
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().multiply(this.onGround() ? 0.5 : 0.91, 0.98, this.onGround() ? 0.5 : 0.91));
    }

    /** Só o golpe de um jogador conta; a picareta a racha um pouco mais a cada vez. */
    @Override
    public boolean skipAttackInteraction(Entity source) {
        if (this.level() instanceof ServerLevel level && source instanceof Player player && !this.isRemoved()) this.chip(level, player);
        return true;
    }

    private void chip(ServerLevel level, Player player) {
        ItemStack tool = player.getMainHandItem();
        this.playSound(BREAKING, 2.0F, 1.0F + (this.random.nextFloat() - this.random.nextFloat()) * 0.2F);
        if (!tool.is(ItemTags.PICKAXES)) return;
        int cracks = this.cracks() + 1;
        if (cracks <= LAST_CRACK) {
            this.entityData.set(CRACKS, cracks);
            return;
        }
        Holder<Enchantment> silk = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        this.spawnAtLocation(level, EnchantmentHelper.getItemEnchantmentLevel(silk, tool) > 0 ? this.getPickResult() : new ItemStack(Items.COBBLESTONE, 2 + this.random.nextInt(4)));
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("Captive", CompoundTag.CODEC, this.captiveData());
        output.putFloat("Width", this.captiveWidth());
        output.putFloat("Height", this.captiveHeight());
        output.putInt("Cracks", this.cracks());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.hold(input.read("Captive", CompoundTag.CODEC).orElseGet(StoneStatue::nobody), input.getFloatOr("Width", 0.6F), input.getFloatOr("Height", 1.8F));
        this.entityData.set(CRACKS, input.getIntOr("Cracks", 0));
    }
}
