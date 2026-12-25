package net.mysticalcreatures.entity.sea;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import net.mysticalcreatures.entity.Creature;
import net.mysticalcreatures.entity.mowz.MowzAnim;

/** A Gran Maja, a enguia de dezesseis blocos dos mares mornos: quem ela morde vai um pouco mais para o fundo. */
public final class GranMaja extends Leviathan {
    public GranMaja(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    @Override
    protected MowzAnim biteAnim() {
        return MowzAnim.MAJA_ATTACK;
    }

    @Override
    protected int biteTick() {
        return 7;
    }

    @Override
    protected MowzAnim roarAnim() {
        return MowzAnim.MAJA_ROAR;
    }

    @Override
    protected void roars(boolean near) {
        this.roar("gran_maja_roar", near ? 3.0F : 5.0F, near ? 1.0F : 0.8F);
    }

    @Override
    protected boolean landBite(ServerLevel level, LivingEntity target) {
        if (!super.landBite(level, target)) return false;
        target.setDeltaMovement(target.getDeltaMovement().multiply(0.5, 0.0, 0.5).add(0.0, -0.6, 0.0));
        target.needsSync = true;
        return true;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return seaSound("colossoteus_idle");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return seaSound("colossoteus_hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return seaSound("colossoteus_die");
    }
}
