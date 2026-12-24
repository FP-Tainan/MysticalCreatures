package net.mysticalcreatures.entity.mowz;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.item.TribeItems;
import org.jspecify.annotations.Nullable;

/**
 * Umvuthi, o Pássaro do Sol: sentado no trono dele, não sai do lugar. Chama raios do céu, solta um raio pelas mãos, empurra quem chega perto,
 * explode numa supernova e cospe a tribo pela barriga. Quem chega de máscara e lhe dá ouro sai com o poder do sol.
 */
public class Umvuthi extends MowzieCreature {
    private static final int BEAM_WAIT = 230, NOVA_WAIT = 230, TRIBE_WAIT = 200, ROAR_WAIT = 300, HEAL_WAIT = 75;
    private static final float LOST_PER_HEALERS = 45.0F;
    /** O preço da bênção; pago uma vez, as próximas são de graça. */
    public static final int PRICE = 7;
    /** Para que lado ele se senta: 1 a 4, um quarto de volta cada. */
    private int direction;
    private int strikeWait, beamWait, novaWait, tribeWait, roarWait, healWait, throwsLeft, sinceHurt, calm;
    private boolean healers;
    private float lost;
    private @Nullable UUID misbehaved;
    private @Nullable Player blessed;
    private final Set<UUID> paid = new HashSet<>();
    private Vec3 aimFrom = Vec3.ZERO;
    private @Nullable BlockPos aim;
    private int legs = 15, legsO = 15;
    private boolean blocked = true;

    public Umvuthi(EntityType<? extends Creature> type, Level level) {
        super(type, level);
        this.setDirection(this.random.nextInt(4) + 1);
        this.mark(ACTIVE, true);
    }

    public void setDirection(int direction) {
        this.direction = Math.floorMod(direction - 1, 4) + 1;
        this.setYRot((this.direction - 1) * 90.0F);
        this.yBodyRot = this.yBodyRotO = this.yHeadRot = this.yHeadRotO = this.yRotO = this.getYRot();
    }

    public int direction() {
        return this.direction;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new HoldStill(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Umvuthana.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(3, new Umvuthana.Avenge(this));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 0, false, false, (other, level) -> other instanceof Player player && this.angryAt(player)));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Creature.class, 0, false, false, (other, level) -> Umvuthana.elokosa(other)));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, IronGolem.class, 0, false, false, null));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Zombie.class, 0, false, false, (other, level) -> !(other instanceof ZombifiedPiglin)));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, AbstractSkeleton.class, 0, false, false, null));
    }

    private boolean angryAt(Player player) {
        return this.level().getDifficulty() != Difficulty.PEACEFUL && (!TribeItems.isMask(player.getItemBySlot(EquipmentSlot.HEAD)) || player.getUUID().equals(this.misbehaved));
    }

    void blame(@Nullable UUID player) {
        this.misbehaved = player;
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim != MowzAnim.NONE && anim != MowzAnim.CHIEF_HURT && anim != MowzAnim.CHIEF_TALK;
    }

    @Override
    protected MowzAnim deathAnim() {
        return MowzAnim.CHIEF_DIE;
    }

    @Override
    protected @Nullable MowzAnim hurtAnim() {
        if (this.tickCount - this.sinceHurt < 10) return null;
        this.sinceHurt = this.tickCount;
        return MowzAnim.CHIEF_HURT;
    }

    @Override
    protected BossEvent.@Nullable BossBarColor barColor() {
        return BossEvent.BossBarColor.YELLOW;
    }

    @Override
    public String music() {
        return "umvuthi_theme";
    }

    // ---------------------------------------------------------------- parado no trono

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        Player near = reason == EntitySpawnReason.SPAWN_ITEM_USE ? level.getNearestPlayer(this, 6.0) : null;
        if (near != null) this.setDirection(Math.round((float) Math.toDegrees(Mth.atan2(near.getZ() - this.getZ(), near.getX() - this.getX())) / 90.0F) + 4);
        this.setHomeTo(this.blockPosition(), -1);
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    @Override
    public void tick() {
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        super.tick();
        if (this.level().isClientSide()) {
            this.legsO = this.legs;
            if (this.tickCount % 20 == 1) this.blocked = this.blockAhead();
            this.legs = Math.clamp(this.legs + (this.blocked ? 1 : -1), 0, 15);
        } else {
            this.setYRot((this.direction - 1) * 90.0F);
            if (this.anim() != MowzAnim.CHIEF_FLARE || this.animTick() < 12 || this.animTick() > 14) this.repel();
        }
        this.yBodyRot = this.getYRot();
    }

    /** Ninguém fica encostado nele. */
    private void repel() {
        for (LivingEntity other : this.around(1.2, 1.2)) {
            if (other.noPhysics || other instanceof Player player && player.getAbilities().flying) continue;
            double angle = Mth.atan2(other.getZ() - this.getZ(), other.getX() - this.getX());
            other.setDeltaMovement(-0.1 * Math.cos(angle + Math.PI), other.getDeltaMovement().y, -0.1 * Math.sin(angle + Math.PI));
            other.needsSync = true;
        }
    }

    /** Com um bloco na frente dos pés ele cruza as pernas em cima do trono; sem, deixa os pés pendurados. */
    private boolean blockAhead() {
        for (int side = -1; side <= 1; side += 2) {
            Vec3 at = this.ahead(1.4, side, -0.5);
            BlockPos block = BlockPos.containing(at);
            if (!this.level().getBlockState(block).getCollisionShape(this.level(), block).isEmpty()) return true;
        }
        return false;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target != null && !huntable(target)) this.setTarget(target = null);
        this.mark(MUSIC, target instanceof Player);
        this.setAggressive(target != null);
        if (this.lost >= LOST_PER_HEALERS && this.idle() && this.tribe(level, Umvuthana.Role.CRANE, 40.0) < 3) {
            this.lost = 0.0F;
            this.spit(true);
        }
        if (target != null) {
            this.calm = 0;
            this.fight(level, target);
        } else {
            if (this.misbehaved != null && ++this.calm > 100) this.misbehaved = null;
            if (this.idle() && this.random.nextInt(200) == 0) this.animate(MowzAnim.CHIEF_BELLY_DRUM);
            else if (this.idle() && this.roarWait <= 0 && this.random.nextInt(300) == 0) {
                this.animate(MowzAnim.CHIEF_ROAR);
                this.roarWait = ROAR_WAIT;
            }
        }
        if (target == null && this.anim() != MowzAnim.CHIEF_SOLAR_BEAM && this.anim() != MowzAnim.CHIEF_SUPERNOVA) {
            if (--this.healWait <= 0) this.heal(0.3F);
            if (this.getHealth() >= this.getMaxHealth()) this.lost = 0.0F;
        } else this.healWait = HEAL_WAIT;
        if (this.strikeWait > 0) this.strikeWait--;
        if (this.beamWait > 0 && this.anim() != MowzAnim.CHIEF_SUPERNOVA) this.beamWait--;
        if (this.novaWait > 0 && this.anim() != MowzAnim.CHIEF_SOLAR_BEAM) this.novaWait--;
        if (this.tribeWait > 0) this.tribeWait--;
        if (this.roarWait > 0) this.roarWait--;
    }

    private int tribe(ServerLevel level, Umvuthana.@Nullable Role role, double range) {
        return level.getEntitiesOfClass(Umvuthana.class, this.getBoundingBox().inflate(range), one -> one.isAlive() && (role == null || one.role() == role)).size();
    }

    private void fight(ServerLevel level, LivingEntity target) {
        if (!this.holds(this.anim())) this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (!this.idle()) return;
        float far = this.reach();
        boolean hurt = this.getHealth() <= this.getMaxHealth() * 0.6F, shielded = this.hasEffect(MowzEffects.SUNBLOCK);
        Vec3 way = target.getDeltaMovement();
        boolean coming = way.dot(this.position().subtract(target.position())) > 0.0 && way.lengthSqr() > 0.015;
        if (this.random.nextInt(80) == 0 && (far > 5.5F || shielded) && this.tribeWait <= 0 && this.tribe(level, null, 50.0) < 4) {
            this.tribeWait = TRIBE_WAIT;
            this.spit(false);
        } else if (hurt && this.beamWait <= 0 && Math.abs(this.angleTo(target)) < 60.0F && far < 30.0F && this.getSensing().hasLineOfSight(target)) {
            this.beamWait = BEAM_WAIT;
            this.animate(MowzAnim.CHIEF_SOLAR_BEAM);
        } else if (hurt && !shielded && this.novaWait <= 0 && far <= 10.5F) {
            this.novaWait = NOVA_WAIT;
            this.animate(MowzAnim.CHIEF_SUPERNOVA);
        } else if (far <= 6.0F && coming || far < 4.0F) {
            this.animate(MowzAnim.CHIEF_FLARE);
        } else if (this.strikeWait <= 0) {
            this.strikeWait = (int) (50.0F - Math.min(1.0F - this.getHealth() / this.getMaxHealth(), 0.6F) / 0.6F * 20.0F);
            this.aimFrom = target.position();
            this.aim = null;
            this.animate(MowzAnim.CHIEF_SUN_STRIKE);
        }
    }

    /** Três deles saem da barriga, um de cada vez. */
    private void spit(boolean healers) {
        this.healers = healers;
        this.throwsLeft = 3;
        this.animate(MowzAnim.CHIEF_SPAWN_STRIX);
    }

    // ---------------------------------------------------------------- os golpes

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        switch (anim) {
            case CHIEF_DIE -> {
                if (tick == 1) this.sound("umvuthi.hurt", this.getSoundVolume(), this.getVoicePitch());
                if (tick == 14) this.sound("umvuthi.die", this.getSoundVolume(), 1.0F);
                if (tick == 80) this.sound("misc.metal_impact", this.getSoundVolume(), 1.0F);
            }
            case CHIEF_BELLY_DRUM -> {
                if (tick == 9 || tick == 29) this.sound("umvuthi.belly", 3.0F, 1.0F);
            }
            case CHIEF_ROAR -> {
                if (tick == 2) this.sound("umvuthi.roar", 3.0F, 1.0F);
            }
            case CHIEF_SUN_STRIKE -> this.strikeSun(level, target, tick);
            case CHIEF_FLARE -> this.flare(level, tick);
            case CHIEF_SPAWN_STRIX -> {
                if (tick == 1) this.sound("umvuthana.inhale", 1.2F, 0.5F);
                if (tick == 6) this.throwOne(level);
                if (tick == anim.ticks && --this.throwsLeft > 0 && (this.healers || target == null || this.reach() > 6.0F)) this.animate(anim);
            }
            case CHIEF_SOLAR_BEAM -> {
                if (tick == 4) SolarBeam.shoot(level, this);
                if (tick >= 22 && target != null) this.getLookControl().setLookAt(target.getX(), target.getY(0.5), target.getZ(), 2.0F, 90.0F);
            }
            case CHIEF_BLESS -> this.bless(level, tick);
            case CHIEF_SUPERNOVA -> {
                if (tick <= SuperNova.STARTUP) this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 2, 1, false, false));
                if (tick == 40) this.sound("umvuthi.roar", 3.0F, 1.0F);
                SuperNova.charge(level, this, this.ahead(1.1, 0.0, 1.6), this.ahead(1.1, 0.0, 0.05), tick);
            }
            default -> { }
        }
    }

    /** Mira onde o alvo vai estar quando o raio cair. */
    private void strikeSun(ServerLevel level, @Nullable LivingEntity target, int tick) {
        if (target == null) return;
        if (tick < 7) this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (tick == 7) {
            Vec3 now = target.position(), step = now.subtract(this.aimFrom).scale(1.0 / 9.0);
            BlockPos at = BlockPos.containing(now.x + step.x * 38.0, target.getY() - 1.0, now.z + step.z * 38.0);
            double dx = at.getX() - this.getX(), dz = at.getZ() - this.getZ();
            if (dx * dx + dz * dz < 3.0) at = BlockPos.containing(now.x, target.getY() - 1.0, now.z);
            for (int i = 0; i < 5 && !level.canSeeSkyFromBelowWater(at); i++) at = at.above();
            this.aim = at;
        }
        if (tick >= 7 && this.aim != null) this.getLookControl().setLookAt(this.aim.getX(), this.aim.getY() + target.getEyeHeight(), this.aim.getZ(), 50.0F, 50.0F);
        if (tick == 9 && this.aim != null) {
            this.sound("umvuthi.attack", 1.4F, 1.0F);
            Sunstrike.call(level, this, this.aim);
        }
    }

    private void flare(ServerLevel level, int tick) {
        this.yHeadRot = this.getYRot();
        if (tick == 1) this.sound("umvuthi.burst", 1.7F, 1.5F);
        if (tick == 10) {
            this.sound("umvuthi.attack", 1.7F, 0.9F);
            flames(level, this.position().add(0.0, 1.0, 0.0));
        }
        if (tick <= 6) gather(level, this.ahead(0.3, 0.0, 1.0));
        if (tick != 12) return;
        for (LivingEntity other : this.around(4.0, 8.0)) {
            if (MagicEffect.tribe(other) || other instanceof Player player && player.getAbilities().invulnerable) continue;
            this.strike(level, other, 1.0F, 3.0F, 0.0F);
            Vec3 way = other.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize().scale(3.0);
            other.setDeltaMovement(way.x, 0.3, way.z);
            other.syncVelocity = true;
        }
    }

    /** A roda de labaredas do clarão. */
    static void flames(ServerLevel level, Vec3 at) {
        for (int i = 0; i < 30; i++) {
            double angle = i * Mth.TWO_PI / 30.0;
            puff(level, ParticleTypes.FLAME, at, new Vec3(0.25 * Math.cos(angle), level.getRandom().nextFloat() * 0.1 - 0.05, 0.25 * Math.sin(angle)));
        }
    }

    /** A luz que se junta no peito antes do clarão. */
    static void gather(ServerLevel level, Vec3 at) {
        for (int i = 0; i < 7; i++) {
            Vec3 out = new Vec3(level.getRandom().nextGaussian(), level.getRandom().nextGaussian(), level.getRandom().nextGaussian()).normalize().scale(2.0);
            puff(level, Puff.orb(0xFFF08C, 0.9, 6).moving(1.0, 0.0, 0.0), at.add(out), out.scale(-1.0 / 6.0));
        }
    }

    private void throwOne(ServerLevel level) {
        this.sound("umvuthi.belly", 1.5F, 1.0F);
        this.sound("umvuthana.blowdart", 1.5F, 0.5F);
        Umvuthana one = Umvuthana.create(level, this.healers ? Umvuthana.Role.CRANE : Umvuthana.Role.NATIVE);
        if (one == null) return;
        float yaw = this.getYRot() + Math.clamp(Mth.wrapDegrees(this.yHeadRot - this.getYRot()), -70.0F, 70.0F);
        Vec3 way = Vec3.directionFromRotation(0.0F, yaw);
        one.snapTo(this.getX() + 2.0 * way.x, this.getY() + 2.5, this.getZ() + 2.0 * way.z, this.yHeadRot, 0.0F);
        one.finalizeSpawn(level, level.getCurrentDifficultyAt(one.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        one.setHomeTo(this.hasHome() || !this.getHomePosition().equals(BlockPos.ZERO) ? this.getHomePosition() : this.blockPosition(), 25);
        one.thrown();
        one.setDeltaMovement(0.7 * way.x, 0.5, 0.7 * way.z);
        level.addFreshEntity(one);
        if (this.healers) return;
        one.setTarget(this.getTarget());
        if (this.getTarget() instanceof Player player) one.blame(player.getUUID());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypes.HOT_FLOOR)) return false;
        if (this.hasEffect(MowzEffects.SUNBLOCK) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (source.getDirectEntity() != null) this.sound("wroughtnaut.undamaged", 0.4F, 2.0F);
            return false;
        }
        this.healWait = HEAL_WAIT;
        float before = this.getHealth();
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) this.lost += before - this.getHealth();
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        for (Umvuthana one : this.level().getEntitiesOfClass(Umvuthana.class, this.getBoundingBox().inflate(30.0, 20.0, 30.0))) one.mourn();
    }

    // ---------------------------------------------------------------- a bênção

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive() || this.getTarget() != null || !TribeItems.isMask(player.getItemBySlot(EquipmentSlot.HEAD))) return super.mobInteract(player, hand);
        if (!(this.level() instanceof ServerLevel)) return InteractionResult.SUCCESS;
        if (this.holds(this.anim()) && this.anim() != MowzAnim.CHIEF_BELLY_DRUM && this.anim() != MowzAnim.CHIEF_ROAR) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (!this.paid.contains(player.getUUID())) {
            if (!held.is(Items.GOLD_BLOCK) || held.getCount() < PRICE) {
                player.sendOverlayMessage(Component.translatable("message.mysticalcreatures.umvuthi_price", PRICE, Items.GOLD_BLOCK.getName(new ItemStack(Items.GOLD_BLOCK))));
                return InteractionResult.SUCCESS;
            }
            held.consume(PRICE, player);
            this.paid.add(player.getUUID());
        }
        this.blessed = player;
        this.animate(MowzAnim.CHIEF_BLESS);
        SunPower.bless(player, SunPower.HOUR);
        return InteractionResult.SUCCESS;
    }

    private void bless(ServerLevel level, int tick) {
        this.yHeadRot = this.getYRot();
        if (tick == 1) this.sound("umvuthi.bless", 2.0F, 1.0F);
        Vec3 at = this.position().add(0.0, 0.8, 0.0);
        if (tick % 15 == 0) level.sendParticles(Puff.of(Puff.Sprite.RING, 0xFFDF42, 0.5, 3.5, 15), at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        if (this.blessed == null || tick <= 5 || tick >= 40) return;
        Vec3 out = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize().scale(0.7), from = at.add(out);
        puff(level, Puff.orb(0xFFFFFF, 1.2, 20).moving(1.0, 0.0, 0.0), from, this.blessed.getBoundingBox().getCenter().subtract(from).scale(1.0 / 20.0));
    }

    // ---------------------------------------------------------------- o resto

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (!this.idle()) return null;
        if (!this.level().isClientSide()) this.animate(MowzAnim.CHIEF_TALK);
        return mowzSound("umvuthi.idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return mowzSound("umvuthi.hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    public void push(double x, double y, double z) {
        super.push(0.0, y, 0.0);
    }

    @Override
    public boolean causeFallDamage(double distance, float damage, DamageSource source) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Direction", this.direction);
        output.putFloat("HealthLost", this.lost);
        output.storeNullable("Misbehaved", UUIDUtil.CODEC, this.misbehaved);
        output.store("Paid", UUIDUtil.CODEC.listOf(), List.copyOf(this.paid));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setDirection(input.getIntOr("Direction", this.direction));
        this.lost = input.getFloatOr("HealthLost", 0.0F);
        this.misbehaved = input.read("Misbehaved", UUIDUtil.CODEC).orElse(null);
        this.paid.clear();
        this.paid.addAll(input.read("Paid", UUIDUtil.CODEC.listOf()).orElse(List.of()));
    }

    private boolean sunShows() {
        return this.deathTime < 85 && (this.anim() != MowzAnim.CHIEF_SUPERNOVA || this.animTick() <= 5 || this.animTick() > 90);
    }

    @Override
    protected void tickShow() {
        if (!this.sunShows() || this.random.nextFloat() >= 0.3F) return;
        double angle = this.random.nextFloat() * Mth.TWO_PI, far = this.random.nextFloat() * 0.4;
        this.level().addParticle(ParticleTypes.SMOKE, this.getX() + far * Math.cos(angle), this.getY() + 2.9, this.getZ() + far * Math.sin(angle), 0.0, 0.0, 0.0);
    }

    @Override
    public void look(MowzLook look, float partialTick) {
        super.look(look, partialTick);
        MowzAnim anim = this.anim();
        look.pose = "idle";
        look.headLook = this.isAlive();
        if (this.isAlive() && anim != MowzAnim.CHIEF_SOLAR_BEAM) {
            look.loops.add("blink");
            if (anim != MowzAnim.CHIEF_SUPERNOVA && anim != MowzAnim.CHIEF_SPAWN_STRIX) look.loops.add("mask_twitch");
        }
        look.sun = this.sunShows();
        float legs = Mth.lerp(partialTick, this.legsO, this.legs) / 15.0F;
        look.values[0] = Mth.sqrt(Mth.sin(legs * Mth.HALF_PI));
        look.values[1] = anim == MowzAnim.CHIEF_SUPERNOVA && this.animTick() > 90 ? Math.clamp((this.animTick() + partialTick - 90.0F) / 10.0F, 0.0F, 1.0F) : 1.0F;
    }
}
