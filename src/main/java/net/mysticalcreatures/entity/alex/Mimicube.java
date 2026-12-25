package net.mysticalcreatures.entity.alex;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O mimicubo: uma gelatina do End que copia o elmo, a arma e o que estiver na outra mão de quem a fere, e luta com isso: atira com o arco,
 * se cobre com o escudo, come a comida. As cópias somem com ela.
 */
public final class Mimicube extends AlexCreature {
    private static final EquipmentSlot[] COPIED = {EquipmentSlot.HEAD, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    /** O golpe acerta neste tick dele, até esta distância; a refeição leva tantos ticks e cura tanto. */
    private static final int SWING = 5, LANDS = 2, MEAL = 100;
    private static final double REACH = 2.3, SHOT = 15.0;
    private static final float HEALS = 5.0F;
    private final ItemStack[] shown = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    private final float[] swap = new float[3], swapBefore = new float[3];
    private float squish, squishBefore, squishTo;
    private boolean grounded = true;
    private int hop = 10, swing, rest, meal;
    private float heading;

    public Mimicube(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        for (EquipmentSlot slot : COPIED) this.setDropChance(slot, 0.0F);
        this.heading = this.random.nextFloat() * 360.0F;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
    }

    // ---------------------------------------------------------------- as cópias

    /** Copia o que quem a feriu tem na cabeça e nas mãos, novo em folha. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() instanceof LivingEntity attacker && attacker != this && this.isAlive()) for (EquipmentSlot slot : COPIED) {
            ItemStack worn = attacker.getItemBySlot(slot);
            if (worn.isEmpty() || ItemStack.isSameItem(worn, this.getItemBySlot(slot))) continue;
            ItemStack copy = worn.copyWithCount(1);
            if (copy.isDamageableItem()) copy.setDamageValue(0);
            this.setItemSlot(slot, copy);
            this.setDropChance(slot, 0.0F);
        }
        return super.hurtServer(level, source, damage);
    }

    private boolean shoots() {
        ItemStack held = this.getMainHandItem();
        return held.getItem() instanceof ProjectileWeaponItem || held.getItem() instanceof TridentItem;
    }

    private @Nullable InteractionHand shield() {
        for (InteractionHand hand : InteractionHand.values()) if (this.getItemInHand(hand).has(DataComponents.BLOCKS_ATTACKS)) return hand;
        return null;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.rest > 0) this.rest--;
        this.eat(level);
        this.cover(target);
        if (this.swing > 0) {
            if (--this.swing == LANDS && target != null && this.distanceTo(target) < REACH) this.doHurtTarget(level, target);
        } else if (target != null && this.rest == 0) {
            if (this.shoots()) {
                if (this.distanceTo(target) < SHOT && this.getSensing().hasLineOfSight(target)) this.shoot(level, target);
            } else if (this.distanceTo(target) < REACH) {
                this.swing = SWING;
                this.rest = 15;
            }
        }
        this.mark(ACTIVE, this.swing > 0);
        if (target != null) {
            this.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.steer(target.getX() - this.getX(), target.getZ() - this.getZ(), 20.0F);
            this.heading = this.getYRot();
        }
        if (this.onGround() && --this.hop <= 0) this.leap(target);
    }

    /** Anda aos pulos, como as gelatinas do jogo; de arco na mão, para longe da briga. */
    private void leap(@Nullable LivingEntity target) {
        this.hop = this.random.nextInt(20) + 10;
        if (target != null) this.hop /= 3;
        double far = target == null ? 0.0 : this.distanceTo(target);
        if (target != null && this.shoots() && far < SHOT - 3.0 && this.getSensing().hasLineOfSight(target)) {
            if (far > 6.0) return;
            this.heading = this.getYRot() + 180.0F;
        } else if (target == null && this.random.nextInt(3) == 0) {
            this.heading += this.random.nextInt(180) - 90;
        }
        Vec3 way = Vec3.directionFromRotation(0.0F, this.heading);
        double out = Math.clamp(target == null ? 1.0 : far / 2.6, 0.2, 1.0) * this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) * 0.8;
        this.setDeltaMovement(way.x * out, 0.42, way.z * out);
        this.needsSync = true;
        if (target == null) this.steer(way.x, way.z, 90.0F);
        this.voice("mimicube_jump", 0.6F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    private void shoot(ServerLevel level, LivingEntity target) {
        ItemStack held = this.getMainHandItem();
        AbstractArrow shot;
        ItemStack ammo = held;
        if (held.getItem() instanceof TridentItem) {
            ammo = held.copy();
            shot = new ThrownTrident(level, this, ammo);
            shot.pickup = AbstractArrow.Pickup.DISALLOWED;
        } else {
            ammo = this.getProjectile(held);
            shot = ProjectileUtil.getMobArrow(this, ammo, 1.0F, held);
        }
        double x = target.getX() - this.getX(), y = target.getY(1.0 / 3.0) - shot.getY(), z = target.getZ() - this.getZ();
        Projectile.spawnProjectileUsingShoot(shot, level, ammo, x, y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6F, 14 - level.getDifficulty().getId() * 4);
        this.playSound(held.getItem() instanceof TridentItem ? SoundEvents.DROWNED_SHOOT : SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (this.random.nextFloat() * 0.4F + 0.8F));
        this.rest = level.getDifficulty() == net.minecraft.world.Difficulty.HARD ? 15 : 30;
    }

    /** Com o escudo copiado, cobre-se quando não está golpeando; de tempos em tempos abaixa a guarda. */
    private void cover(@Nullable LivingEntity target) {
        InteractionHand hand = this.shield();
        boolean guards = hand != null && target != null && this.swing == 0 && this.tickCount % 80 < 50;
        if (guards && !this.isUsingItem()) this.startUsingItem(hand);
        else if (!guards && this.isUsingItem()) this.stopUsingItem();
    }

    /** A comida copiada: come quando está ferida, a da outra mão primeiro. */
    private void eat(ServerLevel level) {
        InteractionHand hand = this.getOffhandItem().has(DataComponents.FOOD) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack food = this.getItemInHand(hand);
        if (!food.has(DataComponents.FOOD) || this.getHealth() >= this.getMaxHealth()) {
            this.meal = 0;
            return;
        }
        if (++this.meal % 6 == 0) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food.getItem()), this.getX(), this.getY(0.7), this.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
            this.playSound(SoundEvents.GENERIC_EAT.value(), 0.6F, 1.0F);
        }
        if (this.meal < MEAL) return;
        this.meal = 0;
        this.playSound(SoundEvents.PLAYER_BURP, 0.6F, 1.0F);
        food.shrink(1);
        this.heal(HEALS);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.squishBefore = this.squish;
        this.squish += (this.squishTo - this.squish) * 0.5F;
        if (this.onGround() && !this.grounded) {
            this.squishTo = -0.35F;
            if (this.level() instanceof ServerLevel level) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, AlexItems.MIMICREAM), this.getX(), this.getY(), this.getZ(), 8, 0.35, 0.05, 0.35, 0.02);
                this.voice("mimicube_jump", 0.6F, 1.2F);
            }
        } else if (!this.onGround() && this.grounded) {
            this.squishTo = 1.0F;
        }
        this.grounded = this.onGround();
        this.squishTo *= 0.6F;
        for (int i = 0; i < COPIED.length; i++) {
            ItemStack now = this.getItemBySlot(COPIED[i]);
            if (!ItemStack.isSameItem(now, this.shown[i]) && !now.isEmpty() && this.tickCount > 5) this.swap[i] = this.swapBefore[i] = 5.0F;
            this.shown[i] = now.copy();
            this.swapBefore[i] = this.swap[i];
            if (this.swap[i] > 0.0F) this.swap[i] = Math.max(0.0F, this.swap[i] - 0.5F);
        }
        this.leans.toward(Lean.SNAP, this.marked(ACTIVE), 1.0F, 3.0F);
    }

    /** O quanto ainda falta para esta cópia parar de girar: 0 = o elmo, 1 = a mão direita, 2 = a esquerda. */
    public float swapping(int slot) {
        return this.swap[slot];
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.squish = Mth.lerp(partialTick, this.squishBefore, this.squish);
        for (int i = 0; i < 3; i++) look.alex.swap[i] = Mth.lerp(partialTick, this.swapBefore[i], this.swap[i]) * 0.2F;
        look.alex.swing = look.lean(Lean.SNAP) / 3.0F;
        look.guard = this.isUsingItem();
        look.alex.hat = this.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
    }

    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getAmbientSound() {
        return null;
    }
}
