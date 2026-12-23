package net.mysticalcreatures.entity.fangs;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;

/**
 * O hobgoblin, o ciclope das cavernas e o hobgoblin do Nether (os três ogros do original). A pancada no chão fere em volta
 * e quebra blocos; o do Nether também sopra fogo. Três em dez dos dois primeiros nascem com duas cabeças.
 */
public class Hobgoblin extends Brute {
    public static final int HIT = 15, SWING = 20, SLAM_HIT = 20, SLAM = 32, SLAM_COOLDOWN = 120;
    public static final int BREATH = 80, BREATH_START = 10, BREATH_END = 70, BREATH_COOLDOWN = 180;
    static final double SLAM_RANGE = 6.0, SLAM_RADIUS = 2.5, BREATH_RANGE = 10.0;
    private static final float BREATH_CONE = Mth.cos((float) Math.toRadians(40.0));
    private int slamCooldown, breathCooldown;
    private Vec3 impact = Vec3.ZERO;

    public Hobgoblin(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    private boolean isHellish() {
        return kind().fang == Kind.Fang.HELL_HOBGOBLIN;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Pursue(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected float turnRate() {
        return this.isRunning() ? 0.35F : 0.12F;
    }

    @Override
    double chaseSpeed() {
        return 1.4;
    }

    @Override
    double nearSpeed() {
        return 0.7;
    }

    @Override
    int hitTick() {
        return HIT;
    }

    @Override
    int swingTicks() {
        return SWING;
    }

    @Override
    void cool() {
        if (this.slamCooldown > 0) this.slamCooldown--;
        if (this.breathCooldown > 0) this.breathCooldown--;
    }

    @Override
    boolean special(LivingEntity target, double distance, boolean sees, int stuck) {
        if (this.slamCooldown <= 0 && (distance > REACH && distance <= SLAM_RANGE || stuck >= 40 && !sees)) {
            this.slam(target.position());
            return true;
        }
        if (this.isHellish() && this.breathCooldown <= 0 && distance > REACH && distance <= BREATH_RANGE && sees) {
            this.breathe();
            return true;
        }
        return false;
    }

    /** A pancada no chão, 4 blocos à frente na direção do ponto. */
    public void slam(Vec3 toward) {
        Vec3 way = toward.subtract(this.position());
        Vec3 direction = way.lengthSqr() > 0.0 ? way.normalize() : this.getLookAngle();
        this.impact = this.position().add(direction.x * 4.0, 0.0, direction.z * 4.0);
        this.slamCooldown = SLAM_COOLDOWN;
        this.act(Action.SLAM, SLAM);
    }

    /** O sopro de fogo. */
    public void breathe() {
        this.breathCooldown = BREATH_COOLDOWN;
        this.act(Action.BREATH, BREATH);
    }

    @Override
    protected void onAct(ServerLevel level, Action action, int tick) {
        switch (action) {
            case SLAM -> {
                if (tick == SLAM_HIT) this.crash(level);
            }
            case BREATH -> {
                if (tick < BREATH_START || tick > BREATH_END) return;
                if (tick == BREATH_START) this.playOwnSound("roar", 1.5F);
                this.scorch(level);
                if ((tick - BREATH_START) % 20 == 0) this.sound("fire_breath", 3.0F, 1.0F);
            }
            default -> super.onAct(level, action, tick);
        }
    }

    private void crash(ServerLevel level) {
        Vec3 at = this.impact;
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            int r = Mth.ceil(SLAM_RADIUS);
            BlockPos center = BlockPos.containing(at);
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -1, -r), center.offset(r, r, r))) {
                if (Math.sqrt(center.distSqr(pos)) > SLAM_RADIUS * (0.7F + this.random.nextFloat() * 0.6F)) continue;
                BlockState state = level.getBlockState(pos);
                if (!state.isAir() && state.getDestroySpeed(level, pos) >= 0.0F) level.destroyBlock(pos.immutable(), true, this);
            }
        }
        float damage = this.isHellish() ? 10.0F : 8.0F;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SLAM_RADIUS), entity -> entity != this)) {
            entity.hurtServer(level, this.damageSources().mobAttack(this), damage);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.0F, 0.55F + this.random.nextFloat() * 0.2F);
        for (int i = 0; i < 35; i++) {
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.3, at.z, 0, (this.random.nextDouble() - 0.5) * 2.0, this.random.nextDouble() * 0.8 + 0.2,
                    (this.random.nextDouble() - 0.5) * 2.0, 0.15);
        }
    }

    /** Queima quem está no cone à frente da cabeça. */
    private void scorch(ServerLevel level) {
        Vec3 look = this.calculateViewVector(this.getXRot(), this.yHeadRot);
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(BREATH_RANGE), entity -> entity != this);
        for (LivingEntity target : near) {
            Vec3 way = new Vec3(target.getX() - this.getX(), target.getY() + target.getBbHeight() * 0.5 - this.getEyeY(), target.getZ() - this.getZ());
            if (way.lengthSqr() > BREATH_RANGE * BREATH_RANGE || look.dot(way.normalize()) < BREATH_CONE) continue;
            target.hurtServer(level, this.damageSources().mobAttack(this), 3.0F);
            target.setRemainingFireTicks(80);
        }
    }

    // ---------------------------------------------------------------- cliente

    @Override
    public void tick() {
        double x = this.getX(), z = this.getZ();
        super.tick();
        if (!this.level().isClientSide()) return;
        if (this.onGround() && this.isRunning() && (this.getX() - x) * (this.getX() - x) + (this.getZ() - z) * (this.getZ() - z) > 0.0025) {
            BlockState ground = this.level().getBlockState(BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ()));
            if (ground.getRenderShape() != RenderShape.INVISIBLE) {
                this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getRandomX(0.5), this.getY() + 0.1, this.getRandomZ(0.5),
                        -this.getDeltaMovement().x * 4.0, 1.5, -this.getDeltaMovement().z * 4.0);
            }
        }
        float seconds = this.actionSeconds(0.0F) * 20.0F;
        if (this.action() == Action.BREATH && seconds >= BREATH_START && seconds <= BREATH_END) this.breathFire();
    }

    private void breathFire() {
        Vec3 look = this.calculateViewVector(this.getXRot(), this.yHeadRot).normalize();
        Vec3 mouth = new Vec3(this.getX(), this.getY() + this.getEyeHeight() * 0.7, this.getZ()).add(look.scale(1.5));
        double speed = this.random.nextDouble() * 0.35 + 0.35;
        for (int i = 0; i < 8; i++) {
            Vec3 stray = new Vec3(this.random.nextDouble() - 0.5, this.random.nextDouble() - 0.5, this.random.nextDouble() - 0.5).normalize();
            Vec3 way = look.scale(3.0).add(stray).normalize().scale(speed);
            this.level().addParticle(FangParticles.FIRE, mouth.x + (this.random.nextDouble() - 0.5) * 0.3, mouth.y + (this.random.nextDouble() - 0.5) * 0.3,
                    mouth.z + (this.random.nextDouble() - 0.5) * 0.3, way.x, way.y, way.z);
        }
    }

    @Override
    public void look(FangLook look, float partialTick) {
        super.look(look, partialTick);
        look.size = this.isHellish() ? 1.2F : 1.1F;
        // a segunda cabeça passeia o olhar por conta própria
        if (!this.isHellish() && this.getVariant() == 1) look.secondHead = (this.tickCount + partialTick) * 0.035F + this.getId() * 1.9F;
    }
}
