package net.mysticalcreatures.entity.rift;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.mysticalcreatures.MysticalCreatures;
import net.mysticalcreatures.item.RiftItems;
import net.mysticalcreatures.item.RiftItems.Pearl;

/** Qualquer uma das oito pérolas no ar; o item que ela leva diz o que acontece quando ela cai. */
public final class RiftPearl extends ThrowableItemProjectile {
    /** Até quando a de bolha voa. */
    private static final int DRIFT = 420;

    public RiftPearl(EntityType<? extends RiftPearl> type, Level level) {
        super(type, level);
    }

    public RiftPearl(Level level, LivingEntity owner, ItemStack stack) {
        super(RiftEntities.RIFT_PEARL, owner, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return RiftItems.CORRUPTED_PEARL;
    }

    public Pearl pearl() {
        return this.getItem().getItem() instanceof RiftItems.PearlItem item ? item.pearl : Pearl.CORRUPTED;
    }

    @Override
    protected double getDefaultGravity() {
        return this.pearl() == Pearl.BUBBLE ? 0.0 : super.getDefaultGravity();
    }

    /** A de bolha pega velocidade aos poucos, e a água não a segura. */
    @Override
    public void tick() {
        Vec3 before = this.getDeltaMovement();
        super.tick();
        if (this.pearl() != Pearl.BUBBLE || this.isRemoved()) return;
        this.setDeltaMovement((this.isInWater() ? before : this.getDeltaMovement()).scale(1.01));
        if (this.tickCount < DRIFT || !(this.level() instanceof ServerLevel level)) return;
        Rifts.burst(level, RiftEffects.BUBBLE, this.position());
        this.sound(Pearl.BUBBLE);
        this.discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (this.level() instanceof ServerLevel level) hit.getEntity().hurtServer(level, this.damageSources().thrown(this, this.getOwner()), this.pearl() == Pearl.ICY ? 4.0F : 0.0F);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        Pearl pearl = this.pearl();
        // de volta um passo, para ninguém aparecer dentro da parede
        Vec3 at = this.oldPosition();
        Entity thrower = this.getOwner();
        Entity struck = hit instanceof EntityHitResult body ? body.getEntity() : null;
        Rifts.burst(level, switch (pearl) {
            case BUBBLE -> RiftEffects.BUBBLE;
            case SOUL -> RiftEffects.SOUL;
            default -> ParticleTypes.PORTAL;
        }, at);
        boolean worked = switch (pearl) {
            case CORRUPTED -> struck instanceof LivingEntity victim && this.corrupt(level, victim);
            case SOUL -> this.pull(level, at);
            case ANCIENT -> this.release(level, at, struck);
            case BUBBLE -> this.surface(level, thrower, at);
            case SUMMONER -> this.gather(level, thrower, at);
            case ICY -> this.freeze(level, thrower, at);
            case CRIMSON -> this.arrive(level, thrower, at, new MobEffectInstance(MobEffects.STRENGTH, 300, 1));
            case WARPED -> this.arrive(level, thrower, at, new MobEffectInstance(MobEffects.RESISTANCE, 300, 1));
        };
        if (worked) this.sound(pearl);
        this.discard();
    }

    private void sound(Pearl pearl) {
        SoundEvent sound = pearl == Pearl.CRIMSON || pearl == Pearl.WARPED ? SoundEvents.PLAYER_TELEPORT : MysticalCreatures.sound("rift." + pearl.name().toLowerCase(java.util.Locale.ROOT) + "_pearl_hit");
        if (sound != null) this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, this.getSoundSource(), 1.0F, pearl == Pearl.ICY ? 1.0F : this.random.nextFloat() * 0.4F + 0.8F);
    }

    // ---------------------------------------------------------------- uma por uma

    /** Atira longe quem ela acertou. */
    private boolean corrupt(ServerLevel level, LivingEntity victim) {
        Rifts.mite(level, victim);
        Rifts.hurl(level, victim, 80);
        victim.resetFallDistance();
        victim.hurtServer(level, this.damageSources().enderPearl(), 5.0F);
        return true;
    }

    /** Traz a criatura ligada a ela. */
    private boolean pull(ServerLevel level, Vec3 at) {
        Entity bound = RiftItems.bound(level, this.getItem());
        if (bound == null || Rifts.isAnchored(bound)) return false;
        Rifts.mite(level, bound);
        bound.stopRiding();
        if (!Rifts.carry(level, bound, at)) return false;
        bound.playSound(SoundEvents.CHORUS_FRUIT_TELEPORT, 1.0F, 1.0F);
        bound.hurtServer(level, this.damageSources().enderPearl(), 5.0F);
        return true;
    }

    /** O mascote sai, e já ataca quem a pérola acertou. */
    private boolean release(ServerLevel level, Vec3 at, Entity struck) {
        PetEnderman pet = PetEnderman.release(level, this.getItem(), this.getOwner() instanceof Player player ? player : null);
        if (pet == null) return false;
        pet.snapTo(at.x, at.y, at.z, this.getYRot(), 0.0F);
        level.addFreshEntity(pet);
        LivingEntity owner = pet.getOwner();
        if (owner != null && struck instanceof Mob victim && victim.isAlive() && pet.wantsToAttack(victim, owner)) pet.setTarget(victim);
        return true;
    }

    /** Leva quem a lançou e lhe devolve o fôlego. */
    private boolean surface(ServerLevel level, Entity thrower, Vec3 at) {
        if (thrower == null || !Rifts.carry(level, thrower, at)) return false;
        thrower.setAirSupply(thrower.getMaxAirSupply());
        return true;
    }

    /** Junta ali todo mundo que está por perto, menos quem a lançou. */
    private boolean gather(ServerLevel level, Entity thrower, Vec3 at) {
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(12.0), other -> other != thrower && other.isAlive() && !other.isSpectator() && !Rifts.isAnchored(other));
        int most = level.getGameRules().get(GameRules.MAX_ENTITY_CRAMMING);
        near.stream().limit(most <= 0 ? near.size() : most).forEach(other -> {
            other.stopRiding();
            Rifts.carry(level, other, at);
        });
        return true;
    }

    /** Congela quem está em volta e a água dali, e só depois leva quem a lançou. */
    private boolean freeze(ServerLevel level, Entity thrower, Vec3 at) {
        level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 1.0, at.z, 32, 0.8, 0.8, 0.8, 0.05);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(4.0), other -> other != thrower && other.isAlive() && !other.isSpectator())) {
            if (other.canFreeze()) other.setTicksFrozen(other.getTicksRequiredToFreeze() * 5);
            other.hurtServer(level, this.damageSources().freeze(), 8.0F);
            other.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 400, 2), thrower);
            other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400, 1), thrower);
        }
        BlockPos center = this.blockPosition();
        double top = at.y;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (!level.getBlockState(pos).is(Blocks.WATER) || !level.getFluidState(pos).is(FluidTags.WATER)) continue;
            level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
            level.scheduleTick(pos.immutable(), Blocks.FROSTED_ICE, 60 + this.random.nextInt(60));
            // em cima do gelo, não dentro dele
            top = Math.max(top, pos.getY() + 1.0);
        }
        if (thrower == null || !Rifts.carry(level, thrower, new Vec3(at.x, top, at.z))) return true;
        thrower.hurtServer(level, this.damageSources().enderPearl(), 5.0F);
        return true;
    }

    /** As do Nether: a viagem sem o tombo, e uma força de brinde. */
    private boolean arrive(ServerLevel level, Entity thrower, Vec3 at, MobEffectInstance gift) {
        if (thrower == null || !Rifts.carry(level, thrower, at)) return false;
        Rifts.mite(level, thrower);
        if (thrower instanceof LivingEntity living) living.addEffect(gift);
        return true;
    }
}
