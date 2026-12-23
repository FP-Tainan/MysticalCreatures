package net.mysticalcreatures.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.item.DwarfItems;
import org.jspecify.annotations.Nullable;

/**
 * O golem toupeira do Dwarfs Tyranny (fatia 14): dorme até alguém o acordar com um toque e passa a ser dele. Segue o dono e
 * faz o que a runa que carrega manda: minerar os minérios à vista, juntar os itens do chão ou lutar com quem o dono luta.
 * Agachado, o dono o desliga e religa; em pé, abre a tela dele. Nasce de um bloco de diamante (no original, de mítril) com
 * uma abóbora esculpida em cima.
 */
public class GolemMole extends Creature {
    private static final Set<String> GOLDEN = Set.of("chaosjuju", "paraste", "caillouxe");
    private static final EntityDataAccessor<Boolean> OFF = SynchedEntityData.defineId(GolemMole.class, EntityDataSerializers.BOOLEAN);
    /** Os minérios de todos os mods, pela etiqueta comum. */
    public static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));
    public static final int RUNE_SLOT = 0, SLOTS = 13, RISE_TICKS = 20;

    private final SimpleContainer pack = new SimpleContainer(SLOTS);
    /** Quanto falta da subida depois de um teleporte ou de acordar. */
    private int rising;
    private boolean oddPunch;

    public GolemMole(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static void register() {
        GolemMenu.register();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OFF, true);
    }

    public boolean isOff() {
        return this.entityData.get(OFF);
    }

    public void setOff(boolean off) {
        if (off == this.isOff()) return;
        this.entityData.set(OFF, off);
        this.setTarget(null);
        this.navigation.stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.setAction(off ? this.isTame() ? Action.SIT_DOWN : Action.NONE : Action.SIT_UP);
        this.rising = off ? 0 : RISE_TICKS;
    }

    public SimpleContainer pack() {
        return this.pack;
    }

    private ItemStack rune() {
        return this.pack.getItem(RUNE_SLOT);
    }

    /** A runa da vez já trabalhou uma: gasta um ponto e, no fim, sobra só o quartzo dela. */
    private void wearRune() {
        ItemStack rune = this.rune();
        if (!rune.isDamageableItem()) return;
        if (rune.getDamageValue() + 1 < rune.getMaxDamage()) {
            rune.setDamageValue(rune.getDamageValue() + 1);
            this.pack.setChanged();
            return;
        }
        this.pack.setItem(RUNE_SLOT, new ItemStack(Items.QUARTZ));
        this.playSound(SoundEvents.ITEM_BREAK.value(), 0.8F, 1.0F);
    }

    private boolean works(net.minecraft.world.item.Item rune) {
        return this.isAwake() && this.rune().is(rune);
    }

    private boolean isAwake() {
        return !this.isOff() && this.rising <= 0;
    }

    // ---------------------------------------------------------------- construção e dono

    /** Bloco de diamante com a abóbora esculpida em cima vira um golem adormecido. */
    public static void tryBuild(Level level, BlockPos pumpkin) {
        if (!(level instanceof ServerLevel server) || !level.getBlockState(pumpkin).is(Blocks.CARVED_PUMPKIN) || !level.getBlockState(pumpkin.below()).is(Blocks.DIAMOND_BLOCK)) return;
        for (BlockPos pos : new BlockPos[] {pumpkin, pumpkin.below()}) {
            BlockState state = level.getBlockState(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.levelEvent(2001, pos, Block.getId(state));
        }
        Kind.byId("golem_mole").type().spawn(server, pumpkin.below(), EntitySpawnReason.MOB_SUMMONED);
        level.updateNeighborsAt(pumpkin, Blocks.AIR);
        level.updateNeighborsAt(pumpkin.below(), Blocks.AIR);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).getItem() instanceof SpawnEggItem) return super.mobInteract(player, hand);
        if (this.isTame() && !this.isOwnedBy(player)) return InteractionResult.FAIL;
        if (!(player instanceof ServerPlayer owner)) return InteractionResult.SUCCESS;
        if (!this.isTame()) {
            this.setOwner(owner);
            this.setOff(false);
            if (owner.isShiftKeyDown()) return InteractionResult.SUCCESS;
        } else if (owner.isShiftKeyDown()) {
            this.setOff(!this.isOff());
            return InteractionResult.SUCCESS;
        }
        owner.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new GolemMenu(id, inventory, this.pack, this), this.getDisplayName()));
        return InteractionResult.SUCCESS;
    }

    /** Com um destes nomes, os de quem fez o mod original, ele fica dourado. */
    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        if (!this.level().isClientSide()) this.setVariant(name != null && GOLDEN.contains(name.getString().toLowerCase(Locale.ROOT)) ? 1 : 0);
    }

    // ---------------------------------------------------------------- metas

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new BlinkToOwner(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.5, true) {
            @Override
            public boolean canUse() {
                return GolemMole.this.works(DwarfItems.COMBAT_RUNE) && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return GolemMole.this.works(DwarfItems.COMBAT_RUNE) && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new Mine(this));
        this.goalSelector.addGoal(3, new Collect(this));
        this.goalSelector.addGoal(5, new Follow(this));
    }

    /** A mais de 16 blocos do dono, some e sai do chão ao lado dele. */
    private static final class BlinkToOwner extends Goal {
        private final GolemMole golem;
        private int wait;

        BlinkToOwner(GolemMole golem) {
            this.golem = golem;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = this.golem.getOwner();
            if (this.wait-- > 0 || owner == null || !this.golem.isAwake() || owner.isSpectator() || owner.level() != this.golem.level() || this.golem.isPassenger() || this.golem.isLeashed()
                    || this.golem.distanceToSqr(owner) <= 256.0) return false;
            this.wait = 5;
            return this.blink(owner);
        }

        private boolean blink(LivingEntity owner) {
            BlockPos center = owner.blockPosition();
            for (int dy : new int[] {0, 1, -1, 2, -2}) {
                for (int radius = 1; radius <= 3; radius++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        for (int dz = -radius; dz <= radius; dz++) {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                            BlockPos at = center.offset(dx, dy, dz);
                            if (!DwarfPlaces.isFree((ServerLevel) this.golem.level(), at) || !this.golem.level().getWorldBorder().isWithinBounds(at)) continue;
                            this.golem.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, this.golem.getYRot(), this.golem.getXRot());
                            this.golem.getNavigation().stop();
                            this.golem.rising = RISE_TICKS;
                            this.golem.setAction(Action.SPAWN);
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return this.golem.rising > 0;
        }
    }

    private static final class Follow extends Goal {
        private final GolemMole golem;
        private @Nullable LivingEntity owner;

        Follow(GolemMole golem) {
            this.golem = golem;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            this.owner = this.golem.getOwner();
            return this.owner != null && this.golem.isAwake() && !this.owner.isSpectator() && this.golem.distanceToSqr(this.owner) > 16.0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.owner != null && this.owner.isAlive() && this.golem.isAwake() && this.golem.distanceToSqr(this.owner) > 4.0;
        }

        @Override
        public void tick() {
            this.golem.getLookControl().setLookAt(this.owner, 30.0F, 30.0F);
            if (this.golem.getNavigation().isDone() || this.golem.tickCount % 10 < 2) this.golem.getNavigation().moveTo(this.owner, 1.5);
        }

        @Override
        public void stop() {
            this.owner = null;
            this.golem.getNavigation().stop();
        }
    }

    /** Minera, um por vez, o minério visível mais perto (8 blocos para os lados, 5 para cima e para baixo), com picareta de diamante. */
    private static final class Mine extends Goal {
        private static final double REACH_SQR = 3.0625;
        private final GolemMole golem;
        private final ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        private @Nullable BlockPos ore;
        private int wait, stuck, dug, duration;

        Mine(GolemMole golem) {
            this.golem = golem;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        private double reach(BlockPos pos) {
            return new AABB(pos).distanceToSqr(this.golem.getEyePosition());
        }

        private boolean isOre(BlockPos pos) {
            BlockState state = this.golem.level().getBlockState(pos);
            return state.is(ORES) && state.getDestroySpeed(this.golem.level(), pos) >= 0.0F && this.pickaxe.isCorrectToolForDrops(state);
        }

        private boolean sees(BlockPos pos) {
            BlockHitResult hit = this.golem.level().clip(new ClipContext(this.golem.getEyePosition(), Vec3.atCenterOf(pos), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.golem));
            return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
        }

        @Override
        public boolean canUse() {
            if (this.wait-- > 0 || !this.golem.works(DwarfItems.MINE_RUNE)) return false;
            this.wait = 10;
            List<BlockPos> ores = new ArrayList<>();
            BlockPos center = this.golem.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -5, -8), center.offset(8, 5, 8))) if (this.isOre(pos)) ores.add(pos.immutable());
            ores.sort(Comparator.comparingDouble(this::reach));
            for (BlockPos pos : ores) {
                if (!this.sees(pos)) continue;
                if (this.reach(pos) > REACH_SQR && this.path(pos) == null) continue;
                this.ore = pos;
                return true;
            }
            return false;
        }

        private @Nullable Path path(BlockPos pos) {
            return this.golem.getNavigation().createPath(pos.getY() > this.golem.getBlockY() ? pos.below() : pos, 1);
        }

        @Override
        public boolean canContinueToUse() {
            return this.ore != null && this.stuck < 30 && this.golem.works(DwarfItems.MINE_RUNE) && this.isOre(this.ore);
        }

        @Override
        public void start() {
            this.stuck = this.dug = 0;
            BlockState state = this.golem.level().getBlockState(this.ore);
            float speed = Math.max(1.0F, this.pickaxe.getDestroySpeed(state));
            this.duration = Math.max(40, (int) Math.ceil(Math.ceil(state.getDestroySpeed(this.golem.level(), this.ore) * 30.0F / speed) * 4.0));
        }

        @Override
        public void tick() {
            if (this.ore == null || !(this.golem.level() instanceof ServerLevel level)) return;
            this.golem.getLookControl().setLookAt(Vec3.atCenterOf(this.ore));
            if (this.reach(this.ore) > REACH_SQR) {
                this.dug = 0;
                if (this.golem.action() == Action.MINE) this.golem.setAction(Action.NONE);
                if (this.golem.getNavigation().isDone()) this.stuck++;
                if (this.golem.tickCount % 5 == 0) {
                    Path path = this.path(this.ore);
                    if (path != null) this.golem.getNavigation().moveTo(path, 1.0);
                }
                return;
            }
            this.golem.getNavigation().stop();
            if (this.golem.action() != Action.MINE) this.golem.setAction(Action.MINE);
            BlockState state = level.getBlockState(this.ore);
            if (this.dug % 8 == 0) state.getSounds(level).hitSound().ifPresent(sound -> level.playSound(null, this.ore, sound.value(), net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, 0.8F));
            level.destroyBlockProgress(this.golem.getId(), this.ore, Math.min(9, this.dug * 10 / this.duration));
            if (++this.dug < this.duration) return;
            List<ItemStack> drops = Block.getDrops(state, level, this.ore, level.getBlockEntity(this.ore), this.golem, this.pickaxe);
            level.destroyBlock(this.ore, false, this.golem);
            for (ItemStack drop : drops) Block.popResource(level, this.ore, drop);
            this.golem.wearRune();
        }

        @Override
        public void stop() {
            if (this.ore != null) this.golem.level().destroyBlockProgress(this.golem.getId(), this.ore, -1);
            if (this.stuck >= 30) this.wait = 20;
            this.ore = null;
            this.golem.getNavigation().stop();
            if (this.golem.action() == Action.MINE) this.golem.setAction(Action.NONE);
        }
    }

    /** Junta os itens do chão a 10 blocos nas doze casas dele, enquanto couberem. */
    private static final class Collect extends Goal {
        private static final double REACH_SQR = 3.24;
        private final GolemMole golem;
        private final Map<Integer, Integer> ignored = new HashMap<>();
        private @Nullable ItemEntity item;
        private int wait, stuck;

        Collect(GolemMole golem) {
            this.golem = golem;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        private boolean fits(ItemStack stack) {
            for (int i = RUNE_SLOT + 1; i < SLOTS; i++) {
                ItemStack held = this.golem.pack.getItem(i);
                if (held.isEmpty() || ItemStack.isSameItemSameComponents(held, stack) && held.getCount() < held.getMaxStackSize()) return true;
            }
            return false;
        }

        @Override
        public boolean canUse() {
            if (this.wait-- > 0 || !this.golem.works(DwarfItems.COLLECT_RUNE)) return false;
            this.wait = 10;
            this.ignored.values().removeIf(until -> until < this.golem.tickCount);
            this.item = this.golem.level().getEntitiesOfClass(ItemEntity.class, this.golem.getBoundingBox().inflate(10.0),
                            item -> item.isAlive() && !this.ignored.containsKey(item.getId()) && this.fits(item.getItem()))
                    .stream().sorted(Comparator.comparingDouble(this.golem::distanceToSqr))
                    .filter(item -> this.golem.distanceToSqr(item) <= REACH_SQR || this.golem.getNavigation().createPath(item, 0) != null).findFirst().orElse(null);
            return this.item != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.item != null && this.item.isAlive() && this.stuck < 30 && this.golem.works(DwarfItems.COLLECT_RUNE) && this.fits(this.item.getItem());
        }

        @Override
        public void start() {
            this.stuck = 0;
        }

        @Override
        public void tick() {
            if (this.item == null) return;
            this.golem.getLookControl().setLookAt(this.item, 30.0F, 30.0F);
            if (this.golem.distanceToSqr(this.item) > REACH_SQR) {
                if (this.golem.getNavigation().isDone()) this.stuck++;
                if (this.golem.tickCount % 5 == 0 && !this.golem.getNavigation().moveTo(this.item, 1.15)) this.stuck += 2;
                return;
            }
            ItemStack stack = this.item.getItem().copy();
            int before = stack.getCount();
            for (int i = RUNE_SLOT + 1; i < SLOTS && !stack.isEmpty(); i++) {
                ItemStack held = this.golem.pack.getItem(i);
                if (held.isEmpty()) {
                    this.golem.pack.setItem(i, stack.copyAndClear());
                } else if (ItemStack.isSameItemSameComponents(held, stack)) {
                    int moved = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
                    held.grow(moved);
                    stack.shrink(moved);
                }
            }
            this.golem.pack.setChanged();
            this.golem.take(this.item, before - stack.getCount());
            if (stack.isEmpty()) this.item.discard();
            else this.item.setItem(stack);
            this.golem.setAction(Action.COLLECT);
            this.golem.wearRune();
            this.item = null;
        }

        @Override
        public void stop() {
            if (this.stuck >= 30 && this.item != null) {
                this.ignored.put(this.item.getId(), this.golem.tickCount + 200);
                this.wait = 20;
            }
            this.item = null;
            this.golem.getNavigation().stop();
        }
    }

    // ---------------------------------------------------------------- dia a dia

    private int ownerHurtAt = -1, ownerHitAt = -1;
    private boolean fighting;

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() || !this.isAlive()) return;
        if (this.rising > 0) this.rising--;
        // as ações curtas voltam sozinhas ao normal
        if (this.action() == Action.SIT_DOWN && this.actionSeconds(1.0F) >= 1.0F || (this.action() == Action.SIT_UP || this.action() == Action.SPAWN) && this.rising <= 0
                || (this.action() == Action.ATTACK2 || this.action() == Action.ATTACK3 || this.action() == Action.COLLECT) && this.actionSeconds(1.0F) >= 0.5F) this.setAction(Action.NONE);
        this.chooseTarget();
    }

    /** Com a runa de combate, luta com quem feriu o dono e com quem o dono feriu, a partir de quando ela entrou. */
    private void chooseTarget() {
        LivingEntity owner = this.getOwner();
        boolean fights = owner != null && this.works(DwarfItems.COMBAT_RUNE);
        if (!fights) {
            this.fighting = false;
            if (this.getTarget() != null) this.setTarget(null);
            return;
        }
        int hurt = owner.getLastHurtByMobTimestamp(), hit = owner.getLastHurtMobTimestamp();
        if (this.fighting) {
            LivingEntity attacker = owner.getLastHurtByMob(), victim = owner.getLastHurtMob();
            if (hurt != this.ownerHurtAt && attacker != null && this.isWorthy(attacker, owner)) this.setTarget(attacker);
            else if (hit != this.ownerHitAt && victim != null && this.isWorthy(victim, owner)) this.setTarget(victim);
        }
        this.fighting = true;
        this.ownerHurtAt = hurt;
        this.ownerHitAt = hit;
    }

    private boolean isWorthy(LivingEntity target, LivingEntity owner) {
        return target != this && target.isAlive() && this.canAttack(target) && !this.isAlliedTo(target) && this.wantsToAttack(target, owner);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        this.oddPunch = !this.oddPunch;
        this.setAction(this.oddPunch ? Action.ATTACK2 : Action.ATTACK3);
        if (hit) this.wearRune();
        return hit;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isOff() || this.rising > 0;
    }

    /** Desligado, fica exatamente onde está. */
    @Override
    public boolean isNoGravity() {
        return super.isNoGravity() || this.isOff() && this.onGround();
    }

    @Override
    public boolean isPushable() {
        return !this.isOff() && super.isPushable();
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        for (ItemStack stack : this.pack.removeAllItems()) this.spawnAtLocation(level, stack);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Off", this.isOff());
        ContainerHelper.saveAllItems(output, this.pack.getItems());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // sem dono, ele dorme
        this.entityData.set(OFF, !this.isTame() || input.getBooleanOr("Off", true));
        ContainerHelper.loadAllItems(input, this.pack.getItems());
    }
}
