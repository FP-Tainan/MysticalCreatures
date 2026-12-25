package net.mysticalcreatures.entity.small;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * O iéti das geleiras: manso até alguém chegar perto do filhote. Uma fatia de melancia o acalma e o faz confiar em quem a deu; o filhote
 * que confia em alguém cresce domado.
 */
public final class GlacierYeti extends SmallCreature {
    private static final int CALM = NEXT;
    private static final double FAMILY = 8.0;
    private static final int SMASH = 14, REST = 25, SWALLOW = 20;
    private int rest;
    private @Nullable UUID trusted;

    public GlacierYeti(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT).setBaseValue(1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PetGoals.Sit(this));
        this.goalSelector.addGoal(2, new PanicGoal(this, 1.4) {
            @Override
            public boolean canUse() {
                return GlacierYeti.this.isBaby() && super.canUse();
            }
        });
        this.goalSelector.addGoal(3, new Mate(this, 1.0));
        this.goalSelector.addGoal(4, new PetGoals.Follow(this, 1.2, 10.0F, 4.0F));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                (other, level) -> !this.isBaby() && !this.isCalm() && !this.isTame() && huntable(other) && this.distanceTo(other) < FAMILY && this.hasYoung()));
    }

    private boolean hasYoung() {
        return !this.level().getEntitiesOfClass(GlacierYeti.class, this.getBoundingBox().inflate(FAMILY, 4.0, FAMILY), other -> other.isAlive() && other.isBaby()).isEmpty();
    }

    public boolean isCalm() {
        return this.marked(CALM);
    }

    /** Em quem ele confia, com melancia na mão. */
    public @Nullable UUID trusted() {
        return this.trusted;
    }

    private void anger() {
        this.mark(CALM, false);
        this.trusted = null;
    }

    @Override
    protected float youngHealth() {
        return 20.0F;
    }

    /** Todo bando que nasce sozinho traz pelo menos um filhote de cada três. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        if (reason != EntitySpawnReason.SPAWN_ITEM_USE && reason != EntitySpawnReason.BREEDING && this.random.nextInt(3) == 0) this.setAge(-CHILDHOOD);
        return data;
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean melon = stack.is(Items.MELON_SLICE) && !this.isCalm() && !this.isTame(), berries = stack.is(Items.SWEET_BERRIES) && (this.isBaby() || this.canCourt());
        if (this.idle() && (melon || berries)) {
            if (!this.level().isClientSide()) {
                if (melon) this.trusted = player.getUUID();
                this.setItemSlot(EquipmentSlot.MAINHAND, stack.copyWithCount(1));
                stack.consume(1, player);
                this.navigation.stop();
                this.animate(this.isBaby() ? MowzAnim.GLACIERBABY_EAT : MowzAnim.GLACIER_EAT);
                this.say(this.isBaby() ? "glacier_yeti_baby_eat" : "glacier_yeti_eat", 1.1F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isTame() && stack.is(Items.MELON_SLICE) && this.getHealth() < this.getMaxHealth()) {
            if (!this.level().isClientSide()) this.munch(player, stack, 10.0F);
            return InteractionResult.SUCCESS;
        }
        if (this.isOwnedBy(player) && !this.isBaby() && hand == InteractionHand.MAIN_HAND) {
            if (!this.level().isClientSide()) this.nextOrder(player);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    private void swallow(ServerLevel level) {
        ItemStack food = this.getMainHandItem();
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (food.isEmpty()) return;
        if (food.is(Items.MELON_SLICE)) {
            this.setTarget(null);
            this.mark(CALM, true);
            this.setPersistenceRequired();
            this.hearts(level, 5);
        } else if (this.isBaby()) {
            this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
            this.cloud(level, ParticleTypes.HAPPY_VILLAGER, 5);
        } else if (this.canCourt()) {
            this.fallInLove(level);
        }
        this.heal(4.0F);
    }

    /** O filhote que cresceu confiando em alguém passa a ser dessa pessoa. */
    @Override
    protected void grownUp(ServerLevel level) {
        if (!this.isCalm() || this.isTame() || this.trusted == null || !(level.getPlayerByUUID(this.trusted) instanceof Player friend)) return;
        this.tame(friend);
        this.command(ESCORT);
        this.mark(CALM, false);
        this.hearts(level, 7);
    }

    /** A comida na mão não cai com ele. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {}

    // ---------------------------------------------------------------- a briga

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() != null) {
            if (this.isBaby()) for (GlacierYeti other : level.getEntitiesOfClass(GlacierYeti.class, this.getBoundingBox().inflate(FAMILY, 4.0, FAMILY), other -> !other.isBaby() && !other.isTame())) other.anger();
            if (!this.isTame()) this.anger();
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim != MowzAnim.NONE;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        LivingEntity target = this.getTarget();
        if (target != null && (!huntable(target) || this.isBaby() || this.isCalm() && !this.isTame() || this.isStaying())) this.setTarget(target = null);
        if (target == null || !this.idle()) return;
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.touches(target, 1.2)) {
            this.navigation.stop();
            this.face(target, 30.0F);
            if (this.rest > 0) return;
            this.rest = REST + 24;
            this.animate(MowzAnim.GLACIER_ATTACK);
        } else if (this.tickCount % 10 == 0) {
            this.navigation.moveTo(target, 1.3);
        }
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if ((anim == MowzAnim.GLACIER_EAT || anim == MowzAnim.GLACIERBABY_EAT) && tick == SWALLOW) this.swallow(level);
        else if (anim == MowzAnim.GLACIER_ATTACK && tick == SMASH) this.smash(level);
    }

    /** Os dois punhos no chão: pega todos em volta, menos o dono e os da mesma casa. */
    private void smash(ServerLevel level) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(1.5, 1.0, 1.5), other -> other != this && other.isAlive() && !this.isAlliedTo(other))) {
            if (this.isOwnedBy(victim) || victim instanceof GlacierYeti other && other.isTame() == this.isTame()) continue;
            this.wound(level, victim, (float) this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
        }
        BlockPos floor = this.getBlockPosBelowThatAffectsMyMovement();
        BlockState state = level.getBlockState(floor);
        if (!state.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), this.getX(), this.getY() + 0.1, this.getZ(), 40, 1.2, 0.1, 1.2, 0.1);
        this.say("glacier_yeti_hit", 0.6F, 1.0F);
    }

    // ---------------------------------------------------------------- voz e gravação

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isBaby() ? null : super.getAmbientSound();
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * (this.isBaby() ? 1.5F : 1.0F);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.say("glacier_yeti_step", 0.3F, this.getVoicePitch());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Calm", this.isCalm());
        output.storeNullable("Trusted", UUIDUtil.CODEC, this.trusted);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(CALM, input.getBooleanOr("Calm", false));
        this.trusted = input.read("Trusted", UUIDUtil.CODEC).orElse(null);
    }
}
