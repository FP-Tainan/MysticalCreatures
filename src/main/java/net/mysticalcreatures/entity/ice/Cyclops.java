package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.mixin.MobAccessor;
import org.jspecify.annotations.Nullable;

/** O ciclope: pisa, chuta ou ergue a presa e a morde; uma flecha no olho o cega, e as ovelhas são dele. */
public class Cyclops extends IceCreature implements BodyPart.Body {
    static final TagKey<EntityType<?>> SHEEP = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("sheep"));
    private static final TagKey<EntityType<?>> UNLIFTABLE = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("cyclops_unliftables"));
    private static final int BLIND = OWN;
    /** A mordida tira isto, sem contar armadura. */
    private static final float BITE = 40.0F;
    /** Cego, só acha quem está a até tantos blocos. */
    private static final double GROPE = 6.0;
    private static final EntityDimensions EYE = EntityDimensions.scalable(1.2F, 0.6F);
    private final BodyPart[] eye = new BodyPart[1];

    public Cyclops(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.setPathfindingMalus(PathType.FENCE, 0.0F);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(2.5);
    }

    static void register() {
        // as ovelhas andam atrás do ciclope mais perto, como se fosse o pastor delas
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof PathfinderMob mob && mob.is(SHEEP)) ((MobAccessor) mob).mysticalcreatures$goalSelector().addGoal(8, new FollowShepherd(mob));
        });
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new HoldStill(this));
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new RestrictSunGoal(this));
        this.goalSelector.addGoal(3, new FleeSunGoal(this, 1.0));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F, 1.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, true, (other, level) -> hunts(other)));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, true, null));
    }

    /** Qualquer um que não seja do rebanho nem bicho manso; dos animais, só o lobo e o urso-polar. */
    private static boolean hunts(LivingEntity other) {
        if (other instanceof Player || other instanceof WaterAnimal || other instanceof Cyclops || other.is(SHEEP)) return false;
        return !(other instanceof Animal) || other instanceof Wolf || other instanceof PolarBear;
    }

    public final boolean isBlind() {
        return this.marked(BLIND);
    }

    /** Fere-lhe o olho: daí em diante ele mal acha quem está encostado. */
    private void blind() {
        this.mark(BLIND, true);
        this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(GROPE);
        this.animate(MowzAnim.CYCLOPS_ROAR);
    }

    @Override
    public boolean turnsToStone() {
        return !this.isBlind();
    }

    @Override
    boolean scares(PathfinderMob other) {
        return Fright.isVillager(other);
    }

    // ---------------------------------------------------------------- o olho

    @Override
    public int partCount() {
        return 1;
    }

    @Override
    public Vec3 partAt(int index) {
        return this.ahead(0.2, 0.0, 7.4);
    }

    @Override
    public EntityDimensions partSize(int index) {
        return EYE;
    }

    @Override
    public float partShare(int index) {
        return 1.0F;
    }

    @Override
    public boolean hurtPart(ServerLevel level, DamageSource source, float damage, int index) {
        if (this.isBlind() || !source.is(DamageTypes.ARROW)) return this.hurtServer(level, source, damage);
        this.blind();
        return this.hurtServer(level, source, damage * 3.0F);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        BodyPart.detach(this.eye);
    }

    // ---------------------------------------------------------------- golpes

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.CYCLOPS_EATPLAYER;
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return this.distanceToSqr(target) <= this.strikeReachSqr(target);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!this.idle() && this.anim() != MowzAnim.CYCLOPS_ROAR) return false;
        switch (this.random.nextInt(3)) {
            case 0 -> this.animate(MowzAnim.CYCLOPS_KICK);
            case 1 -> this.animate(this.lift(target) ? MowzAnim.CYCLOPS_EATPLAYER : MowzAnim.CYCLOPS_STOMP);
            default -> this.animate(MowzAnim.CYCLOPS_STOMP);
        }
        return true;
    }

    /** Tenta pegar a presa na mão. */
    private boolean lift(Entity target) {
        if (this.isVehicle() || target.getBbWidth() >= 1.95F || target instanceof Dragon || target.is(UNLIFTABLE)) return false;
        target.stopRiding();
        return target.startRiding(this, true, true);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        switch (anim) {
            case CYCLOPS_ROAR -> {
                if (tick == 5) this.cry("cyclops_blinded", 1.0F, 1.0F);
            }
            case CYCLOPS_EATPLAYER -> {
                if (tick == 25) this.cry("cyclops_bite", 1.0F, 1.0F);
                if (tick != 32) return;
                for (Entity victim : java.util.List.copyOf(this.getPassengers())) {
                    victim.hurtServer(level, this.damageSources().mobAttack(this), BITE);
                    victim.stopRiding();
                }
            }
            case CYCLOPS_STOMP -> {
                if (tick == 14 && target != null && !this.isDeadOrDying() && this.distanceToSqr(target) < 12.0) this.bite(level, target, 1.0F);
            }
            case CYCLOPS_KICK -> {
                if (tick != 12 || target == null || this.isDeadOrDying() || this.distanceToSqr(target) >= 14.0) return;
                DamageSource kick = this.damageSources().mobAttack(this);
                if (this.bite(level, target, 1.0F)) target.knockback(2.0, this.getX() - target.getX(), this.getZ() - target.getZ(), kick, 0.0F);
            }
            default -> { }
        }
    }

    /** A poeira em volta do pé que pisa. */
    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        if (anim != MowzAnim.CYCLOPS_STOMP || tick != 14) return;
        for (int i = 0; i < 20; i++) {
            double angle = Math.toRadians(this.yBodyRot) + i, x = this.getX() + 1.5 * Math.sin(angle), z = this.getZ() - 1.5 * Math.cos(angle);
            BlockState ground = this.level().getBlockState(BlockPos.containing(x, this.getY() - 0.2, z));
            if (!ground.isAir()) this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, this.getY() + 0.8, z, this.random.nextGaussian() * 0.07, this.random.nextGaussian() * 0.07, this.random.nextGaussian() * 0.07);
        }
    }

    // ---------------------------------------------------------------- a presa na mão

    /** Quem ele ergue não o conduz. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        int tick = this.anim() == MowzAnim.CYCLOPS_EATPLAYER ? this.animTick() : 0;
        double up = tick < 10 ? 0.0 : Math.min((tick * 3 - 30) * 0.2, 5.2), pull = tick < 15 ? 0.0 : Math.min((tick - 15) * 0.15, 0.75);
        Vec3 at = this.ahead(2.75 - pull, 0.0, up);
        move.accept(passenger, at.x, at.y, at.z);
        passenger.setDeltaMovement(0.0, passenger.getDeltaMovement().y, 0.0);
    }

    @Override
    public void travel(Vec3 input) {
        super.travel(this.anim() == MowzAnim.CYCLOPS_EATPLAYER ? Vec3.ZERO : input);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Não empurra o rebanho. */
    @Override
    protected void doPush(Entity other) {
        if (!other.is(SHEEP)) super.doPush(other);
    }

    // ---------------------------------------------------------------- o corpo e a cabeça

    @Override
    protected void tickBody() {
        if (this.level() instanceof ServerLevel level && !this.isDeadOrDying() && this.tickCount % 20 == 1) BodyPart.attach(level, this, this.eye);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target != null && this.isBlind() && this.distanceToSqr(target) > GROPE * GROPE) {
            this.setTarget(null);
            this.navigation.stop();
            target = null;
        }
        if (this.isVehicle() && this.anim() != MowzAnim.CYCLOPS_EATPLAYER) this.animate(MowzAnim.CYCLOPS_EATPLAYER);
        if (this.idle() && target != null && this.random.nextInt(100) == 0) this.animate(MowzAnim.CYCLOPS_ROAR);
        if (this.tickCount % 4 == 0) {
            AABB box = this.getBoundingBox();
            this.clear(level, new AABB(box.minX - 1.0, box.minY + 1.0, box.minZ - 1.0, box.maxX + 1.0, box.maxY + 2.0, box.maxZ + 1.0), state -> state.getBlock() instanceof LeavesBlock || state.is(BlockTags.LOGS));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Blind", this.isBlind());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(BLIND, input.getBooleanOr("Blind", false));
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.blink = this.tickCount % 50 > 40 && !this.isBlind();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("cyclops_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("cyclops_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("cyclops_die");
    }

    /** A ovelha atrás do ciclope mais perto. */
    private static final class FollowShepherd extends Goal {
        private final PathfinderMob sheep;
        private @Nullable Cyclops shepherd;
        private int wait;

        FollowShepherd(PathfinderMob sheep) {
            this.sheep = sheep;
            this.setFlags(EnumSet.noneOf(Goal.Flag.class));
        }

        @Override
        public boolean canUse() {
            this.shepherd = getServerLevel(this.sheep).getNearestEntity(this.sheep.level().getEntitiesOfClass(Cyclops.class, this.sheep.getBoundingBox().inflate(16.0, 8.0, 16.0), Entity::isAlive),
                    this.sheep.getX(), this.sheep.getY(), this.sheep.getZ());
            return this.shepherd != null && this.sheep.distanceToSqr(this.shepherd) >= 10.0;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.shepherd == null || !this.shepherd.isAlive()) return false;
            double far = this.sheep.distanceToSqr(this.shepherd);
            return far >= 9.0 && far <= 256.0;
        }

        @Override
        public void start() {
            this.wait = 0;
        }

        @Override
        public void tick() {
            if (this.shepherd == null || --this.wait > 0) return;
            this.wait = this.adjustedTickDelay(10);
            Vec3 to = this.sheep.distanceToSqr(this.shepherd) > 10.0 ? DefaultRandomPos.getPosTowards(this.sheep, 2, 7, this.shepherd.position(), Math.PI / 2) : null;
            if (to != null) this.sheep.getNavigation().moveTo(to.x, to.y, to.z, 1.2);
        }
    }
}
