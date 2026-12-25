package net.mysticalcreatures.entity.small;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.mysticalcreatures.block.SmallBlocks;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.alex.AlexCreature;
import net.mysticalcreatures.entity.alex.Liquid;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.SmallItems;
import org.jspecify.annotations.Nullable;

/**
 * O cindershell: o casco de brasa do Nether, que anda por cima da lava e nada o empurra. O adulto carrega um forno nas costas e vai
 * fundindo enquanto anda, mais devagar fora do Nether; o filhote cabe num balde de lava.
 */
public final class Cindershell extends SmallCreature implements Bucketable {
    private static final int FURNACE = NEXT, FROM_BUCKET = NEXT << 1, LIT = NEXT << 2;
    private static final int INPUT = 0, FUEL = 1, OUTPUT = 2, MEAL = 40;
    /** Fora do Nether cada fornada leva dois terços a mais. */
    private static final float COLD = 5.0F / 3.0F;
    private final SimpleContainer oven = new SimpleContainer(3) {
        @Override
        public boolean stillValid(Player player) {
            return Cindershell.this.isAlive() && Cindershell.this.hasFurnace() && player.distanceToSqr(Cindershell.this) < 64.0;
        }
    };
    private final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> recipes = RecipeManager.createCheck(RecipeType.SMELTING);
    /** O fogo que resta, o que a lenha deu, quanto já assou e quanto precisa: a ordem que a tela do forno espera. */
    private final int[] heat = new int[4];
    private final ContainerData gauge = new ContainerData() {
        @Override
        public int get(int index) {
            return Cindershell.this.heat[index];
        }

        @Override
        public void set(int index, int value) {
            Cindershell.this.heat[index] = value;
        }

        @Override
        public int getCount() {
            return 4;
        }
    };
    private float lessons;

    public Cindershell(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.LAVA, 0.0F);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.setPathfindingMalus(PathType.FIRE, 0.0F);
        this.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0.0F);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Mate(this, 1.2));
        this.goalSelector.addGoal(2, new TemptGoal(this, 1.3, Cindershell::isFood, false));
        this.goalSelector.addGoal(4, new RandomStrollGoal(this, 1.0, 60));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    private static boolean isFood(ItemStack stack) {
        return stack.is(Items.CRIMSON_FUNGUS) || stack.is(Items.WARPED_FUNGUS);
    }

    @Override
    protected float youngHealth() {
        return 10.0F;
    }

    // ---------------------------------------------------------------- por cima da lava

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            public boolean isStableDestination(BlockPos pos) {
                return this.level.getFluidState(pos).is(FluidTags.LAVA) || super.isStableDestination(pos);
            }
        };
    }

    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return fluid.is(FluidTags.LAVA);
    }

    @Override
    public VoxelShape getLiquidCollisionShape() {
        return Block.column(16.0, 0.0, 8.0);
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
        if (this.isInLava()) this.resetFallDistance();
        else super.checkFallDamage(onGround, state, pos);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- na mão

    public boolean hasFurnace() {
        return this.marked(FURNACE);
    }

    public void setFurnace(boolean furnace) {
        this.mark(FURNACE, furnace);
    }

    /** O que está no forno: o que assa, a lenha e o que já assou. */
    public SimpleContainer oven() {
        return this.oven;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isBaby() && stack.is(Items.LAVA_BUCKET) && this.isAlive()) return this.scoop(player, hand, stack);
        if (isFood(stack)) {
            if (!this.idle() || !this.isBaby() && !this.canCourt() && this.getHealth() >= this.getMaxHealth()) return super.mobInteract(player, hand);
            if (!this.level().isClientSide()) {
                this.setItemSlot(EquipmentSlot.MAINHAND, stack.copyWithCount(1));
                stack.consume(1, player);
                this.navigation.stop();
                this.animate(MowzAnim.CINDERSHELL_EAT);
                this.say(this.isBaby() ? "cindershell_baby_eat" : "cindershell_eat", 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isBaby()) return super.mobInteract(player, hand);
        if (!this.hasFurnace()) {
            if (!stack.is(SmallBlocks.CINDER_FURNACE.asItem())) return super.mobInteract(player, hand);
            if (!this.level().isClientSide()) {
                this.setFurnace(true);
                this.setPersistenceRequired();
                stack.consume(1, player);
                this.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0F, 0.8F);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.level() instanceof ServerLevel level) {
            if (player.isSecondaryUseActive()) this.unload(level);
            else {
                this.teach(level);
                player.openMenu(new SimpleMenuProvider((id, inventory, reader) -> new FurnaceMenu(id, inventory, this.oven, this.gauge), this.getDisplayName()));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** O forno sai das costas com tudo o que tem dentro. */
    private void unload(ServerLevel level) {
        this.spawnAtLocation(level, new ItemStack(SmallBlocks.CINDER_FURNACE));
        for (ItemStack stack : this.oven.removeAllItems()) this.spawnAtLocation(level, stack);
        this.teach(level);
        java.util.Arrays.fill(this.heat, 0);
        this.setFurnace(false);
        this.mark(LIT, false);
        this.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0F, 0.6F);
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        if (this.hasFurnace()) this.unload(level);
    }

    /** A experiência do que assou sai quando alguém mexe no forno. */
    private void teach(ServerLevel level) {
        int points = (int) this.lessons;
        if (points > 0) ExperienceOrb.award(level, this.position(), points);
        this.lessons -= points;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim != MowzAnim.CINDERSHELL_EAT || tick < MEAL) return;
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.heal(5.0F);
        if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
        else if (this.canCourt()) this.fallInLove(level);
    }

    /** A comida na boca não é dela. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {}

    /** Uma ninhada: de quatro a sete. */
    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        for (int i = 4 + this.random.nextInt(4); i > 0; i--) super.bear(level, partner);
    }

    @Override
    protected void takeAfter(AlexCreature mother, AlexCreature father) {
        this.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.2, 0.15, (this.random.nextDouble() - 0.5) * 0.2);
    }

    // ---------------------------------------------------------------- o balde

    private InteractionResult scoop(Player player, InteractionHand hand, ItemStack bucket) {
        this.playSound(this.getPickupSound(), 1.0F, 1.0F);
        if (!this.level().isClientSide()) {
            ItemStack full = this.getBucketItemStack();
            this.saveToBucketTag(full);
            player.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(bucket, player, full, false));
            this.discard();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean fromBucket() {
        return this.marked(FROM_BUCKET);
    }

    @Override
    public void setFromBucket(boolean fromBucket) {
        this.mark(FROM_BUCKET, fromBucket);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void saveToBucketTag(ItemStack bucket) {
        Bucketable.saveDefaultDataToBucketTag(this, bucket);
        net.minecraft.world.item.component.CustomData.update(DataComponents.BUCKET_ENTITY_DATA, bucket, tag -> tag.putInt("Age", this.age()));
    }

    /** Do balde só sai filhote. */
    @Override
    @SuppressWarnings("deprecation")
    public void loadFromBucketTag(CompoundTag tag) {
        Bucketable.loadDefaultDataFromBucketTag(this, tag);
        this.setAge(Math.min(-1, tag.getIntOr("Age", -CHILDHOOD)));
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(SmallItems.CINDERSHELL_BUCKET);
    }

    @Override
    public SoundEvent getPickupSound() {
        return SoundEvents.BUCKET_FILL_LAVA;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !this.fromBucket() && !this.hasFurnace() && !this.hasCustomName() && super.removeWhenFarAway(distSqr);
    }

    // ---------------------------------------------------------------- o forno

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.hasFurnace()) this.smelt(level);
    }

    /** Uma fornada do forno do jogo, no passo dela. */
    private void smelt(ServerLevel level) {
        if (this.heat[0] > 0) this.heat[0]--;
        ItemStack raw = this.oven.getItem(INPUT);
        RecipeHolder<SmeltingRecipe> recipe = raw.isEmpty() ? null : this.recipes.getRecipeFor(new SingleRecipeInput(raw), level).orElse(null);
        ItemStack done = recipe == null ? ItemStack.EMPTY : recipe.value().assemble(new SingleRecipeInput(raw));
        boolean fits = !done.isEmpty() && this.fits(done);
        if (fits && this.heat[0] <= 0) this.kindle(level);
        if (!fits) this.heat[2] = 0;
        else if (this.heat[0] <= 0) this.heat[2] = Math.max(0, this.heat[2] - 2);
        else {
            this.heat[3] = Math.round(recipe.value().cookingTime() * (level.dimension() == Level.NETHER ? 1.0F : COLD));
            if (++this.heat[2] >= this.heat[3]) {
                this.heat[2] = 0;
                ItemStack before = this.oven.getItem(OUTPUT);
                if (before.isEmpty()) this.oven.setItem(OUTPUT, done.copy());
                else before.grow(done.getCount());
                raw.shrink(1);
                this.oven.setChanged();
                this.lessons += recipe.value().experience();
            }
        }
        this.mark(LIT, this.heat[0] > 0);
    }

    private boolean fits(ItemStack done) {
        ItemStack before = this.oven.getItem(OUTPUT);
        return before.isEmpty() || ItemStack.isSameItemSameComponents(before, done) && before.getCount() + done.getCount() <= Math.min(before.getMaxStackSize(), this.oven.getMaxStackSize());
    }

    /** Põe mais uma lenha no fogo. */
    private void kindle(ServerLevel level) {
        ItemStack fuel = this.oven.getItem(FUEL);
        if (fuel.isEmpty()) return;
        LootContext context = new LootContext.Builder(new LootParams.Builder(level).create(LootContextParamSets.EMPTY)).create(Optional.empty());
        int time = ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0);
        if (time <= 0) return;
        this.heat[0] = this.heat[1] = time;
        ItemStackTemplate left = fuel.getItem().getCraftingRemainder();
        fuel.shrink(1);
        if (left != null && fuel.isEmpty()) this.oven.setItem(FUEL, left.create());
        this.oven.setChanged();
    }

    // ---------------------------------------------------------------- desenho e gravação

    @Override
    protected @Nullable MowzAnim deathAnim() {
        return MowzAnim.CINDERSHELL_DIE;
    }

    @Override
    protected void tickBody() {
        super.tickBody();
        if (this.level().isClientSide() && this.marked(LIT) && this.random.nextInt(8) == 0) {
            this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, this.getX(), this.getY() + this.getBbHeight() + 0.25, this.getZ(), 0.0, 0.03, 0.0);
            this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, this.getRandomX(0.4), this.getY() + this.getBbHeight() * 0.9, this.getRandomZ(0.4), 0.0, 0.01, 0.0);
        }
        if (!this.isInLava()) return;
        // o mesmo jeito do lavagante: pisa na tona, e se afundou volta a ela
        if (CollisionContext.of(this).isAbove(this.getLiquidCollisionShape(), this.blockPosition(), true) && !Liquid.lava(this.level(), this.blockPosition().above())) this.setOnGround(true);
        else this.setDeltaMovement(this.getDeltaMovement().scale(0.5).add(0.0, 0.05, 0.0));
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.form = !this.isBaby() && this.hasFurnace() ? 2 : 0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("FromBucket", this.fromBucket());
        output.putBoolean("Furnace", this.hasFurnace());
        if (!this.hasFurnace()) return;
        ContainerHelper.saveAllItems(output.child("Oven"), this.oven.getItems());
        output.putIntArray("Heat", this.heat);
        output.putFloat("Lessons", this.lessons);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setFromBucket(input.getBooleanOr("FromBucket", false));
        this.setFurnace(input.getBooleanOr("Furnace", false));
        if (!this.hasFurnace()) return;
        ContainerHelper.loadAllItems(input.childOrEmpty("Oven"), this.oven.getItems());
        input.getIntArray("Heat").ifPresent(heat -> System.arraycopy(heat, 0, this.heat, 0, Math.min(4, heat.length)));
        this.lessons = input.getFloatOr("Lessons", 0.0F);
    }

    /** O filhote que veio de um ovo de criação não nasce no meio dos adultos de surpresa: só o que o jogo cria sozinho traz crias. */
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.DifficultyInstance difficulty, EntitySpawnReason reason,
            net.minecraft.world.entity.@Nullable SpawnGroupData spawnData) {
        net.minecraft.world.entity.SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        if (reason == EntitySpawnReason.NATURAL && this.random.nextInt(5) == 0) this.setAge(-CHILDHOOD);
        return data;
    }
}
