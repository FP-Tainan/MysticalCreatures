package net.mysticalcreatures.entity.ice;

import java.util.Arrays;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/** A hidra: cada cabeça morde e cospe veneno por si; a que cai volta em dobro, a não ser que o fogo feche o corte. */
public class Hydra extends IceCreature implements BodyPart.Body {
    public static final int MOST = IceLook.Heads.MOST, BORN = 3;
    private static final double REACH = 6.0;
    private static final int REGROW = 100, BLOW_TICKS = 60;
    private static final EntityDimensions HEAD = EntityDimensions.scalable(0.75F, 1.75F), NECK = EntityDimensions.scalable(0.75F, 0.75F);
    private static final EntityDataAccessor<Integer> HEADS = SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SEVERED = SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.INT);
    /** O que cada cabeça faz: nove bits de quem morde, nove de quem sopra e nove de quem fala. */
    private static final EntityDataAccessor<Integer> ACTS = SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.INT);
    private static final int STRIKE = 0, BLOW = MOST, SPEAK = MOST * 2;

    private final BodyPart[] parts = new BodyPart[MOST * 2];
    private final float[] strike = new float[MOST], strikeO = new float[MOST], blow = new float[MOST], blowO = new float[MOST], speak = new float[MOST], speakO = new float[MOST];
    private final int[] blown = new int[MOST];
    /** Quanto cada cabeça já apanhou. */
    private final float[] wounds = new float[MOST];
    private int strikeRest, blowRest, regrow, lastHit;
    /** A cabeça que falta é uma só, a que nasceu ao lado da última. */
    private boolean single;

    public Hydra(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (other, level) -> !(other instanceof Enemy)));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HEADS, BORN);
        builder.define(SEVERED, -1);
        builder.define(ACTS, 0);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(3));
        return data;
    }

    // ---------------------------------------------------------------- as cabeças

    public final int heads() {
        return this.entityData.get(HEADS);
    }

    public final void setHeads(int heads) {
        this.entityData.set(HEADS, Math.clamp(heads, 1, MOST));
        if (this.severed() >= this.heads()) this.setSevered(-1);
        this.entityData.set(ACTS, 0);
    }

    /** A cabeça que acabou de cair e ainda não voltou; -1 = nenhuma. */
    public final int severed() {
        return this.entityData.get(SEVERED);
    }

    private void setSevered(int head) {
        this.entityData.set(SEVERED, head);
    }

    private boolean acts(int act, int head) {
        return (this.entityData.get(ACTS) & 1 << act + head) != 0;
    }

    private void act(int act, int head, boolean on) {
        int bit = 1 << act + head, now = this.entityData.get(ACTS);
        this.entityData.set(ACTS, on ? now | bit : now & ~bit);
    }

    /** Para que lado esta cabeça aponta, em graus: elas se abrem num leque, tanto mais largo quanto mais são. */
    public static float turn(int heads, int head) {
        return heads < 2 ? 0.0F : Math.min(50.0F, 5.0F + heads * 5.0F) * (1.0F - 2.0F * head / (heads - 1));
    }

    /** Quanto o pescoço dela sai para o lado, em blocos do modelo. */
    public static float shift(int heads, int head) {
        return heads < 2 ? 0.0F : Math.min(0.6F, 0.1F * heads) * (2.0F * head / (heads - 1) - 1.0F);
    }

    private Vec3 at(int head, double far, double up) {
        float yaw = (this.yBodyRot + turn(this.heads(), head)) * Mth.DEG_TO_RAD;
        return new Vec3(this.getX() - Mth.sin(yaw) * far, this.getY() + up, this.getZ() + Mth.cos(yaw) * far);
    }

    @Override
    public int partCount() {
        return this.heads() * 2;
    }

    @Override
    public Vec3 partAt(int index) {
        return this.at(index / 2, index % 2 == 0 ? 3.2 : 2.1, 1.0 - this.walkAnimation.speed() * 0.5);
    }

    @Override
    public EntityDimensions partSize(int index) {
        return index % 2 == 0 ? HEAD : NECK;
    }

    @Override
    public float partShare(int index) {
        return 1.0F;
    }

    @Override
    public boolean hurtPart(ServerLevel level, DamageSource source, float damage, int index) {
        this.lastHit = index / 2;
        return this.hurtServer(level, source, damage);
    }

    /** Enquanto tiver mais de uma cabeça, nenhum golpe a mata: é preciso queimar os cortes. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        int head = Math.min(this.lastHit, this.heads() - 1);
        boolean spared = this.heads() > 1 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        boolean hurt = super.hurtServer(level, source, spared ? Math.min(damage, Math.max(0.0F, this.getHealth() - 5.0F)) : damage);
        if (!hurt || source.getEntity() == null) return hurt;
        this.wounds[head] += damage;
        if (this.heads() > 1 && this.severed() < 0 && this.wounds[head] > Math.max(5.0F, this.getMaxHealth() * 0.08F)) this.sever(head);
        return true;
    }

    private void sever(int head) {
        this.wounds[head] = 0.0F;
        this.act(STRIKE, head, false);
        this.act(BLOW, head, false);
        this.setSevered(head);
        this.regrow = REGROW;
        this.single = false;
        this.cry("hydra_die", this.getSoundVolume(), 1.4F);
    }

    private void heal(ServerLevel level) {
        if (this.isOnFire()) this.removeEffect(MobEffects.REGENERATION);
        else if (this.tickCount % 30 == 0 && this.getHealth() < this.getMaxHealth()) {
            this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 30, Math.max(0, this.heads() - (this.severed() < 0 ? 1 : 2)), false, false));
        }
        if (this.severed() < 0) {
            // a última cabeça nunca fica só: outra brota ao lado dela
            if (this.heads() > 1 || this.isOnFire()) return;
            this.setHeads(2);
            this.setSevered(1);
            this.regrow = REGROW;
            this.single = true;
            return;
        }
        if (--this.regrow > 0) return;
        boolean burnt = this.isOnFire();
        int heads = this.heads() + (burnt ? -1 : this.single ? 0 : 1);
        this.setSevered(-1);
        this.setHeads(heads);
        Arrays.fill(this.wounds, 0.0F);
        if (!burnt) this.cry("hydra_regen_head", this.getSoundVolume(), 1.0F);
    }

    // ---------------------------------------------------------------- golpes

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    /** Quem fere são as cabeças, cada uma no seu tempo. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        return false;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        this.heal(level);
        if (this.strikeRest > 0) this.strikeRest--;
        if (this.blowRest > 0) this.blowRest--;
        LivingEntity target = this.getTarget();
        boolean seen = target != null && target.isAlive() && this.hasLineOfSight(target);
        if (seen) this.choose(target);
        for (int head = 0; head < this.heads(); head++) {
            if (this.acts(STRIKE, head) && this.strike[head] > 9.0F) this.land(level, target, head);
            if (this.acts(BLOW, head)) this.spit(level, seen ? target : null, head);
        }
        if (this.tickCount % 10 == 0) this.entityData.set(ACTS, this.entityData.get(ACTS) & (1 << SPEAK) - 1);
    }

    private void choose(LivingEntity target) {
        int head = this.random.nextInt(this.heads());
        if (head == this.severed() || this.acts(STRIKE, head) || this.acts(BLOW, head)) return;
        if (this.distanceTo(target) < REACH) {
            if (this.strikeRest > 0) return;
            this.strikeRest = 3;
            this.act(STRIKE, head, true);
        } else if (this.blowRest <= 0 && this.random.nextBoolean()) {
            this.blowRest = 15;
            this.blown[head] = 0;
            this.act(BLOW, head, true);
            this.cry("hydra_spit", 2.0F, 1.0F);
        }
    }

    private void land(ServerLevel level, @Nullable LivingEntity target, int head) {
        this.act(STRIKE, head, false);
        if (target == null || this.distanceTo(target) >= REACH || !this.bite(level, target, 1.0F)) return;
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 3), this);
        target.knockback(0.25, this.getX() - target.getX(), this.getZ() - target.getZ(), this.damageSources().mobAttack(this), 0.0F);
    }

    private void spit(ServerLevel level, @Nullable LivingEntity target, int head) {
        if (target == null || ++this.blown[head] > BLOW_TICKS) {
            this.act(BLOW, head, false);
            return;
        }
        if (this.blown[head] % 7 != 0) return;
        Vec3 mouth = this.at(head, 3.6, 2.3), way = target.getBoundingBox().getCenter().subtract(mouth);
        way = way.add(this.random.nextGaussian() * 0.4, this.random.nextGaussian() * 0.4, this.random.nextGaussian() * 0.4);
        BeastShot.shoot(level, IceEntities.HYDRA_BREATH, this, mouth, way);
        if (this.random.nextInt(5) == 0) this.cry("hydra_spit", this.getSoundVolume(), 1.0F);
    }

    // ---------------------------------------------------------------- o corpo, dos dois lados

    private static void toward(float[] now, float[] before, int head, boolean on, float step, float top) {
        before[head] = now[head];
        now[head] = on ? Math.min(top, now[head] + step) : Math.max(0.0F, now[head] - step);
    }

    @Override
    protected void tickBody() {
        for (int head = 0; head < MOST; head++) {
            toward(this.strike, this.strikeO, head, this.acts(STRIKE, head), 2.5F, 10.0F);
            toward(this.blow, this.blowO, head, this.acts(BLOW, head), 1.0F, 10.0F);
            toward(this.speak, this.speakO, head, this.acts(SPEAK, head), 0.1F, 1.0F);
        }
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.isDeadOrDying()) BodyPart.detach(this.parts);
        else if (this.tickCount % 10 == 1) BodyPart.attach(level, this, this.parts);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        BodyPart.detach(this.parts);
    }

    /** O pescoço cortado sangra. */
    @Override
    protected void tickShow() {
        if (this.severed() < 0) return;
        Vec3 neck = this.at(this.severed(), 2.1, 1.4);
        for (int i = 0; i < 5; i++) this.level().addParticle(IceParticles.BLOOD, neck.x + (this.random.nextDouble() - 0.5) * 0.75, neck.y, neck.z + (this.random.nextDouble() - 0.5) * 0.75, 0.0, 0.0, 0.0);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        IceLook.Heads heads = look.heads;
        heads.count = this.heads();
        heads.severed = this.severed();
        heads.dead = this.isDeadOrDying();
        for (int head = 0; head < MOST; head++) {
            heads.strike[head] = Mth.lerp(partialTick, this.strikeO[head], this.strike[head]);
            heads.breath[head] = Mth.lerp(partialTick, this.blowO[head], this.blow[head]);
            heads.speak[head] = Mth.lerp(partialTick, this.speakO[head], this.speak[head]);
        }
    }

    // ---------------------------------------------------------------- o resto

    @Override
    boolean scares(PathfinderMob other) {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Heads", this.heads());
        output.putInt("Severed", this.severed());
        output.putInt("Regrow", this.regrow);
        output.putBoolean("Single", this.single);
        for (int head = 0; head < MOST; head++) if (this.wounds[head] > 0.0F) output.putFloat("Wound" + head, this.wounds[head]);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setHeads(input.getIntOr("Heads", BORN));
        this.setSevered(Math.clamp(input.getIntOr("Severed", -1), -1, this.heads() - 1));
        this.regrow = input.getIntOr("Regrow", REGROW);
        this.single = input.getBooleanOr("Single", false);
        for (int head = 0; head < MOST; head++) this.wounds[head] = input.getFloatOr("Wound" + head, 0.0F);
    }

    @Override
    public int getAmbientSoundInterval() {
        return 100 / this.heads();
    }

    private void speak() {
        if (!this.level().isClientSide()) this.act(SPEAK, this.random.nextInt(this.heads()), true);
    }

    @Override
    public void playAmbientSound() {
        this.speak();
        super.playAmbientSound();
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        this.speak();
        super.playHurtSound(source);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("hydra_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("hydra_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("hydra_die");
    }
}
