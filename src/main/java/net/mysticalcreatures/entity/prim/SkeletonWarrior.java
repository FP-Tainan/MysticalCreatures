package net.mysticalcreatures.entity.prim;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O esqueleto guerreiro: arco de longe, com flechas que enfraquecem, e espada de ferro de perto; a outra arma vai nas costas. */
public class SkeletonWarrior extends PrimCreature {
    public SkeletonWarrior(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new RestrictSunGoal(this));
        this.goalSelector.addGoal(3, new FleeSunGoal(this, 1.0));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Wolf.class, 6.0F, 1.0, 1.2));
        this.goalSelector.addGoal(4, new RangedBowAttackGoal<>(this, 1.35, 20, 15.0F));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.35, false) {
            @Override
            public boolean canUse() {
                return SkeletonWarrior.this.hasSword() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return SkeletonWarrior.this.hasSword() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    public boolean hasSword() {
        return this.getMainHandItem().is(Items.IRON_SWORD);
    }

    private void arm(ItemStack weapon) {
        this.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        this.setDropChance(EquipmentSlot.MAINHAND, 0.085F);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        this.setLeftHanded(this.random.nextFloat() < 0.05F);
        if (this.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        if (this.getMainHandItem().isEmpty()) this.arm(new ItemStack(Items.BOW));
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    /** A menos de cinco blocos saca a espada; a mais de seis, o arco. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || !this.getSensing().hasLineOfSight(target)) return;
        float distance = this.distanceTo(target);
        if (distance < 5.0F && !this.hasSword()) {
            this.stopUsingItem();
            this.arm(new ItemStack(Items.IRON_SWORD));
        } else if (distance > 6.0F && this.hasSword()) {
            this.arm(new ItemStack(Items.BOW));
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        ItemStack bow = this.getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, Items.BOW)), ammo = this.getProjectile(bow);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, ammo, power, bow);
        if (arrow instanceof Arrow tipped) tipped.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600));
        double x = target.getX() - this.getX(), y = target.getY(1.0 / 3.0) - arrow.getY(), z = target.getZ() - this.getZ();
        if (this.level() instanceof ServerLevel level) {
            Projectile.spawnProjectileUsingShoot(arrow, level, ammo, x, y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6F, 14 - level.getDifficulty().getId() * 4);
        }
        this.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (this.random.nextFloat() * 0.4F + 0.8F));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SKELETON_STEP, 0.15F, 1.0F);
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.item(this.isLeftHanded() ? "leftHand" : "rightHand", this.getMainHandItem());
        look.item("back", new ItemStack(this.hasSword() ? Items.BOW : Items.IRON_SWORD));
        look.danger = this.isAggressive() && !this.hasSword();
        look.standing = this.isAggressive() && this.hasSword();
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!this.getItemBySlot(slot).isEmpty()) look.worn.put(slot, this.getItemBySlot(slot));
        }
    }
}
