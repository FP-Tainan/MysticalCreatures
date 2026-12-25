package net.mysticalcreatures.entity.rift;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;
import net.mysticalcreatures.item.RiftItems;
import org.jspecify.annotations.Nullable;

/**
 * O das ilhas do End, o maior de todos: não espera ser encarado. A cada vinte segundos de briga ele se ergue, toma os endermen de perto e os
 * lança contra a presa junto com três projéteis; mais três saem dele ao morrer.
 */
public final class EndIslandsEnderman extends RiftEnderman {
    private static final int PAUSE = 400;
    /** Em que tick do gesto a ordem sai. */
    public static final int COMMAND = 56;
    private int nextCall = PAUSE;

    public EndIslandsEnderman(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (player, level) -> !(player instanceof Player other) || !RiftItems.isHooded(other)));
    }

    @Override
    protected @Nullable MowzAnim blow() {
        return this.isCalling() ? null : super.blow();
    }

    @Override
    protected boolean holds(MowzAnim anim) {
        return anim == MowzAnim.RIFT_POSSESS;
    }

    @Override
    protected void tickMind(ServerLevel level) {
        super.tickMind(level);
        LivingEntity target = this.getTarget();
        boolean calling = this.anim() == MowzAnim.RIFT_POSSESS;
        if (!calling && this.isCalling()) this.mark(CALLING, false);
        if (target == null || !target.isAlive()) {
            if (calling) this.animate(MowzAnim.NONE);
            return;
        }
        if (calling || this.tickCount < this.nextCall) return;
        this.nextCall = this.tickCount + PAUSE;
        this.animate(MowzAnim.RIFT_POSSESS);
        this.mark(CALLING, true);
    }

    @Override
    protected void onAnim(ServerLevel level, MowzAnim anim, int tick) {
        LivingEntity target = this.getTarget();
        if (anim != MowzAnim.RIFT_POSSESS || tick != COMMAND || target == null) return;
        for (Mob other : level.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(15.0), this::obeys)) other.setTarget(target);
        this.playSound(SoundEvents.SHULKER_SHOOT, 1.0F, 1.0F);
        this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.0F);
        this.shoot(level, target);
    }

    /** Os do jogo e os deste mod, menos os mansos e os que têm dono. */
    private boolean obeys(Mob other) {
        return other != this && other.isAlive() && (other instanceof Enderman || other instanceof RiftEnderman rift && !(rift instanceof MeekEnderman) && !(rift instanceof PetEnderman));
    }

    private void shoot(ServerLevel level, LivingEntity target) {
        for (int i = 0; i < 3; i++) {
            EnderBullet bullet = new EnderBullet(level, this, target, this.getDirection().getAxis());
            bullet.setPos(this.getX() + (this.random.nextDouble() - 0.5) * 2.0, this.getY() + 1.0 + (this.random.nextDouble() - 0.5) * 2.0, this.getZ() + (this.random.nextDouble() - 0.5) * 2.0);
            level.addFreshEntity(bullet);
        }
    }

    @Override
    public void die(DamageSource source) {
        LivingEntity target = this.getTarget();
        boolean first = !this.isRemoved() && !this.dead;
        super.die(source);
        if (first && target != null && this.level() instanceof ServerLevel level) this.shoot(level, target);
    }
}
