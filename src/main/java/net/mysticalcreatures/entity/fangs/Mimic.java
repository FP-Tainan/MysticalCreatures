package net.mysticalcreatures.entity.fangs;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O mímico: um baú que não é baú. Quem abre é puxado para a boca e mastigado; descoberto, ele pula atrás da presa. Um em
 * cada vinte baús das masmorras e das estruturas antigas é um deles, com o tesouro na barriga.
 */
public class Mimic extends FangCreature {
    public static final int CATCH = 20, CHEW = 35, ODDS = 20;
    private static final EntityDataAccessor<Boolean> REVEALED = SynchedEntityData.defineId(Mimic.class, EntityDataSerializers.BOOLEAN);
    private final List<ItemStack> hoard = new ArrayList<>();
    /** O tesouro do baú gerado com o mundo só é sorteado quando o mímico morre. */
    private @Nullable ResourceKey<LootTable> hoardTable;
    private long hoardSeed;
    private @Nullable Player prey;
    private Vec3 from = Vec3.ZERO, mouth = Vec3.ZERO;
    private int jumpCooldown, lastTouch = -20;

    public Mimic(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(REVEALED, false);
    }

    public boolean isRevealed() {
        return this.entityData.get(REVEALED);
    }

    public void reveal() {
        if (this.isRevealed()) return;
        this.entityData.set(REVEALED, true);
        this.sound("mimic_open", 1.0F, 1.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false) {
            @Override
            public boolean canUse() {
                return Mimic.this.isRevealed() && super.canUse();
            }
        });
    }

    // ---------------------------------------------------------------- a armadilha

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isRevealed() || !this.isAlive()) return super.mobInteract(player, hand);
        if (this.level().isClientSide()) return InteractionResult.SUCCESS;
        if (huntable(player)) this.trap(player);
        else this.reveal();
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Fecha a boca em quem abriu. */
    public void trap(Player player) {
        this.reveal();
        this.prey = player;
        this.from = player.position();
        Vec3 way = this.from.subtract(this.position()).multiply(1.0, 0.0, 1.0);
        this.mouth = this.position().add(way.lengthSqr() > 1.0E-4 ? way.normalize().scale(0.4) : Vec3.ZERO);
        this.turnTo(way);
        this.act(Action.CATCH, CATCH + 1);
    }

    private void turnTo(Vec3 way) {
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = this.yHeadRot = yaw;
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        if (action != Action.CATCH && action != Action.CHEW) return;
        Player held = this.prey;
        if (!huntable(held) || held.isRemoved() || held.level() != level) {
            this.prey = null;
            this.stopAct();
            return;
        }
        Vec3 to = action == Action.CATCH ? this.from.lerp(this.mouth, Math.min(1.0, (tick - 1) / (double) CATCH)) : this.mouth;
        held.teleportTo(to.x, to.y, to.z);
        held.setDeltaMovement(Vec3.ZERO);
        held.resetFallDistance();
        // três mordidas, uma a cada meio segundo, que não dão a folga de sempre entre os golpes
        if (action == Action.CHEW && (tick == 11 || tick == 21 || tick == 31) && held.hurtServer(level, this.damageSources().mobAttack(this), 2.0F)) held.damageCooldownTime = 0;
    }

    @Override
    protected void onActEnd(ServerLevel level, Action action) {
        if (action == Action.CATCH) {
            this.act(Action.CHEW, CHEW);
        } else if (action == Action.CHEW) {
            if (huntable(this.prey)) this.setTarget(this.prey);
            this.prey = null;
        }
    }

    // ---------------------------------------------------------------- descoberto

    @Override
    protected void tickMind(ServerLevel level) {
        if (!this.isRevealed()) {
            float snapped = Math.round(this.getYRot() / 90.0F) * 90.0F;
            this.setYRot(snapped);
            this.yBodyRot = this.yHeadRot = snapped;
            return;
        }
        LivingEntity target = this.getTarget();
        if (this.prey != null || target == null || !target.isAlive()) return;
        this.getLookControl().setLookAt(target);
        if (this.jumpCooldown > 0) {
            this.jumpCooldown--;
        } else if (this.onGround() && this.distanceToSqr(target) <= 256.0) {
            Vec3 way = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
            this.turnTo(way);
            Vec3 push = way.lengthSqr() > 1.0E-4 ? way.normalize().scale(0.7) : way;
            this.setDeltaMovement(push.x, 0.55, push.z);
            this.syncVelocity = true;
            this.playSound(SoundEvents.CHEST_OPEN, 1.0F, 0.8F + (this.random.nextFloat() - 0.5F) * 0.2F);
            this.act(Action.JUMP, 20);
            this.jumpCooldown = 25 + this.random.nextInt(15);
        }
    }

    @Override
    public void playerTouch(Player player) {
        if (!(this.level() instanceof ServerLevel level) || !this.isRevealed() || this.prey != null || !this.isAlive() || this.isNoAi()) return;
        if (this.tickCount - this.lastTouch >= 20 && this.getTarget() == player && this.strike(level, player)) this.lastTouch = this.tickCount;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getDirectEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ItemTags.AXES)) damage *= 1.5F;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) this.reveal();
        return hurt;
    }

    @Override
    public boolean isPushable() {
        return this.isRevealed() && this.prey == null && super.isPushable();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SHIELD_BLOCK.value();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return fangSound("mimic_death");
    }

    // ---------------------------------------------------------------- o tesouro

    /** Um baú recém-gerado tem uma chance em vinte de ser um mímico; o sorteio vem do lugar, sem mexer no do mundo. */
    public static void maybeSwallow(ServerLevelAccessor level, BlockPos pos) {
        if (RandomSource.create(Mth.getSeed(pos) ^ level.getLevel().getSeed()).nextInt(ODDS) == 0) swallow(level, pos);
    }

    /** Troca o baú por um mímico com o que havia dentro. */
    public static @Nullable Mimic swallow(ServerLevelAccessor level, BlockPos pos) {
        BlockState chest = level.getBlockState(pos);
        if (!chest.is(Blocks.CHEST)) return null;
        if (!(Kind.byId("mimic").type().create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Mimic mimic)) return null;
        if (level.getBlockEntity(pos) instanceof BaseContainerBlockEntity box) {
            if (box instanceof RandomizableContainer loot && loot.getLootTable() != null) {
                mimic.hoardTable = loot.getLootTable();
                mimic.hoardSeed = loot.getLootTableSeed();
                loot.setLootTable(null);
            } else {
                for (int slot = 0; slot < box.getContainerSize(); slot++) {
                    if (!box.getItem(slot).isEmpty()) mimic.hoard.add(box.getItem(slot).copy());
                    box.setItem(slot, ItemStack.EMPTY);
                }
            }
        }
        Direction facing = chest.getValue(ChestBlock.FACING);
        level.setBlock(pos, chest.getFluidState().createLegacyBlock(), 2);
        mimic.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, facing.toYRot(), 0.0F);
        mimic.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        mimic.yBodyRot = mimic.yHeadRot = facing.toYRot();
        level.addFreshEntityWithPassengers(mimic);
        return mimic;
    }

    /** Com tesouro na barriga, nem o modo pacífico o some: levaria o baú junto. */
    @Override
    public void checkDespawn() {
        if (this.hoard.isEmpty() && this.hoardTable == null) super.checkDespawn();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        for (ItemStack stack : this.hoard) this.spawnAtLocation(level, stack);
        this.hoard.clear();
        if (this.hoardTable == null) return;
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, this.position()).create(LootContextParamSets.CHEST);
        level.getServer().reloadableRegistries().getLootTable(this.hoardTable).getRandomItems(params, this.hoardSeed, stack -> this.spawnAtLocation(level, stack));
        this.hoardTable = null;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Revealed", this.isRevealed());
        ValueOutput.TypedOutputList<ItemStack> list = output.list("Hoard", ItemStack.CODEC);
        this.hoard.forEach(list::add);
        output.storeNullable("HoardTable", ResourceKey.codec(Registries.LOOT_TABLE), this.hoardTable);
        output.putLong("HoardSeed", this.hoardSeed);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(REVEALED, input.getBooleanOr("Revealed", false));
        this.hoard.clear();
        for (ItemStack stack : input.listOrEmpty("Hoard", ItemStack.CODEC)) this.hoard.add(stack);
        this.hoardTable = input.read("HoardTable", ResourceKey.codec(Registries.LOOT_TABLE)).orElse(null);
        this.hoardSeed = input.getLongOr("HoardSeed", 0L);
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        look.pose = this.isRevealed() ? "open" : "idle";
        look.headLook = false;
        look.spin = 180.0F;
        look.overlay("fangs/mimic_mouth");
    }
}
