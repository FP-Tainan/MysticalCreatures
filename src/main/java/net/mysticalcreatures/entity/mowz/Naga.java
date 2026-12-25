package net.mysticalcreatures.entity.mowz;

import java.util.EnumSet;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.control.StandardLookControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.AirAndWaterRandomPos;
import net.minecraft.world.entity.ai.util.HoverRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.Nudge;
import org.jspecify.annotations.Nullable;

/**
 * A Naga, a serpente alada das falésias: plana longe do chão e, com uma presa por perto, paira em volta dela cuspindo veneno e
 * mergulhando. Ferida na preparação de um desses golpes, ela despenca e fica um tempo caída, que é a hora de acertá-la.
 */
public class Naga extends MowzieCreature {
    // as três marcas da base: ACTIVE = paira caçando, FLAG = despencando, SIDE = caída no chão; sem nenhuma, ela plana
    private static final float SIGHT = 29.5F;
    private static final int HOME = 50, SPIT_WAIT = 120, SWOOP_WAIT = 90, DOWN = 60;
    private final Ramp hover = new Ramp(10), flap = new Ramp(10);
    private final @Nullable NagaTail tail;
    private int spitWait, swoopWait, down;
    /** O quanto o mergulho corre para a frente e desce, medido no começo dele. */
    private double diveAhead = 1.0, diveDown = 1.0;
    /** Só no desenho: o quanto ela se inclina na curva e o rumo do mergulho. */
    private float bank, bankO, dive, diveO;
    private boolean flapped;

    public Naga(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.tail = level.isClientSide() ? new NagaTail() : null;
        this.moveControl = new Flight(this);
        this.lookControl = new Glance(this);
        for (PathType bad : new PathType[] {PathType.FIRE_IN_NEIGHBOR, PathType.WATER, PathType.WATER_BORDER, PathType.FENCE, PathType.WALKABLE}) this.setPathfindingMalus(bad, -1.0F);
    }

    /** Na pedra ou na grama, a céu aberto e longe das vilas e dos postos dos saqueadores. */
    static boolean mayBeBorn(ServerLevelAccessor level, BlockPos pos) {
        BlockState ground = level.getBlockState(pos.below());
        if (!ground.is(BlockTags.ANIMALS_SPAWNABLE_ON) && !ground.is(BlockTags.BASE_STONE_OVERWORLD) || !level.canSeeSkyFromBelowWater(pos)) return false;
        return !nearPeople(level.getLevel(), pos);
    }

    /** Se há uma vila ou um posto de saqueadores marcado a até três pedaços do mundo daqui. */
    public static boolean nearPeople(ServerLevel world, BlockPos pos) {
        var sets = world.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        for (var key : java.util.List.of(BuiltinStructureSets.VILLAGES, BuiltinStructureSets.PILLAGER_OUTPOSTS)) {
            Holder<StructureSet> set = sets.get(key).orElse(null);
            if (set != null && world.getChunkSource().getGeneratorState().hasStructureChunkInRange(set, pos.getX() >> 4, pos.getZ() >> 4, 3)) return true;
        }
        return false;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new LeaveWater(this));
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(3, new Approach(this));
        this.goalSelector.addGoal(4, new Circle(this));
        this.goalSelector.addGoal(5, new Wander(this));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, (player, level) -> this.isWithinHome(player.blockPosition())) {
            @Override
            public boolean canContinueToUse() {
                LivingEntity prey = Naga.this.getTarget();
                return super.canContinueToUse() && prey != null && Naga.this.isWithinHome(prey.blockPosition());
            }
        });
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level) {
            @Override
            public boolean isStableDestination(BlockPos pos) {
                return !this.level.getBlockState(pos.below()).isAir();
            }
        };
        navigation.setCanFloat(false);
        return navigation;
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, net.minecraft.world.level.LevelReader level) {
        return level.getBlockState(pos).isAir() ? 10.0F : 0.0F;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        // a que nasce sozinha já nasce no ar
        if ((reason == EntitySpawnReason.NATURAL || EntitySpawnReason.isSpawner(reason)) && level.noCollision(this, this.getBoundingBox().expandTowards(0.0, 5.0, 0.0))) this.setPos(this.getX(), this.getY() + 5.0, this.getZ());
        this.setHomeTo(this.blockPosition(), HOME);
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    /** Como voa longe, some só bem mais longe do que os outros. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return super.removeWhenFarAway(distSqr) && (distSqr > 65536.0 || distSqr > 16384.0 && this.getNoActionTime() > 600 && this.random.nextInt(800) == 0);
    }

    // ---------------------------------------------------------------- o voo

    public final boolean isHovering() {
        return this.marked(ACTIVE) && !this.isDown();
    }

    /** Despencando ou já no chão. */
    public final boolean isDown() {
        return this.marked(FLAG) || this.marked(SIDE);
    }

    /** Já no chão, sem conseguir se mexer. */
    public final boolean isGrounded() {
        return this.marked(SIDE);
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return this.isDown() || anim != MowzAnim.NONE && anim != MowzAnim.NAGA_FLAP && anim != MowzAnim.NAGA_DODGE;
    }

    @Override
    protected MowzAnim deathAnim() {
        return this.isGrounded() ? MowzAnim.NAGA_DIE_GROUND : MowzAnim.NAGA_DIE_AIR;
    }

    @Override
    public void tick() {
        super.tick();
        this.yBodyRot = this.getYRot();
    }

    @Override
    protected void tickMind(ServerLevel level) {
        if (this.spitWait > 0) this.spitWait--;
        if (this.swoopWait > 0) this.swoopWait--;
        if (this.down > 0) this.down--;
        LivingEntity prey = this.getTarget();
        boolean hunting = prey != null && !this.isDown() && this.reach() < SIGHT;
        this.mark(ACTIVE, hunting);
        if (hunting && this.idle()) {
            if (this.swoopWait == 0 && this.random.nextInt(80) == 0 && this.getY() > prey.getY()) {
                this.animate(MowzAnim.NAGA_SWOOP);
                this.swoopWait = SWOOP_WAIT;
            } else if (this.spitWait == 0 && this.random.nextInt(80) == 0) {
                this.animate(MowzAnim.NAGA_SPIT);
                this.spitWait = SPIT_WAIT;
            } else {
                this.dodge(level);
            }
        }
        if (this.marked(FLAG) && (this.onGround() || this.isInLava() || this.isInWater())) {
            this.mark(FLAG, false);
            this.mark(SIDE, true);
            this.down = DOWN;
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            this.getNavigation().stop();
            this.animate(MowzAnim.NAGA_LAND);
        } else if (this.isGrounded()) {
            if (this.down <= 0 && this.idle()) this.animate(MowzAnim.NAGA_GET_UP);
            this.keepFacing();
        }
    }

    /** Sai de lado da flecha que vem na direção dela. */
    private void dodge(ServerLevel level) {
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(30.0), shot -> shot.tickCount > 1 && this.distanceTo(shot) <= 30.0F)) {
            if (shot.position().distanceToSqr(shot.xo, shot.yo, shot.zo) < 0.01) continue;
            Vec3 way = shot.getDeltaMovement();
            if (way.normalize().dot(this.position().subtract(shot.position()).normalize()) <= 0.96) continue;
            Vec3 aside = way.cross(new Vec3(0.0, 1.0, 0.0)).normalize().scale(1.2);
            Vec3 left = this.position().add(aside.scale(2.0)).subtract(shot.position()), right = this.position().add(aside.scale(-2.0)).subtract(shot.position());
            if (right.dot(way) > left.dot(way)) aside = aside.scale(-1.0);
            this.setDeltaMovement(this.getDeltaMovement().add(aside));
            this.animate(MowzAnim.NAGA_DODGE);
            return;
        }
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        switch (anim) {
            case NAGA_FLAP -> {
                if (tick == 1) this.sound("naga.flap1", 2.0F, 0.85F + this.random.nextFloat() * 0.2F);
                if (tick >= 4 && tick <= 9) this.rise(0.1);
            }
            case NAGA_SPIT -> {
                if (tick == 1) this.sound("naga.acidcharge", 2.0F, 1.0F);
                if (tick < 9) this.rise(0.015);
                if (tick < 30) this.face(this.getTarget(), 100.0F);
                if (tick == 30) this.spit(level);
            }
            case NAGA_SWOOP -> this.swoop(level, tick);
            case NAGA_HURT_TO_FALL -> {
                if (tick == 17) this.fall();
            }
            case NAGA_LAND -> {
                if (tick == 1) this.sound("misc.groundhit2", 1.5F, 1.0F);
            }
            case NAGA_GET_UP -> {
                if (tick == 13) this.sound("naga.flap1", 2.0F, 1.0F);
                if (tick == 15) this.rise(1.6);
                if (tick == 26) this.mark(SIDE, false);
            }
            default -> { }
        }
    }

    private void rise(double by) {
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, by, 0.0));
    }

    private void fall() {
        this.mark(ACTIVE, false);
        this.mark(FLAG, true);
    }

    private void spit(ServerLevel level) {
        Vec3 from = this.ahead(1.0, 0.0, -0.7).add(this.calculateViewVector(this.getXRot(), this.yHeadRot));
        Vec3 look = this.getLookAngle(), way = new Vec3(look.x, 0.0, look.z).normalize();
        LivingEntity prey = this.getTarget();
        double speed = 0.9;
        if (prey != null && from.y > prey.getY()) {
            double dx = from.x - prey.getX(), dz = from.z - prey.getZ();
            speed = Math.min(Math.sqrt(dx * dx + dz * dz) / Math.sqrt(2.0 * (from.y - prey.getY()) / PoisonBall.WEIGHT), 0.9);
        }
        level.addFreshEntity(PoisonBall.of(this, from, new Vec3(way.x * speed, 0.1, way.z * speed)));
        this.sound("naga.acidspit", 2.0F, 1.0F);
        this.sound("naga.acidspithiss", 2.0F, 1.0F);
    }

    /** Uma volta para trás tomando impulso, uma pausa e o mergulho, que passa por quem estiver no caminho e sobe de novo. */
    private void swoop(ServerLevel level, int tick) {
        LivingEntity prey = this.getTarget();
        if (tick == 1) this.sound("naga.flap1", 2.0F, 0.7F);
        if (tick == 7) this.sound("naga.grunt3", 2.0F, 1.0F);
        if (tick == 22) {
            this.sound("naga.roar1", 3.0F, 1.0F);
            this.sound("naga.swoop", 2.0F, 1.2F);
        }
        if (tick < 15) this.face(prey, 100.0F);
        if (tick >= 44) return;
        double ahead = 0.0, up = 0.0, right = 0.0;
        if (tick < 16) {
            double part = (tick - 1) / 15.0, wave = Math.sin(part * Math.PI * 2.0);
            ahead = 1.9 * wave * part;
            up = -1.9 * wave * part;
            right = 0.8 * wave;
        } else if (tick >= 23) {
            if (tick == 23) {
                this.diveDown = prey == null ? 1.0 : Math.min(0.09 * Math.abs(this.getY() - prey.getY()), 2.0);
                this.diveAhead = prey == null ? 1.0 : Math.min(0.1 * Math.hypot(this.getX() - prey.getX(), this.getZ() - prey.getZ()), 1.8);
            }
            double part = (tick - 23) / 21.0;
            ahead = this.diveAhead * 1.4 * (1.0 - Math.exp(2.0 * (part - 1.0)));
            up = this.diveDown * -1.5 * Math.cos(part * Math.PI) * (1.0 - Math.exp(7.0 * (part - 1.0)));
            for (LivingEntity other : this.around(4.0, 4.0)) if (!(other instanceof Naga)) this.strike(level, other, 1.0F, 1.0F, 0.0F);
        }
        this.setDeltaMovement(new Vec3(ahead, up, right).yRot((float) Math.toRadians(-this.getYRot() - 90.0F)));
    }

    /** Ferida enquanto prepara o cuspe ou o mergulho, ela perde o voo. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean preparing = this.anim() == MowzAnim.NAGA_SPIT && this.animTick() < 30 || this.anim() == MowzAnim.NAGA_SWOOP && this.animTick() < 25;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && preparing && damage > 0.0F && !this.isDown() && this.isAlive()) this.animate(MowzAnim.NAGA_HURT_TO_FALL);
        return hurt;
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (this.deathTime == 15 && !this.level().isClientSide() && !this.isGrounded()) this.fall();
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return this.marked(FLAG) && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
        if (this.marked(FLAG)) super.checkFallDamage(onGround, state, pos);
        else this.resetFallDistance();
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    /** Pairando, só o atrito a freia; planando, o peso vira velocidade, como nas asas do jogo; caída, pesa como qualquer um. */
    @Override
    public void travel(Vec3 input) {
        if (this.isDown() || this.isInWater() || this.isInLava()) {
            super.travel(input);
            return;
        }
        if (this.marked(ACTIVE)) {
            float slip = this.onGround() ? this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction() * 0.91F : 0.91F;
            this.moveRelative(this.onGround() ? 0.1F * 0.16277137F / (slip * slip * slip) : 0.02F, input);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(slip));
        } else {
            this.glide();
        }
        this.calculateEntityAnimation(true);
    }

    private void glide() {
        Vec3 look = this.getLookAngle(), way = this.getDeltaMovement();
        // a inclinação dela é ao contrário da do jogo: positiva é subindo
        float pitch = this.getXRot() * Mth.DEG_TO_RAD, flat = Mth.cos(pitch) * Mth.cos(pitch);
        double across = look.horizontalDistance(), fast = way.horizontalDistance();
        way = way.add(0.0, this.getGravity() * (-1.0 + flat * 0.75), 0.0);
        if (way.y < 0.0 && across > 0.0) {
            double lift = way.y * -0.1 * flat;
            way = way.add(look.x * lift / across, lift, look.z * lift / across);
        }
        if (pitch < 0.0F && across > 0.0) {
            double climb = fast * -Mth.sin(pitch) * 0.04;
            way = way.add(-look.x * climb / across, climb * 3.2, -look.z * climb / across);
        }
        if (across > 0.0) way = way.add((look.x / across * fast - way.x) * 0.1, 0.0, (look.z / across * fast - way.z) * 0.1);
        this.setDeltaMovement(way.multiply(0.99, 0.98, 0.99));
        this.move(MoverType.SELF, this.getDeltaMovement());
        if (look.y < 0.0 && this.idle() && this.isAlive()) this.animate(MowzAnim.NAGA_FLAP);
    }

    // ---------------------------------------------------------------- sons

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (!this.idle()) return null;
        int pick = this.random.nextInt(4);
        if (pick == 0) this.sound("naga.roar" + (1 + this.random.nextInt(4)), 5.0F, 1.0F);
        else if (pick < 3) this.sound("naga.growl" + (1 + this.random.nextInt(3)), 4.0F, 1.0F);
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        this.sound("naga.grunt" + (1 + this.random.nextInt(3)), 2.0F, 1.0F);
        return null;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        this.sound("naga.roar" + (1 + this.random.nextInt(4)), 3.0F, 1.0F);
        return null;
    }

    // ---------------------------------------------------------------- o desenho

    @Override
    protected void tickShow() {
        MowzAnim anim = this.anim();
        int tick = this.animTick();
        this.hover.next();
        this.flap.next();
        if (!this.isDown()) {
            this.hover.step(this.marked(ACTIVE) ? 1 : -1);
            if (!this.marked(ACTIVE)) this.flap.step(-1);
        }
        if (this.isDown() || anim == MowzAnim.NAGA_SWOOP && tick < 43 || anim == MowzAnim.NAGA_HURT_TO_FALL) {
            this.hover.step(1);
            this.flap.step(-1);
        } else {
            this.flap.step(1);
        }
        float before = this.bank;
        this.bank = tilt(this.bank, this.bankO, Mth.wrapDegrees(this.getYRot() - this.yRotO));
        this.bankO = before;
        this.diveO = this.dive;
        Vec3 way = new Vec3(this.getX() - this.xo, this.getY() - this.yo, this.getZ() - this.zo);
        double fast = way.length();
        this.dive = fast < 1.0E-4 ? 0.0F : (float) -Math.asin(Math.clamp(way.y / fast, -1.0, 1.0));
        this.beat();
        Vec3 mouth = this.tail == null ? null : this.tail.mouth;
        if (anim != MowzAnim.NAGA_SPIT || mouth == null) return;
        if (tick <= 15) {
            for (int i = 0; i < 4; i++) {
                Vec3 off = this.anyWay(3.0);
                this.level().addParticle(PoisonBall.mist(this.random.nextFloat() * 1.5F, 15, 1.0), mouth.x + off.x, mouth.y + off.y, mouth.z + off.z, -off.x / 15.0, -off.y / 15.0, -off.z / 15.0);
            }
        } else if (tick == 33) {
            for (int i = 0; i < 25; i++) {
                Vec3 off = this.anyWay(0.25);
                this.level().addParticle(PoisonBall.mist(this.random.nextFloat(), 20 + this.random.nextInt(10), 0.6), mouth.x + off.x, mouth.y + off.y, mouth.z + off.z, off.x * 2.4, off.y * 2.4, off.z * 2.4);
            }
        }
    }

    private Vec3 anyWay(double size) {
        return new Vec3(size, 0.0, 0.0).yRot(this.random.nextFloat() * Mth.TWO_PI).xRot(this.random.nextFloat() * Mth.TWO_PI);
    }

    /** O som das asas, toda vez que o ombro desce, na mesma conta do modelo. */
    private void beat() {
        if (!this.isHovering() || this.flap.share() < 0.5F) return;
        float shoulder = (Mth.cos(this.tickCount * 0.28F - 0.5F) - 0.05F) * this.hover.smooth(1.0F) * this.flap.smooth(1.0F);
        if (shoulder > 0.9F) this.flapped = false;
        SoundEvent sound = mowzSound("naga.flap1");
        if (shoulder > 0.7F || this.flapped || sound == null || this.isSilent()) return;
        this.flapped = true;
        this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, 2.0F, 0.85F + this.random.nextFloat() * 0.2F, false);
    }

    /** Chega à inclinação da curva acelerando e freando devagar. */
    private static float tilt(float now, float before, float wanted) {
        // sem o zero negativo, que o clamp conta como menor que o zero
        now += 0.0F;
        wanted += 0.0F;
        float most = now < wanted ? 0.5F : -0.5F, speed = Nudge.to(now - before, most, 0.1F);
        speed *= (float) (1.0 - Math.pow(Math.clamp(1.0 - Math.abs(now - wanted) / 10.0, 0.0, 1.0), 4.0));
        return now < wanted ? Math.clamp(now + speed, now, wanted) : Math.clamp(now + speed, wanted, now);
    }

    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        look.values[0] = this.hover.smooth(partialTick);
        look.values[1] = this.flap.smooth(partialTick);
        look.values[2] = Mth.lerp(partialTick, this.bankO, this.bank);
        look.values[3] = Mth.lerp(partialTick, this.diveO, this.dive);
        look.tail = this.tail;
        look.age = this.tickCount;
        look.onGround = this.onGround();
    }

    // ---------------------------------------------------------------- quem a leva pelo ar

    /** Planando, faz a curva aos poucos até o ponto; pairando, encara a presa e se empurra de leve. */
    private static final class Flight extends MoveControl<Naga> {
        private int wait;

        Flight(Naga self) {
            super(self);
        }

        @Override
        public void tick() {
            Naga self = this.mob;
            if (self.isDown()) return;
            if (!self.marked(ACTIVE)) {
                BlockPos to = self.getNavigation().getTargetPos();
                if (this.operation == Operation.MOVE_TO && to != null) this.steer(self, to);
                return;
            }
            if (!self.idle() && self.anim() != MowzAnim.NAGA_SPIT) return;
            if (self.getTarget() != null) self.lookAt(self.getTarget(), 100.0F, 100.0F);
            if (this.operation != Operation.MOVE_TO || this.wait-- > 0) return;
            this.wait += self.getRandom().nextInt(5) + 2;
            Vec3 way = new Vec3(this.wantedX - self.getX(), this.wantedY - self.getY(), this.wantedZ - self.getZ());
            int steps = Mth.ceil(way.length());
            way = way.normalize();
            if (this.canReach(way, steps)) self.setDeltaMovement(self.getDeltaMovement().add(way.scale(0.1)));
            else this.operation = Operation.WAIT;
        }

        private void steer(Naga self, BlockPos to) {
            double speed = 1.0;
            if (self.horizontalCollision) {
                self.setYRot(self.getYRot() + 180.0F);
                speed = 0.1;
                self.getNavigation().stop();
            }
            double dx = to.getX() - self.getX(), dy = to.getY() - self.getY(), dz = to.getZ() - self.getZ(), flat = Math.sqrt(dx * dx + dz * dz);
            if (flat < 1.0E-3) return;
            double less = 1.0 - Math.abs(dy * 0.7) / flat;
            dx *= less;
            dz *= less;
            flat = Math.sqrt(dx * dx + dz * dz);
            double far = Math.max(1.0E-3, Math.sqrt(flat * flat + dy * dy));
            self.setYRot(Nudge.degrees(Mth.wrapDegrees(self.getYRot() + 90.0F), Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(dz, dx))), 4.0F) - 90.0F);
            float pitch = (float) -Math.toDegrees(Mth.atan2(-dy, flat));
            self.setXRot(Nudge.degrees(self.getXRot(), pitch, 8.0F));
            double yaw = Math.toRadians(self.getYRot() + 90.0F);
            Vec3 now = self.getDeltaMovement(), way = new Vec3(speed * Math.cos(yaw) * Math.abs(dx / far), speed * Math.sin(Math.toRadians(pitch)) * Math.abs(dy / far), speed * Math.sin(yaw) * Math.abs(dz / far));
            self.setDeltaMovement(now.add(way.subtract(now).scale(0.1)));
        }

        private boolean canReach(Vec3 step, int steps) {
            AABB box = this.mob.getBoundingBox();
            for (int i = 1; i < steps; i++) {
                box = box.move(step);
                if (!this.mob.level().noCollision(this.mob, box)) return false;
            }
            return true;
        }
    }

    /** Vira só a cabeça para os lados: a inclinação é do voo. */
    private static final class Glance extends StandardLookControl {
        Glance(Naga self) {
            super(self);
        }

        @Override
        protected boolean resetXRotOnTick() {
            return false;
        }

        @Override
        protected Optional<Float> getXRotD() {
            return Optional.empty();
        }
    }

    /** Bate as asas para sair da água ou da lava. */
    private static final class LeaveWater extends Goal {
        private final Naga self;

        LeaveWater(Naga self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !this.self.isDown() && this.self.isInWater() && this.self.getFluidHeight(FluidTags.WATER) > this.self.getFluidJumpThreshold() || this.self.isInLava();
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            if (this.self.idle()) this.self.animate(MowzAnim.NAGA_FLAP);
        }
    }

    /** O que os três rumos têm em comum: anda pela navegação e a larga ao parar. */
    private abstract static class Fly extends Goal {
        protected final Naga self;

        Fly(Naga self) {
            this.self = self;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        /** Quanto falta até o ponto escolhido; sem ponto, infinito. */
        protected final double left() {
            BlockPos to = this.self.getNavigation().getTargetPos();
            return to == null ? Double.POSITIVE_INFINITY : Math.sqrt(to.distToLowCornerSqr(this.self.getX(), this.self.getY(), this.self.getZ()));
        }

        protected final void to(double x, double y, double z) {
            if (!this.self.level().isWaterAt(BlockPos.containing(x, y, z))) this.self.getNavigation().moveTo(x, y, z, 1.0);
        }

        @Override
        public void stop() {
            this.self.getNavigation().stop();
        }
    }

    /** Vai até uma presa que ela viu de longe. */
    private static final class Approach extends Fly {
        Approach(Naga self) {
            super(self);
        }

        @Override
        public boolean canUse() {
            LivingEntity prey = this.self.getTarget();
            return prey != null && this.self.distanceToSqr(prey) >= SIGHT * SIGHT;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity prey = this.self.getTarget();
            return prey != null && prey.distanceToSqr(this.self) > 500.0 && this.left() <= 60.0 && this.self.getNavigation().isInProgress();
        }

        @Override
        public void start() {
            this.tick();
        }

        @Override
        public void tick() {
            LivingEntity prey = this.self.getTarget();
            if (prey != null) this.to(prey.getX(), prey.getY() + 8.0, prey.getZ());
        }
    }

    /** Muda de lugar em volta da presa, sempre por cima dela. */
    private static final class Circle extends Fly {
        Circle(Naga self) {
            super(self);
        }

        @Override
        public boolean canUse() {
            return this.self.getTarget() != null && this.self.getNavigation().isDone() && this.self.getRandom().nextInt(60) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity prey = this.self.getTarget();
            BlockPos to = this.self.getNavigation().getTargetPos();
            if (prey == null || to == null || this.left() > 60.0 || !this.self.getNavigation().isInProgress() || to.closerThan(this.self.blockPosition(), 1.0)) return false;
            double far = Math.sqrt(to.distToLowCornerSqr(prey.getX(), prey.getY(), prey.getZ()));
            return far >= 5.0 && far <= 20.0;
        }

        @Override
        public void start() {
            LivingEntity prey = this.self.getTarget();
            if (prey == null) return;
            double around = this.self.getRandom().nextDouble() * Math.PI * 2.0;
            this.to(prey.getX() + Math.cos(around) * 16.0, prey.getY() + 8.0 + this.self.getRandom().nextFloat() * 5.0F, prey.getZ() + Math.sin(around) * 16.0);
        }
    }

    /** Sem presa, plana de um lado para o outro a uma boa altura do chão. */
    private static final class Wander extends Fly {
        private boolean overGround;

        Wander(Naga self) {
            super(self);
        }

        @Override
        public boolean canUse() {
            return this.self.getNavigation().isDone() && this.self.getTarget() == null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.self.getNavigation().isInProgress() && this.left() >= 4.0 && this.self.getTarget() == null;
        }

        @Override
        public void start() {
            this.go(() -> true);
        }

        @Override
        public void tick() {
            // longe do chão, continua procurando um ponto que tenha chão embaixo
            if (!this.overGround) this.go(() -> this.overGround);
        }

        private void go(BooleanSupplier good) {
            Vec3 to = this.somewhere();
            if (to == null || !good.getAsBoolean()) return;
            this.self.getNavigation().setMaxVisitedNodesMultiplier(0.5F);
            this.self.getNavigation().moveTo(this.self.getNavigation().createPath(BlockPos.containing(to), 1), 1.0);
        }

        private @Nullable Vec3 somewhere() {
            Vec3 look = this.self.getViewVector(0.0F), to = HoverRandomPos.getPos(this.self, 24, 24, look.x, look.z, Mth.HALF_PI, 18, 8);
            this.overGround = to != null;
            if (to == null) to = AirAndWaterRandomPos.getPos(this.self, 24, 8, -8, this.self.getX() + look.x, this.self.getZ() + look.z, Mth.HALF_PI);
            if (to == null || !this.self.level().isEmptyBlock(BlockPos.containing(to).below())) return null;
            if (!this.self.level().noCollision(this.self.getBoundingBox().move(to.subtract(this.self.position())))) return null;
            return this.self.level().clip(new ClipContext(this.self.position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.self)).getType() == HitResult.Type.BLOCK ? null : to;
        }
    }
}
