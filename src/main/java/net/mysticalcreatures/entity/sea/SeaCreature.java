package net.mysticalcreatures.entity.sea;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceCreature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.saint.Roles;

/**
 * A base das criaturas do mar. A velocidade de cada uma é em blocos por tick: ela vira aos poucos para onde quer ir e nada em linha
 * reta, com caminho calculado ou sem. Fora d'água se debate até faltar ar.
 */
public abstract class SeaCreature extends IceCreature {
    static final TagKey<EntityType<?>> REEF_PREY = prey("reef_prey"), LEVIATHAN_PREY = prey("leviathan_prey"), ELECTRIC = prey("electric");
    /** Depois de matar um bicho, fica sem fome por este tempo: o mar não se esvazia. */
    private static final int FULL = 1200;
    protected final Roles roles = new Roles();
    private int full;

    protected SeaCreature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        if (this.kind().move == Kind.Move.SWIM) this.moveControl = new Steer(this);
    }

    private static TagKey<EntityType<?>> prey(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id(id));
    }

    /** O que cada espécie exige do lugar além de ser água. */
    public static boolean mayBeBorn(Kind kind, ServerLevelAccessor level, BlockPos pos) {
        return switch (kind.ice) {
            case COLOSSOTEUS, GRAN_MAJA, ALPHA_REAVERFISH -> Leviathan.roams(kind, level, pos);
            case SEA_PHANTOM -> level.getLevel().isDarkOutside() && deep(level, pos, 6);
            case RIFFHEAD -> deep(level, pos, 12);
            case MAKA_MAKA, BATHOTRAP, MEGASTAR, SEA_SLUDGE -> level.canSeeSky(pos) || deep(level, pos, 3);
            default -> true;
        };
    }

    /** Há tantos blocos de água daqui para baixo. */
    static boolean deep(LevelReader level, BlockPos pos, int blocks) {
        for (int down = 0; down < blocks; down++) if (!level.getFluidState(pos.below(down)).is(FluidTags.WATER)) return false;
        return true;
    }

    @Override
    public boolean turnsToStone() {
        return false;
    }

    // ---------------------------------------------------------------- a água

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    protected final boolean isWater(BlockPos pos) {
        return this.level().getFluidState(pos).is(FluidTags.WATER);
    }

    /** A que altura fica a tona acima dela; fora d'água, os pés dela. */
    protected final double surface(Vec3 from) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(from).mutable();
        int top = this.level().getMaxY();
        while (pos.getY() < top && this.isWater(pos)) pos.move(0, 1, 0);
        return pos.getY() - 0.1;
    }

    /** A que altura fica o primeiro bloco firme debaixo dela, até tantos blocos. */
    protected final double floor(Vec3 from, int most) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(from).mutable();
        for (int i = 0; i < most && this.isWater(pos); i++) pos.move(0, -1, 0);
        return pos.getY() + 1;
    }

    /** Se o ar falta a ela fora d'água; os anfíbios respondem que não. */
    protected boolean driesOut() {
        return true;
    }

    @Override
    public void baseTick() {
        int air = this.getAirSupply();
        super.baseTick();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) return;
        if (this.isInWater() || !this.driesOut()) {
            this.setAirSupply(this.getMaxAirSupply());
            return;
        }
        this.setAirSupply(air - 1);
        if (air - 1 > -20) return;
        this.setAirSupply(0);
        this.hurtServer(level, this.damageSources().dryOut(), Math.max(2.0F, this.getMaxHealth() / 40.0F));
    }

    /** No seco, os pequenos pulam de lado; os grandes só pesam. */
    protected boolean flops() {
        return this.kind().move == Kind.Move.SWIM && this.getBbWidth() < 2.0F;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.full > 0) this.full--;
        if (this.isInWater() || !this.flops() || !this.onGround() || !this.verticalCollision) return;
        this.setDeltaMovement(this.getDeltaMovement().add((this.random.nextFloat() * 2.0F - 1.0F) * 0.05F, 0.4, (this.random.nextFloat() * 2.0F - 1.0F) * 0.05F));
        this.setOnGround(false);
        this.needsSync = true;
        this.playSound(SoundEvents.COD_FLOP, 1.0F, 1.1F);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.holds(this.anim())) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (this.kind().move != Kind.Move.SWIM || !this.isInWater()) {
            super.travel(input);
            return;
        }
        this.moveRelative(this.getSpeed(), input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
    }

    /** Anda pelo fundo do mar: a água não a levanta nem a atrasa. */
    protected final void crawls() {
        this.setPathfindingMalus(PathType.WATER, 0.0F);
        this.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY).setBaseValue(1.0);
        this.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.1);
    }

    /** A pose de quem anda pelo fundo. */
    protected final String creeping() {
        double x = this.getX() - this.xo, z = this.getZ() - this.zo;
        return x * x + z * z > 1.0E-5 ? "walk" : "idle";
    }

    /** Nascida no meio do mar, desce até o fundo. */
    protected boolean livesOnTheFloor() {
        return false;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        if (this.livesOnTheFloor() && (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION)) {
            BlockPos.MutableBlockPos pos = this.blockPosition().mutable();
            while (pos.getY() > level.getMinY() && level.getFluidState(pos.below()).is(FluidTags.WATER)) pos.move(0, -1, 0);
            this.snapTo(this.getX(), pos.getY(), this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
        }
        return data;
    }

    // ---------------------------------------------------------------- caça

    /** Os bichos desta lista, dentro d'água e só com fome. */
    protected final Goal preys(TagKey<EntityType<?>> tag, int interval) {
        return new NearestAttackableTargetGoal<>(this, LivingEntity.class, interval, true, false, (other, level) -> this.full <= 0 && other.isInWater() && other.is(tag) && other.getType() != this.getType());
    }

    /** O jogador dentro d'água, ou no barco. */
    protected final Goal huntsPlayers(int interval) {
        return new NearestAttackableTargetGoal<>(this, Player.class, interval, true, false, (other, level) -> huntable(other) && (other.isInWater() || other.getVehicle() instanceof AbstractBoat));
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) {
        if (!(victim instanceof Player)) this.full = FULL;
        return super.killedEntity(level, victim, source);
    }

    /** A animação da mordida, o tick em que ela pega e a folga entre as duas caixas. */
    protected @Nullable MowzAnim biteAnim() {
        return null;
    }

    protected int biteTick() {
        return 5;
    }

    protected double biteReach() {
        return 0.5;
    }

    protected final boolean touches(Entity other, double slack) {
        return this.getBoundingBox().inflate(slack).intersects(other.getBoundingBox());
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        MowzAnim bite = this.biteAnim();
        if (bite == null) return target instanceof LivingEntity victim && this.landBite(level, victim);
        if (!this.idle()) return false;
        this.animate(bite);
        return true;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim == this.biteAnim() && tick == this.biteTick() && target != null && this.touches(target, this.biteReach() + 0.6)) this.landBite(level, target);
    }

    /** A mordida que pegou; devolve se feriu. */
    protected boolean landBite(ServerLevel level, LivingEntity target) {
        return this.bite(level, target, 1.0F);
    }

    /** Faz em pedaços o barco em que ele está. */
    static void wreck(ServerLevel level, AbstractBoat boat) {
        String wood = BuiltInRegistries.ENTITY_TYPE.getKey(boat.getType()).getPath().replaceFirst("(_chest)?_(boat|raft)$", "");
        boat.ejectPassengers();
        if (level.getGameRules().get(GameRules.ENTITY_DROPS)) {
            BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(wood + "_planks")).ifPresent(planks -> boat.spawnAtLocation(level, new ItemStack(planks, 3)));
            boat.spawnAtLocation(level, new ItemStack(Items.STICK, 2));
        }
        boat.kill(level);
    }

    // ---------------------------------------------------------------- desenho e voz

    /** A pose de agora. */
    protected String pose() {
        if (!this.isInWater()) return "idle";
        double x = this.getX() - this.xo, y = this.getY() - this.yo, z = this.getZ() - this.zo;
        return x * x + y * y + z * z > 4.0E-4 ? "swim" : "idle";
    }

    /** Embica com o corpo quando sobe e quando desce. */
    protected boolean tilts() {
        return this.kind().move == Kind.Move.SWIM;
    }

    @Override
    protected void tickBody() {
        if (this.level().isClientSide()) this.roles.play(this.pose(), 5);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        this.roles.look(look.saint, partialTick);
        look.pitch = this.tilts() && this.isInWater() ? this.getXRot(partialTick) : 0.0F;
    }

    static @Nullable SoundEvent seaSound(String event) {
        return MysticalCreatures.sound("sea." + event);
    }

    protected final void roar(String event, float volume, float pitch) {
        SoundEvent sound = seaSound(event);
        if (sound != null) this.playSound(sound, volume, pitch);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return seaSound(this.kind().id + "_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        SoundEvent own = seaSound(this.kind().id + "_hurt");
        return own == null ? SoundEvents.COD_HURT : own;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        SoundEvent own = seaSound(this.kind().id + "_die");
        return own == null ? SoundEvents.COD_DEATH : own;
    }

    @Override
    protected SoundEvent getSwimSound() {
        return SoundEvents.FISH_SWIM;
    }

    // ---------------------------------------------------------------- objetivos

    /** Quantos graus ela vira por tick. */
    protected float turn() {
        return 12.0F;
    }

    /** Nada atrás da presa e morde quando a alcança. */
    protected class Hunt extends Goal {
        private final double pace;
        private final int rest;
        private int wait, path;

        protected Hunt(double pace, int rest) {
            this.pace = pace;
            this.rest = rest;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = SeaCreature.this.getTarget();
            return target != null && target.isAlive() && SeaCreature.this.isInWater();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            SeaCreature.this.navigation.stop();
        }

        @Override
        public void tick() {
            SeaCreature self = SeaCreature.this;
            LivingEntity target = self.getTarget();
            if (target == null || !(self.level() instanceof ServerLevel level)) return;
            self.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.wait > 0) this.wait--;
            if (this.wait <= 0 && self.touches(target, self.biteReach())) {
                this.wait = this.rest;
                self.doHurtTarget(level, target);
            }
            if (self.hasLineOfSight(target)) {
                self.navigation.stop();
                Vec3 at = target.getBoundingBox().getCenter();
                self.moveControl.setWantedPosition(at.x, Math.min(at.y - self.getBbHeight() * 0.5, self.surface(self.position()) - self.getBbHeight()), at.z, this.pace);
            } else if (--this.path <= 0) {
                this.path = 10;
                self.navigation.moveTo(target, this.pace);
            }
        }
    }

    /** O passeio de quem anda no fundo: um ponto do chão por perto, e não do meio da água, onde ela não chega. */
    protected final class Crawl extends Goal {
        private final double pace;
        private final int interval;

        protected Crawl(double pace, int interval) {
            this.pace = pace;
            this.interval = interval;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            SeaCreature self = SeaCreature.this;
            if (self.random.nextInt(reducedTickDelay(this.interval)) != 0) return false;
            for (int i = 0; i < 6; i++) {
                BlockPos.MutableBlockPos pos = self.blockPosition().offset(self.random.nextInt(17) - 8, 3, self.random.nextInt(17) - 8).mutable();
                for (int down = 0; down < 8 && self.isWater(pos.below()); down++) pos.move(0, -1, 0);
                if (self.isWater(pos) && !self.isWater(pos.below()) && self.navigation.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.pace)) return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return !SeaCreature.this.navigation.isDone();
        }

        @Override
        public void stop() {
            SeaCreature.this.navigation.stop();
        }
    }

    /** O cardume: cada um segue o vizinho mais velho, e esse nada para onde quer. */
    protected final class School extends Goal {
        private @Nullable LivingEntity leader;
        private int wait;

        protected School() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            SeaCreature self = SeaCreature.this;
            if (!self.isInWater() || --this.wait > 0) return false;
            this.wait = 20 + self.random.nextInt(20);
            LivingEntity eldest = self;
            for (LivingEntity other : self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(10.0), other -> other.getType() == self.getType() && other.isInWater())) if (other.getId() < eldest.getId()) eldest = other;
            this.leader = eldest;
            return eldest != self && self.distanceToSqr(eldest) > 9.0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.leader != null && this.leader.isAlive() && this.leader.isInWater() && SeaCreature.this.isInWater() && SeaCreature.this.distanceToSqr(this.leader) > 5.0 && SeaCreature.this.distanceToSqr(this.leader) < 256.0;
        }

        @Override
        public void tick() {
            if (SeaCreature.this.tickCount % 10 < 2 || SeaCreature.this.navigation.isDone()) SeaCreature.this.navigation.moveTo(this.leader, 1.2);
        }

        @Override
        public void stop() {
            this.leader = null;
            SeaCreature.this.navigation.stop();
        }
    }

    /** Vira aos poucos para onde quer ir e nada para a frente; de lado, vai mais devagar. */
    static final class Steer extends MoveControl<SeaCreature> {
        Steer(SeaCreature self) {
            super(self);
        }

        private void stop() {
            this.mob.setSpeed(0.0F);
            this.mob.setZza(0.0F);
            this.mob.setYya(0.0F);
        }

        @Override
        public void tick() {
            SeaCreature self = this.mob;
            boolean going = this.operation == MoveControl.Operation.MOVE_TO;
            this.operation = MoveControl.Operation.WAIT;
            double x = this.wantedX - self.getX(), y = this.wantedY - self.getY(), z = this.wantedZ - self.getZ(), flat = Math.sqrt(x * x + z * z), far = Math.sqrt(flat * flat + y * y);
            if (!going || !self.isInWater() || far < 0.05) {
                this.stop();
                self.setXRot(self.getXRot() * 0.9F);
                return;
            }
            float yaw = flat < 0.05 ? self.getYRot() : (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90.0F, off = Math.abs(Mth.wrapDegrees(yaw - self.getYRot()));
            self.setYRot(this.rotlerp(self.getYRot(), yaw, self.turn()));
            self.yBodyRot = self.yHeadRot = self.getYRot();
            self.setXRot(this.rotlerp(self.getXRot(), Math.clamp((float) (-Mth.atan2(y, flat) * Mth.RAD_TO_DEG), -70.0F, 70.0F), self.turn() * 0.6F));
            float speed = (float) (this.speedModifier * self.getAttributeValue(Attributes.MOVEMENT_SPEED)) * (1.0F - 0.7F * Math.clamp((off - 20.0F) / 100.0F, 0.0F, 1.0F));
            // o empuxo que, com o arrasto da água, dá esta velocidade; perto do ponto, freia
            self.setSpeed(speed * 0.1F * (float) Math.min(1.0, far / 1.5 + 0.2));
            self.setZza((float) Math.max(0.05, flat / far));
            self.setYya((float) (y / far));
        }
    }
}
