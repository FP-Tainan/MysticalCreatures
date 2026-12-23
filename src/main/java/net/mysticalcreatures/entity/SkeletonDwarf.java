package net.mysticalcreatures.entity;

import java.util.EnumSet;
import java.util.UUID;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.MysticalCreatures;
import org.jspecify.annotations.Nullable;

/**
 * Os seis anões esqueletos do Dwarfs Tyranny (fatia 14), das vilas abandonadas e dos anões mortos por quem eles odeiam. O
 * aldeão bate, o guarda bate mais, o ferreiro arremessa martelos, o estalajadeiro corre com um barril que explode, o
 * joalheiro só foge, e o rei estoura o chão e, na metade da vida, chama dois guardas e se fortalece. À noite, um rei com
 * quatro guardas ronda o mundo.
 */
public class SkeletonDwarf extends Creature {
    private static final EntityDataAccessor<Integer> FUSE = SynchedEntityData.defineId(SkeletonDwarf.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> EMPOWERED = SynchedEntityData.defineId(SkeletonDwarf.class, EntityDataSerializers.BOOLEAN);
    /** Todos menos o joalheiro: se defendem juntos e o estouro do rei não os fere. */
    public static final TagKey<EntityType<?>> CLAN = TagKey.create(Registries.ENTITY_TYPE, MysticalCreatures.id("skeleton_dwarves"));
    public static final int SPAWN_TICKS = 20, FUSE_TICKS = 30, HAMMER_TICKS = 60;

    /** O rei a quem o guarda serve; o de coroa quebrada tem dono de verdade, o jogador. */
    private @Nullable UUID king;
    private int smashCooldown = 60, special, defendedAt = -1;
    /** O martelo sai no 5º tick do arremesso. */
    private int throwIn;
    private boolean patrol, natural;
    private DwarfPlaces.@Nullable Place workplace;
    private int workplaceIn;

    public SkeletonDwarf(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.navigation.setCanOpenDoors(this.opensDoors());
    }

    /**
     * O rei esqueleto entra na lista de monstros dos biomas onde nascem bruxas (todos da superfície menos os campos de
     * cogumelo e a escuridão profunda), com um quarto do peso delas. Chamado depois de os tipos existirem.
     */
    public static void registerPatrols() {
        BiomeModifications.addSpawn(context -> context.hasTag(net.minecraft.tags.BiomeTags.IS_OVERWORLD) && !context.getBiomeKey().equals(Biomes.MUSHROOM_FIELDS)
                && !context.getBiomeKey().equals(Biomes.DEEP_DARK), MobCategory.MONSTER, Kind.byId("skeleton_dwarf_king").type(), 1, 1, 1);
    }

    /** A ronda só nasce de noite, das 19h às 5h. */
    public static boolean isPatrolTime(Level level) {
        long time = level.getOverworldClockTime() % 24000L;
        return time >= 13000L && time < 23000L;
    }

    public Kind.Dwarf job() {
        return kind().dwarf;
    }

    private boolean opensDoors() {
        return this.job() == Kind.Dwarf.GUARD || this.job() == Kind.Dwarf.BLACKSMITH || this.job() == Kind.Dwarf.INNKEEPER;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FUSE, 0);
        builder.define(EMPOWERED, false);
    }

    /** O pavio do barril, de 0 a 30. */
    public int fuse() {
        return this.entityData.get(FUSE);
    }

    private void setFuse(int fuse) {
        this.entityData.set(FUSE, fuse);
    }

    public boolean isEmpowered() {
        return this.entityData.get(EMPOWERED);
    }

    /** Saindo do chão, no primeiro segundo: parado e sem golpear (mas já apanha). */
    public boolean isRising() {
        return this.tickCount <= SPAWN_TICKS;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isRising();
    }

    // ---------------------------------------------------------------- metas

    @Override
    protected void registerGoals() {
        Kind.Dwarf job = this.job();
        this.goalSelector.addGoal(0, new FloatGoal(this));
        switch (job) {
            case VILLAGER -> {
                this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, false));
                this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0));
            }
            case GUARD -> {
                this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.4, false));
                this.goalSelector.addGoal(2, new FollowMaster(this));
                this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0));
            }
            case BLACKSMITH -> {
                this.goalSelector.addGoal(1, new ThrowHammer(this));
                this.goalSelector.addGoal(2, new DwarfGoals.WorkStroll(this, () -> this.workplace));
            }
            case INNKEEPER -> {
                this.goalSelector.addGoal(1, new BarrelBomb(this));
                this.goalSelector.addGoal(2, new DwarfGoals.WorkStroll(this, () -> this.workplace));
            }
            case JEWELER -> {
                this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 16.0F, 1.5, 1.5) {
                    @Override
                    public void start() {
                        super.start();
                        this.mob.setSprinting(true);
                    }

                    @Override
                    public void stop() {
                        super.stop();
                        this.mob.setSprinting(false);
                    }
                });
                this.goalSelector.addGoal(2, new DwarfGoals.WorkStroll(this, () -> this.workplace));
            }
            default -> {
                this.goalSelector.addGoal(1, new Special(this));
                this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, false));
                this.goalSelector.addGoal(3, new DwarfGoals.WorkStroll(this, () -> this.workplace));
            }
        }
        if (this.opensDoors()) {
            this.goalSelector.addGoal(4, new OpenDoorGoal(this, false));
            this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, LivingEntity.class, 3.0F));
        }
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        if (job == Kind.Dwarf.JEWELER) return;
        this.targetSelector.addGoal(1, new ClanRevenge(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return !SkeletonDwarf.this.isTame() && super.canUse();
            }
        });
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Dwarf.class, true) {
            @Override
            public boolean canUse() {
                return !SkeletonDwarf.this.isTame() && super.canUse();
            }
        });
    }

    /** Revida e chama o clã inteiro por perto; nunca contra um do clã. Os guardas de um jogador só chamam os do mesmo dono. */
    private static final class ClanRevenge extends HurtByTargetGoal {
        private final SkeletonDwarf dwarf;

        ClanRevenge(SkeletonDwarf dwarf) {
            super(dwarf);
            this.dwarf = dwarf;
            this.setAlertOthers();
        }

        @Override
        public boolean canUse() {
            LivingEntity attacker = this.dwarf.getLastHurtByMob();
            return attacker != null && !attacker.is(CLAN) && super.canUse();
        }

        @Override
        protected void alertOther(Mob other, LivingEntity attacker) {
            if (!(other instanceof SkeletonDwarf ally) || !ally.is(CLAN) || !ally.canAttack(attacker)) return;
            if (this.dwarf.isTame() != ally.isTame() || this.dwarf.isTame() && this.dwarf.getOwner() != ally.getOwner()) return;
            super.alertOther(other, attacker);
        }
    }

    /** O ferreiro mantém distância, andando de lado, e arremessa um martelo a cada 3 segundos em quem vê a até 12 blocos. */
    private static final class ThrowHammer extends Goal {
        private static final double RANGE_SQR = 144.0;
        private final SkeletonDwarf dwarf;
        private int cooldown, strafe;
        private boolean clockwise, backwards;

        ThrowHammer(SkeletonDwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return this.dwarf.getTarget() != null && this.dwarf.getTarget().isAlive();
        }

        @Override
        public void tick() {
            LivingEntity target = this.dwarf.getTarget();
            if (target == null) return;
            double distance = this.dwarf.distanceToSqr(target);
            boolean seen = this.dwarf.getSensing().hasLineOfSight(target);
            Vec3 to = target.position().subtract(this.dwarf.position());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            this.dwarf.setYRot(yaw);
            this.dwarf.setYBodyRot(yaw);
            this.dwarf.getLookControl().setLookAt(target, 90.0F, 90.0F);
            if (distance <= RANGE_SQR && seen) {
                this.dwarf.getNavigation().stop();
                if (++this.strafe >= 30) {
                    this.strafe = 0;
                    if (this.dwarf.getRandom().nextFloat() < 0.3F) this.clockwise = !this.clockwise;
                    if (this.dwarf.getRandom().nextFloat() < 0.3F) this.backwards = !this.backwards;
                }
                if (distance > RANGE_SQR * 0.75) this.backwards = false;
                else if (distance < 16.0) this.backwards = true;
                this.dwarf.getMoveControl().strafe(this.backwards ? -0.5F : 0.5F, this.clockwise ? 0.5F : -0.5F);
            } else if (this.dwarf.getNavigation().isDone() || this.dwarf.tickCount % 10 == 0) {
                this.dwarf.getNavigation().moveTo(target, 1.0);
            }
            if (--this.cooldown > 0 || !seen || distance > RANGE_SQR || this.dwarf.throwIn > 0) return;
            this.cooldown = HAMMER_TICKS;
            this.dwarf.throwIn = 5;
            this.dwarf.showAttack();
        }
    }

    /** O estalajadeiro vai para cima do alvo e acende o pavio a 3 blocos; se o alvo passa de 7, o pavio volta. Explode sem quebrar nada fora do mobGriefing. */
    private static final class BarrelBomb extends Goal {
        private final SkeletonDwarf dwarf;

        BarrelBomb(SkeletonDwarf dwarf) {
            this.dwarf = dwarf;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.dwarf.getTarget() != null && this.dwarf.getTarget().isAlive();
        }

        @Override
        public void tick() {
            LivingEntity target = this.dwarf.getTarget();
            if (target == null || !(this.dwarf.level() instanceof ServerLevel level)) return;
            this.dwarf.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.dwarf.getNavigation().moveTo(target, 1.15);
            double distance = this.dwarf.distanceToSqr(target);
            boolean seen = this.dwarf.getSensing().hasLineOfSight(target);
            int fuse = this.dwarf.fuse();
            if (fuse == 0) {
                if (distance > 9.0 || !seen) return;
                this.dwarf.playSound(SoundEvents.CREEPER_PRIMED, 1.0F, 0.5F);
                this.dwarf.setFuse(1);
            } else if (distance <= 49.0 && seen) {
                if (fuse + 1 >= FUSE_TICKS) this.dwarf.explode(level);
                else this.dwarf.setFuse(fuse + 1);
            } else {
                this.dwarf.setFuse(fuse - 1);
            }
        }

        @Override
        public void stop() {
            this.dwarf.getNavigation().stop();
            this.dwarf.setFuse(0);
        }
    }

    /** O guarda atrás do rei ou do jogador da coroa. */
    private static final class FollowMaster extends Goal {
        private final SkeletonDwarf guard;
        private @Nullable LivingEntity master;

        FollowMaster(SkeletonDwarf guard) {
            this.guard = guard;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            this.master = this.guard.master();
            return this.master != null && !this.master.isSpectator() && this.guard.getTarget() == null && this.guard.distanceToSqr(this.master) > 16.0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.master != null && this.master.isAlive() && this.guard.getTarget() == null && this.guard.distanceToSqr(this.master) > 6.25;
        }

        @Override
        public void tick() {
            this.guard.getLookControl().setLookAt(this.master, 30.0F, 30.0F);
            if (this.guard.getNavigation().isDone() || this.guard.tickCount % 10 < 2) this.guard.getNavigation().moveTo(this.master, 1.2);
        }

        @Override
        public void stop() {
            this.guard.getNavigation().stop();
        }
    }

    /** O estouro do rei e o chamado dos guardas: segura os pés dele por um segundo. */
    private static final class Special extends Goal {
        private final SkeletonDwarf king;

        Special(SkeletonDwarf king) {
            this.king = king;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            if (this.king.special > 0) return true;
            LivingEntity target = this.king.getTarget();
            if (!this.king.isEmpowered() && this.king.getHealth() <= this.king.getMaxHealth() * 0.5F) {
                this.king.begin(Action.SUMMON);
                return true;
            }
            if (this.king.smashCooldown > 0 || target == null || !target.isAlive() || this.king.distanceToSqr(target) > DwarfGoals.Smash.REACH_SQR || !this.king.hasLineOfSight(target)) return false;
            this.king.smashCooldown = 100 + this.king.getRandom().nextInt(81);
            this.king.begin(Action.SMASH);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return this.king.special > 0;
        }

        @Override
        public void tick() {
            LivingEntity target = this.king.getTarget();
            if (target != null) this.king.getLookControl().setLookAt(target, 60.0F, 60.0F);
        }
    }

    // ---------------------------------------------------------------- dia a dia

    /** A quem o guarda serve: o jogador da coroa ou o rei. */
    public @Nullable LivingEntity master() {
        if (this.isTame()) return this.getOwner();
        return this.king != null && this.level() instanceof ServerLevel level && level.getEntity(this.king) instanceof LivingEntity entity && entity.isAlive() ? entity : null;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            this.clientEffects();
            return;
        }
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || this.isNoAi()) return;
        if (this.natural) {
            this.natural = false;
            if (!this.gatherPatrol(level)) {
                this.discard();
                return;
            }
        }
        if (this.patrol && !this.hasCustomName() && this.tickCount % 100 == 0 && !level.hasNearbyAlivePlayer(this.getX(), this.getY(), this.getZ(), 128.0)) {
            this.discard();
            return;
        }
        int turn = this.tickCount + this.getId();
        if (turn % 40 == 0 && !this.patrol && !this.isTame()) {
            BlockPos drum = DwarfColony.nearestDrum(level, this.blockPosition());
            if (drum != null && !this.isLeashed()) this.setHomeTo(drum, DwarfColony.RADIUS);
            else this.clearHome();
        }
        if (this.workplaceIn-- <= 0) {
            this.workplaceIn = 200;
            String name = DwarfPlaces.workplace(this.job(), true);
            this.workplace = name == null ? null : DwarfPlaces.nearest(level, this.blockPosition(), name::equals);
        }
        if (this.isRising()) return;
        switch (this.job()) {
            case GUARD -> this.defendMaster();
            case BLACKSMITH -> {
                if (this.throwIn > 0 && --this.throwIn == 0 && this.getTarget() != null && this.getTarget().isAlive()) DwarfHammer.shoot(level, this, this.getTarget());
            }
            case INNKEEPER -> this.fuseEffects(level);
            case KING -> this.tickKing(level);
            default -> { }
        }
    }

    /** Quem feriu o mestre vira alvo do guarda. */
    private void defendMaster() {
        LivingEntity master = this.master();
        if (master == null) return;
        LivingEntity attacker = master.getLastHurtByMob();
        int when = master.getLastHurtByMobTimestamp();
        if (attacker == null || when == this.defendedAt) return;
        this.defendedAt = when;
        if (attacker != this && attacker.isAlive() && !(attacker instanceof SkeletonDwarf other && other.master() == master) && this.canAttack(attacker)) this.setTarget(attacker);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return this.job() != Kind.Dwarf.JEWELER && target != this.master() && super.canAttack(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        // o joalheiro nunca luta
        super.setTarget(this.job() == Kind.Dwarf.JEWELER ? null : target);
    }

    /** O aldeão precisa encostar; o guarda alcança 1,5 bloco e o rei 2, entre os pés. */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        double distance = this.distanceToSqr(target);
        return switch (this.job()) {
            case KING -> distance < 4.0;
            case GUARD -> distance < 2.25;
            default -> distance < this.getBbWidth() * this.getBbWidth() + target.getBbWidth();
        };
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.isRising() || this.special > 0) return false;
        boolean hit = super.doHurtTarget(level, target);
        if (hit && this.isEmpowered()) {
            // o golpe do rei fortalecido risca o ar de almas até a vítima
            Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.65, 0.0), to = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
            line(level, from, to, 9, 3);
        }
        return hit;
    }

    /** Toca a animação de golpe sem golpear (o arremesso). */
    private void showAttack() {
        this.level().broadcastEntityEvent(this, (byte) 4);
    }

    /** Nenhum esqueleto se afoga. */
    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    // ---------------------------------------------------------------- o barril

    private void fuseEffects(ServerLevel level) {
        int fuse = this.fuse();
        if (fuse <= 0) return;
        float progress = fuse / (float) FUSE_TICKS;
        double x = this.getX(), y = this.getY() + 0.82, z = this.getZ();
        if (fuse % 2 == 0) level.sendParticles(ParticleTypes.SMOKE, x, y, z, progress > 0.7F ? 2 : 1, 0.12 + 0.12 * progress, 0.12, 0.12 + 0.12 * progress, 0.01);
        if (progress >= 0.3F && fuse % 3 == 0) level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, progress >= 0.75F ? 2 : 1, 0.16, 0.18, 0.16, 0.015);
        if (progress >= 0.7F && fuse % 2 == 0) level.sendParticles(ParticleTypes.SOUL, x, y, z, 1, 0.12, 0.16, 0.12, 0.02);
        if (fuse % (progress >= 0.75F ? 2 : progress >= 0.4F ? 4 : 7) == 0) this.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.55F, 0.65F + 1.1F * progress);
    }

    private void explode(ServerLevel level) {
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.8, this.getZ(), 24, 0.35, 0.45, 0.35, 0.05);
        level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 0.75, this.getZ(), 14, 0.3, 0.4, 0.3, 0.04);
        level.explode(this, this.getX(), this.getY(), this.getZ(), 3.0F, Level.ExplosionInteraction.MOB);
        this.discard();
    }

    // ---------------------------------------------------------------- o rei

    private void begin(Action action) {
        this.special = DwarfGoals.Smash.TICKS;
        this.navigation.stop();
        this.setAction(action);
        if (action == Action.SUMMON) this.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.2F, 0.75F);
    }

    private void tickKing(ServerLevel level) {
        if (this.smashCooldown > 0) this.smashCooldown--;
        if (this.isEmpowered() && this.getTarget() != null && this.tickCount % 100 == 0) this.playSound(SoundEvents.WARDEN_HEARTBEAT, 0.55F, 0.72F);
        if (this.special <= 0) return;
        this.special--;
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
        if (this.special == DwarfGoals.Smash.TICKS - DwarfGoals.Smash.IMPACT) {
            if (this.action() == Action.SMASH) {
                DwarfGoals.Smash.burst(this, this.isEmpowered());
                if (this.isEmpowered()) level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 0.35, this.getZ(), 28, 0.75, 0.3, 0.75, 0.06);
                DwarfGoals.Smash.strike(this, victim -> !victim.is(CLAN) && !this.isAlliedTo(victim));
            } else {
                this.callGuards(level);
            }
        }
        if (this.special == 0) this.setAction(Action.NONE);
    }

    /** Dois guardas aos lados do rei, com metade da vida; ele se fortalece (só as luzes mudam). */
    private void callGuards(ServerLevel level) {
        for (int side = -1; side <= 1; side += 2) {
            double angle = Math.toRadians(this.getYRot() + 90.0F * side);
            Vec3 pos = this.position().add(Math.cos(angle) * 1.8, 0.0, Math.sin(angle) * 1.8);
            SkeletonDwarf guard = createGuard(level, pos, this.getYRot());
            if (guard == null) continue;
            guard.king = this.getUUID();
            if (this.getTarget() != null) guard.setTarget(this.getTarget());
            line(level, this.position().add(0.0, this.getBbHeight() * 0.7, 0.0), guard.position().add(0.0, 0.7, 0.0), 15, 4);
        }
        this.entityData.set(EMPOWERED, true);
        this.playSound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.5F, 0.65F);
        this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.3F, 0.7F);
        for (int ring = 0; ring < 3; ring++) {
            DwarfGoals.Smash.ring(this, ring == 1 ? ParticleTypes.SCULK_SOUL : ParticleTypes.SOUL_FIRE_FLAME, 28 + 12 * ring, 0.9 + 0.65 * ring, 0.12 + 0.08 * ring);
        }
        for (int i = 0; i < 72; i++) {
            double p = i / 71.0, angle = p * Math.PI * 8.0, radius = 0.75 - 0.45 * p;
            level.sendParticles(i % 5 == 0 ? ParticleTypes.SCULK_SOUL : ParticleTypes.SOUL_FIRE_FLAME, this.getX() + Math.cos(angle) * radius, this.getY() + 0.15 + p * this.getBbHeight() * 1.25,
                    this.getZ() + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0);
        }
        level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + this.getBbHeight() * 0.65, this.getZ(), 36, 0.6, 0.75, 0.6, 0.055);
    }

    private static void line(ServerLevel level, Vec3 from, Vec3 to, int points, int soulEvery) {
        for (int i = 0; i < points; i++) {
            Vec3 at = from.lerp(to, i / (points - 1.0));
            SimpleParticleType particle = i % soulEvery == 0 ? ParticleTypes.SCULK_SOUL : ParticleTypes.SOUL_FIRE_FLAME;
            level.sendParticles(particle, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    /** Um guarda invocado: espada na mão, metade da vida e um redemoinho de almas. */
    private static @Nullable SkeletonDwarf createGuard(ServerLevel level, Vec3 pos, float yaw) {
        if (!(Kind.byId("skeleton_dwarf_guard").type().create(level, EntitySpawnReason.MOB_SUMMONED) instanceof SkeletonDwarf guard)) return null;
        guard.snapTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        guard.armGuard();
        guard.setHealth(guard.getMaxHealth() * 0.5F);
        level.addFreshEntity(guard);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.x, pos.y + 0.7, pos.z, 25, 0.35, 0.6, 0.35, 0.03);
        level.sendParticles(ParticleTypes.SOUL, pos.x, pos.y + 0.6, pos.z, 15, 0.35, 0.5, 0.35, 0.04);
        return guard;
    }

    /** A coroa quebrada: dois guardas do jogador, um de cada lado, no primeiro espaço livre. */
    public static java.util.List<SkeletonDwarf> summonGuards(ServerLevel level, Player player) {
        java.util.List<SkeletonDwarf> guards = new java.util.ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            double angle = Math.toRadians(player.getYRot() + 90.0F * side);
            Vec3 pos = null;
            for (double radius : new double[] {1.8, 2.5, 3.2}) {
                Vec3 at = player.position().add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
                if (pos == null) pos = at;
                if (!level.noCollision(new AABB(at.x - 0.27, at.y + 0.01, at.z - 0.27, at.x + 0.27, at.y + 1.53, at.z + 0.27))) continue;
                pos = at;
                break;
            }
            SkeletonDwarf guard = createGuard(level, pos, player.getYRot());
            if (guard == null) continue;
            guard.setOwner(player);
            guards.add(guard);
        }
        return guards;
    }

    // ---------------------------------------------------------------- a ronda da noite

    /** O rei que nasceu sozinho traz quatro guardas; sem lugar para eles, ou com outro rei a 128 blocos, some. */
    private boolean gatherPatrol(ServerLevel level) {
        if (!isPatrolTime(level) || !level.getEntitiesOfClass(SkeletonDwarf.class, this.getBoundingBox().inflate(128.0),
                other -> other != this && other.isAlive() && other.job() == Kind.Dwarf.KING).isEmpty()) return false;
        BlockPos[] posts = new BlockPos[4];
        for (int i = 0; i < 4; i++) {
            BlockPos corner = this.blockPosition().offset(i % 2 == 0 ? 2 : -2, 0, i < 2 ? 2 : -2);
            for (int dy : new int[] {0, -1, 1, -2, 2}) {
                BlockPos at = corner.above(dy);
                if (!DwarfPlaces.isFree(level, at) || level.getBrightness(LightLayer.BLOCK, at) > 0 || level.hasNearbyAlivePlayer(at.getX(), at.getY(), at.getZ(), 24.0)) continue;
                posts[i] = at;
                break;
            }
            if (posts[i] == null) return false;
        }
        for (BlockPos post : posts) {
            if (!(Kind.byId("skeleton_dwarf_guard").type().spawn(level, post, EntitySpawnReason.EVENT) instanceof SkeletonDwarf guard)) continue;
            guard.king = this.getUUID();
            guard.patrol = true;
        }
        this.patrol = true;
        return true;
    }

    public boolean isPatrol() {
        return this.patrol;
    }

    // ---------------------------------------------------------------- nascimento, gravação e efeitos

    private void armGuard() {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData spawnData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, spawnData);
        this.setLeftHanded(false);
        if (this.job() == Kind.Dwarf.GUARD) this.armGuard();
        this.natural = reason == EntitySpawnReason.NATURAL && this.job() == Kind.Dwarf.KING;
        return data;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.king != null) output.store("King", UUIDUtil.CODEC, this.king);
        if (this.patrol) output.putBoolean("Patrol", true);
        if (this.natural) output.putBoolean("Natural", true);
        if (this.job() != Kind.Dwarf.KING) return;
        output.putInt("SmashCooldown", this.smashCooldown);
        output.putBoolean("Empowered", this.isEmpowered());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.king = input.read("King", UUIDUtil.CODEC).orElse(null);
        this.patrol = input.getBooleanOr("Patrol", false);
        this.natural = input.getBooleanOr("Natural", false);
        this.smashCooldown = input.getIntOr("SmashCooldown", 60);
        this.entityData.set(EMPOWERED, input.getBooleanOr("Empowered", false));
    }

    /** A terra que voa de quem sai do chão, a tremida do barril e as almas em volta do rei fortalecido. */
    private void clientEffects() {
        if (this.isRising() && this.is(CLAN) && this.onGround()) {
            net.minecraft.world.level.block.state.BlockState ground = this.level().getBlockState(BlockPos.containing(this.getX(), this.getY() - 0.01, this.getZ()));
            if (!ground.isAir() && ground.getFluidState().isEmpty()) {
                for (int i = 0; i < (this.tickCount <= 4 ? 6 : 2); i++) {
                    double angle = this.random.nextDouble() * Math.PI * 2.0, spread = this.getBbWidth() * 0.65 * (0.4 + this.random.nextDouble() * 0.6);
                    this.level().addParticle(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX() + Math.cos(angle) * spread, this.getY() + 0.05,
                            this.getZ() + Math.sin(angle) * spread, Math.cos(angle) * 0.08, 0.08 + this.random.nextDouble() * 0.12, Math.sin(angle) * 0.08);
                }
            }
        }
        if (this.fuse() > 0) {
            float progress = this.fuse() / (float) FUSE_TICKS;
            this.yBodyRot = this.getYRot() + (float) Math.sin(this.tickCount * (0.8F + 2.4F * progress)) * progress * progress * 3.0F;
        }
        if (!this.isEmpowered()) return;
        Vec3 motion = this.getDeltaMovement();
        if (motion.horizontalDistanceSqr() > 0.0025 && this.tickCount % 3 == 0) {
            this.level().addParticle(ParticleTypes.SOUL, this.getX() - motion.x * 1.8, this.getY() + 0.12, this.getZ() - motion.z * 1.8, 0.0, 0.025, 0.0);
        }
        if (this.tickCount % 40 != 0) return;
        for (int i = 0; i < 18; i++) {
            double angle = Math.PI * 2.0 * i / 18.0;
            this.level().addParticle(i % 3 == 0 ? ParticleTypes.SCULK_SOUL : ParticleTypes.SOUL, this.getX() + Math.cos(angle) * 0.9, this.getY() + 0.08, this.getZ() + Math.sin(angle) * 0.9,
                    Math.cos(angle) * 0.015, 0.015, Math.sin(angle) * 0.015);
        }
    }
}
