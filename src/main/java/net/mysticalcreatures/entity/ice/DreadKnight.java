package net.mysticalcreatures.entity.ice;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.DreadItems;
import org.jspecify.annotations.Nullable;

/** O cavaleiro: couraça inteira, a espada dele e, metade das vezes, um escudo que ele ergue entre um golpe e outro. */
public class DreadKnight extends Dread {
    public static final int LOOKS = 6;
    private static final int GUARD = 25, OPEN = 50;
    private int guard;

    public DreadKnight(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        this.roam(5, 1.0);
    }

    /** Ele chega a cavalo ou a pé, mas nunca de baixo da terra. */
    @Override
    protected boolean rises() {
        return false;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(LOOKS));
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(DreadItems.KNIGHT_SWORD));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.05F);
        if (this.random.nextBoolean()) {
            ItemStack shield = new ItemStack(Items.SHIELD);
            shield.set(DataComponents.BASE_COLOR, DyeColor.LIGHT_BLUE);
            this.setItemSlot(EquipmentSlot.OFFHAND, shield);
            this.setDropChance(EquipmentSlot.OFFHAND, 0.05F);
        }
        if (reason != EntitySpawnReason.STRUCTURE && this.random.nextInt(3) == 0) this.saddleUp(level);
        return data;
    }

    /** Senta na sela, com as pernas dos dois lados do cavalo. */
    @Override
    public Vec3 getVehicleAttachmentPoint(Entity vehicle) {
        return new Vec3(0.0, 0.65 * this.getScale(), 0.0);
    }

    /** Põe-no em cima de um cavalo novo. */
    public final @Nullable DreadHorse saddleUp(ServerLevelAccessor level) {
        DreadHorse horse = IceEntities.DREAD_HORSE.create(level.getLevel(), EntitySpawnReason.JOCKEY);
        if (horse == null) return null;
        horse.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        horse.setPersistenceRequired();
        level.addFreshEntity(horse);
        this.startRiding(horse, true, false);
        return horse;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (!this.getOffhandItem().is(Items.SHIELD)) return;
        if (this.guard > 0) this.guard--;
        boolean close = target != null && this.distanceToSqr(target) < 36.0;
        // dá um golpe, ergue o escudo, abaixa e dá outro
        if (this.isUsingItem() && (!close || this.guard <= OPEN)) this.stopUsingItem();
        else if (!this.isUsingItem() && close && this.guard == 0 && this.attackProgress(1.0F) < 0.0F) {
            this.startUsingItem(InteractionHand.OFF_HAND);
            this.guard = OPEN + GUARD;
        }
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.guard = this.isGuarding();
    }

    public final boolean isGuarding() {
        return this.isUsingItem();
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
        return !this.isGuarding() && super.doHurtTarget(level, target);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.STRAY_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.STRAY_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.STRAY_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.8F;
    }
}
