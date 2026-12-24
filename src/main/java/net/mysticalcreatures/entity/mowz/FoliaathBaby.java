package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O broto da Foliata, que nasce da semente: fica onde foi plantado, tem fome a cada meio dia e só cresce se alguém jogar carne para
 * ele. Em dois dias vira uma Foliata de verdade.
 */
public class FoliaathBaby extends Mob {
    /** Um ponto por segundo; em cada um destes ele para até comer, menos no último, em que já é adulto. */
    public static final int MEAL = 600, GROWN = 2400;
    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(FoliaathBaby.class, EntityDataSerializers.BYTE);
    private static final int BIG = 1, OPEN = 2;
    private static final byte EAT = 70;
    private final Ramp mouth = new Ramp(5);
    private int growth, eating;
    private boolean hungry;
    private ItemStack meal = ItemStack.EMPTY;

    public FoliaathBaby(EntityType<? extends FoliaathBaby> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    /** Terra, grama ou folhas embaixo, e nada no lugar dele. */
    public boolean canGrowHere() {
        BlockState below = this.level().getBlockState(BlockPos.containing(this.getX(), this.getBoundingBox().minY - 0.5, this.getZ()));
        return this.level().isUnobstructed(this) && this.level().noCollision(this) && !this.level().containsAnyLiquid(this.getBoundingBox())
                && (below.is(BlockTags.DIRT) || below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.LEAVES));
    }

    public int growth() {
        return this.growth;
    }

    public void setGrowth(int growth) {
        this.growth = growth;
    }

    public boolean isHungry() {
        return this.hungry;
    }

    /** Já tem a boca, e com ela a fome. */
    public boolean isBig() {
        return (this.entityData.get(STATE) & BIG) != 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte) 0);
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {}
        };
    }

    @Override
    public void tick() {
        this.mouth.next();
        super.tick();
        if (this.isRemoved()) return;
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        this.yBodyRot = 0.0F;
        if (this.eating > 0 && --this.eating % 4 == 1 && this.level() instanceof ServerLevel level) {
            for (int i = 0; i <= 5; i++) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(this.meal)), this.getX(), this.getY() + 0.2, this.getZ(), 0,
                        this.random.nextFloat() * 0.2 - 0.1, this.random.nextFloat() * 0.2, this.random.nextFloat() * 0.2 - 0.1, 1.0);
            }
        }
        if (this.level() instanceof ServerLevel level && this.isAlive()) this.live(level);
        boolean open = (this.entityData.get(STATE) & OPEN) != 0;
        this.mouth.toward(open);
        if (open && this.mouth.time() == 1 && this.mouth.before() == 0) this.say("foliaath.grunt", 0.5F, 1.5F);
    }

    private void live(ServerLevel level) {
        if (this.hungry && this.eating == 0) {
            for (ItemEntity meat : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(0.4, 0.2, 0.4), item -> item.getItem().is(ItemTags.MEAT))) {
                if (this.distanceTo(meat) > 0.4F) continue;
                ItemStack stack = meat.getItem().copy();
                this.meal = stack.split(1);
                meat.setItem(stack);
                if (stack.isEmpty()) meat.discard();
                this.eating = 20;
                level.broadcastEntityEvent(this, EAT);
                this.say("foliaath.baby.eat", 0.5F, 1.2F);
                this.growth++;
                this.hungry = false;
                break;
            }
        }
        if (this.tickCount % 20 == 0 && !this.hungry) this.growth++;
        boolean big = this.growth >= MEAL;
        if (!big) this.hungry = false;
        else if (this.growth % MEAL == 0) this.hungry = true;
        if (this.growth >= GROWN) {
            Creature adult = Kind.byId("foliaath").type().create(level, EntitySpawnReason.CONVERSION);
            if (adult != null) {
                adult.snapTo(this.getX(), this.getY(), this.getZ(), 0.0F, 0.0F);
                adult.setPersistenceRequired();
                if (this.hasCustomName()) adult.setCustomName(this.getCustomName());
                level.addFreshEntity(adult);
                this.discard();
                return;
            }
            // no pacífico ele espera
            this.growth = GROWN;
        }
        boolean open = this.hungry && this.eating == 0 && !level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(3.0), player -> this.distanceTo(player) <= 3.0F + player.getBbWidth() / 2.0F && player.getMainHandItem().is(ItemTags.MEAT)).isEmpty();
        this.entityData.set(STATE, (byte) ((big ? BIG : 0) | (open ? OPEN : 0)));
    }

    private void say(String event, float volume, float pitch) {
        SoundEvent sound = MysticalCreatures.sound("mowz." + event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == EAT) this.eating = 21;
        else super.handleEntityEvent(event);
    }

    /** O que o modelo dele precisa saber. */
    public void look(MowzLook look, float partialTick) {
        look.reset();
        look.anim = this.eating > 0 ? MowzAnim.BABY_EAT : MowzAnim.NONE;
        look.tick = 20 - this.eating;
        look.partial = partialTick;
        look.flag = this.isBig();
        look.values[0] = this.mouth.smooth(partialTick);
    }

    /** Arrancado, some num punhado de folhas. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(this.level() instanceof ServerLevel level)) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.JUNGLE_LEAVES.defaultBlockState()), this.getX(), this.getY() + 0.2, this.getZ(), 10, 0.0, 0.0, 0.0, 0.05);
        this.playSound(SoundEvents.GRASS.breakSound().orElseThrow().value(), 1.0F, 0.8F);
        this.discard();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    public void push(double x, double y, double z) {
        super.push(0.0, y, 0.0);
    }

    @Override
    public void push(Entity other) {}

    @Override
    protected void pushEntities() {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Growth", this.growth);
        output.putBoolean("Hungry", this.hungry);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.growth = input.getIntOr("Growth", 0);
        this.hungry = input.getBooleanOr("Hungry", false);
    }
}
