package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import net.mysticalcreatures.entity.ice.BodyPart;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.IceMount;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.item.AlexItems;
import org.jspecify.annotations.Nullable;

/**
 * O laviatã: um bicho manso e comprido que nada na lava. Com a sela leva quatro na carapaça, e com o cabresto quem subiu primeiro o
 * guia. Às vezes para à tona, fumegando, e os mosquitos que a fumaça atrai são o jantar dele. A água o apaga: vira obsidiana para sempre.
 */
public final class Laviathan extends IceMount implements BodyPart.Body {
    private static final int OBSIDIAN = OWN << 10, CHILLING = OWN << 11;
    public static final int SEATS = 4, QUENCH = 300;
    /** O quanto do corpo fica debaixo da tona, e onde se senta quem ele leva. */
    private static final double DRAFT = 1.1, SEAT = 1.5;
    private static final float BITE = 1000.0F, HEAD_TOP = 3.0F;
    /** Cada lugar da carapaça: o ângulo e a distância do meio. */
    private static final float[][] PLACES = {{-35.0F, 0.95F}, {35.0F, 0.95F}, {-145.0F, 0.75F}, {145.0F, 0.75F}};
    /** O pescoço e a cabeça: comprimento e quanto do giro da cabeça cada pedaço faz. */
    private static final double[] REACH = {2.25, 2.44, 1.3};
    private static final float[] TURN = {0.65F, 1.25F, 1.7F}, DIP = {1.0F, 0.6F, 0.0F};
    private final BodyPart[] parts = new BodyPart[4];
    private float headHeight, headHeightBefore, headYaw, headYawBefore;
    private @Nullable Vec3 course;
    private @Nullable BlockPos lava;
    private int wet, chill, nextChill = 400, search, bite;

    public Laviathan(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.LAVA, 0.0F);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
        this.setPathfindingMalus(PathType.FIRE, 0.0F);
        this.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0.0F);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.3);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Mate(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10.0F));
    }

    @Override
    public boolean turnsToStone() {
        return false;
    }

    @Override
    protected int packSize() {
        return 0;
    }

    @Override
    protected double mateRange() {
        return 16.0;
    }

    public boolean isObsidian() {
        return this.marked(OBSIDIAN);
    }

    public boolean isChilling() {
        return this.marked(CHILLING);
    }

    /** Tem o cabresto, e por isso obedece. */
    public boolean isBridled() {
        return this.isChested();
    }

    public void bridle(boolean on) {
        this.mark(CHESTED, on);
    }

    public void saddle(boolean on) {
        this.mark(SADDLED, on);
    }

    /** Endurece para sempre: não brilha, não atrai mosquitos e aguenta muito mais. */
    public void quench() {
        this.mark(OBSIDIAN, true);
        this.mark(CHILLING, false);
        this.getAttribute(Attributes.ARMOR).setBaseValue(this.kind().armor + 20.0);
    }

    // ---------------------------------------------------------------- na mão

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(AlexItems.MOSQUITO_LARVA) && !this.isBaby() && !this.isInLove() && this.age() == 0) {
            if (this.level() instanceof ServerLevel level) {
                this.munch(player, stack, 0.0F);
                this.fallInLove(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.MAGMA_CREAM) && (this.getHealth() < this.getMaxHealth() || this.isBaby())) {
            if (!this.level().isClientSide()) {
                this.munch(player, stack, 10.0F);
                if (this.isBaby()) this.setAge(Math.min(0, this.age() + CHILDHOOD / 10));
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isBaby()) return super.mobInteract(player, hand);
        if (stack.is(AlexItems.STRADDLE_SADDLE) && !this.isSaddled() || stack.is(AlexItems.STRADDLE_HELMET) && !this.isBridled()) {
            if (!this.level().isClientSide()) {
                if (stack.is(AlexItems.STRADDLE_SADDLE)) this.saddle(true);
                else this.bridle(true);
                this.playSound(SoundEvents.STRIDER_SADDLE.value(), 1.0F, 0.8F);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.SHEARS) && !this.isVehicle() && (this.isSaddled() || this.isBridled())) {
            if (this.level() instanceof ServerLevel level) {
                this.dropGear(level);
                this.playSound(SoundEvents.SHEARS_SNIP, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isSaddled() && !player.isSecondaryUseActive() && this.getPassengers().size() < SEATS) {
            if (!this.level().isClientSide()) player.startRiding(this);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    private void dropGear(ServerLevel level) {
        if (this.isSaddled()) this.spawnAtLocation(level, new ItemStack(AlexItems.STRADDLE_SADDLE));
        if (this.isBridled()) this.spawnAtLocation(level, new ItemStack(AlexItems.STRADDLE_HELMET));
        this.saddle(false);
        this.bridle(false);
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        super.dropEquipment(level);
        this.dropGear(level);
    }

    @Override
    protected void bear(ServerLevel level, IceMount partner) {
        if (!(this.getType().create(level, EntitySpawnReason.BREEDING) instanceof Laviathan baby)) return;
        baby.setAge(-CHILDHOOD);
        baby.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        level.addFreshEntity(baby);
    }

    // ---------------------------------------------------------------- quem ele leva

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        if (!this.isBridled()) return null;
        for (Entity passenger : this.getPassengers()) if (passenger instanceof Player player) return player;
        return null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.isSaddled() && !this.isBaby() && this.getPassengers().size() < SEATS;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        int seat = Math.clamp(this.getPassengers().indexOf(passenger), 0, SEATS - 1);
        double angle = Math.toRadians(this.yBodyRot + PLACES[seat][0]), far = PLACES[seat][1];
        move.accept(passenger, this.getX() - Math.sin(angle) * far, this.getY() + SEAT, this.getZ() + Math.cos(angle) * far);
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        // vira devagar, que o corpo é grande
        this.setRot(Nudge.degrees(this.getYRot(), rider.getYRot(), 5.0F), rider.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.getYRot();
        this.yHeadRot = rider.getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        return new Vec3(0.0, 0.0, rider.zza <= 0.0F ? rider.zza * 0.25 : rider.zza);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * (this.swims() ? 0.22F : 0.35F);
    }

    // ---------------------------------------------------------------- a lava

    private boolean swims() {
        return this.isInLava() || this.isInWater();
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public void travel(Vec3 input) {
        if (!this.swims()) {
            super.travel(input);
            return;
        }
        // boia com a carapaça de fora
        double sink = Liquid.surface(this.level(), this.position()) - DRAFT - this.getY();
        if (this.getControllingPassenger() != null) this.moveRelative(this.getSpeed(), input);
        Vec3 way = this.getDeltaMovement();
        this.setDeltaMovement(way.x, way.y + Math.clamp(sink * 0.08, -0.04, 0.05), way.z);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.9, 0.8, 0.9));
        if (this.horizontalCollision && sink < 0.5) this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.06, 0.0));
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.bite > 0) this.bite--;
        this.wet = !this.isObsidian() && this.isInWaterOrRain() ? this.wet + 1 : 0;
        if (this.wet >= QUENCH) {
            this.quench();
            this.playSound(SoundEvents.LAVA_EXTINGUISH, 1.5F, 0.6F);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(1.0), this.getZ(), 60, 1.6, 0.4, 1.6, 0.02);
        }
        if (this.isSaddled() && this.tickCount % 10 == 0) this.scoop(level);
        if (this.getControllingPassenger() != null) {
            this.mark(CHILLING, false);
            this.clear(level, this.getBoundingBox().inflate(0.4), state -> state.is(Blocks.LILY_PAD));
            return;
        }
        if (!this.swims()) {
            this.seekLava();
            return;
        }
        this.bask(level);
        if (this.isInLove()) this.court(level);
        else if (!this.isChilling()) this.swimAbout();
    }

    /** O caminho do jogo não o leva pela lava: até o par ele nada por conta própria. */
    private void court(ServerLevel level) {
        Laviathan near = null;
        for (Laviathan other : level.getEntitiesOfClass(Laviathan.class, this.getBoundingBox().inflate(this.mateRange()), other -> other != this && other.isInLove())) if (near == null || this.distanceToSqr(other) < this.distanceToSqr(near)) near = other;
        if (near != null) this.head(near.position(), 0.02, 5.0F);
    }

    /** Os pequenos que encostam nele, com a sela, sobem na carapaça. */
    private void scoop(ServerLevel level) {
        for (Mob other : level.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(0.2), other -> !(other instanceof Enemy) && !other.isPassenger() && !other.isVehicle() && other.getBbWidth() < 1.0F && other.isAlive())) {
            if (this.getPassengers().size() >= SEATS - 1) return;
            other.startRiding(this);
        }
    }

    private void swimAbout() {
        if (this.course == null || this.course.subtract(this.position()).horizontalDistanceSqr() < 9.0 || this.horizontalCollision) this.course = Liquid.course(this, 20.0, 1.0);
        if (this.course == null) return;
        this.head(this.course, 0.02, 3.0F);
    }

    /** Vira devagar para lá e empurra para a frente: nada como um navio. */
    private void head(Vec3 to, double push, float turn) {
        Vec3 way = to.subtract(this.position());
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(Nudge.degrees(this.getYRot(), yaw, turn));
        this.yBodyRot = this.getYRot();
        this.setDeltaMovement(this.getDeltaMovement().add(Vec3.directionFromRotation(0.0F, this.getYRot()).scale(push)));
    }

    private void seekLava() {
        this.mark(CHILLING, false);
        if (this.isObsidian() && this.onGround() && this.random.nextInt(200) != 0) return;
        if (--this.search > 0) return;
        this.search = 60;
        this.lava = Liquid.nearest(this, 16);
        if (this.lava != null) this.navigation.moveTo(this.lava.getX() + 0.5, this.lava.getY() + 1.0, this.lava.getZ() + 0.5, 1.0);
    }

    // ---------------------------------------------------------------- o descanso e os mosquitos

    /** De tempos em tempos para à tona, de cabeça erguida, e solta fumaça. */
    private void bask(ServerLevel level) {
        if (this.isObsidian() || this.isBaby()) return;
        if (this.isChilling()) {
            if (--this.chill <= 0) this.mark(CHILLING, false);
            if (this.tickCount % 4 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 2.4, this.getZ(), 0, 0.0, 0.06, 0.0, 1.0);
        } else if (--this.nextChill <= 0) {
            this.chill(100 + this.random.nextInt(500));
        }
        if (this.bite > 0) return;
        Vec3 head = this.headAt();
        for (CrimsonMosquito mosquito : level.getEntitiesOfClass(CrimsonMosquito.class, this.getBoundingBox().inflate(10.0), other -> other.isAlive() && !other.isSick() && other.position().distanceToSqr(head) < 9.0)) {
            this.bite = 20;
            this.mark(ACTIVE, true);
            mosquito.hurtServer(level, this.damageSources().mobAttack(this), BITE);
            this.heal(5.0F);
            this.playSound(SoundEvents.GENERIC_EAT.value(), 1.5F, 0.7F);
            return;
        }
    }

    public void chill(int ticks) {
        this.chill = ticks;
        this.nextChill = 600 + this.random.nextInt(1200);
        this.mark(CHILLING, true);
    }

    /** Onde está a cabeça dele. */
    public Vec3 headAt() {
        return this.partAt(2).add(0.0, 0.5, 0.0);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        if (!this.level().isClientSide() && this.bite < 14) this.mark(ACTIVE, false);
        this.leans.toward(Lean.SWIM, this.swims(), 0.5F, 5.0F);
        this.leans.toward(Lean.SNAP, this.marked(ACTIVE), 1.0F, 5.0F);
        this.headHeightBefore = this.headHeight;
        this.headYawBefore = this.headYaw;
        float up = this.isChilling() ? HEAD_TOP * 0.8F : Math.clamp(-this.getXRot() / 12.0F, -HEAD_TOP, HEAD_TOP);
        this.headHeight = Nudge.to(this.headHeight, up, 0.15F);
        this.headYaw = Nudge.to(this.headYaw, Math.clamp(Mth.wrapDegrees(this.yHeadRot - this.yBodyRot), -50.0F, 50.0F), 4.0F);
        if (this.level() instanceof ServerLevel level) {
            if (this.isDeadOrDying()) BodyPart.detach(this.parts);
            else BodyPart.attach(level, this, this.parts);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (!this.level().isClientSide()) BodyPart.detach(this.parts);
    }

    /** O pescoço em dois pedaços, a cabeça e a cauda. */
    @Override
    public int partCount() {
        return this.isBaby() ? 0 : this.parts.length;
    }

    @Override
    public Vec3 partAt(int index) {
        double yaw = Math.toRadians(this.yBodyRot);
        if (index == 3) return this.position().add(Math.sin(yaw) * 3.6, 0.9, -Math.cos(yaw) * 3.6);
        Vec3 at = this.position().add(-Math.sin(yaw) * 1.94, 0.8, Math.cos(yaw) * 1.94);
        float lift = Math.clamp(this.headHeight / 3.0F, -1.0F, 1.0F);
        for (int i = 0; i <= index; i++) {
            // o meio deste pedaço, depois de todo o comprimento dos anteriores
            Vec3 way = Vec3.directionFromRotation(-lift * DIP[i] * Mth.RAD_TO_DEG, this.yBodyRot + this.headYaw * TURN[i]);
            at = at.add(way.scale(REACH[i] * (i == index ? 0.5 : 1.0)));
        }
        return at;
    }

    @Override
    public EntityDimensions partSize(int index) {
        return index == 2 ? EntityDimensions.scalable(1.2F, 1.1F) : EntityDimensions.scalable(index == 3 ? 2.0F : 1.8F, 0.9F);
    }

    @Override
    public float partShare(int index) {
        return 1.0F;
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.obsidian = this.isObsidian();
        look.alex.gear = this.isSaddled();
        look.alex.helmet = this.isBridled();
        look.alex.headHeight = Mth.lerp(partialTick, this.headHeightBefore, this.headHeight);
        look.alex.headYaw = Mth.lerp(partialTick, this.headYawBefore, this.headYaw);
        if (this.isInWaterOrRain() && !this.isObsidian()) look.alex.shake = new Vec3(Math.cos(this.tickCount * 3.25) * 0.02, 0.0, Math.sin(this.tickCount * 2.75) * 0.02);
        // as rédeas vão da cabeça à mão de quem guia
        if (this.getControllingPassenger() instanceof Player rider) {
            Vec3 from = this.getPosition(partialTick);
            look.alex.to = rider.getPosition(partialTick).add(0.0, 0.8, 0.0).subtract(from);
            look.alex.from = this.partAt(2).add(0.0, 0.5, 0.0).subtract(this.position());
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Obsidian", this.isObsidian());
        output.putBoolean("StraddleSaddle", this.isSaddled());
        output.putBoolean("StraddleHelmet", this.isBridled());
        output.putInt("Wet", this.wet);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        if (input.getBooleanOr("Obsidian", false)) this.quench();
        this.saddle(input.getBooleanOr("StraddleSaddle", false));
        this.bridle(input.getBooleanOr("StraddleHelmet", false));
        this.wet = input.getIntOr("Wet", 0);
    }

    @Override
    protected @Nullable String lootName() {
        return this.isBaby() ? "" : this.isObsidian() ? "laviathan_obsidian" : null;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return MysticalCreatures.sound("alex.laviathan_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return MysticalCreatures.sound("alex.laviathan_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return MysticalCreatures.sound("alex.laviathan_hurt");
    }
}
