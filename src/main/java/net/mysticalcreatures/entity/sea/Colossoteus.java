package net.mysticalcreatures.entity.sea;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * O Colossoteus: caça pelo som, e o pulso de sonar dele fere de longe. Os adultos defendem os filhotes de qualquer distância em que
 * os ouçam. Sem ninguém por perto para ver direito, às vezes salta inteiro para fora d'água.
 */
public final class Colossoteus extends Leviathan {
    private static final int BABY = OWN, CHILDHOOD = 72000;
    private static final EntityDimensions CALF = EntityDimensions.scalable(1.0F, 1.0F);
    private static final double HEARING = 128.0;
    private static final float CALF_HEALTH = 60.0F, CALF_DAMAGE = 5.0F, WITH_CALF = 0.3F;
    /** De que distância se vê o salto: longe demais para alcançar, perto o bastante para espantar. */
    private static final double SEEN_FROM = 26.0, SEEN_TO = 110.0;
    private int childhood, sonar = 100, breach = 2400;

    public Colossoteus(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new Flee());
        this.goalSelector.addGoal(2, new FollowMother());
        // o chamado do filhote ferido passa na frente de tudo, e se ouve de longe
        this.targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, (other, level) -> huntable(other) && other.hasEffect(SeaEffects.MOTHERS_CALL)) {
            @Override
            protected double getFollowDistance() {
                return HEARING;
            }
        });
    }

    // ---------------------------------------------------------------- filhote

    @Override
    public boolean isBaby() {
        return this.marked(BABY);
    }

    @Override
    public void setBaby(boolean baby) {
        if (baby == this.isBaby()) return;
        this.mark(BABY, baby);
        this.childhood = baby ? CHILDHOOD : 0;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(baby ? CALF_HEALTH : this.kind().health);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(baby ? CALF_DAMAGE : this.kind().damage);
        this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(baby ? 0.2 : 1.0);
        this.setHealth(this.getMaxHealth());
        this.refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return this.isBaby() ? CALF : super.getDefaultDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (this.level().isClientSide() && this.getBbWidth() > 2.0F == this.isBaby()) this.refreshDimensions();
    }

    /** Uma mãe em cada tantas nasce com o filhote do lado. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        if (reason == EntitySpawnReason.NATURAL && !this.isBaby() && this.random.nextFloat() < WITH_CALF && this.getType().create(level.getLevel(), EntitySpawnReason.BREEDING) instanceof Colossoteus calf) {
            calf.snapTo(this.getX() + 4.0, this.getY() + 1.0, this.getZ(), this.getYRot(), 0.0F);
            calf.setBaby(true);
            level.addFreshEntity(calf);
        }
        return data;
    }

    /** Quem fere o filhote fica com o chamado da mãe por dez segundos. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isBaby() && source.getEntity() instanceof LivingEntity foe && !(foe instanceof Leviathan)) {
            foe.addEffect(new MobEffectInstance(SeaEffects.MOTHERS_CALL, 200), this);
            for (Colossoteus adult : level.getEntitiesOfClass(Colossoteus.class, this.getBoundingBox().inflate(HEARING), other -> !other.isBaby() && other.isAlive())) if (huntable(foe)) adult.setTarget(foe);
        }
        return hurt;
    }

    @Override
    protected @Nullable String lootName() {
        return this.isBaby() ? "colossoteus_calf" : null;
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return this.isBaby() ? 8 : super.getBaseExperienceReward(level);
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * (this.isBaby() ? 1.6F : 1.0F);
    }

    /** O filhote só morde quem o feriu; quem caça são os adultos. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(this.isBaby() ? null : target);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Childhood", this.childhood);
        output.putInt("Breach", this.breach);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        int left = input.getIntOr("Childhood", 0);
        if (left > 0) this.setBaby(true);
        super.readAdditionalSaveData(input);
        this.childhood = left;
        this.breach = input.getIntOr("Breach", 2400);
    }

    // ---------------------------------------------------------------- golpes

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.COLOSSOTEUS_ATTACK;
    }

    @Override
    protected int biteTick() {
        return 7;
    }

    @Override
    protected @Nullable MowzAnim roarAnim() {
        return this.isBaby() ? null : MowzAnim.COLOSSOTEUS_ROAR;
    }

    @Override
    protected void roars(boolean near) {
        this.roar(near ? "colossoteus_roar" : "colossoteus_roar_far", near ? 3.0F : 6.0F, 1.0F);
    }

    public boolean isBreaching() {
        return this.anim() == MowzAnim.COLOSSOTEUS_BREACH;
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.COLOSSOTEUS_BREACH;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.isBaby()) {
            if (--this.childhood <= 0) this.setBaby(false);
            return;
        }
        LivingEntity target = this.getTarget();
        if (this.sonar > 0) this.sonar--;
        if (target != null && this.sonar <= 0 && this.idle() && this.isInWater() && target.isInWater()) {
            double far = this.distanceTo(target);
            if (far > 8.0 && far < 40.0 && Math.abs(this.angleTo(target)) < 60.0F && this.hasLineOfSight(target)) {
                this.sonar = 120 + this.random.nextInt(100);
                this.animate(MowzAnim.COLOSSOTEUS_SONAR);
            }
        }
        if (this.breach > 0) this.breach--;
        else if (target == null && this.idle() && this.tickCount % 20 == 0 && this.mayBreach(level)) {
            this.breach = 6000 + this.random.nextInt(6000);
            this.leap();
        }
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        super.onAnim(level, anim, tick);
        LivingEntity target = this.getTarget();
        if (anim == MowzAnim.COLOSSOTEUS_SONAR && tick == 10 && target != null) {
            this.roar("colossoteus_sonar", 3.0F, 1.0F);
            Sonar.send(level, this, this.mouth(), target.getBoundingBox().getCenter());
        }
        if (anim != MowzAnim.COLOSSOTEUS_BREACH) return;
        // o corpo do desenho sai e volta; o de verdade espera na tona
        this.setDeltaMovement(Vec3.ZERO);
        if (tick == 2 || tick == 46) this.splash(level, tick == 2 ? 1.5F : 2.5F);
        if (tick == 4) this.roar("colossoteus_die", 6.0F, 0.6F);
        if (tick == 90) this.roar("colossoteus_roar_far", 6.0F, 1.0F);
    }

    /** O mar é fundo aqui, o céu está aberto, e quem está vendo está longe. */
    private boolean mayBreach(ServerLevel level) {
        double top = this.surface(this.position());
        BlockPos sky = BlockPos.containing(this.getX(), top + 1.0, this.getZ());
        if (!this.isInWater() || !level.canSeeSky(sky) || !deep(level, sky.below(2), 16)) return false;
        Player watcher = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), SEEN_TO, false);
        return watcher != null && watcher.distanceToSqr(this) > SEEN_FROM * SEEN_FROM;
    }

    private void leap() {
        this.setPos(this.getX(), this.surface(this.position()) - this.getBbHeight(), this.getZ());
        this.setXRot(0.0F);
        this.animate(MowzAnim.COLOSSOTEUS_BREACH);
    }

    private void splash(ServerLevel level, float power) {
        double top = this.surface(this.position()) + 0.2;
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), top, this.getZ(), 200, 4.0, 0.5, 4.0, 0.4);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), this.getX(), top, this.getZ(), 60, 3.5, 0.5, 3.5, 0.3);
        this.playSound(this.getSwimHighSpeedSplashSound(), power * 2.0F, 0.5F);
    }

    /** Depois do salto, volta para o fundo de onde veio. */
    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        super.onAnimEnd(level, anim);
        if (anim == MowzAnim.COLOSSOTEUS_BREACH) this.setPos(this.getX(), this.getY() - 8.0, this.getZ());
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        if (this.isBreaching()) {
            look.form = 2;
            look.pitch = 0.0F;
        }
    }

    // ---------------------------------------------------------------- objetivos

    /** O filhote ferido foge de quem o feriu. */
    private final class Flee extends Goal {
        private int left;

        Flee() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Colossoteus self = Colossoteus.this;
            return self.isBaby() && self.isInWater() && self.getLastHurtByMob() != null && self.tickCount - self.getLastHurtByMobTimestamp() < 60;
        }

        @Override
        public boolean canContinueToUse() {
            return this.left > 0 && Colossoteus.this.isInWater();
        }

        @Override
        public void start() {
            this.left = 80;
        }

        @Override
        public void tick() {
            this.left -= 2;
            Colossoteus self = Colossoteus.this;
            LivingEntity foe = self.getLastHurtByMob();
            Vec3 way = foe == null ? self.getLookAngle() : self.position().subtract(foe.position()).multiply(1.0, 0.3, 1.0);
            way = way.lengthSqr() < 0.01 ? self.getLookAngle() : way.normalize();
            self.goTo(self.getX() + way.x * 8.0, self.getY() + way.y * 8.0, self.getZ() + way.z * 8.0, 1.6);
        }
    }

    /** O filhote não se afasta do adulto mais perto. */
    private final class FollowMother extends Goal {
        private @Nullable Colossoteus mother;

        FollowMother() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Colossoteus self = Colossoteus.this;
            if (!self.isBaby() || !self.isInWater() || self.random.nextInt(reducedTickDelay(20)) != 0) return false;
            this.mother = null;
            for (Colossoteus adult : self.level().getEntitiesOfClass(Colossoteus.class, self.getBoundingBox().inflate(48.0), other -> !other.isBaby() && other.isAlive()))
                if (this.mother == null || self.distanceToSqr(adult) < self.distanceToSqr(this.mother)) this.mother = adult;
            return this.canContinueToUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.mother != null && this.mother.isAlive() && !this.mother.isBreaching() && Colossoteus.this.distanceToSqr(this.mother) > 49.0;
        }

        @Override
        public void tick() {
            if (this.mother != null) Colossoteus.this.goTo(this.mother.getX(), this.mother.getY() + 1.5, this.mother.getZ(), 1.4);
        }
    }
}
