package net.mysticalcreatures.entity.rift;

import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.BlockUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.ice.IceLook;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.entity.small.SmallCreature;
import net.mysticalcreatures.item.RiftItems;
import org.jspecify.annotations.Nullable;

/**
 * Os endermen do Enderman Overhaul. O fundo é o do enderman do jogo: só ataca quem o encara ou o fere, congela enquanto o olham, some das flechas
 * e da água e leva blocos embora. O {@link RiftBreed} diz o que muda em cada bioma, e aqui ficam os golpes que pedem só um efeito; as espécies com
 * truque próprio têm a sua classe.
 */
public class RiftEnderman extends SmallCreature {
    private static final EntityDataAccessor<Optional<BlockState>> CARRIED = SynchedEntityData.defineId(RiftEnderman.class, EntityDataSerializers.OPTIONAL_BLOCK_STATE);
    private static final Identifier HASTE = MysticalCreatures.id("rift_haste");
    /** Está com raiva; a raiva veio de um olhar; está chamando os outros. */
    protected static final int ANGRY = NEXT, STARED = NEXT << 1, CALLING = NEXT << 2;
    /** O grito de quem foi encarado, no máximo a cada tantos ticks. */
    private static final int STARE_PAUSE = 400;
    private int angrySince, staredAt = -STARE_PAUSE;
    private boolean wasAngry;

    public RiftEnderman(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        if (this.breed().melts) this.setPathfindingMalus(PathType.WATER, -1.0F);
    }

    public final RiftBreed breed() {
        return RiftBreed.of(this.kind().ice);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CARRIED, Optional.empty());
    }

    /** O que cada um exige do lugar além da regra de luz, só para nascer sozinho. */
    public static boolean mayBeBorn(Kind kind, ServerLevelAccessor level, BlockPos pos) {
        return switch (kind.ice) {
            case CAVE_ENDERMAN -> pos.getY() < level.getSeaLevel() && !level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK);
            case CORAL_ENDERMAN -> pos.getY() < level.getSeaLevel() - 5 && level.getFluidState(pos.below()).is(FluidTags.WATER) && isDarkEnoughToSpawn(level, pos, level.getRandom());
            default -> true;
        };
    }

    // ---------------------------------------------------------------- objetivos

    @Override
    protected void registerGoals() {
        RiftBreed breed = this.breed();
        // o do brejo anda pelo fundo
        if (breed.melts) this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Freeze(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0, 0.0F));
        this.lookAbout();
        this.anger();
    }

    protected final void lookAbout() {
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        if (!this.breed().carries) return;
        this.goalSelector.addGoal(10, new Drop(this));
        this.goalSelector.addGoal(11, new Take(this));
    }

    protected final void anger() {
        if (this.breed().minds) this.targetSelector.addGoal(1, new Glared(this));
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Endermite.class, true, false));
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0.0F;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || this.carried() != null;
    }

    // ---------------------------------------------------------------- raiva

    public final boolean isAngry() {
        return this.marked(ANGRY);
    }

    public final boolean isCalling() {
        return this.marked(CALLING);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        boolean angry = this.getTarget() != null;
        this.angrySince = angry ? this.tickCount : 0;
        this.mark(ANGRY, angry);
        if (!angry) this.mark(STARED, false);
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (!angry || !this.breed().hastes) speed.removeModifier(HASTE);
        else if (!speed.hasModifier(HASTE)) speed.addTransientModifier(new AttributeModifier(HASTE, 0.15, AttributeModifier.Operation.ADD_VALUE));
    }

    /** Este jogador o encara: de cara limpa, sem abóbora na cabeça nem capuz de enderman nos ombros. */
    public final boolean isGlaredBy(Player player) {
        return this.breed().minds && LivingEntity.PLAYER_NOT_WEARING_DISGUISE_ITEM.test(player) && !RiftItems.isHooded(player)
                && this.isLookingAtMe(player, 0.025, true, false, this.getEyeY());
    }

    @Override
    public void aiStep() {
        this.jumping = false;
        super.aiStep();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        // de dia, a céu aberto, a raiva passa
        if (level.isBrightOutside() && this.tickCount >= this.angrySince + 600 && !this.isTame() && this.breed().minds) {
            float light = this.getLightLevelDependentMagicValue();
            if (light > 0.5F && level.canSeeSky(this.blockPosition()) && this.random.nextFloat() * 30.0F < (light - 0.4F) * 2.0F) {
                this.setTarget(null);
                this.blink();
            }
        }
        super.customServerAiStep(level);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        if (target != null && this.tickCount % 20 == 0) this.oppress(level, target);
        if (this.kind().ice == Kind.Ice.SNOWY_ENDERMAN) this.frost(level);
    }

    /** O que a presença dele faz com a presa, a cada segundo. */
    private void oppress(ServerLevel level, LivingEntity target) {
        switch (this.kind().ice) {
            case DARK_OAK_ENDERMAN -> {
                if (this.distanceToSqr(target) > 400.0) return;
                if (!target.hasEffect(MobEffects.DARKNESS)) level.playSound(null, target.blockPosition(), riftSound("dark_oak_darkness"), this.getSoundSource(), 1.0F, 1.0F);
                target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 1), this);
            }
            case WINDSWEPT_HILLS_ENDERMAN -> {
                if (this.distanceToSqr(target) <= 400.0) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2), this);
            }
            default -> { }
        }
    }

    /** A água congela em volta dos pés do da neve. */
    private void frost(ServerLevel level) {
        if (!this.onGround()) return;
        for (BlockPos pos : BlockPos.betweenClosed(this.blockPosition().offset(-2, -1, -2), this.blockPosition().offset(2, -1, 2))) {
            if (!level.isEmptyBlock(pos.above()) || !level.getBlockState(pos).is(Blocks.WATER) || !level.getFluidState(pos).isSource()) continue;
            level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
            level.scheduleTick(pos.immutable(), Blocks.FROSTED_ICE, 60 + this.random.nextInt(60));
        }
    }

    // ---------------------------------------------------------------- golpe

    /** O braço balança sem prender as pernas. */
    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    /** O gesto do golpe; nada = nenhum. */
    protected @Nullable MowzAnim blow() {
        return this.breed().swings ? MowzAnim.RIFT_ATTACK : null;
    }

    /** O que o golpe deixa além do dano. */
    protected void sting(ServerLevel level, LivingEntity victim) {
        switch (this.kind().ice) {
            case SNOWY_ENDERMAN -> {
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100), this);
                if (victim.canFreeze()) victim.setTicksFrozen(victim.getTicksFrozen() + 100);
            }
            case SWAMP_ENDERMAN -> victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 2), this);
            default -> { }
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        MowzAnim blow = this.blow();
        if (blow != null) this.animate(blow);
        boolean hit = this.landHit(level, target);
        if (hit && target instanceof LivingEntity victim) this.sting(level, victim);
        return hit;
    }

    // ---------------------------------------------------------------- dano

    @Override
    public boolean isSensitiveToWater() {
        return this.breed().melts;
    }

    /** As montarias não se machucam ao cair; eles, sim. */
    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        int harm = this.calculateFallDamage(distance, multiplier);
        if (harm <= 0) return false;
        this.playSound(harm > 4 ? this.getFallSounds().big() : this.getFallSounds().small(), 1.0F, 1.0F);
        this.hurt(source, harm);
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isInvulnerableTo(level, source)) return false;
        boolean mayBlink = this.mayBlink() && !this.isPassenger();
        // das flechas ele some; quem não se teleporta as leva
        if (mayBlink && source.is(DamageTypeTags.IS_PROJECTILE) && !(source.getDirectEntity() instanceof AbstractThrownPotion)) {
            this.flee();
            return false;
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (!mayBlink || !this.isAlive()) return hurt;
        if (source.getDirectEntity() instanceof AbstractThrownPotion) this.flee();
        else if (!(source.getEntity() instanceof LivingEntity) && this.random.nextInt(10) != 0) this.blink();
        return hurt;
    }

    @Override
    public boolean projectileReceivesSideEffectsOnHit(boolean wasHurt) {
        return wasHurt;
    }

    // ---------------------------------------------------------------- teleporte

    protected boolean mayBlink() {
        return this.breed().blinks;
    }

    private void flee() {
        for (int i = 0; i < 64; i++) if (this.blink()) return;
    }

    /** Some e aparece num lugar qualquer a até 32 blocos. */
    public final boolean blink() {
        if (!this.isAlive()) return false;
        return this.blink(this.getX() + (this.random.nextDouble() - 0.5) * 64.0, this.getY() + this.random.nextInt(64) - 32, this.getZ() + (this.random.nextDouble() - 0.5) * 64.0);
    }

    /** Aparece 16 blocos mais perto dela, mais ou menos. */
    public final boolean blinkTowards(Entity prey) {
        Vec3 way = new Vec3(prey.getX() - this.getX(), prey.getEyeY() - this.getY(0.5), prey.getZ() - this.getZ()).normalize().scale(16.0);
        return this.blink(this.getX() + (this.random.nextDouble() - 0.5) * 8.0 + way.x, this.getY() + this.random.nextInt(16) - 8 + way.y, this.getZ() + (this.random.nextDouble() - 0.5) * 8.0 + way.z);
    }

    public boolean blink(double x, double y, double z) {
        if (this.level().isClientSide() || !this.mayBlink() || this.isPassenger()) return false;
        Vec3 before = this.position();
        if (!this.randomTeleport(x, y, z, true, BlockTags.ENDERMAN_DOES_NOT_TELEPORT_TO)) return false;
        this.blinked(before);
        return true;
    }

    /** O rastro e o som de quem saiu dali. */
    protected final void blinked(Vec3 before) {
        Level level = this.level();
        level.gameEvent(GameEvent.TELEPORT, before, GameEvent.Context.of(this));
        if (this.isSilent()) return;
        BlockPos from = BlockPos.containing(before);
        level.levelEvent(2018, from, BlockUtil.clampedPackDifferenceInPosition(from, this.blockPosition(), 127, 127, 127));
        level.playSound(null, before.x, before.y, before.z, SoundEvents.ENDERMAN_TELEPORT, this.getSoundSource());
        this.playSound(SoundEvents.ENDERMAN_TELEPORT);
    }

    @Override
    public boolean canRandomlyTeleportTo(double x, double y, double z) {
        return !this.level().getBlockState(BlockPos.containing(x, y, z).below()).getFluidState().is(FluidTags.WATER);
    }

    // ---------------------------------------------------------------- o bloco na mão

    public final @Nullable BlockState carried() {
        return this.entityData.get(CARRIED).orElse(null);
    }

    public final void setCarried(@Nullable BlockState block) {
        this.entityData.set(CARRIED, Optional.ofNullable(block));
    }

    /** O que ele leva embora. */
    protected TagKey<Block> spoils() {
        return BlockTags.ENDERMAN_HOLDABLE;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        BlockState block = this.carried();
        if (block == null) return;
        LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, this.position()).withParameter(LootContextParams.TOOL, new ItemStack(Items.DIAMOND_PICKAXE))
                .withOptionalParameter(LootContextParams.THIS_ENTITY, this);
        for (ItemStack stack : block.getDrops(params)) this.spawnAtLocation(level, stack);
        this.setCarried(null);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.carried() != null) output.store("Carried", BlockState.CODEC, this.carried());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setCarried(input.read("Carried", BlockState.CODEC).filter(block -> !block.isAir()).orElse(null));
    }

    // ---------------------------------------------------------------- pose, partículas e voz

    @Override
    protected String pose() {
        if (!this.moves()) return "idle";
        return this.breed().runs && this.isAngry() ? "run" : "walk";
    }

    @Override
    public void look(IceLook look, float partialTick) {
        super.look(look, partialTick);
        if (this.breed().gapes && this.isAngry()) look.saint.over = "angry";
        if (this.carried() != null) look.saint.also = "hold";
        look.guard = this.breed().shakes && this.isAngry() && !this.isCalling();
    }

    @Override
    protected void tickBody() {
        super.tickBody();
        if (!this.level().isClientSide()) return;
        this.shed();
        boolean angry = this.isAngry();
        if (angry && !this.wasAngry && this.marked(STARED) && this.tickCount >= this.staredAt + STARE_PAUSE) {
            this.staredAt = this.tickCount;
            if (!this.isSilent()) this.level().playLocalSound(this.getX(), this.getEyeY(), this.getZ(), this.stareSound(), this.getSoundSource(), 2.5F, 1.0F, false);
        }
        this.wasAngry = angry;
    }

    private void shed() {
        ParticleOptions speck = switch (this.breed().speck) {
            case NONE -> null;
            case PORTAL -> ParticleTypes.PORTAL;
            case SAND -> RiftEffects.SAND;
            case DUST -> RiftEffects.DUST;
            case SNOW -> RiftEffects.SNOW;
            case BUBBLE -> RiftEffects.BUBBLE;
            case SOUL -> RiftEffects.SOUL;
            case FRIEND -> RiftEffects.FRIEND;
        };
        boolean bubbles = this.breed().speck == RiftBreed.Speck.BUBBLE;
        if (speck == null || bubbles && this.tickCount % 4 != 0) return;
        for (int i = bubbles ? 1 : 0; i < 2; i++) this.level().addParticle(speck, this.getRandomX(0.5), this.getRandomY() - 0.25, this.getRandomZ(0.5), (this.random.nextDouble() - 0.5) * 2.0, -this.random.nextDouble(), (this.random.nextDouble() - 0.5) * 2.0);
    }

    protected static SoundEvent riftSound(String event) {
        return MysticalCreatures.sound("rift." + event);
    }

    private SoundEvent stareSound() {
        return switch (this.breed().voice) {
            case TALL -> riftSound("tall_stare");
            case DARK_OAK -> riftSound("dark_oak_stare");
            default -> SoundEvents.ENDERMAN_STARE;
        };
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return switch (this.breed().voice) {
            case ENDER -> this.isAngry() ? SoundEvents.ENDERMAN_SCREAM : SoundEvents.ENDERMAN_AMBIENT;
            case CAVE -> riftSound("cave_idle");
            case PLANT -> riftSound("plant_idle");
            case TALL -> riftSound("tall_idle");
            case DARK_OAK -> riftSound("dark_oak_idle");
            case FLOWER -> riftSound("flower_idle");
        };
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return switch (this.breed().voice) {
            case ENDER -> SoundEvents.ENDERMAN_HURT;
            case CAVE -> riftSound("cave_hurt");
            case PLANT -> riftSound("plant_hurt");
            case TALL, DARK_OAK -> riftSound("tall_die");
            case FLOWER -> riftSound("flower_hurt");
        };
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return switch (this.breed().voice) {
            case ENDER -> SoundEvents.ENDERMAN_DEATH;
            case FLOWER -> riftSound("flower_die");
            default -> this.getHurtSound(this.damageSources().generic());
        };
    }

    // ---------------------------------------------------------------- metas

    /** Encarado pela presa, para onde está e a encara de volta. */
    protected static final class Freeze extends Goal {
        private final RiftEnderman mob;
        private @Nullable Player prey;

        Freeze(RiftEnderman mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.JUMP, Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            this.prey = this.mob.getTarget() instanceof Player player ? player : null;
            return this.prey != null && this.prey.distanceToSqr(this.mob) <= this.mob.breed().sight && this.mob.isGlaredBy(this.prey);
        }

        @Override
        public void start() {
            this.mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (this.prey != null) this.mob.getLookControl().setLookAt(this.prey.getX(), this.prey.getEyeY(), this.prey.getZ());
        }
    }

    /** Quem o encara por um instante vira presa: de muito perto ele some; se ela se afasta sem olhar, ele aparece ao lado. */
    protected static final class Glared extends TargetGoal {
        private final RiftEnderman enderman;
        private final TargetingConditions starer, prey = TargetingConditions.forCombat().ignoreLineOfSight();
        private @Nullable Player suspect;
        private int doubt, away;

        Glared(RiftEnderman mob) {
            super(mob, false);
            this.enderman = mob;
            this.starer = TargetingConditions.forCombat().selector((player, level) -> player instanceof Player other && mob.isGlaredBy(other) && !mob.hasIndirectPassenger(other));
        }

        @Override
        public boolean canUse() {
            this.suspect = getServerLevel(this.enderman).getNearestPlayer(this.starer.range(this.getFollowDistance()), this.enderman);
            return this.suspect != null;
        }

        @Override
        public void start() {
            this.doubt = this.adjustedTickDelay(5);
            this.away = 0;
            this.enderman.mark(STARED, true);
        }

        @Override
        public void stop() {
            if (this.suspect == null) super.stop();
            this.suspect = null;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.suspect != null) {
                if (!this.enderman.isGlaredBy(this.suspect)) return false;
                this.enderman.lookAt(this.suspect, 10.0F, 10.0F);
                return true;
            }
            return this.targetMob != null && this.enderman.getTarget() == this.targetMob && this.prey.test(getServerLevel(this.enderman), this.enderman, this.targetMob) && super.canContinueToUse();
        }

        @Override
        public void tick() {
            if (this.suspect != null) {
                if (--this.doubt > 0) return;
                this.targetMob = this.suspect;
                this.suspect = null;
                this.enderman.setTarget(this.targetMob);
                super.start();
                return;
            }
            if (!(this.targetMob instanceof Player player) || this.enderman.isPassenger()) return;
            double far = player.distanceToSqr(this.enderman);
            if (this.enderman.isGlaredBy(player)) {
                if (far < 16.0) this.enderman.blink();
                this.away = 0;
            } else if (far > this.enderman.breed().sight && this.away++ >= this.adjustedTickDelay(30) && this.enderman.blinkTowards(player)) {
                this.away = 0;
            }
        }
    }

    /** De vez em quando larga o bloco por ali. */
    private static final class Drop extends Goal {
        private final RiftEnderman mob;

        Drop(RiftEnderman mob) {
            this.mob = mob;
        }

        @Override
        public boolean canUse() {
            return this.mob.carried() != null && getServerLevel(this.mob).getGameRules().get(GameRules.MOB_GRIEFING) && this.mob.random.nextInt(reducedTickDelay(2000)) == 0;
        }

        @Override
        public void tick() {
            Level level = this.mob.level();
            BlockPos pos = BlockPos.containing(this.mob.getX() - 1.0 + this.mob.random.nextDouble() * 2.0, this.mob.getY() + this.mob.random.nextDouble() * 2.0, this.mob.getZ() - 1.0 + this.mob.random.nextDouble() * 2.0);
            BlockPos below = pos.below();
            BlockState floor = level.getBlockState(below);
            if (this.mob.carried() == null || !level.isEmptyBlock(pos) || floor.is(Blocks.BEDROCK) || !floor.isCollisionShapeFullBlock(level, below)) return;
            BlockState block = Block.updateFromNeighbourShapes(this.mob.carried(), level, pos);
            if (!block.canSurvive(level, pos) || !level.getEntities(this.mob, new AABB(pos)).isEmpty()) return;
            level.setBlockAndUpdate(pos, block);
            level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(this.mob, block));
            this.mob.setCarried(null);
        }
    }

    /** De mãos vazias, pega um bloco à vista. */
    private static final class Take extends Goal {
        private final RiftEnderman mob;

        Take(RiftEnderman mob) {
            this.mob = mob;
        }

        @Override
        public boolean canUse() {
            return this.mob.carried() == null && getServerLevel(this.mob).getGameRules().get(GameRules.MOB_GRIEFING) && this.mob.random.nextInt(reducedTickDelay(20)) == 0;
        }

        @Override
        public void tick() {
            Level level = this.mob.level();
            BlockPos pos = new BlockPos(Mth.floor(this.mob.getX() - 2.0 + this.mob.random.nextDouble() * 4.0), Mth.floor(this.mob.getY() + this.mob.random.nextDouble() * 3.0), Mth.floor(this.mob.getZ() - 2.0 + this.mob.random.nextDouble() * 4.0));
            BlockState block = level.getBlockState(pos);
            if (!block.is(this.mob.spoils())) return;
            Vec3 from = new Vec3(this.mob.getBlockX() + 0.5, pos.getY() + 0.5, this.mob.getBlockZ() + 0.5);
            if (!level.clip(new ClipContext(from, Vec3.atCenterOf(pos), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this.mob)).getBlockPos().equals(pos)) return;
            level.removeBlock(pos, false);
            level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(this.mob, block));
            this.mob.setCarried(block.getBlock().defaultBlockState());
        }
    }
}
