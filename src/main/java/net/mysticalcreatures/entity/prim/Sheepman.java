package net.mysticalcreatures.entity.prim;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** O homem-ovelha do Nether: catador (vermelho), alquimista (laranja) ou ladrão (preto), negocia em ouro e pode ser tosquiado. Um raio o faz ovelha. */
public class Sheepman extends PrimTrader {
    private static final Item COIN = Items.GOLD_INGOT;
    private static final DyeColor[] FLEECE = {DyeColor.RED, DyeColor.ORANGE, DyeColor.BLACK};
    private static final List<List<List<Trade>>> TRADES = List.of(
            List.of(List.of(sells(COIN, Items.NETHER_BRICK, 4, 6)),
                    List.of(sells(COIN, Items.FLINT, 2, 4), sells(COIN, Items.STICK, 8, 10)),
                    List.of(costs(COIN, 1, 2, Items.FLINT_AND_STEEL), sells(COIN, Items.QUARTZ, 3, 5)),
                    List.of(costs(COIN, 12, 15, Items.OBSIDIAN))),
            List.of(List.of(costs(COIN, 2, 4, Items.NETHER_WART), costs(COIN, 1, 2, Items.GLASS_BOTTLE)),
                    List.of(potion(4, 6, Potions.AWKWARD)),
                    List.of(potion(12, 15, Potions.REGENERATION), potion(10, 13, Potions.FIRE_RESISTANCE), potion(15, 18, Potions.HEALING)),
                    List.of(potion(32, 40, Potions.LONG_FIRE_RESISTANCE))),
            List.of(List.of(sells(COIN, Items.GLOWSTONE_DUST, 8, 10)),
                    List.of(costs(COIN, 2, 3, Items.BLAZE_POWDER)),
                    List.of(costs(COIN, 5, 8, Items.MAGMA_CREAM), costs(COIN, 5, 8, Items.BLAZE_ROD)),
                    List.of(costs(COIN, 35, 40, Items.GHAST_TEAR))));
    private static final EntityDataAccessor<Integer> CAREER = SynchedEntityData.defineId(Sheepman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHEARED = SynchedEntityData.defineId(Sheepman.class, EntityDataSerializers.BOOLEAN);

    public Sheepman(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    private static Trade potion(int min, int max, Holder<Potion> potion) {
        return random -> costs(COIN, min, max, PotionContents.createItemStack(Items.POTION, potion)).roll(random);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAREER, 0);
        builder.define(SHEARED, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, ZombifiedPiglin.class, 12.0F, 0.8, 0.8));
        this.goalSelector.addGoal(8, new TemptGoal(this, 1.1, stack -> stack.is(Items.GOLD_INGOT), false));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        this.setCareer(this.random.nextInt(TRADES.size()));
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    public int career() {
        return this.entityData.get(CAREER);
    }

    public void setCareer(int career) {
        this.entityData.set(CAREER, Math.floorMod(career, TRADES.size()));
    }

    public DyeColor fleece() {
        return FLEECE[this.career()];
    }

    public boolean isSheared() {
        return this.entityData.get(SHEARED);
    }

    @Override
    protected List<Trade> tradesFor(int level) {
        List<List<Trade>> career = TRADES.get(this.career());
        return level > career.size() ? List.of() : career.get(level - 1);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.GOLD_BLOCK) && !this.isPersistenceRequired()) {
            if (this.level() instanceof ServerLevel) {
                stack.consume(1, player);
                this.setPersistenceRequired();
                this.puff(ParticleTypes.HAPPY_VILLAGER, 8);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.SHEARS) && !this.isSheared()) {
            if (this.level() instanceof ServerLevel level) {
                this.entityData.set(SHEARED, true);
                for (int i = 1 + this.random.nextInt(3); i > 0; i--) this.spawnAtLocation(level, new ItemStack(Blocks.WOOL.pick(this.fleece())), 1.0F);
                stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
                this.playSound(SoundEvents.SHEEP_SHEAR, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.isPersistenceRequired();
    }

    /** Solta o que solta uma ovelha: carne, e a lã se ainda a tem. */
    @Override
    protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        Sheep sheep = this.asSheep(level);
        if (sheep == null) return;
        Optional<net.minecraft.resources.ResourceKey<LootTable>> table = sheep.getLootTable();
        table.ifPresent(key -> {
            sheep.setSheared(this.isSheared());
            net.minecraft.world.level.storage.loot.LootParams.Builder params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, sheep)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, this.position())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE, source)
                    .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ATTACKING_ENTITY, source.getEntity())
                    .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity());
            level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY), stack -> this.spawnAtLocation(level, stack));
        });
    }

    private @Nullable Sheep asSheep(ServerLevel level) {
        Sheep sheep = EntityTypes.SHEEP.create(level, EntitySpawnReason.CONVERSION);
        if (sheep == null) return null;
        sheep.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), this.getXRot());
        sheep.setColor(this.fleece());
        return sheep;
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
        Sheep sheep = this.asSheep(level);
        if (sheep == null || this.isRemoved()) return;
        if (this.hasCustomName()) {
            sheep.setCustomName(this.getCustomName());
            sheep.setCustomNameVisible(this.isCustomNameVisible());
        }
        level.addFreshEntity(sheep);
        this.discard();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SHEEP_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SHEEP_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SHEEP_DEATH;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.SHEEP_AMBIENT;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SHEEP_STEP, 0.15F, 1.0F);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Career", this.career());
        output.putBoolean("Sheared", this.isSheared());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setCareer(input.getIntOr("Career", 0));
        this.entityData.set(SHEARED, input.getBooleanOr("Sheared", false));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.sheared = this.isSheared();
        look.dye = this.fleece();
    }
}
