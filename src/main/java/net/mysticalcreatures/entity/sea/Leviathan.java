package net.mysticalcreatures.entity.sea;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * Os três senhores do mar fundo. Rondam sozinhos; a presa eles rodeiam de longe, investem, mordem tudo o que estiver na frente da
 * boca, passam reto e voltam a rodear. Nenhum sobe à tona por conta própria, e no seco nenhum se mexe.
 */
public abstract class Leviathan extends SeaCreature {
    private static final TagKey<Block> BREAKS = TagKey.create(Registries.BLOCK, MysticalCreatures.id("leviathan_breaks"));
    /** Um leviatã por região, longe do centro do mundo, e só onde o mar é fundo. */
    private static final double LONELY = 192.0;
    private static final int CALM = 400, DEPTH = 14;
    /** Rodeia a esta distância e investe depois deste tempo. */
    private static final double ORBIT = 15.0;
    private static final int PATIENCE = 50;
    /** Metade do lado da boca, e a que distância do meio do corpo ela fica. */
    private static final double MAW = 2.6;
    private int sinceRoar = 400;

    protected Leviathan(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    static boolean roams(Kind kind, ServerLevelAccessor level, BlockPos pos) {
        if ((long) pos.getX() * pos.getX() + (long) pos.getZ() * pos.getZ() < (long) CALM * CALM) return false;
        // com água de sobra em cima também: o corpo tem quatro blocos de altura
        if (!deep(level, pos, 5) || pos.getY() > level.getSeaLevel() - DEPTH + 5 || !deep(level, new BlockPos(pos.getX(), level.getSeaLevel() - 1, pos.getZ()), DEPTH)) return false;
        return level.getEntitiesOfClass(Leviathan.class, new AABB(pos).inflate(LONELY), other -> !other.isBaby()).isEmpty();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new Stalk());
        this.goalSelector.addGoal(3, new Roam(0.55, 28.0));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Leviathan.class));
        this.targetSelector.addGoal(2, this.huntsPlayers(10));
        this.targetSelector.addGoal(3, this.preys(LEVIATHAN_PREY, 80));
    }

    /** O rugido, o som dele de perto e o de longe. */
    protected abstract @Nullable MowzAnim roarAnim();

    protected abstract void roars(boolean near);

    @Override
    protected float turn() {
        return 5.0F;
    }

    @Override
    protected double biteReach() {
        return 1.5;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force, boolean emitEvent) {
        return false;
    }

    /** Nem parede nem bloco que cai machucam um corpo destes. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALLING_BLOCK) || source.is(DamageTypes.CRAMMING) || super.isInvulnerableTo(level, source);
    }

    // ---------------------------------------------------------------- a boca

    /** O meio da boca, para onde o corpo aponta. */
    protected final Vec3 mouth() {
        return this.position().add(0.0, this.getBbHeight() * 0.5, 0.0).add(Vec3.directionFromRotation(this.getXRot(), this.yBodyRot).scale(this.getBbWidth() * 0.55));
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        if (anim == this.biteAnim() && tick == this.biteTick()) this.snap(level);
    }

    /** Fecha a boca: morde todos os que couberem nela e parte os barcos. */
    private void snap(ServerLevel level) {
        Vec3 mouth = this.mouth();
        AABB maw = AABB.ofSize(mouth, MAW * 2.0, MAW * 2.0, MAW * 2.0);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, maw, other -> other != this && other.isAlive() && !(other instanceof Leviathan) && !this.isAlliedTo(other))) this.landBite(level, victim);
        for (AbstractBoat boat : level.getEntitiesOfClass(AbstractBoat.class, maw.inflate(1.0))) wreck(level, boat);
        level.sendParticles(ParticleTypes.BUBBLE, mouth.x, mouth.y, mouth.z, 30, 1.2, 1.2, 1.2, 0.1);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (!this.isInWater()) return;
        LivingEntity target = this.getTarget();
        this.sinceRoar++;
        MowzAnim roar = this.roarAnim();
        if (roar != null && this.idle() && this.sinceRoar > (target == null ? 900 : 300) && this.random.nextInt(target == null ? 200 : 60) == 0) {
            this.sinceRoar = 0;
            this.animate(roar);
            this.roars(target != null || level.getNearestPlayer(this, 32.0) != null);
        }
        if (target != null && this.horizontalCollision && this.tickCount % 8 == 0) this.clear(level, this.getBoundingBox().inflate(1.0, 0.5, 1.0), state -> state.is(BREAKS));
    }

    // ---------------------------------------------------------------- objetivos

    /** Um ponto na água, longe da tona e do fundo, que dá para ver daqui. */
    final @Nullable Vec3 wander(Vec3 from, double far, @Nullable Vec3 way) {
        for (int i = 0; i < 12; i++) {
            float yaw = way == null || i > 7 ? this.random.nextFloat() * 360.0F : (float) Math.toDegrees(Math.atan2(-way.x, way.z)) + (this.random.nextFloat() - 0.5F) * 80.0F;
            Vec3 to = from.add(Vec3.directionFromRotation((this.random.nextFloat() - 0.5F) * 40.0F, yaw).scale(far * (0.5 + this.random.nextDouble() * 0.5)));
            if (!this.level().isLoaded(BlockPos.containing(to)) || !this.isWater(BlockPos.containing(to))) continue;
            double top = this.surface(to) - this.getBbHeight() - 2.0, low = this.floor(to, 24) + 1.5;
            if (top < low) continue;
            to = new Vec3(to.x, Math.max(low, Math.min(top, to.y)), to.z);
            if (this.level().clip(new ClipContext(this.position().add(0.0, 1.0, 0.0), to.add(0.0, 1.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return to;
        }
        return null;
    }

    /** Ronda o mar, sempre mais ou menos para a frente. */
    protected final class Roam extends Goal {
        private final double pace, far;
        private @Nullable Vec3 to;
        private int left;

        protected Roam(double pace, double far) {
            this.pace = pace;
            this.far = far;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!Leviathan.this.isInWater()) return false;
            this.to = Leviathan.this.wander(Leviathan.this.position(), this.far, Leviathan.this.getLookAngle());
            return this.to != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.to != null && this.left > 0 && Leviathan.this.isInWater() && !Leviathan.this.horizontalCollision && Leviathan.this.distanceToSqr(this.to) > 9.0;
        }

        @Override
        public void start() {
            this.left = 200;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.left--;
            if (this.to != null) Leviathan.this.moveControl.setWantedPosition(this.to.x, this.to.y, this.to.z, this.pace);
        }
    }

    /** Rodeia, investe e morde; depois passa reto e volta a rodear. */
    protected final class Stalk extends Goal {
        private int patience, passing;
        private boolean right;
        private Vec3 past = Vec3.ZERO;

        protected Stalk() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return !Leviathan.this.isBaby() && Leviathan.this.isInWater() && huntable(Leviathan.this.getTarget());
        }

        @Override
        public void start() {
            this.patience = PATIENCE;
            this.passing = 0;
            this.right = Leviathan.this.random.nextBoolean();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Leviathan self = Leviathan.this;
            LivingEntity target = self.getTarget();
            if (target == null || !(self.level() instanceof ServerLevel level)) return;
            Vec3 at = target.getBoundingBox().getCenter();
            if (this.passing > 0) {
                this.passing--;
                self.moveControl.setWantedPosition(this.past.x, this.past.y, this.past.z, 1.0);
                return;
            }
            double far = self.position().distanceTo(at);
            if (this.patience > 0 && far < ORBIT * 2.0) {
                // na roda, sempre um quarto de volta à frente
                this.patience--;
                Vec3 out = self.position().subtract(at).multiply(1.0, 0.0, 1.0);
                if (out.lengthSqr() < 1.0) out = self.getLookAngle().multiply(1.0, 0.0, 1.0);
                Vec3 next = out.normalize().yRot((float) Math.toRadians(this.right ? 50.0 : -50.0)).scale(ORBIT);
                self.goTo(at.x + next.x, at.y - 3.0, at.z + next.z, 0.8);
                return;
            }
            self.goTo(at.x, at.y - self.getBbHeight() * 0.5, at.z, 1.25);
            Vec3 mouth = self.mouth();
            if (!AABB.ofSize(mouth, MAW * 2.0, MAW * 2.0, MAW * 2.0).intersects(target.getBoundingBox()) && !self.touches(target, 0.3) || !self.doHurtTarget(level, target)) return;
            Vec3 way = self.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
            this.past = self.position().add(way.scale(12.0)).add(0.0, -3.0, 0.0);
            this.passing = 25;
            this.patience = PATIENCE + self.random.nextInt(PATIENCE);
            this.right = self.random.nextBoolean();
        }
    }

    /** Vai para lá sem pôr as costas fora d'água. */
    protected final void goTo(double x, double y, double z, double pace) {
        this.moveControl.setWantedPosition(x, Math.min(y, this.surface(this.position()) - this.getBbHeight() - 0.3), z, pace);
    }
}
