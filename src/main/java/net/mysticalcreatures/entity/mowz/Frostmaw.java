package net.mysticalcreatures.entity.mowz;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.fangs.FangEffects;
import net.mysticalcreatures.item.MowzItems;
import org.jspecify.annotations.Nullable;

/**
 * O Frostmaw: a fera da neve que dorme abraçada ao cristal de gelo. Com ele, sopra gelo e cospe bolas geladas; quem o rouba
 * (invisível, ou no criativo) a acorda furiosa e só com as garras.
 */
public class Frostmaw extends MowzieCreature {
    private static final int NO_CRYSTAL = OWN;
    private static final float SHIELD_BREAK = 20.0F;
    private int breathWait, ballWait, slamWait, dodgeWait, bored, bruises;
    private boolean breathNext, wasFalling, mayDodge;
    private float dodgeYaw;
    private Vec3 aim = Vec3.ZERO;
    /** Quanto cada pata acha o chão mais fundo que o corpo: atrás esquerda, atrás direita, frente esquerda, frente direita. */
    private final float[] legs = new float[4], legsO = new float[4];

    public Frostmaw(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Lumber(this);
        this.setYRot(this.random.nextFloat() * 360.0F);
        this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    /** Vira sete graus por tick. */
    private static final class Lumber extends MoveControl<Frostmaw> {
        Lumber(Frostmaw mob) {
            super(mob);
        }

        @Override
        protected float rotlerp(float from, float to, float max) {
            return super.rotlerp(from, to, 7.0F);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, null));
    }

    @Override
    protected BossEvent.@Nullable BossBarColor barColor() {
        return BossEvent.BossBarColor.WHITE;
    }

    @Override
    public String music() {
        return "frostmaw_theme";
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.FROST_DIE;
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim != MowzAnim.NONE && anim != MowzAnim.FROST_ROAR && anim != MowzAnim.FROST_LAND || !this.isAwake();
    }

    public boolean isAwake() {
        return this.marked(ACTIVE);
    }

    public boolean hasCrystal() {
        return !this.marked(NO_CRYSTAL);
    }

    public void setCrystal(boolean has) {
        this.mark(NO_CRYSTAL, !has);
    }

    /** Dormindo com o cristal ele nunca some; sem ele, some como os outros. */
    @Override
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || this.hasCrystal();
    }

    // ---------------------------------------------------------------- a vida

    private void wake() {
        this.animate(this.hasCrystal() ? MowzAnim.FROST_ACTIVATE : MowzAnim.FROST_ACTIVATE_NO_CRYSTAL);
        this.mark(ACTIVE, true);
    }

    private boolean waking() {
        return this.anim() == MowzAnim.FROST_ACTIVATE || this.anim() == MowzAnim.FROST_ACTIVATE_NO_CRYSTAL;
    }

    @Override
    public void tick() {
        super.tick();
        for (Player player : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(3.8), other -> this.distanceTo(other) <= 3.8F + other.getBbWidth() / 2.0F && !other.isSpectator())) {
            double angle = Mth.atan2(player.getZ() - this.getZ(), player.getX() - this.getX());
            player.setDeltaMovement(0.1 * Math.cos(angle), player.getDeltaMovement().y, 0.1 * Math.sin(angle));
        }
        if (this.isAwake() && !this.waking()) this.settleLegs();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target != null && !target.isAlive()) this.setTarget(target = null);
        if (this.isAwake() && !this.waking()) this.fight(level, target);
        else this.sleep(level, target);
        this.mark(MUSIC, target instanceof Player && this.isAwake());
        if (this.breathWait > 0) this.breathWait--;
        if (this.ballWait > 0) this.ballWait--;
        if (this.slamWait > 0) this.slamWait--;
        if (this.dodgeWait > 0) this.dodgeWait--;
        if (this.bruises > 0 && this.tickCount % 7 == 0) this.bruises--;
        double dx = this.getX() - this.xo, dz = this.getZ() - this.zo;
        if (this.tickCount % 16 == 5 && dx * dx + dz * dz > 0.0025 && this.isAwake()) {
            this.sound("frostmaw.step", 3.0F, 0.8F + this.random.nextFloat() * 0.2F);
            this.shake(level, 20.0F, 0.03F, 0, 10);
        }
        if (this.tickCount % 118 == 1 && !this.isAwake()) this.sound("frostmaw.breath" + (1 + this.random.nextInt(2)), 1.5F, 1.1F + this.random.nextFloat() * 0.1F);
    }

    /** Dormindo (ou se levantando): sara, e acorda com quem chega a oito blocos ou mexe no cristal. */
    private void sleep(ServerLevel level, @Nullable LivingEntity target) {
        this.getNavigation().stop();
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        this.yBodyRot = this.yBodyRotO;
        if (this.waking()) return;
        this.heal(0.3F);
        if (target != null && target.hasEffect(MobEffects.INVISIBILITY)) this.setTarget(target = null);
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
        if (this.idle() && !peaceful && target != null && this.around(8.0, 8.0).stream().anyMatch(other -> huntable(other) && this.canAttack(other))) {
            this.wake();
            return;
        }
        if (!this.hasCrystal() || this.tickCount <= 20 || !this.idle()) return;
        Vec3 crystal = this.ahead(1.6, 1.8, 0.4);
        for (Player player : level.players()) {
            if (player.position().distanceTo(crystal) > 1.8 || !player.isCreative() && !player.isInvisible() || player.isSpectator() || player.getInventory().getFreeSlot() < 0) continue;
            player.getInventory().add(new ItemStack(MowzItems.ICE_CRYSTAL));
            this.setCrystal(false);
            if (!peaceful) this.wake();
            break;
        }
    }

    private void fight(ServerLevel level, @Nullable LivingEntity target) {
        if (this.fallDistance > 0.2 && !this.onGround() && this.getLastDamageSource() != null && !this.getLastDamageSource().is(DamageTypes.LAVA)) this.wasFalling = true;
        if (this.onGround() && this.wasFalling && this.anim() != MowzAnim.FROST_DODGE) {
            if (this.idle()) this.animate(MowzAnim.FROST_LAND);
            this.wasFalling = false;
        }
        if (target == null) {
            if (++this.bored > 1200 || level.getDifficulty() == Difficulty.PEACEFUL) {
                this.bored = 0;
                if (this.idle()) {
                    this.animate(MowzAnim.FROST_DEACTIVATE);
                    this.mark(ACTIVE, false);
                }
            }
            return;
        }
        this.bored = 0;
        float reach = this.reach();
        if (this.bruises >= 16) this.mayDodge = true;
        if (target.hasEffect(FangEffects.FROZEN)) this.mayDodge = false;
        if (reach < 4.0F && this.mayDodge && this.idle()) {
            this.mayDodge = false;
            this.dodgeWait = 200;
            this.bruises = 0;
            if (this.hasCrystal()) this.breathNext = true;
            this.breathWait = 0;
            this.animate(MowzAnim.FROST_DODGE);
        }
        if (reach > 5.5F && (this.anim() != MowzAnim.FROST_ICE_BREATH || reach >= 7.5F)) this.getNavigation().moveTo(target, this.anim() == MowzAnim.FROST_SLAM ? 0.95 : 1.0);
        else if (Math.abs(this.angleTo(target)) > 15.0F && this.getNavigation().isDone() && this.anim() != MowzAnim.FROST_ICE_BREATH) this.getNavigation().moveTo(target, 0.85);
        else if (reach <= 5.5F && Math.abs(this.angleTo(target)) <= 15.0F) this.getNavigation().stop();
        boolean footing = this.onGround() || this.isInWater();
        if (reach <= 8.5F && this.idle() && this.slamWait <= 0 && this.random.nextInt(4) == 0 && this.getHealth() < this.getMaxHealth() * 0.6F) {
            this.animate(MowzAnim.FROST_SLAM);
            this.slamWait = 500;
        }
        if (reach <= 6.5F && this.idle() && !this.breathNext) this.animate(this.random.nextInt(4) == 0 ? MowzAnim.FROST_SWIPE_TWICE : MowzAnim.FROST_SWIPE);
        if (reach <= 13.5F && this.idle() && this.breathWait <= 0 && this.hasCrystal() && footing) {
            this.animate(MowzAnim.FROST_ICE_BREATH);
            this.breathWait = 260;
            this.breathNext = false;
        }
        if (reach >= 14.5F && this.idle() && this.ballWait <= 0 && this.hasCrystal() && footing) {
            this.animate(MowzAnim.FROST_ICE_BALL);
            this.ballWait = 200;
        }
    }

    /** De onde sai o sopro. */
    Vec3 mouth() {
        Vec3 look = Vec3.directionFromRotation(this.getXRot(), this.getYHeadRot());
        return this.ahead(2.3, 0.0, 2.65).add(look);
    }

    // ---------------------------------------------------------------- os golpes

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        switch (anim) {
            case FROST_SWIPE, FROST_SWIPE_TWICE -> {
                boolean twice = anim == MowzAnim.FROST_SWIPE_TWICE;
                if (target != null) this.getLookControl().setLookAt(target, 30.0F, 30.0F);
                if (tick == 1) this.mark(SIDE, this.random.nextBoolean());
                if (tick == 3) this.growl();
                if (tick == 6) this.sound("frostmaw.whoosh", 2.0F, 0.8F);
                if (tick == 16 && twice) this.sound("frostmaw.whoosh", 2.0F, 0.7F);
                if (tick == 9) this.sweep(level, 6.5, 6.0, 135.0F, 1.0F, twice ? 1.0F : 2.0F, 0.0F);
                if (tick == 21 && twice) this.sweep(level, 6.5, 6.0, 135.0F, 1.0F, 1.0F, 5.0F);
            }
            case FROST_ROAR -> {
                if (tick == 10) this.roar(level);
                if (tick >= 8 && tick < 65) this.blow();
            }
            case FROST_LAND -> {
                if (tick == 3) this.sound("frostmaw.land", 3.0F, 0.9F);
            }
            case FROST_SLAM -> {
                if (target != null) this.getLookControl().setLookAt(target, 30.0F, 30.0F);
                if (tick == 82) {
                    this.sound("frostmaw.living1", 2.0F, 1.0F);
                    this.growl();
                    this.sound("frostmaw.whoosh", 2.0F, 0.7F);
                } else if (tick == 87) {
                    this.slam(level);
                }
            }
            case FROST_DODGE -> {
                this.getNavigation().stop();
                if (target != null) this.getLookControl().setLookAt(target, 30.0F, 30.0F);
                if (tick == 2) {
                    double angle = target == null ? Math.toRadians(this.yBodyRot + 90.0F) : Mth.atan2(target.getZ() - this.getZ(), target.getX() - this.getX());
                    this.dodgeYaw = (float) (angle + Math.PI + Math.toRadians(this.random.nextFloat() * 150.0F - 75.0F));
                } else if (tick == 6 && (this.onGround() || this.isInLava() || this.isInWater())) {
                    Vec3 way = this.getDeltaMovement();
                    this.setDeltaMovement(way.x + 1.7 * Math.cos(this.dodgeYaw), 0.6, way.z + 1.7 * Math.sin(this.dodgeYaw));
                }
            }
            case FROST_ICE_BREATH -> {
                this.face(target, 30.0F);
                if (tick == 13) level.addFreshEntity(IceBreath.of(this));
            }
            case FROST_ICE_BALL -> {
                if (target != null) this.getLookControl().setLookAt(target, 15.0F, 15.0F);
                if (tick == 1) this.sound("frostmaw.iceballcharge", 2.0F, 0.9F);
                if (tick == 32 && target != null) this.aim = new Vec3(target.getX(), target.getY(0.5), target.getZ());
                if (tick == 33) this.spit(level, target);
            }
            case FROST_ACTIVATE, FROST_ACTIVATE_NO_CRYSTAL -> {
                boolean crystal = anim == MowzAnim.FROST_ACTIVATE;
                int roar = crystal ? 52 : 34;
                if (tick == 1) this.sound("frostmaw.wakeup", 1.0F, 1.0F);
                if (tick == 18 && crystal) this.sound("frostmaw.attack1", 1.5F, 1.0F);
                if (tick == roar) this.roar(level);
                if (tick >= roar - 1 && tick < roar + 56) this.blow();
            }
            case FROST_DIE -> {
                if (tick == 5) this.sound("frostmaw.die", 2.5F, 1.0F);
                else if (tick == 53) this.sound("frostmaw.land", 2.5F, 1.0F);
            }
            default -> { }
        }
    }

    private void growl() {
        this.sound("frostmaw.attack" + (1 + this.random.nextInt(4)), 2.0F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    private void roar(ServerLevel level) {
        this.sound("frostmaw.roar", 4.0F, 1.0F);
        this.shake(level, 45.0F, 0.03F, 60, 20);
    }

    /** O rugido com o cristal empurra quem está a dez blocos. */
    private void blow() {
        if (!this.hasCrystal()) return;
        for (LivingEntity other : this.around(10.0, 3.0)) {
            double angle = Mth.atan2(other.getZ() - this.getZ(), other.getX() - this.getX()), far = this.distanceTo(other) - 4.0, push = Math.min(1.0 / (far * far), 1.0);
            other.setDeltaMovement(other.getDeltaMovement().add(push * Math.cos(angle), 0.0, push * Math.sin(angle)));
            other.needsSync = true;
        }
    }

    /** As duas mãos no chão, quatro blocos à frente: quatro vezes a força dele. */
    private void slam(ServerLevel level) {
        this.sound("frostmaw.land", 3.0F, 1.0F);
        Vec3 at = this.ahead(4.0, 0.0, 0.0);
        puff(level, Puff.ring(0xFFFFFF, 17.0, 60).onGround(), at.add(0.0, 0.2, 0.0), Vec3.ZERO);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.5), other -> other != this && other.distanceToSqr(at) <= 9.0)) this.strike(level, other, 4.0F, 1.0F, SHIELD_BREAK);
        Shake.send(level, at, 30.0F, 0.1F, 0, 20);
    }

    /** Cospe para onde o alvo vai estar quando a bola chegar. */
    private void spit(ServerLevel level, @Nullable LivingEntity target) {
        this.sound("frostmaw.iceballshoot", 2.0F, 0.7F);
        Vec3 from = this.ahead(2.0, 0.0, 1.9).add(Vec3.directionFromRotation(this.getXRot(), this.getYHeadRot())), way = this.getLookAngle();
        if (target != null) {
            Vec3 now = new Vec3(target.getX(), target.getY(0.5), target.getZ()), drift = now.subtract(this.aim).scale(this.reach() / 1.6 * 0.95);
            way = now.add(drift.x, 0.0, drift.z).subtract(from.add(0.0, 0.25, 0.0)).normalize();
        }
        level.addFreshEntity(IceBall.of(this, from, way.scale(1.6)));
    }

    // ---------------------------------------------------------------- partículas

    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        boolean roaring = anim == MowzAnim.FROST_ROAR && tick >= 8 && tick < 65 || anim == MowzAnim.FROST_ACTIVATE && tick >= 51 && tick < 108;
        if (roaring && this.hasCrystal() && tick % 12 == 0) {
            for (int i = 0; i < 30; i++) {
                double angle = i * Math.PI * 2.0 / 15.0, speed = i < 15 ? 0.45 : 0.325;
                this.level().addParticle(Puff.cloud(0xBFBFFF, i < 15 ? 40.0 : 35.0, 22, true).moving(1.0, 0.0, 0.0), this.getX(), this.getY() + 1.0, this.getZ(), speed * Math.cos(angle), 0.0, speed * Math.sin(angle));
            }
        }
        if (!this.hasCrystal()) return;
        if (anim == MowzAnim.FROST_ICE_BALL && tick < 12) {
            Vec3 mouth = this.ahead(3.3, 0.0, 2.6);
            for (int i = 0; i < 14; i++) {
                Vec3 from = new Vec3(3.5, 0.0, 0.0).yRot(this.random.nextFloat() * 6.28F).xRot(this.random.nextFloat() * 6.28F);
                float white = 0.75F + this.random.nextFloat() * 0.15F;
                boolean cloud = i < 6;
                double speed = cloud ? -0.05 : -0.07;
                this.level().addParticle(cloud ? Puff.cloud(Puff.rgb(white, white, 1.0), 5.0 + this.random.nextFloat() * 15.0, 30, false).moving(1.0, 0.0, 0.0) : Puff.snow(40),
                        mouth.x + from.x, mouth.y + from.y, mouth.z + from.z, from.x * speed, from.y * speed, from.z * speed);
            }
        }
        boolean first = (anim == MowzAnim.FROST_SWIPE || anim == MowzAnim.FROST_SWIPE_TWICE) && tick > 8 && tick < 14;
        if (first || anim == MowzAnim.FROST_SWIPE_TWICE && tick > 19 && tick < 25) this.frostTrail(tick - (first ? 9 : 20), first == this.marked(SIDE));
    }

    /** O rastro de frio da mão que passa, da direita para a esquerda ou ao contrário. */
    private void frostTrail(int step, boolean right) {
        for (int i = 0; i < 6; i++) {
            double angle = Math.toRadians((right ? 1.0 : -1.0) * (75.0 - 30.0 * (step + i / 6.0))), far = 4.6;
            Vec3 hand = this.ahead(Math.cos(angle) * far, Math.sin(angle) * far, 1.0 + 0.25 * step);
            for (int n = 0; n < 6; n++) {
                boolean snow = n < 4;
                float white = 0.8F + this.random.nextFloat() * 0.1F;
                this.level().addParticle(snow ? Puff.snow(40) : Puff.cloud(Puff.rgb(white, white, 1.0), 10.0 + this.random.nextDouble() * 10.0, 40, false),
                        hand.x + this.random.nextFloat() - 0.5, hand.y + this.random.nextFloat() - 0.5, hand.z + this.random.nextFloat() - 0.5, 0.0, snow ? -0.01 : 0.0, 0.0);
            }
        }
    }

    // ---------------------------------------------------------------- as patas no desnível

    private static final double[][] FEET = {{-1.0, 1.5}, {-1.0, -1.5}, {1.0, 2.0}, {1.0, -2.0}};

    private void settleLegs() {
        double yaw = Math.toRadians(this.yBodyRot);
        for (int i = 0; i < 4; i++) {
            this.legsO[i] = this.legs[i];
            double x = this.getX() + Math.cos(yaw) * FEET[i][1] - Math.sin(yaw) * FEET[i][0], z = this.getZ() + Math.sin(yaw) * FEET[i][1] + Math.cos(yaw) * FEET[i][0];
            this.legs[i] = this.settle(x, this.getY(), z, this.legs[i]);
        }
    }

    private float settle(double x, double y, double z, float height) {
        BlockPos pos = BlockPos.containing(x, y + 0.001, z);
        float gap = this.gap(pos);
        gap = 1.0F - gap < 0.001F ? this.gap(pos.below()) + (float) (y - Math.floor(y)) : (float) (gap - (1.0 - (y - Math.floor(y))));
        if (this.onGround() && height <= gap) return Math.min(height + 0.3F, gap);
        return height > 0.0F ? Math.max(height - 0.4F, gap) : height;
    }

    private float gap(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        net.minecraft.world.phys.shapes.VoxelShape shape = state.getBlockSupportShape(this.level(), pos);
        return 1.0F - (shape.isEmpty() ? 0.0F : Math.min((float) shape.bounds().maxY, 1.0F));
    }

    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        look.flag = this.hasCrystal();
        for (int i = 0; i < 4; i++) look.values[i] = Mth.lerp(partialTick, this.legsO[i], this.legs[i]);
        look.values[4] = FangEffects.helpless(this) ? 1.0F : 0.0F;
    }

    // ---------------------------------------------------------------- dor

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.IS_FALL)) return false;
        if (source.is(DamageTypes.LAVA) && this.idle() && this.isAwake()) this.animate(MowzAnim.FROST_DODGE);
        if (source.is(DamageTypeTags.IS_FIRE)) damage *= 1.25F;
        // flecha não fere, mas acorda
        boolean arrow = source.getDirectEntity() instanceof AbstractArrow;
        if (arrow) this.sound("wroughtnaut.undamaged", 0.4F, 2.0F);
        boolean hurt = !arrow && super.hurtServer(level, source, damage);
        if (!arrow && !hurt) return false;
        if (hurt) this.bruises += (int) damage;
        if (source.getEntity() instanceof LivingEntity attacker && huntable(attacker) && this.getTarget() == null && !(attacker instanceof Frostmaw)) this.setTarget(attacker);
        if (!this.isAwake() && this.isAlive() && level.getDifficulty() != Difficulty.PEACEFUL) this.wake();
        return hurt;
    }

    @Override
    public void playAmbientSound() {
        if (!this.isAwake()) return;
        int pick = this.random.nextInt(4);
        if (pick == 0 && this.idle()) this.animate(MowzAnim.FROST_ROAR);
        else if (pick < 2) this.sound("frostmaw.living" + (1 + pick), 2.0F, 0.8F + this.random.nextFloat() * 0.3F);
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}

    @Override
    protected float getWaterSlowDown() {
        return 0.98F;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("awake", this.isAwake());
        output.putBoolean("crystal", this.hasCrystal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(ACTIVE, input.getBooleanOr("awake", false));
        this.setCrystal(input.getBooleanOr("crystal", true));
    }
}
