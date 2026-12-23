package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.PrimItems;
import org.jspecify.annotations.Nullable;

/**
 * O espírito do bosque: nasce da árvore mais próxima, com a casca e as folhas dela, e passa o dia plantando e adubando mudas.
 * Farinha de osso rende seiva maravilhosa; pegando fogo, vira um espírito de cinzas que ataca quem vê.
 */
public class GroveSprite extends PrimCreature {
    /** As cores da árvore, que só o cliente sabe ler das texturas. */
    public interface TreeColors {
        int bark(BlockState log);

        int core(BlockState log);

        int leaves(BlockState leaves, Level level, BlockPos pos);
    }

    public static @Nullable TreeColors colors;
    public static final int CINDER_LEAVES = 0xFFB16400, CINDER_BARK = 0xFF5A5650, CINDER_CORE = 0xFF66625E;
    private static final EntityDataAccessor<BlockState> LOG = SynchedEntityData.defineId(GroveSprite.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<BlockState> LEAVES = SynchedEntityData.defineId(GroveSprite.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<BlockPos> LEAVES_POS = SynchedEntityData.defineId(GroveSprite.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> CINDER = SynchedEntityData.defineId(GroveSprite.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BEGGING = SynchedEntityData.defineId(GroveSprite.class, EntityDataSerializers.BOOLEAN);
    private int saplings, saplingTimer = 1000;
    private int tintedFor = -1, bark = -1, core = -1, leaves = -1;

    public GroveSprite(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOG, Blocks.OAK_LOG.defaultBlockState());
        builder.define(LEAVES, Blocks.OAK_LEAVES.defaultBlockState());
        builder.define(LEAVES_POS, BlockPos.ZERO);
        builder.define(CINDER, false);
        builder.define(BEGGING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(3, new Tend(this));
        this.goalSelector.addGoal(4, new Beg(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return GroveSprite.this.isCinder() && super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
    }

    // ---------------------------------------------------------------- a árvore

    public BlockState log() {
        return this.entityData.get(LOG);
    }

    public BlockState leaves() {
        return this.entityData.get(LEAVES);
    }

    /** A muda das folhas dele. */
    public static Item saplingOf(BlockState leaves) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(leaves.getBlock());
        if (leaves.is(Blocks.MANGROVE_LEAVES)) return Items.MANGROVE_PROPAGULE;
        if (leaves.is(Blocks.AZALEA_LEAVES)) return Items.AZALEA;
        if (leaves.is(Blocks.FLOWERING_AZALEA_LEAVES)) return Items.FLOWERING_AZALEA;
        Item sapling = BuiltInRegistries.ITEM.getValue(id.withPath(path -> path.replace("_leaves", "_sapling")));
        // as folhas coloridas do álamo dividem a mesma muda
        if (sapling == Items.AIR) sapling = BuiltInRegistries.ITEM.getValue(id.withPath(path -> path.substring(path.indexOf('_') + 1).replace("_leaves", "_sapling")));
        return sapling == Items.AIR || sapling instanceof BlockItem block && block.getBlock() == leaves.getBlock() ? Items.OAK_SAPLING : sapling;
    }

    /** Procura a árvore mais próxima, a até dez blocos: um tronco com folhas em volta do topo. */
    void adoptTree(ServerLevelAccessor level) {
        for (BlockPos pos : BlockPos.withinManhattan(this.blockPosition(), 10)) {
            BlockState log = level.getBlockState(pos);
            if (!log.is(BlockTags.LOGS)) continue;
            BlockPos.MutableBlockPos top = pos.mutable();
            for (int i = 0; i < 24 && level.getBlockState(top).is(BlockTags.LOGS); i++) top.move(0, 1, 0);
            for (BlockPos near : BlockPos.withinManhattan(top, 2)) {
                BlockState leaves = level.getBlockState(near);
                if (!leaves.is(BlockTags.LEAVES)) continue;
                this.setTree(log, leaves, near.immutable());
                return;
            }
        }
    }

    public void setTree(BlockState log, BlockState leaves, BlockPos pos) {
        this.entityData.set(LOG, log);
        this.entityData.set(LEAVES, leaves);
        this.entityData.set(LEAVES_POS, pos);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        this.adoptTree(level);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(saplingOf(this.leaves())));
        this.setItemSlot(EquipmentSlot.OFFHAND, PrimItems.sapOf(this.log()));
        this.setDropChance(EquipmentSlot.MAINHAND, 1.0F);
        this.setDropChance(EquipmentSlot.OFFHAND, 1.0F);
        this.saplings = 1 + this.random.nextInt(4);
        this.saplingTimer = 1000 + this.random.nextInt(1000);
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    public int saplings() {
        return this.saplings;
    }

    // ---------------------------------------------------------------- brasa

    public boolean isCinder() {
        return this.entityData.get(CINDER);
    }

    /** Queimou: agora é de cinzas, com uma tocha na mão. */
    public void burnToCinder() {
        this.entityData.set(CINDER, true);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TORCH));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.isCinder()) this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY() + this.getBbHeight() + 0.2, this.getZ(), 0.0, 0.0, 0.0);
            return;
        }
        if (this.isOnFire() && !this.isCinder() && this.isAlive()) this.burnToCinder();
        if (this.isCinder() || --this.saplingTimer > 0) return;
        this.saplings++;
        this.saplingTimer = 1000 + this.random.nextInt(1000);
        this.puff(ParticleTypes.HAPPY_VILLAGER, 8);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isCinder() && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.IN_WALL))) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt && this.isCinder()) target.igniteForSeconds(8.0F);
        return hurt;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        int coal = this.isCinder() ? this.random.nextInt(5) : 0;
        if (coal > 0) this.spawnAtLocation(level, new ItemStack(Items.COAL, coal));
    }

    // ---------------------------------------------------------------- agrados

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isCinder() || stack.isEmpty()) return super.mobInteract(player, hand);
        boolean sapling = stack.is(this.getMainHandItem().getItem()), seeds = stack.is(Items.WHEAT_SEEDS), meal = stack.is(Items.BONE_MEAL) && this.saplings > 0;
        if (this.level().isClientSide()) return sapling || seeds || stack.is(Items.BONE_MEAL) ? InteractionResult.SUCCESS : super.mobInteract(player, hand);
        if (!sapling && !seeds && !meal) return super.mobInteract(player, hand);
        if (sapling) {
            this.setPersistenceRequired();
            this.saplings++;
            this.puff(ParticleTypes.HAPPY_VILLAGER, 8);
        } else if (seeds) {
            this.setHealth(this.getMaxHealth());
            this.puff(ParticleTypes.HEART, 8);
        } else {
            this.saplings--;
            this.puff(ParticleTypes.ENCHANTED_HIT, 8);
            this.spawnAtLocation((ServerLevel) this.level(), PrimItems.sapOf(this.log()).copyWithCount(1 + this.random.nextInt(4)), 1.0F);
        }
        stack.consume(1, player);
        this.cry(primSound("grove_sprite_thanks"), 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.isPersistenceRequired();
    }

    // ---------------------------------------------------------------- vozes

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    public float getVoicePitch() {
        return (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + (this.isCinder() ? 0.5F : 1.0F);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return primSound("grove_sprite_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GENERIC_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.GENERIC_DEATH;
    }

    // ---------------------------------------------------------------- gravação e desenho

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("Log", BlockState.CODEC, this.log());
        output.store("Leaves", BlockState.CODEC, this.leaves());
        output.store("LeavesPos", BlockPos.CODEC, this.entityData.get(LEAVES_POS));
        output.putInt("Saplings", this.saplings);
        output.putInt("SaplingTimer", this.saplingTimer);
        output.putBoolean("Cinder", this.isCinder());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setTree(input.read("Log", BlockState.CODEC).orElse(Blocks.OAK_LOG.defaultBlockState()), input.read("Leaves", BlockState.CODEC).orElse(Blocks.OAK_LEAVES.defaultBlockState()), input.read("LeavesPos", BlockPos.CODEC).orElse(BlockPos.ZERO));
        this.saplings = input.getIntOr("Saplings", 0);
        this.saplingTimer = input.getIntOr("SaplingTimer", 1000);
        this.entityData.set(CINDER, input.getBooleanOr("Cinder", false));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        int tree = this.log().hashCode() * 31 + this.leaves().hashCode();
        if (colors != null && this.tintedFor != tree) {
            this.tintedFor = tree;
            this.bark = colors.bark(this.log());
            this.core = colors.core(this.log());
            this.leaves = colors.leaves(this.leaves(), this.level(), this.entityData.get(LEAVES_POS));
        }
        look.danger = this.isCinder();
        look.texture = this.isCinder() ? "prim/grove_cinder" : "prim/grove_log";
        look.bark = this.isCinder() ? CINDER_BARK : this.bark;
        look.core = this.isCinder() ? CINDER_CORE : this.core;
        look.leaves = this.isCinder() ? CINDER_LEAVES : this.leaves;
        look.tint = look.bark;
        look.begging = this.entityData.get(BEGGING);
        look.item("rightHand", this.getMainHandItem());
    }

    /** Pede a muda da própria árvore ou farinha de osso, de braço estendido. */
    private static final class Beg extends TemptGoal {
        private final GroveSprite sprite;

        Beg(GroveSprite sprite) {
            super(sprite, 1.1, stack -> stack.is(Items.BONE_MEAL) || !sprite.getMainHandItem().isEmpty() && stack.is(sprite.getMainHandItem().getItem()), false);
            this.sprite = sprite;
        }

        @Override
        public boolean canUse() {
            return !this.sprite.isCinder() && super.canUse();
        }

        @Override
        public void start() {
            super.start();
            this.sprite.entityData.set(BEGGING, true);
        }

        @Override
        public void stop() {
            super.stop();
            this.sprite.entityData.set(BEGGING, false);
        }
    }

    /** Planta uma muda (se o jogo deixa as criaturas mexerem em blocos) ou aduba uma igual às dele. */
    private static final class Tend extends Goal {
        private final GroveSprite sprite;
        private @Nullable BlockPos spot;
        private boolean plant;
        private int wait, tries;

        Tend(GroveSprite sprite) {
            this.sprite = sprite;
            this.wait = 100 + sprite.random.nextInt(100);
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private @Nullable Block sapling() {
            return this.sprite.getMainHandItem().getItem() instanceof BlockItem item && !this.sprite.isCinder() ? item.getBlock() : null;
        }

        private boolean fits(ServerLevel level, BlockPos pos, Block sapling) {
            if (!this.plant) return level.getBlockState(pos).is(sapling) && level.isEmptyBlock(pos.above());
            return level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()) && sapling.defaultBlockState().canSurvive(level, pos);
        }

        @Override
        public boolean canUse() {
            if (--this.wait > 0 || !(this.sprite.level() instanceof ServerLevel level)) return false;
            this.wait = 20;
            Block sapling = this.sapling();
            if (sapling == null) return false;
            this.plant = this.sprite.saplings > 0 && level.getGameRules().get(GameRules.MOB_GRIEFING) && this.sprite.random.nextInt(2) == 0;
            // sorteia o lugar em vez de pegar o mais próximo, para o bosque se espalhar
            for (int i = 0; i < 40; i++) {
                BlockPos pos = this.sprite.blockPosition().offset(this.sprite.random.nextInt(33) - 16, this.sprite.random.nextInt(2) - 1, this.sprite.random.nextInt(33) - 16);
                if (!this.fits(level, pos, sapling)) continue;
                this.spot = pos;
                return true;
            }
            if (this.plant) return false;
            BlockPos at = this.sprite.blockPosition();
            double nearest = Double.MAX_VALUE;
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-16, -1, -16), at.offset(16, 0, 16))) {
                if (pos.distSqr(at) >= nearest || !this.fits(level, pos, sapling)) continue;
                nearest = pos.distSqr(at);
                this.spot = pos.immutable();
            }
            return this.spot != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.spot != null && this.tries < 400 && this.sprite.getTarget() == null && !this.sprite.isCinder();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.tries = 0;
        }

        @Override
        public void stop() {
            this.spot = null;
            this.sprite.getNavigation().stop();
        }

        @Override
        public void tick() {
            Block sapling = this.sapling();
            if (this.spot == null || sapling == null || !(this.sprite.level() instanceof ServerLevel level)) {
                this.spot = null;
                return;
            }
            this.sprite.getLookControl().setLookAt(this.spot.getX() + 0.5, this.spot.getY(), this.spot.getZ() + 0.5);
            if (this.tries++ % 20 == 0) this.sprite.getNavigation().moveTo(this.spot.getX() + 0.5, this.spot.getY(), this.spot.getZ() + 0.5, 0.7);
            if (this.sprite.distanceToSqr(this.spot.getX() + 0.5, this.spot.getY(), this.spot.getZ() + 0.5) >= 12.0) return;
            if (this.fits(level, this.spot, sapling)) {
                if (this.plant) {
                    level.setBlockAndUpdate(this.spot, sapling.defaultBlockState());
                    level.playSound(null, this.spot, SoundEvents.GRASS.placeSound().orElseThrow().value(), SoundSource.BLOCKS, 1.0F, 1.0F);
                    this.sprite.saplings--;
                } else {
                    BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, this.spot);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.spot.getX() + 0.5, this.spot.getY() + 0.5, this.spot.getZ() + 0.5, 10, 0.4, 0.3, 0.4, 0.0);
                }
            }
            this.wait = this.plant ? 300 + this.sprite.random.nextInt(300) : 200 + this.sprite.random.nextInt(200);
            this.spot = null;
        }
    }
}
