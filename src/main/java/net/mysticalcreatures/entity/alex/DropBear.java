package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.Lean;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import org.jspecify.annotations.Nullable;

/**
 * O drop bear: anda de ponta-cabeça pelo teto do Nether até ficar em cima da presa, e então se solta. A queda machuca quem está embaixo, e
 * nunca a ele. Sem ninguém para caçar, volta para o teto de um pulo.
 */
public final class DropBear extends AlexCreature {
    private static final int HANGS = MARK;
    /** O teto mais alto a que chega num pulo, e a que distância, medida no chão, a presa está embaixo dele. */
    private static final int HIGHEST = 40;
    private static final double UNDER = 1.6, REACH = 2.4;
    private @Nullable Vec3 course;
    private boolean drops, rises;
    private int adrift, climb, path, wait;

    public DropBear(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0, 50) {
            @Override
            public boolean canUse() {
                return !DropBear.this.isHanging() && DropBear.this.getTarget() == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, LivingEntity.class, 30.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, DropBear.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
    }

    public boolean isHanging() {
        return this.marked(HANGS);
    }

    /** Agarra-se ao teto, ou se solta dele. */
    public void hang(boolean on) {
        this.mark(HANGS, on);
        this.adrift = 0;
        this.rises = false;
        this.course = null;
        if (on) this.navigation.stop();
    }

    @Override
    protected boolean floats() {
        return this.isHanging();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- nascer

    /** O primeiro bloco firme por baixo, daqui para cima; nada = não há teto ao alcance. */
    static @Nullable BlockPos roof(LevelReader level, BlockPos from) {
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i < HIGHEST && pos.getY() < level.getMaxY(); i++, pos.move(0, 1, 0)) {
            BlockState state = level.getBlockState(pos);
            if (state.getCollisionShape(level, pos).isEmpty()) continue;
            return state.isFaceSturdy(level, pos, Direction.DOWN) ? pos.immutable() : null;
        }
        return null;
    }

    /** Nasce já pendurado. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        if (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION) {
            BlockPos roof = roof(level, this.blockPosition().above());
            if (roof != null && roof.getY() - this.getY() > this.getBbHeight() + 1.0) {
                this.snapTo(this.getX(), roof.getY() - this.getBbHeight() - 0.01, this.getZ(), this.getYRot(), 0.0F);
                this.hang(true);
            }
        }
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.wait > 0) this.wait--;
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        if (this.isHanging()) this.crawl(level, target);
        else if (this.rises) this.rise();
        else if (this.drops) this.drop(level);
        else this.prowl(target);
    }

    /** O teto está encostado nas patas. */
    private boolean gripped() {
        BlockPos above = BlockPos.containing(this.getX(), this.getBoundingBox().maxY + 0.3, this.getZ());
        return this.level().getBlockState(above).isFaceSturdy(this.level(), above, Direction.DOWN);
    }

    private void crawl(ServerLevel level, @Nullable LivingEntity target) {
        boolean gripped = this.gripped();
        this.adrift = gripped ? 0 : this.adrift + 1;
        // o teto acabou, ou o chão já encostou nele
        if (this.adrift > 12 || this.verticalCollisionBelow) {
            this.hang(false);
            this.drops = true;
            return;
        }
        if (target != null) {
            this.course = target.position();
            double x = target.getX() - this.getX(), z = target.getZ() - this.getZ();
            if (x * x + z * z < UNDER * UNDER && target.getY() < this.getY() && this.isOpen(target.getEyePosition())) {
                this.hang(false);
                this.drops = true;
                this.setDeltaMovement(x * 0.1, -0.4, z * 0.1);
                return;
            }
        } else if (this.course == null || this.horizontalFar(this.course) < 2.0 || this.random.nextInt(200) == 0) {
            this.course = this.random.nextInt(40) != 0 ? null : this.elsewhereAbove(level);
        }
        Vec3 way = this.course == null ? Vec3.ZERO : this.course.subtract(this.position()).horizontal();
        double speed = target != null ? 0.24 : 0.1;
        if (way.lengthSqr() > 1.0) way = way.normalize();
        // uma ponta do teto no caminho: desce por baixo dela
        double up = this.horizontalCollision ? -0.3 : gripped ? 0.05 : 0.2;
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 0.0, 0.6).add(way.x * speed * 0.4, up, way.z * speed * 0.4));
        this.steer(way.x, way.z, 12.0F);
    }

    private double horizontalFar(Vec3 to) {
        return to.subtract(this.position()).horizontalDistance();
    }

    /** Um lugar do teto a até oito blocos, com teto de verdade. */
    private @Nullable Vec3 elsewhereAbove(ServerLevel level) {
        for (int i = 0; i < 8; i++) {
            Vec3 at = this.position().add(this.random.nextInt(17) - 8, 0.0, this.random.nextInt(17) - 8);
            BlockPos pos = BlockPos.containing(at);
            if (!level.hasChunkAt(pos)) continue;
            BlockPos roof = roof(level, pos);
            if (roof != null && Math.abs(roof.getY() - this.getBoundingBox().maxY) < 4.0) return at;
        }
        return null;
    }

    /** Cai até bater no chão; quem está embaixo sente. */
    private void drop(ServerLevel level) {
        if (!this.onGround()) {
            if (this.isInWater() || this.isInLava()) this.drops = false;
            return;
        }
        this.drops = false;
        this.wait = 10;
        this.voice("dropbear_idle", 1.0F, 0.8F);
        BlockState ground = level.getBlockState(this.getOnPos());
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.2, this.getZ(), 40, 1.2, 0.1, 1.2, 0.1);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(2.5), other -> other != this && !(other instanceof DropBear) && other.isAlive() && !this.isAlliedTo(other))) {
            if (this.wound(level, other, 2.0F + this.random.nextFloat() * 5.0F)) this.fling(other, 0.35, 0.5);
        }
    }

    /** Sobe até as patas acharem o teto. */
    private void rise() {
        Vec3 way = this.getDeltaMovement();
        if (this.verticalCollision && !this.verticalCollisionBelow || this.gripped()) {
            this.hang(true);
            return;
        }
        if (++this.climb > 60) {
            this.rises = false;
            return;
        }
        this.setDeltaMovement(way.x * 0.5, 0.9, way.z * 0.5);
        this.needsSync = true;
    }

    private void prowl(@Nullable LivingEntity target) {
        if (!this.idle()) return;
        if (target == null) {
            if (this.onGround() && this.random.nextInt(300) == 0 && this.canClimb()) this.animate(MowzAnim.DROPBEAR_JUMPUP);
            return;
        }
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.reach() < REACH && this.wait == 0 && this.hasLineOfSight(target)) {
            this.animate(switch (this.random.nextInt(3)) {
                case 0 -> MowzAnim.DROPBEAR_BITE;
                case 1 -> MowzAnim.DROPBEAR_SWIPE_L;
                default -> MowzAnim.DROPBEAR_SWIPE_R;
            });
        }
        if (--this.path <= 0) {
            this.path = 8;
            this.navigation.moveTo(target, 1.2);
        }
    }

    /** Há um teto em cima, com espaço para ele no meio. */
    public boolean canClimb() {
        BlockPos roof = roof(this.level(), this.blockPosition().above(2));
        return roof != null && roof.getY() - this.getY() > this.getBbHeight() * 2.0;
    }

    /** Os golpes não o param: ele bate andando. */
    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.DROPBEAR_JUMPUP;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        switch (anim) {
            case DROPBEAR_JUMPUP -> {
                if (tick != 11 || !this.onGround()) return;
                this.rises = true;
                this.climb = 0;
            }
            case DROPBEAR_BITE -> {
                if (tick == 6) this.hit(level, target, 0.0F);
            }
            case DROPBEAR_SWIPE_L -> {
                if (tick == 9) this.hit(level, target, 90.0F);
            }
            case DROPBEAR_SWIPE_R -> {
                if (tick == 9) this.hit(level, target, -90.0F);
            }
            default -> { }
        }
    }

    /** O tapa empurra a presa para o lado para onde a pata vai. */
    private void hit(ServerLevel level, @Nullable LivingEntity target, float aside) {
        if (target == null || this.reach() > REACH + 0.5 || !this.hasLineOfSight(target) || !this.strike(level, target, 1.0F, 0.0F, 0.0F)) return;
        Vec3 way = Vec3.directionFromRotation(0.0F, this.yBodyRot + aside).scale(0.5);
        target.push(way.x, 0.2, way.z);
        target.needsSync = true;
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.CLING, this.isHanging(), 1.0F, 5.0F);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Hanging", this.isHanging());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.hang(input.getBooleanOr("Hanging", false));
    }

    /** Soltou-se e ainda não bateu no chão. */
    public boolean isDropping() {
        return this.drops;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof DropBear || super.considersEntityAsAlly(other);
    }
}
