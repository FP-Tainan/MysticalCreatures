package net.mysticalcreatures.entity.small;

import java.util.EnumSet;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.PetGoals;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.SmallItems;
import org.jspecify.annotations.Nullable;

/**
 * O sporeling, um cogumelo que anda. Os da superfície acenam, viram amigos com farinha de osso e tiram a maldição do que largam perto
 * deles; os do Nether mordem, uns sempre e outros só se provocados. O amigo cabe na mochila do dono.
 */
public final class Sporeling extends SmallCreature {
    /** Na ordem das texturas. */
    public enum Skin {
        RED, BROWN, RED_NETHER, BROWN_NETHER, WARPED, CRIMSON;

        public boolean isFriendly() {
            return this == RED || this == BROWN;
        }

        public boolean isHostile() {
            return this == RED_NETHER || this == BROWN_NETHER;
        }
    }

    private static final int STUDY = 54;
    private int bite, sat, stood = 100;

    public Sporeling(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Agachado, clicar em qualquer bloco põe o sporeling no chão. */
    static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!player.isSecondaryUseActive() || !(player.getFirstPassenger() instanceof Sporeling sporeling)) return InteractionResult.PASS;
            if (!level.isClientSide()) sporeling.stopRiding();
            return InteractionResult.SUCCESS;
        });
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return level.getBiome(pos).is(BiomeTags.IS_NETHER) ? level.getDifficulty() != Difficulty.PEACEFUL : level.getRawBrightness(pos, 0) > 8;
    }

    public Skin skin() {
        return Skin.values()[Math.floorMod(this.getVariant(), Skin.values().length)];
    }

    public void setSkin(Skin skin) {
        this.setVariant(skin.ordinal());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        Holder<Biome> biome = level.getBiome(this.blockPosition());
        boolean red = this.random.nextBoolean();
        this.setSkin(biome.is(Biomes.CRIMSON_FOREST) ? Skin.CRIMSON : biome.is(Biomes.WARPED_FOREST) ? Skin.WARPED : biome.is(BiomeTags.IS_NETHER) ? red ? Skin.RED_NETHER : Skin.BROWN_NETHER : red ? Skin.RED : Skin.BROWN);
        return data;
    }

    @Override
    public boolean fireImmune() {
        return !this.skin().isFriendly() || super.fireImmune();
    }

    // ---------------------------------------------------------------- objetivos

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PetGoals.Sit(this));
        this.goalSelector.addGoal(2, new PanicGoal(this, 1.5) {
            @Override
            public boolean canUse() {
                return Sporeling.this.skin().isFriendly() && super.canUse();
            }
        });
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.4, true) {
            @Override
            public boolean canUse() {
                return !Sporeling.this.skin().isFriendly() && super.canUse();
            }
        });
        this.goalSelector.addGoal(3, new Study());
        this.goalSelector.addGoal(4, new TemptGoal(this, 1.2, stack -> stack.is(Items.BONE_MEAL), false) {
            @Override
            public boolean canUse() {
                return Sporeling.this.skin().isFriendly() && !Sporeling.this.isTame() && super.canUse();
            }
        });
        this.goalSelector.addGoal(5, new PetGoals.Follow(this, 1.3, 8.0F, 3.0F));
        this.goalSelector.addGoal(6, new Wave());
        this.goalSelector.addGoal(7, new RandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !Sporeling.this.skin().isFriendly() && super.canUse();
            }
        }.setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (other, level) -> this.skin().isHostile() && huntable(other)));
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Sporeling || super.considersEntityAsAlly(other);
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.SPORELING_WAVE || anim == MowzAnim.SPORELING_CONVERT;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.bite > 0) return false;
        this.bite = 7;
        this.animate(MowzAnim.SPORELING_BITE);
        this.say("sporeling_bite", 1.0F, 1.0F);
        return super.doHurtTarget(level, target);
    }

    /** Fica acenando para o jogador que chega perto. */
    private final class Wave extends Goal {
        private @Nullable Player who;

        Wave() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Sporeling self = Sporeling.this;
            if (!self.skin().isFriendly() || self.isStaying() || self.isPassenger() || !self.idle() || self.random.nextInt(80) != 0) return false;
            this.who = self.level().getNearestPlayer(self, 8.0);
            return this.who != null && !this.who.isSpectator() && self.hasLineOfSight(this.who);
        }

        @Override
        public boolean canContinueToUse() {
            return this.who != null && this.who.isAlive() && Sporeling.this.anim() == MowzAnim.SPORELING_WAVE;
        }

        @Override
        public void start() {
            Sporeling.this.navigation.stop();
            Sporeling.this.animate(MowzAnim.SPORELING_WAVE);
        }

        @Override
        public void tick() {
            if (this.who != null) Sporeling.this.face(this.who, 30.0F);
        }
    }

    /** O que ele sabe consertar: a terra vira micélio, e o item amaldiçoado perde a maldição e um tanto da durabilidade. */
    private static boolean interests(ItemStack stack) {
        return stack.is(Items.DIRT) || cursed(stack);
    }

    private static boolean cursed(ItemStack stack) {
        return stack.getEnchantments().keySet().stream().anyMatch(enchantment -> enchantment.is(EnchantmentTags.CURSE));
    }

    private final class Study extends Goal {
        private @Nullable ItemEntity thing;
        private int wait;

        Study() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Sporeling self = Sporeling.this;
            if (!self.skin().isFriendly() || self.isStaying() || self.isPassenger() || !self.getMainHandItem().isEmpty() || --this.wait > 0) return false;
            this.wait = 10;
            this.thing = self.level().getEntitiesOfClass(ItemEntity.class, self.getBoundingBox().inflate(8.0), item -> item.isAlive() && item.onGround() && interests(item.getItem())).stream()
                    .min(java.util.Comparator.comparingDouble(self::distanceToSqr)).orElse(null);
            return this.thing != null;
        }

        @Override
        public boolean canContinueToUse() {
            return Sporeling.this.anim() == MowzAnim.SPORELING_CONVERT || Sporeling.this.getMainHandItem().isEmpty() && this.thing != null && this.thing.isAlive() && !Sporeling.this.isStaying();
        }

        @Override
        public void tick() {
            Sporeling self = Sporeling.this;
            if (self.anim() == MowzAnim.SPORELING_CONVERT || this.thing == null) return;
            if (self.distanceToSqr(this.thing) > 2.0) {
                if (self.navigation.isDone() || self.tickCount % 10 < 2) self.navigation.moveTo(this.thing, 0, 1.2);
                return;
            }
            self.navigation.stop();
            self.face(this.thing, 360.0F);
            ItemStack left = this.thing.getItem().copy();
            self.setItemSlot(EquipmentSlot.MAINHAND, left.split(1));
            if (left.isEmpty()) this.thing.discard();
            else this.thing.setItem(left);
            this.thing = null;
            this.wait = 20;
            self.animate(MowzAnim.SPORELING_CONVERT);
        }
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim != MowzAnim.SPORELING_CONVERT) return;
        ItemStack held = this.getMainHandItem();
        if (held.isEmpty()) return;
        if (tick % 3 == 0) level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, held.getItem()), this.getX(), this.getY(0.6), this.getZ(), 2, 0.2, 0.1, 0.2, 0.03);
        if (tick < STUDY) return;
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.spawnAtLocation(level, held.is(Items.DIRT) ? new ItemStack(Items.MYCELIUM) : this.cleanse(level, held));
    }

    /** Tira uma maldição só; o preço é até metade da durabilidade, sem passar de nove décimos do desgaste. */
    private ItemStack cleanse(ServerLevel level, ItemStack held) {
        ItemStack clean = held.copy();
        EnchantmentHelper.updateEnchantments(clean, enchantments -> {
            boolean[] done = {false};
            enchantments.removeIf(enchantment -> !done[0] && enchantment.is(EnchantmentTags.CURSE) && (done[0] = true));
        });
        if (clean.isDamageableItem()) {
            int worn = (int) (this.random.nextFloat() * 0.5F * clean.getMaxDamage()) + clean.getDamageValue();
            clean.setDamageValue(Math.max(clean.getDamageValue(), Math.min(worn, (int) (clean.getMaxDamage() * 0.9F))));
        }
        ExperienceOrb.award(level, this.position(), 1 + this.random.nextInt(16));
        return clean;
    }

    /** O que está examinando cai se ele morrer. */
    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        ItemStack held = this.getMainHandItem();
        if (!held.isEmpty()) this.spawnAtLocation(level, held.copy());
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isTame()) {
            if (!this.skin().isFriendly() || !stack.is(Items.BONE_MEAL)) return super.mobInteract(player, hand);
            if (this.level() instanceof ServerLevel level) {
                stack.consume(1, player);
                if (this.random.nextInt(3) == 0) {
                    this.tame(player);
                    this.command(SIT);
                    this.hearts(level, 7);
                } else {
                    this.cloud(level, ParticleTypes.SMOKE, 7);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if ((stack.is(Items.RED_MUSHROOM) || stack.is(Items.BROWN_MUSHROOM)) && this.getHealth() < this.getMaxHealth()) {
            if (!this.level().isClientSide()) this.munch(player, stack, 2.0F);
            return InteractionResult.SUCCESS;
        }
        if (!this.isOwnedBy(player) || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (!this.level().isClientSide()) {
            if (player.isSecondaryUseActive() && player.getPassengers().isEmpty() && wearsBackpack(player)) this.climb(player);
            else {
                this.command(this.isStaying() ? ESCORT : SIT);
                this.tell(player, "pet.command." + this.petMode(), this.getDisplayName());
            }
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- na mochila

    public static boolean wearsBackpack(Player player) {
        return player.getItemBySlot(EquipmentSlot.CHEST).is(SmallItems.SPORELING_BACKPACK);
    }

    /** Sobe nas costas do dono; é preciso contar a ele, que o jogo só conta aos outros. */
    public void climb(Player player) {
        this.command(ESCORT);
        this.setInSittingPose(false);
        if (this.startRiding(player, true, true) && player instanceof ServerPlayer server) server.connection.send(new ClientboundSetPassengersPacket(server));
    }

    @Override
    public void stopRiding() {
        Entity carrier = this.getVehicle();
        super.stopRiding();
        if (!(carrier instanceof ServerPlayer player)) return;
        player.connection.send(new ClientboundSetPassengersPacket(player));
        Vec3 down = carrier.position().add(Vec3.directionFromRotation(0.0F, carrier.getYRot()).scale(0.8));
        this.snapTo(this.level().noCollision(this, this.getBoundingBox().move(down.subtract(this.position()))) ? down : carrier.position(), carrier.getYRot(), 0.0F);
    }

    /** De costas para o dono, na altura da mochila. */
    @Override
    public void rideTick() {
        super.rideTick();
        if (!(this.getVehicle() instanceof Player carrier)) return;
        boolean low = carrier.isCrouching();
        Vec3 back = Vec3.directionFromRotation(0.0F, carrier.yBodyRot).scale(low ? -0.7 : -0.45);
        this.setPos(carrier.getX() + back.x, carrier.getY() + 0.68 - (low ? 0.15 : 0.0), carrier.getZ() + back.z);
        this.setYRot(carrier.yBodyRot + 180.0F);
        this.yBodyRot = this.yHeadRot = this.getYRot();
        this.setXRot(0.0F);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.bite > 0) this.bite--;
        if (!(this.getVehicle() instanceof Player carrier)) return;
        this.navigation.stop();
        if (!wearsBackpack(carrier) || carrier.isSpectator() || carrier.isUnderWater() || carrier.isVisuallySwimming()) this.stopRiding();
    }

    // ---------------------------------------------------------------- pose e voz

    @Override
    protected String pose() {
        this.stood = Math.min(100, this.stood + 1);
        if (this.getVehicle() instanceof Player carrier) return !carrier.onGround() && carrier.getDeltaMovement().y < -0.1 ? "backpack_air" : "backpack";
        if (this.isInSittingPose()) {
            this.stood = 0;
            return this.roles.now().equals("sitting") || this.roles.now().equals("sit") && ++this.sat > 10 ? "sitting" : "sit";
        }
        this.sat = 0;
        if (this.stood < 8) return "stand";
        double x = this.getX() - this.xo, z = this.getZ() - this.zo, gone = x * x + z * z;
        return gone > 0.02 ? "run" : gone > 2.0E-5 ? "walk" : "idle";
    }

    @Override
    protected int poseBlend() {
        return this.isPassenger() ? 6 : 3;
    }

    /** Vermelho, marrom, os dois do Nether e o dos fungos: cada um tem o seu chapéu. */
    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.form = Math.min(this.skin().ordinal(), 4);
        look.riding = this.getVehicle() instanceof Player;
    }

    @Override
    protected String tongue() {
        return this.skin().isFriendly() ? "sporeling" : this.skin().isHostile() ? "nether_sporeling" : "fungus_sporeling";
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(SoundEvents.FUNGUS.stepSound().orElseThrow().value(), 0.08F, 1.4F);
    }
}
