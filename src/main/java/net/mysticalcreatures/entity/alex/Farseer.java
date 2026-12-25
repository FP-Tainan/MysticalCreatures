package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * O vidente das terras distantes: ninguém o vê até chegar perto; então um rasgo de estática se abre e ele sai de lá. De longe queima com
 * o raio do olho, que a cegueira apaga; de perto golpeia com as quatro mãos.
 */
public final class Farseer extends AlexCreature {
    private static final EntityDataAccessor<Integer> AIM = SynchedEntityData.defineId(Farseer.class, EntityDataSerializers.INT);
    /** A que distância alguém o faz aparecer, e quão longe do começo do mundo ele vive. */
    private static final double NOTICE = 9.0;
    public static final int FAR_LANDS = 2000;
    private static final int CHARGE = 10, HISTORY = 24, HANDS = 4;
    private static final float LEAST_BURN = 6.0F, BURN_SHARE = 0.1F;
    private final Vec3[] past = new Vec3[HISTORY];
    private final float[] pastYaw = new float[HISTORY], clasp = new float[HANDS], claspBefore = new float[HANDS], strike = new float[HANDS], strikeBefore = new float[HANDS];
    private @Nullable Vec3 course;
    private boolean melee;
    private int patience = 100, rest, shots, pause, blow, beam, beamBefore;

    public Farseer(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Só nas terras distantes: a tantos blocos do ponto onde o mundo começa. */
    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        LevelData.RespawnData start = level.getLevel().getRespawnData();
        double x = pos.getX() - start.pos().getX(), z = pos.getZ() - start.pos().getZ();
        return x * x + z * z >= (double) FAR_LANDS * FAR_LANDS;
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (other, level) -> this.isOut() && huntable(other)));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIM, 0);
    }

    /** Já saiu do rasgo. */
    public boolean isOut() {
        return this.marked(ACTIVE);
    }

    public void comeOut() {
        this.mark(ACTIVE, true);
    }

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return this.isOut();
    }

    @Override
    public boolean isPickable() {
        return this.isOut() && super.isPickable();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return (this.isOut() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, damage);
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (!this.isOut()) {
            this.setDeltaMovement(Vec3.ZERO);
            Player near = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), NOTICE, other -> !other.isSpectator());
            if (near == null) return;
            this.face(near, 360.0F);
            if (!this.idle()) return;
            this.animate(MowzAnim.FARSEER_EMERGE);
            this.voice("farseer_emerge", 1.5F, 1.0F);
            return;
        }
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        this.mark(SIDE, target != null);
        if (this.rest > 0) this.rest--;
        if (this.pause > 0) this.pause--;
        if (target == null) {
            this.dim();
            this.setStore(0);
            this.drift();
            return;
        }
        this.face(target, 20.0F);
        if (--this.patience <= 0) {
            this.melee = !this.melee;
            this.patience = 100;
        }
        if (this.melee) this.maul(level, target);
        else this.gaze(level, target);
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        if (anim == MowzAnim.FARSEER_EMERGE) this.comeOut();
    }

    private void drift() {
        if (this.course == null || this.course.distanceToSqr(this.position()) < 1.0 || this.horizontalCollision || this.tickCount % 200 == 0) {
            double height = this.getY() - this.ground(this.position());
            this.course = this.airAround(this.position(), 3.0, 10.0, height > 5.0 ? -4.0 : -0.5, height < 2.0 ? 3.0 : 1.0);
        }
        if (this.course != null) this.glide(this.course, 0.14, 0.05, 6.0F);
    }

    /** Vagueia de um lado a outro enquanto se mantém a esta distância dele. */
    private void hover(LivingEntity target, double away, double speed) {
        Vec3 out = this.position().subtract(target.position()).horizontal();
        out = out.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : out.normalize();
        double sway = Math.sin(this.tickCount * 0.08) * 2.5, bob = Math.cos(this.tickCount * 0.11) * 0.8;
        Vec3 to = target.position().add(out.x * away - out.z * sway, 0.6 + bob + away * 0.12, out.z * away + out.x * sway);
        this.glide(to, speed, 0.12, 0.0F);
    }

    private void dim() {
        this.mark(FLAG, false);
        this.beam = 0;
    }

    /** O raio: carrega, queima, e depois de uma série descansa. */
    private void gaze(ServerLevel level, LivingEntity target) {
        this.hover(target, 9.0, 0.3);
        this.setStore(0);
        boolean clear = this.distanceToSqr(target) > 4.0 && !this.hasEffect(MobEffects.BLINDNESS) && this.isOpen(target.getEyePosition());
        if (!clear || this.rest > 0 || this.pause > 0) {
            this.dim();
            return;
        }
        this.entityData.set(AIM, target.getId());
        this.mark(FLAG, true);
        if (this.beam < CHARGE) return;
        this.voice("farseer_beam", 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        if (this.wound(level, target, Math.max(LEAST_BURN, target.getMaxHealth() * BURN_SHARE) + this.random.nextInt(2))) this.patience = 100;
        this.dim();
        this.pause = 8;
        if (++this.shots < 3 + this.random.nextInt(4)) return;
        this.shots = 0;
        this.rest = 80 + this.random.nextInt(41);
        this.melee = true;
        this.patience = 100;
    }

    /** As quatro mãos, uma de cada vez. */
    private void maul(ServerLevel level, LivingEntity target) {
        this.dim();
        this.hover(target, 1.6, 0.42);
        if (this.blow > 0) this.blow--;
        if (this.distanceTo(target) >= 4.0F || !this.isOpen(target.getBoundingBox().getCenter())) {
            this.setStore(0);
            return;
        }
        if (this.blow > 0) return;
        this.blow = 10;
        this.setStore(1 << this.random.nextInt(HANDS));
        if (this.wound(level, target, 5.0F + this.random.nextInt(5))) this.patience = Math.min(200, this.patience + 20);
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.ANGRY, this.marked(SIDE), 1.0F, 5.0F);
        this.beamBefore = this.beam;
        this.beam = this.marked(FLAG) ? Math.min(CHARGE, this.beam + 1) : 0;
        for (int i = 0; i < HANDS; i++) {
            this.claspBefore[i] = this.clasp[i];
            this.strikeBefore[i] = this.strike[i];
            // cada mão se fecha e se abre no seu tempo
            this.clasp[i] = step(this.clasp[i], (this.tickCount + this.getId() * 7 + i * 37) % 110 < 14);
            this.strike[i] = step(this.strike[i], (this.store() >> i & 1) != 0);
        }
        System.arraycopy(this.past, 0, this.past, 1, HISTORY - 1);
        System.arraycopy(this.pastYaw, 0, this.pastYaw, 1, HISTORY - 1);
        this.past[0] = this.position();
        this.pastYaw[0] = this.yBodyRot;
        if (this.level().isClientSide() && this.anim() == MowzAnim.FARSEER_EMERGE) this.level().addParticle(ParticleTypes.REVERSE_PORTAL, this.getRandomX(1.0), this.getRandomY(), this.getRandomZ(1.0), 0.0, 0.0, 0.0);
    }

    private static float step(float now, boolean on) {
        return Math.clamp(now + (on ? 1.0F : -1.0F), 0.0F, 5.0F);
    }

    /** Quanto o corpo andou desde então, medido na frente dele: direita, alto e frente, em blocos. */
    private Vec3 lag(int ticks, float partialTick) {
        Vec3 old = this.past[ticks], older = this.past[Math.min(HISTORY - 1, ticks + 1)];
        if (old == null || older == null) return Vec3.ZERO;
        Vec3 way = older.lerp(old, partialTick).subtract(this.getPosition(partialTick));
        if (way.lengthSqr() > 16.0) return Vec3.ZERO;
        double yaw = Math.toRadians(this.yBodyRot), sin = Math.sin(yaw), cos = Math.cos(yaw);
        return new Vec3(-way.x * cos - way.z * sin, way.y, -way.x * sin + way.z * cos);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        AlexLook alex = look.alex;
        boolean emerges = this.anim() == MowzAnim.FARSEER_EMERGE;
        float tick = this.animTick() + partialTick;
        alex.emerge = emerges ? Math.clamp(tick / MowzAnim.FARSEER_EMERGE.ticks, 0.0F, 1.0F) : 0.0F;
        // na segunda metade do rasgo é que ele se forma; a parada de vitrine aparece inteira
        alex.opacity = this.isOut() || this.isNoAi() && !emerges ? 1.0F : emerges ? Math.clamp(alex.emerge * 2.0F - 1.0F, 0.0F, 1.0F) : 0.0F;
        for (int i = 0; i < HANDS; i++) {
            alex.strike[i] = Mth.lerp(partialTick, this.strikeBefore[i], this.strike[i]);
            alex.clasp[i] = Math.max(alex.strike[i], Mth.lerp(partialTick, this.claspBefore[i], this.clasp[i]));
        }
        alex.arms = this.lag(4, partialTick);
        alex.hands = alex.chest = this.lag(8, partialTick);
        alex.waist = this.lag(12, partialTick);
        alex.armYaw = Mth.wrapDegrees(this.pastYaw[5] - this.pastYaw[0]);
        if (this.marked(SIDE)) alex.shake = new Vec3(this.random.nextFloat() - 0.5F, this.random.nextFloat() - 0.5F, this.random.nextFloat() - 0.5F);
        if (this.isOut() && alex.waist.lengthSqr() > 0.04) {
            Vec3 old = this.past[6];
            alex.ghost = old == null ? null : old.subtract(this.getPosition(partialTick));
        }
        if (this.marked(FLAG) && this.level().getEntity(this.entityData.get(AIM)) instanceof LivingEntity target) {
            alex.laser = Mth.lerp(partialTick, this.beamBefore, this.beam) / CHARGE;
            look.alex.to = target.getEyePosition(partialTick).subtract(this.getPosition(partialTick));
            look.alex.from = new Vec3(0.0, this.getEyeHeight(), 0.0);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Out", this.isOut());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        if (input.getBooleanOr("Out", false)) this.comeOut();
    }

    /** Escondido, nem voz ele tem. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isOut() ? super.getAmbientSound() : null;
    }
}
