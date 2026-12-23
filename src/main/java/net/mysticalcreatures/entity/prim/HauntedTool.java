package net.mysticalcreatures.entity.prim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** A ferramenta assombrada: flutua sem mão nenhuma, e a vida, a força e a pressa saem da própria ferramenta. Só revida. */
public class HauntedTool extends PrimCreature {
    private boolean held;

    public HauntedTool(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.pickTool(level.getLevel());
        return data;
    }

    private void pickTool(ServerLevel level) {
        ItemStack tool = this.lucky(level, "spawn/haunted_tool");
        this.possess(tool.isEmpty() ? new ItemStack(Items.IRON_SWORD) : tool);
    }

    /** Assombra esta ferramenta: a durabilidade vira vida, o golpe vira força e a lentidão tira a pressa. */
    public void possess(ItemStack tool) {
        this.held = true;
        this.setItemSlot(EquipmentSlot.MAINHAND, tool);
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        this.base(Attributes.MAX_HEALTH, Math.clamp(tool.getMaxDamage() / 10.0, 1.0, 100.0));
        this.base(Attributes.ATTACK_DAMAGE, Math.clamp(modifier(tool, Attributes.ATTACK_DAMAGE) / 2.0, 1.0, 8.0));
        this.base(Attributes.MOVEMENT_SPEED, Math.clamp(0.5 - Math.abs(modifier(tool, Attributes.ATTACK_SPEED)) * 0.1, 0.1, 0.3));
        this.setHealth(this.getMaxHealth());
    }

    private static double modifier(ItemStack tool, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        double[] sum = {0.0};
        tool.forEachModifier(EquipmentSlot.MAINHAND, (held, modifier) -> {
            if (held.equals(attribute)) sum[0] += modifier.amount();
        });
        return sum[0];
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            // a que veio ao mundo de mãos vazias acha uma ferramenta; a que perde a sua, some
            if (!this.getMainHandItem().isEmpty()) this.held = true;
            else if (this.held) this.discard();
            else this.pickTool(level);
        } else {
            this.level().addParticle(ParticleTypes.SMOKE, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0.0, 0.0, 0.0);
        }
    }

    /** Cai gasta: quanto mais pilhagem, mais inteira. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        ItemStack tool = this.getMainHandItem().copy();
        if (tool.isEmpty()) return;
        if (tool.isDamageableItem()) {
            int looting = 0;
            if (source.getEntity() instanceof net.minecraft.world.entity.LivingEntity killer) {
                looting = Math.min(3, net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentLevel(
                        level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.LOOTING), killer));
            }
            int max = tool.getMaxDamage(), low = max / 10 * (looting + 1), high = Math.max(low + 1, max / 2 * (looting + 2));
            tool.setDamageValue(Math.clamp(max - (low + this.random.nextInt(high - low)), 0, max - 1));
        }
        tool.remove(DataComponents.REPAIR_COST);
        this.spawnAtLocation(level, tool);
    }

    /** Sobe a parede que estiver na frente. */
    @Override
    public boolean onClimbable() {
        return this.horizontalCollision;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ITEM_BREAK.value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ITEM_BREAK.value();
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.item("float", this.getMainHandItem());
        look.translucent = true;
    }
}
