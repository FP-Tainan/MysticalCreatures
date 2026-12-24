package net.mysticalcreatures.entity.ice;

import java.util.EnumSet;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.mowz.MowzLook;
import org.jspecify.annotations.Nullable;

/** O fantasma do cemitério: atravessa paredes, rodeia a presa, dá o susto e investe. De dia, a céu aberto, para e some até escurecer. */
public class Ghost extends IceCreature {
    private static final int DAYTIME = OWN, FROM_CHEST = OWN << 1, SHOPPING_LIST = OWN << 2;
    /** Quanto leva para sumir de dia, em ticks. */
    private static final int FADE = 100;
    private static final EntityDataAccessor<Integer> DAY_TICKS = SynchedEntityData.defineId(Ghost.class, EntityDataSerializers.INT);
    private boolean charging;

    public Ghost(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.moveControl = new Drift(this);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** O jogador morto por outro, ou de queda, afogado ou na lava, às vezes deixa o fantasma dele. */
    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((body, source) -> {
            if (!(body instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level) || !(player.getLastHurtByMob() instanceof Player) || player.getRandom().nextInt(3) != 0) return;
            if (!source.is(DamageTypeTags.IS_FALL) && !source.is(DamageTypeTags.IS_DROWNING) && !source.is(DamageTypes.LAVA) && !player.hasEffect(MobEffects.POISON)) return;
            Ghost ghost = create(level, player.position(), player.getYRot(), EntitySpawnReason.TRIGGERED);
            if (ghost == null) return;
            ghost.mark(DAYTIME, true);
            level.addFreshEntity(ghost);
        });
    }

    private static @Nullable Ghost create(ServerLevel level, Vec3 at, float yaw, EntitySpawnReason reason) {
        if (!(Kind.byId("graveyard_ghost").type().create(level, reason) instanceof Ghost ghost)) return null;
        ghost.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        ghost.finalizeSpawn(level, level.getCurrentDifficultyAt(ghost.blockPosition()), reason, null);
        return ghost;
    }

    /** Sai assustando, do baú ou da terra do cemitério, e não vai longe dali. */
    public static @Nullable Ghost haunt(ServerLevel level, Vec3 at, float yaw, int radius, boolean fromChest) {
        Ghost ghost = create(level, at, yaw, EntitySpawnReason.TRIGGERED);
        if (ghost == null) return null;
        ghost.mark(FROM_CHEST, fromChest);
        ghost.setHomeTo(BlockPos.containing(at), radius);
        if (fromChest) ghost.setPersistenceRequired();
        level.addFreshEntity(ghost);
        ghost.animate(MowzAnim.GHOST_SCARE);
        return ghost;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DAY_TICKS, 0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        // sem caminho: vai reto, através do que houver
        return new FlyingPathNavigation(this, level) {
            @Override
            public boolean moveTo(Entity target, double speed) {
                return this.moveTo(target.getX(), target.getY(), target.getZ(), speed);
            }

            @Override
            public boolean moveTo(double x, double y, double z, double speed) {
                this.mob.getMoveControl().setWantedPosition(x, y, z, speed);
                return true;
            }
        };
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(3, new Charge());
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                this.interval = 60;
                return super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F, 1.0F) {
            @Override
            public boolean canContinueToUse() {
                return !(this.lookAt instanceof Player player && player.isCreative()) && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, null));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, PathfinderMob.class, 10, false, false, (other, level) -> other instanceof PathfinderMob mob && Fright.isVillager(mob)));
    }

    public final boolean isFromChest() {
        return this.marked(FROM_CHEST);
    }

    /** Uma em duzentas é só uma lista de compras assombrada. */
    public final boolean isShoppingList() {
        return this.marked(SHOPPING_LIST);
    }

    public final void setShoppingList(boolean list) {
        this.mark(SHOPPING_LIST, list);
    }

    /** Parado pela luz do dia. */
    public final boolean isDaytime() {
        return this.marked(DAYTIME);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setVariant(this.random.nextInt(3));
        this.setShoppingList(this.random.nextInt(200) == 0);
        return data;
    }

    // ---------------------------------------------------------------- dia e noite

    @Override
    public boolean isNoAi() {
        return this.isDaytime() || super.isNoAi();
    }

    @Override
    public boolean isSilent() {
        return this.isDaytime() || super.isSilent();
    }

    @Override
    protected void tickBody() {
        this.noPhysics = true;
        if (!(this.level() instanceof ServerLevel level) || super.isNoAi() || this.isDeadOrDying()) return;
        // o original olhava a luz de tocha no lugar da do sol, e só parava perto de uma
        boolean day = !this.isFromChest() && level.isBrightOutside() && level.canSeeSky(this.blockPosition().above(4));
        if (day && !this.isDaytime()) this.animate(MowzAnim.GHOST_SCARE);
        this.mark(DAYTIME, day);
        int ticks = day ? Math.min(FADE, this.entityData.get(DAY_TICKS) + 1) : 0;
        this.entityData.set(DAY_TICKS, ticks);
        if (day) this.setDeltaMovement(Vec3.ZERO);
        this.setInvisible(ticks >= FADE || this.hasEffect(MobEffects.INVISIBILITY));
    }

    @Override
    public void travel(Vec3 input) {
        super.travel(this.isDaytime() ? Vec3.ZERO : input);
    }

    // ---------------------------------------------------------------- golpes

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim != MowzAnim.GHOST_HIT || tick != 4 && tick != 5 || target == null || this.distanceTo(target) >= 1.4F) return;
        this.cry("ghost_attack", this.getSoundVolume(), this.getVoicePitch());
        this.doHurtTarget(level, target);
    }

    /** Um susto em cada três vem com o grito, e o fantasma passa na cara de quem joga. */
    @Override
    protected void showAnim(MowzAnim anim, int tick) {
        if (anim != MowzAnim.GHOST_SCARE || tick != 3 || this.isShoppingList() || this.random.nextInt(3) != 0) return;
        SoundEvent scream = iceSound("ghost_jumpscare");
        if (scream != null) this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), scream, this.getSoundSource(), this.getSoundVolume(), this.getVoicePitch(), false);
        this.level().addParticle(new TintParticle(TintParticle.GHOST_SCARE, this.getVariant()), this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
    }

    @Override
    public boolean canBeHitByProjectile() {
        // as flechas também o atravessam, como tudo o mais
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {}

    @Override
    boolean scares(PathfinderMob other) {
        return Fright.isVillager(other);
    }

    @Override
    public boolean turnsToStone() {
        return false;
    }

    /** O papel na mão de um jogador o lembra das compras. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.PAPER) || this.isShoppingList()) return super.mobInteract(player, hand);
        if (this.level() instanceof ServerLevel) {
            this.setShoppingList(true);
            this.cry("bestiary_page", 1.0F, 1.0F);
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** O do baú guarda o que havia na masmorra. */
    @Override
    protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        if (this.isFromChest()) this.dropFromLootTable(level, source, playerKilled, BuiltInLootTables.SIMPLE_DUNGEON);
        else super.dropFromLootTable(level, source, playerKilled);
    }

    // ---------------------------------------------------------------- dados

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("DaytimeMode", this.isDaytime());
        output.putInt("DaytimeCounter", this.entityData.get(DAY_TICKS));
        output.putBoolean("FromChest", this.isFromChest());
        output.putBoolean("ShoppingList", this.isShoppingList());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mark(DAYTIME, input.getBooleanOr("DaytimeMode", false));
        this.entityData.set(DAY_TICKS, input.getIntOr("DaytimeCounter", 0));
        this.mark(FROM_CHEST, input.getBooleanOr("FromChest", false));
        this.setShoppingList(input.getBooleanOr("ShoppingList", false));
    }

    /** Pisca devagar à noite; de dia vai sumindo. */
    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        look.alpha = this.isDaytime() ? (101 - Math.min(this.entityData.get(DAY_TICKS), FADE)) / 100.0F : (Mth.sin((this.tickCount + partialTick) * 0.1F) + 1.0F) * 0.5F + 0.1F;
        look.alpha = Math.min(look.alpha, 1.0F);
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        look.paper = this.isShoppingList();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return iceSound("ghost_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return iceSound("ghost_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return iceSound("ghost_die");
    }

    // ---------------------------------------------------------------- movimento

    /** Um empurrão por tick no rumo do que quer; olha para o alvo ou para onde vai. */
    private static final class Drift extends MoveControl<Ghost> {
        Drift(Ghost ghost) {
            super(ghost);
        }

        @Override
        public void tick() {
            if (this.operation != Operation.MOVE_TO) return;
            Vec3 way = new Vec3(this.wantedX - this.mob.getX(), this.wantedY - this.mob.getY(), this.wantedZ - this.mob.getZ());
            double distance = way.length();
            if (distance < this.mob.getBoundingBox().getSize()) {
                this.operation = Operation.WAIT;
                this.mob.setDeltaMovement(this.mob.getDeltaMovement().scale(0.5));
                return;
            }
            this.mob.setDeltaMovement(this.mob.getDeltaMovement().add(way.scale(this.speedModifier * 0.025 / distance)));
            LivingEntity target = this.mob.getTarget();
            Vec3 toward = target == null ? this.mob.getDeltaMovement() : target.position().subtract(this.mob.position());
            this.mob.setYRot(-(float) Mth.atan2(toward.x, toward.z) * Mth.RAD_TO_DEG);
            this.mob.yBodyRot = this.mob.getYRot();
        }
    }

    /** Vai para um canto da vista da presa, dá o susto dali e investe através dela; depois começa de novo. */
    private final class Charge extends Goal {
        private boolean lurking = true;
        private @Nullable Vec3 spot;

        Charge() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return Ghost.this.getTarget() != null && !Ghost.this.charging;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = Ghost.this.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public void start() {
            Ghost.this.charging = true;
        }

        @Override
        public void stop() {
            this.lurking = true;
            this.spot = null;
            Ghost.this.charging = false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Ghost self = Ghost.this;
            LivingEntity target = self.getTarget();
            if (target == null) return;
            if (self.idle() && self.distanceTo(target) < 1.4F) self.animate(MowzAnim.GHOST_HIT);
            if (!this.lurking) {
                self.getNavigation().moveTo(target, 1.2);
                if (self.distanceToSqr(target.getX(), target.getY(0.5), target.getZ()) < 3.0) this.stop();
                return;
            }
            if (this.spot == null) {
                Vec3 at = Gaze.inFrontOf(target, 4 + self.random.nextInt(5), 90.0F + self.random.nextInt(180));
                this.spot = self.distanceToSqr(at) > 30.0 ? at : self.position();
            }
            self.getNavigation().moveTo(this.spot.x, this.spot.y + 0.5, this.spot.z, 1.0);
            if (self.distanceToSqr(this.spot) >= 9.0) return;
            if (self.idle()) self.animate(MowzAnim.GHOST_SCARE);
            this.lurking = false;
            this.spot = null;
        }
    }
}
