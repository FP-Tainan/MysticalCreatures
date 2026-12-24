package net.mysticalcreatures.entity.saint;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.item.SaintItems;

/** O Mossback, o bichinho musgoso da selva: vai para a mão de quem o pega, voa quando atirado e solta uma nuvem tóxica ao cair ou apanhar. */
public final class Mossback extends IceMount {
    private static final int THROWN = OWN << 10;
    private static final double CLOUD = 3.25;
    private final Roles roles = new Roles();
    private int aloft, landed;

    public Mossback(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected int packSize() {
        return 0;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.3));
        this.goalSelector.addGoal(2, new Mate(this, 1.0));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.0, stack -> stack.is(SaintItems.MOSSBACK_FOOD), false));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return super.getDefaultDimensions(pose).scale(this.isBaby() ? 0.5F : 1.0F);
    }

    /** O filhote tem um fio de vida só. */
    @Override
    public void setAge(int age) {
        boolean was = this.isBaby();
        super.setAge(age);
        if (was == this.isBaby()) return;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.isBaby() ? 1.0 : this.kind().health);
        this.setHealth(this.getMaxHealth());
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean feeds = stack.is(SaintItems.MOSSBACK_FOOD) && (this.isBaby() || this.age() == 0 && !this.isInLove());
        if (!stack.isEmpty() && !feeds) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (feeds) {
            this.munch(player, stack, 1.0F);
            if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
            else this.fallInLove(level);
            return InteractionResult.SUCCESS;
        }
        player.getInventory().placeItemBackInInventory(SaintItems.holding(this), net.minecraft.util.Prediction.SERVER_ONLY);
        this.playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.2F);
        this.discard();
        return InteractionResult.SUCCESS;
    }

    /** Sai da mão de quem o atira, girando. */
    public void fling(Vec3 way) {
        this.setDeltaMovement(way.scale(1.25).add(0.0, 0.18, 0.0));
        this.needsSync = true;
        this.mark(THROWN, true);
        this.aloft = 0;
    }

    public boolean isThrown() {
        return this.marked(THROWN);
    }

    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        if (!(this.getType().create(level, EntitySpawnReason.BREEDING) instanceof Mossback baby)) return;
        baby.setAge(-CHILDHOOD);
        baby.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        level.addFreshEntity(baby);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (!this.isThrown()) return;
        this.navigation.stop();
        // os primeiros ticks ainda são na altura da mão, com o chão talvez colado
        if (++this.aloft < 2 || !this.onGround() && !this.isInWater()) return;
        this.mark(THROWN, false);
        this.playVoice("landed", 0.7F);
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.15, this.getZ(), 8, 0.18, 0.08, 0.18, 0.02);
        this.fume(level);
        if (this.isBaby()) this.hurtServer(level, this.damageSources().generic(), Float.MAX_VALUE);
    }

    /** A nuvem envenena, enjoa e cega todos por perto, menos ele e os outros da espécie. */
    private void fume(ServerLevel level) {
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, this.getX(), this.getY() + 0.5, this.getZ(), 30, 1.4, 0.5, 1.4, 0.0);
        level.sendParticles(ParticleTypes.SNEEZE, this.getX(), this.getY() + 0.4, this.getZ(), 36, 1.2, 0.4, 1.2, 0.04);
        this.playVoice("toxin", 0.9F);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(CLOUD, 1.4, CLOUD), other -> !(other instanceof Mossback) && other.isAlive())) {
            other.addEffect(new MobEffectInstance(MobEffects.POISON, 200), this);
            other.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200), this);
            other.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200), this);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() != null) this.fume(level);
        return hurt;
    }

    private void playVoice(String event, float volume) {
        SoundEvent sound = MysticalCreatures.sound("saint.mossback_" + event);
        if (sound != null) this.playSound(sound, volume, 0.95F + this.random.nextFloat() * 0.12F);
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return MysticalCreatures.sound("saint.mossback_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return MysticalCreatures.sound("saint.mossback_die");
    }

    @Override
    protected void tickBody() {
        if (!this.level().isClientSide()) return;
        boolean thrown = this.isThrown(), was = this.roles.now().equals("thrown");
        if (was && !thrown) this.landed = 12;
        else if (this.landed > 0) this.landed--;
        this.roles.play(thrown ? "thrown" : this.landed > 0 ? "landed" : this.walkAnimation.speed() > 0.06F ? "walk" : "idle", 3);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        this.roles.look(look.saint, partialTick);
    }
}
