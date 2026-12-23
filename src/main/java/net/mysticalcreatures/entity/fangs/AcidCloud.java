package net.mysticalcreatures.entity.fangs;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** O ácido que fica: a poça no chão (que enche garrafas) ou a névoa que o verme roxo sopra. */
public class AcidCloud extends Entity {
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(AcidCloud.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(AcidCloud.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> PUDDLE = SynchedEntityData.defineId(AcidCloud.class, EntityDataSerializers.BOOLEAN);
    private int life = 200;
    private float damage = 1.0F;

    public AcidCloud(EntityType<? extends AcidCloud> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** A névoa: 200 ticks, 1 de dano por segundo. */
    public static AcidCloud fog(ServerLevel level, Vec3 at, float width, float height) {
        AcidCloud cloud = new AcidCloud(FangEntities.ACID_CLOUD, level);
        cloud.setPos(at);
        cloud.resize(width, height);
        return cloud;
    }

    /** A poça: 5 blocos por 3 segundos, 3 de dano por segundo, com a mancha que se espalha. */
    public static AcidCloud puddle(ServerLevel level, Vec3 at, float size) {
        AcidCloud cloud = fog(level, at, 5.0F * size, 2.0F);
        cloud.entityData.set(PUDDLE, true);
        cloud.life = 60;
        cloud.damage = 3.0F;
        level.addFreshEntity(cloud);
        level.sendParticles(FangParticles.ACID_SPLASH, at.x, at.y + 0.05 + level.getRandom().nextDouble() * 0.05, at.z, 0, size, 0.0, 0.0, 1.0);
        return cloud;
    }

    private void resize(float width, float height) {
        this.entityData.set(WIDTH, width);
        this.entityData.set(HEIGHT, height);
        this.refreshDimensions();
    }

    public boolean isPuddle() {
        return this.entityData.get(PUDDLE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WIDTH, 12.0F);
        builder.define(HEIGHT, 6.0F);
        builder.define(PUDDLE, false);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(this.entityData.get(WIDTH), this.entityData.get(HEIGHT));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (WIDTH.equals(accessor) || HEIGHT.equals(accessor)) this.refreshDimensions();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (this.tickCount >= this.life) {
                this.discard();
                return;
            }
            SoundEvent sizzle = this.isPuddle() && this.tickCount == 1 ? FangCreature.fangSound("acid_puddle") : null;
            if (sizzle != null) this.playSound(sizzle, 1.6F, 1.0F);
            if (this.tickCount % 20 == 0) this.corrode(level);
            return;
        }
        AABB box = this.getBoundingBox();
        for (int i = 0; i < 4; i++) {
            double x = Mth.lerp(this.random.nextDouble(), box.minX, box.maxX), z = Mth.lerp(this.random.nextDouble(), box.minZ, box.maxZ);
            if (!this.isPuddle()) this.level().addParticle(FangParticles.ACID_CLOUD, x, Mth.lerp(this.random.nextDouble(), box.minY, box.maxY), z, 0.0, 0.01, 0.0);
            else if (i < 3 && this.random.nextFloat() <= 0.55F) this.level().addParticle(FangParticles.ACID_BUBBLE, x, box.minY + 0.08, z, 0.0, 0.015 + this.random.nextDouble() * 0.02, 0.0);
        }
    }

    private void corrode(ServerLevel level) {
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox(), other -> !(other instanceof PurpleWorm) && FangCreature.huntable(other))) {
            target.hurtServer(level, this.damageSources().magic(), this.damage);
            target.addEffect(new MobEffectInstance(FangEffects.ACID, 120, 0, false, false, true));
        }
    }

    // ---------------------------------------------------------------- garrafas

    static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> player.getItemInHand(hand).is(Items.GLASS_BOTTLE) && !player.isSpectator() ? bottle(player, level, hand) : InteractionResult.PASS);
    }

    /** Uma garrafa vazia a 2 blocos de uma poça recolhe a poça inteira. */
    private static InteractionResult bottle(Player player, Level level, InteractionHand hand) {
        AcidCloud puddle = level.getEntitiesOfClass(AcidCloud.class, player.getBoundingBox().inflate(2.0), AcidCloud::isPuddle).stream().findFirst().orElse(null);
        if (puddle == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        puddle.discard();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL_DRAGONBREATH, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.7F, 0.8F);
        player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, PotionContents.createItemStack(Items.POTION, FangEffects.ACID_POTION)));
        return InteractionResult.SUCCESS_SERVER;
    }

    /** A poção de ácido arremessada deixa uma poça; a persistente, uma névoa. */
    public static boolean isAcid(ItemStack potion) {
        return potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(FangEffects.ACID_POTION);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.life = input.getIntOr("Life", 200);
        this.damage = input.getFloatOr("Damage", 1.0F);
        this.entityData.set(PUDDLE, input.getBooleanOr("Puddle", false));
        this.resize(input.getFloatOr("Width", 12.0F), input.getFloatOr("Height", 6.0F));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Life", this.life - this.tickCount);
        output.putFloat("Damage", this.damage);
        output.putBoolean("Puddle", this.isPuddle());
        output.putFloat("Width", this.entityData.get(WIDTH));
        output.putFloat("Height", this.entityData.get(HEIGHT));
    }
}
