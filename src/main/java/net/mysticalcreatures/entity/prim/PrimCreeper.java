package net.mysticalcreatures.entity.prim;

import java.util.Collection;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import org.jspecify.annotations.Nullable;

/** O que os três creepers têm em comum: o pavio, a carga do raio, a infância e a obediência de quem nasceu de um ovo misterioso. */
public abstract class PrimCreeper extends PrimCreature {
    public static final int FUSE = 30, CHILDHOOD = 24000;
    private static final EntityDataAccessor<Integer> SWELL_DIR = SynchedEntityData.defineId(PrimCreeper.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> POWERED = SynchedEntityData.defineId(PrimCreeper.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> IGNITED = SynchedEntityData.defineId(PrimCreeper.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BABY = SynchedEntityData.defineId(PrimCreeper.class, EntityDataSerializers.BOOLEAN);
    protected int swell;
    private int oldSwell, age;

    protected PrimCreeper(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SWELL_DIR, -1);
        builder.define(POWERED, false);
        builder.define(IGNITED, false);
        builder.define(BABY, false);
    }

    /** O que todo domado faz: senta, segue o dono e compra as brigas dele. */
    protected final void petGoals() {
        this.goalSelector.addGoal(1, new PetGoals.Sit(this));
        this.goalSelector.addGoal(5, new PetGoals.Follow(this, 1.0, 8.0F, 2.0F));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
    }

    /** Os selvagens procuram o jogador; os domados não. */
    protected static final class WildHunt extends NearestAttackableTargetGoal<Player> {
        private final PrimCreeper creeper;
        private final java.util.function.BooleanSupplier when;

        WildHunt(PrimCreeper creeper, java.util.function.BooleanSupplier when) {
            super(creeper, Player.class, true);
            this.creeper = creeper;
            this.when = when;
        }

        @Override
        public boolean canUse() {
            return !this.creeper.isTame() && this.when.getAsBoolean() && super.canUse();
        }
    }

    // ---------------------------------------------------------------- pavio

    public int swellDir() {
        return this.entityData.get(SWELL_DIR);
    }

    public void setSwellDir(int dir) {
        this.entityData.set(SWELL_DIR, dir);
    }

    public boolean isPowered() {
        return this.entityData.get(POWERED);
    }

    public void setPowered(boolean powered) {
        this.entityData.set(POWERED, powered);
    }

    public boolean isIgnited() {
        return this.entityData.get(IGNITED);
    }

    /** Sentado, o domado não acende por nada. */
    protected boolean holdsFuse() {
        return this.isTame() && this.isOrderedToSit();
    }

    @Override
    public void tick() {
        if (this.isAlive()) {
            this.oldSwell = this.swell;
            if (this.holdsFuse()) {
                this.swell = 0;
                if (!this.level().isClientSide()) this.setSwellDir(-1);
            }
            if (this.isIgnited() && !this.level().isClientSide()) this.setSwellDir(1);
            int dir = this.swellDir();
            if (dir > 0 && this.swell == 0) {
                this.playSound(SoundEvents.CREEPER_PRIMED, 1.0F, 0.5F);
                this.gameEvent(GameEvent.PRIME_FUSE);
            }
            this.swell = Math.clamp(this.swell + dir, 0, FUSE);
            if (this.swell >= FUSE && this.level() instanceof ServerLevel level) this.burst(level);
        }
        super.tick();
        if (this.level() instanceof ServerLevel && this.age < 0 && ++this.age == 0) this.entityData.set(BABY, false);
    }

    /** O fim do pavio. */
    protected void burst(ServerLevel level) {
        this.dead = true;
        this.blast(level);
        this.triggerOnDeathMobEffects(level, Entity.RemovalReason.KILLED);
        this.discard();
    }

    /** A explosão, dobrada no carregado, e a nuvem com os efeitos que ele tivesse. */
    protected final void blast(ServerLevel level) {
        level.explode(this, this.getX(), this.getY(), this.getZ(), this.isPowered() ? 6.0F : 3.0F, Level.ExplosionInteraction.MOB);
        Collection<MobEffectInstance> effects = this.getActiveEffects();
        if (effects.isEmpty()) return;
        AreaEffectCloud cloud = new AreaEffectCloud(level, this.getX(), this.getY(), this.getZ());
        cloud.setRadius(2.5F);
        cloud.setRadiusOnUse(-0.5F);
        cloud.setWaitTime(10);
        cloud.setDuration(300);
        cloud.setRadiusPerTick(-cloud.getRadius() / cloud.getDuration());
        for (MobEffectInstance effect : effects) cloud.addEffect(new MobEffectInstance(effect));
        level.addFreshEntity(cloud);
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
        super.thunderHit(level, bolt);
        this.setPowered(true);
    }

    // ---------------------------------------------------------------- domado e filhote

    @Override
    public boolean isBaby() {
        return this.entityData.get(BABY);
    }

    @Override
    public void setBaby(boolean baby) {
        this.age = baby ? -CHILDHOOD : 0;
        this.entityData.set(BABY, baby);
        this.refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (BABY.equals(accessor)) this.refreshDimensions();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isTame() && this.isOwnedBy(player)) {
            if (stack.is(Items.GUNPOWDER) && this.getHealth() < this.getMaxHealth()) {
                if (this.level() instanceof ServerLevel) {
                    stack.consume(1, player);
                    this.heal(20.0F);
                    this.puff(ParticleTypes.HEART, 5);
                }
                return InteractionResult.SUCCESS;
            }
            if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
                if (this.level() instanceof ServerLevel) {
                    this.setOrderedToSit(!this.isOrderedToSit());
                    this.puff(ParticleTypes.NOTE, 3);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (stack.is(ItemTags.CREEPER_IGNITERS)) {
            this.level().playSound(player, this.getX(), this.getY(), this.getZ(), stack.is(Items.FIRE_CHARGE) ? SoundEvents.FIRECHARGE_USE : SoundEvents.FLINTANDSTEEL_USE, this.getSoundSource(), 1.0F, this.random.nextFloat() * 0.4F + 0.8F);
            if (!this.level().isClientSide()) {
                this.entityData.set(IGNITED, true);
                if (stack.isDamageableItem()) stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
                else stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isTame() && (source.is(DamageTypes.FIREWORKS) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALL) || source.is(DamageTypes.DROWN))) return false;
        return super.hurtServer(level, source, damage);
    }

    /** O creeper não bate. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        return true;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CREEPER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.CREEPER_DEATH;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Powered", this.isPowered());
        output.putBoolean("Ignited", this.isIgnited());
        output.putInt("Age", this.age);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setPowered(input.getBooleanOr("Powered", false));
        this.entityData.set(IGNITED, input.getBooleanOr("Ignited", false));
        this.age = input.getIntOr("Age", 0);
        this.entityData.set(BABY, this.age < 0);
    }

    /** O inchaço do creeper do jogo: treme na largura e estica pouco. */
    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.swelling = Mth.lerp(partialTick, this.oldSwell, this.swell) / (FUSE - 2);
        float shake = 1.0F + Mth.sin(look.swelling * 100.0F) * look.swelling * 0.01F, grown = Math.clamp(look.swelling, 0.0F, 1.0F);
        grown = grown * grown * grown * grown;
        look.width = (1.0F + grown * 0.4F) * shake;
        look.tall = (1.0F + grown * 0.1F) / shake;
        // o filhote ocupa metade do espaço, e o desenho acompanha
        if (this.isBaby()) {
            look.width *= 0.5F;
            look.tall *= 0.5F;
        }
        look.powered = this.isPowered();
    }

    /** Perto do alvo, para e incha; longe ou sem vê-lo, desincha. */
    protected static final class Swell extends Goal {
        private final PrimCreeper creeper;
        private final double calmDistance;
        private @Nullable LivingEntity target;

        Swell(PrimCreeper creeper, double calmDistance) {
            this.creeper = creeper;
            this.calmDistance = calmDistance;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.creeper.getTarget();
            return this.creeper.swellDir() > 0 || huntable(target) && this.creeper.distanceToSqr(target) < 9.0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.creeper.getNavigation().stop();
            this.target = this.creeper.getTarget();
        }

        @Override
        public void stop() {
            this.target = null;
        }

        @Override
        public void tick() {
            boolean near = this.target != null && this.target.isAlive() && this.creeper.distanceToSqr(this.target) <= this.calmDistance && this.creeper.getSensing().hasLineOfSight(this.target);
            this.creeper.setSwellDir(near ? 1 : -1);
        }
    }
}
