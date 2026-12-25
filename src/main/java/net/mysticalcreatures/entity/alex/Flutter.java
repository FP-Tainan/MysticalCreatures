package net.mysticalcreatures.entity.alex;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O flutter: a florzinha das cavernas exuberantes que voa aos solavancos, batendo as pétalas. Só gosta de quem lhe dá flores diferentes.
 * Domado, luta de longe, com bolas de pólen que perseguem o alvo, e num vaso fica bem mais resistente e cabe no inventário.
 */
public final class Flutter extends AlexCreature {
    private static final int POTTED = MARK, SHAKES = MARK << 1;
    /** Quantas flores diferentes sempre bastam, e a partir de quantas ele já pode se afeiçoar. */
    public static final int SURE = 7, MAYBE = 4;
    private static final double POT_ARMOR = 16.0, POT_SPEED = 0.18, SPEED = 0.21;
    private static final double NEAR = 5.0, FAR = 10.0;
    private final List<String> eaten = new ArrayList<>();
    private int beat, aloft, shake, aiming, wait, path;
    private @Nullable Vec3 goal;

    public Flutter(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return pos.getY() <= 64 && !level.canSeeSky(pos) && level.getBlockState(pos.below()).is(blocks("flutter_spawns"));
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new Mate(this, 1.0));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !Flutter.this.isFlying() && !Flutter.this.isStaying() && Flutter.this.getTarget() == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 15.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new PetGoals.OwnerHurtBy(this));
        this.targetSelector.addGoal(2, new PetGoals.OwnerHurt(this));
    }

    public boolean isPotted() {
        return this.marked(POTTED);
    }

    public boolean isShaking() {
        return this.marked(SHAKES);
    }

    public void pot(boolean on) {
        this.mark(POTTED, on);
        this.getAttribute(Attributes.ARMOR).setBaseValue(on ? POT_ARMOR : 0.0);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(on ? POT_SPEED : SPEED);
    }

    // ---------------------------------------------------------------- na mão

    private static String name(ItemStack flower) {
        return BuiltInRegistries.ITEM.getKey(flower.getItem()).toString();
    }

    private boolean isNew(ItemStack stack) {
        return stack.is(BlockItemTags.SMALL_FLOWERS.item()) && !this.eaten.contains(name(stack));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(BlockItemTags.SMALL_FLOWERS.item())) {
            if (this.isTame() && this.getHealth() >= this.getMaxHealth()) return InteractionResult.PASS;
            if (this.level() instanceof ServerLevel level) this.taste(level, player, stack);
            return InteractionResult.SUCCESS;
        }
        if (!this.isOwnedBy(player)) return super.mobInteract(player, hand);
        if (stack.is(Items.BONE_MEAL)) {
            if (!this.isBaby() && !this.canCourt()) return InteractionResult.PASS;
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 0.0F);
                if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
                else this.fallInLove(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.FLOWER_POT) && !this.isPotted()) {
            if (!this.level().isClientSide()) {
                this.pot(true);
                stack.consume(1, player);
                this.playSound(SoundEvents.DECORATED_POT.placeSound().orElseThrow().value(), 1.0F, 1.2F);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.SHEARS) && this.isPotted()) {
            if (this.level() instanceof ServerLevel level) {
                this.pot(false);
                this.spawnAtLocation(level, new ItemStack(Items.FLOWER_POT));
                stack.hurtAndBreak(1, player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel level) {
            if (this.isPotted() && player.isSecondaryUseActive()) {
                player.getInventory().placeItemBackInInventory(this.inItsPot(level), Prediction.SERVER_ONLY);
                this.playSound(SoundEvents.ITEM_PICKUP, 0.4F, 1.4F);
                this.discard();
            } else {
                this.nextOrder(player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** A mesma flor duas vezes ele não quer: balança a cabeça. Domado, qualquer uma o cura. */
    private void taste(ServerLevel level, Player player, ItemStack flower) {
        if (this.isTame()) {
            this.munch(player, flower, 5.0F);
            return;
        }
        if (!this.isNew(flower)) {
            this.voice("flutter_no", 1.0F, 1.0F);
            this.shake = 20;
            this.mark(SHAKES, true);
            return;
        }
        this.eaten.add(name(flower));
        this.munch(player, flower, 0.0F);
        this.voice("flutter_yes", 1.0F, 1.0F);
        if (this.eaten.size() < SURE && (this.eaten.size() < MAYBE || this.random.nextInt(3) != 0)) {
            this.cloud(level, ParticleTypes.SMOKE, 7);
            return;
        }
        this.tame(player);
        this.command(ESCORT);
        this.hearts(level, 7);
    }

    // ---------------------------------------------------------------- no vaso

    private ItemStack inItsPot(ServerLevel level) {
        ItemStack stack = new ItemStack(AlexItems.POTTED_FLUTTER);
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        this.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        for (String key : List.of("UUID", "Pos", "Motion", "Rotation", "OnGround", "fall_distance", "Leash", "Passengers")) tag.remove(key);
        stack.set(DataComponents.BUCKET_ENTITY_DATA, CustomData.of(tag));
        if (this.hasCustomName()) stack.set(DataComponents.CUSTOM_NAME, this.getCustomName());
        return stack;
    }

    /** O vaso posto no chão: sai dele o mesmo que entrou, ou um novo, já de quem o pôs. */
    public static @Nullable Flutter unpack(ServerLevel level, ItemStack stack, Vec3 at, float yaw, @Nullable Player player) {
        if (!(Kind.byId("flutter").type().create(level, EntitySpawnReason.BUCKET) instanceof Flutter flutter)) return null;
        CompoundTag tag = stack.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).copyTag();
        if (!tag.isEmpty()) flutter.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        else if (player != null) flutter.tame(player);
        flutter.pot(true);
        flutter.setPersistenceRequired();
        if (stack.has(DataComponents.CUSTOM_NAME)) flutter.setCustomName(stack.get(DataComponents.CUSTOM_NAME));
        flutter.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        flutter.yHeadRot = flutter.yBodyRot = yaw;
        return level.addFreshEntity(flutter) ? flutter : null;
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        if (this.isPotted()) this.spawnAtLocation(level, new ItemStack(Items.FLOWER_POT));
        this.pot(false);
    }

    /** As azaleias em volta do casal florescem. */
    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        super.bear(level, partner);
        for (BlockPos pos : BlockPos.betweenClosed(this.blockPosition().offset(-3, -2, -3), this.blockPosition().offset(3, 3, 3))) {
            BlockState state = level.getBlockState(pos);
            BlockState bloom = state.is(Blocks.AZALEA) ? Blocks.FLOWERING_AZALEA.defaultBlockState() : state.is(Blocks.AZALEA_LEAVES) ? Blocks.FLOWERING_AZALEA_LEAVES.withPropertiesOf(state) : null;
            if (bloom == null) continue;
            level.setBlockAndUpdate(pos, bloom);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.4, 0.4, 0.4, 0.0);
        }
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected boolean floats() {
        return this.isFlying();
    }

    @Override
    protected double drag() {
        return 0.88;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.shake > 0 && --this.shake == 0) this.mark(SHAKES, false);
        if (this.wait > 0) this.wait--;
        LivingEntity target = this.getTarget(), owner = this.getOwner();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.isStaying()) {
            this.setTarget(null);
            this.navigation.stop();
            this.land();
            return;
        }
        if (target != null) this.fight(level, target);
        else {
            this.aiming = 0;
            this.mark(FLAG, false);
            if (this.isEscorting() && owner != null && this.distanceToSqr(owner) > 64.0) this.escort(owner);
            else if (this.isInLove() && this.matePlace() != null) this.walkOrLand(this.matePlace());
            else if (this.fancies() instanceof Player giver) this.walkOrLand(giver.position());
            else this.wander();
        }
        this.flap();
    }

    /** As pétalas fecham de uma vez, e é só aí que ele ganha impulso; entre uma batida e outra, vai caindo. */
    private void flap() {
        if (!this.isFlying()) {
            this.aloft = 0;
            this.mark(ACTIVE, false);
            return;
        }
        this.aloft++;
        this.navigation.stop();
        if (this.beat <= 0) {
            this.beat = 9 + this.random.nextInt(6);
            this.voice("flutter_flap", 0.8F, 1.3F + this.random.nextFloat() * 0.4F);
            Vec3 way = this.goal == null ? new Vec3(0.0, 1.0, 0.0) : this.goal.subtract(this.position());
            double far = way.length();
            if (far > 0.1) {
                this.setDeltaMovement(this.getDeltaMovement().add(way.scale(Math.min(0.62, far * 0.2) / far)).add(0.0, 0.1, 0.0));
                this.steer(way.x, way.z, 60.0F);
            }
        } else {
            this.beat--;
        }
        // aberto enquanto sobe, fechado enquanto cai
        this.mark(ACTIVE, this.beat > 6);
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.012, 0.0));
        if (this.horizontalCollision) this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.05, 0.0));
    }

    private void takeOff(Vec3 to) {
        this.goal = to;
        if (this.isFlying()) return;
        this.beat = 0;
        this.setFlying(true);
    }

    private void land() {
        if (!this.isFlying()) return;
        this.goal = new Vec3(this.getX(), this.ground(this.position()), this.getZ());
        if (this.onGround() || this.isInWater()) this.setFlying(false);
        else this.flap();
    }

    private void wander() {
        if (this.isFlying()) {
            boolean tired = this.aloft > 160;
            if (tired && this.onGround()) {
                this.setFlying(false);
                return;
            }
            if (this.goal == null || this.goal.distanceToSqr(this.position()) < 1.5 || this.horizontalCollision || this.aloft % 60 == 0) {
                this.goal = this.elsewhere(3.0, 9.0, tired ? 0.0 : 2.0, tired ? 0.2 : 5.0);
            }
        } else if (this.isInWater() || this.random.nextInt(120) == 0) {
            Vec3 there = this.elsewhere(3.0, 9.0, 2.0, 5.0);
            if (there != null) this.takeOff(there);
        }
    }

    /** Quem está por perto com uma flor que ele ainda não provou. */
    private @Nullable Player fancies() {
        if (this.isTame() || this.isShaking()) return null;
        return this.level().getNearestPlayer(this.getX(), this.getY(), this.getZ(), 10.0, other -> other instanceof Player player && !player.isSpectator() && (this.isNew(player.getMainHandItem()) || this.isNew(player.getOffhandItem())));
    }

    private void walkOrLand(Vec3 to) {
        if (this.isFlying()) {
            this.goal = to;
            if (this.onGround()) this.setFlying(false);
            return;
        }
        if (--this.path > 0) return;
        this.path = 8;
        if (this.distanceToSqr(to) < 4.0) this.navigation.stop();
        else this.navigation.moveTo(to.x, to.y, to.z, 1.1);
    }

    private void escort(LivingEntity owner) {
        if (this.distanceToSqr(owner) > 400.0) {
            this.tryToTeleportToOwner();
            return;
        }
        this.takeOff(owner.position().add(0.0, owner.getBbHeight() + 0.5, 0.0));
    }

    /** Fica à distância, girando sobre si mesmo antes de cada bola de pólen. */
    private void fight(ServerLevel level, LivingEntity target) {
        double far = this.distanceTo(target);
        if (!this.isFlying() || this.goal == null || this.beat == 0) {
            Vec3 away = this.position().subtract(target.position()).horizontal();
            away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            if (far < NEAR) this.takeOff(this.position().add(away.scale(4.0)).add(0.0, 1.5, 0.0));
            else if (far > FAR) this.takeOff(target.position().add(away.scale(7.0)).add(0.0, 3.0, 0.0));
            else this.takeOff(new Vec3(this.getX(), target.getY() + 3.0, this.getZ()));
        }
        if (this.aiming > 0) {
            if (--this.aiming > 0) return;
            this.mark(FLAG, false);
            Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.7, 0.0);
            Vec3 way = target.position().add(0.0, target.getBbHeight() * 0.33, 0.0).subtract(from);
            AlexShot.shoot(level, AlexShot.Flavor.POLLEN, this, from, way.add(0.0, way.horizontalDistance() * 0.2, 0.0), 0.5, target);
            this.playSound(SoundEvents.LLAMA_SPIT, 0.6F, 1.4F);
            this.wait = 10 + this.random.nextInt(10);
        } else if (this.wait == 0 && far < 24.0 && this.hasLineOfSight(target)) {
            this.aiming = 5;
            this.mark(FLAG, true);
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.FLY, this.isFlying(), 1.0F, 5.0F);
        this.leans.toward(Lean.CLUTCH, this.marked(ACTIVE), 1.0F, 5.0F);
        this.leans.toward(Lean.SNAP, this.marked(FLAG), 1.0F, 5.0F);
        this.leans.toward(Lean.SIT, this.isStaying(), 1.0F, 5.0F);
        float far = (float) Mth.length(this.getX() - this.xo, this.getZ() - this.zo);
        this.pitchBefore = this.pitch;
        float wanted = this.isFlying() ? this.marked(FLAG) ? -60.0F : -Math.min(80.0F, far * 200.0F) : 0.0F;
        this.pitch += (wanted - this.pitch) * 0.2F;
    }

    private float pitch, pitchBefore;

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.form = this.isPotted() ? 1 : 0;
        look.alex.dip = Mth.lerp(partialTick, this.pitchBefore, this.pitch);
        look.alex.other = this.isShaking();
    }

    public int flowersEaten() {
        return this.eaten.size();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Potted", this.isPotted());
        ValueOutput.TypedOutputList<String> list = output.list("FlowersEaten", com.mojang.serialization.Codec.STRING);
        this.eaten.forEach(list::add);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.pot(input.getBooleanOr("Potted", false));
        this.eaten.clear();
        input.listOrEmpty("FlowersEaten", com.mojang.serialization.Codec.STRING).forEach(this.eaten::add);
    }
}
