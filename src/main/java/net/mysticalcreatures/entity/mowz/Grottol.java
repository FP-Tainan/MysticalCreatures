package net.mysticalcreatures.entity.mowz;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.WildItems;
import org.jspecify.annotations.Nullable;

/**
 * O Grutáceo: um caranguejo de cristal do fundo das cavernas que só quer sumir dali. Só picareta de minério de diamante o quebra, e de
 * um golpe só; ele corre, cava um buraco ou foge num carrinho de mina.
 */
public class Grottol extends MowzieCreature {
    /** Onde ele consegue se enterrar. */
    public static final TagKey<Block> DIGGABLE = TagKey.create(Registries.BLOCK, MysticalCreatures.id("can_grottol_dig"));
    private static final double RAIL_SPEED = 2.7;
    /** Há quanto tempo foge, e quanto falta para esquecer. */
    private int fleeing, calm = 50;
    private int clink, riding;
    private Blow blow = Blow.NORMAL;

    /** Com o que ele foi morto decide o saque. */
    private enum Blow { NORMAL, PICKAXE, FORTUNE }

    public Grottol(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, 3.0F);
        this.setPathfindingMalus(PathType.WATER_BORDER, 3.0F);
        for (PathType danger : new PathType[] {PathType.LAVA, PathType.FIRE_IN_NEIGHBOR, PathType.FIRE, PathType.DAMAGING_IN_NEIGHBOR, PathType.DAMAGING}) this.setPathfindingMalus(danger, 1.0F);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.15);
        this.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY).setBaseValue(0.5);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(BlockTags.BASE_STONE_OVERWORLD) && level.getEntitiesOfClass(Grottol.class, new AABB(pos).inflate(20.0)).isEmpty();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(1, new CatchMinecart(this));
        this.goalSelector.addGoal(2, new Flee(this));
        this.goalSelector.addGoal(3, new FloatGoal(this));
        this.goalSelector.addGoal(4, new RandomStrollGoal(this, 0.3));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.GROTTOL_DIE;
    }

    @Override
    protected MowzAnim hurtAnim() {
        return MowzAnim.GROTTOL_HURT;
    }

    /** Perto da ardósia profunda ele é feito dela. */
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, group);
        this.setVariant(this.getY() < 8.0 && reason != EntitySpawnReason.MOB_SUMMONED ? 1 : 0);
        return data;
    }

    // ---------------------------------------------------------------- a fuga

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.calm < 50) this.calm++;
        else this.fleeing = 0;
        if (this.clink > 0) this.clink--;
        if (this.idle() && this.fleeing >= 55 && this.canDig()) this.animate(MowzAnim.GROTTOL_BURROW);
        else if (this.idle() && !this.isPassenger() && this.random.nextInt(180) == 0) this.animate(MowzAnim.GROTTOL_IDLE);
        if (this.getVehicle() instanceof Minecart cart) this.drive(level, cart);
    }

    /** No trilho, o carrinho dispara; fora dele, ou parado, o passageiro salta. */
    private void drive(ServerLevel level, Minecart cart) {
        BlockPos at = cart.blockPosition(), below = at;
        while (level.getBlockState(below).isAir() && below.getY() > level.getMinY()) below = below.below();
        boolean rail = level.getBlockState(at).is(BlockTags.RAILS) || level.getBlockState(below).is(BlockTags.RAILS);
        boolean loose = !cart.onGround() || level.getBlockState(at.below()).isAir() || level.getBlockState(at).isAir();
        if (loose || rail && (this.riding <= 3 || cart.getDeltaMovement().length() >= 0.001)) {
            if (!rail) return;
            Vec3 way = cart.getDeltaMovement().length() < 0.001 ? cart.getForward() : cart.getDeltaMovement().normalize();
            cart.setDeltaMovement(way.scale(RAIL_SPEED));
            this.riding++;
        } else {
            cart.ejectPassengers();
            this.riding = 0;
        }
    }

    private boolean canDig() {
        return this.level().getBlockState(this.blockPosition().below()).is(DIGGABLE);
    }

    public boolean isFleeing() {
        return this.fleeing > 0;
    }

    /** No carrinho ele só segura firme. */
    @Override
    public boolean isEffectiveAi() {
        return super.isEffectiveAi() && !(this.getVehicle() instanceof Minecart);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim == MowzAnim.GROTTOL_IDLE && (tick == 28 || tick == 33)) this.playSound(SoundEvents.STONE.stepSound().orElseThrow().value(), 0.5F, 1.4F);
        if (anim == MowzAnim.GROTTOL_BURROW && tick % 4 == 3) {
            this.sound("grottol.burrow", 1.0F, 0.8F + this.random.nextFloat() * 0.4F);
            BlockState below = level.getBlockState(this.blockPosition().below());
            Vec3 at = this.ahead(0.5, 0.0, 0.05);
            if (below.is(DIGGABLE)) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), at.x, at.y, at.z, 8, 0.25, 0.025, 0.25, 0.1);
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        if (anim == MowzAnim.GROTTOL_BURROW) this.discard();
    }

    @Override
    protected void tickShow() {
        if (this.isAlive() && this.random.nextInt(15) == 0) {
            this.level().addParticle(Puff.of(Puff.Sprite.SPARKLE, 0xFFFFFF, 0.4, 0.4, 13).fade(Puff.Fade.PULSE), this.getX() + this.random.nextFloat() - 0.5, this.getY() + 0.5 + 0.6 * this.random.nextFloat(),
                    this.getZ() + this.random.nextFloat() - 0.5, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && this.tickCount % 6 == 0 && !this.isPassenger() && Math.hypot(this.getX() - this.xo, this.getZ() - this.zo) > 0.05) this.sound("grottol.step", 1.0F, 1.8F);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}

    // ---------------------------------------------------------------- a casca

    private static int level(Player player, ResourceKey<Enchantment> enchantment) {
        return EnchantmentHelper.getItemEnchantmentLevel(player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), player.getMainHandItem());
    }

    /** Toque suave o leva inteiro. */
    @Override
    public boolean skipAttackInteraction(Entity source) {
        if (!(source instanceof Player player) || level(player, Enchantments.SILK_TOUCH) <= 0) return super.skipAttackInteraction(source);
        if (this.level() instanceof ServerLevel level && this.isAlive()) {
            this.spawnAtLocation(level, this.captured());
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.STONE.breakSound().orElseThrow().value(), this.getSoundSource(), 1.0F, 0.8F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), this.getX(), this.getY(0.5), this.getZ(), 32, this.getBbWidth() / 4.0F, this.getBbHeight() / 4.0F, this.getBbWidth() / 4.0F, 0.05);
            this.discard();
        }
        return true;
    }

    /** O item que o guarda do jeito que está: a cor, a vida e o nome. */
    public ItemStack captured() {
        ItemStack stack = new ItemStack(WildItems.CAPTURED_GROTTOL);
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, this.registryAccess());
        this.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        for (String key : List.of("Pos", "Motion", "Rotation", "UUID", "OnGround", "fall_distance", "DeathTime", "HurtTime")) tag.remove(key);
        stack.set(net.minecraft.core.component.DataComponents.ENTITY_DATA, TypedEntityData.of(this.getType(), tag));
        return stack;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity attacker = source.getEntity();
        if (!(attacker instanceof Player player) || source.is(DamageTypeTags.IS_PROJECTILE)) return !(attacker instanceof Mob) && super.hurtServer(level, source, damage);
        if (!player.getMainHandItem().isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState())) {
            if (this.clink == 0) this.sound("grottol.undamaged", 0.4F, 2.0F);
            this.clink = 5;
            return false;
        }
        this.blow = level(player, Enchantments.FORTUNE) > 0 ? Blow.FORTUNE : Blow.PICKAXE;
        return super.hurtServer(level, source, this.getHealth());
    }

    @Override
    protected @Nullable String lootName() {
        return switch (this.blow) {
            case NORMAL -> "";
            case PICKAXE -> null;
            case FORTUNE -> "grottol_fortune";
        };
    }

    @Override
    public void die(DamageSource source) {
        if (!this.level().isClientSide() && !this.isDeadOrDying()) this.sound("grottol.die", 1.0F, 1.3F);
        super.die(source);
        if (this.isDeadOrDying() && this.deathTime == 0) this.stopRiding();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return mowzSound("grottol.die");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    public int getMaxFallDistance() {
        return 256;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return 1;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected float getWaterSlowDown() {
        return 1.0F;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    // ---------------------------------------------------------------- vontades

    /** Foge de jogador a até 16 blocos; encurralado, cava. */
    private static final class Flee extends Goal {
        private final Grottol self;
        private @Nullable Player from;
        private @Nullable Path path;
        private int cornered;

        Flee(Grottol self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            List<Player> near = this.self.level().getEntitiesOfClass(Player.class, this.self.getBoundingBox().inflate(16.0, 3.0, 16.0),
                    player -> EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player) && player.isAlive() && this.self.getSensing().hasLineOfSight(player) && !this.self.isAlliedTo(player));
            if (near.isEmpty()) {
                this.cornered = 0;
                return false;
            }
            this.from = near.getFirst();
            for (int i = 0; i < 10; i++) {
                Vec3 to = DefaultRandomPos.getPosAway(this.self, 12, 7, this.from.position());
                if (to == null || this.from.distanceToSqr(to) < this.from.distanceToSqr(this.self)) continue;
                this.path = this.self.getNavigation().createPath(BlockPos.containing(to), 0);
                if (this.path != null) return true;
            }
            if (this.cornered < 4) this.cornered++;
            else if (this.self.idle()) this.self.animate(MowzAnim.GROTTOL_BURROW);
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.self.getNavigation().isDone();
        }

        @Override
        public void start() {
            this.self.getNavigation().moveTo(this.path, 0.5);
        }

        @Override
        public void tick() {
            this.self.getNavigation().setSpeedModifier(this.from != null && this.self.distanceToSqr(this.from) < 49.0 ? 0.7 : 0.5);
            this.self.fleeing++;
        }

        @Override
        public void stop() {
            this.from = null;
            this.self.calm = 0;
            this.cornered = 0;
        }
    }

    /** Em fuga, um carrinho vazio no trilho é a saída. */
    private static final class CatchMinecart extends Goal {
        private final Grottol self;
        private @Nullable Minecart cart;
        private int time;

        CatchMinecart(Grottol self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
        }

        private static boolean free(@Nullable Minecart cart) {
            return cart != null && cart.isAlive() && !cart.isVehicle() && cart.level().getBlockState(cart.blockPosition()).is(BlockTags.RAILS);
        }

        @Override
        public boolean canUse() {
            if (this.self.fleeing <= 1) return false;
            this.cart = this.self.level().getEntitiesOfClass(Minecart.class, this.self.getBoundingBox().inflate(8.0, 4.0, 8.0), CatchMinecart::free).stream()
                    .min(Comparator.comparingDouble(this.self::distanceToSqr)).orElse(null);
            return this.cart != null;
        }

        @Override
        public boolean canContinueToUse() {
            return free(this.cart) && this.time < 1200 && !this.self.isPassenger();
        }

        @Override
        public void start() {
            this.time = 0;
            this.self.getNavigation().moveTo(this.cart, 0.5);
        }

        @Override
        public void stop() {
            this.self.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (this.self.distanceToSqr(this.cart) > 2.1025) {
                this.self.getLookControl().setLookAt(this.cart, 10.0F, this.self.getMaxHeadXRot());
                if (++this.time % 40 == 0) this.self.getNavigation().moveTo(this.cart, 0.5);
                return;
            }
            this.self.startRiding(this.cart, true, true);
            if (this.cart.getHurtTime() == 0) {
                // ele cai com força dentro do carrinho
                this.cart.setHurtDir(-this.cart.getHurtDir());
                this.cart.setHurtTime(10);
                this.cart.setDamage(50.0F);
            }
        }
    }
}
