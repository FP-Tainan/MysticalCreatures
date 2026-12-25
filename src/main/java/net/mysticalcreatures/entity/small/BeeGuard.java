package net.mysticalcreatures.entity.small;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.Kind;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/**
 * A abelha guarda da rainha: paira sobre as flores e não liga para ninguém, até alguém bater numa abelha ou derrubar um ninho cheio de
 * mel. A ferroada dela envenena e murcha.
 */
public final class BeeGuard extends SmallCreature {
    private static final int PRICK = 6, REST = 20;
    private int rest;

    public BeeGuard(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    /** Quem quebra um ninho cheio vê a guarda sair dele. */
    static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
            if (world instanceof ServerLevel level && !player.isCreative() && level.getDifficulty() != Difficulty.PEACEFUL) alarm(level, player, pos, state);
        });
    }

    /** Uma ou duas guardas saem deste ninho atrás de quem o quebrou. */
    public static void alarm(ServerLevel level, Player player, BlockPos pos, BlockState state) {
        if (!state.is(Blocks.BEE_NEST) || state.getValue(BeehiveBlock.HONEY_LEVEL) < BeehiveBlock.MAX_HONEY_LEVELS) return;
        for (int i = 1 + level.getRandom().nextInt(2); i > 0; i--) {
            if (!(Kind.byId("bee_guard").type().create(level, EntitySpawnReason.TRIGGERED) instanceof BeeGuard guard)) return;
            guard.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(guard);
            if (huntable(player)) guard.setTarget(player);
        }
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
    }

    @Override
    protected boolean floats() {
        return true;
    }

    @Override
    protected double drag() {
        return 0.85;
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return false;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof BeeGuard || other instanceof Bee || super.considersEntityAsAlly(other);
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        if (this.rest > 0) this.rest--;
        LivingEntity target = this.getTarget();
        if (target != null && (!huntable(target) || this.distanceTo(target) > 32.0F)) this.setTarget(target = null);
        if (target == null && this.tickCount % 20 == 0) this.setTarget(target = this.cause(level));
        if (target == null) {
            this.roam(0.12, 0.08, 12.0F, 1.0, 4.0);
            return;
        }
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        this.glide(target.position().add(0.0, target.getBbHeight() * 0.35, 0.0), 0.34, 0.14, 20.0F);
        if (this.rest > 0 || !this.touches(target, 1.2) || !this.hasLineOfSight(target)) return;
        this.rest = REST;
        this.animate(MowzAnim.BEEGUARD_STING);
    }

    /** Contra quem as abelhas em volta estão zangadas. */
    private @org.jspecify.annotations.Nullable LivingEntity cause(ServerLevel level) {
        for (Bee bee : level.getEntitiesOfClass(Bee.class, this.getBoundingBox().inflate(16.0), Bee::isAngry)) if (huntable(bee.getTarget()) && !this.isAlliedTo(bee.getTarget())) return bee.getTarget();
        return null;
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim != MowzAnim.BEEGUARD_STING || tick != PRICK || target == null || !this.touches(target, 1.6)) return;
        this.playSound(SoundEvents.BEE_STING, 1.0F, 0.8F);
        if (!this.strike(level, target, 1.0F, 0.3F, 0.0F)) return;
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 120), this);
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1), this);
    }

    /** O mel escorre dela. */
    @Override
    protected void tickBody() {
        super.tickBody();
        if (this.level().isClientSide() && this.random.nextInt(12) == 0) this.level().addParticle(ParticleTypes.FALLING_HONEY, this.getRandomX(0.4), this.getY() + 0.5, this.getRandomZ(0.4), 0.0, 0.0, 0.0);
    }

    @Override
    protected String pose() {
        return "fly";
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BEEHIVE_WORK;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BEE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BEE_DEATH;
    }
}
