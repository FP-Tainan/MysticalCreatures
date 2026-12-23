package net.mysticalcreatures.entity.prim;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/** A aranha-mãe: nasce com quatro a seis filhotes, leva um nas costas, e quem fere um deles a deixa furiosa. */
public class MotherSpider extends PrimSpider {
    public static final int FAMILY = 6;
    private static final EntityDataAccessor<Boolean> ANGRY = SynchedEntityData.defineId(MotherSpider.class, EntityDataSerializers.BOOLEAN);
    private @Nullable LivingEntity offender;

    public MotherSpider(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ANGRY, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4F));
        this.goalSelector.addGoal(4, new Bite(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new Avenge(this));
        this.targetSelector.addGoal(3, new DarkHunt<>(this, Player.class));
        this.targetSelector.addGoal(4, new DarkHunt<>(this, IronGolem.class));
    }

    public boolean isAngry() {
        return this.entityData.get(ANGRY);
    }

    /** Um filhote apanhou: ela fica furiosa de vez e vai atrás do culpado. */
    void avenge(@Nullable LivingEntity offender) {
        this.entityData.set(ANGRY, true);
        if (offender != null && offender != this) this.offender = offender;
    }

    /** Os filhotes dela por perto. */
    public List<BabySpider> children() {
        return this.level().getEntitiesOfClass(BabySpider.class, this.getBoundingBox().inflate(24.0), baby -> baby.mother() == this);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.gift(level, difficulty);
        for (int i = 0; i < FAMILY; i++) {
            if (i > 3 && this.random.nextInt(2) != 0) continue;
            if (!(Kind.byId("baby_spider").type().create(level.getLevel(), EntitySpawnReason.MOB_SUMMONED) instanceof BabySpider baby)) continue;
            baby.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            baby.setOwner(this);
            // o primeiro já nasce nas costas dela, e entra no mundo junto com ela
            if (this.isVehicle() || !baby.startRiding(this, true, false)) level.addFreshEntity(baby);
        }
        return data;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.isAngry()) this.level().addParticle(ParticleTypes.SMOKE, this.getRandomX(1.0), this.getRandomY(), this.getRandomZ(1.0), 0.0, 0.0, 0.0);
            return;
        }
        this.base(Attributes.MOVEMENT_SPEED, this.isVehicle() ? 0.18 : 0.3);
        this.base(Attributes.ATTACK_DAMAGE, this.isAngry() ? 6.0 : 4.0);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        float turn = this.yBodyRot * Mth.DEG_TO_RAD;
        moveFunction.accept(passenger, this.getX() + 0.1F * Mth.sin(turn), this.getY() + this.getBbHeight() * 0.5F + (passenger instanceof BabySpider ? 0.25F : 0.0F), this.getZ() - 0.1F * Mth.cos(turn));
        if (passenger instanceof LivingEntity living) living.yBodyRot = this.yBodyRot;
    }

    /** O filhote nas costas não a conduz. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return primSound("mother_spider_screech");
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Angry", this.isAngry());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(ANGRY, input.getBooleanOr("Angry", false));
    }

    @Override
    public void look(PrimLook look, float partialTick) {
        super.look(look, partialTick);
        look.glow("prim/spider_eyes", 0xFFA60202);
    }

    private static final class Avenge extends TargetGoal {
        private final MotherSpider mother;

        Avenge(MotherSpider mother) {
            super(mother, false);
            this.mother = mother;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            return huntable(this.mother.offender) && this.mother.canAttack(this.mother.offender);
        }

        @Override
        public void start() {
            this.mother.setTarget(this.mother.offender);
            this.mother.offender = null;
            super.start();
        }
    }

    /** Quem a feriu com o servidor vendo. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !(source.getEntity() instanceof BabySpider) && super.hurtServer(level, source, damage);
    }
}
