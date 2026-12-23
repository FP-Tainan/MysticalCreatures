package net.mysticalcreatures.entity.prim;

import java.util.function.ToIntFunction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * A gosma do tesouro: carrega uma coisa dentro e tem a cor dela. As vazias, uma em cada vinte, se domam com bola de gosma,
 * e a domada guarda o que o dono puser.
 */
public class TreasureSlime extends PrimSlime {
    public static final double TAME_HEALTH = 20.0;
    /** A cor média do item, que só o cliente sabe ler das texturas. */
    public static ToIntFunction<ItemStack> itemColor = stack -> 0xFFFFFF;
    private float red = 255.0F, green = 255.0F, blue = 255.0F;

    public TreasureSlime(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(2, new Chase(this, () -> {
            if (this.isInSittingPose()) return false;
            Entity owner = this.getOwner();
            return this.isTame() ? owner != null && this.distanceTo(owner) > 2.0F : huntable(this.getTarget());
        }));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return !TreasureSlime.this.isTame() && super.canUse();
            }
        });
    }

    @Override
    protected @Nullable Entity chased() {
        return this.isTame() ? this.getOwner() : this.getTarget();
    }

    @Override
    protected boolean resting() {
        return this.isInSittingPose();
    }

    @Override
    protected double healthFor(int size) {
        return this.isTame() ? TAME_HEALTH : super.healthFor(size);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        if (!this.isTame() && this.random.nextInt(20) != 0) this.fill(level.getLevel());
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    /** Sorteia o tesouro. */
    public void fill(ServerLevel level) {
        ItemStack stack = this.lucky(level, "spawn/treasure_slime");
        this.setTreasure(stack.isEmpty() ? new ItemStack(Items.SLIME_BALL) : stack);
    }

    /** O item vai dentro dela; na morte, só a menor de todas o larga. */
    public void setTreasure(ItemStack stack) {
        this.setItemSlot(EquipmentSlot.MAINHAND, stack);
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    // ---------------------------------------------------------------- domar

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isTame()) {
            if (!stack.is(Items.SLIME_BALL) || !this.getMainHandItem().isEmpty()) return super.mobInteract(player, hand);
            if (this.level() instanceof ServerLevel) {
                stack.consume(1, player);
                this.tame(player);
                this.setSize(this.size(), true);
                this.puff(ParticleTypes.HEART, 7);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.SLIME_BALL)) {
            if (this.level() instanceof ServerLevel) {
                stack.consume(1, player);
                this.heal(20.0F);
                this.puff(ParticleTypes.HEART, 7);
            }
            return InteractionResult.SUCCESS;
        }
        if (!this.isOwnedBy(player)) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel level) {
            if (stack.isEmpty()) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.setInSittingPose(this.isOrderedToSit());
                this.puff(ParticleTypes.NOTE, 7);
            } else {
                if (!this.getMainHandItem().isEmpty()) this.spawnAtLocation(level, this.getMainHandItem());
                this.setTreasure(stack.copyWithCount(1));
                stack.consume(1, player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isTame() && super.canAttack(target);
    }

    /** Encosta e fere, como a gosma do jogo; a menor não. */
    @Override
    public void playerTouch(Player player) {
        super.playerTouch(player);
        if (this.isTame() || this.size() <= 1 || !(this.level() instanceof ServerLevel level) || !this.isEffectiveAi() || !this.isAlive() || !this.isWithinMeleeAttackRange(player) || !this.hasLineOfSight(player)) return;
        if (player.hurtServer(level, this.damageSources().mobAttack(this), this.size())) {
            this.playSound(SoundEvents.SLIME_ATTACK, 1.0F, (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.0F);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isTame() && (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALL) || source.is(DamageTypes.DROWN))) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected void onSplit(PrimSlime piece) {
        if (this.isTame()) {
            piece.setOwnerReference(this.getOwnerReference());
            piece.setPersistenceRequired();
        } else if (piece instanceof TreasureSlime slime) {
            slime.setTreasure(this.getMainHandItem().copy());
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if ((this.size() == 1 || this.isTame()) && !this.getMainHandItem().isEmpty()) this.spawnAtLocation(level, this.getMainHandItem().copy());
    }

    @Override
    public void tick() {
        // boia de leve
        if (this.isInWater() && !this.horizontalCollision) this.setDeltaMovement(this.getDeltaMovement().x, 0.02, this.getDeltaMovement().z);
        if (this.level().isClientSide()) this.fade();
        super.tick();
        if (this.isTame() && this.random.nextInt(200) == 0) this.puff(ParticleTypes.HEART, 1);
    }

    /** A cor muda aos poucos, 10 tons por tick, para a do que ela carrega; vazia, é branca. */
    private void fade() {
        int goal = this.getMainHandItem().isEmpty() ? 0xFFFFFF : itemColor.applyAsInt(this.getMainHandItem());
        this.red = step(this.red, ARGB.red(goal));
        this.green = step(this.green, ARGB.green(goal));
        this.blue = step(this.blue, ARGB.blue(goal));
    }

    private static float step(float from, float to) {
        return Math.abs(to - from) <= 10.0F ? to : from + Math.signum(to - from) * 10.0F;
    }

    private int gel() {
        return ARGB.color((int) this.red, (int) this.green, (int) this.blue);
    }

    @Override
    protected ParticleOptions droplet() {
        return new DustParticleOptions(this.gel() & 0xFFFFFF, 1.0F);
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        if (this.tickCount < 2) {
            int goal = this.getMainHandItem().isEmpty() ? 0xFFFFFF : itemColor.applyAsInt(this.getMainHandItem());
            this.red = ARGB.red(goal);
            this.green = ARGB.green(goal);
            this.blue = ARGB.blue(goal);
        }
        look.tint = this.gel();
        look.item("float", this.getMainHandItem());
    }
}
