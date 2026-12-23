package net.mysticalcreatures.entity.mowz;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import org.jspecify.annotations.Nullable;

/**
 * O Ferrous Wroughtnaut: a armadura oca que dorme na câmara dela até alguém chegar perto. Nada a fere, a não ser um golpe pelas
 * costas enquanto o machado está preso no chão depois do ataque de cima para baixo.
 */
public class Wroughtnaut extends MowzieCreature {
    private static final double PACE = 0.2;
    private static final float SHIELD_BREAK = 20.0F;
    private boolean awake;
    private @Nullable BlockPos rest;
    private int sinceVertical, sinceStomp;
    /** O passo: sobe enquanto anda e desce parado, de 0 a 10. */
    private int stride, strideO;

    public Wroughtnaut(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new HoldStill(this));
        this.goalSelector.addGoal(2, new Fight());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, null));
    }

    @Override
    protected BossEvent.@Nullable BossBarColor barColor() {
        return BossEvent.BossBarColor.RED;
    }

    @Override
    public String music() {
        return "ferrous_wroughtnaut_theme";
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.NAUT_DIE;
    }

    @Override
    protected MowzAnim hurtAnim() {
        return MowzAnim.NAUT_HURT;
    }

    public boolean isAwake() {
        return this.marked(ACTIVE);
    }

    /** O machado está preso: é a hora de bater nas costas. */
    public boolean isVulnerable() {
        return this.anim() == MowzAnim.NAUT_VERTICAL_ATTACK && this.animTick() > 26 && this.animTick() < 85;
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim != MowzAnim.NONE || !this.isAwake();
    }

    // ---------------------------------------------------------------- a vida

    @Override
    public void tick() {
        super.tick();
        this.strideO = this.stride;
        double dx = this.getX() - this.xo, dz = this.getZ() - this.zo;
        boolean moving = dx * dx + dz * dz > 1.0E-4;
        if (!this.idle()) this.stride = Math.max(0, this.stride - 2);
        else this.stride = Math.clamp(this.stride + (moving ? 1 : -1), 0, 10);
        this.repel(1.7);
    }

    @Override
    protected void tickShow() {
        double dx = this.getX() - this.xo, dz = this.getZ() - this.zo;
        if (this.tickCount % 20 == 1 && dx * dx + dz * dz > 9.0E-4 && this.idle() && this.isAwake()) {
            SoundEvent step = mowzSound("wroughtnaut.step");
            if (step != null) this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), step, this.getSoundSource(), 0.5F, 0.5F, false);
        }
    }

    @Override
    protected void tickMind(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target != null && !target.isAlive()) this.setTarget(target = null);
        if (this.rest == null) this.rest = this.blockPosition();
        if (this.idle()) {
            if (!this.isAwake()) {
                if (target != null && this.reach() <= 4.5F) {
                    this.mark(ACTIVE, true);
                    this.animate(MowzAnim.NAUT_ACTIVATE);
                }
            } else if (target == null && this.getNavigation().isDone()) {
                if (this.rest.distSqr(this.blockPosition()) < 36.0) {
                    this.mark(ACTIVE, false);
                    this.animate(MowzAnim.NAUT_DEACTIVATE);
                } else if (!this.getNavigation().moveTo(this.rest.getX(), this.rest.getY(), this.rest.getZ(), PACE)) {
                    this.rest = this.blockPosition();
                }
            }
        }
        if (!this.isAwake() || !this.idle()) {
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            this.yHeadRot = this.yBodyRot = this.getYRot();
        }
        if (!this.awake && this.anim() != MowzAnim.NAUT_ACTIVATE) this.heal(0.3F);
        this.mark(MUSIC, target instanceof Player && this.isAwake());
    }

    /** Empurra quem encosta: o corpo dele é parede. */
    private void repel(double range) {
        for (LivingEntity other : this.around(range, 4.0)) {
            if (!other.isPickable() || other.noPhysics) continue;
            double angle = Mth.atan2(other.getZ() - this.getZ(), other.getX() - this.getX());
            other.setDeltaMovement(0.1 * Math.cos(angle), other.getDeltaMovement().y, 0.1 * Math.sin(angle));
        }
    }

    // ---------------------------------------------------------------- os golpes

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        switch (anim) {
            case NAUT_ATTACK -> {
                if (tick == 1) {
                    this.mark(SIDE, this.random.nextBoolean());
                    this.sound("wroughtnaut.pre_swing1", 1.5F, 1.0F);
                }
                if (tick < 23) this.face(target, 30.0F);
                else this.keepFacing();
                if (tick == 6) this.sound("wroughtnaut.creak", 0.5F, 1.0F);
                else if (tick == 25) this.sound("wroughtnaut.whoosh", 1.2F, 1.0F);
                else if (tick == 27) this.axe(level, "wroughtnaut.swing1", 5.0, 100.0F, 1.0F, 4.0F);
                else if (tick == 37 && this.mayFollowUp(2.5F) && this.getHealth() <= this.getMaxHealth() * 0.9F && this.random.nextFloat() < 0.6F) this.animate(MowzAnim.NAUT_ATTACK_TWICE);
            }
            case NAUT_ATTACK_TWICE -> {
                if (tick < 7) this.face(target, 30.0F);
                else this.keepFacing();
                if (tick == 10) this.sound("wroughtnaut.whoosh", 1.2F, 1.0F);
                else if (tick == 12) this.axe(level, "wroughtnaut.swing3", 4.7, 100.0F, 1.0F, 4.0F);
                else if (tick == 23 && this.mayFollowUp(3.5F) && this.getHealth() <= this.getMaxHealth() * 0.6F && this.random.nextFloat() < 0.6F) this.animate(MowzAnim.NAUT_ATTACK_THRICE);
            }
            case NAUT_ATTACK_THRICE -> {
                if (tick == 1) this.sound("wroughtnaut.pre_swing3", 1.2F, 1.0F);
                if (tick < 22) this.face(target, 30.0F);
                else this.keepFacing();
                if (tick == 20) {
                    this.sound("wroughtnaut.whoosh", 1.2F, 0.9F);
                } else if (tick == 24) {
                    // o giro completo, um passo à frente
                    double yaw = Math.toRadians(this.getYRot() + 90.0F);
                    this.move(MoverType.SELF, new Vec3(Math.cos(yaw), 0.0, Math.sin(yaw)));
                    this.sound("wroughtnaut.grunt3", 1.5F, 1.13F);
                    this.axe(level, "", 5.2, 360.0F, 1.0F, 4.0F);
                }
            }
            case NAUT_VERTICAL_ATTACK -> {
                if (tick == 1) this.sound("wroughtnaut.pre_swing2", 1.5F, 1.0F);
                if (tick < 21) this.face(target, 30.0F);
                else this.keepFacing();
                switch (tick) {
                    case 6 -> this.sound("wroughtnaut.creak", 0.5F, 1.0F);
                    case 25 -> this.sound("wroughtnaut.whoosh", 1.2F, 1.0F);
                    case 27 -> this.axe(level, "wroughtnaut.swing2", 5.0, 40.0F, 1.5F, 1.0F);
                    case 28 -> {
                        this.sound("wroughtnaut.axe_land", 1.0F, 0.5F);
                        this.shake(level, 20.0F, 0.3F, 0, 10);
                    }
                    case 44 -> {
                        this.sound("wroughtnaut.pull1", 1.0F, 1.0F);
                        this.sound("wroughtnaut.creak", 0.5F, 1.0F);
                    }
                    case 75 -> this.sound("wroughtnaut.pull5", 1.0F, 1.0F);
                    case 83 -> this.sound("wroughtnaut.release2", 1.0F, 1.0F);
                    default -> { }
                }
            }
            case NAUT_STOMP_ATTACK -> {
                if (tick == 6) this.sound("wroughtnaut.shout2", 1.0F, 1.0F);
                else if (tick == 10) this.sound("wroughtnaut.step", 1.2F, 0.5F + this.random.nextFloat() * 0.1F);
                else if (tick == 12) {
                    this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 1.0F + this.random.nextFloat() * 0.1F);
                    this.shake(level, 25.0F, 0.1F, 0, 20);
                }
                if (tick > 9 && tick < 17 && tick % 2 == 0) this.quake(level, tick / 2 - 2);
            }
            case NAUT_ACTIVATE -> {
                if (tick == 1) this.sound("wroughtnaut.grunt2", 1.0F, 1.0F);
                else if (tick == 27 || tick == 44) this.sound("wroughtnaut.step", 0.5F, 0.5F);
            }
            default -> { }
        }
    }

    @Override
    protected void onAnimEnd(ServerLevel level, MowzAnim anim) {
        if (anim == MowzAnim.NAUT_ACTIVATE) this.awake = true;
        else if (anim == MowzAnim.NAUT_DEACTIVATE) this.awake = false;
    }

    /** O machado passa: fere no arco, racha o escudo e arremessa. */
    private void axe(ServerLevel level, String sound, double range, float arc, float power, float push) {
        if (!sound.isEmpty()) this.sound(sound, 1.5F, 1.0F);
        if (this.sweep(level, range, 3.0, arc, power, push, SHIELD_BREAK) && arc != 40.0F) this.sound("wroughtnaut.axe_hit", 1.0F, 0.5F);
    }

    /** Emenda o próximo golpe se o alvo continua perto, ou vem vindo. */
    private boolean mayFollowUp(float more) {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) return false;
        boolean closer = target.getDeltaMovement().dot(this.position().subtract(target.position())) > 0.0;
        return this.reach() < 5.0F + more || this.reach() < 10.0F + more && closer;
    }

    /** Um anel do pisão: fere, joga para longe e levanta o chão. */
    private void quake(ServerLevel level, int distance) {
        int count = Mth.ceil(distance * Math.PI * 2.0), ground = Mth.floor(this.getBoundingBox().minY - 0.5);
        float factor = 1.0F - distance / 6.0F;
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2.0 / count, vx = Math.cos(angle), vz = Math.sin(angle), x = this.getX() + vx * distance, z = this.getZ() + vz * distance;
            for (Entity other : level.getEntitiesOfClass(Entity.class, new AABB(x - 1.5, this.getBoundingBox().minY, z - 1.5, x + 1.5, this.getBoundingBox().maxY, z + 1.5))) {
                if (!other.onGround() || other == this || other instanceof PopBlock) continue;
                double hold = 0.0;
                if (other instanceof LivingEntity living) {
                    living.hurtServer(level, this.damageSources().mobAttack(this), factor * 5.0F + 1.0F);
                    hold = living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
                }
                double power = (this.random.nextDouble() * 0.15 + 0.1) * factor * (1.0 - hold);
                other.setDeltaMovement(other.getDeltaMovement().add(vx * power, (0.1 + factor * 0.15) * (1.0 - hold), vz * power));
                other.needsSync = true;
            }
            if (this.random.nextBoolean()) PopBlock.hop(level, BlockPos.containing(x, ground, z), 0.4F + factor * 0.2F);
        }
    }

    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        if (anim == MowzAnim.NAUT_STOMP_ATTACK && tick > 9 && tick < 17) this.stompDust(tick);
        else if (anim == MowzAnim.NAUT_VERTICAL_ATTACK && tick == 29) this.axeCrumbs();
        else if (anim == MowzAnim.NAUT_VERTICAL_ATTACK && tick > 32 && tick < 80 && tick % 4 == 0) this.ceilingDust();
    }

    private void stompDust(int tick) {
        if (tick == 12) {
            Vec3 foot = this.ahead(1.47, 0.21, 0.1);
            for (int i = 16 + this.random.nextInt(8); i > 0; i--) {
                double angle = this.random.nextDouble() * Math.PI * 2.0, far = this.random.nextDouble() * 0.1 + 0.25;
                this.level().addParticle(ParticleTypes.SMOKE, foot.x + Math.cos(angle) * far, foot.y + this.random.nextDouble() * 0.1, foot.z + Math.sin(angle) * far, Math.cos(angle) * 0.065, 0.0, Math.sin(angle) * 0.065);
            }
        }
        if (tick % 2 != 0) return;
        int distance = tick / 2 - 2, count = Mth.ceil(distance * Math.PI * 2.0);
        for (int i = 0; i < count; i++) {
            if (this.random.nextBoolean()) continue;
            double angle = i * Math.PI * 2.0 / count, vx = Math.cos(angle), vz = Math.sin(angle);
            for (int n = this.random.nextInt(5); n > 0; n--) {
                this.level().addParticle(ParticleTypes.CLOUD, this.getX() + vx * distance + this.random.nextFloat() * 2.0F - 1.0, this.getY() + 0.1 + this.random.nextFloat() * 1.5,
                        this.getZ() + vz * distance + this.random.nextFloat() * 2.0F - 1.0, vx * 0.075, (1.0F - distance / 6.0F) * 0.3 + 0.025, vz * 0.075);
            }
        }
    }

    /** O chão estourando para os dois lados do machado. */
    private void axeCrumbs() {
        Vec3 blade = this.ahead(4.2, 0.0, 0.1);
        BlockState ground = this.level().getBlockState(BlockPos.containing(blade.x, this.getY() - 0.2, blade.z));
        if (ground.getRenderShape() == RenderShape.INVISIBLE) return;
        double yaw = Math.toRadians(this.yBodyRot);
        for (int i = 0; i < 24; i++) {
            double side = i % 2 == 0 ? 1.0 : -1.0, power = (this.random.nextDouble() * 4.0 + 5.0) * side, angle = this.random.nextDouble() * Math.PI * 2.0, far = this.random.nextDouble() * 0.6 + 0.1;
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), blade.x + Math.cos(angle) * far, blade.y, blade.z + Math.sin(angle) * far,
                    Math.cos(yaw) * power, this.random.nextDouble() * 3.0 + 6.0, Math.sin(yaw) * power);
        }
    }

    /** O teto baixo solta poeira com a pancada. */
    private void ceilingDust() {
        Vec3 blade = this.ahead(4.2, 0.0, this.getBbHeight());
        for (int up = 0; up < 5; up++) {
            BlockPos pos = BlockPos.containing(blade.x, blade.y + up, blade.z);
            BlockState ceiling = this.level().getBlockState(pos);
            if (!ceiling.isSolid()) continue;
            for (int i = 0; i < 4; i++) {
                double x = blade.x + this.random.nextGaussian() * 1.5, z = blade.z + this.random.nextGaussian() * 1.5;
                this.level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, ceiling), x, pos.getY() - 0.1 - this.random.nextDouble() * 0.3, z, 0.0, 0.0, 0.0);
            }
            return;
        }
    }

    /** Chega andando devagar e escolhe o golpe. */
    private final class Fight extends Goal {
        private int repath;

        Fight() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = Wroughtnaut.this.getTarget();
            return target != null && target.isAlive() && Wroughtnaut.this.isAwake() && Wroughtnaut.this.idle();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void stop() {
            Wroughtnaut.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            Wroughtnaut self = Wroughtnaut.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            self.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--this.repath <= 0) {
                this.repath = 4 + self.random.nextInt(7);
                self.getNavigation().moveTo(target, PACE);
            }
            self.sinceStomp++;
            double far = self.distanceToSqr(target), rise = target.getY() - self.getY();
            if (rise < -1.0 || rise > 3.0) return;
            // pisa quem está perto demais ou fora da frente dele, no máximo a cada dez segundos de luta
            boolean stomp = far < 36.0 && self.sinceStomp > 200;
            if (far < 12.25 && Math.abs(self.angleTo(target)) < 90.0F && (!stomp || self.random.nextFloat() < 0.667F)) {
                if (self.sinceVertical > 3.0F + 2.0F * (1.0F - self.getHealth() / self.getMaxHealth()) || self.random.nextFloat() < 0.18F) {
                    self.sinceVertical = 0;
                    self.animate(MowzAnim.NAUT_VERTICAL_ATTACK);
                } else {
                    self.sinceVertical++;
                    self.animate(MowzAnim.NAUT_ATTACK);
                }
            } else if (stomp) {
                self.sinceStomp = 0;
                self.sinceVertical++;
                self.animate(MowzAnim.NAUT_STOMP_ATTACK);
            }
        }
    }

    // ---------------------------------------------------------------- a couraça

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity from = source.getEntity();
        if (from == null) return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, damage);
        if ((!this.awake || this.getTarget() == null) && from instanceof LivingEntity attacker && huntable(attacker) && !(from instanceof Wroughtnaut)) this.setTarget(attacker);
        // só pelas costas: a frente dele cobre 220 graus
        if (this.isVulnerable() && Math.abs(this.angleTo(from)) > 110.0F) {
            this.animate(MowzAnim.NONE);
            return super.hurtServer(level, source, damage);
        }
        this.sound("wroughtnaut.undamaged", 0.4F, 2.0F);
        return false;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return mowzSound("wroughtnaut.hurt1");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return mowzSound("wroughtnaut.scream");
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.idle() && this.isAwake() ? mowzSound("wroughtnaut.ambient") : null;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}

    @Override
    public boolean displayFireAnimation() {
        return false;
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
        output.storeNullable("rest", BlockPos.CODEC, this.rest);
        output.putBoolean("awake", this.isAwake());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.rest = input.read("rest", BlockPos.CODEC).orElse(null);
        this.awake = input.getBooleanOr("awake", false);
        this.mark(ACTIVE, this.awake);
    }

    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        look.values[0] = Mth.lerp(partialTick, this.strideO, this.stride);
    }
}
