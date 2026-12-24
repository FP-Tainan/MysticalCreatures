package net.mysticalcreatures.entity.ice;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.block.PixieBlocks;
import net.mysticalcreatures.block.PixieKeeper;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.IceTags;
import org.jspecify.annotations.Nullable;

/** A pixie: furta o que há na mochila de quem passa e foge com ele. Um bolo a amansa, e aí ela dá ao dono a força da cor dela. */
public class Pixie extends IceCreature {
    /** As cores do pó, na ordem das variantes: rosa, roxa, azul, verde e amarela. */
    public static final int[] DUST = {ARGB.colorFromFloat(1.0F, 1.0F, 0.752F, 0.792F), ARGB.colorFromFloat(1.0F, 0.831F, 0.662F, 1.0F), ARGB.colorFromFloat(1.0F, 0.513F, 0.843F, 1.0F),
            ARGB.colorFromFloat(1.0F, 0.654F, 0.909F, 0.615F), ARGB.colorFromFloat(1.0F, 0.996F, 0.788F, 0.407F)};
    private static final List<Holder<MobEffect>> GIFTS = List.of(MobEffects.STRENGTH, MobEffects.JUMP_BOOST, MobEffects.SPEED, MobEffects.LUCK, MobEffects.HASTE);
    private static final List<Holder<MobEffect>> PRANKS = List.of(MobEffects.WEAKNESS, MobEffects.NAUSEA, MobEffects.SLOWNESS, MobEffects.UNLUCK, MobEffects.MINING_FATIGUE);
    /** Quanto descansa depois de perder o que furtou, e quanto fica longe da casa depois de sair dela. */
    private static final int REST = 3000, OUTING = 500;
    private int stealCooldown, holding, houseCooldown;
    private @Nullable BlockPos house;
    private boolean hurried;

    public Pixie(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Flutter(this);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FollowOwner());
        this.goalSelector.addGoal(2, new Snack());
        this.goalSelector.addGoal(2, new Flee());
        this.goalSelector.addGoal(2, new Steal());
        this.goalSelector.addGoal(3, new Roam());
        this.goalSelector.addGoal(4, new GoHome());
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(DUST.length));
        return data;
    }

    public final int color() {
        return Math.floorMod(this.getVariant(), DUST.length);
    }

    /** Saiu agora da casa ou do jarro: demora a entrar em outra. */
    public final void letOut() {
        this.houseCooldown = OUTING;
    }

    private void sit(boolean sit) {
        this.setOrderedToSit(sit);
        this.setInSittingPose(sit);
    }

    private boolean isOwnerClose() {
        LivingEntity owner = this.getOwner();
        return owner != null && this.distanceToSqr(owner) < 100.0;
    }

    /** Mais de vinte blocos acima do chão ela para de subir. */
    private boolean isTooHigh() {
        return this.getY() > this.level().getMaxY() || this.getY() > 20 + this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, this.getBlockX(), this.getBlockZ());
    }

    // ---------------------------------------------------------------- vida

    @Override
    protected void tickBody() {
        if (this.level().isClientSide()) {
            this.level().addParticle(new TintParticle(TintParticle.PIXIE_DUST, DUST[this.color()]), this.getRandomX(1.0), this.getRandomY(), this.getRandomZ(1.0), 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.isOrderedToSit() != this.isInSittingPose()) this.setInSittingPose(this.isOrderedToSit());
        if (this.isInSittingPose()) this.getNavigation().stop();
        else if (!this.isTooHigh()) this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.08, 0.0));
        if (this.stealCooldown > 0) this.stealCooldown--;
        if (this.houseCooldown > 0) this.houseCooldown--;
        this.holding = this.getMainHandItem().isEmpty() || this.isTame() ? 0 : this.holding + 1;
        if (this.house != null && this.distanceToSqr(Vec3.atCenterOf(this.house)) < 1.5) {
            if (level.getBlockEntity(this.house) instanceof PixieKeeper keeper && keeper.isFreeHouse()) {
                keeper.take(this);
                this.discard();
                return;
            }
            this.house = null;
        }
        if (this.isOwnerClose() && this.tickCount % 80 == 0) this.getOwner().addEffect(new MobEffectInstance(GIFTS.get(this.color()), 100, 0, false, false));
    }

    /** Às vezes o golpe só a faz soltar o que carrega. O dono não a fere. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.random.nextInt(3) == 0 && !this.getMainHandItem().isEmpty()) {
            this.letGo(level);
            return true;
        }
        return !(source.getEntity() instanceof LivingEntity attacker && this.isOwnedBy(attacker)) && super.hurtServer(level, source, damage);
    }

    private void letGo(ServerLevel level) {
        ItemStack held = this.getMainHandItem();
        if (held.isEmpty()) return;
        this.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        this.spawnAtLocation(level, held);
        this.stealCooldown = REST;
    }

    /** O que ela carrega cai inteiro, e só uma vez. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        this.letGo(level);
        super.dropCustomDeathLoot(level, source, killedByPlayer);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    protected void doPush(Entity other) {
        if (other != this.getOwner()) super.doPush(other);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isOwnedBy(player)) {
            if (!(this.level() instanceof ServerLevel)) return InteractionResult.SUCCESS;
            if (stack.is(IceTags.HEAL_PIXIE) && this.getHealth() < this.getMaxHealth()) {
                this.heal(5.0F);
                stack.consume(1, player);
                this.cry("pixie_taunt", 1.0F, 1.0F);
            } else {
                this.sit(!this.isOrderedToSit());
            }
            return InteractionResult.SUCCESS;
        }
        if (!stack.is(PixieBlocks.EMPTY_JAR.asItem()) || this.isTame()) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel level) {
            stack.consume(1, player);
            this.letGo(level);
            this.spawnAtLocation(level, new ItemStack(PixieBlocks.JARS.get(this.color())));
            this.discard();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("StealCooldown", this.stealCooldown);
        output.putInt("HoldingTicks", this.holding);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.stealCooldown = input.getIntOr("StealCooldown", 0);
        this.holding = input.getIntOr("HoldingTicks", 0);
        this.setInSittingPose(this.isOrderedToSit());
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("pixie_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("pixie_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("pixie_die");
    }

    // ---------------------------------------------------------------- voo

    /** O ponto perto do chão nesta coluna, se ele estiver a menos de três blocos. */
    private BlockPos nearGround(double x, double z) {
        BlockPos pos = BlockPos.containing(x, this.getBlockY(), z);
        for (int down = 0; down < 3; down++) {
            if (!this.level().isEmptyBlock(pos.below(down))) return pos.above(down);
        }
        return pos;
    }

    private BlockPos somewhere() {
        return this.nearGround(this.getX() + this.random.nextInt(15) - 7.0, this.getZ() + this.random.nextInt(15) - 7.0);
    }

    private void flyTo(double x, double y, double z, double speed) {
        this.getMoveControl().setWantedPosition(x, y, z, speed);
        if (this.getTarget() == null) this.getLookControl().setLookAt(x, y, z, 180.0F, 20.0F);
    }

    /** Um empurrão por tick; se bate numa parede, dá meia-volta e procura outro rumo. */
    private static final class Flutter extends MoveControl<Pixie> {
        Flutter(Pixie pixie) {
            super(pixie);
        }

        @Override
        public void tick() {
            if (this.operation != Operation.MOVE_TO) return;
            double haste = this.mob.hurried ? 2.0 : 1.0;
            if (this.mob.horizontalCollision) {
                this.mob.setYRot(this.mob.getYRot() + 180.0F);
                haste = 0.1;
                BlockPos other = this.mob.somewhere();
                this.wantedX = other.getX();
                this.wantedY = other.getY();
                this.wantedZ = other.getZ();
            }
            Vec3 way = new Vec3(this.wantedX - this.mob.getX(), this.wantedY - this.mob.getY(), this.wantedZ - this.mob.getZ());
            double distance = way.length();
            if (distance < this.mob.getBoundingBox().getSize()) {
                this.operation = Operation.WAIT;
                this.mob.setDeltaMovement(this.mob.getDeltaMovement().scale(0.5));
                return;
            }
            this.mob.setDeltaMovement(this.mob.getDeltaMovement().add(way.scale(0.05 * this.speedModifier * haste / distance)));
            Vec3 toward = this.mob.getDeltaMovement();
            this.mob.setYRot(-(float) Mth.atan2(toward.x, toward.z) * Mth.RAD_TO_DEG);
            this.mob.yBodyRot = this.mob.getYRot();
        }
    }

    // ---------------------------------------------------------------- objetivos

    private final class FollowOwner extends Goal {
        private int recalc;

        FollowOwner() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = Pixie.this.getOwner();
            return owner != null && !owner.isSpectator() && !Pixie.this.isOrderedToSit() && Pixie.this.distanceToSqr(owner) >= 4.0;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity owner = Pixie.this.getOwner();
            return owner != null && !Pixie.this.isOrderedToSit() && Pixie.this.distanceToSqr(owner) > 16.0;
        }

        @Override
        public void start() {
            this.recalc = 0;
        }

        @Override
        public void stop() {
            Pixie.this.hurried = false;
        }

        @Override
        public void tick() {
            Pixie self = Pixie.this;
            LivingEntity owner = self.getOwner();
            if (owner == null) return;
            self.getLookControl().setLookAt(owner, 10.0F, self.getMaxHeadXRot());
            if (--this.recalc > 0) return;
            this.recalc = this.adjustedTickDelay(10);
            self.getMoveControl().setWantedPosition(owner.getX(), owner.getEyeY(), owner.getZ(), 0.25);
            self.hurried = true;
            if (self.mayBeLeashed() || self.distanceToSqr(owner) < 50.0) return;
            // longe demais: aparece num dos cantos em volta dele
            BlockPos feet = owner.blockPosition();
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos pos = feet.offset(x, 0, z);
                    if (Math.abs(x) < 2 && Math.abs(z) < 2 || self.level().getBlockState(pos).isSolidRender() || self.level().getBlockState(pos.above()).isSolidRender()) continue;
                    self.snapTo(pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, self.getYRot(), self.getXRot());
                    return;
                }
            }
        }
    }

    /** O bolo largado por um jogador a amansa; o açúcar cura a que já é mansa. */
    private final class Snack extends Goal {
        private @Nullable ItemEntity food;

        Snack() {
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        private boolean wants(ItemStack stack) {
            Pixie self = Pixie.this;
            return self.isTame() ? stack.is(IceTags.HEAL_PIXIE) && self.getHealth() < self.getMaxHealth() : stack.is(IceTags.TAME_PIXIE);
        }

        @Override
        public boolean canUse() {
            Pixie self = Pixie.this;
            if (self.isOrderedToSit()) return false;
            double range = self.getFollowDistance(), near = Double.MAX_VALUE;
            this.food = null;
            for (ItemEntity item : self.level().getEntitiesOfClass(ItemEntity.class, self.getBoundingBox().inflate(range, 4.0, range), item -> item.isAlive() && this.wants(item.getItem()))) {
                if (self.distanceToSqr(item) >= near) continue;
                near = self.distanceToSqr(item);
                this.food = item;
            }
            return this.food != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.food != null && this.food.isAlive() && this.wants(this.food.getItem());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            this.food = null;
        }

        @Override
        public void tick() {
            Pixie self = Pixie.this;
            if (this.food == null) return;
            self.flyTo(this.food.getX(), this.food.getY(), this.food.getZ(), 0.25);
            if (!(self.level() instanceof ServerLevel level) || self.distanceToSqr(this.food) >= 1.0) return;
            ItemStack left = this.food.getItem().copy(), bite = left.split(1);
            if (bite.is(IceTags.HEAL_PIXIE)) self.heal(5.0F);
            if (bite.is(IceTags.TAME_PIXIE) && !self.isTame() && this.food.getOwner() instanceof Player player) {
                self.tame(player);
                self.sit(true);
            }
            self.letGo(level);
            self.setItemInHand(InteractionHand.MAIN_HAND, bite);
            if (left.isEmpty()) this.food.discard();
            else this.food.setItem(left);
            this.food = null;
            self.cry("pixie_taunt", 1.0F, 1.0F);
        }
    }

    private double getFollowDistance() {
        return this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
    }

    /** Com o furto na mão, foge de qualquer jogador; cansa com o tempo. */
    private final class Flee extends Goal {
        Flee() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Pixie self = Pixie.this;
            if (self.getMainHandItem().isEmpty() || self.isTame()) return false;
            List<Player> near = self.level().getEntitiesOfClass(Player.class, self.getBoundingBox().inflate(10.0, 3.0, 10.0), player -> !player.isCreative() && !player.isSpectator());
            Vec3 away = near.isEmpty() ? null : DefaultRandomPos.getPosAway(self, 16, 4, near.getFirst().position());
            if (away == null) return false;
            self.hurried = true;
            self.flyTo(away.x, away.y + 1.0, away.z, self.holding > 6000 ? 0.1 : self.holding > 600 ? 0.25 : 1.0);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void stop() {
            Pixie.this.hurried = false;
        }
    }

    /** Chega por trás da mochila e leva uma pilha qualquer que não esteja à mão. */
    private final class Steal extends Goal {
        private int delay;
        private @Nullable Player victim;

        private boolean ready() {
            Pixie self = Pixie.this;
            return !self.isTame() && self.getMainHandItem().isEmpty() && self.stealCooldown <= 0;
        }

        @Override
        public boolean canUse() {
            Pixie self = Pixie.this;
            if (!this.ready() || self.random.nextInt(200) == 0) return false;
            if (this.delay > 0) {
                this.delay--;
                return false;
            }
            this.victim = self.level().getNearestPlayer(self, 10.0);
            return this.victim != null && !this.victim.isCreative() && !this.victim.isSpectator() && !this.victim.getInventory().isEmpty();
        }

        @Override
        public boolean canContinueToUse() {
            return this.ready() && this.delay == 0 && this.victim != null && this.victim.isAlive();
        }

        @Override
        public void stop() {
            this.victim = null;
            if (this.delay < 10) this.delay += 10;
        }

        @Override
        public void tick() {
            Pixie self = Pixie.this;
            if (this.victim == null) return;
            self.getLookControl().setLookAt(this.victim, self.getMaxHeadYRot() + 20.0F, self.getMaxHeadXRot());
            // no original só contava a distância até os pés, e a que parava em cima da cabeça ficava ali para sempre
            if (self.distanceToSqr(this.victim) >= 3.0 && self.distanceToSqr(this.victim.getX(), this.victim.getY() + 1.5, this.victim.getZ()) >= 1.0) {
                self.getMoveControl().setWantedPosition(this.victim.getX(), this.victim.getY() + 1.5, this.victim.getZ(), 1.0);
                return;
            }
            Inventory pack = this.victim.getInventory();
            List<Integer> slots = new ArrayList<>();
            for (int i = 0; i < pack.getContainerSize(); i++) {
                if (!Inventory.isHotbarSlot(i) && pack.getItem(i).isStackable()) slots.add(i);
            }
            if (slots.isEmpty()) {
                this.delay = 200;
                return;
            }
            self.setItemInHand(InteractionHand.MAIN_HAND, pack.removeItemNoUpdate(slots.get(self.random.nextInt(slots.size()))));
            self.cry("pixie_taunt", 1.0F, 1.0F);
            // as outras em volta dão um descanso
            for (Pixie other : self.level().getEntitiesOfClass(Pixie.class, self.getBoundingBox().inflate(40.0))) other.stealCooldown = 1000 + other.random.nextInt(3000);
            this.victim.addEffect(new MobEffectInstance(PRANKS.get(self.color()), 100));
        }
    }

    private boolean isClear(BlockPos to) {
        return this.level().clip(new ClipContext(Vec3.atCenterOf(this.blockPosition()), new Vec3(to.getX() + 0.5, to.getY() + this.getBbHeight() * 0.5, to.getZ() + 0.5), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Esvoaça por perto quando não tem mais o que fazer. */
    private final class Roam extends Goal {
        Roam() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Pixie self = Pixie.this;
            if (self.isOwnerClose() || self.isOrderedToSit() || self.getMoveControl().hasWanted() || self.house != null || self.random.nextInt(4) != 0) return false;
            BlockPos to = self.somewhere();
            if (!self.isClear(to) || !self.level().isEmptyBlock(to)) return false;
            self.flyTo(to.getX() + 0.5, to.getY() + 0.5, to.getZ() + 0.5, 0.25);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }
    }

    /** Entra na primeira casa vazia a menos de dez blocos. */
    private final class GoHome extends Goal {
        GoHome() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Pixie self = Pixie.this;
            if (self.isOwnerClose() || self.getMoveControl().hasWanted() || self.isOrderedToSit() || self.houseCooldown > 0 || self.random.nextInt(20) != 0) return false;
            self.house = self.findHouse();
            if (self.house == null) return false;
            self.flyTo(self.house.getX() + 0.5, self.house.getY() + 0.5, self.house.getZ() + 0.5, 0.25);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }
    }

    private @Nullable BlockPos findHouse() {
        BlockPos here = this.blockPosition();
        BlockPos best = null;
        for (int cx = SectionPos.blockToSectionCoord(here.getX() - 10); cx <= SectionPos.blockToSectionCoord(here.getX() + 10); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(here.getZ() - 10); cz <= SectionPos.blockToSectionCoord(here.getZ() + 10); cz++) {
                if (!this.level().hasChunk(cx, cz)) continue;
                for (BlockEntity other : this.level().getChunk(cx, cz).getBlockEntities().values()) {
                    BlockPos pos = other.getBlockPos();
                    if (!(other instanceof PixieKeeper keeper) || !keeper.isFreeHouse() || pos.distChessboard(here) > 10) continue;
                    if (best == null || pos.distSqr(here) < best.distSqr(here)) best = pos;
                }
            }
        }
        return best;
    }
}
