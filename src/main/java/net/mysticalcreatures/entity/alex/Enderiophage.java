package net.mysticalcreatures.entity.alex;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import org.jspecify.annotations.Nullable;

/**
 * O enderiófago: um vírus do tamanho de um cachorro. Prende-se à presa, até quatro de uma vez, e uma picada em três passa a gripe do End,
 * mas custa o olho dele. Sem olho, só pensa em roubar o de um enderman.
 */
public final class Enderiophage extends AlexCreature {
    private static final int EYELESS = MARK;
    public static final int END = 0, OVERWORLD = 1, NETHER = 2;
    /** Quantos cabem na mesma presa, de quantos em quantos ticks picam, e quanto a gripe demora. */
    public static final int CROWD = 4, STING = 15, FLU = 12000;
    private static final int GROWN = 100, NEWBORN = 20;
    private int flee, latched, aloft, rest;

    public Enderiophage(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setStore(GROWN);
    }

    /** A gripe chegou ao fim: machuca o doente e solta tantos deles, ainda pequenos. */
    static void burst(ServerLevel level, LivingEntity victim, int count) {
        victim.hurtServer(level, victim.damageSources().magic(), count * 10.0F);
        for (int i = 0; i < count; i++) {
            if (!(Kind.byId("enderiophage").type().create(level, EntitySpawnReason.TRIGGERED) instanceof Enderiophage phage)) return;
            phage.setVariant(skin(level));
            phage.setStore(NEWBORN);
            phage.snapTo(victim.getX(), victim.getY(0.5), victim.getZ(), victim.getRandom().nextFloat() * 360.0F, 0.0F);
            phage.flee = 40 + victim.getRandom().nextInt(40);
            phage.lift();
            phage.setDeltaMovement((victim.getRandom().nextDouble() - 0.5) * 0.5, 0.35, (victim.getRandom().nextDouble() - 0.5) * 0.5);
            if (level.addFreshEntity(phage) && i == 0) phage.voice("enderiophage_squish", 1.5F, 0.7F);
        }
    }

    /** A pele de cada dimensão. */
    private static int skin(Level level) {
        return level.dimension() == Level.END ? END : level.dimension() == Level.NETHER ? NETHER : OVERWORLD;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(skin(level.getLevel()));
        return data;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return !Enderiophage.this.floats() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 15.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Enderman.class, 10, true, true, (other, level) -> this.isEyeless() && this.flee == 0));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 15, true, true, (other, level) -> !this.isEyeless() && this.flee == 0 && (other.hasEffect(AlexEffects.ENDER_FLU) || other.is(beasts("enderiophage_prey")))));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this, Enderiophage.class));
    }

    /** Sem o olho, ou o que sobrou dele. */
    public boolean isEyeless() {
        return this.marked(EYELESS);
    }

    public void loseEye(boolean lost) {
        this.mark(EYELESS, lost);
    }

    /** De 0 a 1: quanto já cresceu desde que saiu do doente. */
    public float growth() {
        return this.store() / (float) GROWN;
    }

    private boolean isAloft() {
        return this.marked(ACTIVE);
    }

    @Override
    protected boolean floats() {
        return this.isAloft() || this.holds();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Enderiophage || super.considersEntityAsAlly(other);
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.store() < GROWN) this.setStore(Math.min(GROWN, this.store() + 5));
        LivingEntity target = this.getTarget();
        if (target != null && (!huntable(target) || this.flee > 0)) this.setTarget(target = null);
        LivingEntity host = this.held();
        if (host != null) {
            this.sting(level, host);
            return;
        }
        if (this.holds()) this.letGo(40);
        if (this.flee > 0) {
            this.flee--;
            this.lift();
            this.roam(0.4, 0.12, 25.0F, 3.0, 8.0);
        } else if (target != null) {
            this.lift();
            this.chase(level, target);
        } else {
            this.wander();
        }
        this.point(this.getDeltaMovement(), 18.0F, 8.0F);
    }

    private void chase(ServerLevel level, LivingEntity target) {
        this.glide(target.position().add(0.0, target.getBbHeight() * 0.6, 0.0), 0.36, 0.12, 0.0F);
        if (!this.touches(target, 0.4)) return;
        if (target instanceof Enderman && this.isEyeless()) {
            // o olho do enderman passa a ser dele
            this.wound(level, target, (float) this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 400), this);
            this.loseEye(false);
            this.heal(5.0F);
            this.voice("enderiophage_squish", 1.0F, 1.0F);
            this.letGo(400);
        } else if (this.crowd(target).size() < CROWD) {
            this.hold(target);
            this.latched = 0;
            this.navigation.stop();
        } else if (this.tickCount % 20 == 0) {
            this.wound(level, target, 2.0F);
        }
    }

    /** Preso: pica até passar a gripe, ou até o golpe que o arranca. */
    private void sting(ServerLevel level, LivingEntity host) {
        if (!huntable(host)) {
            this.letGo(20);
            return;
        }
        if (++this.latched % STING != 0) return;
        this.wound(level, host, host.getHealth() > host.getMaxHealth() * 0.2F ? 6.0F : 1.0F);
        this.voice("enderiophage_squish", 0.8F, 0.9F + this.random.nextFloat() * 0.2F);
        if (this.isEyeless() || this.random.nextInt(3) != 0) return;
        MobEffectInstance sick = host.getEffect(AlexEffects.ENDER_FLU);
        host.addEffect(new MobEffectInstance(AlexEffects.ENDER_FLU, FLU, sick == null ? 0 : Math.min(sick.getAmplifier() + 1, CROWD - 1)), this);
        this.heal(5.0F);
        this.loseEye(true);
        this.letGo(60);
    }

    private void letGo(int flee) {
        LivingEntity host = this.held();
        this.hold(null);
        this.latched = 0;
        this.flee = flee;
        this.setTarget(null);
        this.lift();
        if (host == null) return;
        Vec3 away = this.position().subtract(host.position()).horizontal();
        away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        this.setDeltaMovement(away.x * 0.4, 0.3, away.z * 0.4);
    }

    private void wander() {
        if (!this.isAloft()) {
            if (--this.rest <= 0 && this.random.nextInt(80) == 0) this.lift();
            return;
        }
        if (++this.aloft > 300 && this.ground(this.position()) > this.level().getMinY() + 1.0) {
            Vec3 way = this.getDeltaMovement();
            this.setDeltaMovement(way.x * 0.85, -0.16, way.z * 0.85);
            if (!this.onGround() && !this.isInLiquid()) return;
            this.mark(ACTIVE, false);
            this.rest = 100 + this.random.nextInt(300);
            return;
        }
        this.roam(0.2, 0.06, 0.0F, 3.0, 8.0);
    }

    private void lift() {
        if (this.isAloft()) return;
        this.mark(ACTIVE, true);
        this.navigation.stop();
        this.aloft = 0;
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.2, 0.0));
    }

    /** Os endermen quase não o ferem; qualquer golpe pode arrancá-lo da presa. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, source.getEntity() instanceof Enderman ? (damage + 1.0F) * 0.35F : damage);
        if (hurt && this.held() != null && this.random.nextInt(3) == 0) this.letGo(40);
        return hurt;
    }

    // ---------------------------------------------------------------- o corpo

    /** Os que já estão nesta presa, sempre na mesma ordem. */
    private List<Enderiophage> crowd(LivingEntity host) {
        return this.level().getEntitiesOfClass(Enderiophage.class, host.getBoundingBox().inflate(3.0), other -> other.held() == host).stream().sorted(java.util.Comparator.comparingInt(Entity::getId)).toList();
    }

    @Override
    protected void tickBody() {
        LivingEntity host = this.held();
        if (host != null) {
            // cada um de um lado da presa, de costas para fora
            float side = host.yBodyRot + 90.0F * Math.max(0, this.crowd(host).indexOf(this));
            Vec3 out = Vec3.directionFromRotation(0.0F, side).scale(host.getBbWidth() * 0.5 + 0.1);
            this.setPos(host.getX() + out.x, host.getY() + Math.max(0.0, host.getBbHeight() * 0.5 - 0.5), host.getZ() + out.z);
            this.setDeltaMovement(Vec3.ZERO);
            this.setYRot(Mth.wrapDegrees(side));
            this.yBodyRot = this.yHeadRot = this.getYRot();
            this.setXRot(0.0F);
        }
        this.leans.toward(Lean.FLY, this.floats(), 1.0F, 5.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.riding = this.held() != null;
        look.blink = this.isEyeless();
        look.size = 0.8F * this.growth();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Eyeless", this.isEyeless());
        output.putBoolean("Aloft", this.isAloft());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.loseEye(input.getBooleanOr("Eyeless", false));
        this.mark(ACTIVE, input.getBooleanOr("Aloft", false));
        if (this.store() <= 0) this.setStore(GROWN);
    }

    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getAmbientSound() {
        return null;
    }
}
