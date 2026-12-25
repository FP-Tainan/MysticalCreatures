package net.mysticalcreatures.entity.alex;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O tusklin: o porco das geleiras, de presas enormes e mau humor. Um cogumelo marrom o acalma por um minuto. Selado, dispara para a frente
 * atropelando tudo, e em três segundos corcoveia e joga longe quem o monta; com sapatos de porco, aguenta oito. No Nether vira hoglin.
 */
public final class Tusklin extends AlexCreature {
    private static final int SHOD = MARK;
    /** Quanto deixa montar, sem e com os sapatos, e quanto dura a calma de cada cogumelo. */
    public static final int RIDE = 60, SHOD_RIDE = 160, CALM = 1200;
    private static final int TURNS = 300;
    private static final float REACH = 1.8F;
    private int calm, ridden, hell, wait, path;
    private Vec3 last = Vec3.ZERO;

    public Tusklin(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, net.minecraft.core.BlockPos pos) {
        return level.getRawBrightness(pos, 0) > 8;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(3, new Mate(this, 1.0));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return Tusklin.this.getTarget() == null && !Tusklin.this.isVehicle() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 15.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !Tusklin.this.isBaby() && super.canUse();
            }
        }.setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 100, true, false, (other, level) -> !this.isBaby() && !this.tolerates(other)));
    }

    /** Quem traz um cogumelo marrom na mão, ou já lhe deu um. */
    private boolean tolerates(LivingEntity other) {
        return this.calm > 0 || this.isVehicle() || other.getMainHandItem().is(Items.BROWN_MUSHROOM) || other.getOffhandItem().is(Items.BROWN_MUSHROOM);
    }

    public int calm() {
        return this.calm;
    }

    public boolean isShod() {
        return this.marked(SHOD);
    }

    public void saddle(boolean on) {
        this.mark(SADDLED, on);
    }

    public void shoe(boolean on) {
        this.mark(SHOD, on);
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean client = this.level().isClientSide();
        if (stack.is(Items.SADDLE) && !this.isSaddled() && !this.isBaby()) {
            if (!client) {
                this.saddle(true);
                this.playSound(SoundEvents.PIG_SADDLE.value(), 1.0F, 1.0F);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(AlexItems.PIGSHOES) && !this.isShod() && !this.isBaby()) {
            if (!client) {
                this.shoe(true);
                this.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0F, 1.0F);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.BROWN_MUSHROOM)) {
            if (this.level() instanceof ServerLevel level) {
                if (this.calm > 0 && this.getHealth() >= this.getMaxHealth() && !this.isBaby()) return InteractionResult.PASS;
                this.munch(player, stack, 6.0F);
                if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
                this.calm += CALM;
                this.setTarget(null);
                this.hearts(level, 3);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.RED_MUSHROOM)) {
            if (!this.canCourt()) return InteractionResult.PASS;
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 0.0F);
                this.fallInLove(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isSaddled() && !this.isVehicle() && !this.isBaby() && !player.isSecondaryUseActive() && this.anim() != MowzAnim.TUSKLIN_BUCK) {
            if (!client) {
                player.startRiding(this);
                this.setTarget(null);
                this.navigation.stop();
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        if (this.isSaddled()) this.spawnAtLocation(level, new ItemStack(Items.SADDLE));
        if (this.isShod()) this.spawnAtLocation(level, new ItemStack(AlexItems.PIGSHOES));
        this.saddle(false);
        this.shoe(false);
    }

    // ---------------------------------------------------------------- quem monta

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.isSaddled() && this.getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.isSaddled() && !this.isBaby() && !this.isVehicle();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        int tick = this.animTick();
        float back = 0.4F, up = 0.0F;
        if (this.anim() == MowzAnim.TUSKLIN_BUCK) {
            back -= tick < 5 ? tick * 0.1F : Math.max(0.0F, 0.4F - (tick - 5) * 0.1F);
            up = tick < 5 ? tick * 0.16F : Math.max(0.0F, 0.8F - (tick - 5) * 0.16F);
        }
        Vec3 seat = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(-back);
        float step = Math.abs(Mth.sin(this.walkAnimation.position() * 0.7F) * this.walkAnimation.speed() * 0.1F);
        move.accept(passenger, this.getX() + seat.x, this.getY() + this.getBbHeight() - 0.1 + step + up - passenger.getVehicleAttachmentPoint(this).y, this.getZ() + seat.z);
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        this.setRot(rider.getYRot(), rider.getXRot() * 0.25F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    /** Não tem freio: sempre para a frente. */
    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        return new Vec3(0.0, 0.0, 1.0);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @Override
    public float maxUpStep() {
        return this.isVehicle() ? 1.1F : super.maxUpStep();
    }

    /** Pisa em quem está no caminho. */
    private void trample(ServerLevel level) {
        double pace = this.position().subtract(this.last).horizontalDistance();
        this.last = this.position();
        if (pace < 0.08 || pace > 4.0) return;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(1.0), other -> other != this && other.isAlive() && !(other instanceof Tusklin) && !this.hasPassenger(other))) {
            if (this.wound(level, other, 4.0F + this.random.nextFloat() * 3.0F)) this.fling(other, 0.5, 0.5);
        }
    }

    /** O coice: quem estava em cima voa para trás. */
    private void buck() {
        Entity rider = this.getFirstPassenger();
        if (rider == null) return;
        this.ejectPassengers();
        double power = this.isShod() ? 0.4 : 0.9;
        if (rider instanceof LivingEntity living) power *= 1.0 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        rider.setPos(this.getX(), this.getY() + this.getBbHeight() + 0.3, this.getZ());
        Vec3 way = Vec3.directionFromRotation(0.0F, this.getYRot()).scale(-power);
        rider.setDeltaMovement(way.x, power, way.z);
        rider.needsSync = true;
        if (rider instanceof ServerPlayer) rider.syncVelocity = true;
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.calm > 0) this.calm--;
        if (this.wait > 0) this.wait--;
        if (level.dimension() == Level.NETHER) {
            if (++this.hell > TURNS && this.turnHoglin(level)) return;
        } else {
            this.hell = 0;
        }
        if (this.isVehicle()) {
            this.setTarget(null);
            this.trample(level);
            if (++this.ridden >= (this.isShod() ? SHOD_RIDE : RIDE) && this.anim() != MowzAnim.TUSKLIN_BUCK) this.animate(MowzAnim.TUSKLIN_BUCK);
            return;
        }
        this.ridden = 0;
        this.last = this.position();
        LivingEntity target = this.getTarget();
        if (target != null && (!huntable(target) || target instanceof Player && target != this.getLastHurtByMob() && this.tolerates(target))) this.setTarget(target = null);
        if (target != null) this.hunt(target);
        else if (this.idle() && this.random.nextInt(this.isBaby() ? 140 : 70) == 0 && level.getBlockState(this.blockPosition().below()).is(Blocks.GRASS_BLOCK)) this.animate(MowzAnim.TUSKLIN_RUT);
    }

    private void hunt(LivingEntity target) {
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.reach() < REACH && this.wait == 0 && this.idle() && this.hasLineOfSight(target)) {
            this.navigation.stop();
            this.animate(switch (this.random.nextInt(3)) {
                case 0 -> MowzAnim.TUSKLIN_FLING;
                case 1 -> MowzAnim.TUSKLIN_GORE_L;
                default -> MowzAnim.TUSKLIN_GORE_R;
            });
        } else if (--this.path <= 0) {
            this.path = 8;
            this.navigation.moveTo(target, 1.25);
        } else if (this.idle() && this.reach() >= REACH) {
            this.closeIn(target, 1.25);
        }
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.TUSKLIN_RUT || anim == MowzAnim.TUSKLIN_BUCK;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        switch (anim) {
            case TUSKLIN_FLING -> this.hit(level, tick, 0.0F, 0.9F);
            case TUSKLIN_GORE_L -> this.hit(level, tick, -90.0F, 0.5F);
            case TUSKLIN_GORE_R -> this.hit(level, tick, 90.0F, 0.5F);
            case TUSKLIN_BUCK -> {
                if (tick == 5) this.buck();
            }
            case TUSKLIN_RUT -> {
                if (tick == 23) this.rut(level);
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        this.wait = 8;
    }

    /** As presas jogam a presa para o lado para onde a cabeça vai. */
    private void hit(ServerLevel level, int tick, float aside, float power) {
        LivingEntity target = this.getTarget();
        this.face(target, 15.0F);
        if (tick != 6 || target == null || this.reach() > REACH || !this.hasLineOfSight(target) || !this.strike(level, target, 1.0F, 0.0F, 0.0F)) return;
        Vec3 way = Vec3.directionFromRotation(0.0F, this.yBodyRot + aside).scale(power);
        target.push(way.x, power * 0.5, way.z);
        target.needsSync = true;
    }

    /** Fuça a grama até a terra e come o que acha; o filhote às vezes deixa um cogumelo para trás. */
    private void rut(ServerLevel level) {
        var below = this.blockPosition().below();
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING) || !level.getBlockState(below).is(Blocks.GRASS_BLOCK) || this.random.nextInt(3) != 0) return;
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, below, Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
        level.setBlock(below, Blocks.DIRT.defaultBlockState(), 2);
        this.heal(5.0F);
        if (!this.isBaby() || !level.isEmptyBlock(this.blockPosition()) || this.random.nextInt(3) != 0) return;
        level.setBlockAndUpdate(this.blockPosition(), Blocks.BROWN_MUSHROOM.defaultBlockState());
    }

    private boolean turnHoglin(ServerLevel level) {
        var hoglin = this.convertTo(EntityTypes.HOGLIN, ConversionParams.single(this, false, false), other -> other.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200)));
        if (hoglin == null) return false;
        this.dropEquipment(level);
        return true;
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {}

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.gear = this.isShod();
        look.alex.helmet = this.isSaddled();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Saddled", this.isSaddled());
        output.putBoolean("Shod", this.isShod());
        output.putInt("Calm", this.calm);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.saddle(input.getBooleanOr("Saddled", false));
        this.shoe(input.getBooleanOr("Shod", false));
        this.calm = input.getIntOr("Calm", 0);
    }
}
