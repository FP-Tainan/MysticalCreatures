package net.mysticalcreatures.entity.alex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.ice.Lean;
import org.jspecify.annotations.Nullable;

/**
 * O rocky roller: enrola-se na casca de pedra e sai rolando em cima da presa. Rolando com raiva, a batida na parede treme a caverna e
 * derruba o que está pendurado no teto. Os espeleotemas não o seguram nem o ferem.
 */
public final class RockyRoller extends AlexCreature {
    private static final double PACE = 0.35;
    private int rolled, most, rest, quake, stalk, path;
    private @Nullable Vec3 way, start;
    private float yaw;
    private int turns, turnsBefore;

    public RockyRoller(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(blocks("rocky_roller_spawns"));
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return !RockyRoller.this.isRolling() && RockyRoller.this.getTarget() == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof RockyRoller || super.considersEntityAsAlly(other);
    }

    public boolean isRolling() {
        return this.marked(ACTIVE);
    }

    public boolean isAngry() {
        return this.marked(SIDE);
    }

    /** O espeleotema em ponta não o segura; ver EntityCollisionContextMixin. */
    public boolean slips(BlockState state) {
        return state.getBlock() instanceof PointedDripstoneBlock;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.is(DamageTypes.FALLING_STALACTITE) || source.is(DamageTypes.STALAGMITE) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Parado, a casca machuca a mão de quem bate. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!this.isRolling() && source.isDirect() && source.getDirectEntity() instanceof LivingEntity foe && !(foe instanceof RockyRoller) && !source.is(DamageTypes.THORNS)) foe.hurtServer(level, this.damageSources().thorns(this), 2.0F);
        return super.hurtServer(level, source, damage);
    }

    // ---------------------------------------------------------------- rolar

    /** Enrola-se e sai para onde está virado, por tantos ticks. */
    public boolean roll(int ticks) {
        if (this.rest > 0 || this.isRolling()) return false;
        this.most = ticks;
        this.rolled = this.quake = 0;
        this.yaw = this.getYRot();
        this.way = Vec3.directionFromRotation(0.0F, this.yaw).scale(PACE);
        this.navigation.stop();
        this.mark(ACTIVE, true);
        this.setDeltaMovement(this.way.x, 0.27, this.way.z);
        return true;
    }

    private void unroll() {
        this.mark(ACTIVE, false);
        this.rest = 10 + this.random.nextInt(10);
        this.start = null;
        this.stalk = 0;
        this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
    }

    private void rolling(ServerLevel level) {
        if (++this.rolled > this.most || this.way == null) {
            this.unroll();
            return;
        }
        this.setYRot(this.yaw);
        this.yBodyRot = this.yHeadRot = this.yaw;
        if (this.quake > 0) this.quake--;
        if (this.isAngry()) {
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.3), other -> other != this && other.isAlive() && !this.isAlliedTo(other))) {
                boolean prey = other == this.getTarget();
                if (!this.wound(level, other, (prey ? 5.0F : 2.0F) + this.random.nextFloat() * 2.0F)) continue;
                this.fling(other, prey ? 1.0 : 0.35, prey ? 0.5 : 0.2);
                if (prey) this.most = Math.min(this.most, this.rolled + 10);
            }
            if (this.horizontalCollision && this.quake == 0) {
                this.quake = this.most;
                this.tremble(level);
            }
        }
        if (this.horizontalCollision && this.rolled > 2) {
            this.unroll();
            return;
        }
        if (this.onGround() && this.tickCount % 2 == 0) {
            BlockState ground = level.getBlockState(this.getOnPos());
            if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.1, this.getZ(), 3, 0.4, 0.05, 0.4, 0.05);
        }
        this.setDeltaMovement(this.way.x, this.getDeltaMovement().y, this.way.z);
    }

    /** A pancada na parede: a tela treme, e do teto cai o que não está preso. */
    private void tremble(ServerLevel level) {
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(6.0, 8.0, 6.0), other -> other.isAlive() && !(other instanceof RockyRoller))) {
            other.addEffect(new MobEffectInstance(AlexEffects.EARTHQUAKE, 20, 0, false, false, true));
        }
        this.voice("rocky_roller_earthquake", 1.0F, 1.0F);
        if (level.canSeeSky(this.blockPosition()) || !level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
        BlockPos.MutableBlockPos roof = this.blockPosition().above(2).mutable();
        while (roof.getY() < level.getMaxY() && (level.getBlockState(roof).getCollisionShape(level, roof).isEmpty() || level.getBlockState(roof).is(Blocks.POINTED_DRIPSTONE))) roof.move(0, 1, 0);
        int reach = 2 + this.random.nextInt(2);
        for (BlockPos pos : BlockPos.betweenClosed(roof.offset(-reach, -reach, -reach), roof.offset(reach, reach, reach))) {
            if (pos.distSqr(roof) > (reach + 0.5) * (reach + 0.5) || pos.getY() <= this.getBlockY()) continue;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof Fallable)) continue;
            // a estalactite cai inteira, a partir da raiz; a areia e o cascalho, só se não há nada embaixo
            boolean hangs = state.getBlock() instanceof PointedDripstoneBlock;
            if (hangs ? state.getValue(PointedDripstoneBlock.TIP_DIRECTION) != Direction.DOWN : !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) continue;
            FallingBlockEntity falling = FallingBlockEntity.fall(level, pos.immutable(), state);
            if (hangs) falling.setHurtsEntities(2.0F, 20);
        }
    }

    // ---------------------------------------------------------------- a cabeça

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        this.mark(SIDE, target != null && this.distanceToSqr(target) < 400.0);
        if (this.isRolling()) {
            this.rolling(level);
            return;
        }
        if (target != null) this.hunt(target);
        else {
            this.start = null;
            // à beira de um degrau, desce rolando
            if (this.onGround() && this.navigation.isInProgress() && this.isEdge(level)) this.roll(30 + this.random.nextInt(30));
        }
    }

    private boolean isEdge(ServerLevel level) {
        Vec3 ahead = this.position().add(Vec3.directionFromRotation(0.0F, this.getYRot()).scale(1.0));
        return level.isEmptyBlock(BlockPos.containing(ahead).below()) && !level.isEmptyBlock(BlockPos.containing(ahead).below(2));
    }

    /** Se está colado na presa, recua para pegar embalo; senão, mira e rola. */
    private void hunt(LivingEntity target) {
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.rest > 0 || !this.onGround()) return;
        if (this.distanceTo(target) < 3.0F + target.getBbWidth() && this.stalk < 40) {
            if (this.start == null) {
                double angle = this.random.nextDouble() * Math.PI * 2.0, out = 6.0 + target.getBbWidth() + this.random.nextInt(2);
                this.start = target.position().add(Math.cos(angle) * out, 0.0, Math.sin(angle) * out);
                this.path = 0;
            }
            this.stalk++;
            if (--this.path <= 0) {
                this.path = 10;
                if (!this.navigation.moveTo(this.start.x, this.start.y, this.start.z, 1.6)) this.start = null;
            }
            return;
        }
        if (!this.hasLineOfSight(target)) {
            if (--this.path <= 0) {
                this.path = 10;
                this.navigation.moveTo(target, 1.2);
            }
            return;
        }
        this.face(target, 360.0F);
        this.roll(30 + this.random.nextInt(40));
    }

    // ---------------------------------------------------------------- o corpo

    @Override
    public float maxUpStep() {
        return this.isRolling() ? 1.0F : super.maxUpStep();
    }

    @Override
    protected void tickBody() {
        this.leans.toward(Lean.HIDE, this.isRolling(), 1.0F, 5.0F);
        this.turnsBefore = this.turns;
        // parou: só depois de se desenrolar por inteiro a conta das voltas recomeça
        if (this.isRolling()) this.turns++;
        else if (this.lean(Lean.HIDE) == 0.0F) this.turns = this.turnsBefore = 0;
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.alex.roll = Mth.lerp(partialTick, (float) this.turnsBefore, this.turns);
        look.alex.gear = this.isRolling();
        look.alex.other = this.isAngry();
    }
}
