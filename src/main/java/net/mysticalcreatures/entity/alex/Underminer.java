package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O minerador fantasma: anão ou humano, bate a picareta na pedra que esconde o minério, sem nunca quebrá-la. Quem ouve as batidas acha o
 * veio; quem chega perto demais o vê sumir. Com um minério de presente, ele procura mais daquele.
 */
public final class Underminer extends AlexCreature {
    /** De quão perto um jogador o faz sumir, em quantos ticks some, e até onde ele percebe o minério. */
    private static final double SHY = 8.0;
    public static final int FADES = 10;
    private static final int SENSE = 12, HIGH = 6;
    /** De quantos em quantos ticks a picareta bate. */
    private static final int BEAT = 10;
    /** O minério do presente que ainda está fundo demais na pedra. */
    private @Nullable BlockPos veiled;
    private @Nullable BlockPos work;
    private @Nullable BlockState hides;
    private @Nullable Vec3 course;
    private @Nullable Block wanted;
    private int favor, tired = 40, worked, blow, walked, cracks = -1;

    public Underminer(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setDropChance(EquipmentSlot.MAINHAND, 0.5F);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(AlexItems.GHOSTLY_PICKAXE));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.5F);
        return data;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    protected double drag() {
        return 0.8;
    }

    // ---------------------------------------------------------------- sumir

    public boolean isHiding() {
        return this.marked(SIDE);
    }

    /** Sumiu de todo: nem a mão nem a flecha o acham. */
    public boolean isGone() {
        return this.isHiding() && this.lean(Lean.HIDE) >= FADES;
    }

    @Override
    public boolean isPickable() {
        return !this.isGone() && super.isPickable();
    }

    @Override
    public boolean isAttackable() {
        return !this.isGone() && super.isAttackable();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isGone() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}

    // ---------------------------------------------------------------- o presente

    private static @Nullable Block ore(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock().defaultBlockState().is(blocks("underminer_ores")) ? item.getBlock() : null;
    }

    private void accept(Block ore) {
        this.wanted = ore;
        this.favor = 2000 + this.random.nextInt(1200);
        this.tired = 0;
        this.leave();
        this.playSound(SoundEvents.ITEM_PICKUP, 0.5F, 0.8F);
    }

    public @Nullable Block wanted() {
        return this.wanted;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Block ore = ore(stack);
        if (ore == null || this.isGone()) return super.mobInteract(player, hand);
        if (!this.level().isClientSide()) {
            this.accept(ore);
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.tired > 0) this.tired--;
        if (this.favor > 0 && --this.favor == 0) this.wanted = null;
        if (this.tickCount % 10 == 0) for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(1.0))) {
            Block ore = ore(item.getItem());
            if (ore == null || !item.isAlive() || item.hasPickUpDelay()) continue;
            item.getItem().shrink(1);
            if (item.getItem().isEmpty()) item.discard();
            this.accept(ore);
            break;
        }
        Player near = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), SHY, true);
        boolean hide = near != null && this.wanted == null && target == null;
        this.mark(SIDE, hide);
        if (hide) {
            this.leave();
            this.getLookControl().setLookAt(near, 360.0F, 360.0F);
            this.setDeltaMovement(Vec3.ZERO);
        } else if (target != null) {
            this.leave();
            this.fight(level, target);
        } else if (!this.mine(level)) {
            this.haunt(level);
        }
        this.settle();
        Vec3 way = this.getDeltaMovement();
        this.walked = way.horizontalDistanceSqr() > 0.002 ? this.walked + 1 : 0;
        if (this.walked % 14 == 13) this.voice("underminer_step", 0.6F, 0.75F + this.random.nextFloat() * 0.25F);
    }

    /** Desliza à altura do chão e sobe degraus; no meio da pedra, fica na altura em que entrou, senão ela o cuspiria lá em cima. */
    private void settle() {
        if (this.work == null && this.veiled != null) return;
        boolean buried = !this.isOpenAt(0.6) && !this.isOpenAt(1.6);
        double floor = this.ground(this.position().add(0.0, 0.6, 0.0)), up = buried ? 0.0 : Math.clamp((floor - this.getY()) * 0.2, -0.15, 0.15);
        Vec3 way = this.getDeltaMovement();
        this.setDeltaMovement(way.x, this.work != null && this.marked(FLAG) ? 0.0 : up, way.z);
    }

    private boolean isOpenAt(double high) {
        BlockPos pos = BlockPos.containing(this.getX(), this.getY() + high, this.getZ());
        return this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty();
    }

    private void slide(Vec3 to, double speed) {
        this.glide(new Vec3(to.x, this.getY(), to.z), speed, 0.25, 15.0F);
    }

    private void fight(ServerLevel level, LivingEntity target) {
        this.slide(target.position(), 0.16);
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (Math.abs(target.getY() - this.getY()) > 1.5) this.setPos(this.getX(), this.getY() + Math.copySign(0.12, target.getY() - this.getY()), this.getZ());
        if (this.blow > 0) this.blow--;
        else if (this.touches(target, 0.8)) {
            this.blow = 20;
            this.doHurtTarget(level, target);
        }
    }

    /** Anda pelos corredores; de vez em quando, um som de caverna. */
    private void haunt(ServerLevel level) {
        if (this.course != null && (this.course.subtract(this.position()).horizontalDistanceSqr() < 0.6 || this.tickCount % 200 == 0)) this.course = null;
        if (this.course == null) {
            if (this.random.nextInt(60) != 0) return;
            for (int i = 0; i < 6 && this.course == null; i++) {
                Vec3 at = this.position().add(this.random.nextInt(21) - 10, 0.0, this.random.nextInt(21) - 10);
                if (level.hasChunkAt(BlockPos.containing(at)) && this.isOpen(at.add(0.0, this.getEyeHeight(), 0.0))) this.course = at;
            }
            if (this.random.nextInt(40) == 0 && !level.canSeeSky(this.blockPosition())) this.playSound(SoundEvents.AMBIENT_CAVE.value(), 1.0F, 0.75F + this.random.nextFloat() * 0.25F);
            return;
        }
        this.slide(this.course, 0.08);
    }

    // ---------------------------------------------------------------- o serviço

    /** Tem a picareta e um veio por perto: vai até a pedra que o esconde e bate nela, sem gastá-la. */
    private boolean mine(ServerLevel level) {
        if (!this.getMainHandItem().is(AlexItems.GHOSTLY_PICKAXE)) {
            this.leave();
            return false;
        }
        if (this.work == null) {
            if (this.tired > 0 || this.random.nextInt(15) != 0) return this.burrow(level);
            this.work = this.seam(level);
            if (this.work == null) {
                this.tired = this.veiled != null ? 10 : 60;
                return this.burrow(level);
            }
            this.hides = level.getBlockState(this.work);
            this.worked = 0;
        }
        if (!level.getBlockState(this.work).equals(this.hides) || ++this.worked > 1200) {
            // alguém abriu a pedra por ele: descansa e procura outro
            boolean friend = this.wanted != null;
            this.leave();
            this.tired = friend ? 40 : 200 + this.random.nextInt(200);
            return false;
        }
        Vec3 at = Vec3.atCenterOf(this.work), way = at.subtract(this.getEyePosition());
        boolean close = at.distanceToSqr(this.position().add(0.0, 0.9, 0.0)) < 5.5;
        this.mark(FLAG, close);
        if (!close) {
            this.slide(at, 0.1);
            if (Math.abs(at.y - this.getY() - 0.9) > 2.0 && way.horizontalDistanceSqr() < 4.0) this.setPos(this.getX(), this.getY() + Math.copySign(0.08, at.y - this.getY() - 0.9), this.getZ());
            this.crack(level, -1);
            return true;
        }
        this.setDeltaMovement(this.getDeltaMovement().scale(0.5));
        this.steer(way.x, way.z, 20.0F);
        this.setXRot((float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
        if (this.worked % BEAT == 0) this.hides.getSounds(level).hitSound().ifPresent(sound -> this.playSound(sound.value(), 1.0F, 0.8F));
        this.crack(level, (int) ((1.0 + Math.cos(this.worked * 0.1 + Math.PI)) * 4.5));
        return true;
    }

    /** De presente aceito, se só há minério por trás de muita pedra, atravessa-a até chegar perto. */
    private boolean burrow(ServerLevel level) {
        if (this.wanted == null || this.veiled == null) return false;
        Vec3 to = Vec3.atBottomCenterOf(this.veiled);
        if (!level.getBlockState(this.veiled).is(this.wanted) || to.distanceToSqr(this.position()) < 1.0) {
            this.veiled = null;
            return false;
        }
        this.glide(to, 0.1, 0.25, 15.0F);
        return true;
    }

    /** Onde está a pedra que ele escolheu. */
    public @Nullable BlockPos work() {
        return this.work;
    }

    private void leave() {
        if (this.level() instanceof ServerLevel level) this.crack(level, -1);
        this.work = this.veiled = null;
        this.hides = null;
        this.mark(FLAG, false);
    }

    /** As rachaduras que os jogadores veem; a pedra continua inteira. */
    private void crack(ServerLevel level, int stage) {
        if (this.work == null || stage == this.cracks) return;
        this.cracks = stage;
        level.destroyBlockProgress(this.getId(), this.work, stage);
    }

    /** A pedra que tapa o veio mais perto: o primeiro bloco no caminho do olho até o minério, colado nele. */
    private @Nullable BlockPos seam(ServerLevel level) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos best = null, here = this.blockPosition();
        double near = Double.MAX_VALUE;
        int tried = 0;
        this.veiled = null;
        for (BlockPos at : BlockPos.withinBoxByManhattanDistance(here, SENSE, HIGH, SENSE)) {
            pos.set(at);
            BlockState state = level.getBlockState(pos);
            if (this.wanted != null ? !state.is(this.wanted) : !state.is(blocks("underminer_ores"))) continue;
            if (++tried > 24) break;
            BlockHitResult hit = level.clip(new ClipContext(this.getEyePosition(), Vec3.atCenterOf(pos), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            BlockPos front = hit.getBlockPos();
            if (front.equals(pos) || level.isEmptyBlock(front)) continue;
            if (front.distSqr(pos) > 4.0) {
                if (this.wanted != null && this.veiled == null) this.veiled = pos.immutable();
                continue;
            }
            double far = front.distToCenterSqr(this.position());
            if (far >= near) continue;
            near = far;
            best = front.immutable();
        }
        if (best != null) this.veiled = null;
        return best;
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (this.level() instanceof ServerLevel) this.leave();
        super.remove(reason);
    }

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.HIDE, this.isHiding(), 1.0F, FADES);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.opacity = 1.0F - look.lean(Lean.HIDE) / FADES;
        look.alex.swing = this.marked(FLAG) ? (this.tickCount % BEAT + partialTick) / BEAT : Math.max(0.0F, this.attackProgress(partialTick));
        look.form = this.getVariant() > 0 ? 1 : 0;
        look.size = 0.925F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.wanted == null) return;
        output.store("Wanted", net.minecraft.core.registries.BuiltInRegistries.BLOCK.byNameCodec(), this.wanted);
        output.putInt("Favor", this.favor);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.wanted = input.read("Wanted", net.minecraft.core.registries.BuiltInRegistries.BLOCK.byNameCodec()).orElse(null);
        this.favor = input.getIntOr("Favor", 0);
    }
}
