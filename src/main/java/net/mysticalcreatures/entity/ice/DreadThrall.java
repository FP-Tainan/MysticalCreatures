package net.mysticalcreatures.entity.ice;

import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.DreadItems;
import org.jspecify.annotations.Nullable;

/** O servo: ossos em armadura de malha enferrujada, com uma de oito caras. */
public class DreadThrall extends Dread {
    public static final int LOOKS = 8;
    private static final EquipmentSlot[] MAIL = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final List<Item> CHAIN = List.of(Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS);

    public DreadThrall(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        this.roam(5, 1.0);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(LOOKS));
        if (this.random.nextFloat() < 0.75F) this.arm(EquipmentSlot.MAINHAND, new ItemStack(this.random.nextBoolean() ? DreadItems.SWORD : this.random.nextBoolean() ? Items.IRON_SWORD : Items.IRON_AXE));
        for (int i = 0; i < MAIL.length; i++) if (this.random.nextFloat() < 0.75F) this.arm(MAIL[i], new ItemStack(CHAIN.get(i)));
        return data;
    }

    private void arm(EquipmentSlot slot, ItemStack stack) {
        this.setItemSlot(slot, stack);
        this.setDropChance(slot, 0.05F);
    }

    /** As peças que ele veste, uma por bit: elmo, peito, pernas e botas. */
    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        for (int i = 0; i < MAIL.length; i++) if (!this.getItemBySlot(MAIL[i]).isEmpty()) look.armor |= 1 << i;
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
}
